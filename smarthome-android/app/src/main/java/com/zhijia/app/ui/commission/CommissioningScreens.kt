package com.zhijia.app.ui.commission

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.DirectionsWalk
import androidx.compose.material.icons.filled.AcUnit
import androidx.compose.material.icons.filled.Curtains
import androidx.compose.material.icons.filled.Devices
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Power
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Sensors
import androidx.compose.material.icons.filled.Thermostat
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.zhijia.app.R
import com.zhijia.app.data.deviceprogram.isBleDirectDevice
import com.zhijia.app.data.provision.CommissionChannel
import com.zhijia.app.data.provision.LocalOutcome
import com.zhijia.app.data.provision.MockDevice
import com.zhijia.app.ui.auth.InlineError
import com.zhijia.app.ui.auth.LoadingButton
import com.zhijia.app.ui.theme.ZhijiaButton
import com.zhijia.app.ui.theme.ZhijiaOutlinedButton
import com.zhijia.app.ui.theme.ZhijiaTextButton

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AddDeviceScreen(
    simulatorOn: Boolean,
    devices: List<MockDevice>,
    bleScanHint: String? = null,
    scanning: Boolean,
    claimToken: String,
    claimError: String?,
    loading: Boolean,
    onRefreshScan: () -> Unit,
    onDeviceClick: (MockDevice) -> Unit,
    onCategoryClick: (category: String) -> Unit,
    onClaimToken: (String) -> Unit,
    onClaim: () -> Unit,
    onMatterWithCode: (String) -> Unit,
    onBle: () -> Unit,
    onSoftAp: () -> Unit,
    onBack: () -> Unit,
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.add_device_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back))
                    }
                },
            )
        },
    ) { padding ->
        AddDeviceEntryContent(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            simulatorOn = simulatorOn,
            devices = devices,
            bleScanHint = bleScanHint,
            scanning = scanning,
            claimToken = claimToken,
            claimError = claimError,
            loading = loading,
            onRefreshScan = onRefreshScan,
            onDeviceClick = onDeviceClick,
            onCategoryClick = onCategoryClick,
            onClaimToken = onClaimToken,
            onClaim = onClaim,
            onMatterWithCode = onMatterWithCode,
            onSoftAp = onSoftAp,
        )
    }
}

