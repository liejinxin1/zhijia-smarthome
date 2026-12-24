package com.zhijia.app.ui.commission

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zhijia.app.R
import com.zhijia.app.data.deviceprogram.ZhijiaBleProtocol
import com.zhijia.app.data.deviceprogram.bleDirectTypeWire
import com.zhijia.app.data.deviceprogram.isBleDirectDevice
import com.zhijia.app.data.provision.CommissionChannel
import com.zhijia.app.data.provision.MockDevice
import androidx.lifecycle.viewmodel.compose.viewModel
import com.zhijia.app.di.GraphFactory
import com.zhijia.app.di.LocalAppGraph
import com.zhijia.app.ui.ble.BleCloudProvisionContent
import com.zhijia.app.ui.ble.BleCloudProvisionViewModel
import com.zhijia.app.ui.theme.CoShellInk
import com.zhijia.app.ui.theme.CoShellMint
import com.zhijia.app.ui.theme.ZhijiaButton

/**
 * 添加设备弹层内的步骤。
 * Entry / Channel 为配网前；Commissioning 为绑定中或失败；其后四步对齐 CoShell 成功动线。
 */
private enum class AddDeviceSheetStep {
    Entry,
    Channel,
    /** 蓝牙「智家设备」连云绑定：不走名称/房间步，成功后仍可「打开设备」。 */
    BleCloudBind,
    Commissioning,
    IdentifyDevice,
    SelectLocation,
    DeviceName,
    Done,
}

/** 与 [com.zhijia.app.ui.rooms.AddRoomBottomSheet] 对齐的弹层尺寸。 */
private val SheetButtonShape = RoundedCornerShape(8.dp)
private val SheetButtonHeight = 44.dp
private val SheetHorizontalPadding = 18.dp

