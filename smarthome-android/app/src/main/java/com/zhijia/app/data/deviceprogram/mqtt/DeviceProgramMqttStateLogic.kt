package com.zhijia.app.data.deviceprogram.mqtt

import com.zhijia.app.data.deviceprogram.DeviceControlCommand
import com.zhijia.app.data.deviceprogram.DeviceProgramCodec
import com.zhijia.app.data.deviceprogram.DeviceProgramState
import com.zhijia.app.data.deviceprogram.DeviceProgramType

object DeviceProgramMqttStateLogic {
    fun initialFields(type: DeviceProgramType): MutableMap<String, Any?> {
        val state = DeviceProgramCodec.initialState(type)
        return fieldsFromState(state, type)
    }

    fun applyLocalCommand(type: DeviceProgramType, fields: MutableMap<String, Any?>, command: DeviceControlCommand) {
        val state = decodeState(type, fields) ?: return
        val next = DeviceProgramCodec.applyCommand(type, state, command) ?: return
        encodeInto(fields, next)
        syncAliases(fields, type)
    }

    fun applyMqttCommand(type: DeviceProgramType, fields: MutableMap<String, Any?>, cmd: Map<String, Any?>) {
        val action = (cmd["action"] ?: cmd["command"])?.toString().orEmpty()
        when (type) {
            DeviceProgramType.Light -> when (action) {
                "on", "toggle" -> {
                    if (action == "toggle") fields["on"] = fields["on"] != true else fields["on"] = true
                }
                "off" -> fields["on"] = false
                "set_brightness" -> {
                    fields["brightness"] = cmd["brightness"]?.toString()?.toIntOrNull()?.coerceIn(1, 100) ?: 50
                    fields["on"] = true
                }
                "set_color_temp" -> {
                    fields["color_temp"] = cmd["color_temp"]?.toString()?.toIntOrNull()?.coerceIn(2700, 6500) ?: 4000
                    fields["on"] = true
                }
                else -> cmd["on"]?.let { fields["on"] = it == true || it.toString() == "true" }
            }
            DeviceProgramType.Lock -> when (action) {
                "lock" -> fields["locked"] = true
                "unlock" -> fields["locked"] = false
                else -> Unit
            }
            DeviceProgramType.FanLight -> when (action) {
                "on" -> fields["light_on"] = true
                "off" -> fields["light_on"] = false
                "set_brightness" -> {
                    fields["brightness"] = cmd["brightness"]?.toString()?.toIntOrNull()?.coerceIn(1, 100) ?: 70
                    fields["light_on"] = true
                }
                "set_color_temp" -> {
                    fields["color_temp"] = cmd["color_temp"]?.toString()?.toIntOrNull()?.coerceIn(2700, 6500) ?: 4000
                    fields["light_on"] = true
                }
                "set_fan" -> {
                    fields["fan_on"] = cmd["fan_on"] == true || cmd["fan_on"].toString() == "true"
                    cmd["speed"]?.toString()?.toIntOrNull()?.let { fields["speed"] = it.coerceIn(0, 100) }
                }
                else -> Unit
            }
            DeviceProgramType.AirConditioner -> when (action) {
                "on" -> fields["power"] = true
                "off" -> fields["power"] = false
                "set_target_temp" -> {
                    val t = cmd["target_temp"]?.toString()?.toIntOrNull()
                        ?: cmd["target_temperature"]?.toString()?.toIntOrNull()
                    t?.let {
                        fields["target_temp"] = it
                        fields["target_temperature"] = it
                    }
                    fields["power"] = true
                }
                "set_mode" -> cmd["mode"]?.toString()?.let { fields["mode"] = it }
                "set_fan_speed" -> cmd["fan_speed"]?.toString()?.let { fields["fan_speed"] = it }
                "set_property" -> when (cmd["property"]?.toString()) {
                    "target_temperature", "target_temp" -> cmd["value"]?.toString()?.toIntOrNull()?.let {
                        fields["target_temp"] = it
                        fields["target_temperature"] = it
                        fields["power"] = true
                    }
                    "mode" -> cmd["value"]?.toString()?.let { fields["mode"] = it }
                    "fan_speed" -> cmd["value"]?.toString()?.let { fields["fan_speed"] = it }
                    else -> Unit
                }
                else -> Unit
            }
        }
        syncAliases(fields, type)
    }

    fun decodeState(type: DeviceProgramType, fields: Map<String, Any?>): DeviceProgramState? =
        when (type) {
            DeviceProgramType.Light -> DeviceProgramState.Light(
                on = fields["on"] == true,
                brightness = fields["brightness"]?.toString()?.toIntOrNull() ?: 70,
                colorTemp = fields["color_temp"]?.toString()?.toIntOrNull() ?: 4000,
            )
            DeviceProgramType.Lock -> DeviceProgramState.Lock(locked = fields["locked"] != false)
            DeviceProgramType.FanLight -> DeviceProgramState.FanLight(
                fanOn = fields["fan_on"] == true,
                lightOn = fields["light_on"] == true,
                speed = fields["speed"]?.toString()?.toIntOrNull() ?: 0,
                brightness = fields["brightness"]?.toString()?.toIntOrNull() ?: 70,
                colorTemp = fields["color_temp"]?.toString()?.toIntOrNull() ?: 4000,
            )
            DeviceProgramType.AirConditioner -> DeviceProgramState.AirConditioner(
                power = fields["power"] == true,
                targetTemp = fields["target_temp"]?.toString()?.toIntOrNull()
                    ?: fields["target_temperature"]?.toString()?.toIntOrNull()
                    ?: 26,
                mode = fields["mode"]?.toString() ?: "cool",
                fanSpeed = fields["fan_speed"]?.toString() ?: "auto",
            )
        }

    private fun fieldsFromState(state: DeviceProgramState, type: DeviceProgramType): MutableMap<String, Any?> {
        val fields = mutableMapOf<String, Any?>()
        encodeInto(fields, state)
        if (type == DeviceProgramType.Lock) {
            fields["battery"] = 88
            fields["door_open"] = false
        }
        syncAliases(fields, type)
        return fields
    }

    private fun encodeInto(fields: MutableMap<String, Any?>, state: DeviceProgramState) {
        when (state) {
            is DeviceProgramState.Light -> {
                fields["on"] = state.on
                fields["brightness"] = state.brightness
                fields["color_temp"] = state.colorTemp
            }
            is DeviceProgramState.Lock -> fields["locked"] = state.locked
            is DeviceProgramState.FanLight -> {
                fields["fan_on"] = state.fanOn
                fields["light_on"] = state.lightOn
                fields["speed"] = state.speed
                fields["brightness"] = state.brightness
                fields["color_temp"] = state.colorTemp
            }
            is DeviceProgramState.AirConditioner -> {
                fields["power"] = state.power
                fields["target_temp"] = state.targetTemp
                fields["target_temperature"] = state.targetTemp
                fields["mode"] = state.mode
                fields["fan_speed"] = state.fanSpeed
            }
        }
    }

    private fun syncAliases(fields: MutableMap<String, Any?>, type: DeviceProgramType) {
        if (type == DeviceProgramType.AirConditioner) {
            fields["target_temp"]?.let { fields["target_temperature"] = it }
        }
    }
}