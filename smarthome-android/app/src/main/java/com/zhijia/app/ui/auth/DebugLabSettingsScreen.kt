package com.zhijia.app.ui.auth

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.zhijia.app.R
import com.zhijia.app.di.LocalAppGraph
import com.zhijia.app.ui.settings.DebugBackendFlushOnDispose
import com.zhijia.app.ui.settings.DebugBackendPanel
import com.zhijia.app.ui.settings.DebugBackendUiState
import com.zhijia.app.ui.theme.ZhijiaButton

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DebugLabSettingsScreen(
    debugBackend: DebugBackendUiState,
    onBack: () -> Unit,
    onEnterDeviceProgram: (() -> Unit)? = null,
) {
    val graph = LocalAppGraph.current
    DebugBackendFlushOnDispose(debugBackend)
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.auth_debug_lab_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back))
                    }
                },
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(text = stringResource(R.string.auth_debug_lab_subtitle))
            DebugBackendPanel(
                mode = debugBackend.backendMode,
                onMode = debugBackend.onBackendMode,
                httpPort = debugBackend.httpPort,
                onHttpPort = debugBackend.onHttpPort,
                labHost = debugBackend.labHost,
                onLabHost = debugBackend.onLabHost,
                mqttPort = debugBackend.mqttPort,
                onMqttPort = debugBackend.onMqttPort,
                apiBasePreview = debugBackend.apiBasePreview,
                backendApplied = debugBackend.backendApplied,
                mqttStatusBanner = debugBackend.mqttStatusBanner,
            )
            if (onEnterDeviceProgram != null) {
                Text(text = stringResource(R.string.device_program_lab_intro))
                ZhijiaButton(onClick = {
                    graph.enterDeviceProgramMode()
                    onEnterDeviceProgram()
                }) {
                    Text(stringResource(R.string.device_program_enter))
                }
            }
        }
    }
}
