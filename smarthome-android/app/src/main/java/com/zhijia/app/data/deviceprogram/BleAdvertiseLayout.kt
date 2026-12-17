package com.zhijia.app.data.deviceprogram

import java.nio.charset.Charset
import java.util.UUID

/**
 * 估算 BLE 传统广播（每包 31 字节）载荷，避免主广播塞入过多 AD 结构导致 ADVERTISE_FAILED_DATA_TOO_LARGE。
 *
 * AD 结构：长度(1) + 类型(1) + 数据(N)。类型 0x01=Flags，0x07=Complete 128-bit UUID 列表，0x09=Complete Local Name，0xFF=Manufacturer。
 */
object BleAdvertiseLayout {
    private val UTF8: Charset = Charsets.UTF_8

    const val AD_TYPE_FLAGS: Int = 0x01
    const val AD_TYPE_UUID128_COMPLETE: Int = 0x07
    const val AD_TYPE_COMPLETE_LOCAL_NAME: Int = 0x09
    const val AD_TYPE_MANUFACTURER: Int = 0xFF

    /** 智家设备程序自用制造商 ID（实验室演示，非 SIG 分配） */
    const val MANUFACTURER_ID: Int = 0xFFFF

    const val LEGACY_AD_MAX_BYTES: Int = 31

    fun adStructureSize(dataLength: Int): Int = 2 + dataLength

    /** 主广播：Flags(3) + 一个 128-bit 服务 UUID(18) ≈ 21 字节（不含设备名、不含 Service Data） */
    fun primaryConnectableWithServiceUuid(serviceUuid: UUID, includeFlags: Boolean = true): Int {
        var total = adStructureSize(16) // Complete 128-bit UUID list (one UUID)
        if (includeFlags) {
            total += adStructureSize(1) // LE General Discoverable + BR/EDR not supported 等
        }
        return total
    }

    /** Scan Response：Complete Local Name */
    fun scanResponseNameSize(displayName: String): Int =
        adStructureSize(displayName.toByteArray(UTF8).size)

    /** 制造商 AD 结构总长（payload 为 [BleAdvertiseMfgCodec] 或自定义字节，不含 Company ID） */
    fun scanResponseManufacturerAdSize(payloadLen: Int): Int =
        adStructureSize(2 + payloadLen)

    /** 旧版 UTF-8 `typeWire;slotId` 制造商载荷的 AD 长度（含 slot，用于说明为何改用二进制） */
    fun scanResponseLegacyTextManufacturerAdSize(type: DeviceProgramType, slotId: String): Int {
        val payloadLen = "${type.wire};$slotId".toByteArray(UTF8).size
        return scanResponseManufacturerAdSize(payloadLen)
    }

    fun scanResponseBinaryManufacturerAdSize(): Int =
        scanResponseManufacturerAdSize(BleAdvertiseMfgCodec.PAYLOAD_LEN)

    /** 当前协议：二进制制造商 + 短 GAP 名是否仍可放入扫描响应 */
    fun fitsScanResponseWithBinaryMfg(gapLocalName: String): Boolean =
        fitsLegacyLimit(scanResponseNameSize(gapLocalName) + scanResponseBinaryManufacturerAdSize())

    fun scanResponseTotalSize(displayName: String, manufacturerPayloadLen: Int, includeManufacturer: Boolean): Int {
        var total = scanResponseNameSize(displayName)
        if (includeManufacturer) {
            total += scanResponseManufacturerAdSize(manufacturerPayloadLen)
        }
        return total
    }

    fun fitsLegacyLimit(size: Int): Boolean = size <= LEGACY_AD_MAX_BYTES
}