/**
 * 添加设备第一步：附近发现、品类入口、更多配网与转移。
 * 供整页或底部弹层共用，逻辑与文案保持不变。
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AddDeviceEntryContent(
    modifier: Modifier = Modifier,
    simulatorOn: Boolean,
    devices: List<MockDevice>,
    bleScanHint: String? = null,
    scanning: Boolean,
    claimToken: String,
    claimError: String?,
    loading: Boolean,
    onRefreshScan: () -> Unit,
    onDeviceClick: (MockDevice) -> Unit,
    onCategoryClick: (category: String) -> Unit,
    onClaimToken: (String) -> Unit,
    onClaim: () -> Unit,
    onMatterWithCode: (String) -> Unit,
    onSoftAp: () -> Unit,
    showEntryHeader: Boolean = false,
    onBle: (() -> Unit)? = null,
    /** 为 false 时由外层弹层统一滚动，避免嵌套 verticalScroll 导致无限高度崩溃。 */
    scrollContent: Boolean = true,
) {
    var matterCodeInput by remember { mutableStateOf("") }
    var moreMethodsExpanded by remember { mutableStateOf(false) }
    val scrollModifier = if (scrollContent) {
        Modifier.verticalScroll(rememberScrollState())
    } else {
        Modifier
    }

    Column(
        modifier = modifier
            .then(scrollModifier)
            .padding(horizontal = if (showEntryHeader) 0.dp else 16.dp, vertical = if (showEntryHeader) 0.dp else 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        if (showEntryHeader) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onRefreshScan, enabled = !scanning) {
                    if (scanning) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                    } else {
                        Icon(Icons.Default.Refresh, contentDescription = stringResource(R.string.radar_rescan))
                    }
                }
            }
        }
        if (!simulatorOn) {
                Text(stringResource(R.string.simulator_off_title), style = MaterialTheme.typography.headlineMedium)
                Text(stringResource(R.string.simulator_off_body), color = MaterialTheme.colorScheme.onSurfaceVariant)
                bleScanHint?.let { InlineError(it) }
                RadarDiscoveryCard(
                    devices = devices.filter { it.isBleDirectDevice() },
                    scanning = scanning,
                    onRefreshScan = onRefreshScan,
                    onDeviceClick = onDeviceClick,
                )
                Text(
                    stringResource(R.string.ble_direct_simulator_off_hint),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodySmall,
                )
                return@Column
            }

            bleScanHint?.let { InlineError(it) }

            RadarDiscoveryCard(
                devices = devices,
                scanning = scanning,
                onRefreshScan = onRefreshScan,
                onDeviceClick = onDeviceClick,
            )

            Text(
                text = stringResource(R.string.manual_add_title),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )
            CategoryGrid(onCategoryClick = onCategoryClick)

            OutlinedCard(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.outlinedCardColors(containerColor = MaterialTheme.colorScheme.surface),
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { moreMethodsExpanded = !moreMethodsExpanded }
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = stringResource(R.string.more_commissioning_methods),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Medium,
                        )
                        Icon(
                            imageVector = if (moreMethodsExpanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }

                    AnimatedVisibility(visible = moreMethodsExpanded) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(16.dp),
                        ) {
                            // 子项 A: Matter 数字佣码
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    text = stringResource(R.string.matter_code_input_title),
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Medium,
                                )
                                Text(
                                    text = stringResource(R.string.matter_code_input_desc),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    OutlinedTextField(
                                        value = matterCodeInput,
                                        onValueChange = { matterCodeInput = it },
                                        modifier = Modifier.weight(1f),
                                        placeholder = { Text(stringResource(R.string.matter_hint)) },
                                        singleLine = true,
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    )
                                    ZhijiaButton(
                                        onClick = { onMatterWithCode(matterCodeInput) },
                                        enabled = matterCodeInput.isNotBlank(),
                                    ) {
                                        Text(stringResource(R.string.start_binding))
                                    }
                                }
                            }

                            // 子项 B: 二手设备认领转移
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    text = stringResource(R.string.claim_transfer_title),
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Medium,
                                )
                                Text(
                                    text = stringResource(R.string.claim_transfer_desc),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                OutlinedTextField(
                                    value = claimToken,
                                    onValueChange = onClaimToken,
                                    modifier = Modifier.fillMaxWidth(),
                                    placeholder = { Text(stringResource(R.string.claim_token_label)) },
                                    singleLine = true,
                                )
                                InlineError(claimError)
                                LoadingButton(
                                    label = stringResource(R.string.claim_action),
                                    loading = loading,
                                    enabled = claimToken.isNotBlank(),
                                    onClick = onClaim,
                                )
                            }

                            // 子项 C: SoftAP 热点配网
                            ZhijiaOutlinedButton(
                                onClick = onSoftAp,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Icon(Icons.Default.Wifi, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(stringResource(R.string.add_softap))
                            }
                        }
                    }
                }
            }
        }
    }

/** 根据已绑定设备的 id / 名称推导图标（成功后的确认步使用）。 */
fun iconForCommissionedDevice(displayName: String, deviceId: String?): ImageVector {
    val pseudo = MockDevice(
        id = deviceId.orEmpty(),
        name = displayName,
        channel = CommissionChannel.Matter,
        model = "",
        manufacturer = "",
    )
    return getDeviceIcon(pseudo)
}

/**
 * 商业级雷达发现卡片组件：显示动态雷达波纹与已搜寻到的待配网设备
 */
