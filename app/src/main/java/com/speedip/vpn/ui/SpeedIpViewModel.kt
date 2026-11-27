package com.speedip.vpn.ui

import android.app.Application
import android.content.Intent
import android.net.VpnService
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.speedip.vpn.model.EndpointCandidate
import com.speedip.vpn.model.IpInfo
import com.speedip.vpn.model.TrafficMetrics
import com.speedip.vpn.model.VpnStatus
import com.speedip.vpn.network.EndpointScanner
import com.speedip.vpn.network.WarpApi
import com.speedip.vpn.vpn.VpnController
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class SpeedIpUiState(
    val status: VpnStatus = VpnStatus.DISCONNECTED,
    val statusMessage: String = "آماده اتصال پرسرعت",
    val ipInfo: IpInfo = IpInfo(),
    val isRefreshingIp: Boolean = false,
    val endpoints: List<EndpointCandidate> = EndpointScanner.defaultEndpoints,
    val selectedEndpoint: EndpointCandidate = EndpointScanner.defaultEndpoints.first(),
    val isScanning: Boolean = false,
    val traffic: TrafficMetrics = TrafficMetrics(),
    val customConfigText: String = "",
    val useCustomConfig: Boolean = false,
    val errorMessage: String? = null
)

class SpeedIpViewModel(application: Application) : AndroidViewModel(application) {
    private val vpnController = VpnController(application)

    private val _uiState = MutableStateFlow(SpeedIpUiState())
    val uiState: StateFlow<SpeedIpUiState> = _uiState.asStateFlow()

    private var statsJob: Job? = null
    private var lastRx = 0L
    private var lastTx = 0L

    init {
        refreshIpInfo()
    }

    fun prepareVpnIntent(): Intent? {
        return VpnService.prepare(getApplication())
    }

    fun refreshIpInfo() {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isRefreshingIp = true)
            val info = WarpApi.fetchPublicIpInfo()
            _uiState.value = _uiState.value.copy(ipInfo = info, isRefreshingIp = false)
        }
    }

    fun scanEndpoints() {
        if (_uiState.value.isScanning) return
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(
                isScanning = true,
                statusMessage = "در حال تست سرعت سرورها..."
            )
            val sorted = EndpointScanner.scanFastestEndpoints()
            val fastest = sorted.firstOrNull() ?: _uiState.value.selectedEndpoint
            _uiState.value = _uiState.value.copy(
                endpoints = sorted,
                selectedEndpoint = fastest,
                isScanning = false,
                statusMessage = if (_uiState.value.status == VpnStatus.CONNECTED) {
                    "متصل به ${fastest.ip}"
                } else {
                    "سریع‌ترین سرور انتخاب شد (${fastest.latencyMs ?: "--"} ms)"
                }
            )
        }
    }

    fun selectEndpoint(endpoint: EndpointCandidate) {
        val wasConnected = _uiState.value.status == VpnStatus.CONNECTED
        _uiState.value = _uiState.value.copy(
            selectedEndpoint = endpoint,
            useCustomConfig = false
        )
        if (wasConnected) {
            reconnect()
        }
    }

    fun updateCustomConfig(text: String) {
        _uiState.value = _uiState.value.copy(customConfigText = text)
    }

    fun setUseCustomConfig(enabled: Boolean) {
        _uiState.value = _uiState.value.copy(useCustomConfig = enabled)
    }

    fun toggleConnection() {
        when (_uiState.value.status) {
            VpnStatus.CONNECTED, VpnStatus.CONNECTING, VpnStatus.SCANNING -> disconnect()
            VpnStatus.DISCONNECTED, VpnStatus.ERROR -> connect()
        }
    }

    fun connect() {
        viewModelScope.launch {
            try {
                _uiState.value = _uiState.value.copy(
                    errorMessage = null,
                    status = VpnStatus.SCANNING,
                    statusMessage = "پیدا کردن سریع‌ترین آی‌پی..."
                )

                val config = if (_uiState.value.useCustomConfig && _uiState.value.customConfigText.isNotBlank()) {
                    _uiState.value.copy(status = VpnStatus.CONNECTING, statusMessage = "در حال اتصال با کانفیگ دلخواه...")
                    EndpointScanner.parseConfig(_uiState.value.customConfigText)
                } else {
                    // Auto-scan if latencies haven't been measured yet
                    val endpoint = if (_uiState.value.endpoints.all { it.latencyMs == null }) {
                        val sorted = EndpointScanner.scanFastestEndpoints()
                        val fastest = sorted.firstOrNull() ?: _uiState.value.selectedEndpoint
                        _uiState.value = _uiState.value.copy(
                            endpoints = sorted,
                            selectedEndpoint = fastest
                        )
                        fastest
                    } else {
                        _uiState.value.selectedEndpoint
                    }

                    _uiState.value = _uiState.value.copy(
                        status = VpnStatus.CONNECTING,
                        statusMessage = "دریافت کلید WARP و اتصال به ${endpoint.ip}..."
                    )
                    val account = WarpApi.getOrRegisterWarpAccount(getApplication())
                    val confText = EndpointScanner.buildWarpConfigText(account, endpoint)
                    EndpointScanner.parseConfig(confText)
                }

                vpnController.connect(config)
                _uiState.value = _uiState.value.copy(
                    status = VpnStatus.CONNECTED,
                    statusMessage = if (_uiState.value.useCustomConfig) {
                        "متصل (کانفیگ دلخواه)"
                    } else {
                        "متصل به ${_uiState.value.selectedEndpoint.ip}"
                    }
                )
                startTrafficMonitor()
                delay(1200)
                refreshIpInfo()
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(
                    status = VpnStatus.ERROR,
                    statusMessage = "خطا در اتصال",
                    errorMessage = e.localizedMessage ?: "اتصال برقرار نشد"
                )
            }
        }
    }

    fun disconnect() {
        viewModelScope.launch {
            statsJob?.cancel()
            statsJob = null
            vpnController.disconnect()
            lastRx = 0L
            lastTx = 0L
            _uiState.value = _uiState.value.copy(
                status = VpnStatus.DISCONNECTED,
                statusMessage = "قطع شد",
                traffic = TrafficMetrics()
            )
            delay(800)
            refreshIpInfo()
        }
    }

    private fun reconnect() {
        viewModelScope.launch {
            statsJob?.cancel()
            vpnController.disconnect()
            connect()
        }
    }

    private fun startTrafficMonitor() {
        statsJob?.cancel()
        lastRx = 0L
        lastTx = 0L
        statsJob = viewModelScope.launch {
            while (_uiState.value.status == VpnStatus.CONNECTED) {
                val stats = vpnController.getStatistics()
                if (stats != null) {
                    val rx = stats.totalRx()
                    val tx = stats.totalTx()
                    val rxSpeed = if (lastRx > 0L) (rx - lastRx).coerceAtLeast(0L) else 0L
                    val txSpeed = if (lastTx > 0L) (tx - lastTx).coerceAtLeast(0L) else 0L
                    lastRx = rx
                    lastTx = tx
                    _uiState.value = _uiState.value.copy(
                        traffic = TrafficMetrics(
                            rxBytes = rx,
                            txBytes = tx,
                            rxSpeedBps = rxSpeed,
                            txSpeedBps = txSpeed
                        )
                    )
                }
                delay(1000)
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        statsJob?.cancel()
    }
}