private val SheetStepTitleStyle
    @Composable get() = MaterialTheme.typography.titleMedium.copy(
        fontSize = 17.sp,
        lineHeight = 22.sp,
        fontWeight = FontWeight.Bold,
        color = CoShellInk,
    )

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AddDeviceBottomSheet(
    viewModel: CommissioningViewModel,
    availableRooms: List<String>,
    onOpenDevice: (deviceId: String) -> Unit,
    onFinished: () -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var sheetStep by remember { mutableStateOf(AddDeviceSheetStep.Entry) }
    var bleBindAddress by remember { mutableStateOf<String?>(null) }
    var bleBindSlotId by remember { mutableStateOf(ZhijiaBleProtocol.DEFAULT_SLOT_ID) }
    var bleBindName by remember { mutableStateOf("") }
    var bleBindTypeWire by remember { mutableStateOf("_") }
    /** 本轮弹层内已成功绑定设备，关闭时须刷新首页列表（不限于「打开设备」）。 */
    var needsHomeRefreshOnClose by remember { mutableStateOf(false) }
    // 弹层内唯一纵向滚动：子内容不再各自 verticalScroll
    val sheetScrollState = rememberScrollState()

    fun closeSheet() {
        viewModel.stopBleDirectScan()
        if (needsHomeRefreshOnClose) {
            onFinished()
            needsHomeRefreshOnClose = false
        }
        viewModel.resetToForm()
        onDismiss()
    }

    LaunchedEffect(viewModel.stage) {
        when (viewModel.stage) {
            CommissionStage.Binding,
            CommissionStage.Owned,
            CommissionStage.Failed,
            -> sheetStep = AddDeviceSheetStep.Commissioning
            CommissionStage.Success -> {
                needsHomeRefreshOnClose = true
                sheetStep = AddDeviceSheetStep.IdentifyDevice
            }
            CommissionStage.Form -> Unit
            else -> Unit
        }
    }

    fun openChannel(channel: CommissionChannel, device: MockDevice? = null) {
        viewModel.channel = channel
        if (device != null) {
            viewModel.selectedId = device.id
            viewModel.displayName = device.name
            if (!device.matterCode.isNullOrBlank()) {
                viewModel.hint = device.matterCode
            }
        }
        viewModel.stage = CommissionStage.Form
        sheetStep = AddDeviceSheetStep.Channel
    }

    fun handleDeviceClick(device: MockDevice) {
        if (device.isBleDirectDevice()) {
            val address = ZhijiaBleProtocol.addressFromBleDirectId(device.id) ?: return
            bleBindAddress = address
            bleBindSlotId = ZhijiaBleProtocol.slotIdFromBleDirectId(device.id)
            bleBindName = device.name
            bleBindTypeWire = device.bleDirectTypeWire()
            sheetStep = AddDeviceSheetStep.BleCloudBind
            return
        }
        openChannel(device.channel, device)
    }

    fun handleCategory(category: String) {
        val matching = viewModel.allDiscoverableDevices().firstOrNull { d ->
            val id = d.id.lowercase()
            val name = d.name.lowercase()
            when (category) {
                "lock" -> id.startsWith("lock") || name.contains("锁")
                "light" -> id.startsWith("light") || name.contains("灯")
                "ac" -> id.startsWith("ac") || name.contains("空调")
                "curtain" -> id.startsWith("curtain") || name.contains("窗帘")
                "plug" -> id.startsWith("plug") || id.startsWith("switch") || name.contains("插座")
                "sensor" -> id.startsWith("sensor") || name.contains("温湿度")
                "motion" -> id.startsWith("motion") || name.contains("人体")
                else -> false
            }
        }
        if (matching != null) {
            openChannel(matching.channel, matching)
        } else {
            when (category) {
                "lock" -> openChannel(CommissionChannel.Matter)
                else -> openChannel(CommissionChannel.Ble)
            }
        }
    }

    val channelTitle = when (viewModel.channel) {
        CommissionChannel.Matter -> stringResource(R.string.add_matter)
        CommissionChannel.Ble -> stringResource(R.string.add_ble)
        CommissionChannel.SoftAp -> stringResource(R.string.add_softap)
    }

    ModalBottomSheet(
        onDismissRequest = { closeSheet() },
        sheetState = sheetState,
        containerColor = Color.White,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        dragHandle = null,
        scrimColor = Color.Black.copy(alpha = 0.45f),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 24.dp),
        ) {
            Box(modifier = Modifier.fillMaxWidth()) {
                AddDeviceSheetCloseButton(
                    onClick = { closeSheet() },
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(top = 8.dp, end = 10.dp),
                )
                val headerTitle = when (sheetStep) {
                    AddDeviceSheetStep.Entry -> stringResource(R.string.add_device_title)
                    AddDeviceSheetStep.BleCloudBind -> stringResource(R.string.ble_cloud_bind_title)
                    AddDeviceSheetStep.Channel -> channelTitle
                    AddDeviceSheetStep.Commissioning -> when (viewModel.stage) {
                        CommissionStage.Owned -> stringResource(R.string.owned_title)
                        CommissionStage.Failed -> stringResource(R.string.commission_failed_title)
                        else -> stringResource(R.string.binding)
                    }
                    AddDeviceSheetStep.IdentifyDevice -> viewModel.displayName.ifBlank {
                        stringResource(R.string.target_device_label)
                    }
                    AddDeviceSheetStep.SelectLocation -> stringResource(R.string.add_device_step_location)
                    AddDeviceSheetStep.DeviceName -> stringResource(R.string.add_device_step_name)
                    AddDeviceSheetStep.Done -> stringResource(R.string.add_device_success_title)
                }
                if (sheetStep != AddDeviceSheetStep.Done) {
                    Text(
                        text = headerTitle,
                        style = SheetStepTitleStyle,
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(
                                start = SheetHorizontalPadding,
                                top = 18.dp,
                                end = 56.dp,
                            ),
                    )
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(sheetScrollState)
                    .padding(horizontal = SheetHorizontalPadding),
            ) {
                when (sheetStep) {
                    AddDeviceSheetStep.Entry -> {
                        Spacer(Modifier.height(30.dp))
                        AddDeviceEntryContent(
                            simulatorOn = viewModel.simulatorOn(),
                            devices = viewModel.allDiscoverableDevices(),
                            bleScanHint = viewModel.bleScanHint,
                            scanning = viewModel.discoverableLoading,
                            claimToken = viewModel.claimToken,
                            claimError = viewModel.message,
                            loading = viewModel.loading,
                            onRefreshScan = {
                                viewModel.refreshDiscoverableList()
                                viewModel.refreshBleDirectScan()
                            },
                            onDeviceClick = { handleDeviceClick(it) },
                            onCategoryClick = { handleCategory(it) },
                            onClaimToken = { viewModel.claimToken = it },
                            onClaim = viewModel::claim,
                            onMatterWithCode = { code ->
                                viewModel.channel = CommissionChannel.Matter
                                viewModel.hint = code.trim()
                                viewModel.selectedId = null
                                viewModel.stage = CommissionStage.Form
                                sheetStep = AddDeviceSheetStep.Channel
                            },
                            onSoftAp = {
                                viewModel.channel = CommissionChannel.SoftAp
                                viewModel.selectedId = viewModel.devices().firstOrNull()?.id
                                sheetStep = AddDeviceSheetStep.Channel
                            },
                            showEntryHeader = true,
                            scrollContent = false,
                        )
                    }
                    AddDeviceSheetStep.BleCloudBind -> {
                        val address = bleBindAddress
                        if (address != null) {
                            Spacer(Modifier.height(20.dp))
                            val graph = LocalAppGraph.current
                            val bleVm: BleCloudProvisionViewModel = viewModel(
                                key = "$bleBindSlotId/$bleBindName/$bleBindTypeWire",
                                factory = GraphFactory {
                                    BleCloudProvisionViewModel(
                                        com.zhijia.app.data.ble.BleCloudProvisionRepository(
                                            graph.session,
                                            graph::deviceProgramCloudProvisioner,
                                        ),
                                        graph.messages,
                                        address,
                                        bleBindSlotId,
                                        bleBindName,
                                        bleBindTypeWire,
                                    )
                                },
                            )
                            LaunchedEffect(bleVm.boundDeviceId) {
                                if (bleVm.boundDeviceId != null) {
                                    needsHomeRefreshOnClose = true
                                }
                            }
                            BleCloudProvisionContent(
                                viewModel = bleVm,
                                onOpenDevice = { deviceId ->
                                    needsHomeRefreshOnClose = false
                                    onFinished()
                                    onOpenDevice(deviceId)
                                    viewModel.stopBleDirectScan()
                                    viewModel.resetToForm()
                                    onDismiss()
                                },
                                onBack = { sheetStep = AddDeviceSheetStep.Entry },
                                useSheetButtons = true,
                            )
                            Spacer(Modifier.height(24.dp))
                        }
                    }
                    AddDeviceSheetStep.Channel -> {
                        Spacer(Modifier.height(20.dp))
                        ChannelFormContent(
                            channel = viewModel.channel,
                            hint = viewModel.hint,
                            devices = viewModel.devices(),
                            selectedId = viewModel.selectedId,
                            ssid = viewModel.ssid,
                            password = viewModel.wifiPassword,
                            outcome = viewModel.outcome,
                            loading = viewModel.loading || viewModel.discoverableLoading,
                            labBehaviorHint = viewModel.labBehaviorHint,
                            discoverableError = viewModel.discoverableError,
                            bleScanHint = viewModel.bleScanHint,
                            onHint = { viewModel.hint = it },
                            onSelect = { id ->
                                viewModel.selectedId = id
                                viewModel.devices().find { it.id == id }?.matterCode?.let { viewModel.hint = it }
                            },
                            onSsid = { viewModel.ssid = it },
                            onPassword = { viewModel.wifiPassword = it },
                            onOutcome = { viewModel.outcome = it },
                            onStart = viewModel::start,
                            onBleDirectConnect = { device ->
                                handleDeviceClick(device)
                            },
                            useSheetTextFields = true,
                            scrollContent = false,
                        )
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            TextButton(onClick = { sheetStep = AddDeviceSheetStep.Entry }) {
                                Text(stringResource(R.string.back), color = CoShellMint)
                            }
                        }
                        Spacer(Modifier.height(16.dp))
                    }
                    AddDeviceSheetStep.Commissioning -> {
                        Spacer(Modifier.height(16.dp))
                        CommissionProgressContent(
                            stage = viewModel.stage,
                            message = viewModel.message,
                            suggestGateway = viewModel.suggestGateway,
                            cloudDependent = viewModel.cloudDependent,
                            onRetry = {
                                viewModel.resetToForm()
                                sheetStep = AddDeviceSheetStep.Channel
                            },
                            onHaveTransferToken = {
                                viewModel.resetToForm()
                                viewModel.message = null
                                sheetStep = AddDeviceSheetStep.Entry
                            },
                        )
                        if (viewModel.suggestGateway && !viewModel.cloudDependent && viewModel.stage == CommissionStage.Binding) {
                            CommissionHintBanner(
                                text = stringResource(R.string.gateway_suggest_banner),
                                containerColor = MaterialTheme.colorScheme.primaryContainer,
                                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            )
                        }
                        Spacer(Modifier.height(32.dp))
                    }
                    AddDeviceSheetStep.IdentifyDevice -> {
                        IdentifyDeviceStepContent(
                            displayName = viewModel.displayName,
                            deviceId = viewModel.deviceId,
                        )
                    }
                    AddDeviceSheetStep.SelectLocation -> {
                        SelectLocationStepContent(
                            availableRooms = availableRooms,
                            selectedRoom = viewModel.room,
                            onSelectRoom = { viewModel.room = it },
                            onCustomRoom = { viewModel.room = it },
                        )
                    }
                    AddDeviceSheetStep.DeviceName -> {
                        Spacer(Modifier.height(30.dp))
                        DeviceNameField(
                            value = viewModel.displayName,
                            onValueChange = { viewModel.displayName = it },
                        )
                        if (viewModel.cloudDependent) {
                            Spacer(Modifier.height(12.dp))
                            CommissionHintBanner(
                                text = stringResource(R.string.cloud_dependent_banner),
                                containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                                contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                            )
                        }
                        if (viewModel.suggestGateway && !viewModel.cloudDependent) {
                            Spacer(Modifier.height(12.dp))
                            CommissionHintBanner(
                                text = stringResource(R.string.gateway_suggest_banner),
                                containerColor = MaterialTheme.colorScheme.primaryContainer,
                                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            )
                        }
                        Text(
                            text = stringResource(R.string.name_local_only),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 8.dp),
                        )
                        Spacer(Modifier.height(48.dp))
                    }
                    AddDeviceSheetStep.Done -> {
                        AddDeviceSuccessContent(
                            deviceName = viewModel.displayName.trim(),
                            roomName = viewModel.room.trim(),
                        )
                    }
                }
            }

            when (sheetStep) {
                AddDeviceSheetStep.Entry,
                AddDeviceSheetStep.Channel,
                -> Unit
                AddDeviceSheetStep.Commissioning -> Unit
                AddDeviceSheetStep.Done -> {
                    SheetPrimaryButton(
                        onClick = {
                            needsHomeRefreshOnClose = false
                            viewModel.resetToForm()
                            onFinished()
                            onDismiss()
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = SheetHorizontalPadding)
                            .padding(top = 16.dp),
                    ) {
                        Text(stringResource(R.string.done))
                    }
                }
                else -> {
                    SheetStepFooter(
                        primaryLabel = stringResource(R.string.room_add_continue),
                        showBack = sheetStep != AddDeviceSheetStep.IdentifyDevice,
                        onPrimary = {
                            when (sheetStep) {
                                AddDeviceSheetStep.IdentifyDevice -> sheetStep = AddDeviceSheetStep.SelectLocation
                                AddDeviceSheetStep.SelectLocation -> sheetStep = AddDeviceSheetStep.DeviceName
                                AddDeviceSheetStep.DeviceName -> {
                                    viewModel.saveName()
                                    needsHomeRefreshOnClose = true
                                    sheetStep = AddDeviceSheetStep.Done
                                }
                                else -> Unit
                            }
                        },
                        onBack = {
                            when (sheetStep) {
                                AddDeviceSheetStep.SelectLocation -> sheetStep = AddDeviceSheetStep.IdentifyDevice
                                AddDeviceSheetStep.DeviceName -> sheetStep = AddDeviceSheetStep.SelectLocation
                                else -> Unit
                            }
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun IdentifyDeviceStepContent(displayName: String, deviceId: String?) {
    val icon = iconForCommissionedDevice(displayName, deviceId)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        Box(
            modifier = Modifier
                .size(88.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surfaceVariant),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(44.dp),
                tint = CoShellInk,
            )
        }
        Text(
            text = displayName,
            style = SheetStepTitleStyle,
            textAlign = TextAlign.Center,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SelectLocationStepContent(
    availableRooms: List<String>,
    selectedRoom: String,
    onSelectRoom: (String) -> Unit,
    onCustomRoom: (String) -> Unit,
) {
    Spacer(Modifier.height(20.dp))
    if (availableRooms.isEmpty()) {
        Text(
            text = stringResource(R.string.add_device_no_rooms_hint),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(12.dp))
    } else {
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            availableRooms.forEach { room ->
                RoomLocationChip(
                    label = room,
                    selected = selectedRoom == room,
                    onClick = { onSelectRoom(room) },
                )
            }
        }
        Spacer(Modifier.height(16.dp))
    }
    DeviceNameField(
        value = if (selectedRoom in availableRooms) "" else selectedRoom,
        onValueChange = onCustomRoom,
        placeholder = stringResource(R.string.add_device_room_placeholder),
    )
    Spacer(Modifier.height(48.dp))
}

@Composable
private fun RoomLocationChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(8.dp)
    val bg = if (selected) CoShellMint else Color.White
    val textColor = if (selected) CoShellInk else CoShellInk
    val border = if (selected) null else BorderStroke(1.dp, CoShellInk.copy(alpha = 0.2f))
    androidx.compose.material3.Surface(
        onClick = onClick,
        shape = shape,
        color = bg,
        border = border,
    ) {
        Text(
            text = label,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            color = textColor,
        )
    }
}

@Composable
private fun DeviceNameField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String = stringResource(R.string.add_device_name_placeholder),
) {
    val shape = RoundedCornerShape(12.dp)
    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .border(width = 1.5.dp, color = CoShellMint, shape = shape)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        textStyle = MaterialTheme.typography.bodyLarge.copy(color = MaterialTheme.colorScheme.onSurface),
        singleLine = true,
        cursorBrush = SolidColor(CoShellMint),
        decorationBox = { inner ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(modifier = Modifier.weight(1f)) {
                    if (value.isEmpty()) {
                        Text(
                            text = placeholder,
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    inner()
                }
                if (value.isNotEmpty()) {
                    IconButton(onClick = { onValueChange("") }, modifier = Modifier.size(32.dp)) {
                        Icon(
                            imageVector = Icons.Filled.Clear,
                            contentDescription = stringResource(R.string.room_add_clear_name),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        },
    )
}

@Composable
private fun AddDeviceSuccessContent(deviceName: String, roomName: String) {
    val roomPart = if (roomName.isNotBlank()) {
        stringResource(R.string.add_device_success_room_part, roomName)
    } else {
        ""
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        Box(
            modifier = Modifier
                .size(80.dp)
                .border(3.dp, CoShellMint, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Filled.Check,
                contentDescription = null,
                tint = CoShellMint,
                modifier = Modifier.size(36.dp),
            )
        }
        Text(
            text = stringResource(R.string.add_device_success_title),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center,
        )
        Text(
            text = stringResource(R.string.add_device_success_detail, deviceName, roomPart),
            style = MaterialTheme.typography.bodyMedium,
            textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun AddDeviceSheetCloseButton(onClick: () -> Unit, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .size(40.dp)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .size(20.dp)
                .background(CoShellInk, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Filled.Close,
                contentDescription = stringResource(R.string.cancel),
                tint = Color.White,
                modifier = Modifier.size(10.dp),
            )
        }
    }
}

@Composable
private fun SheetPrimaryButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable RowScope.() -> Unit,
) {
    ZhijiaButton(
        onClick = onClick,
        modifier = modifier.height(SheetButtonHeight),
        shape = SheetButtonShape,
        colors = androidx.compose.material3.ButtonDefaults.buttonColors(
            containerColor = CoShellMint,
            contentColor = CoShellInk,
        ),
        content = content,
    )
}

@Composable
private fun SheetStepFooter(
    primaryLabel: String,
    showBack: Boolean,
    onPrimary: () -> Unit,
    onBack: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = SheetHorizontalPadding),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        SheetPrimaryButton(onClick = onPrimary, modifier = Modifier.fillMaxWidth()) {
            Text(primaryLabel)
        }
        if (showBack) {
            TextButton(onClick = onBack) {
                Text(text = stringResource(R.string.back), color = CoShellMint)
            }
        }
    }
}