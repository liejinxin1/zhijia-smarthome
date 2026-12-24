package com.zhijia.app.data.deviceprogram

import java.nio.charset.Charset
import java.util.UUID

/**
 * 设备程序第一期：蓝牙直连 GATT 协议常量与 JSON 载荷编解码。
 * 控制侧扫描时按「服务 UUID + 广播名前缀」过滤；连接后读写下列特征。
 */
object ZhijiaBleProtocol {
    /** 智家设备程序专用 GATT 服务 */
    val SERVICE_UUID: UUID = UUID.fromString("a1b2c300-0001-4000-8000-00005f9b34fb")

    /** 只读：设备类型与能力摘要 */
    val CHAR_DEVICE_INFO: UUID = UUID.fromString("a1b2c300-0002-4000-8000-00005f9b34fb")

    /** 可读 + Notify：当前状态 JSON */
    val CHAR_STATE: UUID = UUID.fromString("a1b2c300-0003-4000-8000-00005f9b34fb")

    /** Write：控制指令 JSON */
    val CHAR_CONTROL: UUID = UUID.fromString("a1b2c300-0004-4000-8000-00005f9b34fb")

    /** Notify：设备主动事件 JSON，如有人徘徊（配网后改走 MQTT，保留兼容） */
    val CHAR_EVENTS: UUID = UUID.fromString("a1b2c300-0005-4000-8000-00005f9b34fb")

    /** Write：App 下发连云参数 JSON（[DeviceProgramCloudBundle]） */
    val CHAR_CLOUD_PROVISION: UUID = UUID.fromString("a1b2c300-0006-4000-8000-00005f9b34fb")

    /** Read：配网结果 JSON，如 {"status":"ok"} 或 {"status":"error","message":"..."} */
    val CHAR_CLOUD_PROVISION_STATUS: UUID = UUID.fromString("a1b2c300-0007-4000-8000-00005f9b34fb")

    /** 发现列表 / Mock 展示用前缀（仅 UI，不写入 BLE 空口本地名） */
    const val ADVERTISE_NAME_PREFIX = "智家设备"

    /**
     * 写入 BLE 广播 Service Data 的设备类型载荷（UTF-8 的 wire，如 light / lock），扫描端不依赖系统蓝牙名。
     */
  /** 制造商数据：`typeWire;slotId`（UTF-8），扫描端用 slot 区分同 MAC 多台模拟设备 */
    fun typeAdvertisePayload(type: DeviceProgramType, slotId: String = DEFAULT_SLOT_ID): ByteArray =
        "${type.wire};$slotId".toByteArray(Charsets.UTF_8)

    data class AdvertiseIdentity(
        val type: DeviceProgramType,
        val slotId: String,
    )

    fun parseAdvertisePayload(bytes: ByteArray?): AdvertiseIdentity? {
        if (bytes == null || bytes.isEmpty()) return null
        BleAdvertiseMfgCodec.decode(bytes)?.let { return it }
        if (bytes[0] == BleAdvertiseMfgCodec.FORMAT_V1.toByte()) return null
        val text = bytes.toString(Charsets.UTF_8).trim()
        val parts = text.split(';', limit = 2)
        val type = DeviceProgramType.fromWire(parts[0]) ?: return null
        val slot = parts.getOrNull(1)?.takeIf { it.isNotBlank() } ?: DEFAULT_SLOT_ID
        return AdvertiseIdentity(type, slot)
    }

    /**
     * BLE 空口 Complete Local Name / 系统 GAP 名：仅类型中文名，不含「智家设备」以节省扫描响应。
     * slot 只走二进制制造商数据，不拼进蓝牙名。
     */
    fun gapBroadcastName(type: DeviceProgramType): String = type.displayName

    /** App 发现列表展示名 */
    fun uiListDisplayName(type: DeviceProgramType): String =
        "$ADVERTISE_NAME_PREFIX-${type.displayName}"

    @Deprecated("空口用 gapBroadcastName，列表用 uiListDisplayName", ReplaceWith("gapBroadcastName(type)"))
    fun canonicalBroadcastName(type: DeviceProgramType): String = gapBroadcastName(type)

    /** 扫描过滤：兼容旧版带「智家设备」前缀的名称与当前短本地名 */
    fun matchesDiscoverableBluetoothName(name: String): Boolean {
        if (name.startsWith(ADVERTISE_NAME_PREFIX)) return true
        return supportedTypes.any { type ->
            name == type.displayName || name.startsWith("${type.displayName}-")
        }
    }

    private val supportedTypes: List<DeviceProgramType>
        get() = DeviceProgramType.supportedTypes

    @Deprecated("请用 parseAdvertisePayload", ReplaceWith("parseAdvertisePayload(bytes)?.type"))
    fun parseTypeFromAdvertisePayload(bytes: ByteArray?): DeviceProgramType? =
        parseAdvertisePayload(bytes)?.type

    const val DEFAULT_SLOT_ID = "default"

    /** MockDevice / 路由用的蓝牙直连 id 前缀 */
    const val BLE_DIRECT_ID_PREFIX = "ble-direct:"

    private val UTF8: Charset = Charsets.UTF_8

    fun deviceInfoJson(type: DeviceProgramType, slotId: String = DEFAULT_SLOT_ID): String {
        val base = DeviceProgramCodec.deviceInfoJson(type)
        return base.removeSuffix("}") + ""","slot_id":"$slotId"}"""
    }

    fun encodeState(state: DeviceProgramState): String = state.toJsonString()

    fun decodeState(typeWire: String, json: String): DeviceProgramState? =
        DeviceProgramCodec.decodeState(typeWire, json)

    fun encodeControl(command: DeviceControlCommand): String = command.toJsonString()

    fun decodeControl(bytes: ByteArray): DeviceControlCommand? =
        runCatching {
            val text = bytes.toString(UTF8).trim()
            if (text.isEmpty()) return null
            DeviceProgramCodec.decodeControl(text)
        }.getOrNull()

    fun encodeEvent(event: DeviceProgramEvent): String = event.toJsonString()

    fun decodeEvent(bytes: ByteArray): DeviceProgramEvent? =
        runCatching {
            val text = bytes.toString(UTF8).trim()
            if (text.isEmpty()) return null
            DeviceProgramCodec.decodeEvent(text)
        }.getOrNull()

    fun bleDirectId(address: String, slotId: String = DEFAULT_SLOT_ID): String =
        if (slotId == DEFAULT_SLOT_ID) BLE_DIRECT_ID_PREFIX + address else "$BLE_DIRECT_ID_PREFIX$address#$slotId"

    fun addressFromBleDirectId(id: String): String? {
        if (!id.startsWith(BLE_DIRECT_ID_PREFIX)) return null
        val rest = id.removePrefix(BLE_DIRECT_ID_PREFIX)
        return rest.substringBefore('#').ifBlank { null }
    }

    fun slotIdFromBleDirectId(id: String): String {
        if (!id.startsWith(BLE_DIRECT_ID_PREFIX)) return DEFAULT_SLOT_ID
        val rest = id.removePrefix(BLE_DIRECT_ID_PREFIX)
        return rest.substringAfter('#', DEFAULT_SLOT_ID)
    }

    /** @deprecated 发现列表去重请用 [BleDirectDiscoveryDedupe.storageKey] */
    @Deprecated("发现列表按 slot 合并请用 BleDirectDiscoveryDedupe.storageKey")
    fun discoverMapKey(address: String, slotId: String): String = "$address#$slotId"
}