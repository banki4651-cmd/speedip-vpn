package com.speedip.vpn.model

enum class VpnStatus {
    DISCONNECTED,
    SCANNING,
    CONNECTING,
    CONNECTED,
    ERROR
}

data class EndpointCandidate(
    val ip: String,
    val port: Int,
    val latencyMs: Long? = null,
    val label: String = "Cloudflare Anycast"
) {
    val address: String get() = "$ip:$port"
}

data class IpInfo(
    val ip: String = "---",
    val country: String = "---",
    val city: String = "",
    val isp: String = ""
)

data class WarpAccount(
    val privateKey: String,
    val publicKey: String,
    val peerPublicKey: String,
    val v4Address: String,
    val v6Address: String
)

data class TrafficMetrics(
    val rxBytes: Long = 0L,
    val txBytes: Long = 0L,
    val rxSpeedBps: Long = 0L,
    val txSpeedBps: Long = 0L
)
