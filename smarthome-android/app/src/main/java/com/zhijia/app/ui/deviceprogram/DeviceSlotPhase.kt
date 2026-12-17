package com.zhijia.app.ui.deviceprogram

import com.zhijia.app.data.deviceprogram.SimulatedDeviceSlot

/**
 * 单台模拟设备在设备模式下的生命周期（与蓝牙 GATT 连接数解耦）。
 */
enum class DeviceSlotPhase(val label: String) {
    /** 未广播、未连云 */
    Idle("未就绪"),
    /** 正在 BLE 广播，等待控制端发现 */
    Advertising("等待被发现"),
    /** 控制端已连上 GATT，正在下发连云参数 */
    BleProvisioning("蓝牙配网中"),
    /** 已收到 bundle，MQTT 尚未连上 */
    CloudConnecting("正在连云"),
    /** MQTT 已在线 */
    CloudOnline("已连云"),
    /** 最近一次 MQTT 连接失败 */
    CloudFailed("连云失败"),
}

fun resolveSlotPhase(
    slot: SimulatedDeviceSlot,
    isAdvertising: Boolean,
    activeSlotId: String?,
    activeSlotBleConnections: Int,
): DeviceSlotPhase {
    if (slot.cloudLinked) return DeviceSlotPhase.CloudOnline
    if (!slot.cloudLastError.isNullOrBlank()) return DeviceSlotPhase.CloudFailed
    if (slot.cloudProvisionPending) return DeviceSlotPhase.CloudConnecting
    if (slot.id == activeSlotId && activeSlotBleConnections > 0) return DeviceSlotPhase.BleProvisioning
    if (isAdvertising && !slot.cloudLinked) return DeviceSlotPhase.Advertising
    return DeviceSlotPhase.Idle
}