package com.zhijia.app.data.deviceprogram

/**
 * 设备程序可扮演的类型注册表。按类型区分状态、控制和可上报事件。
 */
sealed class DeviceProgramType(
    val wire: String,
    val displayName: String,
    val capabilities: List<String>,
) {
    data object Light : DeviceProgramType("light", "智能灯", listOf("power"))

    data object Lock : DeviceProgramType("lock", "智能门锁", listOf("lock"))

    /** 风扇灯一体机：风速 + 灯态 */
    data object FanLight : DeviceProgramType("fan_light", "智能风扇灯", listOf("fan", "light"))

    /** 空调：开关 + 目标温度 */
    data object AirConditioner : DeviceProgramType("ac", "空调", listOf("hvac"))

    companion object {
        val supportedTypes: List<DeviceProgramType> by lazy(LazyThreadSafetyMode.PUBLICATION) {
            listOf(Light, Lock, FanLight, AirConditioner)
        }

        fun fromWire(value: String): DeviceProgramType? =
            when (value) {
                Light.wire -> Light
                Lock.wire -> Lock
                FanLight.wire -> FanLight
                AirConditioner.wire -> AirConditioner
                else -> null
            }
    }
}

sealed interface DeviceProgramState {
    fun toJsonString(): String

    data class Light(
        val on: Boolean,
        val brightness: Int = 70,
        val colorTemp: Int = 4000,
    ) : DeviceProgramState {
        override fun toJsonString(): String =
            """{"on":$on,"brightness":$brightness,"color_temp":$colorTemp}"""
    }

    data class Lock(val locked: Boolean) : DeviceProgramState {
        override fun toJsonString(): String = """{"locked":$locked}"""
    }

    data class FanLight(
        val fanOn: Boolean,
        val lightOn: Boolean,
        val speed: Int,
        val brightness: Int = 70,
        val colorTemp: Int = 4000,
    ) : DeviceProgramState {
        override fun toJsonString(): String =
            """{"fan_on":$fanOn,"light_on":$lightOn,"speed":$speed,"brightness":$brightness,"color_temp":$colorTemp}"""
    }

    data class AirConditioner(
        val power: Boolean,
        val targetTemp: Int,
        val mode: String = "cool",
        val fanSpeed: String = "auto",
    ) : DeviceProgramState {
        override fun toJsonString(): String =
            """{"power":$power,"target_temp":$targetTemp,"mode":"$mode","fan_speed":"$fanSpeed"}"""
    }
}

sealed interface DeviceControlCommand {
    fun toJsonString(): String

    data class SetPower(val on: Boolean) : DeviceControlCommand {
        override fun toJsonString(): String = """{"action":"setPower","on":$on}"""
    }

    data class SetLocked(val locked: Boolean) : DeviceControlCommand {
        override fun toJsonString(): String = """{"action":"setLocked","locked":$locked}"""
    }

    data class SetFan(val on: Boolean, val speed: Int = 50) : DeviceControlCommand {
        override fun toJsonString(): String = """{"action":"setFan","fan_on":$on,"speed":$speed}"""
    }

    data class SetFanLightLight(val on: Boolean) : DeviceControlCommand {
        override fun toJsonString(): String = """{"action":"setFanLightLight","light_on":$on}"""
    }

    data class SetAcPower(val on: Boolean) : DeviceControlCommand {
        override fun toJsonString(): String = """{"action":"setAcPower","power":$on}"""
    }

    data class SetTargetTemp(val celsius: Int) : DeviceControlCommand {
        override fun toJsonString(): String = """{"action":"setTargetTemp","target_temp":$celsius}"""
    }

    data class SetAcMode(val mode: String) : DeviceControlCommand {
        override fun toJsonString(): String = """{"action":"setAcMode","mode":"$mode"}"""
    }

    data class SetAcFanSpeed(val level: String) : DeviceControlCommand {
        override fun toJsonString(): String = """{"action":"setAcFanSpeed","fan_speed":"$level"}"""
    }

    data class SetBrightness(val percent: Int) : DeviceControlCommand {
        override fun toJsonString(): String = """{"action":"setBrightness","brightness":$percent}"""
    }

    data class SetColorTemp(val kelvin: Int) : DeviceControlCommand {
        override fun toJsonString(): String = """{"action":"setColorTemp","color_temp":$kelvin}"""
    }

    data class SetFanSpeed(val speed: Int) : DeviceControlCommand {
        override fun toJsonString(): String = """{"action":"setFanSpeed","speed":$speed}"""
    }
}

