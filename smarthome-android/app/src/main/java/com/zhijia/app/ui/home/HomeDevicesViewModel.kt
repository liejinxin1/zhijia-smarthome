package com.zhijia.app.ui.home

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.zhijia.app.data.api.ApiResult
import com.zhijia.app.data.api.model.CloudDevice
import com.zhijia.app.data.device.DevicePowerState
import com.zhijia.app.data.home.HomeDevicesRepository
import com.zhijia.app.data.provision.LocalPresentation
import com.zhijia.app.data.lab.DeviceMqttStateHub
import com.zhijia.app.data.lab.MqttConnectionStatus
import com.zhijia.app.data.lab.resolveLabDeviceOnline
import com.zhijia.app.data.session.AuthSession
import com.zhijia.app.data.storage.DeviceCacheStore
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class HomeDevicesViewModel(
    private val repository: HomeDevicesRepository,
    private val session: AuthSession,
    private val mqttHub: DeviceMqttStateHub,
    private val presentation: LocalPresentation,
    private val labMode: () -> Boolean,
    private val deviceCache: DeviceCacheStore? = null,
) : ViewModel() {
    var devices by mutableStateOf<List<CloudDevice>>(emptyList())
    var mqttRevision by mutableStateOf(0)
        private set
    var mqttStatus by mutableStateOf(MqttConnectionStatus.Idle)
        private set
    private var backendGeneration by mutableIntStateOf(0)

    init {
        session.currentHomeId()?.let { homeId ->
            val cached = deviceCache?.loadDevices(homeId).orEmpty()
            if (cached.isNotEmpty()) {
                devices = cached
            }
        }
        mqttHub.states
            .onEach { mqttRevision++ }
            .launchIn(viewModelScope)
        mqttHub.connectionStatus
            .onEach { mqttStatus = it }
            .launchIn(viewModelScope)
        mqttHub.lifecyclePulse
            .onEach { refresh() }
            .launchIn(viewModelScope)
        viewModelScope.launch {
            while (isActive) {
                delay(PENDING_POLL_MS)
                if (!labMode()) continue
                val pending = devices.any { device ->
                    device.capabilitiesStatus != "ready" && device.capabilitiesStatus != "failed"
                }
                if (pending) {
                    refresh()
                }
            }
        }
    }

    fun onBackendRebuilt() {
        backendGeneration++
        refresh()
    }

    fun refresh() {
        backendGeneration
        viewModelScope.launch {
            val homeId = session.currentHomeId() ?: return@launch
            if (devices.isEmpty()) {
                val cached = deviceCache?.loadDevices(homeId).orEmpty()
                if (cached.isNotEmpty()) devices = cached
            }
            when (val result = repository.loadDevices()) {
                is ApiResult.Ok -> {
                    devices = result.value
                    deviceCache?.saveDevices(homeId, result.value)
                }
                is ApiResult.Err -> session.signOutIfUnauthorized(result.error)
            }
        }
    }

    fun title(device: CloudDevice): String =
        repository.displayName(device).ifBlank { device.model ?: device.id }

    fun room(device: CloudDevice): String? = repository.room(device)

    fun mqttSummary(device: CloudDevice): String? {
        mqttRevision
        return mqttHub.liveState(device.id)?.summary
    }

    fun deviceOnline(device: CloudDevice): Boolean {
        mqttRevision
        return resolveLabDeviceOnline(
            httpOnline = device.online,
            labMode = labMode(),
            mqttConnected = mqttStatus == MqttConnectionStatus.Connected,
            mqttFields = mqttHub.liveState(device.id)?.fields,
        )
    }

    fun showMqttDisconnectedBanner(): Boolean {
        mqttStatus
        backendGeneration
        return labMode() &&
            mqttStatus != MqttConnectionStatus.Connected &&
            mqttStatus != MqttConnectionStatus.Idle
    }

    /** 与详情页相同的影子 + MQTT 合并逻辑；无实时字段时回退探测保存的云端状态。 */
    fun powerOn(device: CloudDevice): Boolean {
        mqttRevision
        val merged = DevicePowerState.mergeLiveFields(
            cloudCapabilities = device.capabilities,
            shadow = presentation.shadow(device.id),
            mqttFields = mqttHub.liveState(device.id)?.fields,
        )
        return DevicePowerState.powerOn(device, merged)
    }

    fun canTogglePower(device: CloudDevice): Boolean =
        labMode() && isLightKind(device) && deviceOnline(device)

    /** 与设备详情页灯光控制相同：实验室下对灯类设备发 MQTT 开关指令。 */
    fun setPower(device: CloudDevice, on: Boolean) {
        if (!canTogglePower(device)) return
        viewModelScope.launch {
            val homeId = session.currentHomeId() ?: return@launch
            val action = if (on) "on" else "off"
            mqttHub.publishCommand(homeId, device.id, mapOf("action" to action))
        }
    }

    /**
     * 执行场景里保存的开关动作：按设备控制页同类指令逐台 MQTT 下发（不单认首页灯的 canTogglePower）。
     * @param onComplete 返回未能执行的设备说明列表（空表示全部尝试成功）。
     */
    fun executeSceneActions(
        deviceActions: Map<String, Boolean>,
        onComplete: (failedDeviceNames: List<String>) -> Unit,
    ) {
        viewModelScope.launch {
            val homeId = session.currentHomeId()
            if (homeId == null) {
                onComplete(listOf("当前未进入家庭"))
                return@launch
            }
            mqttRevision
            val failed = mutableListOf<String>()
            for ((deviceId, wantOn) in deviceActions) {
                val device = devices.find { it.id == deviceId }
                if (device == null) {
                    failed.add(deviceId)
                    continue
                }
                val label = title(device)
                if (!deviceOnline(device)) {
                    failed.add(label)
                    continue
                }
                val live = mqttHub.liveState(device.id)?.fields.orEmpty()
                when (
                    val plan = SceneExecutionPlanner.plan(
                        device = device,
                        wantPowerOn = wantOn,
                        liveFields = live,
                        displayName = label,
                    )
                ) {
                    is SceneCommandPlan.Unsupported -> failed.add(plan.reason)
                    is SceneCommandPlan.Command -> {
                        val published = mqttHub.publishCommand(homeId, device.id, plan.payload)
                        if (!published) {
                            failed.add(label)
                        }
                    }
                }
            }
            onComplete(failed)
        }
    }

    private fun isLightKind(device: CloudDevice): Boolean {
        val id = device.id.lowercase()
        if (id.startsWith("light-")) return true
        val live = mqttHub.liveState(device.id)?.fields.orEmpty()
        return live.containsKey("on") || live.containsKey("brightness")
    }

    private companion object {
        const val PENDING_POLL_MS = 2_500L
    }
}