@Composable
internal fun RadarDiscoveryCard(
    devices: List<MockDevice>,
    scanning: Boolean,
    onRefreshScan: () -> Unit,
    onDeviceClick: (MockDevice) -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (devices.isNotEmpty()) {
                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
            } else {
                MaterialTheme.colorScheme.surfaceContainerLow
            },
        ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (scanning) {
                        RadarPulseIcon()
                    } else {
                        Icon(
                            Icons.Default.Sensors,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                        )
                    }
                    Text(
                        text = if (devices.isNotEmpty()) {
                            stringResource(R.string.nearby_devices_count, devices.size)
                        } else if (scanning) {
                            stringResource(R.string.radar_scanning)
                        } else {
                            stringResource(R.string.nearby_devices_title)
                        },
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                }

                if (!scanning && devices.isEmpty()) {
                    ZhijiaTextButton(onClick = onRefreshScan) {
                        Text(stringResource(R.string.radar_rescan))
                    }
                }
            }

            if (devices.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    devices.forEach { device ->
                        DiscoveredDeviceRow(device = device, onClick = { onDeviceClick(device) })
                    }
                }
            } else if (!scanning) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = stringResource(R.string.nearby_empty),
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium,
                    )
                    Text(
                        text = stringResource(R.string.nearby_empty_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

/**
 * 单个已发现设备卡片
 */
@Composable
internal fun DiscoveredDeviceRow(
    device: MockDevice,
    onClick: () -> Unit,
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 2.dp,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = getDeviceIcon(device),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(24.dp),
                )
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = device.name,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "${device.model} · ${device.id}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    val protocolTag = if (device.channel == CommissionChannel.Matter) "Matter" else "BLE"
                    Surface(
                        shape = RoundedCornerShape(4.dp),
                        color = if (device.channel == CommissionChannel.Matter) {
                            MaterialTheme.colorScheme.tertiaryContainer
                        } else {
                            MaterialTheme.colorScheme.secondaryContainer
                        },
                    ) {
                        Text(
                            text = protocolTag,
                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp),
                            style = MaterialTheme.typography.labelSmall,
                        )
                    }
                }
            }

            ZhijiaButton(
                onClick = onClick,
                shape = RoundedCornerShape(8.dp),
            ) {
                Text(stringResource(R.string.add_device))
            }
        }
    }
}

/**
 * 7 大设备品类选择网格
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun CategoryGrid(onCategoryClick: (category: String) -> Unit) {
    val categories = listOf(
        CategoryItem("light", stringResource(R.string.category_light), Icons.Default.Lightbulb),
        CategoryItem("lock", stringResource(R.string.category_lock), Icons.Default.Lock),
        CategoryItem("ac", stringResource(R.string.category_ac), Icons.Default.AcUnit),
        CategoryItem("curtain", stringResource(R.string.category_curtain), Icons.Default.Curtains),
        CategoryItem("plug", stringResource(R.string.category_plug), Icons.Default.Power),
        CategoryItem("sensor", stringResource(R.string.category_sensor), Icons.Default.Thermostat),
        CategoryItem("motion", stringResource(R.string.category_motion), Icons.AutoMirrored.Filled.DirectionsWalk),
    )

    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        maxItemsInEachRow = 3,
    ) {
        categories.forEach { cat ->
            Surface(
                modifier = Modifier
                    .weight(1f)
                    .clickable { onCategoryClick(cat.id) },
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        imageVector = cat.icon,
                        contentDescription = cat.name,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(28.dp),
                    )
                    Text(
                        text = cat.name,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Medium,
                    )
                }
            }
        }
    }
}

private data class CategoryItem(val id: String, val name: String, val icon: ImageVector)

/**
 * 雷达呼吸波纹动画小图标
 */
@Composable
private fun RadarPulseIcon() {
    val infiniteTransition = rememberInfiniteTransition(label = "pulse")
    val scale by infiniteTransition.animateFloat(
        initialValue = 0.8f,
        targetValue = 1.25f,
        animationSpec = infiniteRepeatable(
            animation = tween(800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "radarScale",
    )
    Icon(
        imageVector = Icons.Default.Sensors,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.primary,
        modifier = Modifier.scale(scale),
    )
}

/** 根据设备 ID 和名称推导恰当的品类图标 */
internal fun getDeviceIcon(device: MockDevice): ImageVector {
    val id = device.id.lowercase()
    val name = device.name.lowercase()
    return when {
        id.startsWith("lock") || name.contains("锁") -> Icons.Default.Lock
        id.startsWith("light") || name.contains("灯") -> Icons.Default.Lightbulb
        id.startsWith("ac") || name.contains("空调") -> Icons.Default.AcUnit
        id.startsWith("curtain") || name.contains("窗帘") -> Icons.Default.Curtains
        id.startsWith("plug") || id.startsWith("switch") || name.contains("插座") || name.contains("开关") -> Icons.Default.Power
        id.startsWith("motion") || name.contains("人体") -> Icons.AutoMirrored.Filled.DirectionsWalk
        id.startsWith("sensor") || name.contains("温湿度") || name.contains("传感") -> Icons.Default.Thermostat
        else -> Icons.Default.Devices
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ChannelScreen(
    channel: CommissionChannel,
    hint: String,
    devices: List<com.zhijia.app.data.provision.MockDevice>,
    selectedId: String?,
    ssid: String,
    password: String,
    outcome: LocalOutcome,
    loading: Boolean,
    labBehaviorHint: String?,
    discoverableError: String? = null,
    bleScanHint: String? = null,
    onHint: (String) -> Unit,
    onSelect: (String) -> Unit,
    onSsid: (String) -> Unit,
    onPassword: (String) -> Unit,
    onOutcome: (LocalOutcome) -> Unit,
    onStart: () -> Unit,
    onBleDirectConnect: (MockDevice) -> Unit,
    onBack: () -> Unit,
) {
    val title = when (channel) {
        CommissionChannel.Matter -> stringResource(R.string.add_matter)
        CommissionChannel.Ble -> stringResource(R.string.add_ble)
        CommissionChannel.SoftAp -> stringResource(R.string.add_softap)
    }
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(title) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back))
                    }
                },
            )
        },
    ) { padding ->
        ChannelFormContent(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            channel = channel,
            hint = hint,
            devices = devices,
            selectedId = selectedId,
            ssid = ssid,
            password = password,
            outcome = outcome,
            loading = loading,
            labBehaviorHint = labBehaviorHint,
            discoverableError = discoverableError,
            bleScanHint = bleScanHint,
            onHint = onHint,
            onSelect = onSelect,
            onSsid = onSsid,
            onPassword = onPassword,
            onOutcome = onOutcome,
            onStart = onStart,
            onBleDirectConnect = onBleDirectConnect,
            useSheetTextFields = false,
        )
    }
}

