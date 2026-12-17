package com.zhijia.app.data.deviceprogram

import java.nio.charset.Charset

/**
 * 制造商数据紧凑编码（适配 BLE 传统广播 31 字节上限）。
 *
 * v1 载荷共 10 字节（不含 SIG Company ID）：
 * - [0] 格式版本 = 0x01
 * - [1] 设备类型序号（见 [typeOrdinal]）
 * - [2..9] slotId UTF-8，不足 8 字节以 0 填充、超出截断
 */
object BleAdvertiseMfgCodec {
    const val FORMAT_V1: Int = 0x01
    const val PAYLOAD_LEN: Int = 10
    private val UTF8: Charset = Charsets.UTF_8

    fun encode(type: DeviceProgramType, slotId: String): ByteArray {
        val out = ByteArray(PAYLOAD_LEN)
        out[0] = FORMAT_V1.toByte()
        out[1] = typeOrdinal(type).toByte()
        val slotBytes = slotId.take(SLOT_FIELD_LEN).toByteArray(UTF8)
        slotBytes.copyInto(out, destinationOffset = 2, startIndex = 0, endIndex = slotBytes.size.coerceAtMost(SLOT_FIELD_LEN))
        return out
    }

    fun decode(bytes: ByteArray?): ZhijiaBleProtocol.AdvertiseIdentity? {
        if (bytes == null || bytes.size < PAYLOAD_LEN) return null
        if ((bytes[0].toInt() and 0xFF) != FORMAT_V1) return null
        val type = fromOrdinal(bytes[1].toInt() and 0xFF) ?: return null
        val slotRaw = bytes.copyOfRange(2, 2 + SLOT_FIELD_LEN)
        val slot = slotRaw.toString(UTF8).trimEnd('\u0000').ifBlank { ZhijiaBleProtocol.DEFAULT_SLOT_ID }
        return ZhijiaBleProtocol.AdvertiseIdentity(type, slot)
    }

    fun typeOrdinal(type: DeviceProgramType): Int = when (type) {
        DeviceProgramType.Light -> 0
        DeviceProgramType.Lock -> 1
        DeviceProgramType.FanLight -> 2
        DeviceProgramType.AirConditioner -> 3
    }

    fun fromOrdinal(ordinal: Int): DeviceProgramType? = when (ordinal) {
        0 -> DeviceProgramType.Light
        1 -> DeviceProgramType.Lock
        2 -> DeviceProgramType.FanLight
        3 -> DeviceProgramType.AirConditioner
        else -> null
    }

    private const val SLOT_FIELD_LEN = 8
}