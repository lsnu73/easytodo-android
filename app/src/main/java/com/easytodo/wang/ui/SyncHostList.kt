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

internal fun sameSyncHost(a: String, b: String): Boolean =
    normalizeHost(a).equals(normalizeHost(b), ignoreCase = true)

/** 主机列表：已配对主机始终显示在首位，其余为本次扫描发现的主机，按地址去重。 */
internal fun syncHostEntries(state: SyncRuntimeState): List<SyncHostEntry> {
    val current = normalizeHost(state.hostUrl)
    val entries = mutableListOf<SyncHostEntry>()
    val currentCandidate = state.candidates.firstOrNull { sameSyncHost(it.hostUrl, current) }
    if (current.isNotBlank() && state.token.isNotBlank()) {
        val name = currentCandidate?.deviceName?.takeIf { it.isNotBlank() }
            ?: state.hostName.takeIf { it.isNotBlank() }
            ?: current
        entries += SyncHostEntry(name, current)
    }
    state.candidates.forEach { candidate ->
        val url = normalizeHost(candidate.hostUrl)
        if (url.isBlank() || entries.any { sameSyncHost(it.hostUrl, url) }) return@forEach
        entries += SyncHostEntry(candidate.deviceName.ifBlank { "未知主机" }, url)
    }
    return entries
}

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