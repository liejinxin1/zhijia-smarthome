package com.zhijia.app.ui.profile

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.zhijia.app.data.lab.BackendMode
import com.zhijia.app.di.LocalAppGraph
import com.zhijia.app.ui.settings.SettingsScreen
import com.zhijia.app.ui.settings.rememberDebugBackendUiState

@Composable
fun ProfileScreen(
    homeName: String,
    accountLabel: String,
    snackbarHostState: SnackbarHostState,
    onOpenAccount: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val graph = LocalAppGraph.current
    var simulatedDevices by remember { mutableStateOf(graph.simulator.isEnabled()) }
    val debugBackend = rememberDebugBackendUiState(graph, snackbarHostState)
    SettingsScreen(
        homeName = homeName,
        accountLabel = accountLabel,
        simulatedDevices = simulatedDevices,
        onSimulatedDevices = { enabled ->
            simulatedDevices = enabled
            graph.simulator.setEnabled(enabled)
        },
        onOpenAccount = onOpenAccount,
        backendMode = debugBackend.backendMode,
        onBackendMode = debugBackend.onBackendMode,
        httpPort = debugBackend.httpPort,
        onHttpPort = debugBackend.onHttpPort,
        labHost = debugBackend.labHost,
        onLabHost = debugBackend.onLabHost,
        mqttPort = debugBackend.mqttPort,
        onMqttPort = debugBackend.onMqttPort,
        apiBasePreview = debugBackend.apiBasePreview,
        backendApplied = debugBackend.backendApplied,
        mqttStatusBanner = debugBackend.mqttStatusBanner,
        screenTitleRes = com.zhijia.app.R.string.tab_profile,
        screenSubtitleRes = com.zhijia.app.R.string.profile_subtitle,
        modifier = modifier,
    )
}