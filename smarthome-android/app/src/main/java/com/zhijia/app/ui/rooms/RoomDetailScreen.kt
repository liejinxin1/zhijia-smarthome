package com.zhijia.app.ui.rooms

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import com.zhijia.app.ui.theme.ZhijiaNestedTopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.zhijia.app.R
import com.zhijia.app.data.api.model.CloudDevice
import com.zhijia.app.ui.home.FrequentDeviceGridCard
import com.zhijia.app.ui.home.FrequentDeviceUi
import com.zhijia.app.ui.theme.ZhijiaButton
import com.zhijia.app.ui.theme.ZhijiaMainTabPageTitle

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RoomDetailScreen(
    roomName: String,
    photoResId: Int,
    devices: List<CloudDevice>,
    roomListed: Boolean,
    title: (CloudDevice) -> String,
    deviceOnline: (CloudDevice) -> Boolean,
    powerOn: (CloudDevice) -> Boolean,
    canTogglePower: (CloudDevice) -> Boolean,
    onPowerChange: (CloudDevice, Boolean) -> Unit,
    onOpenDevice: (String) -> Unit,
    onBack: () -> Unit,
) {
    Scaffold(
        topBar = {
            ZhijiaNestedTopAppBar(
                title = { Text(roomName, style = ZhijiaMainTabPageTitle) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back))
                    }
                },
            )
        },
    ) { padding ->
        when {
            !roomListed -> RoomDetailNotFound(padding, onBack)
            devices.isEmpty() -> RoomDetailEmptyDevices(
                padding = padding,
                roomName = roomName,
                photoResId = photoResId,
            )
            else -> RoomDetailWithDevices(
                padding = padding,
                roomName = roomName,
                photoResId = photoResId,
                devices = devices,
                title = title,
                deviceOnline = deviceOnline,
                powerOn = powerOn,
                canTogglePower = canTogglePower,
                onPowerChange = onPowerChange,
                onOpenDevice = onOpenDevice,
            )
        }
    }
}

@Composable
private fun RoomDetailNotFound(
    padding: androidx.compose.foundation.layout.PaddingValues,
    onBack: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(padding),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(
                text = stringResource(R.string.room_not_found),
                style = MaterialTheme.typography.bodyLarge,
            )
            ZhijiaButton(onClick = onBack) {
                Text(stringResource(R.string.back))
            }
        }
    }
}

@Composable
private fun RoomDetailEmptyDevices(
    padding: androidx.compose.foundation.layout.PaddingValues,
    roomName: String,
    photoResId: Int,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(padding)
            .padding(horizontal = 20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        RoomHeroImage(roomName, photoResId, poweredOn = 0, total = 0)
        Text(
            text = stringResource(R.string.room_devices_empty),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 8.dp),
        )
    }
}

@Composable
private fun RoomDetailWithDevices(
    padding: androidx.compose.foundation.layout.PaddingValues,
    roomName: String,
    photoResId: Int,
    devices: List<CloudDevice>,
    title: (CloudDevice) -> String,
    deviceOnline: (CloudDevice) -> Boolean,
    powerOn: (CloudDevice) -> Boolean,
    canTogglePower: (CloudDevice) -> Boolean,
    onPowerChange: (CloudDevice, Boolean) -> Unit,
    onOpenDevice: (String) -> Unit,
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(padding),
        contentPadding = PaddingValues(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Box(modifier = Modifier.padding(horizontal = 20.dp)) {
                RoomHeroImage(
                    roomName = roomName,
                    photoResId = photoResId,
                    poweredOn = devices.count(powerOn),
                    total = devices.size,
                )
            }
        }
        item {
            Text(
                text = stringResource(R.string.room_detail_devices),
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp),
            )
        }
        val pairs = devices.chunked(2)
        items(pairs) { rowDevices ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                rowDevices.forEach { device ->
                    val online = deviceOnline(device)
                    FrequentDeviceGridCard(
                        device = FrequentDeviceUi(
                            id = device.id,
                            title = title(device),
                            subtitle = if (online) {
                                stringResource(R.string.status_online)
                            } else {
                                stringResource(R.string.status_offline)
                            },
                            online = online,
                            powerOn = powerOn(device),
                            icon = cloudDeviceTypeIcon(device),
                            switchEnabled = canTogglePower(device),
                        ),
                        onOpen = { onOpenDevice(device.id) },
                        onPowerChange = { on -> onPowerChange(device, on) },
                        modifier = Modifier.weight(1f),
                    )
                }
                if (rowDevices.size == 1) {
                    Box(modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun RoomHeroImage(
    roomName: String,
    photoResId: Int,
    poweredOn: Int,
    total: Int,
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(171f / 120f)
            .clip(RoundedCornerShape(16.dp)),
    ) {
        Image(
            painter = painterResource(photoResId),
            contentDescription = null,
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Crop,
        )
        Column(
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(12.dp),
        ) {
            Text(
                text = roomName,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = Color.White,
            )
            if (total > 0) {
                Text(
                    text = stringResource(R.string.rooms_power_status, poweredOn, total),
                    style = MaterialTheme.typography.labelLarge,
                    color = Color.White.copy(alpha = 0.92f),
                )
            }
        }
    }
}