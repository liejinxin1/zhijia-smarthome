package com.zhijia.app.data.lab

import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MqttPresenceTest {
    @Test
    fun onlineFromMqttFields_parsesCommonShapes() {
        assertTrue(mapOf("online" to true).onlineFromMqttFields()!!)
        assertFalse(mapOf("online" to false).onlineFromMqttFields()!!)
        assertTrue(mapOf("online" to "true").onlineFromMqttFields()!!)
        assertTrue(mapOf("online" to 1).onlineFromMqttFields()!!)
        assertNull(emptyMap<String, Any?>().onlineFromMqttFields())
    }

    @Test
    fun resolveLabDeviceOnline_prefersHttpThenMqttWhenConnected() {
        assertTrue(
            resolveLabDeviceOnline(
                httpOnline = true,
                labMode = true,
                mqttConnected = false,
                mqttFields = mapOf("online" to false),
            ),
        )
        assertTrue(
            resolveLabDeviceOnline(
                httpOnline = false,
                labMode = true,
                mqttConnected = true,
                mqttFields = mapOf("online" to true),
            ),
        )
        assertFalse(
            resolveLabDeviceOnline(
                httpOnline = false,
                labMode = true,
                mqttConnected = false,
                mqttFields = mapOf("online" to true),
            ),
        )
        assertFalse(
            resolveLabDeviceOnline(
                httpOnline = false,
                labMode = false,
                mqttConnected = true,
                mqttFields = mapOf("online" to true),
            ),
        )
    }
}
