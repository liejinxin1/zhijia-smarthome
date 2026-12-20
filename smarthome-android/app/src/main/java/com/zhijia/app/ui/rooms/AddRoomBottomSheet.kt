package com.zhijia.app.ui.rooms

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.zhijia.app.R
import com.zhijia.app.data.api.model.CloudDevice
import com.zhijia.app.data.storage.AddUserRoomResult
import com.zhijia.app.ui.theme.ZhijiaButton
import com.zhijia.app.ui.theme.ZhijiaOutlinedButton
import com.zhijia.app.ui.theme.ZhijiaTextButton

private enum class AddRoomStep {
    Name,
    Photo,
    Devices,
    Success,
}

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

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(
                text = when (step) {
                    AddRoomStep.Name -> stringResource(R.string.room_add_step_name)
                    AddRoomStep.Photo -> stringResource(R.string.room_add_step_photo)
                    AddRoomStep.Devices -> stringResource(R.string.room_add_step_devices)
                    AddRoomStep.Success -> stringResource(R.string.room_add_step_success)
                },
                style = MaterialTheme.typography.titleLarge,
            )
            when (step) {
                AddRoomStep.Name -> {
                    OutlinedTextField(
                        value = roomName,
                        onValueChange = {
                            roomName = it
                            nameError = null
                        },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text(stringResource(R.string.room_add_name_label)) },
                        isError = nameError != null,
                        supportingText = nameError?.let { { Text(it) } },
                        singleLine = true,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        ZhijiaOutlinedButton(onClick = onDismiss, modifier = Modifier.weight(1f)) {
                            Text(stringResource(R.string.cancel))
                        }
                        ZhijiaButton(
                            onClick = {
                                val trimmed = roomName.trim()
                                when {
                                    trimmed.isEmpty() -> nameError = errNameRequired
                                    existingRoomNames.contains(trimmed) -> nameError = errDuplicate
                                    else -> {
                                        nameError = null
                                        step = AddRoomStep.Photo
                                    }
                                }
                            },
                            modifier = Modifier.weight(1f),
                        ) {
                            Text(stringResource(R.string.next))
                        }
                    }
                }
                AddRoomStep.Photo -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        RoomPhotoResources.selectablePhotoAssets.take(3).forEach { asset ->
                            PhotoChoice(
                                asset = asset,
                                selected = selectedPhotoAsset == asset,
                                onSelect = { selectedPhotoAsset = asset },
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        RoomPhotoResources.selectablePhotoAssets.drop(3).forEach { asset ->
                            PhotoChoice(
                                asset = asset,
                                selected = selectedPhotoAsset == asset,
                                onSelect = { selectedPhotoAsset = asset },
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        ZhijiaTextButton(onClick = { step = AddRoomStep.Name }) {
                            Text(stringResource(R.string.back))
                        }
                        ZhijiaButton(
                            onClick = { step = AddRoomStep.Devices },
                            modifier = Modifier.weight(1f),
                        ) {
                            Text(stringResource(R.string.next))
                        }
                    }
                }
                AddRoomStep.Devices -> {
                    if (devices.isEmpty()) {
                        Text(
                            text = stringResource(R.string.room_add_no_devices_hint),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    } else {
                        devices.forEach { device ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        selectedDeviceIds = if (device.id in selectedDeviceIds) {
                                            selectedDeviceIds - device.id
                                        } else {
                                            selectedDeviceIds + device.id
                                        }
                                    },
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Checkbox(
                                    checked = device.id in selectedDeviceIds,
                                    onCheckedChange = { checked ->
                                        selectedDeviceIds = if (checked) {
                                            selectedDeviceIds + device.id
                                        } else {
                                            selectedDeviceIds - device.id
                                        }
                                    },
                                )
                                Text(deviceTitle(device), modifier = Modifier.padding(start = 4.dp))
                            }
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        ZhijiaTextButton(onClick = { step = AddRoomStep.Photo }) {
                            Text(stringResource(R.string.back))
                        }
                        ZhijiaButton(
                            onClick = {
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
                            },
                            modifier = Modifier.weight(1f),
                        ) {
                            Text(stringResource(R.string.room_add_confirm))
                        }
                    }
                }
                AddRoomStep.Success -> {
                    Text(
                        text = stringResource(R.string.room_add_success_body, roomName.trim()),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    ZhijiaButton(
                        onClick = onDismiss,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(stringResource(R.string.done))
                    }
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
    val border = if (selected) {
        BorderStroke(2.dp, MaterialTheme.colorScheme.primary)
    } else {
        BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    }
    Surface(
        onClick = onSelect,
        modifier = modifier.aspectRatio(171f / 120f),
        shape = RoundedCornerShape(12.dp),
        border = border,
    ) {
        Image(
            painter = painterResource(RoomPhotoResources.resIdForAsset(asset)),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}