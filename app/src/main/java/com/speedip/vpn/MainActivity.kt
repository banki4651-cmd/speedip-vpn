package com.speedip.vpn

import android.Manifest
import android.app.Activity
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.core.content.ContextCompat
import com.speedip.vpn.ui.MainScreen
import com.speedip.vpn.ui.SpeedIpViewModel

class MainActivity : ComponentActivity() {
    private val viewModel: SpeedIpViewModel by viewModels()

    private val vpnPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            viewModel.connect()
        }
    }

    private val notificationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { _ -> }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(
                    this,
                    Manifest.permission.POST_NOTIFICATIONS
                ) != PackageManager.PERMISSION_GRANTED
            ) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }

        setContent {
            val state by viewModel.uiState.collectAsState()
            MaterialTheme(colorScheme = darkColorScheme()) {
                MainScreen(
                    state = state,
                    onToggleConnect = {
                        val prepareIntent = viewModel.prepareVpnIntent()
                        if (prepareIntent != null) {
                            vpnPermissionLauncher.launch(prepareIntent)
                        } else {
                            viewModel.toggleConnection()
                        }
                    },
                    onRefreshIp = { viewModel.refreshIpInfo() },
                    onScanEndpoints = { viewModel.scanEndpoints() },
                    onSelectEndpoint = { ep -> viewModel.selectEndpoint(ep) },
                    onUpdateCustomConfig = { text -> viewModel.updateCustomConfig(text) },
                    onSetUseCustomConfig = { enabled -> viewModel.setUseCustomConfig(enabled) }
                )
            }
        }
    }
}
