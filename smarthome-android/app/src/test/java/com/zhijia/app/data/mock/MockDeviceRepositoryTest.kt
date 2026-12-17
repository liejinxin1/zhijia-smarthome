package com.zhijia.app.data.mock

import org.junit.Assert.assertTrue
import org.junit.Test

class MockDeviceRepositoryTest {
    @Test
    fun loadDevices_hasNameRoomAndMixedOnlineState() {
        val devices = MockDeviceRepository().loadDevices()

        assertTrue(devices.size >= 4)
        assertTrue(devices.all { it.id.isNotBlank() && it.name.isNotBlank() && it.room.isNotBlank() })
        assertTrue(devices.any { it.online })
        assertTrue(devices.any { !it.online })
    }
}
