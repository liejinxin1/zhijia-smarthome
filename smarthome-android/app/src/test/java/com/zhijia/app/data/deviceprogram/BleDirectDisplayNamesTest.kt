package com.zhijia.app.data.deviceprogram

import org.junit.Assert.assertEquals
import org.junit.Test

class BleDirectDisplayNamesTest {
    @Test
    fun scannerLogic_staleDeviceName_ignoredWhenMfgLock() {
        val mfg = BleAdvertiseMfgCodec.encode(DeviceProgramType.Lock, "ab12cd34")
        val identity = ZhijiaBleProtocol.parseAdvertisePayload(mfg)
        assertEquals(DeviceProgramType.Lock, identity?.type)
        val display = BleDirectDisplayNames.forResolvedType(
            resolvedType = identity!!.type,
            typeFromManufacturer = true,
            bluetoothName = "智家设备-智能灯",
        )
        assertEquals("智家设备-智能门锁", display)
    }

    @Test
    fun staleBluetoothNameLight_showsLock_whenManufacturerSaysLock() {
        val name = BleDirectDisplayNames.forResolvedType(
            resolvedType = DeviceProgramType.Lock,
            typeFromManufacturer = true,
            bluetoothName = "智家设备-智能灯",
        )
        assertEquals("智家设备-智能门锁", name)
    }

    @Test
    fun toMockDevice_usesTypeNotStaleDisplayName() {
        val row = BleDirectDiscovered(
            address = "AA:BB:CC:DD:EE:FF",
            slotId = "ab12cd34",
            displayName = "智家设备-智能灯",
            deviceType = DeviceProgramType.Lock,
            rssi = -50,
        )
        assertEquals("智家设备-智能门锁", row.toMockDevice().name)
        assertEquals("lock", row.toMockDevice().deviceProgramTypeWire)
    }
}