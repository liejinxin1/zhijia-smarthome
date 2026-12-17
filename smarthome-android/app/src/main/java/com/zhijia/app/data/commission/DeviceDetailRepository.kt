package com.zhijia.app.data.commission

import com.zhijia.app.data.api.ApiResult
import com.zhijia.app.data.api.CommissioningApi
import com.zhijia.app.data.api.model.DeviceDetail
import com.zhijia.app.data.lab.DeviceMqttStateHub
import com.zhijia.app.data.session.AuthSession

class DeviceDetailRepository(
    private val session: AuthSession,
    private val commissioning: () -> CommissioningApi,
    private val mqttHub: DeviceMqttStateHub,
) {
    suspend fun loadDetail(deviceId: String): ApiResult<DeviceDetail> {
        val homeId = session.currentHomeId() ?: return ApiResult.Err(
            com.zhijia.app.data.api.apiError("unauthorized", 401),
        )
        val access = session.authorizedAccess() ?: return ApiResult.Err(
            com.zhijia.app.data.api.apiError("unauthorized", 401),
        )
        return commissioning().getDevice(access, homeId, deviceId)
    }

    suspend fun probe(deviceId: String) =
        session.authorizedAccess()?.let { access ->
            session.currentHomeId()?.let { homeId ->
                commissioning().probeCapabilities(access, homeId, deviceId)
            }
        }

    suspend fun publishCommand(deviceId: String, fields: Map<String, Any?>): Boolean {
        val homeId = session.currentHomeId() ?: return false
        return mqttHub.publishCommand(homeId, deviceId, fields)
    }

    fun liveState(deviceId: String) = mqttHub.liveState(deviceId)
}