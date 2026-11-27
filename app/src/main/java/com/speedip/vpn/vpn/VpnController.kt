package com.speedip.vpn.vpn

import android.content.Context
import com.wireguard.android.backend.GoBackend
import com.wireguard.android.backend.Statistics
import com.wireguard.android.backend.Tunnel
import com.wireguard.config.Config
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.withContext

class SpeedIpTunnel(
    private val onStateChanged: (Tunnel.State) -> Unit
) : Tunnel {
    override fun getName(): String = "SpeedIP-WARP"

    override fun onStateChange(newState: Tunnel.State) {
        onStateChanged(newState)
    }
}

class VpnController(context: Context) {
    private val backend = GoBackend(context.applicationContext)

    private val _tunnelState = MutableStateFlow(Tunnel.State.DOWN)
    val tunnelState: StateFlow<Tunnel.State> = _tunnelState

    private val tunnel = SpeedIpTunnel { state ->
        _tunnelState.value = state
    }

    suspend fun connect(config: Config): Unit = withContext(Dispatchers.IO) {
        backend.setState(tunnel, Tunnel.State.UP, config)
        _tunnelState.value = Tunnel.State.UP
    }

    suspend fun disconnect(): Unit = withContext(Dispatchers.IO) {
        try {
            backend.setState(tunnel, Tunnel.State.DOWN, null)
        } finally {
            _tunnelState.value = Tunnel.State.DOWN
        }
    }

    fun getStatistics(): Statistics? {
        return try {
            if (_tunnelState.value == Tunnel.State.UP) {
                backend.getStatistics(tunnel)
            } else {
                null
            }
        } catch (_: Exception) {
            null
        }
    }
}
