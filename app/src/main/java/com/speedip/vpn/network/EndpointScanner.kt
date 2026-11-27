package com.speedip.vpn.network

import com.speedip.vpn.model.EndpointCandidate
import com.speedip.vpn.model.WarpAccount
import com.wireguard.config.Config
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import java.io.BufferedReader
import java.io.StringReader
import java.net.InetSocketAddress
import java.net.Socket

object EndpointScanner {

    val defaultEndpoints: List<EndpointCandidate> = listOf(
        EndpointCandidate("162.159.192.1", 2408, label = "Cloudflare Edge #1"),
        EndpointCandidate("162.159.192.8", 500, label = "Cloudflare Edge #2"),
        EndpointCandidate("162.159.193.1", 2408, label = "Cloudflare Edge #3"),
        EndpointCandidate("162.159.193.10", 4500, label = "Cloudflare Edge #4"),
        EndpointCandidate("162.159.195.1", 1701, label = "Cloudflare Edge #5"),
        EndpointCandidate("188.114.96.1", 2408, label = "Cloudflare EU/Anycast #1"),
        EndpointCandidate("188.114.96.3", 890, label = "Cloudflare EU/Anycast #2"),
        EndpointCandidate("188.114.97.1", 908, label = "Cloudflare EU/Anycast #3"),
        EndpointCandidate("188.114.98.1", 942, label = "Cloudflare EU/Anycast #4"),
        EndpointCandidate("188.114.99.1", 2408, label = "Cloudflare EU/Anycast #5"),
        EndpointCandidate("162.159.192.175", 1002, label = "Cloudflare Fast #6"),
        EndpointCandidate("188.114.96.110", 7156, label = "Cloudflare Fast #7")
    )

    suspend fun scanFastestEndpoints(
        candidates: List<EndpointCandidate> = defaultEndpoints
    ): List<EndpointCandidate> = withContext(Dispatchers.IO) {
        coroutineScope {
            candidates.map { candidate ->
                async {
                    val latency = measureLatencyMs(candidate.ip, candidate.port)
                    candidate.copy(latencyMs = latency)
                }
            }.awaitAll().sortedWith(compareBy<EndpointCandidate> { it.latencyMs ?: Long.MAX_VALUE })
        }
    }

    private fun measureLatencyMs(ip: String, port: Int): Long? {
        // Measure TCP/ICMP reachability latency as a fast heuristic for Anycast routing speed
        val portsToProbe = listOf(443, 80, port)
        for (probePort in portsToProbe) {
            val start = System.nanoTime()
            try {
                Socket().use { socket ->
                    socket.connect(InetSocketAddress(ip, probePort), 1500)
                    val elapsed = (System.nanoTime() - start) / 1_000_000L
                    return elapsed.coerceAtLeast(1L)
                }
            } catch (_: Exception) {
                // Try next port
            }
        }
        return null
    }

    fun buildWarpConfigText(account: WarpAccount, endpoint: EndpointCandidate): String {
        return """
            [Interface]
            PrivateKey = ${account.privateKey}
            Address = ${account.v4Address}, ${account.v6Address}
            DNS = 1.1.1.1, 1.0.0.1
            MTU = 1280

            [Peer]
            PublicKey = ${account.peerPublicKey}
            AllowedIPs = 0.0.0.0/0, ::/0
            Endpoint = ${endpoint.address}
            PersistentKeepalive = 25
        """.trimIndent()
    }

    fun parseConfig(configText: String): Config {
        return Config.parse(BufferedReader(StringReader(configText)))
    }
}
