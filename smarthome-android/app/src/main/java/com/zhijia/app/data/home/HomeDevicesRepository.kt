package com.zhijia.app.data.home

import com.zhijia.app.data.api.ApiResult
import com.zhijia.app.data.api.CommissioningApi
import com.zhijia.app.data.api.model.CloudDevice
import com.zhijia.app.data.provision.LocalPresentation
import com.zhijia.app.data.session.AuthSession

/** 家庭设备列表：云端 + 本地展示名 */
class HomeDevicesRepository(
    private val session: AuthSession,
    private val commissioning: () -> CommissioningApi,
    private val presentation: LocalPresentation,
) {
    suspend fun loadDevices(): ApiResult<List<CloudDevice>> {
        val homeId = session.currentHomeId() ?: return ApiResult.Err(
            com.zhijia.app.data.api.apiError("unauthorized", 401),
        )
        val access = session.authorizedAccess() ?: return ApiResult.Err(
            com.zhijia.app.data.api.apiError("unauthorized", 401),
        )
        return when (val result = commissioning().listDevices(access, homeId)) {
            is ApiResult.Err -> result
            is ApiResult.Ok -> ApiResult.Ok(result.value.devices)
        }
    }

    fun displayName(device: CloudDevice): String =
        presentation.name(device.id) ?: device.name ?: device.id

    fun room(device: CloudDevice): String? = presentation.room(device.id)
}