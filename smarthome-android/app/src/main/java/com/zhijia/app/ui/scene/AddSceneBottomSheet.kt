package com.zhijia.app.ui.scene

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
import androidx.compose.material.icons.filled.Nightlight
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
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
import com.zhijia.app.data.api.model.CloudDevice
import com.zhijia.app.data.model.SceneIcon
import com.zhijia.app.data.storage.SavedSceneRecord
import com.zhijia.app.data.storage.newHomeSceneId
import com.zhijia.app.ui.rooms.cloudDeviceTypeIcon
import com.zhijia.app.ui.theme.CoShellCardIconBadge
import com.zhijia.app.ui.theme.CoShellInk
import com.zhijia.app.ui.theme.CoShellMint
import com.zhijia.app.ui.theme.ZhijiaButton

private enum class AddSceneStep {
    Entry,
    Name,
    PickDevices,
    SetActions,
    Success,
}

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
fun AddSceneBottomSheet(
    devices: List<CloudDevice>,
    deviceTitle: (CloudDevice) -> String,
    deviceRoom: (CloudDevice) -> String?,
    roomFilterNames: List<String>,
    devicePowerOn: (CloudDevice) -> Boolean,
    onSave: (SavedSceneRecord) -> Boolean,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val sheetScroll = rememberScrollState()
    var step by remember { mutableStateOf(AddSceneStep.Entry) }
    var sceneName by remember { mutableStateOf("") }
    var sceneIcon by remember { mutableStateOf(SceneIcon.Custom) }
    var nameError by remember { mutableStateOf<String?>(null) }
    var selectedDeviceIds by remember { mutableStateOf(setOf<String>()) }
    var devicePowerMap by remember { mutableStateOf(mapOf<String, Boolean>()) }
    var roomFilter by remember { mutableStateOf<String?>(null) }

    val errNameRequired = stringResource(R.string.scene_add_name_required)
    val morningLabel = stringResource(R.string.scene_template_morning)
    val nightLabel = stringResource(R.string.scene_template_night)

    fun devicesForFilter(): List<CloudDevice> {
        val filter = roomFilter?.trim().orEmpty()
        if (filter.isEmpty()) return devices
        return devices.filter { deviceRoom(it)?.trim() == filter }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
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
                SceneSheetCloseButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(top = 8.dp, end = 10.dp),
                )
                val title = when (step) {
                    AddSceneStep.Entry -> stringResource(R.string.scene_add_title)
                    AddSceneStep.Name -> stringResource(R.string.scene_add_step_name)
                    AddSceneStep.PickDevices -> stringResource(R.string.scene_add_step_devices, sceneName.trim())
                    AddSceneStep.SetActions -> stringResource(R.string.scene_add_step_actions)
                    AddSceneStep.Success -> stringResource(R.string.scene_add_success_title)
                }
                if (step != AddSceneStep.Success) {
                    Text(
                        text = title,
                        style = SheetStepTitleStyle,
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(start = SheetHorizontalPadding, top = 18.dp, end = 56.dp),
                    )
                }
            }

            // 全弹层唯一纵向滚动，避免嵌套崩溃
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(sheetScroll)
                    .padding(horizontal = SheetHorizontalPadding),
            ) {
                when (step) {
                    AddSceneStep.Entry -> {
                        Spacer(Modifier.height(28.dp))
                        Text(
                            stringResource(R.string.scene_suggested_label),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Spacer(Modifier.height(12.dp))
                        SuggestedSceneRow(
                            label = morningLabel,
                            icon = Icons.Filled.WbSunny,
                            onClick = {
                                sceneName = morningLabel
                                sceneIcon = SceneIcon.Morning
                                step = AddSceneStep.Name
                            },
                        )
                        Spacer(Modifier.height(10.dp))
                        SuggestedSceneRow(
                            label = nightLabel,
                            icon = Icons.Filled.Nightlight,
                            onClick = {
                                sceneName = nightLabel
                                sceneIcon = SceneIcon.Night
                                step = AddSceneStep.Name
                            },
                        )
                        Spacer(Modifier.height(20.dp))
                        Text(
                            text = stringResource(R.string.scene_add_or),
                            modifier = Modifier.fillMaxWidth(),
                            textAlign = TextAlign.Center,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(Modifier.height(16.dp))
                        SceneSheetPrimaryButton(
                            onClick = {
                                sceneName = ""
                                sceneIcon = SceneIcon.Custom
                                step = AddSceneStep.Name
                            },
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(stringResource(R.string.scene_add_create_new))
                        }
                        Spacer(Modifier.height(32.dp))
                    }
                    AddSceneStep.Name -> {
                        Spacer(Modifier.height(30.dp))
                        SceneNameField(
                            value = sceneName,
                            onValueChange = {
                                sceneName = it
                                nameError = null
                            },
                            error = nameError,
                        )
                        Spacer(Modifier.height(80.dp))
                    }
                    AddSceneStep.PickDevices -> {
                        Spacer(Modifier.height(20.dp))
                        if (roomFilterNames.isNotEmpty()) {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                RoomFilterChip(
                                    label = stringResource(R.string.scene_filter_all),
                                    selected = roomFilter == null,
                                    onClick = { roomFilter = null },
                                )
                                roomFilterNames.forEach { room ->
                                    RoomFilterChip(
                                        label = room,
                                        selected = roomFilter == room,
                                        onClick = { roomFilter = room },
                                    )
                                }
                            }
                            Spacer(Modifier.height(16.dp))
                        }
                        val visible = devicesForFilter()
                        if (devices.isEmpty()) {
                            Text(
                                stringResource(R.string.scene_add_no_devices),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        } else if (visible.isEmpty()) {
                            Text(
                                stringResource(R.string.scene_add_no_devices_in_room),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        } else {
                            SceneDevicePickList(
                                devices = visible,
                                deviceTitle = deviceTitle,
                                deviceRoom = deviceRoom,
                                selectedIds = selectedDeviceIds,
                                onToggle = { id ->
                                    selectedDeviceIds = if (id in selectedDeviceIds) {
                                        selectedDeviceIds - id
                                    } else {
                                        selectedDeviceIds + id
                                    }
                                },
                            )
                        }
                        Spacer(Modifier.height(48.dp))
                    }
                    AddSceneStep.SetActions -> {
                        Spacer(Modifier.height(20.dp))
                        val picked = devices.filter { it.id in selectedDeviceIds }
                        if (picked.isEmpty()) {
                            Text(
                                stringResource(R.string.scene_add_no_devices_picked),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        } else {
                            picked.forEach { device ->
                                SceneActionRow(
                                    title = deviceTitle(device),
                                    subtitle = deviceRoom(device).orEmpty(),
                                    icon = cloudDeviceTypeIcon(device),
                                    powerOn = devicePowerMap[device.id] == true,
                                    onToggle = { on ->
                                        devicePowerMap = devicePowerMap + (device.id to on)
                                    },
                                )
                                Spacer(Modifier.height(10.dp))
                            }
                        }
                        Spacer(Modifier.height(40.dp))
                    }
                    AddSceneStep.Success -> {
                        SceneSuccessContent(sceneName = sceneName.trim())
                    }
                }
            }

            when (step) {
                AddSceneStep.Entry -> Unit
                AddSceneStep.Success -> {
                    SceneSheetPrimaryButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = SheetHorizontalPadding)
                            .padding(top = 16.dp),
                    ) {
                        Text(stringResource(R.string.done))
                    }
                }
                else -> {
                    SceneStepFooter(
                        primaryLabel = if (step == AddSceneStep.SetActions) {
                            stringResource(R.string.scene_add_confirm)
                        } else {
                            stringResource(R.string.room_add_continue)
                        },
                        showBack = step != AddSceneStep.Entry,
                        onPrimary = {
                            when (step) {
                                AddSceneStep.Name -> {
                                    if (sceneName.trim().isEmpty()) {
                                        nameError = errNameRequired
                                    } else {
                                        nameError = null
                                        step = AddSceneStep.PickDevices
                                    }
                                }
                                AddSceneStep.PickDevices -> {
                                    val defaults = selectedDeviceIds.associateWith { id ->
                                        val device = devices.firstOrNull { it.id == id }
                                        if (device != null) devicePowerOn(device) else false
                                    }
                                    devicePowerMap = defaults
                                    step = AddSceneStep.SetActions
                                }
                                AddSceneStep.SetActions -> {
                                    val actions = selectedDeviceIds.associateWith { id ->
                                        devicePowerMap[id] == true
                                    }
                                    val record = SavedSceneRecord(
                                        id = newHomeSceneId(),
                                        name = sceneName.trim(),
                                        icon = sceneIcon,
                                        deviceActions = actions,
                                    )
                                    if (onSave(record)) {
                                        step = AddSceneStep.Success
                                    }
                                }
                                else -> Unit
                            }
                        },
                        onBack = {
                            when (step) {
                                AddSceneStep.Name -> step = AddSceneStep.Entry
                                AddSceneStep.PickDevices -> step = AddSceneStep.Name
                                AddSceneStep.SetActions -> step = AddSceneStep.PickDevices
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
private fun SuggestedSceneRow(
    label: String,
    icon: ImageVector,
    onClick: () -> Unit,
) {
    Card(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            CoShellCardIconBadge(
                icon = icon,
                containerColor = MaterialTheme.colorScheme.secondaryContainer,
                iconTint = MaterialTheme.colorScheme.onSecondaryContainer,
            )
            Text(label, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun RoomFilterChip(label: String, selected: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(8.dp)
    Surface(
        onClick = onClick,
        shape = shape,
        color = if (selected) CoShellMint else Color.White,
        border = if (selected) null else BorderStroke(1.dp, CoShellInk.copy(alpha = 0.2f)),
    ) {
        Text(
            text = label,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
        )
    }
}

@Composable
private fun SceneDevicePickList(
    devices: List<CloudDevice>,
    deviceTitle: (CloudDevice) -> String,
    deviceRoom: (CloudDevice) -> String?,
    selectedIds: Set<String>,
    onToggle: (String) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        devices.forEach { device ->
            val selected = device.id in selectedIds
            Card(
                onClick = { onToggle(device.id) },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                border = BorderStroke(1.dp, CoShellInk.copy(alpha = 0.1f)),
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        CoShellCardIconBadge(
                            icon = cloudDeviceTypeIcon(device),
                            containerColor = MaterialTheme.colorScheme.surfaceVariant,
                            iconTint = CoShellInk,
                        )
                        Column {
                            Text(deviceTitle(device), style = MaterialTheme.typography.titleSmall)
                            deviceRoom(device)?.let {
                                Text(
                                    it,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                    ScenePickIndicator(selected = selected)
                }
            }
        }
    }
}

@Composable
private fun SceneActionRow(
    title: String,
    subtitle: String,
    icon: ImageVector,
    powerOn: Boolean,
    onToggle: (Boolean) -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            CoShellCardIconBadge(
                icon = icon,
                containerColor = MaterialTheme.colorScheme.surfaceVariant,
                iconTint = CoShellInk,
            )
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 12.dp),
            ) {
                Text(title, style = MaterialTheme.typography.titleSmall)
                if (subtitle.isNotBlank()) {
                    Text(
                        subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Switch(
                checked = powerOn,
                onCheckedChange = onToggle,
                colors = SwitchDefaults.colors(
                    checkedTrackColor = CoShellMint,
                    checkedThumbColor = CoShellInk,
                ),
            )
        }
    }
}

@Composable
private fun ScenePickIndicator(selected: Boolean) {
    if (selected) {
        Box(
            modifier = Modifier
                .size(26.dp)
                .border(2.dp, CoShellMint, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Filled.Check, contentDescription = null, tint = CoShellMint, modifier = Modifier.size(15.dp))
        }
    } else {
        Box(
            modifier = Modifier
                .size(26.dp)
                .border(1.5.dp, CoShellInk.copy(alpha = 0.35f), CircleShape),
        )
    }
}

@Composable
private fun SceneNameField(
    value: String,
    onValueChange: (String) -> Unit,
    error: String?,
) {
    val shape = RoundedCornerShape(12.dp)
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            modifier = Modifier
                .fillMaxWidth()
                .clip(shape)
                .border(1.5.dp, if (error != null) MaterialTheme.colorScheme.error else CoShellMint, shape)
                .padding(horizontal = 16.dp, vertical = 14.dp),
            textStyle = MaterialTheme.typography.bodyLarge,
            singleLine = true,
            cursorBrush = SolidColor(CoShellMint),
            decorationBox = { inner ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.weight(1f)) {
                        if (value.isEmpty()) {
                            Text(
                                stringResource(R.string.scene_add_name_placeholder),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        inner()
                    }
                    if (value.isNotEmpty()) {
                        IconButton(onClick = { onValueChange("") }, modifier = Modifier.size(32.dp)) {
                            Icon(Icons.Filled.Clear, contentDescription = null)
                        }
                    }
                }
            },
        )
        error?.let {
            Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun SceneSuccessContent(sceneName: String) {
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
            Icon(Icons.Filled.Check, contentDescription = null, tint = CoShellMint, modifier = Modifier.size(36.dp))
        }
        Text(
            text = stringResource(R.string.scene_add_success_body, sceneName),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun SceneSheetCloseButton(onClick: () -> Unit, modifier: Modifier = Modifier) {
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
            Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.cancel), tint = Color.White, modifier = Modifier.size(10.dp))
        }
    }
}

@Composable
private fun SceneSheetPrimaryButton(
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
private fun SceneStepFooter(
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
        SceneSheetPrimaryButton(onClick = onPrimary, modifier = Modifier.fillMaxWidth()) {
            Text(primaryLabel)
        }
        if (showBack) {
            TextButton(onClick = onBack) {
                Text(stringResource(R.string.back), color = CoShellMint)
            }
        }
    }
}