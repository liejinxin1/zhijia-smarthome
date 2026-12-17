package com.zhijia.app.data.stepup

import com.zhijia.app.data.api.ApiResult
import com.zhijia.app.data.api.CommissioningApi
import com.zhijia.app.data.api.model.TransferRequest
import com.zhijia.app.data.provision.LocalPresentation
import com.zhijia.app.data.session.AuthSession
import com.zhijia.app.data.storage.PreferencesDeviceCacheStore

class StepUpRepository(
    private val session: AuthSession,
    private val commissioning: () -> CommissioningApi,
    private val presentation: LocalPresentation?,
    private val deviceCache: PreferencesDeviceCacheStore?,
) {
    suspend fun deleteHome(stepUpToken: String): ApiResult<com.zhijia.app.data.api.model.Ack> {
        val homeId = session.currentHomeId()
        return when (val deleted = session.deleteCurrentHome(stepUpToken)) {
            is ApiResult.Ok -> {
                if (homeId != null) {
                    presentation?.clearHome(homeId)
                    deviceCache?.clear(homeId)
                }
                deleted
            }
            is ApiResult.Err -> deleted
        }
    }

    suspend fun unbindDevice(deviceId: String, stepUpToken: String): ApiResult<com.zhijia.app.data.api.model.Ack> {
        val homeId = session.currentHomeId() ?: return ApiResult.Err(
            com.zhijia.app.data.api.apiError("unauthorized", 401),
        )
        val access = session.authorizedAccess() ?: return ApiResult.Err(
            com.zhijia.app.data.api.apiError("unauthorized", 401),
        )
        return commissioning().unbindDevice(access, homeId, deviceId, stepUpToken)
    }

    fun afterUnbind(deviceId: String) {
        val homeId = session.currentHomeId() ?: return
        presentation?.remove(deviceId, homeId)
        deviceCache?.removeDevice(homeId, deviceId)
    }

    suspend fun transferDevice(
        deviceId: String,
        stepUpToken: String,
        body: TransferRequest,
    ): ApiResult<com.zhijia.app.data.api.model.TransferResponse> {
        val homeId = session.currentHomeId() ?: return ApiResult.Err(
            com.zhijia.app.data.api.apiError("unauthorized", 401),
        )
        val access = session.authorizedAccess() ?: return ApiResult.Err(
            com.zhijia.app.data.api.apiError("unauthorized", 401),
        )
        return commissioning().transferDevice(access, homeId, deviceId, stepUpToken, body)
    }
}