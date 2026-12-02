package com.easytodo.wang.sync

import android.content.Context
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.net.wifi.WifiManager
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.net.SocketTimeoutException
import java.net.URLDecoder
import java.util.concurrent.CopyOnWriteArrayList
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json

/** mDNS 与 UDP 广播发现；只产出候选，不直接视为可信主机，连上前仍需 pair/health 校验。 */
internal class SyncDiscovery(context: Context) {
    private val appContext = context.applicationContext
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    suspend fun discover(
        discoveryPort: Int = DEFAULT_DISCOVERY_PORT,
        timeoutMs: Long = 3000L,
    ): List<SyncCandidate> = coroutineScope {
        val udp = async { runCatching { udpCandidates(discoveryPort, timeoutMs) }.getOrDefault(emptyList()) }
        val mdns = async { runCatching { mdnsCandidates(timeoutMs) }.getOrDefault(emptyList()) }
        (udp.await() + mdns.await())
            .filter { it.hostUrl.isNotBlank() }
            .distinctBy { listOf(it.storeId, it.deviceId, it.hostUrl) }
    }

    private suspend fun udpCandidates(port: Int, timeoutMs: Long): List<SyncCandidate> =
        withContext(Dispatchers.IO) {
            val socket = DatagramSocket()
            socket.broadcast = true
            socket.soTimeout = 300
            val nonce = SyncCrypto.randomBase64(16)
            val payload = json.encodeToString(DiscoveryRequest(clientNonce = nonce)).toByteArray()
            socket.send(DatagramPacket(payload, payload.size, InetAddress.getByName("255.255.255.255"), port))
            val deadline = System.currentTimeMillis() + timeoutMs
            val found = mutableListOf<SyncCandidate>()
            val buffer = ByteArray(4096)
            try {
                while (System.currentTimeMillis() < deadline) {
                    val packet = DatagramPacket(buffer, buffer.size)
                    try {
                        socket.receive(packet)
                    } catch (_: SocketTimeoutException) {
                        continue
                    }
                    val text = String(packet.data, 0, packet.length, Charsets.UTF_8)
                    val offer = runCatching { json.decodeFromString<DiscoveryOffer>(text) }.getOrNull() ?: continue
                    if (offer.magic != DISCOVERY_MAGIC || offer.type != "OFFER") continue
                    if (offer.ver != PROTOCOL_VERSION) continue
                    if (offer.clientNonce.isNotEmpty() && offer.clientNonce != nonce) continue
                    if (offer.deviceId.isBlank() || offer.httpPort <= 0) continue
                    val ip = packet.address?.hostAddress ?: continue
                    found += SyncCandidate(
                        deviceId = offer.deviceId,
                        deviceName = offer.deviceName,
                        storeId = offer.storeId,
                        hostUrl = "http://$ip:${offer.httpPort}",
                        source = "UDP",
                    )
                }
            } finally {
                socket.close()
            }
            found
        }

    @Suppress("DEPRECATION")
    private suspend fun mdnsCandidates(timeoutMs: Long): List<SyncCandidate> = withContext(Dispatchers.IO) {
        val nsd = appContext.getSystemService(Context.NSD_SERVICE) as? NsdManager
            ?: return@withContext emptyList()
        val wifi = appContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
        val lock = wifi?.createMulticastLock("easytodo-sync")?.apply {
            setReferenceCounted(false)
            runCatching { acquire() }
        }
        val results = CopyOnWriteArrayList<SyncCandidate>()
        val listener = object : NsdManager.DiscoveryListener {
            override fun onDiscoveryStarted(serviceType: String) = Unit
            override fun onStartDiscoveryFailed(serviceType: String, errorCode: Int) {
                runCatching { nsd.stopServiceDiscovery(this) }
            }
            override fun onStopDiscoveryFailed(serviceType: String, errorCode: Int) = Unit
            override fun onDiscoveryStopped(serviceType: String) = Unit
            override fun onServiceLost(serviceInfo: NsdServiceInfo) = Unit
            override fun onServiceFound(serviceInfo: NsdServiceInfo) {
                if (!serviceInfo.serviceType.startsWith(MDNS_SERVICE_TYPE)) return
                runCatching {
                    nsd.resolveService(serviceInfo, object : NsdManager.ResolveListener {
                        override fun onResolveFailed(info: NsdServiceInfo, errorCode: Int) = Unit
                        override fun onServiceResolved(info: NsdServiceInfo) {
                            candidateFrom(info)?.let(results::add)
                        }
                    })
                }
            }
        }
        try {
            nsd.discoverServices(MDNS_SERVICE_TYPE, NsdManager.PROTOCOL_DNS_SD, listener)
            delay(timeoutMs)
        } catch (_: Exception) {
            Unit
        } finally {
            runCatching { nsd.stopServiceDiscovery(listener) }
            runCatching { lock?.release() }
        }
        results.toList()
    }

    private fun candidateFrom(info: NsdServiceInfo): SyncCandidate? {
        val host = info.host?.hostAddress ?: return null
        val port = info.port
        if (port <= 0) return null
        val attributes = info.attributes.orEmpty()
        fun attr(key: String): String? = attributes[key]?.toString(Charsets.UTF_8)
        val deviceId = attr("id") ?: info.serviceName
        val deviceName = attr("name")?.let { runCatching { URLDecoder.decode(it, "UTF-8") }.getOrDefault(it) }
            ?: info.serviceName
        val storeId = attr("store").orEmpty()
        val version = attr("ver")?.toIntOrNull()
        if (version != null && version != PROTOCOL_VERSION) return null
        return SyncCandidate(
            deviceId = deviceId,
            deviceName = deviceName,
            storeId = storeId,
            hostUrl = "http://$host:$port",
            source = "mDNS",
        )
    }
}