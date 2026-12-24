package com.zhijia.app.ui.ble

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.zhijia.app.data.api.ApiResult
import com.zhijia.app.data.ble.BleCloudProvisionRepository
import com.zhijia.app.ui.UserMessages
import kotlinx.coroutines.launch

class BleCloudProvisionViewModel(
    private val repository: BleCloudProvisionRepository,
    private val messages: UserMessages,
    val bleAddress: String,
    val bleSlotId: String,
    val deviceName: String,
    val typeWire: String,
) : ViewModel() {
    var phaseText by mutableStateOf("准备通过蓝牙下发连云参数…")
        private set
    var error by mutableStateOf<String?>(null)
        private set
    var boundDeviceId by mutableStateOf<String?>(null)
        private set
    var loading by mutableStateOf(true)
        private set

    init {
        startBind()
    }

    private fun startBind() {
        viewModelScope.launch {
            loading = true
            error = null
            phaseText = "正在开配网会话并向云端申请设备位…"
            when (
                val result = repository.bindBleDeviceProgram(
                    bleAddress = bleAddress,
                    bleSlotId = bleSlotId,
                    deviceTypeWire = typeWire,
                    displayName = deviceName,
                )
            ) {
                is ApiResult.Err -> {
                    error = repository.mapProvisionError(result.error, messages::of)
                    loading = false
                }
                is ApiResult.Ok -> {
                    boundDeviceId = result.value.device.id
                    phaseText = "绑定完成，可通过云端控制设备。"
                    loading = false
                }
            }
        }
    }

}