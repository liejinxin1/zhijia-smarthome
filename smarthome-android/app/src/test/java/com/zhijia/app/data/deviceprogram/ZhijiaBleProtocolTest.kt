package com.zhijia.app.data.deviceprogram

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ZhijiaBleProtocolTest {
    @Test
    fun deviceInfo_light_and_lock() {
        val light = ZhijiaBleProtocol.deviceInfoJson(DeviceProgramType.Light)
        assertTrue(light.contains("\"type\":\"light\""))
        val lock = ZhijiaBleProtocol.deviceInfoJson(DeviceProgramType.Lock)
        assertTrue(lock.contains("\"type\":\"lock\""))
        assertTrue(lock.contains("lock"))
    }

    @Test
    fun state_roundTrip_light() {
        val encoded = ZhijiaBleProtocol.encodeState(DeviceProgramState.Light(true))
        val decoded = ZhijiaBleProtocol.decodeState("light", encoded)
        assertEquals(DeviceProgramState.Light(true), decoded)
    }

    @Test
    fun state_roundTrip_lock() {
        val encoded = ZhijiaBleProtocol.encodeState(DeviceProgramState.Lock(locked = false))
        val decoded = ZhijiaBleProtocol.decodeState("lock", encoded)
        assertEquals(DeviceProgramState.Lock(locked = false), decoded)
    }

    @Test
    fun control_setPower_roundTrip() {
        val bytes = ZhijiaBleProtocol.encodeControl(DeviceControlCommand.SetPower(false))
        val cmd = ZhijiaBleProtocol.decodeControl(bytes.toByteArray(Charsets.UTF_8))
        assertEquals(DeviceControlCommand.SetPower(false), cmd)
    }

    @Test
    fun control_setLocked_roundTrip() {
        val bytes = ZhijiaBleProtocol.encodeControl(DeviceControlCommand.SetLocked(true))
        val cmd = ZhijiaBleProtocol.decodeControl(bytes.toByteArray(Charsets.UTF_8))
        assertEquals(DeviceControlCommand.SetLocked(true), cmd)
    }

    @Test
    fun codec_applyCommand_togglesLight() {
        val next = DeviceProgramCodec.applyCommand(
            DeviceProgramType.Light,
            DeviceProgramState.Light(false),
            DeviceControlCommand.SetPower(true),
        )
        assertEquals(DeviceProgramState.Light(true), next)
    }

    @Test
    fun codec_applyCommand_lockRejectsPower() {
        val next = DeviceProgramCodec.applyCommand(
            DeviceProgramType.Lock,
            DeviceProgramState.Lock(true),
            DeviceControlCommand.SetPower(true),
        )
        assertNull(next)
    }

    @Test
    fun codec_applyCommand_lockToggle() {
        val unlocked = DeviceProgramCodec.applyCommand(
            DeviceProgramType.Lock,
            DeviceProgramState.Lock(locked = true),
            DeviceControlCommand.SetLocked(false),
        )
        assertEquals(DeviceProgramState.Lock(locked = false), unlocked)
    }

    @Test
    fun event_motionLinger_roundTrip() {
        val raw = ZhijiaBleProtocol.encodeEvent(DeviceProgramEvent.MotionLinger("有人徘徊"))
        val decoded = ZhijiaBleProtocol.decodeEvent(raw.toByteArray(Charsets.UTF_8))
        assertNotNull(decoded)
        assertEquals(DeviceProgramEvent.MotionLinger("有人徘徊"), decoded)
    }

    @Test
    fun localAndRemoteShareStateCodec() {
        // 设备本地开锁与控制端下发开锁走同一状态机
        var state: DeviceProgramState = DeviceProgramCodec.initialState(DeviceProgramType.Lock)
        state = DeviceProgramCodec.applyCommand(
            DeviceProgramType.Lock,
            state,
            DeviceControlCommand.SetLocked(false),
        )!!
        val notifyJson = ZhijiaBleProtocol.encodeState(state)
        val onController = ZhijiaBleProtocol.decodeState("lock", notifyJson)
        assertEquals(DeviceProgramState.Lock(locked = false), onController)
    }

    @Test
    fun advertisePayload_lockType() {
        val payload = ZhijiaBleProtocol.typeAdvertisePayload(DeviceProgramType.Lock)
        val parsed = ZhijiaBleProtocol.parseAdvertisePayload(payload)
        assertEquals(DeviceProgramType.Lock, parsed?.type)
    }

    @Test
    fun bleDirectId_parsesAddress() {
        val id = ZhijiaBleProtocol.bleDirectId("AA:BB:CC:DD:EE:FF")
        assertEquals("AA:BB:CC:DD:EE:FF", ZhijiaBleProtocol.addressFromBleDirectId(id))
        assertEquals(null, ZhijiaBleProtocol.addressFromBleDirectId("light-001"))
    }
}