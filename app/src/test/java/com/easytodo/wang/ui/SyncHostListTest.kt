package com.easytodo.wang.ui

import com.easytodo.wang.sync.SyncCandidate
import com.easytodo.wang.sync.SyncConnectionState
import com.easytodo.wang.sync.SyncRecentHostInfo
import com.easytodo.wang.sync.SyncRuntimeState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SyncHostListTest {
    private fun candidate(name: String, url: String) =
        SyncCandidate(deviceId = url, deviceName = name, storeId = "store", hostUrl = url, source = "udp")

    @Test
    fun pairedHostIsListedFirstWithDiscoveredName() {
        val state = SyncRuntimeState(
            hostUrl = "http://192.168.1.10:58080",
            token = "token",
            candidates = listOf(
                candidate("书房电脑", "http://192.168.1.10:58080"),
                candidate("客厅电脑", "http://192.168.1.11:58080"),
            ),
        )

        val entries = syncHostEntries(state)

        assertEquals(
            listOf(
                SyncHostEntry("书房电脑", "http://192.168.1.10:58080"),
                SyncHostEntry("客厅电脑", "http://192.168.1.11:58080"),
            ),
            entries,
        )
    }

    @Test
    fun pairedHostWithoutCandidatesUsesStoredHostName() {
        val state = SyncRuntimeState(
            hostUrl = "http://192.168.1.10:58080/",
            hostName = "书房电脑",
            token = "token",
        )

        val entries = syncHostEntries(state)

        assertEquals(listOf(SyncHostEntry("书房电脑", "http://192.168.1.10:58080")), entries)
    }

    @Test
    fun pairedHostFallsBackToAddressWhenHostNameMissing() {
        val state = SyncRuntimeState(hostUrl = "http://192.168.1.10:58080/", token = "token")

        val entries = syncHostEntries(state)

        assertEquals(listOf(SyncHostEntry("http://192.168.1.10:58080", "http://192.168.1.10:58080")), entries)
    }

    @Test
    fun unpairedStateListsCandidatesAndSkipsBlankUrls() {
        val state = SyncRuntimeState(
            candidates = listOf(
                candidate("", "http://192.168.1.20:58080"),
                candidate("重复", "http://192.168.1.20:58080/"),
                candidate("空地址", ""),
            ),
        )

        val entries = syncHostEntries(state)

        assertEquals(listOf(SyncHostEntry("未知主机", "http://192.168.1.20:58080")), entries)
    }

    @Test
    fun manualHostUrlAddsSchemeAndDefaultPort() {
        assertEquals("http://192.168.1.10:58080", manualHostUrl("192.168.1.10"))
        assertEquals("http://192.168.1.10:58080", manualHostUrl(" 192.168.1.10 "))
        assertEquals("http://192.168.1.10:58080", manualHostUrl("http://192.168.1.10:9000/"))
        assertEquals(null, manualHostUrl("   "))
        assertEquals(null, manualHostUrl("http://"))
    }

    @Test
    fun manualHostsAreMergedWithoutDuplicatingKnownHosts() {
        val entries = listOf(SyncHostEntry("书房电脑", "http://192.168.1.10:58080"))

        val merged = mergeSyncHosts(
            entries,
            listOf("http://192.168.1.10:58080/", "http://192.168.1.30:58080"),
        )

        assertEquals(
            listOf(
                SyncHostEntry("书房电脑", "http://192.168.1.10:58080"),
                SyncHostEntry("手动主机", "http://192.168.1.30:58080"),
            ),
            merged,
        )
    }

    @Test
    fun connectedRequiresEnabledTokenMatchingHostAndOnlineState() {
        val connected = SyncRuntimeState(
            enabled = true,
            hostUrl = "http://192.168.1.10:58080",
            token = "token",
            connection = SyncConnectionState.ONLINE,
        )
        assertTrue(connected.isConnectedTo("http://192.168.1.10:58080/"))
        assertFalse(connected.isConnectedTo("http://192.168.1.11:58080"))
        assertFalse(connected.copy(enabled = false).isConnectedTo("http://192.168.1.10:58080"))
        assertFalse(connected.copy(token = "").isConnectedTo("http://192.168.1.10:58080"))
        assertFalse(connected.copy(connection = SyncConnectionState.CONNECTING).isConnectedTo("http://192.168.1.10:58080"))
        assertFalse(connected.copy(connection = SyncConnectionState.OFFLINE).isConnectedTo("http://192.168.1.10:58080"))
    }

    @Test
    fun hostActionOnlyShowsDisconnectWhenActuallyOnline() {
        val paired = SyncRuntimeState(
            enabled = true,
            hostUrl = "http://192.168.1.10:58080",
            token = "token",
            connection = SyncConnectionState.OFFLINE,
        )

        assertEquals(SyncHostAction.CONNECT, paired.syncHostAction(paired.hostUrl))
        assertEquals(
            SyncHostAction.CONNECTING,
            paired.copy(connection = SyncConnectionState.CONNECTING).syncHostAction(paired.hostUrl),
        )
        assertEquals(
            SyncHostAction.DISCONNECT,
            paired.copy(connection = SyncConnectionState.ONLINE).syncHostAction(paired.hostUrl),
        )
        assertEquals(
            SyncHostAction.CONNECT,
            paired.copy(connection = SyncConnectionState.ERROR).syncHostAction(paired.hostUrl),
        )
        assertEquals(
            SyncHostAction.CONNECT,
            paired.copy(connection = SyncConnectionState.ONLINE).syncHostAction("http://192.168.1.11:58080"),
        )
        assertEquals(
            SyncHostAction.CONNECT,
            paired.copy(token = "").syncHostAction(paired.hostUrl),
        )
    }

    @Test
    fun hostErrorIsOnlyExposedForPairedOfflineOrErroredHosts() {
        val paired = SyncRuntimeState(
            hostUrl = "http://192.168.1.10:58080",
            token = "token",
            connection = SyncConnectionState.OFFLINE,
            lastError = "无法连接主机：Connection refused",
        )

        assertEquals("无法连接主机：Connection refused", paired.syncHostError(paired.hostUrl))
        assertEquals(
            "连接中断，正在重连",
            paired.copy(lastError = "", message = "连接中断，正在重连").syncHostError(paired.hostUrl),
        )
        assertEquals(null, paired.copy(connection = SyncConnectionState.CONNECTING).syncHostError(paired.hostUrl))
        assertEquals(null, paired.copy(connection = SyncConnectionState.ONLINE).syncHostError(paired.hostUrl))
        assertEquals(null, paired.syncHostError("http://192.168.1.11:58080"))
        assertEquals(null, paired.copy(token = "").syncHostError(paired.hostUrl))
    }

    @Test
    fun recentlyConnectedHostsStayListedAfterConnectingNewHost() {
        val state = SyncRuntimeState(
            hostUrl = "http://192.168.1.20:58080",
            hostName = "新主机",
            token = "new-token",
            candidates = listOf(
                candidate("新主机", "http://192.168.1.20:58080"),
                candidate("扫描主机", "http://192.168.1.30:58080"),
            ),
            recentHosts = listOf(
                SyncRecentHostInfo("新主机", "http://192.168.1.20:58080", 400L),
                SyncRecentHostInfo("书房电脑", "http://192.168.1.10:58080", 300L),
                SyncRecentHostInfo("客厅电脑", "http://192.168.1.11:58080/", 200L),
                SyncRecentHostInfo("扫描主机旧名", "http://192.168.1.30:58080", 100L),
            ),
        )

        val entries = syncHostEntries(state)

        assertEquals(
            listOf(
                SyncHostEntry("新主机", "http://192.168.1.20:58080"),
                SyncHostEntry("书房电脑", "http://192.168.1.10:58080"),
                SyncHostEntry("客厅电脑", "http://192.168.1.11:58080"),
                SyncHostEntry("扫描主机", "http://192.168.1.30:58080"),
            ),
            entries,
        )
    }

    @Test
    fun recentHostWithoutNameFallsBackToAddress() {
        val state = SyncRuntimeState(
            recentHosts = listOf(SyncRecentHostInfo("", "http://192.168.1.10:58080/", 100L)),
        )

        assertEquals(
            listOf(SyncHostEntry("http://192.168.1.10:58080", "http://192.168.1.10:58080")),
            syncHostEntries(state),
        )
    }

    @Test
    fun recentHostCanReconnectWithoutPin() {
        val state = SyncRuntimeState(
            hostUrl = "http://192.168.1.20:58080",
            token = "token-b",
            recentHosts = listOf(
                SyncRecentHostInfo("书房电脑", "http://192.168.1.10:58080/", 100L),
            ),
        )

        assertTrue(state.hasStoredPairing("http://192.168.1.20:58080"))
        assertTrue(state.hasStoredPairing("http://192.168.1.10:58080"))
        assertFalse(state.hasStoredPairing("http://192.168.1.30:58080"))
        assertFalse(state.copy(token = "").hasStoredPairing("http://192.168.1.20:58080"))
    }

    @Test
    fun scanButtonShowsIdleScanningAndEmptyStates() {
        assertEquals("扫描主机", syncScanButtonText(discovering = false, discoveryAttempted = false, hasHosts = false))
        assertEquals("正在扫描局域网…", syncScanButtonText(discovering = true, discoveryAttempted = false, hasHosts = false))
        assertEquals("未发现主机，点击重新扫描", syncScanButtonText(discovering = false, discoveryAttempted = true, hasHosts = false))
        assertEquals("扫描主机", syncScanButtonText(discovering = false, discoveryAttempted = true, hasHosts = true))
        assertEquals("正在扫描局域网…", syncScanButtonText(discovering = true, discoveryAttempted = true, hasHosts = true))
    }

    @Test
    fun pairedHostCanReconnectWithoutPin() {
        val paired = SyncRuntimeState(
            enabled = false,
            hostUrl = "http://192.168.1.10:58080",
            token = "token",
        )

        assertFalse(paired.isConnectedTo(paired.hostUrl))
        assertTrue(paired.isPairedTo(paired.hostUrl))
        assertFalse(paired.copy(token = "").isPairedTo(paired.hostUrl))
    }
}