package com.zhijia.app.ui.home

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.zhijia.app.data.api.ApiResult
import com.zhijia.app.data.api.model.CloudDevice
import com.zhijia.app.data.home.HomeDevicesRepository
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

    private companion object {
        const val PENDING_POLL_MS = 2_500L
    }
}
