package com.zhijia.app.ui.commission

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.zhijia.app.data.api.ApiResult
import com.zhijia.app.data.api.CommissioningApi
import com.zhijia.app.data.commission.DeviceDetailRepository
import com.zhijia.app.data.api.model.DeviceDetail
import com.zhijia.app.data.lab.DeviceMqttStateHub
import com.zhijia.app.data.model.tsl.DeviceCategory
import com.zhijia.app.data.model.tsl.StandardDeviceRegistry
import com.zhijia.app.data.model.tsl.ThingSpec
import com.zhijia.app.data.provision.LocalPresentation
import com.zhijia.app.data.session.AuthSession
import com.zhijia.app.ui.UserMessages
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch

class DeviceDetailViewModel(
    private val repository: DeviceDetailRepository,
    private val commissioning: () -> CommissioningApi,
    private val session: AuthSession,
    private val presentation: LocalPresentation,
    private val messages: UserMessages,
    private val mqttHub: DeviceMqttStateHub,
    private val labMode: () -> Boolean,
    private val deviceId: String,
) : ViewModel() {
    var detail by mutableStateOf<DeviceDetail?>(null)
    var deviceMissing by mutableStateOf(false)
    var error by mutableStateOf<String?>(null)
    var loading by mutableStateOf(false)
    var accessSample by mutableStateOf<String?>(null)
    var mqttStateLine by mutableStateOf<String?>(null)
        private set
    var commandMessage by mutableStateOf<String?>(null)
        private set
    var lastMqttEventLine by mutableStateOf<String?>(null)
        private set

    /**
     * 当前设备的标准化物模型描述（根据设备品类或上报字段自动解析）
     */
    val thingSpec: ThingSpec
        get() {
            val live = mqttHub.liveState(deviceId)?.fields
            return StandardDeviceRegistry.resolveThingSpec(
                deviceId = deviceId,
                model = detail?.model,
                capabilities = detail?.capabilities,
                liveFields = live,
            )
        }

    /**
     * 设备当前合并属性（能力影子 + 实时 MQTT 状态）
     */
    val liveValues: Map<String, Any?>
        get() {
            val merged = mutableMapOf<String, Any?>()
            detail?.capabilities?.let { merged.putAll(it) }
            presentation.shadow(deviceId)?.let { merged.putAll(it) }
            mqttHub.liveState(deviceId)?.fields?.let { fields ->
                merged.putAll(fields)
                fields["target_temp"]?.let { merged["target_temperature"] = it }
                fields["target_temperature"]?.let { merged["target_temp"] = it }
            }
            return merged
        }

    /**
     * 通用物模型属性下发方法（支持开关、无级滑块、模式枚举等）
     */
    fun setProperty(propertyId: String, newValue: Any) {
        viewModelScope.launch {
            commandMessage = null
            val homeId = session.currentHomeId() ?: return@launch
            val payload = when (propertyId) {
                "on" -> if (newValue == true) mapOf("action" to "on") else mapOf("action" to "off")
                "light_on" -> if (newValue == true) mapOf("action" to "on") else mapOf("action" to "off")
                "fan_on" -> mapOf("action" to "set_fan", "fan_on" to newValue)
                "brightness" -> mapOf("action" to "set_brightness", "brightness" to newValue)
                "color_temp" -> mapOf("action" to "set_color_temp", "color_temp" to newValue)
                "speed" -> mapOf("action" to "set_fan", "fan_on" to true, "speed" to newValue)
                "target_temp", "target_temperature" -> mapOf(
                    "action" to "set_target_temp",
                    "target_temp" to (newValue as Number).toInt(),
                )
                "mode" -> mapOf("action" to "set_mode", "mode" to newValue)
                "fan_speed" -> mapOf("action" to "set_fan_speed", "fan_speed" to newValue)
                "power" -> if (newValue == true) mapOf("action" to "on", "power" to true) else mapOf("action" to "off", "power" to false)
                "locked" -> if (newValue == true) mapOf("action" to "lock") else mapOf("action" to "unlock")
                else -> mapOf("action" to "set_property", "property" to propertyId, "value" to newValue, propertyId to newValue)
            }
            val ok = mqttHub.publishCommand(homeId, deviceId, payload)
            commandMessage = if (ok) null else "MQTT 控制未发出，请确认已连接实验室 Broker。"
        }
    }

    /**
     * 通用物模型动作触发方法（如远程开锁、一键全开窗帘、校准）
     */
    fun triggerAction(actionId: String, params: Map<String, Any?> = emptyMap()) {
        viewModelScope.launch {
            commandMessage = null
            val homeId = session.currentHomeId() ?: return@launch
            val payload = mutableMapOf<String, Any?>("action" to actionId).apply {
                putAll(params)
            }
            val ok = mqttHub.publishCommand(homeId, deviceId, payload)
            commandMessage = if (ok) null else "MQTT 控制未发出，请确认已连接实验室 Broker。"
        }
    }

    init {
        refresh()
        mqttHub.states
            .onEach { mqttStateLine = mqttHub.liveState(deviceId)?.summary }
            .launchIn(viewModelScope)
        mqttHub.deviceEvents
            .onEach { event ->
                if (event.deviceId == deviceId) {
                    lastMqttEventLine = event.summary
                }
            }
            .launchIn(viewModelScope)
    }

    fun refresh() {
        viewModelScope.launch {
            loading = true
            error = null
            deviceMissing = false
            val homeId = session.currentHomeId()
            val access = session.authorizedAccess()
            if (homeId == null || access == null) {
                error = messages.of(com.zhijia.app.data.api.apiError("unauthorized", 401))
                loading = false
                return@launch
            }
            when (val probe = repository.probe(deviceId)) {
                null -> {
                    error = messages.of(com.zhijia.app.data.api.apiError("unauthorized", 401))
                    loading = false
                    return@launch
                }
                is ApiResult.Err -> error = messages.of(probe.error)
                is ApiResult.Ok -> {
                    probe.value.capabilities?.let { presentation.rememberShadow(deviceId, it, homeId) }
                    if (probe.value.status == "ready") {
                        accessSample = "ready"
                    }
                }
            }
            when (val loaded = repository.loadDetail(deviceId)) {
                is ApiResult.Ok -> {
                    val currentHome = session.currentHomeId()
                    if (currentHome != null && loaded.value.homeId != currentHome) {
                        deviceMissing = true
                        detail = null
                    } else {
                        detail = loaded.value
                        deviceMissing = false
                    }
                }
                is ApiResult.Err -> {
                    if (loaded.error.code == "device_not_found" ||
                        loaded.error.httpStatus == 404
                    ) {
                        deviceMissing = true
                        detail = null
                    } else {
                        error = messages.of(loaded.error)
                    }
                }
            }
            mqttStateLine = mqttHub.liveState(deviceId)?.summary
            loading = false
        }
    }

    fun controlLayout(): DeviceControlLayout {
        if (deviceMissing) return DeviceControlLayout.Missing
        val spec = thingSpec
        if (spec.category == DeviceCategory.Lock || isLockKind()) {
            return DeviceControlLayout.Lock
        }
        if (spec.category == DeviceCategory.FanLight || deviceFieldKeys().contains("fan_on")) {
            return DeviceControlLayout.Generic
        }
        if (spec.category == DeviceCategory.AirConditioner || isAcKind()) {
            return if (deviceHasTargetTemperature()) {
                DeviceControlLayout.AirConditioner
            } else {
                DeviceControlLayout.Generic
            }
        }
        if (isLightLayoutEligible()) {
            return if (deviceHasBrightness()) {
                DeviceControlLayout.LightWithBrightness
            } else {
                DeviceControlLayout.LightPowerOnly
            }
        }
        return DeviceControlLayout.Generic
    }

    /** 本机实际上报的字段（能力、影子、实时 MQTT），不含标准模板补全项 */
    private fun deviceFieldKeys(): Set<String> {
        val keys = mutableSetOf<String>()
        detail?.capabilities?.keys?.let { keys.addAll(it) }
        presentation.shadow(deviceId)?.keys?.let { keys.addAll(it) }
        mqttHub.liveState(deviceId)?.fields?.keys?.let { keys.addAll(it) }
        return keys
    }

    fun deviceHasBrightness(): Boolean {
        val keys = deviceFieldKeys()
        return keys.contains("brightness") || keys.contains("light_brightness")
    }

    fun deviceHasTargetTemperature(): Boolean {
        val keys = deviceFieldKeys()
        return keys.contains("target_temp") || keys.contains("target_temperature")
    }

    private fun isLightLayoutEligible(): Boolean {
        if (isAcKind()) return false
        if (deviceFieldKeys().contains("fan_on")) return false
        val spec = thingSpec
        if (spec.category == DeviceCategory.Light) return true
        return isLightKind()
    }

    fun brightnessPercent(): Int {
        val raw = liveValues["brightness"] ?: liveValues["light_brightness"]
        return when (raw) {
            is Number -> raw.toInt().coerceIn(1, 100)
            else -> if (lightIsOn()) 100 else 1
        }
    }

    fun targetTemperature(): Int {
        val raw = liveValues["target_temp"] ?: liveValues["target_temperature"]
        return when (raw) {
            is Number -> raw.toInt().coerceIn(16, 30)
            else -> 24
        }
    }

    fun acPowerOn(): Boolean {
        val raw = liveValues["power"] ?: liveValues["on"]
        return raw == true || raw.toString() == "true" || raw == 1.0
    }

    fun failNextProbe() {
        commissioning().failNextProbe()
    }

    fun localName(): String? = presentation.name(deviceId)

    fun localRoom(): String? = presentation.room(deviceId)

    fun shadow(): Map<String, Any?>? = presentation.shadow(deviceId)

    /** 与配网页一致：纯云锁降级条，与网关建议条互斥。 */
    fun showCloudDependentBanner(): Boolean = detail?.cloudDependent == true

    fun showGatewayBanner(): Boolean {
        if (detail?.cloudDependent == true) return false
        return presentation.suggestGateway(deviceId)
    }

    fun showLockControls(): Boolean = labMode() && isLockKind()

    fun showLightControls(): Boolean = labMode() && isLightKind()

    fun lockIsUnlocked(): Boolean {
        val fields = mqttHub.liveState(deviceId)?.fields.orEmpty()
        fields["locked"]?.let { locked ->
            if (locked is Boolean) return !locked
            when (locked.toString().lowercase()) {
                "false", "0" -> return true
                "true", "1" -> return false
            }
        }
        val state = fields["lock_state"]?.toString()?.lowercase()
        return state == "unlocked" || state == "open"
    }

    fun lightIsOn(): Boolean {
        val on = mqttHub.liveState(deviceId)?.fields?.get("on")
            ?: mqttHub.liveState(deviceId)?.fields?.get("power")
        return on == true || on.toString() == "true" || on == 1.0
    }

    fun toggleLock() {
        if (labMode()) {
            viewModelScope.launch {
                commandMessage = null
                val homeId = session.currentHomeId() ?: return@launch
                val action = if (lockIsUnlocked()) "lock" else "unlock"
                val ok = mqttHub.publishCommand(homeId, deviceId, mapOf("action" to action))
                commandMessage = if (ok) null else "MQTT 控制未发出，请确认已连接实验室 Broker。"
            }
        } else {
            setProperty("locked", lockIsUnlocked())
        }
    }

    fun setLight(on: Boolean) {
        viewModelScope.launch {
            commandMessage = null
            val homeId = session.currentHomeId() ?: return@launch
            val action = if (on) "on" else "off"
            val ok = mqttHub.publishCommand(homeId, deviceId, mapOf("action" to action))
            commandMessage = if (ok) null else "MQTT 控制未发出，请确认已连接实验室 Broker。"
        }
    }

    private fun isLockKind(): Boolean {
        val id = deviceId.lowercase()
        if (id.startsWith("lock-")) return true
        if (id.startsWith("dp-") && detail?.model?.contains("LOCK", ignoreCase = true) == true) return true
        return detail?.capabilities?.containsKey("lock_state") == true ||
            mqttHub.liveState(deviceId)?.fields?.containsKey("lock_state") == true ||
            mqttHub.liveState(deviceId)?.fields?.containsKey("locked") == true ||
            detail?.capabilities?.containsKey("locked") == true
    }

    fun isAcKind(): Boolean {
        val id = deviceId.lowercase()
        if (id.startsWith("ac-") || id.startsWith("air")) return true
        if (id.startsWith("dp-") && detail?.model?.contains("AC", ignoreCase = true) == true) return true
        val caps = detail?.capabilities.orEmpty()
        val live = mqttHub.liveState(deviceId)?.fields.orEmpty()
        return caps.containsKey("target_temp") || caps.containsKey("target_temperature") ||
            live.containsKey("target_temp") || live.containsKey("target_temperature")
    }

    private fun isLightKind(): Boolean {
        val id = deviceId.lowercase()
        if (id.startsWith("light-")) return true
        if (id.startsWith("dp-") && detail?.model?.contains("LIGHT", ignoreCase = true) == true) return true
        val caps = detail?.capabilities.orEmpty()
        if (caps.containsKey("on") || caps.containsKey("brightness")) return true
        val live = mqttHub.liveState(deviceId)?.fields.orEmpty()
        return live.containsKey("on") || live.containsKey("brightness")
    }
}
