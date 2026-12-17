package com.zhijia.app.ui.home

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeViewModelTest {
    @Test
    fun onlineDevice_updatesPower() {
        val viewModel = HomeViewModel()
        val online = viewModel.devices.first { it.online && !it.isOn }

        viewModel.onPowerChange(online.id, true)

        assertTrue(viewModel.devices.first { it.id == online.id }.isOn)
    }

    @Test
    fun offlineDevice_ignoresPowerChange() {
        val viewModel = HomeViewModel()
        val offline = viewModel.devices.first { !it.online }

        viewModel.onPowerChange(offline.id, true)

        assertFalse(viewModel.devices.first { it.id == offline.id }.isOn)
    }
}
