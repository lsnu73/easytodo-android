package com.easytodo.wang.ui

import com.easytodo.wang.sync.SyncCandidate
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
    fun connectedRequiresEnabledTokenAndMatchingHost() {
        val connected = SyncRuntimeState(
            enabled = true,
            hostUrl = "http://192.168.1.10:58080",
            token = "token",
        )
        assertTrue(connected.isConnectedTo("http://192.168.1.10:58080/"))
        assertFalse(connected.isConnectedTo("http://192.168.1.11:58080"))
        assertFalse(connected.copy(enabled = false).isConnectedTo("http://192.168.1.10:58080"))
        assertFalse(connected.copy(token = "").isConnectedTo("http://192.168.1.10:58080"))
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