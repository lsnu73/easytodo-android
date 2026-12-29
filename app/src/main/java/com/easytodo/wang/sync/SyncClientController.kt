package com.easytodo.wang.sync

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.os.Build
import com.easytodo.wang.data.TaskRepository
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
    private val _runtime = MutableStateFlow(SyncRuntimeState())
    val runtime: StateFlow<SyncRuntimeState> = _runtime.asStateFlow()

    private var initialized = false
    private var observeJob: Job? = null
    private var sseJob: Job? = null
    private var heartbeatJob: Job? = null
    private var debounceJob: Job? = null
    private var retryJob: Job? = null
    private var currentSseCall: Call? = null
    private var networkCallback: ConnectivityManager.NetworkCallback? = null
    @Volatile private var serverRevision = 0L
    @Volatile private var retryStopped = false

    suspend fun initialize() {
        val shouldConnect = stateMutex.withLock {
            if (initialized) return
            var loaded = stateStore.read()
            if (loaded.deviceId.isBlank()) loaded = loaded.copy(deviceId = UUID.randomUUID().toString())
            if (loaded.deviceName.isBlank()) loaded = loaded.copy(deviceName = defaultDeviceName())
            if (loaded.recentHosts.isEmpty() && loaded.token.isNotBlank() && loaded.hostUrl.isNotBlank()) {
                // 升级到最近主机快捷方式前已配对的主机：启动时补登记一次。
                loaded = loaded.copy(
                    recentHosts = mergeRecentSyncHost(
                        emptyList(),
                        SyncRecentHost(
                            hostUrl = loaded.hostUrl,
                            hostName = loaded.hostName,
                            token = loaded.token,
                            storeId = loaded.storeId,
                            lastUsedAtMillis = nowMillis(),
                        ),
                    ),
                )
            }
            state = loaded
            initialized = true
            persistLocked()
            refreshRuntime()
            loaded.enabled && loaded.token.isNotBlank() && loaded.hostUrl.isNotBlank()
        }
        taskRepository.ensureLoaded()
        observeJob = scope.launch { observeOutbox() }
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
            if (health.protocolVersion != PROTOCOL_VERSION) {
                return failPair("主机协议版本不兼容")
            }
            val deviceId = state.deviceId.ifBlank { UUID.randomUUID().toString() }
            val deviceName = state.deviceName.ifBlank { defaultDeviceName() }
            val challenge = api.pairChallenge(hostUrl, deviceId, deviceName)
            if (challenge.protocolVersion != PROTOCOL_VERSION) {
                return failPair("主机协议版本不兼容")
            }
            if (challenge.challengeId.isBlank() || challenge.serverNonce.isBlank()) {
                return failPair("主机未返回有效配对挑战")
            }
            val clientNonce = SyncCrypto.randomBase64(32)
            val proof = SyncCrypto.pairProof(pin, challenge.challengeId, challenge.serverNonce, deviceId, clientNonce)
            val confirmed = api.pairConfirm(
                hostUrl,
                PairConfirmRequest(challenge.challengeId, deviceId, deviceName, clientNonce, proof),
            )
            if (confirmed.protocolVersion != PROTOCOL_VERSION) {
                return failPair("主机协议版本不兼容")
            }
            if (confirmed.token.isBlank()) return failPair("主机未返回设备令牌")
            stateMutex.withLock {
                state = state.copy(
                    deviceId = deviceId,
                    deviceName = deviceName,
                    enabled = true,
                    hostUrl = hostUrl,
                    hostName = health.deviceName,
                    token = confirmed.token,
                    storeId = confirmed.storeId,
                    cursor = 0,
                    lastSyncedAtMillis = 0,
                    resetRequired = false,
                )
                state = state.copy(
                    recentHosts = mergeRecentSyncHost(
                        state.recentHosts,
                        SyncRecentHost(
                            hostUrl = hostUrl,
                            hostName = health.deviceName,
                            token = confirmed.token,
                            storeId = confirmed.storeId,
                            lastUsedAtMillis = nowMillis(),
                        ),
                    ),
                )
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

    /** 从桌面长按菜单连接最近使用过的主机；切换到其他主机时重置游标并全量合并。 */
    suspend fun connectToRecentHost(rawHostUrl: String) {
        val url = api.normalizeBaseUrl(rawHostUrl)
        if (url.isBlank()) return
        if (sameSyncHostUrl(state.hostUrl, url) && state.token.isNotBlank()) {
            connect()
            return
        }
        var error: String? = null
        stateMutex.withLock {
            val recent = state.recentHosts.firstOrNull { sameSyncHostUrl(it.hostUrl, url) }
            if (recent == null || recent.token.isBlank()) {
                error = "该主机需要重新配对"
            } else {
                state = state.copy(
                    enabled = true,
                    hostUrl = recent.hostUrl,
                    hostName = recent.hostName,
                    token = recent.token,
                    storeId = recent.storeId,
                    cursor = 0,
                    lastSyncedAtMillis = 0,
                    resetRequired = true,
                )
                persistLocked()
            }
        }
        val message = error
        if (message != null) {
            _runtime.update { it.copy(connection = SyncConnectionState.ERROR, message = message, lastError = message) }
            return
        }
        refreshRuntime()
        SyncService.start(appContext)
        startConnection()
    }

    suspend fun disconnect() {
        stopSse()
        stopHeartbeat()
        debounceJob?.cancel()
        retryJob?.cancel()
        retryStopped = false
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
        retryJob?.cancel()
        stateMutex.withLock {
            val clearedHost = state.hostUrl
            state = state.copy(
                enabled = false,
                token = "",
                hostName = "",
                storeId = "",
                cursor = 0,
                lastSyncedAtMillis = 0,
                resetRequired = false,
                recentHosts = state.recentHosts.filterNot { sameSyncHostUrl(it.hostUrl, clearedHost) },
            )
            persistLocked()
        }
        refreshRuntime()
        _runtime.update { it.copy(connection = SyncConnectionState.IDLE, message = "已清除配对信息") }
        SyncService.stop(appContext)
    }

    /** 删除主机及配对信息：移除最近主机与扫描结果；删除当前主机会断开并清空令牌。 */
    suspend fun deleteHost(rawHostUrl: String) {
        val url = api.normalizeBaseUrl(rawHostUrl)
        if (url.isBlank()) return
        val clearingCurrent = state.token.isNotBlank() && sameSyncHostUrl(state.hostUrl, url)
        if (clearingCurrent) {
            stopSse()
            stopHeartbeat()
            debounceJob?.cancel()
            retryJob?.cancel()
            retryStopped = false
        }
        stateMutex.withLock {
            state = removeSyncHost(state, url)
            persistLocked()
        }
        _runtime.update {
            it.copy(candidates = it.candidates.filterNot { candidate -> sameSyncHostUrl(candidate.hostUrl, url) })
        }
        refreshRuntime()
        if (clearingCurrent) {
            _runtime.update { it.copy(connection = SyncConnectionState.IDLE, message = "已删除主机") }
            SyncService.stop(appContext)
        }
    }

    suspend fun discover(): List<SyncCandidate> {
        _runtime.update { it.copy(discovering = true, message = "正在发现主机", candidates = emptyList()) }
        val raw = runCatching { discovery.discover() }.getOrDefault(emptyList())
        val verified = raw.mapNotNull { candidate ->
            val health = runCatching { api.health(candidate.hostUrl) }.getOrNull() ?: return@mapNotNull null
            if (health.protocolVersion != PROTOCOL_VERSION) return@mapNotNull null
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
                discoveryAttempted = true,
                candidates = verified,
                message = if (verified.isEmpty()) "未发现可用主机" else "发现 ${verified.size} 台主机",
            )
        }
        return verified
    }

    /** 立即同步；成功返回 null，失败返回可展示的错误文案。 */
    suspend fun syncNow(): String? = reconcile(fullSync = false, force = true)

    fun shutdown() {
        stopSse()
        stopHeartbeat()
        debounceJob?.cancel()
        retryJob?.cancel()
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
        retryStopped = false
        SyncService.start(appContext)
        taskRepository.ensureLoaded()
        _runtime.update { it.copy(connection = SyncConnectionState.CONNECTING, message = "正在连接", lastError = "") }
        val health = try {
            api.health(current.hostUrl)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            failConnection(e)
            return
        }
        if (health.protocolVersion != PROTOCOL_VERSION) {
            _runtime.update { it.copy(connection = SyncConnectionState.ERROR, message = "主机协议版本不兼容") }
            return
        }
        var next = current.copy(hostName = health.deviceName)
        if (health.storeId.isNotBlank() && next.storeId.isNotBlank() && health.storeId != next.storeId) {
            next = next.copy(storeId = health.storeId, cursor = 0, lastSyncedAtMillis = 0, resetRequired = true)
        } else if (next.storeId.isBlank() && health.storeId.isNotBlank()) {
            next = next.copy(storeId = health.storeId)
        }
        next = next.copy(
            recentHosts = mergeRecentSyncHost(
                next.recentHosts,
                SyncRecentHost(
                    hostUrl = next.hostUrl,
                    hostName = next.hostName,
                    token = next.token,
                    storeId = next.storeId,
                    lastUsedAtMillis = nowMillis(),
                ),
            ),
        )
        stateMutex.withLock {
            state = next
            persistLocked()
        }
        refreshRuntime()
        serverRevision = health.revision
        startSse()
        startHeartbeat()
        _runtime.update { it.copy(connection = SyncConnectionState.ONLINE, message = "已连接") }
        val stale = next.lastSyncedAtMillis > 0L &&
            nowMillis() - next.lastSyncedAtMillis > 30L * 24L * 60L * 60L * 1000L
        // 发件箱中的本地操作与主机变更按 LWW 自动合并，不再询问首次连接偏好。
        reconcile(fullSync = next.cursor == 0L || stale || next.resetRequired)
    }

    private fun stopConnection() {
        stopSse()
        stopHeartbeat()
        debounceJob?.cancel()
        retryJob?.cancel()
        retryStopped = false
        refreshRuntime()
        _runtime.update { it.copy(connection = SyncConnectionState.IDLE, message = "同步已关闭") }
    }

    /** /sync 返回 409：数据空间已变化，回读 health 后清空游标并改为全量；发件箱保留。 */
    private suspend fun handleStoreConflict(): Boolean {
        val work = state
        val health = runCatching { api.health(work.hostUrl) }.getOrNull() ?: return false
        if (health.protocolVersion != PROTOCOL_VERSION || health.storeId.isBlank()) return false
        stateMutex.withLock {
            state = state.copy(
                storeId = health.storeId,
                cursor = 0,
                lastSyncedAtMillis = 0,
                resetRequired = true,
            )
            persistLocked()
        }
        serverRevision = maxOf(serverRevision, health.revision)
        refreshRuntime()
        _runtime.update { it.copy(connection = SyncConnectionState.ONLINE, message = "数据空间已变化，正在全量同步") }
        scope.launch {
            delay(2_000L)
            reconcile(fullSync = true)
        }
        return true
    }

    /** 执行一轮对账；成功返回 null，失败返回可展示的错误文案。 */
    private suspend fun reconcile(
        fullSync: Boolean,
        triggerRevision: Long? = null,
        force: Boolean = false,
    ): String? = syncMutex.withLock {
        val work = state
        if (!work.enabled || work.token.isBlank() || work.hostUrl.isBlank()) {
            return@withLock "请先在设置中配对并连接主机"
        }
        val batch = takeSyncBatch(taskRepository.pendingOperations())
        if (!force && !shouldRunSync(
                triggerRevision = triggerRevision,
                cursor = work.cursor,
                fullSync = fullSync,
                hasLocalChanges = batch.isNotEmpty(),
                serverRevision = serverRevision,
            )
        ) {
            return@withLock null
        }
        val sentOperationIds = batch.map { it.operationId }.toSet()
        val request = SyncRequest(
            deviceId = work.deviceId,
            storeId = work.storeId,
            cursor = work.cursor,
            fullSync = fullSync,
            mergeLocal = false,
            changes = batch.map { it.task.toSyncDto(work.deviceId) },
        )
        _runtime.update { it.copy(message = "正在同步") }
        val response = try {
            api.sync(work.hostUrl, work.token, request)
        } catch (e: CancellationException) {
            throw e
        } catch (e: SyncHttpException) {
            if (e.statusCode == 409 && handleStoreConflict()) return@withLock null
            val message = describeError(e).second
            failSync(e)
            return@withLock message
        } catch (e: Exception) {
            val message = describeError(e).second
            failSync(e)
            return@withLock message
        }
        try {
            applyResponse(work, response, sentOperationIds)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val message = describeError(e).second
            failSync(e)
            return@withLock message
        }
        // 本次未发送完的操作（超过 1000 条或请求期间新增）继续上传。
        if (taskRepository.pendingOperations().isNotEmpty()) {
            scope.launch { reconcile(fullSync = false) }
        }
        null
    }

    private suspend fun applyResponse(work: SyncState, response: SyncResponse, sentOperationIds: Set<String>) {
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
        // 先写任务表，成功后再确认发件箱并推进游标。
        taskRepository.applySyncResponse(incoming, reset, sentOperationIds)
        taskRepository.acknowledgeOperations(sentOperationIds)
        stateMutex.withLock {
            state = state.copy(
                storeId = storeId,
                cursor = cursor,
                lastSyncedAtMillis = nowMillis(),
                resetRequired = false,
            )
            persistLocked()
        }
        refreshRuntime()
        retryJob?.cancel()
        serverRevision = maxOf(serverRevision, cursor)
        _runtime.update {
            it.copy(
                connection = SyncConnectionState.ONLINE,
                message = "已同步",
                lastError = "",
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
                        retryStopped = true
                        _runtime.update {
                            it.copy(
                                connection = SyncConnectionState.OFFLINE,
                                message = "已达到重试上限，已停止自动连接",
                                retryStopped = true,
                            )
                        }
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
        if (payload.revision > state.cursor) {
            scope.launch { reconcile(fullSync = false, triggerRevision = payload.revision) }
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
                    if (heartbeat.revision > state.cursor) {
                        reconcile(fullSync = false, triggerRevision = heartbeat.revision)
                    }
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

    /** 只监听发件箱：远端写入不产生操作，界面刷新不会触发上传。 */
    private suspend fun observeOutbox() {
        taskRepository.outboxSignal.collect {
            val current = state
            if (!current.enabled || current.token.isBlank()) return@collect
            if (taskRepository.pendingOperations().isNotEmpty()) {
                scheduleDebounce()
            }
        }
    }

    private fun scheduleDebounce() {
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
        } else {
            scheduleRetry()
        }
    }

    /** 网络或保存失败后保留发件箱，稍后原样重试。 */
    private fun scheduleRetry(delayMillis: Long = 15_000L) {
        val current = state
        if (!current.enabled || current.token.isBlank()) return
        retryJob?.cancel()
        retryJob = scope.launch {
            delay(delayMillis)
            if (taskRepository.pendingOperations().isNotEmpty()) {
                reconcile(fullSync = false)
            }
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
                hostName = state.hostName,
                storeId = state.storeId,
                token = state.token,
                cursor = state.cursor,
                lastSyncedAtMillis = state.lastSyncedAtMillis,
                retryStopped = retryStopped,
                recentHosts = recentSyncHostInfos(state.recentHosts),
            )
        }
    }

    private suspend fun persistLocked() {
        stateStore.write(state)
    }

    private fun defaultDeviceName(): String =
        Build.MODEL?.takeIf { it.isNotBlank() } ?: "Android"
}