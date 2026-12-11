package com.easytodo.wang.sync

internal const val MAX_RECENT_SYNC_HOSTS = 5
internal const val MAX_SYNC_HOST_SHORTCUTS = 3

internal fun normalizeSyncHostUrl(url: String): String {
    val trimmed = url.trim().trimEnd('/')
    val schemeEnd = trimmed.indexOf("://")
    return if (schemeEnd > 0) {
        trimmed.substring(0, schemeEnd).lowercase() + trimmed.substring(schemeEnd)
    } else {
        trimmed
    }
}

internal fun sameSyncHostUrl(a: String, b: String): Boolean =
    normalizeSyncHostUrl(a).equals(normalizeSyncHostUrl(b), ignoreCase = true)

/**
 * 把一次成功连接并入最近主机：按地址去重、刷新名称/令牌/时间，并按最近使用时间倒序截断。
 * 没有地址或没有令牌的记录不能用于免配对重连，直接忽略。
 */
internal fun mergeRecentSyncHost(
    existing: List<SyncRecentHost>,
    host: SyncRecentHost,
    limit: Int = MAX_RECENT_SYNC_HOSTS,
): List<SyncRecentHost> {
    val url = normalizeSyncHostUrl(host.hostUrl)
    if (url.isBlank() || host.token.isBlank()) return existing
    val merged = existing.filterNot { sameSyncHostUrl(it.hostUrl, url) } + host.copy(hostUrl = url)
    return merged.sortedByDescending { it.lastUsedAtMillis }.take(limit)
}

/**
 * 删除一台主机：始终从最近主机中移除；若它是当前已配对主机，
 * 同时清空令牌与游标，下次连接必须重新输入 PIN 配对。
 */
internal fun removeSyncHost(state: SyncState, rawHostUrl: String): SyncState {
    val url = normalizeSyncHostUrl(rawHostUrl)
    val recentHosts = state.recentHosts.filterNot { sameSyncHostUrl(it.hostUrl, url) }
    val forgetCurrent = state.token.isNotBlank() && sameSyncHostUrl(state.hostUrl, url)
    return if (forgetCurrent) {
        state.copy(
            enabled = false,
            token = "",
            hostName = "",
            storeId = "",
            cursor = 0,
            lastSyncedAtMillis = 0,
            resetRequired = false,
            recentHosts = recentHosts,
        )
    } else {
        state.copy(recentHosts = recentHosts)
    }
}

/** 生成桌面长按菜单的候选主机：去重、跳过不可用记录，按最近使用时间排序并截断。 */
internal fun recentSyncHostInfos(
    hosts: List<SyncRecentHost>,
    limit: Int = MAX_RECENT_SYNC_HOSTS,
): List<SyncRecentHostInfo> {
    val seen = mutableSetOf<String>()
    return hosts.asSequence()
        .filter { it.hostUrl.isNotBlank() && it.token.isNotBlank() }
        .filter { seen.add(normalizeSyncHostUrl(it.hostUrl).lowercase()) }
        .sortedByDescending { it.lastUsedAtMillis }
        .take(limit)
        .map { SyncRecentHostInfo(it.hostName.ifBlank { it.hostUrl }, it.hostUrl, it.lastUsedAtMillis) }
        .toList()
}

internal fun recentSyncHostShortcuts(
    hosts: List<SyncRecentHostInfo>,
    limit: Int = MAX_SYNC_HOST_SHORTCUTS,
): List<SyncRecentHostInfo> {
    val seen = mutableSetOf<String>()
    return hosts.asSequence()
        .filter { it.hostUrl.isNotBlank() }
        .filter { seen.add(normalizeSyncHostUrl(it.hostUrl).lowercase()) }
        .take(limit)
        .toList()
}