package com.zhijia.app.data.deviceprogram

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BleAdvertiseLayoutTest {
    @Test
    fun primaryAdv_fitsLegacyLimit_withoutServiceData() {
        val size = BleAdvertiseLayout.primaryConnectableWithServiceUuid(ZhijiaBleProtocol.SERVICE_UUID)
        assertTrue("主广播估算 $size 字节", BleAdvertiseLayout.fitsLegacyLimit(size))
        assertTrue(size <= 24)
    }

    @Test
    fun binaryManufacturer_alone_alwaysFitsScanResponse() {
        assertTrue(BleAdvertiseLayout.fitsLegacyLimit(BleAdvertiseLayout.scanResponseBinaryManufacturerAdSize()))
    }

    @Test
    fun allTypes_gapNamePlusBinaryMfg_fitsScanResponse() {
        DeviceProgramType.supportedTypes.forEach { type ->
            val gap = ZhijiaBleProtocol.gapBroadcastName(type)
            assertTrue(
                "${type.wire} 本地名「$gap」应与二进制制造商并存 ≤31",
                BleAdvertiseLayout.fitsScanResponseWithBinaryMfg(gap),
            )
        }
    }

    @Test
    fun legacyTextManufacturer_withSlot_exceeds_forFanLight() {
        val fanName = ZhijiaBleProtocol.gapBroadcastName(DeviceProgramType.FanLight)
        val legacyPayloadLen = "fan_light;default".toByteArray(Charsets.UTF_8).size
        val legacyTotal = BleAdvertiseLayout.scanResponseTotalSize(
            fanName,
            manufacturerPayloadLen = legacyPayloadLen,
            includeManufacturer = true,
        )
        assertFalse("旧 UTF-8 制造商 + 短名仍超限时必须走二进制", BleAdvertiseLayout.fitsLegacyLimit(legacyTotal))
        assertTrue(BleAdvertiseLayout.fitsScanResponseWithBinaryMfg(fanName))
    }

    @Test
    fun legacyTextManufacturer_slotSuffix_exceeds_evenShortGapName() {
        val lockName = "智能门锁-a1b2"
        val adSize = BleAdvertiseLayout.scanResponseLegacyTextManufacturerAdSize(DeviceProgramType.Lock, "ab12cd34")
        val total = BleAdvertiseLayout.scanResponseNameSize(lockName) + adSize
        assertFalse(BleAdvertiseLayout.fitsLegacyLimit(total))
    }
}