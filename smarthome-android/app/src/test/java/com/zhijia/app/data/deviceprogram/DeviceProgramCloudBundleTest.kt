package com.zhijia.app.data.deviceprogram

import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DeviceProgramCloudBundleTest {
    @Test
    fun roundTrip_json() {
        val bundle = DeviceProgramCloudBundle(
            homeId = "home-1",
            deviceId = "dp-abc",
            mqttHost = "192.168.1.10",
            mqttPort = 1883,
            mqttUsername = "dp-abc",
            mqttPassword = "secret",
            deviceTypeWire = "lock",
        )
        val parsed = DeviceProgramCloudBundle.fromJson(bundle.toJson())
        assertNotNull(parsed)
        assertEquals(bundle.copy(), parsed)
    }

    @Test
    fun toString_redactsPassword() {
        val text = DeviceProgramCloudBundle(
            homeId = "h",
            deviceId = "d",
            mqttHost = "127.0.0.1",
            mqttPort = 1883,
            mqttUsername = "d",
            mqttPassword = "secret",
            deviceTypeWire = "light",
        ).toString()
        assertFalse(text.contains("secret"))
        assertTrue(text.contains("***"))
    }

    private fun assertEquals(a: DeviceProgramCloudBundle, b: DeviceProgramCloudBundle?) {
        org.junit.Assert.assertEquals(a.homeId, b?.homeId)
        org.junit.Assert.assertEquals(a.deviceId, b?.deviceId)
        org.junit.Assert.assertEquals(a.mqttPassword, b?.mqttPassword)
    }
}