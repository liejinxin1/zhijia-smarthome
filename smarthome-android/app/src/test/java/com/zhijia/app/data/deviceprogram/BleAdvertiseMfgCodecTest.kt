package com.zhijia.app.data.deviceprogram

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test

class BleAdvertiseMfgCodecTest {
    @Test
    fun encodeDecode_lockSlot() {
        val raw = BleAdvertiseMfgCodec.encode(DeviceProgramType.Lock, "ab12cd34")
        assertEquals(BleAdvertiseMfgCodec.PAYLOAD_LEN, raw.size)
        val id = ZhijiaBleProtocol.parseAdvertisePayload(raw)
        assertNotNull(id)
        assertEquals(DeviceProgramType.Lock, id?.type)
        assertEquals("ab12cd34", id?.slotId)
    }

    @Test
    fun legacyUtf8Payload_stillParses() {
        val legacy = ZhijiaBleProtocol.typeAdvertisePayload(DeviceProgramType.FanLight, "slot1")
        val id = ZhijiaBleProtocol.parseAdvertisePayload(legacy)
        assertEquals(DeviceProgramType.FanLight, id?.type)
    }
}