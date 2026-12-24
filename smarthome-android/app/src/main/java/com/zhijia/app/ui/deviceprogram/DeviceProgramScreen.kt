package com.zhijia.app.ui.deviceprogram

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.zhijia.app.R
import com.zhijia.app.data.deviceprogram.BlePermissionKind
import com.zhijia.app.data.deviceprogram.DeviceProgramType
import com.zhijia.app.data.deviceprogram.SimulatedDeviceSlot
import com.zhijia.app.di.GraphFactory
import com.zhijia.app.di.LocalAppGraph
import com.zhijia.app.ui.auth.InlineError
import com.zhijia.app.ui.theme.ZhijiaButton
import com.zhijia.app.ui.theme.ZhijiaOutlinedButton

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DeviceProgramScreen() {
    val graph = LocalAppGraph.current
    val viewModel: DeviceProgramViewModel = viewModel(
        factory = GraphFactory { DeviceProgramViewModel(graph) },
    )
    val context = LocalContext.current
    var showResetCurrentConfirm by remember { mutableStateOf(false) }
    var showResetAllConfirm by remember { mutableStateOf(false) }
    var permissionsReady by remember { mutableStateOf(false) }
    var advertiseBlockReason by remember { mutableStateOf<String?>(null) }

    RequestBlePermissionsOnLaunch(
        kind = BlePermissionKind.Advertise,
        trigger = true,
        onReady = {
            permissionsReady = true
            advertiseBlockReason = null
        },
        onDenied = { msg ->
            permissionsReady = false
            advertiseBlockReason = msg
        },
    )
    RecheckBleReadinessOnResume(
        kind = BlePermissionKind.Advertise,
        onReady = {
            permissionsReady = true
            advertiseBlockReason = null
        },
        onBlocked = { msg ->
            permissionsReady = false
            advertiseBlockReason = msg
        },
    )

    Scaffold(
        topBar = { TopAppBar(title = { Text(stringResource(R.string.device_program_title)) }) },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(
                stringResource(R.string.device_program_subtitle),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (!viewModel.peripheralSupported) {
                InlineError(stringResource(R.string.device_program_no_peripheral))
            }
            viewModel.status?.let { DeviceProgramStatusBanner(it) }

            BroadcastSummaryCard(
                advertising = viewModel.advertising,
                slotCount = viewModel.slots.size,
                broadcastLabel = viewModel.slots.firstOrNull { it.id == viewModel.broadcastSlotId }?.label,
            )

            Text("模拟设备", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            viewModel.slots.forEach { slot ->
                val phase = viewModel.phaseFor(slot)
                val expanded = viewModel.expandedSlotId == slot.id
                SimulatedDeviceCard(
                    slot = slot,
                    phase = phase,
                    expanded = expanded,
                    onAir = slot.id == viewModel.broadcastSlotId && viewModel.advertising,
                    state = viewModel.stateForSlot(slot.id),
                    onToggleExpand = { viewModel.toggleExpanded(slot.id) },
                    onChangeType = { viewModel.changeSlotType(slot.id, it) },
                    onRemove = { viewModel.removeSlot(slot.id) },
                    onCommand = { viewModel.localCommandForSlot(slot.id, it) },
                    onEvent = { viewModel.sendPrimaryEvent(slot.id) },
                )
            }

            Text("添加设备", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            Text(
                "选择要添加的类型（不会改动已有设备）",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                DeviceProgramType.supportedTypes.forEach { type ->
                    FilterChip(
                        selected = viewModel.addDeviceType == type,
                        onClick = { viewModel.selectAddDeviceType(type) },
                        label = { Text(type.displayName) },
                    )
                }
            }
            ZhijiaOutlinedButton(
                onClick = { viewModel.addSimulatedDevice(viewModel.addDeviceType) },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("添加一台「${viewModel.addDeviceType.displayName}」")
            }

            if (viewModel.advertising) {
                ZhijiaOutlinedButton(onClick = viewModel::stopBroadcast, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.device_program_stop_adv))
                }
            } else {
                ZhijiaButton(
                    onClick = {
                        if (permissionsReady) {
                            viewModel.startBroadcast(context)
                        } else {
                            val reason = advertiseBlockReason ?: "当前无法开始广播，请打开蓝牙并授予附近设备权限。"
                            viewModel.status = DeviceProgramStatus(reason, DeviceProgramStatus.Kind.Error)
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    enabled = viewModel.peripheralSupported && viewModel.slots.isNotEmpty(),
                ) {
                    Text(stringResource(R.string.device_program_start_adv))
                }
            }

            ZhijiaOutlinedButton(
                onClick = { showResetCurrentConfirm = true },
                modifier = Modifier.fillMaxWidth(),
                enabled = viewModel.slots.isNotEmpty(),
            ) {
                Text(stringResource(R.string.device_program_reset_current))
            }
            ZhijiaOutlinedButton(
                onClick = { showResetAllConfirm = true },
                modifier = Modifier.fillMaxWidth(),
                enabled = viewModel.slots.size > 1,
            ) {
                Text(stringResource(R.string.device_program_reset_all))
            }
            ZhijiaOutlinedButton(onClick = viewModel::exitDeviceMode, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.device_program_exit))
            }
        }
    }

    if (showResetCurrentConfirm) {
        AlertDialog(
            onDismissRequest = { showResetCurrentConfirm = false },
            title = { Text(stringResource(R.string.device_program_reset_confirm_title)) },
            text = { Text(stringResource(R.string.device_program_reset_confirm_message)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        showResetCurrentConfirm = false
                        viewModel.resetCurrentSimulatedDevice()
                    },
                ) {
                    Text(stringResource(R.string.device_program_reset_confirm_action))
                }
            },
            dismissButton = {
                TextButton(onClick = { showResetCurrentConfirm = false }) {
                    Text(stringResource(R.string.cancel))
                }
            },
        )
    }
    if (showResetAllConfirm) {
        AlertDialog(
            onDismissRequest = { showResetAllConfirm = false },
            title = { Text(stringResource(R.string.device_program_reset_confirm_title)) },
            text = { Text(stringResource(R.string.device_program_reset_all_confirm_message)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        showResetAllConfirm = false
                        viewModel.resetAllSimulatedDevices()
                    },
                ) {
                    Text(stringResource(R.string.device_program_reset_confirm_action))
                }
            },
            dismissButton = {
                TextButton(onClick = { showResetAllConfirm = false }) {
                    Text(stringResource(R.string.cancel))
                }
            },
        )
    }
}

