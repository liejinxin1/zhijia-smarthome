package com.zhijia.app.data.deviceprogram

import android.content.Context
import com.zhijia.app.data.deviceprogram.ble.BleDirectGattClient
import com.zhijia.app.data.deviceprogram.ble.BleDirectScanner
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * 控制端蓝牙直连状态中枢：扫描结果、连接相位、设备回报状态。
 */
class BleDirectRepository(context: Context) {
    private val appContext = context.applicationContext
    private val scanner = BleDirectScanner(appContext)

    private val _discovered = MutableStateFlow<List<BleDirectDiscovered>>(emptyList())
    val discovered: StateFlow<List<BleDirectDiscovered>> = _discovered.asStateFlow()

    private val _scanning = MutableStateFlow(false)
    val scanning: StateFlow<Boolean> = _scanning.asStateFlow()

    private val _scanHint = MutableStateFlow<String?>(null)
    val scanHint: StateFlow<String?> = _scanHint.asStateFlow()

    private val _connection = MutableStateFlow(BleDirectConnectionState(BleDirectConnectionState.Phase.Idle))
    val connection: StateFlow<BleDirectConnectionState> = _connection.asStateFlow()

    private var activeAddress: String? = null

    private val gattClient = BleDirectGattClient(
        context = appContext,
        onConnectionChanged = { connected ->
            _connection.update {
                if (connected) {
                    it.copy(phase = BleDirectConnectionState.Phase.Connected, lastError = null, gattSetupOk = false)
                } else {
                    it.copy(
                        phase = BleDirectConnectionState.Phase.Disconnected,
                        reportedState = null,
                        deviceTypeWire = null,
                        lastEventText = null,
                        gattSetupOk = false,
                    )
                }
            }
        },
        onDeviceType = { wire ->
            _connection.update { it.copy(deviceTypeWire = wire) }
        },
        onState = { state ->
            _connection.update { it.copy(reportedState = state) }
        },
        onEvent = { event ->
            _connection.update { it.copy(lastEventText = eventDisplayText(event)) }
        },
        onSetupFinished = { ok ->
            _connection.update { it.copy(gattSetupOk = ok) }
        },
        onError = { message ->
            _connection.update { it.copy(lastError = message) }
        },
    )

    fun refreshScan() {
        stopScan()
        val ok = scanner.startScan()
        _scanning.value = ok
        _scanHint.value = if (ok) null else scanner.lastError
        if (ok) {
            _discovered.value = scanner.currentResults()
        }
    }

    fun pollScanResults() {
        // 配网监视地址时也需要读到扫描器最新缓存（过期条目会在 currentResults 里剔除）
        _discovered.value = scanner.currentResults()
    }

    /**
     * 蓝牙连云配网前保持扫描并刷新地址（不清空已见列表，便于按 slotId 取最新 MAC）。
     */
    fun beginProvisionScan() {
        if (!_scanning.value) {
            val ok = scanner.startScan(clearSeen = false)
            _scanning.value = ok
            if (!ok) {
                _scanHint.value = scanner.lastError
            }
        }
        _discovered.value = scanner.currentResults()
    }

    /**
     * 配网连接用：模拟设备按 slotId 取最近一次扫描地址；无 slot 则尽量匹配原地址。
     */
    fun resolveProvisionAddress(slotId: String, fallbackAddress: String): String {
        return resolveProvisionAddressHint(slotId, fallbackAddress).address
    }

    fun resolveProvisionAddressHint(
        slotId: String,
        fallbackAddress: String,
    ): BleProvisionAddressLogic.ResolveResult {
        return BleProvisionAddressLogic.resolve(slotId, fallbackAddress, scanner.currentResults())
    }

    fun shouldAbortProvisionConnect(slotId: String, connectedAddress: String): Boolean {
        return BleProvisionAddressLogic.shouldAbortForNewerAddress(
            slotId,
            connectedAddress,
            scanner.currentResults(),
        )
    }

    fun stopScan() {
        scanner.stopScan()
        _scanning.value = false
        _discovered.value = scanner.currentResults()
        if (_scanHint.value == null) {
            _scanHint.value = scanner.lastError
        }
    }

    fun connect(address: String) {
        activeAddress = address
        val hintType = _discovered.value.find { it.address == address }?.deviceType?.wire
        _connection.value = BleDirectConnectionState(
            phase = BleDirectConnectionState.Phase.Connecting,
            deviceTypeWire = hintType,
        )
        stopScan()
        gattClient.connect(address)
    }

    fun disconnect(notifyGatt: Boolean = true) {
        gattClient.disconnect(notifyDisconnected = notifyGatt)
        activeAddress = null
        if (notifyGatt) {
            _connection.value = BleDirectConnectionState(BleDirectConnectionState.Phase.Disconnected)
        }
    }

    /**
     * 断开后重新扫描再连接同一地址（用于控制页「重新扫描并连接」）。
     * @return 失败原因；null 表示已发起连接
     */
    suspend fun reconnectAfterRescan(address: String): String? {
        gattClient.disconnect(notifyDisconnected = false)
        activeAddress = null
        _connection.update {
            it.copy(
                phase = BleDirectConnectionState.Phase.Connecting,
                reportedState = null,
                lastEventText = null,
                gattSetupOk = false,
                lastError = null,
            )
        }
        refreshScan()
        repeat(24) {
            pollScanResults()
            if (_discovered.value.any { it.address.equals(address, ignoreCase = true) }) {
                connect(address)
                return null
            }
            delay(300)
        }
        stopScan()
        val reason = "重新扫描未找到该设备，请确认设备仍在广播。"
        _connection.update {
            it.copy(phase = BleDirectConnectionState.Phase.Disconnected, lastError = reason)
        }
        return reason
    }

    fun send(command: DeviceControlCommand) {
        gattClient.send(command)
    }

    fun activeDeviceAddress(): String? = activeAddress

    private fun eventDisplayText(event: DeviceProgramEvent): String =
        when (event) {
            is DeviceProgramEvent.MotionLinger -> event.message
            is DeviceProgramEvent.LampFault -> event.message
            is DeviceProgramEvent.DoorUnlocked -> event.message
            is DeviceProgramEvent.FanStall -> event.message
            is DeviceProgramEvent.FilterReminder -> event.message
        }
}