/** 设备主动上报的事件；按类型在 [DeviceProgramEvents] 中列出可用项 */
sealed interface DeviceProgramEvent {
    val wire: String
    fun toJsonString(): String

    /** 人体传感器类设备用；智能灯不再默认上报此类事件 */
    data class MotionLinger(val message: String = "有人徘徊") : DeviceProgramEvent {
        override val wire: String = "motion_linger"
        override fun toJsonString(): String =
            """{"event":"motion_linger","message":"${message.replace("\"", "\\\"")}"}"""
    }

    /** 智能灯：灯体异常（与门锁徘徊、风扇堵转等区分） */
    data class LampFault(val message: String = "灯芯过热保护") : DeviceProgramEvent {
        override val wire: String = "lamp_fault"
        override fun toJsonString(): String =
            """{"event":"lamp_fault","message":"${message.replace("\"", "\\\"")}"}"""
    }

    data class DoorUnlocked(val message: String = "门已解锁") : DeviceProgramEvent {
        override val wire: String = "door_unlocked"
        override fun toJsonString(): String =
            """{"event":"door_unlocked","message":"${message.replace("\"", "\\\"")}"}"""
    }

    data class FanStall(val message: String = "风扇堵转") : DeviceProgramEvent {
        override val wire: String = "fan_stall"
        override fun toJsonString(): String =
            """{"event":"fan_stall","message":"${message.replace("\"", "\\\"")}"}"""
    }

    data class FilterReminder(val message: String = "滤网需清洗") : DeviceProgramEvent {
        override val wire: String = "filter_reminder"
        override fun toJsonString(): String =
            """{"event":"filter_reminder","message":"${message.replace("\"", "\\\"")}"}"""
    }
}

object DeviceProgramEvents {
    fun primaryFor(type: DeviceProgramType): DeviceProgramEvent? = when (type) {
        DeviceProgramType.Light -> DeviceProgramEvent.LampFault()
        DeviceProgramType.Lock -> DeviceProgramEvent.DoorUnlocked("门外有人按门铃")
        DeviceProgramType.FanLight -> DeviceProgramEvent.FanStall()
        DeviceProgramType.AirConditioner -> DeviceProgramEvent.FilterReminder()
    }

    fun mqttPayload(event: DeviceProgramEvent): Pair<String, String> =
        event.wire to when (event) {
            is DeviceProgramEvent.MotionLinger -> event.message
            is DeviceProgramEvent.LampFault -> event.message
            is DeviceProgramEvent.DoorUnlocked -> event.message
            is DeviceProgramEvent.FanStall -> event.message
            is DeviceProgramEvent.FilterReminder -> event.message
        }
}

