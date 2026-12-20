package com.zhijia.app.ui.commission

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.zhijia.app.R
import com.zhijia.app.data.api.model.DeviceDetail
import com.zhijia.app.data.model.tsl.ThingSpec
import com.zhijia.app.ui.auth.InlineError
import com.zhijia.app.ui.auth.LoadingButton
import com.zhijia.app.ui.component.tsl.TslDynamicPanel
import com.zhijia.app.ui.theme.ZhijiaButton
import com.zhijia.app.ui.theme.ZhijiaMainTabPageTitle
import com.zhijia.app.ui.theme.ZhijiaOutlinedButton
import com.zhijia.app.ui.theme.ZhijiaTextButton

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DeviceDetailScreen(
    controlLayout: DeviceControlLayout,
    detail: DeviceDetail?,
    localName: String?,
    localRoom: String?,
    shadow: Map<String, Any?>?,
    mqttStateLine: String?,
    mqttEventLine: String? = null,
    showCloudDependentBanner: Boolean = false,
    showGatewayBanner: Boolean = false,
    lockUnlocked: Boolean = false,
    lightOn: Boolean = false,
    brightnessPercent: Int = 1,
    targetTemperature: Int = 24,
    acPowerOn: Boolean = false,
    commandMessage: String? = null,
    accessSample: String?,
    error: String?,
    loading: Boolean,
    thingSpec: ThingSpec? = null,
    liveValues: Map<String, Any?> = emptyMap(),
    onPropertyChange: (String, Any) -> Unit = { _, _ -> },
    onActionTrigger: (String) -> Unit = {},
    onRefresh: () -> Unit,
    onFailNext: () -> Unit,
    onToggleLock: () -> Unit = {},
    onLightOn: () -> Unit = {},
    onLightOff: () -> Unit = {},
    onUnbind: () -> Unit,
    onTransfer: () -> Unit,
    onBack: () -> Unit,
) {
    val title = when (controlLayout) {
        DeviceControlLayout.Missing -> stringResource(R.string.device_detail_title)
        else -> localRoom?.takeIf { it.isNotBlank() }
            ?: localName
            ?: detail?.name
            ?: stringResource(R.string.device_detail_title)
    }
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(title, style = ZhijiaMainTabPageTitle) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back))
                    }
                },
            )
        },
    ) { padding ->
        when {
            controlLayout == DeviceControlLayout.Missing -> {
                BoxCentered(padding) { DeviceMissingPanel(onBack = onBack) }
            }
            loading && detail == null -> {
                BoxCentered(padding) { CircularProgressIndicator() }
            }
            else -> Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                localName?.let { name ->
                    if (localRoom != null && title == localRoom) {
                        Text(name, style = MaterialTheme.typography.titleMedium)
                    }
                }
                detail?.let {
                    Text(
                        if (it.online) stringResource(R.string.status_online) else stringResource(R.string.status_offline),
                        color = if (it.online) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                    )
                }
                if (showCloudDependentBanner) {
                    Text(stringResource(R.string.cloud_dependent_hint), color = MaterialTheme.colorScheme.tertiary)
                }
                if (showGatewayBanner) {
                    Text(stringResource(R.string.matter_gateway), color = MaterialTheme.colorScheme.primary)
                }
                when (controlLayout) {
                    DeviceControlLayout.Lock -> LockControlPanel(
                        unlocked = lockUnlocked,
                        onToggle = onToggleLock,
                    )
                    DeviceControlLayout.LightPowerOnly -> LightPowerPanel(
                        powerOn = lightOn,
                        onPowerOn = onLightOn,
                        onPowerOff = onLightOff,
                    )
                    DeviceControlLayout.LightWithBrightness -> LightBrightnessPanel(
                        powerOn = lightOn,
                        brightness = brightnessPercent,
                        onBrightness = { onPropertyChange("brightness", it) },
                        onPowerOn = onLightOn,
                        onPowerOff = onLightOff,
                    )
                    DeviceControlLayout.AirConditioner -> AirConditionerControlPanel(
                        powerOn = acPowerOn,
                        targetTemp = targetTemperature,
                        onTargetTemp = { onPropertyChange("target_temp", it) },
                        onPowerChange = { on ->
                            onPropertyChange("power", on)
                            if (!on) {
                                onPropertyChange("on", false)
                            }
                        },
                    )
                    DeviceControlLayout.Generic -> {
                        if (thingSpec != null &&
                            (thingSpec.properties.isNotEmpty() || thingSpec.actions.isNotEmpty())
                        ) {
                            TslDynamicPanel(
                                spec = thingSpec,
                                liveValues = liveValues,
                                onPropertyChange = onPropertyChange,
                                onActionTrigger = onActionTrigger,
                            )
                        }
                    }
                    DeviceControlLayout.Missing -> Unit
                }
                commandMessage?.let { InlineError(it) }
                mqttStateLine?.let { line ->
                    Text(
                        stringResource(R.string.mqtt_state_line, line),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
                mqttEventLine?.let { line ->
                    Text(
                        stringResource(R.string.mqtt_event_line, line),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
                DeviceDetailActions(
                    loading = loading,
                    accessSample = accessSample,
                    error = error,
                    localName = localName,
                    detail = detail,
                    onRefresh = onRefresh,
                    onFailNext = onFailNext,
                    onTransfer = onTransfer,
                    onUnbind = onUnbind,
                )
                shadow?.let {
                    Text(
                        stringResource(
                            R.string.shadow_sample,
                            it["lock_state"]?.toString().orEmpty(),
                            it["battery"]?.toString().orEmpty(),
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun BoxCentered(
    padding: androidx.compose.foundation.layout.PaddingValues,
    content: @Composable () -> Unit,
) {
    androidx.compose.foundation.layout.Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(padding),
        contentAlignment = Alignment.Center,
    ) {
        content()
    }
}

@Composable
private fun DeviceDetailActions(
    loading: Boolean,
    accessSample: String?,
    error: String?,
    localName: String?,
    detail: DeviceDetail?,
    onRefresh: () -> Unit,
    onFailNext: () -> Unit,
    onTransfer: () -> Unit,
    onUnbind: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (accessSample != null) {
            Text(stringResource(R.string.access_sample), style = MaterialTheme.typography.bodySmall)
        }
        InlineError(error)
        LoadingButton(
            label = stringResource(R.string.refresh_capabilities),
            loading = loading,
            enabled = true,
            onClick = onRefresh,
        )
        var showUnbindConfirmDialog by remember { mutableStateOf(false) }
        if (showUnbindConfirmDialog) {
            AlertDialog(
                onDismissRequest = { showUnbindConfirmDialog = false },
                title = { Text(stringResource(R.string.account_unbind)) },
                text = {
                    Text(
                        stringResource(
                            R.string.unbind_confirm_message,
                            localName ?: detail?.name.orEmpty(),
                        ),
                    )
                },
                confirmButton = {
                    ZhijiaButton(
                        onClick = {
                            showUnbindConfirmDialog = false
                            onUnbind()
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    ) {
                        Text(stringResource(R.string.confirm_unbind))
                    }
                },
                dismissButton = {
                    ZhijiaTextButton(onClick = { showUnbindConfirmDialog = false }) {
                        Text(stringResource(R.string.cancel))
                    }
                },
            )
        }
        ZhijiaTextButton(onClick = onFailNext) { Text(stringResource(R.string.fail_next_probe)) }
        ZhijiaTextButton(onClick = onTransfer) { Text(stringResource(R.string.transfer_device)) }
        ZhijiaOutlinedButton(
            onClick = { showUnbindConfirmDialog = true },
            modifier = Modifier.fillMaxWidth(),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
        ) {
            Icon(Icons.Default.DeleteOutline, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text(stringResource(R.string.account_unbind))
        }
    }
}