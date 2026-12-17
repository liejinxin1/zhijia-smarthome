package com.zhijia.app.data.deviceprogram.mqtt

import org.junit.Assert.assertEquals
import org.junit.Test

class DeviceLifecycleIdsTest {
    @Test
    fun removedDeviceId_javaStyle() {
        val map = mapOf(
            "type" to "removed",
            "targetDeviceId" to "dp-abc",
            "sourceDeviceId" to "dp-abc",
            "payload" to mapOf("deviceId" to "dp-abc", "homeId" to "home-1"),
        )
        assertEquals("dp-abc", DeviceLifecycleIds.removedDeviceId(map))
    }

    @Test
    fun removedDeviceId_pythonStyle() {
        val map = mapOf(
            "type" to "removed",
            "payload" to mapOf("device_id" to "lock-1"),
        )
        assertEquals("lock-1", DeviceLifecycleIds.removedDeviceId(map))
    }
}