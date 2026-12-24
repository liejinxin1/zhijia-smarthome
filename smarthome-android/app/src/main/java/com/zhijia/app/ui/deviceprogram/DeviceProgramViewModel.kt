package com.zhijia.app.ui.deviceprogram

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.zhijia.app.data.deviceprogram.AppRolePreferences
import com.zhijia.app.data.deviceprogram.BlePermissionHelper
import com.zhijia.app.data.deviceprogram.BlePermissionKind
import com.zhijia.app.data.deviceprogram.DeviceControlCommand
import com.zhijia.app.data.deviceprogram.DeviceProgramCloudBundle
import com.zhijia.app.data.deviceprogram.DeviceProgramState
import com.zhijia.app.data.deviceprogram.DeviceProgramType
import com.zhijia.app.data.deviceprogram.DeviceSimulationRepository
import com.zhijia.app.data.deviceprogram.SimulatedDeviceSlot
import com.zhijia.app.data.deviceprogram.mqtt.DeviceProgramMqttStateLogic
import com.zhijia.app.di.AppGraph
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class DeviceProgramViewModel(
    private val graph: AppGraph,
) : ViewModel() {
    private val repository = graph.deviceSimulationRepository
    private val server = repository.bleServer()
    private val rolePrefs = graph.appRolePreferences

    var slots by mutableStateOf(repository.slots)
        private set
    /** 轮播广播当前台上的 slot（与 UI 展开无关） */
    var broadcastSlotId by mutableStateOf(repository.activeSlotId)
        private set
    /** 用户当前展开操作区的 slot */
    var expandedSlotId by mutableStateOf<String?>(null)
        private set
    /** 「添加设备」区选用的类型，不修改已有 slot */
    var addDeviceType by mutableStateOf(rolePrefs.selectedDeviceType())
        private set
    var advertising by mutableStateOf(false)
    var activeSlotBleConnections by mutableIntStateOf(0)
    var status by mutableStateOf<DeviceProgramStatus?>(null)
    var peripheralSupported by mutableStateOf(true)
    /** 任意 slot 的 MQTT/状态变化时递增，驱动 Compose 重读 stateForSlot */
    var slotStateRevision by mutableIntStateOf(0)
        private set

    private val mqttBoundSlotIds = mutableSetOf<String>()

    init {
        if (repository.slots.isEmpty()) {
            val first = repository.addSlot(rolePrefs.selectedDeviceType())
            repository.selectSlot(first.id)
        }
        expandedSlotId = repository.slots.firstOrNull()?.id
        refreshSlotsFromRepo()
        bindServerCallbacks()
        repository.slots.forEach { slot ->
            ensureMqttCallbacks(slot.id)
            // 覆盖安装或进程重启后，用本机保存的连云参数自动恢复 MQTT（同一 deviceId）。
            slot.cloudBundle?.let { bundle ->
                repository.mqttRuntime(slot.id).connect(bundle)
            }
        }
        peripheralSupported = server.peripheralSupported
        repository.onActiveSlotChanged = {
            broadcastSlotId = repository.activeSlotId
        }
    }

    fun phaseFor(slot: SimulatedDeviceSlot): DeviceSlotPhase {
        slotStateRevision
        val bleCount = if (slot.id == broadcastSlotId) activeSlotBleConnections else 0
        return resolveSlotPhase(slot, advertising, broadcastSlotId, bleCount)
    }

    fun stateForSlot(slotId: String): DeviceProgramState? {
        slotStateRevision
        val type = repository.slots.firstOrNull { it.id == slotId }?.type ?: return null
        val mqtt = repository.mqttRuntime(slotId)
        if (mqtt.isConnected()) {
            return DeviceProgramMqttStateLogic.decodeState(type, mqtt.snapshotFields())
        }
        if (slotId == broadcastSlotId) {
            return server.currentState()
        }
        return null
    }

    fun toggleExpanded(slotId: String) {
        expandedSlotId = if (expandedSlotId == slotId) null else slotId
    }

    private fun refreshSlotsFromRepo() {
        slots = repository.slots
        broadcastSlotId = repository.activeSlotId
    }

    private fun bumpSlotState() {
        slotStateRevision++
        slots = repository.slots
    }

    private fun bindServerCallbacks() {
        server.onAdvertisingChanged = { advertising = it }
        server.onConnectedCountChanged = { count ->
            activeSlotBleConnections = count
            if (count > 0) {
                repository.pauseRotationForGattProvisioning()
            } else if (advertising) {
                repository.resumeRotationAfterGatt()
                broadcastSlotId = repository.activeSlotId
            }
        }
        server.onAdvertiseFailed = { message -> status = DeviceProgramStatus(message, DeviceProgramStatus.Kind.Error) }
        server.onCloudProvisionBundle = { bundle ->
            val target = broadcastSlotId ?: expandedSlotId
            if (target != null) {
                onCloudBundleFromBle(target, bundle)
            }
        }
    }

    private fun ensureMqttCallbacks(slotId: String) {
        if (slotId in mqttBoundSlotIds) return
        mqttBoundSlotIds += slotId
        val mqtt = repository.mqttRuntime(slotId)
        val slotType = { repository.slots.firstOrNull { it.id == slotId }?.type ?: DeviceProgramType.Light }
        if (mqtt.isConnected()) {
            repository.markSlotCloudLinked(slotId, true)
        }
        mqtt.onMqttConnectedChanged = { connected ->
            repository.markSlotCloudLinked(slotId, connected)
            if (!connected && repository.slots.firstOrNull { it.id == slotId }?.cloudBundle != null) {
                status = DeviceProgramStatus(
                    "「${slotLabel(slotId)}」MQTT 已断开，控制端可能显示离线。",
                    DeviceProgramStatus.Kind.Info,
                )
            }
            if (connected) {
                repository.setSlotCloudError(slotId, null)
                if (slotId == broadcastSlotId) {
                    server.setCloudLinked(true)
                    activeSlotBleConnections = 0
                }
                if (advertising && activeSlotBleConnections == 0) {
                    repository.resumeRotationAfterGatt()
                    broadcastSlotId = repository.activeSlotId
                }
                status = DeviceProgramStatus("「${slotLabel(slotId)}」MQTT 已连云。", DeviceProgramStatus.Kind.Success)
            }
            bumpSlotState()
        }
        mqtt.onMqttConnectFailed = { msg ->
            repository.setSlotCloudError(slotId, msg)
            status = DeviceProgramStatus("「${slotLabel(slotId)}」MQTT 连接失败：$msg", DeviceProgramStatus.Kind.Error)
            bumpSlotState()
        }
        mqtt.onStateChanged = {
            if (slotId == broadcastSlotId) {
                server.applyStateFromCloud(it)
            }
            bumpSlotState()
        }
        mqtt.onCloudStatusLine = { line ->
            status = DeviceProgramStatus(line, DeviceProgramStatus.Kind.Info)
        }
        mqtt.onLifecycleUnbound = {
            repository.clearSlotCloud(slotId)
            if (slotId == broadcastSlotId) server.setCloudLinked(false)
            status = DeviceProgramStatus("「${slotLabel(slotId)}」已解绑，请重新配网。", DeviceProgramStatus.Kind.Info)
            bumpSlotState()
        }
    }

    private fun slotLabel(slotId: String): String =
        repository.slots.firstOrNull { it.id == slotId }?.label ?: slotId

    private fun onCloudBundleFromBle(slotId: String, bundle: DeviceProgramCloudBundle) {
        ensureMqttCallbacks(slotId)
        repository.setSlotBundle(slotId, bundle)
        server.setCloudLinked(false)
        status = DeviceProgramStatus(
            "「${slotLabel(slotId)}」正在连接 MQTT（${bundle.mqttHost}:${bundle.mqttPort}）…",
            DeviceProgramStatus.Kind.Info,
        )
        repository.mqttRuntime(slotId).connect(bundle)
        bumpSlotState()
    }

    fun addSimulatedDevice(type: DeviceProgramType) {
        val slot = repository.addSlot(type)
        ensureMqttCallbacks(slot.id)
        expandedSlotId = slot.id
        addDeviceType = type
        refreshSlotsFromRepo()
        broadcastSlotId = repository.activeSlotId
        val pending = repository.slots.count { !it.cloudLinked }
        val broadcastNote = when {
            !advertising -> ""
            repository.isRotating() -> " 多台未连云设备将轮流广播。"
            pending >= 2 -> " 已开始轮播广播。"
            else -> " 当前仅单台待发现设备；再添加一台未连云后将自动轮播。"
        }
        status = DeviceProgramStatus(
            "已添加「${slot.label}」。$broadcastNote",
            DeviceProgramStatus.Kind.Success,
        )
    }

    fun selectAddDeviceType(type: DeviceProgramType) {
        addDeviceType = type
        rolePrefs.setSelectedDeviceType(type)
    }

    fun changeSlotType(slotId: String, type: DeviceProgramType) {
        if (advertising && slotId == broadcastSlotId && activeSlotBleConnections > 0) {
            status = DeviceProgramStatus("配网进行中无法修改轮播中设备的类型。", DeviceProgramStatus.Kind.Error)
            return
        }
        if (advertising && slotId == broadcastSlotId) {
            status = DeviceProgramStatus("请先停止广播再改正在轮播的设备类型。", DeviceProgramStatus.Kind.Error)
            return
        }
        repository.updateSlotType(slotId, type)
        bumpSlotState()
        status = DeviceProgramStatus("已将该台改为「${type.displayName}」。", DeviceProgramStatus.Kind.Success)
    }

    fun removeSlot(slotId: String) {
        if (advertising) stopBroadcast()
        repository.removeSlot(slotId)
        mqttBoundSlotIds.remove(slotId)
        if (expandedSlotId == slotId) {
            expandedSlotId = repository.slots.firstOrNull()?.id
        }
        refreshSlotsFromRepo()
    }

    fun startBroadcast(context: android.content.Context) {
        val snap = BlePermissionHelper.snapshot(
            context,
            android.bluetooth.BluetoothAdapter.getDefaultAdapter()?.isEnabled == true,
        )
        val missing = snap.userMessageMissing(BlePermissionKind.Advertise)
        if (missing != null) {
            status = DeviceProgramStatus(missing, DeviceProgramStatus.Kind.Error)
            return
        }
        val ok = repository.startBleBroadcast()
        peripheralSupported = server.peripheralSupported
        advertising = server.isAdvertising()
        broadcastSlotId = repository.activeSlotId
        status = if (ok) {
            DeviceProgramStatus("已开始广播，未连云设备将轮流出现在控制端。", DeviceProgramStatus.Kind.Info)
        } else {
            DeviceProgramStatus(server.lastError ?: "广播失败", DeviceProgramStatus.Kind.Error)
        }
    }

    fun stopBroadcast() {
        repository.stopBleBroadcast()
        advertising = false
        activeSlotBleConnections = 0
    }

    fun localCommandForSlot(slotId: String, command: DeviceControlCommand) {
        val slot = repository.slots.firstOrNull { it.id == slotId } ?: return
        val mqtt = repository.mqttRuntime(slotId)
        when {
            mqtt.isConnected() -> mqtt.applyLocal(command)
            slot.cloudLastError != null -> status = DeviceProgramStatus(
                "请先解决连云失败：${slot.cloudLastError}",
                DeviceProgramStatus.Kind.Error,
            )
            slot.cloudProvisionPending || slot.cloudBundle != null -> status = DeviceProgramStatus(
                "设备未连云，开关指令未上报云端。请检查本机 MQTT 与电脑真云是否可达。",
                DeviceProgramStatus.Kind.Error,
            )
            slotId == broadcastSlotId -> server.applyLocalControl(command)
            else -> status = DeviceProgramStatus("该设备尚未配网，请先广播并由控制端完成蓝牙连云。", DeviceProgramStatus.Kind.Info)
        }
        bumpSlotState()
    }

    fun sendPrimaryEvent(slotId: String) {
        val mqtt = repository.mqttRuntime(slotId)
        if (mqtt.isConnected()) {
            mqtt.publishPrimaryEvent()
        } else {
            status = DeviceProgramStatus("请先成功连云后再上报事件。", DeviceProgramStatus.Kind.Error)
        }
    }

    /** 一键重置当前展开（或轮播中）的模拟设备。 */
    fun resetCurrentSimulatedDevice() {
        val slotId = expandedSlotId ?: broadcastSlotId ?: repository.slots.firstOrNull()?.id
        if (slotId == null) {
            status = DeviceProgramStatus("没有可重置的模拟设备。", DeviceProgramStatus.Kind.Error)
            return
        }
        viewModelScope.launch { performSlotReset(listOf(slotId)) }
    }

    /** 重置本机全部模拟设备槽位。 */
    fun resetAllSimulatedDevices() {
        val ids = repository.slots.map { it.id }
        if (ids.isEmpty()) {
            status = DeviceProgramStatus("没有可重置的模拟设备。", DeviceProgramStatus.Kind.Error)
            return
        }
        viewModelScope.launch { performSlotReset(ids) }
    }

    private suspend fun performSlotReset(slotIds: List<String>) {
        if (advertising) stopBroadcast()
        var cloudNotified = false
        for (slotId in slotIds) {
            val bundle = repository.slots.firstOrNull { it.id == slotId }?.cloudBundle
            val mqtt = repository.mqttRuntime(slotId)
            if (bundle != null && !mqtt.isConnected()) {
                mqtt.connect(bundle)
                delay(2_500)
            }
            if (mqtt.isConnected()) {
                mqtt.publishSelfResetRequest()
                cloudNotified = true
                delay(400)
            }
            mqtt.disconnect()
            repository.clearSlotCloud(slotId)
            if (slotId == broadcastSlotId) {
                server.setCloudLinked(false)
            }
        }
        refreshSlotsFromRepo()
        bumpSlotState()
        val suffix = if (cloudNotified) {
            "云端绑定已请求解除，可重新广播并由任意账号添加。"
        } else {
            "本机已清空；若仍有云端残留绑定，请连云后再次重置或由控制端解绑。"
        }
        status = DeviceProgramStatus("重置完成。$suffix", DeviceProgramStatus.Kind.Success)
    }

    fun exitDeviceMode() {
        stopBroadcast()
        server.restoreSystemBluetoothName()
        graph.exitDeviceProgramMode()
    }

    override fun onCleared() {
        server.onAdvertisingChanged = null
        server.onConnectedCountChanged = null
        server.onStateChanged = null
        server.onAdvertiseFailed = null
        server.onCloudProvisionBundle = null
        repository.onActiveSlotChanged = null
        super.onCleared()
    }
}