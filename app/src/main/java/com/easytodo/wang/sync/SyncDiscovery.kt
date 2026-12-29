package com.easytodo.wang.sync

import android.content.Context
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.net.wifi.WifiManager
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.Inet4Address
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.NetworkInterface
import java.net.SocketTimeoutException
import java.net.URLDecoder
import java.util.Collections
import java.util.concurrent.CopyOnWriteArrayList
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json

/** 每个网卡的本机 IPv4 地址与其子网广播地址。 */
internal data class UdpBroadcastTarget(val localAddress: Inet4Address, val broadcastAddress: Inet4Address)

/** 从网卡地址对里提取 IPv4 子网广播目标，跳过 IPv6、缺失广播地址和重复项。 */
internal fun interfaceBroadcastTargets(
    addresses: List<Pair<InetAddress, InetAddress?>>,
): List<UdpBroadcastTarget> = addresses.mapNotNull { (local, broadcast) ->
    if (local is Inet4Address && broadcast is Inet4Address) {
        UdpBroadcastTarget(local, broadcast)
    } else {
        null
    }
}.distinctBy { it.localAddress to it.broadcastAddress }

/** 按 IPv4 地址和前缀长度计算子网广播地址；/31、/32 等无广播地址的网段返回 null。 */
internal fun subnetBroadcast(local: Inet4Address, prefixLength: Int): Inet4Address? {
    if (prefixLength !in 1..30) return null
    val address = local.address.fold(0) { acc, byte -> (acc shl 8) or (byte.toInt() and 0xFF) }
    val mask = (-1) shl (32 - prefixLength)
    val broadcast = address or mask.inv()
    val bytes = byteArrayOf(
        (broadcast ushr 24).toByte(),
        (broadcast ushr 16).toByte(),
        (broadcast ushr 8).toByte(),
        broadcast.toByte(),
    )
    return InetAddress.getByAddress(bytes) as? Inet4Address
}

private fun localBroadcastTargets(): List<UdpBroadcastTarget> {
    val interfaces = runCatching { Collections.list(NetworkInterface.getNetworkInterfaces()) }
        .getOrDefault(emptyList())
    val pairs = mutableListOf<Pair<InetAddress, InetAddress?>>()
    interfaces.forEach { iface ->
        val up = runCatching { iface.isUp }.getOrDefault(false)
        val loopback = runCatching { iface.isLoopback }.getOrDefault(false)
        if (!up || loopback) return@forEach
        runCatching { iface.interfaceAddresses }.getOrDefault(emptyList()).forEach { address ->
            val broadcast = address.broadcast
                ?: (address.address as? Inet4Address)?.let { subnetBroadcast(it, address.networkPrefixLength.toInt()) }
            pairs += address.address to broadcast
        }
    }
    return interfaceBroadcastTargets(pairs)
}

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
            val nonce = SyncCrypto.randomBase64(16)
            val payload = json.encodeToString(DiscoveryRequest(clientNonce = nonce)).toByteArray()
            val globalBroadcast = InetAddress.getByName(GLOBAL_BROADCAST_ADDRESS)
            val sockets = mutableListOf<DatagramSocket>()
            val found = mutableListOf<SyncCandidate>()
            val buffer = ByteArray(4096)
            try {
                // 手机开热点时默认网络仍是蜂窝网络，255.255.255.255 可能从蜂窝口发出；
                // 逐网卡绑定本机地址并发送子网广播，才能到达热点下的电脑。
                val wildcard = openDiscoverySocket(null)
                if (wildcard != null) {
                    sockets += wildcard
                    sendDiscovery(wildcard, payload, globalBroadcast, port)
                }
                localBroadcastTargets().forEach { target ->
                    val socket = openDiscoverySocket(target.localAddress) ?: return@forEach
                    sockets += socket
                    sendDiscovery(socket, payload, target.broadcastAddress, port)
                    if (target.broadcastAddress != globalBroadcast) {
                        sendDiscovery(socket, payload, globalBroadcast, port)
                    }
                }
                if (sockets.isEmpty()) return@withContext emptyList()
                val deadline = System.currentTimeMillis() + timeoutMs
                while (System.currentTimeMillis() < deadline) {
                    sockets.forEach { socket ->
                        val packet = DatagramPacket(buffer, buffer.size)
                        try {
                            socket.receive(packet)
                        } catch (_: SocketTimeoutException) {
                            return@forEach
                        } catch (_: Exception) {
                            return@forEach
                        }
                        parseOffer(packet, nonce)?.let(found::add)
                    }
                }
            } finally {
                sockets.forEach { runCatching { it.close() } }
            }
            found.distinctBy { listOf(it.storeId, it.deviceId, it.hostUrl) }
        }

    private fun openDiscoverySocket(localAddress: InetAddress?): DatagramSocket? = runCatching {
        DatagramSocket(null).apply {
            reuseAddress = true
            broadcast = true
            soTimeout = UDP_SOCKET_TIMEOUT_MS
            bind(if (localAddress != null) InetSocketAddress(localAddress, 0) else InetSocketAddress(0))
        }
    }.getOrNull()

    private fun sendDiscovery(socket: DatagramSocket, payload: ByteArray, address: InetAddress, port: Int) {
        runCatching { socket.send(DatagramPacket(payload, payload.size, address, port)) }
    }

    private fun parseOffer(packet: DatagramPacket, nonce: String): SyncCandidate? {
        val text = String(packet.data, packet.offset, packet.length, Charsets.UTF_8)
        val offer = runCatching { json.decodeFromString<DiscoveryOffer>(text) }.getOrNull() ?: return null
        if (offer.magic != DISCOVERY_MAGIC || offer.type != "OFFER") return null
        if (offer.ver != PROTOCOL_VERSION) return null
        if (offer.clientNonce.isNotEmpty() && offer.clientNonce != nonce) return null
        if (offer.deviceId.isBlank() || offer.httpPort <= 0) return null
        val ip = packet.address?.hostAddress ?: return null
        return SyncCandidate(
            deviceId = offer.deviceId,
            deviceName = offer.deviceName,
            storeId = offer.storeId,
            hostUrl = "http://$ip:${offer.httpPort}",
            source = "UDP",
        )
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

    private companion object {
        const val GLOBAL_BROADCAST_ADDRESS = "255.255.255.255"
        const val UDP_SOCKET_TIMEOUT_MS = 250
    }
}
