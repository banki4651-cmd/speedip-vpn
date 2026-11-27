package com.speedip.vpn.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.speedip.vpn.model.EndpointCandidate
import com.speedip.vpn.model.VpnStatus

@Composable
fun MainScreen(
    state: SpeedIpUiState,
    onToggleConnect: () -> Unit,
    onRefreshIp: () -> Unit,
    onScanEndpoints: () -> Unit,
    onSelectEndpoint: (EndpointCandidate) -> Unit,
    onUpdateCustomConfig: (String) -> Unit,
    onSetUseCustomConfig: (Boolean) -> Unit
) {
    var selectedTab by remember { mutableIntStateOf(0) }

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        Scaffold(
            containerColor = Color(0xFF090D16),
            topBar = {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(horizontal = 20.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color(0xFF0EA5E9).copy(alpha = 0.15f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Bolt,
                                contentDescription = null,
                                tint = Color(0xFF38BDF8)
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = "SpeedIP VPN",
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                fontSize = 18.sp
                            )
                            Text(
                                text = "تغییر آی‌پی پرسرعت WireGuard",
                                color = Color(0xFF94A3B8),
                                fontSize = 12.sp
                            )
                        }
                    }

                    IconButton(onClick = onRefreshIp) {
                        if (state.isRefreshingIp) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                strokeWidth = 2.dp,
                                color = Color(0xFF38BDF8)
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = "بروزرسانی آی‌پی",
                                tint = Color(0xFF94A3B8)
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .padding(horizontal = 16.dp)
            ) {
                // Public IP Card
                IpStatusCard(state = state)

                Spacer(modifier = Modifier.height(16.dp))

                // Connect Button & Traffic Stats
                ConnectionControlCard(
                    state = state,
                    onToggleConnect = onToggleConnect
                )

                if (!state.errorMessage.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Card(
                        colors = CardDefaults.cardColors(containerColor = Color(0xFF7F1D1D).copy(alpha = 0.5f)),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = state.errorMessage,
                            color = Color(0xFFFCA5A5),
                            fontSize = 13.sp,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Mode Tabs: High-Speed Endpoints vs Custom WireGuard Config
                TabRow(
                    selectedTabIndex = selectedTab,
                    containerColor = Color(0xFF111827),
                    contentColor = Color(0xFF38BDF8),
                    modifier = Modifier.clip(RoundedCornerShape(14.dp))
                ) {
                    Tab(
                        selected = selectedTab == 0,
                        onClick = { selectedTab = 0 },
                        text = { Text("سرورهای پرسرعت", fontWeight = FontWeight.SemiBold) }
                    )
                    Tab(
                        selected = selectedTab == 1,
                        onClick = { selectedTab = 1 },
                        text = { Text("کانفیگ دلخواه", fontWeight = FontWeight.SemiBold) }
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                if (selectedTab == 0) {
                    EndpointsSection(
                        endpoints = state.endpoints,
                        selectedEndpoint = state.selectedEndpoint,
                        isScanning = state.isScanning,
                        useCustomConfig = state.useCustomConfig,
                        onScan = onScanEndpoints,
                        onSelect = onSelectEndpoint
                    )
                } else {
                    CustomConfigSection(
                        configText = state.customConfigText,
                        useCustomConfig = state.useCustomConfig,
                        onConfigChange = onUpdateCustomConfig,
                        onToggleUseCustom = onSetUseCustomConfig
                    )
                }
            }
        }
    }
}

@Composable
private fun IpStatusCard(state: SpeedIpUiState) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = Color(0xFF111827))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "آی‌پی فعلی شما",
                    color = Color(0xFF94A3B8),
                    fontSize = 12.sp
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = state.ipInfo.ip,
                    color = Color.White,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace
                )
                val locationLine = listOfNotNull(
                    state.ipInfo.country.takeIf { it.isNotBlank() && it != "---" },
                    state.ipInfo.city.takeIf { it.isNotBlank() },
                    state.ipInfo.isp.takeIf { it.isNotBlank() }
                ).joinToString(" • ")
                if (locationLine.isNotBlank()) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = locationLine,
                        color = Color(0xFF38BDF8),
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            val badgeColor = if (state.status == VpnStatus.CONNECTED) {
                Color(0xFF10B981)
            } else {
                Color(0xFF64748B)
            }
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(badgeColor.copy(alpha = 0.16f))
                    .padding(horizontal = 10.dp, vertical = 6.dp)
            ) {
                Text(
                    text = if (state.status == VpnStatus.CONNECTED) "محافظت‌شده" else "عادی",
                    color = badgeColor,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}

@Composable
private fun ConnectionControlCard(
    state: SpeedIpUiState,
    onToggleConnect: () -> Unit
) {
    val isConnected = state.status == VpnStatus.CONNECTED
    val isBusy = state.status == VpnStatus.CONNECTING || state.status == VpnStatus.SCANNING

    val ringColor by animateColorAsState(
        targetValue = when (state.status) {
            VpnStatus.CONNECTED -> Color(0xFF10B981)
            VpnStatus.CONNECTING, VpnStatus.SCANNING -> Color(0xFFF59E0B)
            VpnStatus.ERROR -> Color(0xFFEF4444)
            VpnStatus.DISCONNECTED -> Color(0xFF38BDF8)
        },
        label = "ringColor"
    )

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = Color(0xFF111827))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(126.dp)
                    .clip(CircleShape)
                    .background(
                        Brush.radialGradient(
                            colors = listOf(
                                ringColor.copy(alpha = 0.25f),
                                ringColor.copy(alpha = 0.05f)
                            )
                        )
                    )
                    .border(3.dp, ringColor, CircleShape)
                    .clickable { onToggleConnect() },
                contentAlignment = Alignment.Center
            ) {
                if (isBusy) {
                    CircularProgressIndicator(
                        color = ringColor,
                        strokeWidth = 3.dp,
                        modifier = Modifier.size(44.dp)
                    )
                } else {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            imageVector = Icons.Rounded.PowerSettingsNew,
                            contentDescription = null,
                            tint = ringColor,
                            modifier = Modifier.size(40.dp)
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = if (isConnected) "قطع اتصال" else "اتصال سریع",
                            color = Color.White,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = state.statusMessage,
                color = Color(0xFFCBD5E1),
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium
            )

            if (isConnected) {
                Spacer(modifier = Modifier.height(14.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    TrafficStatChip(
                        label = "دانلود",
                        speed = formatSpeed(state.traffic.rxSpeedBps),
                        total = formatBytes(state.traffic.rxBytes),
                        color = Color(0xFF38BDF8)
                    )
                    TrafficStatChip(
                        label = "آپلود",
                        speed = formatSpeed(state.traffic.txSpeedBps),
                        total = formatBytes(state.traffic.txBytes),
                        color = Color(0xFFA78BFA)
                    )
                }
            }
        }
    }
}

