package com.zhijia.app.ui.ble

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.zhijia.app.data.deviceprogram.BleDirectConnectionState
import com.zhijia.app.data.deviceprogram.DeviceControlCommand
import com.zhijia.app.data.deviceprogram.DeviceProgramState
import com.zhijia.app.data.deviceprogram.DeviceProgramType
import com.zhijia.app.data.deviceprogram.BleDirectRepository
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

class BleDirectControlViewModel(
    private val repo: BleDirectRepository,
    val deviceAddress: String,
    val deviceName: String,
    initialTypeWire: String? = null,
) : ViewModel() {

    var connectionPhase by mutableStateOf(BleDirectConnectionState.Phase.Idle)
        private set
    var deviceTypeWire by mutableStateOf<String?>(initialTypeWire)
        private set
    var reportedState: DeviceProgramState? by mutableStateOf(null)
        private set
    var lastEventText by mutableStateOf<String?>(null)
        private set
    var gattSetupOk by mutableStateOf(false)
        private set
    var banner by mutableStateOf<String?>(null)
        private set
    var rescanning by mutableStateOf(false)
        private set

    init {
        viewModelScope.launch {
            repo.connection.collectLatest { state ->
                connectionPhase = state.phase
                state.deviceTypeWire?.let { deviceTypeWire = it }
                reportedState = state.reportedState
                state.lastEventText?.let { lastEventText = it }
                gattSetupOk = state.gattSetupOk
                state.lastError?.let { banner = it }
                if (!state.isOnline && state.phase == BleDirectConnectionState.Phase.Disconnected && banner == null) {
                    banner = "设备已离线，可重新扫描并连接。"
                }
            }
        }
        connect()
    }

    fun resolvedType(): DeviceProgramType? = deviceTypeWire?.let { DeviceProgramType.fromWire(it) }

    fun controlsEnabled(): Boolean =
        connectionPhase == BleDirectConnectionState.Phase.Connected && gattSetupOk

    fun connect() {
        banner = null
        repo.connect(deviceAddress)
    }

    fun disconnectAndRescanList() {
        repo.disconnect()
        repo.refreshScan()
    }

    fun reconnectWithScan() {
        viewModelScope.launch {
            rescanning = true
            banner = null
            val err = repo.reconnectAfterRescan(deviceAddress)
            if (err != null) banner = err
            rescanning = false
        }
    }

    fun setPower(on: Boolean) {
        repo.send(DeviceControlCommand.SetPower(on))
    }

    fun setLocked(locked: Boolean) {
        repo.send(DeviceControlCommand.SetLocked(locked))
    }

    override fun onCleared() {
        repo.disconnect()
        repo.refreshScan()
        super.onCleared()
    }
}