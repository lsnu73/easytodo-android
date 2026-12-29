package com.easytodo.wang.sync

import java.net.Inet4Address
import java.net.InetAddress
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SyncDiscoveryTest {
    @Test
    fun interfaceBroadcastTargetsKeepsUniqueIpv4SubnetBroadcasts() {
        val hotspotLocal = InetAddress.getByName("192.168.43.1")
        val hotspotBroadcast = InetAddress.getByName("192.168.43.255")
        val wifiLocal = InetAddress.getByName("192.168.1.20")
        val wifiBroadcast = InetAddress.getByName("192.168.1.255")
        val ipv6 = InetAddress.getByName("::1")

        val targets = interfaceBroadcastTargets(
            listOf(
                hotspotLocal to hotspotBroadcast,
                hotspotLocal to hotspotBroadcast,
                wifiLocal to wifiBroadcast,
                wifiLocal to null,
                ipv6 to ipv6,
            ),
        )

        assertEquals(
            listOf(
                UdpBroadcastTarget(hotspotLocal as Inet4Address, hotspotBroadcast as Inet4Address),
                UdpBroadcastTarget(wifiLocal as Inet4Address, wifiBroadcast as Inet4Address),
            ),
            targets,
        )
    }

    @Test
    fun subnetBroadcastComputesHotspotAndWifiSubnets() {
        assertEquals(
            "192.168.43.255",
            subnetBroadcast(InetAddress.getByName("192.168.43.1") as Inet4Address, 24)?.hostAddress,
        )
        assertEquals(
            "192.168.1.15",
            subnetBroadcast(InetAddress.getByName("192.168.1.10") as Inet4Address, 28)?.hostAddress,
        )
        assertEquals(
            "10.255.255.255",
            subnetBroadcast(InetAddress.getByName("10.0.0.1") as Inet4Address, 8)?.hostAddress,
        )
        assertNull(subnetBroadcast(InetAddress.getByName("192.168.43.1") as Inet4Address, 31))
        assertNull(subnetBroadcast(InetAddress.getByName("192.168.43.1") as Inet4Address, 32))
        assertNull(subnetBroadcast(InetAddress.getByName("192.168.43.1") as Inet4Address, 0))
    }
}
