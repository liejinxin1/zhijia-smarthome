package com.zhijia.app.ui.home

import com.zhijia.app.data.DeviceRepository
import com.zhijia.app.data.model.Device
import com.zhijia.app.data.model.DeviceKind
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeViewModelTest {
    private val sampleRepository = DeviceRepository {
      listOf(
          Device("light-dining", "餐厅筒灯", "餐厅", DeviceKind.Light, online = true, isOn = false),
          Device("sensor-entry", "玄关传感器", "玄关", DeviceKind.Sensor, online = false, isOn = false),
      )
  }

    @Test
    fun onlineDevice_updatesPower() {
        val viewModel = HomeViewModel(sampleRepository)
        val online = viewModel.devices.first { it.online && !it.isOn }

        viewModel.onPowerChange(online.id, true)

        assertTrue(viewModel.devices.first { it.id == online.id }.isOn)
    }

    @Test
    fun offlineDevice_ignoresPowerChange() {
        val viewModel = HomeViewModel(sampleRepository)
        val offline = viewModel.devices.first { !it.online }

        viewModel.onPowerChange(offline.id, true)

        assertFalse(viewModel.devices.first { it.id == offline.id }.isOn)
    }
}

private fun DeviceRepository(block: () -> List<Device>): DeviceRepository =
    object : DeviceRepository {
        override fun loadDevices(): List<Device> = block()
    }