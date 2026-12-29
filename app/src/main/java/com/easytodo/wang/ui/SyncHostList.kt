package com.easytodo.wang.ui

import com.easytodo.wang.sync.DEFAULT_HTTP_PORT
import com.easytodo.wang.sync.SyncConnectionState
import com.easytodo.wang.sync.SyncRuntimeState

internal data class SyncHostEntry(val name: String, val hostUrl: String)

internal enum class SyncHostAction { CONNECT, CONNECTING, DISCONNECT }

/** 只输入 IP 时补全协议与固定端口；用户误带协议或端口也能归一化。 */
internal fun manualHostUrl(input: String, port: Int = DEFAULT_HTTP_PORT): String? {
    var host = input.trim()
    if (host.isBlank()) return null
    host = host.removePrefix("http://").removePrefix("https://")
    host = host.substringBefore('/')
    host = host.substringBefore(':')
    if (host.isBlank()) return null
    return "http://$host:$port"
}

/** 把手动添加的主机并入列表；与已配对/已扫描地址重复时跳过。 */
internal fun mergeSyncHosts(entries: List<SyncHostEntry>, manualHosts: List<String>): List<SyncHostEntry> {
    val result = entries.toMutableList()
    manualHosts.forEach { raw ->
        val url = normalizeHost(raw)
        if (url.isBlank() || result.any { sameSyncHost(it.hostUrl, url) }) return@forEach
        result += SyncHostEntry("手动主机", url)
    }
    return result
}

private fun normalizeHost(url: String): String = url.trim().trimEnd('/')

internal const val SYNC_SCAN_IDLE_TEXT = "扫描主机"
internal const val SYNC_SCAN_DISCOVERING_TEXT = "正在扫描局域网…"
internal const val SYNC_SCAN_EMPTY_TEXT = "未发现主机，点击重新扫描"

/** 扫描按钮文案：扫描中显示进行态，扫描完成后无主机显示重新扫描提示。 */
internal fun syncScanButtonText(
    discovering: Boolean,
    discoveryAttempted: Boolean,
    hasHosts: Boolean,
): String = when {
    discovering -> SYNC_SCAN_DISCOVERING_TEXT
    discoveryAttempted && !hasHosts -> SYNC_SCAN_EMPTY_TEXT
    else -> SYNC_SCAN_IDLE_TEXT
}

internal fun sameSyncHost(a: String, b: String): Boolean =
    normalizeHost(a).equals(normalizeHost(b), ignoreCase = true)

/** 主机列表：已配对主机置顶，其后保留最近连接过的主机，最后是本次扫描发现的主机，按地址去重。 */
internal fun syncHostEntries(state: SyncRuntimeState): List<SyncHostEntry> {
    val current = normalizeHost(state.hostUrl)
    val entries = mutableListOf<SyncHostEntry>()
    fun candidateName(url: String): String? =
        state.candidates.firstOrNull { sameSyncHost(it.hostUrl, url) }?.deviceName?.takeIf { it.isNotBlank() }

    fun recentName(url: String): String? =
        state.recentHosts.firstOrNull { sameSyncHost(it.hostUrl, url) }?.name?.takeIf { it.isNotBlank() }

    if (current.isNotBlank() && state.token.isNotBlank()) {
        val name = candidateName(current)
            ?: state.hostName.takeIf { it.isNotBlank() }
            ?: recentName(current)
            ?: current
        entries += SyncHostEntry(name, current)
    }
    state.recentHosts.forEach { host ->
        val url = normalizeHost(host.hostUrl)
        if (url.isBlank() || entries.any { sameSyncHost(it.hostUrl, url) }) return@forEach
        val name = candidateName(url) ?: host.name.takeIf { it.isNotBlank() } ?: url
        entries += SyncHostEntry(name, url)
    }
    state.candidates.forEach { candidate ->
        val url = normalizeHost(candidate.hostUrl)
        if (url.isBlank() || entries.any { sameSyncHost(it.hostUrl, url) }) return@forEach
        val name = candidate.deviceName.takeIf { it.isNotBlank() } ?: recentName(url) ?: "未知主机"
        entries += SyncHostEntry(name, url)
    }
    return entries
}

/** 当前已配对主机或曾经连接过的主机都保存了设备令牌，可在列表中直接重连而无需重新输入 PIN。 */
internal fun SyncRuntimeState.hasStoredPairing(hostUrl: String): Boolean =
    isPairedTo(hostUrl) || recentHosts.any { sameSyncHost(it.hostUrl, hostUrl) }

internal fun SyncRuntimeState.isConnectedTo(hostUrl: String): Boolean =
    enabled && token.isNotBlank() && sameSyncHost(this.hostUrl, hostUrl) &&
        connection == SyncConnectionState.ONLINE

internal fun SyncRuntimeState.isPairedTo(hostUrl: String): Boolean =
    token.isNotBlank() && sameSyncHost(this.hostUrl, hostUrl)

/** 主机行右侧动作：只有真正在线才显示断开/删除配对，连接中只显示连接中，离线或出错回到连接。 */
internal fun SyncRuntimeState.syncHostAction(hostUrl: String): SyncHostAction = when {
    !isPairedTo(hostUrl) -> SyncHostAction.CONNECT
    isConnectedTo(hostUrl) -> SyncHostAction.DISCONNECT
    connection == SyncConnectionState.CONNECTING -> SyncHostAction.CONNECTING
    else -> SyncHostAction.CONNECT
}

/** 已配对主机离线或出错时的错误信息，供主机名后的错误图标弹窗展示。 */
internal fun SyncRuntimeState.syncHostError(hostUrl: String): String? =
    if (isPairedTo(hostUrl) && connection in setOf(SyncConnectionState.OFFLINE, SyncConnectionState.ERROR)) {
        lastError.ifBlank { message }.takeIf { it.isNotBlank() }
    } else {
        null
    }