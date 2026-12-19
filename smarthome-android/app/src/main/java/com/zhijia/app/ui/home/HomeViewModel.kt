package com.zhijia.app.ui.home

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import com.zhijia.app.data.DeviceRepository
import com.zhijia.app.data.mock.EmptyDeviceRepository
import com.zhijia.app.data.model.Device

/** 首页本地列表示意；运行时设备列表来自云端。 */
class HomeViewModel(
    private val deviceRepository: DeviceRepository = EmptyDeviceRepository(),
) : ViewModel() {
    var devices by mutableStateOf(deviceRepository.loadDevices())
        private set

    fun onPowerChange(deviceId: String, isOn: Boolean) {
        devices = devices.map { device ->
            if (device.id == deviceId && device.online) {
                device.copy(isOn = isOn)
            } else {
                device
            }
        }
    }
}