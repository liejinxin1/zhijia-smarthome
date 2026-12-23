package com.zhijia.app.data.deviceprogram.mqtt

import com.zhijia.app.data.deviceprogram.DeviceControlCommand
import com.zhijia.app.data.deviceprogram.DeviceProgramType
import com.zhijia.app.data.model.tsl.StandardDeviceRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DeviceProgramMqttStateLogicTest {
    @Test
    fun fanLight_hasColorTempInInitialFields() {
        val fields = DeviceProgramMqttStateLogic.initialFields(DeviceProgramType.FanLight)
        assertEquals(4000, fields["color_temp"])
    }

    @Test
    fun ac_setTargetTempFromMqtt() {
        val fields = DeviceProgramMqttStateLogic.initialFields(DeviceProgramType.AirConditioner)
        DeviceProgramMqttStateLogic.applyMqttCommand(
            DeviceProgramType.AirConditioner,
            fields,
            mapOf("action" to "set_target_temp", "target_temp" to 22),
        )
        assertEquals(22, fields["target_temp"])
        assertEquals(22, fields["target_temperature"])
    }

    @Test
    fun ac_setTargetTempFromMqtt_doublePayload() {
        val fields = DeviceProgramMqttStateLogic.initialFields(DeviceProgramType.AirConditioner)
        DeviceProgramMqttStateLogic.applyMqttCommand(
            DeviceProgramType.AirConditioner,
            fields,
            mapOf("action" to "set_target_temp", "target_temp" to 22.0),
        )
        assertEquals(22, fields["target_temp"])
        val decoded = DeviceProgramMqttStateLogic.decodeState(DeviceProgramType.AirConditioner, fields)
        assertTrue(decoded is com.zhijia.app.data.deviceprogram.DeviceProgramState.AirConditioner)
        assertEquals(22, (decoded as com.zhijia.app.data.deviceprogram.DeviceProgramState.AirConditioner).targetTemp)
    }

    @Test
    fun ac_powerOnOffFromMqtt() {
        val fields = DeviceProgramMqttStateLogic.initialFields(DeviceProgramType.AirConditioner)
        DeviceProgramMqttStateLogic.applyMqttCommand(
            DeviceProgramType.AirConditioner,
            fields,
            mapOf("action" to "on"),
        )
        assertEquals(true, fields["power"])
        DeviceProgramMqttStateLogic.applyMqttCommand(
            DeviceProgramType.AirConditioner,
            fields,
            mapOf("action" to "off"),
        )
        assertEquals(false, fields["power"])
    }

    @Test
    fun fanLight_localColorTemp() {
        val fields = DeviceProgramMqttStateLogic.initialFields(DeviceProgramType.FanLight)
        DeviceProgramMqttStateLogic.applyLocalCommand(
            DeviceProgramType.FanLight,
            fields,
            DeviceControlCommand.SetColorTemp(3000),
        )
        assertEquals(3000, fields["color_temp"])
    }

    @Test
    fun registry_resolvesFanLight_notLight() {
        val spec = StandardDeviceRegistry.resolveThingSpec(
            deviceId = "dp-1",
            model = "ZH-FANLIGHT-01",
            liveFields = mapOf("fan_on" to false, "color_temp" to 4000),
        )
        assertEquals("fan_on", spec.properties.first().id)
    }

    @Test
    fun registry_resolvesAc_byTargetTemp() {
        val spec = StandardDeviceRegistry.resolveThingSpec(
            deviceId = "dp-2",
            model = "ZH-AC-01",
            liveFields = mapOf("power" to true, "target_temp" to 25),
        )
        assertTrue(spec.properties.any { it.id == "target_temp" })
    }
}