package com.zhijia.app.data.auth

import com.zhijia.app.data.api.ApiResult
import com.zhijia.app.data.api.model.SendOtpRequest
import com.zhijia.app.data.api.model.SendOtpResponse
import com.zhijia.app.data.api.model.VerifyOtpRequest
import com.zhijia.app.data.api.model.VerifyResult
import com.zhijia.app.data.session.AuthSession

/** 登录 OTP：仅封装 [AuthSession] 网络调用，验证码流程由 ViewModel 编排。 */
class AuthRepository(private val session: AuthSession) {
    fun deviceId(): String = session.deviceId()
    fun deviceName(): String = session.deviceName()

    suspend fun sendOtp(request: SendOtpRequest): ApiResult<SendOtpResponse> =
        session.sendForPurpose(request)

    suspend fun verifyOtp(request: VerifyOtpRequest): ApiResult<VerifyResult> =
        session.verifyForPurpose(request)

    suspend fun completeLogin(result: VerifyResult.Login): ApiResult<Unit> =
        session.completeLogin(result)
}