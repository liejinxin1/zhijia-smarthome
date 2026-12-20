package com.zhijia.app.ui.rooms

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zhijia.app.R
import com.zhijia.app.data.api.model.CloudDevice
import com.zhijia.app.data.storage.AddUserRoomResult
import com.zhijia.app.ui.theme.CoShellCardIconBadge
import com.zhijia.app.ui.theme.CoShellInk
import com.zhijia.app.ui.theme.CoShellMint
import com.zhijia.app.ui.theme.ZhijiaButton

private enum class AddRoomStep {
    Name,
    Photo,
    Devices,
    Success,
}

/** 添加房间弹层专用主按钮圆角与高度，不改动全局 [com.zhijia.app.ui.theme.ZhijiaButtonShape]。 */
private val AddRoomSheetButtonShape = RoundedCornerShape(8.dp)
private val AddRoomSheetButtonHeight = 44.dp
private val AddRoomSheetHorizontalPadding = 18.dp

/** 步骤标题（房间名等）字号，对齐 390 宽设计稿约 16–17sp。 */
private val AddRoomStepTitleStyle
    @Composable get() = MaterialTheme.typography.titleMedium.copy(
        fontSize = 17.sp,
        lineHeight = 22.sp,
        fontWeight = FontWeight.Bold,
        color = CoShellInk,
    )

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddRoomBottomSheet(
    devices: List<CloudDevice>,
    deviceTitle: (CloudDevice) -> String,
    existingRoomNames: Set<String>,
    onComplete: (
        roomName: String,
        photoAsset: String,
        selectedDeviceIds: Set<String>,
    ) -> AddUserRoomResult,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var step by remember { mutableStateOf(AddRoomStep.Name) }
    var roomName by remember { mutableStateOf("") }
    var nameError by remember { mutableStateOf<String?>(null) }
    var selectedPhotoAsset by remember { mutableStateOf(RoomPhotoResources.selectablePhotoAssets.first()) }
    var selectedDeviceIds by remember { mutableStateOf(setOf<String>()) }
    val errNameRequired = stringResource(R.string.room_add_name_required)
    val errDuplicate = stringResource(R.string.room_add_duplicate)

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
                AddRoomCloseButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        // 40dp 热区套 20dp 圆底：top/end 各少 10dp，可见圆仍距弹层顶 18dp、右 20dp
                        .padding(top = 8.dp, end = 10.dp),
                )
                when (step) {
                    AddRoomStep.Name -> {
                        Text(
                            text = stringResource(R.string.room_add_title_name),
                            style = AddRoomStepTitleStyle,
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .padding(
                                    start = AddRoomSheetHorizontalPadding,
                                    top = 18.dp,
                                    end = 56.dp,
                                ),
                        )
                    }
                    AddRoomStep.Photo -> Unit
                    AddRoomStep.Devices -> {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(
                                    top = 52.dp,
                                    start = AddRoomSheetHorizontalPadding,
                                    end = AddRoomSheetHorizontalPadding + 36.dp,
                                ),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Text(
                                text = stringResource(R.string.room_add_devices_to),
                                style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                            )
                            Text(
                                text = roomName.trim(),
                                style = AddRoomStepTitleStyle.copy(fontWeight = FontWeight.SemiBold),
                                textAlign = TextAlign.Center,
                            )
                        }
                    }
                    else -> Unit
                }
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = AddRoomSheetHorizontalPadding),
            ) {
                when (step) {
                    AddRoomStep.Name -> {
                        // 标题底(~40dp)到输入框：头区底(~48dp)差 8dp，再补 30dp ≈ 38dp（关闭顶 8dp 不影响可见圆 18dp）
                        Spacer(Modifier.height(30.dp))
                        RoomNameInput(
                            value = roomName,
                            onValueChange = {
                                roomName = it
                                nameError = null
                            },
                            error = nameError,
                        )
                        Spacer(Modifier.height(100.dp))
                    }
                    AddRoomStep.Photo -> {
                        Spacer(Modifier.height(12.dp))
                        RoomPhotoGrid(
                            selectedAsset = selectedPhotoAsset,
                            onSelect = { selectedPhotoAsset = it },
                        )
                        Spacer(Modifier.height(15.dp))
                    }
                    AddRoomStep.Devices -> {
                        Spacer(Modifier.height(28.dp))
                        if (devices.isEmpty()) {
                            Text(
                                text = stringResource(R.string.room_add_no_devices_hint),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        } else {
                            RoomDevicePickGrid(
                                devices = devices,
                                deviceTitle = deviceTitle,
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
                    AddRoomStep.Success -> {
                        AddRoomSuccessContent(roomName = roomName.trim())
                    }
                }
            }
            when (step) {
                AddRoomStep.Success -> {
                    AddRoomPrimaryButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = AddRoomSheetHorizontalPadding)
                            .padding(top = 16.dp),
                    ) {
                        Text(stringResource(R.string.done))
                    }
                }
                else -> {
                    AddRoomStepFooter(
                        primaryLabel = stringResource(R.string.room_add_continue),
                        onPrimary = {
                            when (step) {
                                AddRoomStep.Name -> {
                                    val trimmed = roomName.trim()
                                    when {
                                        trimmed.isEmpty() -> nameError = errNameRequired
                                        existingRoomNames.contains(trimmed) -> nameError = errDuplicate
                                        else -> {
                                            nameError = null
                                            step = AddRoomStep.Photo
                                        }
                                    }
                                }
                                AddRoomStep.Photo -> step = AddRoomStep.Devices
                                AddRoomStep.Devices -> {
                                    when (
                                        onComplete(
                                            roomName.trim(),
                                            selectedPhotoAsset,
                                            selectedDeviceIds,
                                        )
                                    ) {
                                        AddUserRoomResult.Duplicate -> {
                                            nameError = errDuplicate
                                            step = AddRoomStep.Name
                                        }
                                        AddUserRoomResult.InvalidName -> {
                                            nameError = errNameRequired
                                            step = AddRoomStep.Name
                                        }
                                        AddUserRoomResult.Ok -> step = AddRoomStep.Success
                                    }
                                }
                                AddRoomStep.Success -> Unit
                            }
                        },
                        onBack = {
                            when (step) {
                                AddRoomStep.Name -> onDismiss()
                                AddRoomStep.Photo -> step = AddRoomStep.Name
                                AddRoomStep.Devices -> step = AddRoomStep.Photo
                                AddRoomStep.Success -> Unit
                            }
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun AddRoomCloseButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    // 可见圆底约 20dp，点击热区约 40dp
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
private fun AddRoomPrimaryButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable RowScope.() -> Unit,
) {
    ZhijiaButton(
        onClick = onClick,
        modifier = modifier.height(AddRoomSheetButtonHeight),
        shape = AddRoomSheetButtonShape,
        colors = androidx.compose.material3.ButtonDefaults.buttonColors(
            containerColor = CoShellMint,
            contentColor = CoShellInk,
        ),
        content = content,
    )
}

@Composable
private fun AddRoomStepFooter(
    primaryLabel: String,
    onPrimary: () -> Unit,
    onBack: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = AddRoomSheetHorizontalPadding),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        AddRoomPrimaryButton(
            onClick = onPrimary,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(primaryLabel)
        }
        androidx.compose.material3.TextButton(onClick = onBack) {
            Text(
                text = stringResource(R.string.back),
                color = CoShellMint,
            )
        }
    }
}

@Composable
private fun RoomNameInput(
    value: String,
    onValueChange: (String) -> Unit,
    error: String?,
) {
    val shape = RoundedCornerShape(12.dp)
    val borderColor = if (error != null) {
        MaterialTheme.colorScheme.error
    } else {
        CoShellMint
    }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            modifier = Modifier
                .fillMaxWidth()
                .clip(shape)
                .border(width = 1.5.dp, color = borderColor, shape = shape)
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
                                text = stringResource(R.string.room_add_name_placeholder),
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        inner()
                    }
                    if (value.isNotEmpty()) {
                        IconButton(
                            onClick = { onValueChange("") },
                            modifier = Modifier.size(32.dp),
                        ) {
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
        error?.let {
            Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun RoomPhotoGrid(
    selectedAsset: String,
    onSelect: (String) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        RoomPhotoResources.selectablePhotoAssets.chunked(2).forEach { rowAssets ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                rowAssets.forEach { asset ->
                    PhotoChoice(
                        asset = asset,
                        selected = selectedAsset == asset,
                        onSelect = { onSelect(asset) },
                        modifier = Modifier.weight(1f),
                    )
                }
                if (rowAssets.size == 1) {
                    Spacer(Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun PhotoChoice(
    asset: String,
    selected: Boolean,
    onSelect: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .aspectRatio(171f / 120f)
            .clip(RoundedCornerShape(12.dp))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onSelect,
            ),
    ) {
        Image(
            painter = painterResource(RoomPhotoResources.resIdForAsset(asset)),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.matchParentSize(),
        )
        if (selected) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(Color.Black.copy(alpha = 0.3f)),
            )
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(8.dp)
                    .size(28.dp)
                    .background(Color.White, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Filled.Check,
                    contentDescription = null,
                    tint = CoShellMint,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}

@Composable
private fun RoomDevicePickGrid(
    devices: List<CloudDevice>,
    deviceTitle: (CloudDevice) -> String,
    selectedIds: Set<String>,
    onToggle: (String) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        devices.chunked(2).forEach { rowDevices ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                rowDevices.forEach { device ->
                    DevicePickCard(
                        title = deviceTitle(device),
                        icon = cloudDeviceTypeIcon(device),
                        selected = device.id in selectedIds,
                        onClick = { onToggle(device.id) },
                        modifier = Modifier.weight(1f),
                    )
                }
                if (rowDevices.size == 1) {
                    Spacer(Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun DevicePickCard(
    title: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    // 白底卡片 + 浅描边，避免与白色弹层融在一起
    Card(
        onClick = onClick,
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        border = BorderStroke(1.dp, CoShellInk.copy(alpha = 0.1f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                CoShellCardIconBadge(
                    icon = icon,
                    containerColor = MaterialTheme.colorScheme.surfaceVariant,
                    iconTint = CoShellInk,
                )
                RoomPickCheckIndicator(selected = selected)
            }
            Text(title, style = MaterialTheme.typography.titleSmall, maxLines = 2)
        }
    }
}

@Composable
private fun RoomPickCheckIndicator(selected: Boolean) {
    if (selected) {
        Box(
            modifier = Modifier
                .size(26.dp)
                .border(2.dp, CoShellMint, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Filled.Check,
                contentDescription = null,
                tint = CoShellMint,
                modifier = Modifier.size(15.dp),
            )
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
private fun AddRoomSuccessContent(roomName: String) {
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
            text = stringResource(R.string.room_add_success_added, roomName),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center,
        )
    }
}
