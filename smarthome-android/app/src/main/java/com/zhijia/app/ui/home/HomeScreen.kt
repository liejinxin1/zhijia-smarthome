package com.zhijia.app.ui.home

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.zhijia.app.R
import com.zhijia.app.data.api.model.CloudDevice
import com.zhijia.app.data.mock.EmptyDeviceRepository
import com.zhijia.app.data.model.Device
import com.zhijia.app.data.model.DeviceKind
import com.zhijia.app.di.GraphFactory
import com.zhijia.app.ui.theme.ZhijiaTheme
import com.zhijia.app.ui.theme.ZhijiaTextButton

@Composable
fun HomeScreen(
    homeName: String,
    cloudDevices: List<CloudDevice> = emptyList(),
    cloudTitle: (CloudDevice) -> String = { it.name ?: it.model ?: it.id },
    cloudRoom: (CloudDevice) -> String? = { null },
    cloudMqttState: (CloudDevice) -> String? = { null },
    cloudDeviceOnline: (CloudDevice) -> Boolean = { it.online },
    mqttAlert: String? = null,
    labMode: Boolean = false,
    onAddDevice: () -> Unit = {},
    onOpenDevice: (String) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val viewModel: HomeViewModel = viewModel(
        key = "home-cloud",
        factory = GraphFactory { HomeViewModel(EmptyDeviceRepository()) },
    )
    HomeContent(
        homeName = homeName,
        devices = viewModel.devices,
        cloudDevices = cloudDevices,
        cloudTitle = cloudTitle,
        cloudRoom = cloudRoom,
        cloudMqttState = cloudMqttState,
        cloudDeviceOnline = cloudDeviceOnline,
        mqttAlert = mqttAlert,
        labMode = labMode,
        onAddDevice = onAddDevice,
        onOpenDevice = onOpenDevice,
        onPowerChange = viewModel::onPowerChange,
        modifier = modifier,
    )
}

@Composable
private fun HomeContent(
    homeName: String,
    devices: List<Device>,
    cloudDevices: List<CloudDevice>,
    cloudTitle: (CloudDevice) -> String,
    cloudRoom: (CloudDevice) -> String?,
    cloudMqttState: (CloudDevice) -> String?,
    cloudDeviceOnline: (CloudDevice) -> Boolean,
    mqttAlert: String?,
    labMode: Boolean,
    onAddDevice: () -> Unit,
    onOpenDevice: (String) -> Unit,
    onPowerChange: (String, Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val onlineCount = if (labMode) {
        cloudDevices.count(cloudDeviceOnline)
    } else {
        devices.count { it.online } + cloudDevices.count(cloudDeviceOnline)
    }
    val deviceCount = if (labMode) cloudDevices.size else devices.size + cloudDevices.size
    val listEmpty = if (labMode) cloudDevices.isEmpty() else devices.isEmpty()

    Column(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier.padding(start = 20.dp, top = 20.dp, end = 20.dp, bottom = 12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = if (homeName.isBlank()) {
                    stringResource(R.string.home_kicker)
                } else {
                    stringResource(R.string.home_kicker_named, homeName)
                },
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
            )
            Text(
                text = stringResource(R.string.home_title),
                style = MaterialTheme.typography.headlineMedium,
            )
            Text(
                text = stringResource(
                    if (labMode) R.string.home_subtitle_lab else R.string.home_subtitle,
                ),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            ZhijiaTextButton(onClick = onAddDevice) { Text(stringResource(R.string.add_device)) }
            mqttAlert?.let { alert ->
                Text(
                    text = alert,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(bottom = 8.dp),
                )
            }
            if (!labMode) {
                cloudDevices.forEach { device ->
                    CloudDeviceListCard(
                        device = device,
                        title = cloudTitle(device),
                        room = cloudRoom(device),
                        mqtt = cloudMqttState(device),
                        online = cloudDeviceOnline(device),
                        onOpen = { onOpenDevice(device.id) },
                    )
                }
            }
            Text(
                text = stringResource(R.string.home_summary, deviceCount, onlineCount),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 8.dp),
            )
        }
        if (listEmpty) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = stringResource(R.string.home_empty),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        } else if (labMode) {
            LazyColumn(
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                items(cloudDevices, key = { it.id }) { device ->
                    CloudDeviceListCard(
                        device = device,
                        title = cloudTitle(device),
                        room = cloudRoom(device),
                        mqtt = cloudMqttState(device),
                        online = cloudDeviceOnline(device),
                        onOpen = { onOpenDevice(device.id) },
                    )
                }
            }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                items(devices, key = { it.id }) { device ->
                    DeviceCard(
                        device = device,
                        onPowerChange = { isOn -> onPowerChange(device.id, isOn) },
                    )
                }
            }
        }
    }
}

@Composable
private fun CloudDeviceListCard(
    device: CloudDevice,
    title: String,
    room: String?,
    mqtt: String?,
    online: Boolean,
    onOpen: () -> Unit,
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onOpen),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
    ) {
        Column(Modifier.padding(16.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            val status = if (online) {
                stringResource(R.string.status_online)
            } else {
                stringResource(R.string.status_offline)
            }
            Text(
                listOfNotNull(room, mqtt, device.capabilitiesStatus, status).joinToString(" · "),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

private fun previewSampleDevices(): List<Device> = listOf(
    Device("light-living", "客厅主灯", "客厅", DeviceKind.Light, online = true, isOn = true),
    Device("ac-master", "主卧空调", "主卧", DeviceKind.AirConditioner, online = true, isOn = true),
)

@Preview(showBackground = true)
@Composable
private fun HomeContentPreview() {
    ZhijiaTheme {
        HomeContent(
            homeName = "示范家庭",
            devices = previewSampleDevices(),
            cloudDevices = emptyList(),
            cloudTitle = { it.id },
            cloudRoom = { null },
            cloudMqttState = { null },
            cloudDeviceOnline = { it.online },
            mqttAlert = null,
            labMode = false,
            onAddDevice = {},
            onOpenDevice = {},
            onPowerChange = { _, _ -> },
        )
    }
}
