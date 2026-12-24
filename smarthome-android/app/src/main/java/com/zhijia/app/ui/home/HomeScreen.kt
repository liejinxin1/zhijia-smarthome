package com.zhijia.app.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import com.zhijia.app.ui.theme.CoShellHomeAddButtonVisualSize
import com.zhijia.app.ui.theme.CoShellInk
import com.zhijia.app.ui.theme.CoShellMint
import com.zhijia.app.ui.theme.CoShellMintContainer
import com.zhijia.app.ui.theme.CoShellOnMint
import com.zhijia.app.ui.theme.CoShellCardIconGraphicSize
import com.zhijia.app.data.storage.SavedSceneRecord
import com.zhijia.app.ui.theme.ZhijiaButton
import com.zhijia.app.ui.theme.ZhijiaMainTabPageTitle
import com.zhijia.app.ui.theme.ZhijiaTheme
import androidx.compose.material3.SnackbarHostState

@Composable
fun HomeScreen(
    homeName: String,
    cloudDevices: List<CloudDevice> = emptyList(),
    cloudTitle: (CloudDevice) -> String = { it.name ?: it.model ?: it.id },
    cloudRoom: (CloudDevice) -> String? = { null },
    cloudDeviceOnline: (CloudDevice) -> Boolean = { it.online },
    cloudPowerOn: (CloudDevice) -> Boolean = { false },
    cloudCanTogglePower: (CloudDevice) -> Boolean = { false },
    onCloudPowerChange: (CloudDevice, Boolean) -> Unit = { _, _ -> },
    mqttAlert: String? = null,
    labMode: Boolean = false,
    onAddDevice: () -> Unit = {},
    sceneItems: List<HomeSceneItem> = emptyList(),
    onAddScene: () -> Unit = {},
    onActivateScene: (SavedSceneRecord) -> Unit = {},
    onOpenDevice: (String) -> Unit = {},
    snackbarHostState: SnackbarHostState? = null,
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
        cloudDeviceOnline = cloudDeviceOnline,
        cloudPowerOn = cloudPowerOn,
        cloudCanTogglePower = cloudCanTogglePower,
        onCloudPowerChange = onCloudPowerChange,
        mqttAlert = mqttAlert,
        labMode = labMode,
        onAddDevice = onAddDevice,
        sceneItems = sceneItems,
        onAddScene = onAddScene,
        onActivateScene = onActivateScene,
        onOpenDevice = onOpenDevice,
        onPowerChange = viewModel::onPowerChange,
        snackbarHostState = snackbarHostState,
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
    cloudDeviceOnline: (CloudDevice) -> Boolean,
    cloudPowerOn: (CloudDevice) -> Boolean,
    cloudCanTogglePower: (CloudDevice) -> Boolean,
    onCloudPowerChange: (CloudDevice, Boolean) -> Unit,
    mqttAlert: String?,
    labMode: Boolean,
    onAddDevice: () -> Unit,
    sceneItems: List<HomeSceneItem>,
    onAddScene: () -> Unit,
    onActivateScene: (SavedSceneRecord) -> Unit,
    onOpenDevice: (String) -> Unit,
    onPowerChange: (String, Boolean) -> Unit,
    snackbarHostState: SnackbarHostState?,
    modifier: Modifier = Modifier,
) {
    val onlineCount = if (labMode) {
        cloudDevices.count(cloudDeviceOnline)
    } else {
        devices.count { it.online } + cloudDevices.count(cloudDeviceOnline)
    }
    val deviceCount = if (labMode) cloudDevices.size else devices.size + cloudDevices.size
    val frequentItems = buildFrequentDevices(
        labMode = labMode,
        localDevices = devices,
        cloudDevices = cloudDevices,
        cloudTitle = cloudTitle,
        cloudRoom = cloudRoom,
        cloudDeviceOnline = cloudDeviceOnline,
        cloudPowerOn = cloudPowerOn,
        cloudCanTogglePower = cloudCanTogglePower,
        onCloudPowerChange = onCloudPowerChange,
        onLocalPowerChange = onPowerChange,
    )
    val headerTitle = homeName.ifBlank { stringResource(R.string.home_default_name) }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 20.dp, end = 12.dp, top = 20.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(headerTitle, style = ZhijiaMainTabPageTitle)
                IconButton(
                    onClick = onAddDevice,
                    modifier = Modifier.size(48.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(CoShellHomeAddButtonVisualSize)
                            .background(CoShellInk, CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            Icons.Filled.Add,
                            contentDescription = stringResource(R.string.add_device),
                            modifier = Modifier.size(CoShellCardIconGraphicSize),
                            tint = MaterialTheme.colorScheme.surface,
                        )
                    }
                }
            }
        }
        item {
            Row(
                modifier = Modifier
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                StatusCapsule(
                    label = stringResource(R.string.home_status_devices, deviceCount),
                    emphasized = deviceCount > 0,
                )
                StatusCapsule(
                    label = stringResource(R.string.home_status_online, onlineCount),
                    emphasized = onlineCount > 0,
                )
            }
        }
        mqttAlert?.let { alert ->
            item {
                Text(
                    text = alert,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(horizontal = 20.dp),
                )
            }
        }
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 20.dp, end = 12.dp, top = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.home_section_scenes),
                    style = MaterialTheme.typography.titleMedium,
                )
                TextButton(onClick = onAddScene) {
                    Text(
                        text = stringResource(R.string.scene_add_entry),
                        color = CoShellMint,
                    )
                }
            }
        }
        if (sceneItems.isEmpty()) {
            item {
                Column(
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(
                        text = stringResource(R.string.home_scenes_empty),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    ZhijiaButton(onClick = onAddScene, modifier = Modifier.fillMaxWidth()) {
                        Text(stringResource(R.string.scene_add_entry))
                    }
                }
            }
        } else {
            items(sceneItems, key = { it.record.id }) { item ->
                HomeSceneRow(
                    scene = item.display,
                    onActivate = { onActivateScene(item.record) },
                    modifier = Modifier.padding(horizontal = 16.dp),
                )
            }
        }
        item {
            Text(
                text = stringResource(R.string.home_section_frequent),
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(start = 20.dp, top = 8.dp, end = 20.dp, bottom = 4.dp),
            )
        }
        if (frequentItems.isEmpty()) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 32.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = stringResource(R.string.home_empty),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        } else {
            val pairs = frequentItems.chunked(2)
            items(pairs) { rowItems ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    rowItems.forEach { item ->
                        FrequentDeviceGridCard(
                            device = item.ui,
                            onOpen = { onOpenDevice(item.id) },
                            onPowerChange = item.onPowerChange,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    if (rowItems.size == 1) {
                        Box(modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
private fun StatusCapsule(label: String, emphasized: Boolean) {
    val bg = if (emphasized) CoShellMint else CoShellMintContainer
    val fg = if (emphasized) CoShellOnMint else CoShellInk
    Surface(
        shape = MaterialTheme.shapes.large,
        color = bg,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = fg,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
        )
    }
}

private data class FrequentDeviceEntry(
    val id: String,
    val ui: FrequentDeviceUi,
    val onPowerChange: (Boolean) -> Unit,
)

private fun buildFrequentDevices(
    labMode: Boolean,
    localDevices: List<Device>,
    cloudDevices: List<CloudDevice>,
    cloudTitle: (CloudDevice) -> String,
    cloudRoom: (CloudDevice) -> String?,
    cloudDeviceOnline: (CloudDevice) -> Boolean,
    cloudPowerOn: (CloudDevice) -> Boolean,
    cloudCanTogglePower: (CloudDevice) -> Boolean,
    onCloudPowerChange: (CloudDevice, Boolean) -> Unit,
    onLocalPowerChange: (String, Boolean) -> Unit,
): List<FrequentDeviceEntry> {
    if (labMode) {
        return cloudDevices.map { device ->
            val online = cloudDeviceOnline(device)
            FrequentDeviceEntry(
                id = device.id,
                ui = FrequentDeviceUi(
                    id = device.id,
                    title = cloudTitle(device),
                    subtitle = cloudRoom(device)?.ifBlank { null }
                        ?: (if (online) "在线" else "离线"),
                    online = online,
                    powerOn = cloudPowerOn(device),
                    icon = cloudDeviceIcon(device.id),
                    switchEnabled = cloudCanTogglePower(device),
                ),
                onPowerChange = { on -> onCloudPowerChange(device, on) },
            )
        }
    }
    val local = localDevices.map { device ->
        val status = if (device.online) "在线" else "离线"
        FrequentDeviceEntry(
            id = device.id,
            ui = FrequentDeviceUi(
                id = device.id,
                title = device.name,
                subtitle = "${device.room} · $status",
                online = device.online,
                powerOn = device.isOn,
                icon = device.kind.icon(),
                switchEnabled = device.online,
            ),
            onPowerChange = { on -> onLocalPowerChange(device.id, on) },
        )
    }
    val cloud = cloudDevices.map { device ->
        val online = cloudDeviceOnline(device)
        FrequentDeviceEntry(
            id = device.id,
            ui = FrequentDeviceUi(
                id = device.id,
                title = cloudTitle(device),
                subtitle = cloudRoom(device) ?: (if (online) "在线" else "离线"),
                online = online,
                powerOn = cloudPowerOn(device),
                icon = cloudDeviceIcon(device.id),
                switchEnabled = cloudCanTogglePower(device),
            ),
            onPowerChange = { on -> onCloudPowerChange(device, on) },
        )
    }
    return local + cloud
}

private fun DeviceKind.icon() = when (this) {
    DeviceKind.Light -> cloudDeviceIcon("light-")
    DeviceKind.AirConditioner -> cloudDeviceIcon("ac-")
    DeviceKind.Curtain -> cloudDeviceIcon("curtain-")
    DeviceKind.Sensor -> cloudDeviceIcon("sensor-")
    DeviceKind.Outlet -> cloudDeviceIcon("plug-")
}

@Preview(showBackground = true)
@Composable
private fun HomeContentPreview() {
    ZhijiaTheme {
        HomeContent(
            homeName = "示范家庭",
            devices = listOf(
                Device("light-living", "客厅主灯", "客厅", DeviceKind.Light, online = true, isOn = true),
            ),
            cloudDevices = emptyList(),
            cloudTitle = { it.id },
            cloudRoom = { null },
            cloudDeviceOnline = { it.online },
            cloudPowerOn = { false },
            cloudCanTogglePower = { false },
            onCloudPowerChange = { _, _ -> },
            mqttAlert = null,
            labMode = false,
            onAddDevice = {},
            sceneItems = emptyList(),
            onAddScene = {},
            onActivateScene = {},
            onOpenDevice = {},
            onPowerChange = { _, _ -> },
            snackbarHostState = null,
        )
    }
}