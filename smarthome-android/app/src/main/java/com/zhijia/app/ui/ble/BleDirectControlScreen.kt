package com.zhijia.app.ui.ble

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import com.zhijia.app.ui.theme.ZhijiaNestedTopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.zhijia.app.R
import com.zhijia.app.data.deviceprogram.BleDirectConnectionState
import com.zhijia.app.data.deviceprogram.DeviceProgramState
import com.zhijia.app.data.deviceprogram.DeviceProgramType
import com.zhijia.app.di.GraphFactory
import com.zhijia.app.di.LocalAppGraph
import com.zhijia.app.ui.auth.InlineError
import com.zhijia.app.ui.theme.ZhijiaButton
import com.zhijia.app.ui.theme.ZhijiaOutlinedButton

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun BleDirectControlScreen(
    address: String,
    name: String,
    typeWire: String,
    onBack: () -> Unit,
) {
    val graph = LocalAppGraph.current
    val initialType = typeWire.takeIf { it.isNotBlank() && it != "_" }
    val viewModel: BleDirectControlViewModel = viewModel(
        key = "$address/$typeWire",
        factory = GraphFactory {
            BleDirectControlViewModel(graph.bleDirectRepository, address, name, initialType)
        },
    )
    val connected = viewModel.connectionPhase == BleDirectConnectionState.Phase.Connected
    val controlsOn = viewModel.controlsEnabled()
    val controlType = viewModel.resolvedType() ?: when (viewModel.reportedState) {
        is DeviceProgramState.Lock -> DeviceProgramType.Lock
        is DeviceProgramState.Light -> DeviceProgramType.Light
        is DeviceProgramState.FanLight -> DeviceProgramType.FanLight
        is DeviceProgramState.AirConditioner -> DeviceProgramType.AirConditioner
        null -> null
    }

    Scaffold(
        topBar = {
            ZhijiaNestedTopAppBar(
                title = { Text(name) },
                navigationIcon = {
                    IconButton(onClick = {
                        viewModel.disconnectAndRescanList()
                        onBack()
                    }) {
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
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            val phaseLabel = when (viewModel.connectionPhase) {
                BleDirectConnectionState.Phase.Connecting -> stringResource(R.string.ble_direct_connecting)
                BleDirectConnectionState.Phase.Connected -> stringResource(R.string.ble_direct_connected)
                BleDirectConnectionState.Phase.Disconnected -> stringResource(R.string.ble_direct_offline)
                BleDirectConnectionState.Phase.Idle -> stringResource(R.string.ble_direct_idle)
            }
            Text(phaseLabel, fontWeight = FontWeight.SemiBold)
            controlType?.let {
                Text(
                    stringResource(R.string.ble_direct_type_label, it.displayName),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (connected && !viewModel.gattSetupOk) {
                CircularProgressIndicator(modifier = Modifier.padding(4.dp), strokeWidth = 2.dp)
                Text(
                    stringResource(R.string.ble_direct_gatt_setup),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            viewModel.banner?.let { InlineError(it) }

            when (controlType) {
                DeviceProgramType.Light -> LightControls(
                    state = viewModel.reportedState as? DeviceProgramState.Light,
                    enabled = controlsOn,
                    onOn = { viewModel.setPower(true) },
                    onOff = { viewModel.setPower(false) },
                )
                DeviceProgramType.Lock -> LockControls(
                    state = viewModel.reportedState as? DeviceProgramState.Lock,
                    enabled = controlsOn,
                    onUnlock = { viewModel.setLocked(false) },
                    onLock = { viewModel.setLocked(true) },
                )
                DeviceProgramType.FanLight, DeviceProgramType.AirConditioner -> Text(
                    "该类型请使用蓝牙配网后的云端设备详情控制。",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                null -> Text(
                    stringResource(R.string.ble_direct_waiting_state),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            viewModel.lastEventText?.let { eventText ->
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                ) {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(stringResource(R.string.ble_direct_last_event), fontWeight = FontWeight.SemiBold)
                        Text(eventText)
                    }
                }
            }

            if (viewModel.connectionPhase == BleDirectConnectionState.Phase.Disconnected || !controlsOn) {
                ZhijiaButton(
                    onClick = viewModel::reconnectWithScan,
                    modifier = Modifier.fillMaxWidth(),
                    enabled = !viewModel.rescanning,
                ) {
                    if (viewModel.rescanning) {
                        CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.padding(end = 8.dp))
                    }
                    Text(stringResource(R.string.ble_direct_reconnect))
                }
            }
        }
    }
}

@Composable
private fun LightControls(
    state: DeviceProgramState.Light?,
    enabled: Boolean,
    onOn: () -> Unit,
    onOff: () -> Unit,
) {
    Text(
        text = when (state?.on) {
            true -> stringResource(R.string.ble_direct_report_on)
            false -> stringResource(R.string.ble_direct_report_off)
            null -> stringResource(R.string.ble_direct_waiting_state)
        },
        style = MaterialTheme.typography.bodyLarge,
    )
    FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        ZhijiaButton(onClick = onOn, enabled = enabled) {
            Text(stringResource(R.string.device_light_on))
        }
        ZhijiaOutlinedButton(onClick = onOff, enabled = enabled) {
            Text(stringResource(R.string.device_light_off))
        }
    }
}

@Composable
private fun LockControls(
    state: DeviceProgramState.Lock?,
    enabled: Boolean,
    onUnlock: () -> Unit,
    onLock: () -> Unit,
) {
    Text(
        text = when (state?.locked) {
            true -> stringResource(R.string.ble_direct_report_locked)
            false -> stringResource(R.string.ble_direct_report_unlocked)
            null -> stringResource(R.string.ble_direct_waiting_state)
        },
        style = MaterialTheme.typography.bodyLarge,
    )
    FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        ZhijiaButton(onClick = onUnlock, enabled = enabled) {
            Text(stringResource(R.string.device_program_unlock))
        }
        ZhijiaOutlinedButton(onClick = onLock, enabled = enabled) {
            Text(stringResource(R.string.device_program_lock))
        }
    }
}