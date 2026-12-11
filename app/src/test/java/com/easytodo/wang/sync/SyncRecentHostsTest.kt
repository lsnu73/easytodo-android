package com.easytodo.wang.sync

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SyncRecentHostsTest {
    @Test
    fun mergeDedupesByNormalizedUrlAndKeepsNewestFirst() {
        val existing = listOf(
            recent("http://192.168.1.10:58080/", "旧名字", "old-token", 100L),
            recent("http://192.168.1.11:58080", "第二台", "token-2", 200L),
        )

        val merged = mergeRecentSyncHost(
            existing,
            recent("HTTP://192.168.1.10:58080", "书房电脑", "new-token", 300L),
        )

        assertEquals(2, merged.size)
        assertEquals("http://192.168.1.10:58080", merged[0].hostUrl)
        assertEquals("书房电脑", merged[0].hostName)
        assertEquals("new-token", merged[0].token)
        assertEquals("第二台", merged[1].hostName)
    }

    @Test
    fun mergeSkipsHostsWithoutUrlOrTokenAndCapsList() {
        val existing = (0 until MAX_RECENT_SYNC_HOSTS).map { index ->
            recent("http://192.168.1.$index:58080", "host-$index", "token-$index", index.toLong())
        }

        assertEquals(existing, mergeRecentSyncHost(existing, recent("", "空", "token", 999L)))
        assertEquals(existing, mergeRecentSyncHost(existing, recent("http://192.168.1.99:58080", "无令牌", "", 999L)))

        val merged = mergeRecentSyncHost(existing, recent("http://192.168.1.99:58080", "新主机", "token-99", 999L))
        assertEquals(MAX_RECENT_SYNC_HOSTS, merged.size)
        assertEquals("新主机", merged.first().hostName)
        assertTrue(merged.none { it.hostName == "host-0" })
    }

    @Test
    fun shortcutCandidatesAreDedupedAndLimited() {
        val infos = listOf(
            SyncRecentHostInfo("A", "http://192.168.1.10:58080/", 300L),
            SyncRecentHostInfo("B", "http://192.168.1.10:58080", 250L),
            SyncRecentHostInfo("C", "http://192.168.1.11:58080", 200L),
            SyncRecentHostInfo("D", "http://192.168.1.12:58080", 150L),
            SyncRecentHostInfo("E", "http://192.168.1.13:58080", 100L),
        )

        val shortcuts = recentSyncHostShortcuts(infos)

        assertEquals(MAX_SYNC_HOST_SHORTCUTS, shortcuts.size)
        assertEquals(listOf("A", "C", "D"), shortcuts.map { it.name })
    }

    @Test
    fun runtimeInfosSkipUnpairedHostsAndSortByRecency() {
        val hosts = listOf(
            recent("http://192.168.1.10:58080", "旧", "token", 100L),
            recent("http://192.168.1.11:58080", "新", "token", 300L),
            recent("http://192.168.1.12:58080", "无令牌", "", 999L),
        )

        val infos = recentSyncHostInfos(hosts)

        assertEquals(listOf("新", "旧"), infos.map { it.name })
    }

    @Test
    fun removeSyncHostClearsCurrentPairingAndRecentRecord() {
        val state = SyncState(
            enabled = true,
            hostUrl = "http://192.168.1.10:58080",
            hostName = "书房电脑",
            token = "token",
            storeId = "store",
            cursor = 42L,
            lastSyncedAtMillis = 500L,
            resetRequired = true,
            recentHosts = listOf(
                recent("HTTP://192.168.1.10:58080/", "书房电脑", "token", 100L),
                recent("http://192.168.1.11:58080", "客厅电脑", "token-2", 200L),
            ),
        )

        val removed = removeSyncHost(state, "http://192.168.1.10:58080/")

        assertEquals(listOf("http://192.168.1.11:58080"), removed.recentHosts.map { it.hostUrl })
        assertFalse(removed.enabled)
        assertEquals("", removed.token)
        assertEquals("", removed.hostName)
        assertEquals("", removed.storeId)
        assertEquals(0L, removed.cursor)
        assertFalse(removed.resetRequired)
    }

    @Test
    fun removeSyncHostKeepsPairingWhenDeletingAnotherHost() {
        val state = SyncState(
            enabled = true,
            hostUrl = "http://192.168.1.10:58080",
            hostName = "书房电脑",
            token = "token",
            recentHosts = listOf(
                recent("http://192.168.1.10:58080", "书房电脑", "token", 100L),
                recent("http://192.168.1.11:58080", "客厅电脑", "token-2", 200L),
            ),
        )

        val removed = removeSyncHost(state, "http://192.168.1.11:58080")

        assertEquals("http://192.168.1.10:58080", removed.hostUrl)
        assertEquals("token", removed.token)
        assertTrue(removed.enabled)
        assertEquals(listOf("书房电脑"), removed.recentHosts.map { it.hostName })
    }

    private fun recent(url: String, name: String, token: String, time: Long) =
        SyncRecentHost(hostUrl = url, hostName = name, token = token, lastUsedAtMillis = time)
}