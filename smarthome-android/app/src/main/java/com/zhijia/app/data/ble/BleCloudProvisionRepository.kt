package com.zhijia.app.data.ble

import com.zhijia.app.data.api.ApiError
import com.zhijia.app.data.api.ApiResult
import com.zhijia.app.data.api.model.CommissionedResponse
import com.zhijia.app.data.deviceprogram.DeviceProgramCloudProvisioner
import com.zhijia.app.data.session.AuthSession

class BleCloudProvisionRepository(
    private val session: AuthSession,
    private val provisioner: () -> DeviceProgramCloudProvisioner,
) {
    suspend fun bindBleDeviceProgram(
        bleAddress: String,
        bleSlotId: String,
        deviceTypeWire: String,
        displayName: String,
    ): ApiResult<CommissionedResponse> {
        val homeId = session.currentHomeId()
            ?: return ApiResult.Err(com.zhijia.app.data.api.apiError("unauthorized", 401))
        val access = session.authorizedAccess()
            ?: return ApiResult.Err(com.zhijia.app.data.api.apiError("unauthorized", 401))
        return when (
            val result = provisioner().bindBleDeviceProgram(
                accessToken = access,
                homeId = homeId,
                bleAddress = bleAddress,
                bleSlotId = bleSlotId,
                deviceTypeWire = deviceTypeWire,
                displayName = displayName,
            )
        ) {
            is ApiResult.Err -> result
            is ApiResult.Ok -> ApiResult.Ok(result.value)
        }
    }

    fun mapProvisionError(error: ApiError, fallback: (ApiError) -> String): String {
        val directCodes = setOf(
            "lab_host_required",
            "mqtt_port_mismatch",
            "ble_provision_failed",
            "mqtt_timeout",
        )
        val msg = error.message.trim()
        if (error.code in directCodes && msg.isNotEmpty() && msg != error.code) {
            return msg
        }
        return fallback(error)
    }
}