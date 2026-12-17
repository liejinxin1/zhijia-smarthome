package com.zhijia.app.ui.home

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import com.zhijia.app.data.DeviceRepository
import com.zhijia.app.data.mock.MockDeviceRepository
import com.zhijia.app.data.model.Device

/** 演示首页：数据来自 [DeviceRepository]（默认 [MockDeviceRepository]）。 */
class HomeViewModel(
    private val deviceRepository: DeviceRepository = MockDeviceRepository(),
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