object DeviceProgramCodec {
    private val BOOL_ON = Regex(""""on"\s*:\s*(true|false)""", RegexOption.IGNORE_CASE)
    private val BOOL_LOCKED = Regex(""""locked"\s*:\s*(true|false)""", RegexOption.IGNORE_CASE)
    private val ACTION = Regex(""""action"\s*:\s*"([^"]+)"""")
    private val TYPE = Regex(""""type"\s*:\s*"([^"]+)"""")
    private val EVENT = Regex(""""event"\s*:\s*"([^"]+)"""")
    private val MESSAGE = Regex(""""message"\s*:\s*"([^"]*)"""")

    fun deviceInfoJson(type: DeviceProgramType): String {
        val caps = type.capabilities.joinToString(prefix = "\"", postfix = "\"", separator = "\",\"")
        return """{"type":"${type.wire}","capabilities":[$caps]}"""
    }

    fun parseTypeFromDeviceInfo(json: String): String? = TYPE.find(json)?.groupValues?.getOrNull(1)

    fun applyCommand(
        type: DeviceProgramType,
        state: DeviceProgramState,
        command: DeviceControlCommand,
    ): DeviceProgramState? {
        return when (type) {
            DeviceProgramType.Light -> {
                val current = state as? DeviceProgramState.Light ?: DeviceProgramState.Light(false)
                when (command) {
                    is DeviceControlCommand.SetPower -> current.copy(on = command.on)
                    is DeviceControlCommand.SetBrightness -> current.copy(brightness = command.percent, on = true)
                    is DeviceControlCommand.SetColorTemp -> current.copy(colorTemp = command.kelvin, on = true)
                    else -> null
                }
            }
            DeviceProgramType.Lock -> {
                val current = state as? DeviceProgramState.Lock ?: DeviceProgramState.Lock(locked = true)
                when (command) {
                    is DeviceControlCommand.SetLocked -> current.copy(locked = command.locked)
                    else -> null
                }
            }
            DeviceProgramType.FanLight -> {
                val current = state as? DeviceProgramState.FanLight
                    ?: DeviceProgramState.FanLight(fanOn = false, lightOn = false, speed = 30)
                when (command) {
                    is DeviceControlCommand.SetFan -> current.copy(
                        fanOn = command.on,
                        speed = if (command.on) command.speed else current.speed,
                    )
                    is DeviceControlCommand.SetFanSpeed -> current.copy(speed = command.speed, fanOn = true)
                    is DeviceControlCommand.SetFanLightLight -> current.copy(lightOn = command.on)
                    is DeviceControlCommand.SetPower -> current.copy(lightOn = command.on)
                    is DeviceControlCommand.SetBrightness -> current.copy(brightness = command.percent, lightOn = true)
                    is DeviceControlCommand.SetColorTemp -> current.copy(colorTemp = command.kelvin, lightOn = true)
                    else -> null
                }
            }
            DeviceProgramType.AirConditioner -> {
                val current = state as? DeviceProgramState.AirConditioner
                    ?: DeviceProgramState.AirConditioner(power = false, targetTemp = 26)
                when (command) {
                    is DeviceControlCommand.SetAcPower -> current.copy(power = command.on)
                    is DeviceControlCommand.SetTargetTemp -> current.copy(targetTemp = command.celsius)
                    is DeviceControlCommand.SetAcMode -> current.copy(mode = command.mode)
                    is DeviceControlCommand.SetAcFanSpeed -> current.copy(fanSpeed = command.level)
                    else -> null
                }
            }
        }
    }

    fun initialState(type: DeviceProgramType): DeviceProgramState =
        when (type) {
            DeviceProgramType.Light -> DeviceProgramState.Light(on = false)
            DeviceProgramType.Lock -> DeviceProgramState.Lock(locked = true)
            DeviceProgramType.FanLight -> DeviceProgramState.FanLight(fanOn = false, lightOn = false, speed = 30)
            DeviceProgramType.AirConditioner -> DeviceProgramState.AirConditioner(power = false, targetTemp = 26)
        }

    fun decodeState(typeWire: String, json: String): DeviceProgramState? {
        return when (DeviceProgramType.fromWire(typeWire)) {
            DeviceProgramType.Light -> {
                val on = BOOL_ON.find(json)?.groupValues?.getOrNull(1)?.toBooleanStrictOrNull() ?: false
                DeviceProgramState.Light(on)
            }
            DeviceProgramType.Lock -> {
                val locked = BOOL_LOCKED.find(json)?.groupValues?.getOrNull(1)?.toBooleanStrictOrNull() ?: true
                DeviceProgramState.Lock(locked)
            }
            else -> null
        }
    }

    fun decodeControl(json: String): DeviceControlCommand? {
        val action = ACTION.find(json)?.groupValues?.getOrNull(1) ?: return null
        return when (action) {
            "setPower" -> {
                val on = BOOL_ON.find(json)?.groupValues?.getOrNull(1)?.toBooleanStrictOrNull() ?: false
                DeviceControlCommand.SetPower(on)
            }
            "setLocked" -> {
                val locked = BOOL_LOCKED.find(json)?.groupValues?.getOrNull(1)?.toBooleanStrictOrNull() ?: true
                DeviceControlCommand.SetLocked(locked)
            }
            else -> null
        }
    }

    fun decodeEvent(json: String): DeviceProgramEvent? {
        val wire = EVENT.find(json)?.groupValues?.getOrNull(1) ?: return null
        val message = MESSAGE.find(json)?.groupValues?.getOrNull(1) ?: ""
        return when (wire) {
            "motion_linger" -> DeviceProgramEvent.MotionLinger(message.ifBlank { "有人徘徊" })
            "lamp_fault" -> DeviceProgramEvent.LampFault(message.ifBlank { "灯芯过热保护" })
            "door_unlocked" -> DeviceProgramEvent.DoorUnlocked(message.ifBlank { "门已解锁" })
            "fan_stall" -> DeviceProgramEvent.FanStall(message.ifBlank { "风扇堵转" })
            "filter_reminder" -> DeviceProgramEvent.FilterReminder(message.ifBlank { "滤网需清洗" })
            else -> null
        }
    }
}