@Composable
private fun DeviceProgramStatusBanner(status: DeviceProgramStatus) {
    when (status.kind) {
        DeviceProgramStatus.Kind.Error -> InlineError(status.text)
        DeviceProgramStatus.Kind.Success, DeviceProgramStatus.Kind.Info -> {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(
                    containerColor = if (status.kind == DeviceProgramStatus.Kind.Success) {
                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerHighest
                    },
                ),
            ) {
                Text(status.text, Modifier.padding(12.dp), style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

@Composable
private fun BroadcastSummaryCard(advertising: Boolean, slotCount: Int, broadcastLabel: String?) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                if (advertising) "正在广播" else "未在广播",
                fontWeight = FontWeight.SemiBold,
            )
            if (advertising && broadcastLabel != null) {
                Text(
                    "当前空口轮播：$broadcastLabel（展开卡片不会跟着切换）",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Text(
                "共 $slotCount 台。蓝牙仅用于发现与下发连云参数；配网后以各台 MQTT 状态为准。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun SimulatedDeviceCard(
    slot: SimulatedDeviceSlot,
    phase: DeviceSlotPhase,
    expanded: Boolean,
    onAir: Boolean,
    state: com.zhijia.app.data.deviceprogram.DeviceProgramState?,
    onToggleExpand: () -> Unit,
    onChangeType: (DeviceProgramType) -> Unit,
    onRemove: () -> Unit,
    onCommand: (com.zhijia.app.data.deviceprogram.DeviceControlCommand) -> Unit,
    onEvent: () -> Unit,
) {
    val controlsEnabled = phase != DeviceSlotPhase.CloudFailed
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = if (expanded) {
                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
            } else {
                MaterialTheme.colorScheme.surfaceContainerLow
            },
        ),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(slot.label, fontWeight = FontWeight.SemiBold)
            val extra = buildList {
                add(phase.label)
                if (onAir) add("轮播中")
                slot.cloudLastError?.let { add("失败：$it") }
            }.joinToString(" · ")
            Text("${slot.type.displayName} · $extra", style = MaterialTheme.typography.bodySmall)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ZhijiaOutlinedButton(onClick = onToggleExpand) {
                    Text(if (expanded) "收起操作" else "展开操作")
                }
                ZhijiaOutlinedButton(onClick = onRemove, enabled = phase != DeviceSlotPhase.CloudOnline) {
                    Text("删除")
                }
            }
            if (expanded && phase != DeviceSlotPhase.CloudOnline) {
                Text(
                    "修改本台设备类型",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    DeviceProgramType.supportedTypes.forEach { type ->
                        FilterChip(
                            selected = slot.type == type,
                            onClick = { onChangeType(type) },
                            label = { Text(type.displayName) },
                            enabled = phase != DeviceSlotPhase.CloudOnline,
                        )
                    }
                }
            }
            if (expanded) {
                DeviceProgramSlotControls(
                    slotId = slot.id,
                    type = slot.type,
                    state = state,
                    enabled = controlsEnabled,
                    mqttOnline = phase == DeviceSlotPhase.CloudOnline,
                    onCommand = onCommand,
                )
                ZhijiaOutlinedButton(
                    onClick = onEvent,
                    modifier = Modifier.fillMaxWidth(),
                    enabled = phase == DeviceSlotPhase.CloudOnline,
                ) {
                    Text("上报设备事件")
                }
            }
        }
    }
}