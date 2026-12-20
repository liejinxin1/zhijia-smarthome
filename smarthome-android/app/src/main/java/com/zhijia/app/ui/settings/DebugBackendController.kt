package com.zhijia.app.ui.settings

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import com.zhijia.app.R
import com.zhijia.app.data.lab.BackendMode
import com.zhijia.app.data.lab.MqttConnectionStatus
import com.zhijia.app.di.AppGraph
import androidx.compose.runtime.collectAsState
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

data class DebugBackendUiState(
    val backendMode: BackendMode,
    val onBackendMode: (BackendMode) -> Unit,
    val httpPort: String,
    val onHttpPort: (String) -> Unit,
    val labHost: String,
    val onLabHost: (String) -> Unit,
    val mqttPort: String,
    val onMqttPort: (String) -> Unit,
    val apiBasePreview: String,
    val backendApplied: Boolean,
    val mqttStatusBanner: String?,
    val showLabStripOnAuth: Boolean,
    /** 若宿主机/端口有未应用的修改，立即写入并重建后端（离开页面前调用） */
    val flushPendingLabFieldChanges: () -> Unit,
)

/** 在可编辑实验室字段的页面离开 composition 时，补应用未过防抖的修改 */
@Composable
fun DebugBackendFlushOnDispose(
    onFlush: () -> Unit,
) {
    val flush = rememberUpdatedState(onFlush)
    DisposableEffect(Unit) {
        onDispose { flush.value() }
    }
}

@Composable
fun DebugBackendFlushOnDispose(debugBackend: DebugBackendUiState) {
    DebugBackendFlushOnDispose(onFlush = debugBackend.flushPendingLabFieldChanges)
}

@Composable
fun rememberDebugBackendUiState(
    graph: AppGraph,
    snackbarHostState: SnackbarHostState? = null,
): DebugBackendUiState {
    val scope = rememberCoroutineScope()
    var backendMode by remember { mutableStateOf(graph.debugBackend.getMode()) }
    var httpPort by remember { mutableStateOf(graph.debugBackend.getHttpPort().toString()) }
    var labHost by remember { mutableStateOf(graph.debugBackend.getLabHost()) }
    var mqttPort by remember { mutableStateOf(graph.debugBackend.getMqttPort().toString()) }
    var backendApplied by remember { mutableStateOf(false) }
    /** 用户改过实验室字段后才做防抖应用，避免仅切换到「我的」就重建后端 */
    var pendingLabFieldApply by remember { mutableStateOf(false) }
    val mqttStatus by graph.mqttHub.connectionStatus.collectAsState(initial = MqttConnectionStatus.Idle)
    val backendAppliedMsg = stringResource(R.string.settings_backend_applied)
    val mqttBannerText = stringResource(R.string.mqtt_disconnected_banner)
    val graphHolder = rememberUpdatedState(graph)
    val pendingHolder = rememberUpdatedState(pendingLabFieldApply)
    val flushPendingLabFieldChanges: () -> Unit = remember {
        {
            if (pendingHolder.value) {
                graphHolder.value.applyDebugBackendChange()
                pendingLabFieldApply = false
                backendApplied = true
            }
        }
    }
    val flushOnScopeExit = rememberUpdatedState(flushPendingLabFieldChanges)
    DisposableEffect(Unit) {
        onDispose { flushOnScopeExit.value() }
    }

    LaunchedEffect(httpPort, labHost, mqttPort, pendingLabFieldApply) {
        if (!pendingLabFieldApply) return@LaunchedEffect
        delay(700)
        graph.applyDebugBackendChange()
        backendApplied = true
        pendingLabFieldApply = false
        snackbarHostState?.let { host ->
            scope.launch { host.showSnackbar(backendAppliedMsg) }
        }
    }

    val mqttBanner = if (
        graph.usesLocalFakeCloud &&
        mqttStatus != MqttConnectionStatus.Connected &&
        mqttStatus != MqttConnectionStatus.Idle
    ) {
        mqttBannerText
    } else {
        null
    }

    return DebugBackendUiState(
        backendMode = backendMode,
        onBackendMode = { mode ->
            backendMode = mode
            graph.debugBackend.setMode(mode)
            graph.applyDebugBackendChange()
            backendApplied = true
            snackbarHostState?.let { host ->
                scope.launch { host.showSnackbar(backendAppliedMsg) }
            }
        },
        httpPort = httpPort,
        onHttpPort = { text ->
            httpPort = text
            text.toIntOrNull()?.let { graph.debugBackend.setHttpPort(it) }
            pendingLabFieldApply = true
        },
        labHost = labHost,
        onLabHost = { text ->
            labHost = text
            graph.debugBackend.setLabHost(text)
            pendingLabFieldApply = true
        },
        mqttPort = mqttPort,
        onMqttPort = { text ->
            mqttPort = text
            text.toIntOrNull()?.let { graph.debugBackend.setMqttPort(it) }
            pendingLabFieldApply = true
        },
        apiBasePreview = graph.currentApiBaseUrl(),
        backendApplied = backendApplied,
        mqttStatusBanner = mqttBanner,
        showLabStripOnAuth = backendMode == BackendMode.LOCAL_FAKE_CLOUD,
        flushPendingLabFieldChanges = flushPendingLabFieldChanges,
    )
}
