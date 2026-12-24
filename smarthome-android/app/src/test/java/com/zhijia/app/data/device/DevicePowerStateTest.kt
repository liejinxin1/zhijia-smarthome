package com.zhijia.app.data.device

import com.zhijia.app.data.api.model.CloudDevice
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DevicePowerStateTest {
    private val acDevice = CloudDevice(
        id = "dp-3c4bc336dd394748",
        homeId = "home-1",
        name = "空调",
        adapter = "device_program",
        status = "ready",
        createdAt = "2025-01-01T00:00:00Z",
        model = "ZH-AC-01",
    )

    @Test
    fun ac_powerPreferredOverStaleOnFalse() {
        val merged = mapOf("power" to true, "on" to false)
        assertTrue(DevicePowerState.powerOn(acDevice, merged))
    }

    @Test
    fun ac_fallsBackToShadowWhenNoMqtt() {
        val merged = DevicePowerState.mergeLiveFields(
            shadow = mapOf("power" to true, "target_temp" to 26),
            mqttFields = null,
        )
        assertTrue(DevicePowerState.powerOn(acDevice, merged))
    }

    @Test
    fun light_prefersOnField() {
        val light = acDevice.copy(id = "light-1", model = "ZH-LIGHT-01")
        val merged = mapOf("on" to true, "power" to false)
        assertTrue(DevicePowerState.powerOn(light, merged))
    }

    @Test
    fun ac_offWhenShadowSaysOff() {
        val merged = DevicePowerState.mergeLiveFields(
            shadow = mapOf("power" to false),
            mqttFields = emptyMap(),
        )
        assertFalse(DevicePowerState.powerOn(acDevice, merged))
    }

    @Test
    fun ac_listCapabilitiesWhenNoMqttNoShadow() {
        val device = acDevice.copy(
            capabilities = mapOf("power" to true, "on" to false, "target_temp" to 26),
        )
        val merged = DevicePowerState.mergeLiveFields(
            cloudCapabilities = device.capabilities,
            shadow = null,
            mqttFields = null,
        )
        assertTrue(DevicePowerState.powerOn(device, merged))
    }

    @Test
    fun listCapabilitiesOverwriteStaleShadow_beforeMqtt() {
        val device = acDevice.copy(
            capabilities = mapOf("power" to true),
        )
        val merged = DevicePowerState.mergeLiveFields(
            cloudCapabilities = device.capabilities,
            shadow = mapOf("power" to false),
            mqttFields = null,
        )
        assertTrue(DevicePowerState.powerOn(device, merged))
    }

    @Test
    fun mqttOverwritesListCapabilities() {
        val device = acDevice.copy(
            capabilities = mapOf("power" to true),
        )
        val merged = DevicePowerState.mergeLiveFields(
            cloudCapabilities = device.capabilities,
            shadow = null,
            mqttFields = mapOf("power" to false, "on" to false),
        )
        assertFalse(DevicePowerState.powerOn(device, merged))
    }
}