package com.easytodo.wang.sync

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.os.Build
import com.easytodo.wang.data.TaskRepository
import com.easytodo.wang.data.TodoTask
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.Json
import okhttp3.Call

/**
 * 局域网同步客户端：负责配对、SSE 长连接、心跳、30 秒防抖对账和全量重置。
 * 主机是唯一权威，LWW 由主机裁决；客户端只上传本地变更并应用主机返回的权威结果。
 */
class SyncClientController internal constructor(
    context: Context,
    private val taskRepository: TaskRepository,
    private val stateStore: SyncStateStore,
    private val nowMillis: () -> Long = System::currentTimeMillis,
) {
    private val appContext = context.applicationContext
    private val api = SyncApi()
    private val discovery = SyncDiscovery(appContext)
    private val json = Json { ignoreUnknownKeys = true }
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val syncMutex = Mutex()
    private val stateMutex = Mutex()

    @Volatile private var state = SyncState()
    @Volatile private var lastUploaded: Map<String, Long> = emptyMap()
    private val _runtime = MutableStateFlow(SyncRuntimeState())
    val runtime: StateFlow<SyncRuntimeState> = _runtime.asStateFlow()

    private var initialized = false
    private var observeJob: Job? = null
    private var sseJob: Job? = null
    private var heartbeatJob: Job? = null
    private var debounceJob: Job? = null
    private var currentSseCall: Call? = null
    private var networkCallback: ConnectivityManager.NetworkCallback? = null
    @Volatile private var suppressDirty = false
    @Volatile private var serverRevision = 0L
    @Volatile private var firstSyncChoiceRequired = false

    suspend fun initialize() {
        val shouldConnect = stateMutex.withLock {
            if (initialized) return
            var loaded = stateStore.read()
            if (loaded.deviceId.isBlank()) loaded = loaded.copy(deviceId = UUID.randomUUID().toString())
            if (loaded.deviceName.isBlank()) loaded = loaded.copy(deviceName = defaultDeviceName())
            state = loaded
            lastUploaded = loaded.snapshot
            initialized = true
            persistLocked()
            refreshRuntime()
            loaded.enabled && loaded.token.isNotBlank() && loaded.hostUrl.isNotBlank()
        }
        observeJob = scope.launch { observeLocalChanges() }
        registerNetworkCallback()
        if (shouldConnect) startConnection()
    }

    suspend fun setEnabled(enabled: Boolean) {
        stateMutex.withLock {
            state = state.copy(enabled = enabled)
            persistLocked()
        }
        refreshRuntime()
        if (enabled) startConnection() else stopConnection()
    }

    suspend fun setDeviceName(name: String) {
        val trimmed = name.trim().take(48)
        if (trimmed.isEmpty()) return
        stateMutex.withLock {
            state = state.copy(deviceName = trimmed)
            persistLocked()
        }
        refreshRuntime()
    }

    suspend fun setHostUrl(raw: String) {
        val normalized = api.normalizeBaseUrl(raw)
        stateMutex.withLock {
            state = state.copy(hostUrl = normalized)
            persistLocked()
        }
        refreshRuntime()
    }

    /** 使用主机显示的六位 PIN 完成配对；成功返回 null，失败返回可展示文案。 */
    suspend fun pair(pin: String, rawHostUrl: String): String? {
        val hostUrl = api.normalizeBaseUrl(rawHostUrl.ifBlank { state.hostUrl })
        if (hostUrl.isBlank()) return "请填写主机地址"
        if (pin.length != 6 || !pin.all { it.isDigit() }) return "PIN 为六位数字"
        _runtime.update { it.copy(connection = SyncConnectionState.PAIRING, message = "正在配对", lastError = "") }
        return try {
            val health = api.health(hostUrl)
            if (health.protocolVersion != 0 && health.protocolVersion != PROTOCOL_VERSION) {
                return failPair("主机协议版本不兼容")
            }
            val deviceId = state.deviceId.ifBlank { UUID.randomUUID().toString() }
            val deviceName = state.deviceName.ifBlank { defaultDeviceName() }
            val challenge = api.pairChallenge(hostUrl, deviceId, deviceName)
            if (challenge.challengeId.isBlank() || challenge.serverNonce.isBlank()) {
                return failPair("主机未返回有效配对挑战")
            }
            val clientNonce = SyncCrypto.randomBase64(32)
            val proof = SyncCrypto.pairProof(pin, challenge.challengeId, challenge.serverNonce, deviceId, clientNonce)
            val confirmed = api.pairConfirm(
                hostUrl,
                PairConfirmRequest(challenge.challengeId, deviceId, deviceName, clientNonce, proof),
            )
            if (confirmed.token.isBlank()) return failPair("主机未返回设备令牌")
            stateMutex.withLock {
                state = state.copy(
                    deviceId = deviceId,
                    deviceName = deviceName,
                    enabled = true,
                    hostUrl = hostUrl,
                    token = confirmed.token,
                    storeId = confirmed.storeId,
                    cursor = 0,
                    snapshot = emptyMap(),
                    lastSyncedAtMillis = 0,
                    resetRequired = false,
                )
                lastUploaded = emptyMap()
                firstSyncChoiceRequired = false
                persistLocked()
            }
            refreshRuntime()
            SyncService.start(appContext)
            startConnection()
            null
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val message = describeError(e).second
            _runtime.update { it.copy(connection = SyncConnectionState.ERROR, message = message, lastError = message) }
            message
        }
    }

    private fun failPair(message: String): String {
        _runtime.update { it.copy(connection = SyncConnectionState.ERROR, message = message, lastError = message) }
        return message
    }

    suspend fun connect() {
        stateMutex.withLock {
            state = state.copy(enabled = true)
            persistLocked()
        }
        refreshRuntime()
        SyncService.start(appContext)
        startConnection()
    }

    suspend fun disconnect() {
        stopSse()
        stopHeartbeat()
        debounceJob?.cancel()
        val work = state
        stateMutex.withLock {
            state = state.copy(enabled = false)
            persistLocked()
        }
        refreshRuntime()
        _runtime.update { it.copy(connection = SyncConnectionState.IDLE, message = "已断开") }
        SyncService.stop(appContext)
        scope.launch { runCatching { api.disconnect(work.hostUrl, work.token) } }
    }

    suspend fun resetPairing() {
        stopSse()
        stopHeartbeat()
        debounceJob?.cancel()
        stateMutex.withLock {
            state = state.copy(
                enabled = false,
                token = "",
                storeId = "",
                cursor = 0,
                snapshot = emptyMap(),
                lastSyncedAtMillis = 0,
                resetRequired = false,
            )
            lastUploaded = emptyMap()
            firstSyncChoiceRequired = false
            persistLocked()
        }
        refreshRuntime()
        _runtime.update { it.copy(connection = SyncConnectionState.IDLE, message = "已清除配对信息") }
        SyncService.stop(appContext)
    }

    suspend fun discover(): List<SyncCandidate> {
        _runtime.update { it.copy(discovering = true, message = "正在发现主机", candidates = emptyList()) }
        val raw = runCatching { discovery.discover() }.getOrDefault(emptyList())
        val verified = raw.mapNotNull { candidate ->
            val health = runCatching { api.health(candidate.hostUrl) }.getOrNull() ?: return@mapNotNull null
            if (health.protocolVersion != 0 && health.protocolVersion != PROTOCOL_VERSION) return@mapNotNull null
            if (candidate.storeId.isNotBlank() && health.storeId.isNotBlank() && candidate.storeId != health.storeId) {
                return@mapNotNull null
            }
            if (candidate.deviceId.isNotBlank() && health.deviceId.isNotBlank() && candidate.deviceId != health.deviceId) {
                return@mapNotNull null
            }
            candidate.copy(
                deviceId = health.deviceId.ifBlank { candidate.deviceId },
                storeId = health.storeId.ifBlank { candidate.storeId },
                deviceName = health.deviceName.ifBlank { candidate.deviceName },
            )
        }.distinctBy { it.deviceId.ifBlank { it.hostUrl } }
        _runtime.update {
            it.copy(
                discovering = false,
                candidates = verified,
                message = if (verified.isEmpty()) "未发现可用主机" else "发现 ${verified.size} 台主机",
            )
        }
        return verified
    }

    suspend fun syncNow(fullSync: Boolean = false, mergeLocal: Boolean = false) {
        reconcile(fullSync = fullSync, mergeLocal = mergeLocal)
    }

    fun shutdown() {
        stopSse()
        stopHeartbeat()
        debounceJob?.cancel()
        observeJob?.cancel()
        networkCallback?.let { callback ->
            runCatching {
                appContext.getSystemService(ConnectivityManager::class.java)?.unregisterNetworkCallback(callback)
            }
        }
        networkCallback = null
    }

    private fun registerNetworkCallback() {
        if (networkCallback != null) return
        val manager = appContext.getSystemService(ConnectivityManager::class.java) ?: return
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                scope.launch {
                    val current = state
                    if (current.enabled && current.token.isNotBlank() && current.hostUrl.isNotBlank()) {
                        startConnection()
                    }
                }
            }
        }
        runCatching { manager.registerDefaultNetworkCallback(callback) }
        networkCallback = callback
    }

    private suspend fun startConnection() {
        val current = state
        if (!current.enabled || current.token.isBlank() || current.hostUrl.isBlank()) {
            _runtime.update { it.copy(connection = SyncConnectionState.IDLE, message = "请先配对并填写主机地址") }
            return
        }
        _runtime.update { it.copy(connection = SyncConnectionState.CONNECTING, message = "正在连接", lastError = "") }
        val health = try {
            api.health(current.hostUrl)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            failConnection(e)
            return
        }
        if (health.protocolVersion != 0 && health.protocolVersion != PROTOCOL_VERSION) {
            _runtime.update { it.copy(connection = SyncConnectionState.ERROR, message = "主机协议版本不兼容") }
            return
        }
        var next = current
        if (health.storeId.isNotBlank() && next.storeId.isNotBlank() && health.storeId != next.storeId) {
            next = next.copy(storeId = health.storeId, cursor = 0, snapshot = emptyMap(), lastSyncedAtMillis = 0, resetRequired = true)
            lastUploaded = emptyMap()
        } else if (next.storeId.isBlank() && health.storeId.isNotBlank()) {
            next = next.copy(storeId = health.storeId)
        }
        stateMutex.withLock {
            state = next
            persistLocked()
        }
        refreshRuntime()
        serverRevision = health.revision
        startSse()
        startHeartbeat()
        _runtime.update { it.copy(connection = SyncConnectionState.ONLINE, message = "已连接") }
        val localTasks = taskRepository.tasks.value
        if (state.lastSyncedAtMillis == 0L && lastUploaded.isEmpty() && localTasks.isNotEmpty()) {
            firstSyncChoiceRequired = true
            _runtime.update {
                it.copy(message = "首次连接：请选择以主机为准或合并本地任务", firstSyncChoiceRequired = true)
            }
        } else {
            val stale = state.lastSyncedAtMillis > 0L &&
                nowMillis() - state.lastSyncedAtMillis > 30L * 24L * 60L * 60L * 1000L
            reconcile(fullSync = state.cursor == 0L || stale || state.resetRequired)
        }
    }

    private fun stopConnection() {
        stopSse()
        stopHeartbeat()
        debounceJob?.cancel()
        _runtime.update { it.copy(connection = SyncConnectionState.IDLE, message = "同步已关闭") }
    }

    private suspend fun reconcile(fullSync: Boolean, mergeLocal: Boolean = false) {
        syncMutex.withLock {
            val work = state
            if (!work.enabled || work.token.isBlank() || work.hostUrl.isBlank()) return@withLock
            val tasks = taskRepository.tasks.value
            val changes = when {
                mergeLocal -> tasks
                fullSync -> tasks.filter { task ->
                    val uploaded = lastUploaded[task.id]
                    uploaded != null && uploaded != task.updatedAtMillis
                }
                else -> tasks.filter { lastUploaded[it.id] != it.updatedAtMillis }
            }
            val request = SyncRequest(
                deviceId = work.deviceId,
                storeId = work.storeId,
                cursor = work.cursor,
                fullSync = fullSync,
                mergeLocal = mergeLocal,
                changes = changes.map { it.toSyncDto(work.deviceId) },
            )
            _runtime.update { it.copy(connection = SyncConnectionState.CONNECTING, message = "正在同步") }
            val response = try {
                api.sync(work.hostUrl, work.token, request)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                failSync(e)
                return@withLock
            }
            applyResponse(work, response, changes)
        }
    }

    private suspend fun applyResponse(work: SyncState, response: SyncResponse, sent: List<TodoTask>) {
        var storeId = work.storeId
        var cursor = response.cursor
        var reset = response.resetRequired
        if (response.storeId.isNotBlank() && work.storeId.isNotBlank() && response.storeId != work.storeId) {
            storeId = response.storeId
            cursor = 0
            reset = true
        } else if (response.storeId.isNotBlank()) {
            storeId = response.storeId
        }
        val existing = taskRepository.tasks.value.associateBy { it.id }
        val incoming = response.changes.mapNotNull { dto ->
            runCatching {
                val task = dto.toTask(nowMillis())
                existing[task.id]?.let { task.copy(createdAtMillis = it.createdAtMillis) } ?: task
            }.getOrNull()
        }
        suppressDirty = true
        try {
            if (reset) {
                taskRepository.applySyncChanges(incoming, resetTo = incoming)
                lastUploaded = incoming.associate { it.id to it.updatedAtMillis }
            } else if (incoming.isNotEmpty()) {
                taskRepository.applySyncChanges(incoming, resetTo = null)
                val map = lastUploaded.toMutableMap()
                incoming.forEach { map[it.id] = it.updatedAtMillis }
                lastUploaded = map
            }
            val currentById = taskRepository.tasks.value.associateBy { it.id }
            val map = lastUploaded.toMutableMap()
            sent.forEach { task ->
                if (currentById[task.id]?.updatedAtMillis == task.updatedAtMillis) {
                    map[task.id] = task.updatedAtMillis
                }
            }
            if (reset) map.keys.retainAll(currentById.keys)
            lastUploaded = map
        } finally {
            suppressDirty = false
        }
        val newState = work.copy(
            storeId = storeId,
            cursor = cursor,
            snapshot = lastUploaded,
            lastSyncedAtMillis = nowMillis(),
            resetRequired = false,
        )
        stateMutex.withLock {
            state = newState
            persistLocked()
        }
        refreshRuntime()
        firstSyncChoiceRequired = false
        serverRevision = maxOf(serverRevision, cursor)
        _runtime.update {
            it.copy(
                connection = SyncConnectionState.ONLINE,
                message = "已同步",
                lastError = "",
                firstSyncChoiceRequired = false,
            )
        }
    }

    private fun startSse() {
        if (sseJob?.isActive == true) return
        sseJob = scope.launch {
            var failuresSince = 0L
            while (isActive) {
                val work = state
                if (work.token.isBlank() || work.hostUrl.isBlank() || !work.enabled) return@launch
                val call = api.newEventsCall(work.hostUrl, work.token)
                currentSseCall = call
                try {
                    call.execute().use { response ->
                        if (response.code == 401 || response.code == 403) {
                            authFailure(response.code)
                            return@launch
                        }
                        if (!response.isSuccessful) error("SSE HTTP ${response.code}")
                        failuresSince = 0L
                        _runtime.update { it.copy(connection = SyncConnectionState.ONLINE, message = "已连接") }
                        val source = response.body.source()
                        var eventName = ""
                        val data = StringBuilder()
                        while (isActive) {
                            val line = source.readUtf8Line() ?: break
                            when {
                                line.isBlank() -> {
                                    if (eventName.isNotEmpty() || data.isNotEmpty()) {
                                        handleSseEvent(eventName, data.toString())
                                    }
                                    eventName = ""
                                    data.setLength(0)
                                }
                                line.startsWith(":") -> Unit
                                line.startsWith("event:") -> eventName = line.removePrefix("event:").trim()
                                line.startsWith("data:") -> data.append(line.removePrefix("data:").trim())
                            }
                        }
                    }
                    if (!isActive) return@launch
                    error("SSE 连接已结束")
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    if (!isActive) return@launch
                    if (e is SyncHttpException && (e.statusCode == 401 || e.statusCode == 403)) {
                        authFailure(e.statusCode)
                        return@launch
                    }
                    _runtime.update { it.copy(connection = SyncConnectionState.OFFLINE, message = "连接中断，正在重连") }
                    if (failuresSince == 0L) failuresSince = nowMillis()
                    val elapsed = nowMillis() - failuresSince
                    if (elapsed > 15L * 60_000L) {
                        _runtime.update { it.copy(connection = SyncConnectionState.OFFLINE, message = "已停止自动重连，请手动连接") }
                        return@launch
                    }
                    val wait = when {
                        elapsed < 5L * 60_000L -> 2_000L
                        elapsed < 15L * 60_000L -> 60_000L
                        else -> 120_000L
                    }
                    delay(wait)
                } finally {
                    currentSseCall = null
                }
            }
        }
    }

    private fun handleSseEvent(eventName: String, data: String) {
        if (eventName != "ready" && eventName != "revision") return
        val payload = runCatching { json.decodeFromString<SsePayload>(data) }.getOrNull() ?: return
        serverRevision = maxOf(serverRevision, payload.revision)
        _runtime.update { it.copy(connection = SyncConnectionState.ONLINE, message = "已连接") }
        if (payload.revision > state.cursor && !firstSyncChoiceRequired) {
            scope.launch { reconcile(fullSync = false) }
        }
    }

    private fun authFailure(code: Int) {
        val message = if (code == 401) "令牌已失效，请重新配对" else "设备已撤销或协议不兼容"
        _runtime.update { it.copy(connection = SyncConnectionState.ERROR, message = message, lastError = message) }
        stopHeartbeat()
    }

    private fun startHeartbeat() {
        if (heartbeatJob?.isActive == true) return
        heartbeatJob = scope.launch {
            while (isActive) {
                delay(30_000L)
                val work = state
                if (work.token.isBlank() || work.hostUrl.isBlank() || !work.enabled) continue
                try {
                    val heartbeat = api.heartbeat(work.hostUrl, work.token, work.deviceId)
                    serverRevision = maxOf(serverRevision, heartbeat.revision)
                    _runtime.update { it.copy(connection = SyncConnectionState.ONLINE) }
                    if (heartbeat.revision > state.cursor && !firstSyncChoiceRequired) reconcile(fullSync = false)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    if (e is SyncHttpException && (e.statusCode == 401 || e.statusCode == 403)) {
                        authFailure(e.statusCode)
                        return@launch
                    }
                }
            }
        }
    }

    private fun stopSse() {
        currentSseCall?.cancel()
        currentSseCall = null
        sseJob?.cancel()
        sseJob = null
    }

    private fun stopHeartbeat() {
        heartbeatJob?.cancel()
        heartbeatJob = null
    }

    private suspend fun observeLocalChanges() {
        taskRepository.tasks.collect { tasks ->
            if (suppressDirty) return@collect
            val current = state
            if (!current.enabled || current.token.isBlank()) return@collect
            val uploaded = lastUploaded
            if (tasks.any { uploaded[it.id] != it.updatedAtMillis }) {
                scheduleDebounce()
            }
        }
    }

    private fun scheduleDebounce() {
        if (firstSyncChoiceRequired) return
        debounceJob?.cancel()
        debounceJob = scope.launch {
            delay(30_000L)
            reconcile(fullSync = false)
        }
    }

    private fun failConnection(e: Throwable) {
        val (connection, message) = describeError(e)
        _runtime.update { it.copy(connection = connection, message = message, lastError = message) }
        if (connection == SyncConnectionState.ERROR) {
            stopSse()
            stopHeartbeat()
        }
    }

    private fun failSync(e: Throwable) {
        val (connection, message) = describeError(e)
        _runtime.update { it.copy(connection = connection, message = message, lastError = message) }
        if (connection == SyncConnectionState.ERROR) {
            stopSse()
            stopHeartbeat()
        }
    }

    private fun describeError(e: Throwable): Pair<SyncConnectionState, String> = when (e) {
        is SyncHttpException -> when (e.statusCode) {
            401 -> SyncConnectionState.ERROR to "令牌已失效，请重新配对"
            403 -> SyncConnectionState.ERROR to "设备已撤销或协议不兼容"
            409 -> SyncConnectionState.ERROR to "配对状态冲突，请重试"
            413 -> SyncConnectionState.OFFLINE to "变更过多，请稍后重试"
            else -> SyncConnectionState.OFFLINE to (e.message.ifBlank { "同步请求失败" })
        }
        else -> SyncConnectionState.OFFLINE to "无法连接主机：${e.message ?: "网络错误"}"
    }

    private fun refreshRuntime() {
        _runtime.update {
            it.copy(
                enabled = state.enabled,
                deviceId = state.deviceId,
                deviceName = state.deviceName,
                hostUrl = state.hostUrl,
                storeId = state.storeId,
                token = state.token,
                cursor = state.cursor,
                lastSyncedAtMillis = state.lastSyncedAtMillis,
                firstSyncChoiceRequired = firstSyncChoiceRequired,
            )
        }
    }

    private suspend fun persistLocked() {
        stateStore.write(state)
    }

    private fun defaultDeviceName(): String =
        Build.MODEL?.takeIf { it.isNotBlank() } ?: "Android"
}