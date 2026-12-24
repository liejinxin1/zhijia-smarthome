package com.zhijia.app.data.deviceprogram

import com.zhijia.app.data.provision.CommissionChannel
import com.zhijia.app.data.provision.MockDevice

/** 扫描到的智家蓝牙直连设备（尚未 GATT 连接） */
data class BleDirectDiscovered(
    val address: String,
    val slotId: String,
    val displayName: String,
    val deviceType: DeviceProgramType,
    val rssi: Int,
    val lastSeenEpochMs: Long = System.currentTimeMillis(),
) {
    /** 发现列表去重键（按 slot 或按地址，见 [BleDirectDiscoveryDedupe]） */
    val mapKey: String get() = BleDirectDiscoveryDedupe.storageKey(address, slotId)
}

/** GATT 连接会话状态，供控制界面展示 */
data class BleDirectConnectionState(
    val phase: Phase,
    val deviceTypeWire: String? = null,
    val reportedState: DeviceProgramState? = null,
    /** 设备 Notify 上来的最近一条事件文案 */
    val lastEventText: String? = null,
    /** GATT 初始化队列（读类型、订阅通知）是否已成功跑完 */
    val gattSetupOk: Boolean = false,
    val lastError: String? = null,
) {
    enum class Phase {
        Idle,
        Connecting,
        Connected,
        Disconnected,
    }

    val isOnline: Boolean get() = phase == Phase.Connected
}

fun BleDirectDiscovered.toMockDevice(): MockDevice {
    val shownName = BleDirectDisplayNames.forResolvedType(
        resolvedType = deviceType,
        typeFromManufacturer = true,
        bluetoothName = displayName,
    )
    return MockDevice(
        id = ZhijiaBleProtocol.bleDirectId(address, slotId),
        name = shownName,
        channel = CommissionChannel.Ble,
        model = deviceType.displayName,
        manufacturer = "智家设备程序",
        deviceProgramTypeWire = deviceType.wire,
    )
}

fun MockDevice.isBleDirectDevice(): Boolean = id.startsWith(ZhijiaBleProtocol.BLE_DIRECT_ID_PREFIX)

/** 扫描列表带入控制页的设备类型 wire（优先来自 Service Data，见 [BleDirectDiscovered.deviceType]） */
fun MockDevice.bleDirectTypeWire(): String {
    if (!isBleDirectDevice()) return "_"
    deviceProgramTypeWire?.let { return it }
    return DeviceProgramType.supportedTypes
        .filterNotNull()
        .find { model == it.displayName }
        ?.wire
        ?: "_"
}