@Composable
private fun TrafficStatChip(
    label: String,
    speed: String,
    total: String,
    color: Color
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(text = label, color = Color(0xFF94A3B8), fontSize = 12.sp)
        Text(
            text = speed,
            color = color,
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = FontFamily.Monospace
        )
        Text(
            text = "کل: $total",
            color = Color(0xFF64748B),
            fontSize = 11.sp
        )
    }
}

@Composable
private fun EndpointsSection(
    endpoints: List<EndpointCandidate>,
    selectedEndpoint: EndpointCandidate,
    isScanning: Boolean,
    useCustomConfig: Boolean,
    onScan: () -> Unit,
    onSelect: (EndpointCandidate) -> Unit
) {
    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "انتخاب سریع‌ترین آی‌پی (WARP)",
                color = Color(0xFFCBD5E1),
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold
            )
            TextButton(onClick = onScan, enabled = !isScanning) {
                if (isScanning) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp,
                        color = Color(0xFF38BDF8)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                }
                Text(
                    text = if (isScanning) "در حال تست..." else "تست سرعت همه",
                    color = Color(0xFF38BDF8)
                )
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(bottom = 16.dp)
        ) {
            items(endpoints) { ep ->
                val isSelected = !useCustomConfig && ep.ip == selectedEndpoint.ip && ep.port == selectedEndpoint.port
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onSelect(ep) }
                        .then(
                            if (isSelected) {
                                Modifier.border(1.5.dp, Color(0xFF38BDF8), RoundedCornerShape(14.dp))
                            } else {
                                Modifier
                            }
                        ),
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = if (isSelected) Color(0xFF1E293B) else Color(0xFF111827)
                    )
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = ep.address,
                                color = Color.White,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 14.sp
                            )
                            Text(
                                text = ep.label,
                                color = Color(0xFF94A3B8),
                                fontSize = 12.sp
                            )
                        }

                        val pingText = ep.latencyMs?.let { "$it ms" } ?: "--"
                        val pingColor = when {
                            ep.latencyMs == null -> Color(0xFF64748B)
                            ep.latencyMs < 120 -> Color(0xFF10B981)
                            ep.latencyMs < 250 -> Color(0xFFF59E0B)
                            else -> Color(0xFFEF4444)
                        }
                        Text(
                            text = pingText,
                            color = pingColor,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CustomConfigSection(
    configText: String,
    useCustomConfig: Boolean,
    onConfigChange: (String) -> Unit,
    onToggleUseCustom: (Boolean) -> Unit
) {
    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "استفاده از کانفیگ WireGuard دلخواه",
                color = Color(0xFFCBD5E1),
                fontSize = 14.sp
            )
            Switch(
                checked = useCustomConfig,
                onCheckedChange = onToggleUseCustom
            )
        }
        Spacer(modifier = Modifier.height(8.dp))
        OutlinedTextField(
            value = configText,
            onValueChange = onConfigChange,
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            placeholder = {
                Text(
                    "[Interface]\nPrivateKey = ...\nAddress = ...\n\n[Peer]\nPublicKey = ...\nEndpoint = ...",
                    color = Color(0xFF64748B),
                    fontFamily = FontFamily.Monospace,
                    fontSize = 12.sp
                )
            },
            colors = OutlinedTextFieldDefaults.colors(
                focusedTextColor = Color.White,
                unfocusedTextColor = Color(0xFFCBD5E1),
                focusedBorderColor = Color(0xFF38BDF8),
                unfocusedBorderColor = Color(0xFF334155)
            )
        )
        Spacer(modifier = Modifier.height(12.dp))
    }
}

private fun formatSpeed(bps: Long): String {
    return when {
        bps >= 1_000_000 -> String.format("%.1f MB/s", bps / 1_000_000.0)
        bps >= 1_000 -> String.format("%.0f KB/s", bps / 1_000.0)
        else -> "$bps B/s"
    }
}

private fun formatBytes(bytes: Long): String {
    return when {
        bytes >= 1_073_741_824 -> String.format("%.2f GB", bytes / 1_073_741_824.0)
        bytes >= 1_048_576 -> String.format("%.1f MB", bytes / 1_048_576.0)
        bytes >= 1024 -> String.format("%.0f KB", bytes / 1024.0)
        else -> "$bytes B"
    }
}
