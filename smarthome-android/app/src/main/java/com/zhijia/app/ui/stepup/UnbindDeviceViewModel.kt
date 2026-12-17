package com.zhijia.app.ui.stepup

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.zhijia.app.data.api.ApiResult
import com.zhijia.app.data.api.CommissioningApi
import com.zhijia.app.data.api.model.CloudDevice
import com.zhijia.app.data.provision.LocalPresentation
import com.zhijia.app.data.session.AuthSession
import com.zhijia.app.ui.UserMessages
import kotlinx.coroutines.launch

/** 账号与安全 → 解绑设备：拉取当前家庭真实设备列表（MVVM）。 */
class UnbindDeviceViewModel(
    private val session: AuthSession,
    private val commissioning: () -> CommissioningApi,
    private val presentation: LocalPresentation,
    private val messages: UserMessages,
) : ViewModel() {
    var devices by mutableStateOf<List<CloudDevice>>(emptyList())
        private set
    var loading by mutableStateOf(true)
        private set
    var error by mutableStateOf<String?>(null)
        private set

    init {
        refresh()
    }

    fun refresh() {
        viewModelScope.launch {
            loading = true
            error = null
            val homeId = session.currentHomeId()
            val access = session.authorizedAccess()
            if (homeId == null || access == null) {
                error = messages.of(com.zhijia.app.data.api.apiError("unauthorized", 401))
                loading = false
                return@launch
            }
            when (val result = commissioning().listDevices(access, homeId)) {
                is ApiResult.Err -> error = messages.of(result.error)
                is ApiResult.Ok -> {
                    devices = result.value.devices
                    if (devices.isEmpty()) {
                        error = "当前家庭没有已绑定设备。"
                    }
                }
            }
            loading = false
        }
    }

    fun displayName(device: CloudDevice): String =
        presentation.name(device.id) ?: device.name ?: device.id
}