/** 通道配网表单：Matter / BLE / SoftAP，可在弹层或整页中复用。 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ChannelFormContent(
    modifier: Modifier = Modifier,
    channel: CommissionChannel,
    hint: String,
    devices: List<MockDevice>,
    selectedId: String?,
    ssid: String,
    password: String,
    outcome: LocalOutcome,
    loading: Boolean,
    labBehaviorHint: String?,
    discoverableError: String? = null,
    bleScanHint: String? = null,
    onHint: (String) -> Unit,
    onSelect: (String) -> Unit,
    onSsid: (String) -> Unit,
    onPassword: (String) -> Unit,
    onOutcome: (LocalOutcome) -> Unit,
    onStart: () -> Unit,
    onBleDirectConnect: (MockDevice) -> Unit,
    useSheetTextFields: Boolean = true,
    scrollContent: Boolean = true,
) {
        val scrollModifier = if (scrollContent) {
            Modifier.verticalScroll(rememberScrollState())
        } else {
            Modifier
        }
        Column(
            modifier = modifier
                .then(scrollModifier)
                .padding(horizontal = if (useSheetTextFields) 0.dp else 16.dp, vertical = if (useSheetTextFields) 0.dp else 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            val selectedDevice = devices.find { it.id == selectedId }
            val isBleDirect = selectedDevice?.isBleDirectDevice() == true
            var showDeviceSelector by remember { mutableStateOf(false) }

            bleScanHint?.let { InlineError(it) }
            if (isBleDirect) {
                Text(
                    stringResource(R.string.ble_direct_channel_hint),
                    color = MaterialTheme.colorScheme.primary,
                    style = MaterialTheme.typography.bodySmall,
                )
            }

            // 1. 待添加设备信息卡片
            if (selectedDevice != null && !showDeviceSelector) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primary),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = getDeviceIcon(selectedDevice),
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(24.dp),
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = selectedDevice.name,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = "${selectedDevice.model} · ${selectedDevice.id}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        if (devices.size > 1) {
                            ZhijiaTextButton(onClick = { showDeviceSelector = true }) {
                                Text(stringResource(R.string.switch_device))
                            }
                        }
                    }
                }
            } else if (devices.isNotEmpty()) {
                Text(
                    text = if (channel == CommissionChannel.Matter) stringResource(R.string.lab_discover_pick) else stringResource(R.string.ble_pick),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                devices.forEach { device ->
                    val selected = device.id == selectedId
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                onSelect(device.id)
                                showDeviceSelector = false
                            },
                        colors = CardDefaults.cardColors(
                            containerColor = if (selected) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerLow
                            },
                        ),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Icon(
                                imageVector = getDeviceIcon(device),
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(24.dp),
                            )
                            Column {
                                Text(device.name, style = MaterialTheme.typography.titleMedium)
                                Text(device.id, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            } else if (channel != CommissionChannel.Matter) {
                Text(
                    stringResource(R.string.lab_discover_empty),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            // 2. 通道特定参数配置
            if (channel == CommissionChannel.Matter) {
                Text(stringResource(R.string.matter_gateway), color = MaterialTheme.colorScheme.primary)
                if (useSheetTextFields) {
                    SheetLabeledField(
                        label = stringResource(R.string.matter_hint),
                        value = hint,
                        onValueChange = onHint,
                        keyboardType = KeyboardType.Number,
                    )
                } else {
                    OutlinedTextField(
                        value = hint,
                        onValueChange = onHint,
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text(stringResource(R.string.matter_hint)) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    )
                }
            } else if (!(channel == CommissionChannel.Ble && isBleDirect)) {
                Text(stringResource(R.string.softap_guide), color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (useSheetTextFields) {
                    SheetLabeledField(
                        label = stringResource(R.string.wifi_ssid),
                        value = ssid,
                        onValueChange = onSsid,
                    )
                    SheetLabeledField(
                        label = stringResource(R.string.wifi_password),
                        value = password,
                        onValueChange = onPassword,
                        isPassword = true,
                    )
                } else {
                    OutlinedTextField(
                        value = ssid,
                        onValueChange = onSsid,
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text(stringResource(R.string.wifi_ssid)) },
                        singleLine = true,
                    )
                    OutlinedTextField(
                        value = password,
                        onValueChange = onPassword,
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text(stringResource(R.string.wifi_password)) },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                    )
                }
                Text(stringResource(R.string.wifi_local_only), color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            var devTestingExpanded by remember { mutableStateOf(false) }
            ZhijiaTextButton(
                onClick = { devTestingExpanded = !devTestingExpanded },
                modifier = Modifier.align(Alignment.CenterHorizontally),
            ) {
                Text(
                    text = if (devTestingExpanded) stringResource(R.string.dev_options_collapse) else stringResource(R.string.dev_options_title),
                    style = MaterialTheme.typography.bodySmall,
                )
            }
            if (devTestingExpanded && !isBleDirect) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(stringResource(R.string.outcome_label), style = MaterialTheme.typography.labelMedium)
                        discoverableError?.let { InlineError(it) }
                        if (!labBehaviorHint.isNullOrBlank()) {
                            Text(labBehaviorHint, color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.bodySmall)
                        }
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutcomeChip(LocalOutcome.Success, R.string.outcome_success, outcome, onOutcome)
                            OutcomeChip(LocalOutcome.ClaimDenied, R.string.outcome_owned, outcome, onOutcome)
                            OutcomeChip(LocalOutcome.Timeout, R.string.outcome_timeout, outcome, onOutcome)
                            OutcomeChip(LocalOutcome.Cancel, R.string.outcome_cancel, outcome, onOutcome)
                            if (channel == CommissionChannel.Matter) {
                                OutcomeChip(LocalOutcome.InvalidCode, R.string.outcome_invalid, outcome, onOutcome)
                            }
                        }
                    }
                }
            }
            LoadingButton(
                label = if (isBleDirect) {
                    stringResource(R.string.ble_direct_connect)
                } else {
                    stringResource(R.string.start_binding)
                },
                loading = loading,
                enabled = selectedDevice != null,
                onClick = {
                    val picked = selectedDevice
                    if (picked != null && picked.isBleDirectDevice()) {
                        onBleDirectConnect(picked)
                    } else {
                        onStart()
                    }
                },
            )
        }
}

@Composable
internal fun CommissionProgressContent(
    stage: CommissionStage,
    message: String?,
    suggestGateway: Boolean,
    cloudDependent: Boolean,
    onRetry: () -> Unit,
    onHaveTransferToken: () -> Unit,
) {
    when (stage) {
        CommissionStage.Binding -> {
            CircularProgressIndicator(modifier = Modifier.padding(vertical = 24.dp))
            Text(stringResource(R.string.binding_body))
        }
        CommissionStage.Owned -> {
            Text(stringResource(R.string.owned_body))
            ZhijiaButton(onClick = onHaveTransferToken, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.owned_have_token))
            }
        }
        CommissionStage.Failed -> {
            Text(message.orEmpty())
            ZhijiaButton(onClick = onRetry, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.commission_retry))
            }
        }
        else -> Unit
    }
    if (stage == CommissionStage.Binding && cloudDependent) {
        CommissionHintBanner(
            text = stringResource(R.string.cloud_dependent_banner),
            containerColor = MaterialTheme.colorScheme.tertiaryContainer,
            contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
        )
    }
}

@Composable
fun SheetLabeledField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    keyboardType: KeyboardType = KeyboardType.Text,
    isPassword: Boolean = false,
) {
    val shape = RoundedCornerShape(12.dp)
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(label, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
        androidx.compose.foundation.text.BasicTextField(
            value = value,
            onValueChange = onValueChange,
            modifier = Modifier
                .fillMaxWidth()
                .clip(shape)
                .border(
                    width = 1.5.dp,
                    color = com.zhijia.app.ui.theme.CoShellMint,
                    shape = shape,
                )
                .padding(horizontal = 16.dp, vertical = 14.dp),
            textStyle = MaterialTheme.typography.bodyLarge.copy(color = MaterialTheme.colorScheme.onSurface),
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
            visualTransformation = if (isPassword) PasswordVisualTransformation() else androidx.compose.ui.text.input.VisualTransformation.None,
            cursorBrush = androidx.compose.ui.graphics.SolidColor(com.zhijia.app.ui.theme.CoShellMint),
        )
    }
}

@Composable
private fun OutcomeChip(
    value: LocalOutcome,
    label: Int,
    selected: LocalOutcome,
    onSelect: (LocalOutcome) -> Unit,
) {
    FilterChip(selected = selected == value, onClick = { onSelect(value) }, label = { Text(stringResource(label)) })
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CommissionResultScreen(
    stage: CommissionStage,
    message: String?,
    suggestGateway: Boolean,
    cloudDependent: Boolean,
    displayName: String,
    room: String,
    availableRooms: List<String> = emptyList(),
    onName: (String) -> Unit,
    onRoom: (String) -> Unit,
    onSave: () -> Unit,
    onBack: () -> Unit,
    onRetry: () -> Unit = {},
    onHaveTransferToken: () -> Unit = {},
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        when (stage) {
                            CommissionStage.Owned -> stringResource(R.string.owned_title)
                            CommissionStage.Failed -> stringResource(R.string.commission_failed_title)
                            CommissionStage.Binding -> stringResource(R.string.binding)
                            else -> stringResource(R.string.name_device)
                        },
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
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
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            when (stage) {
                CommissionStage.Binding -> Text(stringResource(R.string.binding_body))
                CommissionStage.Owned -> {
                    Text(stringResource(R.string.owned_body))
                    LoadingButton(
                        label = stringResource(R.string.owned_have_token),
                        loading = false,
                        enabled = true,
                        onClick = onHaveTransferToken,
                    )
                }
                CommissionStage.Failed -> {
                    Text(message.orEmpty())
                    LoadingButton(
                        label = stringResource(R.string.commission_retry),
                        loading = false,
                        enabled = true,
                        onClick = onRetry,
                    )
                }
                CommissionStage.Success, CommissionStage.Done -> {
                    if (cloudDependent) {
                        CommissionHintBanner(
                            text = stringResource(R.string.cloud_dependent_banner),
                            containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                            contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                        )
                    }
                    if (suggestGateway && !cloudDependent) {
                        CommissionHintBanner(
                            text = stringResource(R.string.gateway_suggest_banner),
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                    }
                    OutlinedTextField(
                        value = displayName,
                        onValueChange = onName,
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text(stringResource(R.string.device_name_label)) },
                        singleLine = true,
                    )
                    OutlinedTextField(
                        value = room,
                        onValueChange = onRoom,
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text(stringResource(R.string.device_room_label)) },
                        singleLine = true,
                    )
                    if (availableRooms.isNotEmpty()) {
                        Text(
                            text = stringResource(R.string.quick_select_room),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            availableRooms.forEach { r ->
                                FilterChip(
                                    selected = room == r,
                                    onClick = { onRoom(r) },
                                    label = { Text(r) },
                                )
                            }
                        }
                    }
                    Text(stringResource(R.string.name_local_only), color = MaterialTheme.colorScheme.onSurfaceVariant)
                    LoadingButton(
                        label = stringResource(R.string.finish_add),
                        loading = false,
                        enabled = true,
                        onClick = onSave,
                    )
                }
                else -> Unit
            }
        }
    }
}

@Composable
internal fun CommissionHintBanner(
    text: String,
    containerColor: androidx.compose.ui.graphics.Color,
    contentColor: androidx.compose.ui.graphics.Color,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = containerColor),
    ) {
        Text(
            text = text,
            modifier = Modifier.padding(12.dp),
            color = contentColor,
            style = MaterialTheme.typography.bodyMedium,
        )
    }
}
