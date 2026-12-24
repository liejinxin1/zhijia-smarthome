package com.zhijia.app.data.deviceprogram

import org.junit.Assert.assertEquals
import org.junit.Test

class DeviceProgramSelfResetTest {
    @Test
    fun mqttEventWire_matchesCloudBridge() {
        assertEquals("device_program_self_reset", DeviceProgramSelfReset.MQTT_EVENT_WIRE)
    }
}