package com.zhijia.app.data.deviceprogram

import com.zhijia.app.data.deviceprogram.ble.BleDeviceProgramServer
import com.zhijia.app.data.deviceprogram.mqtt.DeviceProgramMqttRuntime
import java.util.UUID
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * 设备模式：同一手机维护多台模拟设备。
 *
 * **发现列表**：Android 同一射频通常只有 **一个蓝牙 MAC**，无法变成多台物理外设。
 * 多台同时出现在控制端列表依赖 **轮播广播**（约 2.5s 一切）：制造商数据带 `type;slotId`，
 * 扫描端按 `MAC#slotId` 聚合；列表中会陆续出现多台，并非同一瞬间多路并行广播。
 * 已连云的各 slot 仍各自保持 MQTT 在线。
 */
class DeviceSimulationRepository(
    private val bleServer: BleDeviceProgramServer,
    private val appScope: CoroutineScope,
    private val slotStore: DeviceProgramSlotStore,
) {
    private val mqttBySlot = mutableMapOf<String, DeviceProgramMqttRuntime>()
    private var rotateJob: Job? = null
    /** 控制端 GATT 已连接、正在配网：暂停轮播且禁止 sync 抢 slot */
    private var rotationHeldForGatt: Boolean = false

    private val _slots = mutableListOf<SimulatedDeviceSlot>()
    val slots: List<SimulatedDeviceSlot> get() = _slots.toList()

    var activeSlotId: String? = null
        private set

    var onActiveSlotChanged: ((SimulatedDeviceSlot?) -> Unit)? = null

    init {
        restoreSlotsFromStore()
    }

    fun mqttRuntime(slotId: String): DeviceProgramMqttRuntime =
        mqttBySlot.getOrPut(slotId) { DeviceProgramMqttRuntime(appScope) }

    fun addSlot(type: DeviceProgramType): SimulatedDeviceSlot {
        val id = UUID.randomUUID().toString().take(8)
        val slot = SimulatedDeviceSlot(
            id = id,
            type = type,
            label = "${type.displayName}-${id.take(4)}",
        )
        _slots += slot
        persistSlots()
        if (!slot.cloudLinked) {
            syncBroadcastRotation()
        }
        return slot
    }

    fun removeSlot(slotId: String) {
        if (activeSlotId == slotId) {
            stopBleBroadcast()
            activeSlotId = null
        }
        mqttBySlot.remove(slotId)?.disconnect()
        _slots.removeAll { it.id == slotId }
        persistSlots()
        onActiveSlotChanged?.invoke(activeSlot())
    }

    fun selectSlot(slotId: String) {
        if (!_slots.any { it.id == slotId }) return
        activeSlotId = slotId
        applySlotToBle(_slots.first { it.id == slotId })
        onActiveSlotChanged?.invoke(activeSlot())
    }

    fun updateSlotType(slotId: String, type: DeviceProgramType) {
        val i = _slots.indexOfFirst { it.id == slotId }
        if (i < 0) return
        val label = "${type.displayName}-${slotId.take(4)}"
        _slots[i] = _slots[i].copy(type = type, label = label)
        persistSlots()
        if (activeSlotId == slotId) {
            applySlotToBle(_slots[i])
            onActiveSlotChanged?.invoke(_slots[i])
        }
    }

    fun activeSlot(): SimulatedDeviceSlot? =
        activeSlotId?.let { id -> _slots.firstOrNull { it.id == id } }

    fun markSlotCloudLinked(slotId: String, linked: Boolean) {
        val i = _slots.indexOfFirst { it.id == slotId }
        if (i < 0) return
        _slots[i] = _slots[i].copy(
            cloudLinked = linked,
            cloudProvisionPending = _slots[i].cloudBundle != null && !linked,
            cloudLastError = if (linked) null else _slots[i].cloudLastError,
        )
        persistSlots()
        if (linked) {
            syncBroadcastRotation()
        }
    }

    fun setSlotCloudError(slotId: String, message: String?) {
        val i = _slots.indexOfFirst { it.id == slotId }
        if (i < 0) return
        val before = _slots[i]
        val fields = DeviceSlotCloudStateLogic.applyCloudError(
            message = message,
            before = DeviceSlotCloudStateLogic.SlotCloudFields(
                cloudLinked = before.cloudLinked,
                cloudLastError = before.cloudLastError,
                cloudProvisionPending = before.cloudProvisionPending,
            ),
            hasCloudBundle = before.cloudBundle != null,
        )
        _slots[i] = before.copy(
            cloudLinked = fields.cloudLinked,
            cloudLastError = fields.cloudLastError,
            cloudProvisionPending = fields.cloudProvisionPending,
        )
        persistSlots()
    }

    /** 仅清除错误文案，不修改 cloudLinked（MQTT 已连云后用于去掉失败提示） */
    fun clearSlotCloudError(slotId: String) {
        setSlotCloudError(slotId, null)
    }

    fun setSlotBundle(slotId: String, bundle: DeviceProgramCloudBundle?) {
        val i = _slots.indexOfFirst { it.id == slotId }
        if (i < 0) return
        _slots[i] = _slots[i].copy(
            cloudBundle = bundle,
            cloudProvisionPending = bundle != null,
            cloudLinked = false,
            cloudLastError = null,
        )
        persistSlots()
    }

    fun clearSlotCloud(slotId: String) {
        mqttBySlot[slotId]?.disconnect()
        val i = _slots.indexOfFirst { it.id == slotId }
        if (i >= 0) {
            _slots[i] = _slots[i].copy(
                cloudBundle = null,
                cloudLinked = false,
                cloudProvisionPending = false,
                cloudLastError = null,
            )
        }
        persistSlots()
    }

    /** 启动时从本机存储恢复已配网槽位（含连云参数）。 */
    private fun restoreSlotsFromStore() {
        if (_slots.isNotEmpty()) return
        val restored = slotStore.load().mapNotNull { record ->
            val type = DeviceProgramType.fromWire(record.typeWire) ?: return@mapNotNull null
            val bundle = record.cloudBundleJson?.let { DeviceProgramCloudBundle.fromJson(it) }
            SimulatedDeviceSlot(
                id = record.slotId,
                type = type,
                label = record.label,
                cloudBundle = bundle,
                cloudLinked = record.cloudLinked,
                cloudProvisionPending = bundle != null && !record.cloudLinked,
                cloudLastError = null,
            )
        }
        if (restored.isEmpty()) return
        _slots.addAll(restored)
        activeSlotId = restored.first().id
    }

    private fun persistSlots() {
        slotStore.save(_slots)
    }

    fun startBleBroadcast(): Boolean {
        val pending = slotsNeedingDiscovery()
        if (pending.isEmpty()) {
            val current = activeSlot() ?: return false
            return startSingleSlot(current)
        }
        if (pending.size == 1) {
            rotationHeldForGatt = false
            return startSingleSlot(pending.first())
        }
        rotationHeldForGatt = false
        startRotation(pending)
        return true
    }

    fun stopBleBroadcast() {
        rotationHeldForGatt = false
        pauseRotation()
        bleServer.stop()
    }

    fun isBleAdvertising(): Boolean = bleServer.isAdvertising()

    fun isRotating(): Boolean = rotateJob != null

    /** GATT 配网期间暂停轮播，断开且仍在广播时再调用 [resumeRotationAfterGatt] */
    fun pauseRotationForGattProvisioning() {
        rotationHeldForGatt = true
        pauseRotation()
    }

    fun resumeRotationAfterGatt() {
        rotationHeldForGatt = false
        syncBroadcastRotation()
    }

    /**
     * 广播已开启时，按未连云设备数量切换「单台固定广播」或「多 slot 轮播」。
     */
    fun syncBroadcastRotation() {
        if (!bleServer.isAdvertising()) return
        if (rotationHeldForGatt) return
        val pending = slotsNeedingDiscovery()
        when {
            pending.isEmpty() -> pauseRotation()
            pending.size == 1 -> {
                pauseRotation()
                val slot = pending.first()
                if (activeSlotId != slot.id || rotateJob != null) {
                    activeSlotId = slot.id
                    applySlotToBle(slot)
                    onActiveSlotChanged?.invoke(slot)
                }
                if (!bleServer.isAdvertising()) {
                    bleServer.start()
                }
            }
            else -> startRotation(pending)
        }
    }

    fun bleServer(): BleDeviceProgramServer = bleServer

    /** 尚未连云、需要被控制端扫到的 slot */
    private fun slotsNeedingDiscovery(): List<SimulatedDeviceSlot> =
        _slots.filter { !it.cloudLinked }

    private fun startSingleSlot(slot: SimulatedDeviceSlot): Boolean {
        pauseRotation()
        activeSlotId = slot.id
        applySlotToBle(slot)
        return bleServer.start()
    }

    private fun applySlotToBle(slot: SimulatedDeviceSlot) {
        bleServer.setDeviceType(slot.type, slot.label, slot.id)
    }

    private fun startRotation(targets: List<SimulatedDeviceSlot>) {
        pauseRotation()
        rotateJob = appScope.launch {
            var index = 0
            while (isActive) {
                val slot = targets[index % targets.size]
                activeSlotId = slot.id
                applySlotToBle(slot)
                if (!bleServer.isAdvertising()) {
                    bleServer.start()
                }
                onActiveSlotChanged?.invoke(slot)
                index++
                delay(ROTATE_MS)
            }
        }
    }

    /** 控制端连上 GATT 时暂停轮播，避免配网中途切换到另一 slot */
    fun pauseRotation() {
        rotateJob?.cancel()
        rotateJob = null
    }

    companion object {
        const val ROTATE_MS = 2_500L
    }
}

data class SimulatedDeviceSlot(
    val id: String,
    val type: DeviceProgramType,
    val label: String,
    val cloudBundle: DeviceProgramCloudBundle? = null,
    val cloudLinked: Boolean = false,
    val cloudProvisionPending: Boolean = false,
    /** MQTT 连接失败时的原因（非空则界面显示「连云失败」） */
    val cloudLastError: String? = null,
)