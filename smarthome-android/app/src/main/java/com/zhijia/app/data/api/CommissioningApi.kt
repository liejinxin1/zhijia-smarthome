package com.zhijia.app.data.api

import com.zhijia.app.data.api.model.Ack
import com.zhijia.app.data.api.model.ClaimRequest
import com.zhijia.app.data.api.model.CommissionedRequest
import com.zhijia.app.data.api.model.CommissionedResponse
import com.zhijia.app.data.api.model.DeviceDetail
import com.zhijia.app.data.api.model.DeviceProgramAllocateRequest
import com.zhijia.app.data.api.model.DeviceProgramAllocateResponse
import com.zhijia.app.data.api.model.DeviceListResponse
import com.zhijia.app.data.api.model.DiscoverableDeviceListResponse
import com.zhijia.app.data.api.model.OpenSessionRequest
import com.zhijia.app.data.api.model.OpenSessionResponse
import com.zhijia.app.data.api.model.ProbeResponse
import com.zhijia.app.data.api.model.SessionStatusResponse
import com.zhijia.app.data.api.model.TransferRequest
import com.zhijia.app.data.api.model.TransferResponse

/**
 * 配网云接口。请求模型里没有 Wi-Fi 密码字段。
 */
interface CommissioningApi {
    suspend fun openSession(
        accessToken: String,
        homeId: String,
        body: OpenSessionRequest,
    ): ApiResult<OpenSessionResponse>

    suspend fun getSession(
        accessToken: String,
        homeId: String,
        sessionId: String,
    ): ApiResult<SessionStatusResponse>

    suspend fun cancelSession(
        accessToken: String,
        homeId: String,
        sessionId: String,
    ): ApiResult<SessionStatusResponse>

    suspend fun allocateDeviceProgram(
        accessToken: String,
        homeId: String,
        sessionId: String,
        body: DeviceProgramAllocateRequest,
    ): ApiResult<DeviceProgramAllocateResponse>

    suspend fun reportCommissioned(
        accessToken: String,
        homeId: String,
        body: CommissionedRequest,
    ): ApiResult<CommissionedResponse>

    suspend fun listDevices(accessToken: String, homeId: String): ApiResult<DeviceListResponse>

    suspend fun listDiscoverableDevices(
        accessToken: String,
        homeId: String,
    ): ApiResult<DiscoverableDeviceListResponse>

    suspend fun getDevice(
        accessToken: String,
        homeId: String,
        deviceId: String,
    ): ApiResult<DeviceDetail>

    suspend fun probeCapabilities(
        accessToken: String,
        homeId: String,
        deviceId: String,
    ): ApiResult<ProbeResponse>

    suspend fun unbindDevice(
        accessToken: String,
        homeId: String,
        deviceId: String,
        stepUpToken: String?,
    ): ApiResult<Ack>

    suspend fun transferDevice(
        accessToken: String,
        homeId: String,
        deviceId: String,
        stepUpToken: String?,
        body: TransferRequest,
    ): ApiResult<TransferResponse>

    suspend fun claimDevice(
        accessToken: String,
        homeId: String,
        body: ClaimRequest,
    ): ApiResult<DeviceDetail>

    fun failNextProbe() {}
}
