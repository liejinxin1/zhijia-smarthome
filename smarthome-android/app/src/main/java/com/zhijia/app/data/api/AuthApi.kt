package com.zhijia.app.data.api

import com.zhijia.app.data.api.model.Ack
import com.zhijia.app.data.api.model.LogoutRequest
import com.zhijia.app.data.api.model.RefreshRequest
import com.zhijia.app.data.api.model.RefreshResult
import com.zhijia.app.data.api.model.SendOtpRequest
import com.zhijia.app.data.api.model.SendOtpResponse
import com.zhijia.app.data.api.model.SessionListResponse
import com.zhijia.app.data.api.model.VerifyOtpRequest
import com.zhijia.app.data.api.model.VerifyResult

/**
 * 认证合同。accessToken 传原始令牌，由实现加上 Bearer；禁止把令牌写进日志。
 * login 的发码和校验不带 accessToken。step_up_* 必须带。
 */
interface AuthApi {
    suspend fun sendOtp(body: SendOtpRequest, accessToken: String?): ApiResult<SendOtpResponse>

    suspend fun verifyOtp(body: VerifyOtpRequest, accessToken: String?): ApiResult<VerifyResult>

    suspend fun refresh(body: RefreshRequest): ApiResult<RefreshResult>

    suspend fun logout(accessToken: String, body: LogoutRequest): ApiResult<Ack>

    suspend fun listSessions(accessToken: String): ApiResult<SessionListResponse>

    suspend fun deleteSession(accessToken: String, sessionId: String): ApiResult<Ack>
}
