package com.zhijia.app.data.api.remote

import android.util.Log
import com.google.gson.Gson
import com.google.gson.GsonBuilder
import com.google.gson.annotations.SerializedName
import com.zhijia.app.data.api.ApiError
import com.zhijia.app.data.api.ApiResult
import com.zhijia.app.data.api.AuthApi
import com.zhijia.app.data.api.CommissioningApi
import com.zhijia.app.data.api.HomeApi
import com.zhijia.app.data.api.model.Ack
import com.zhijia.app.data.api.model.CancelSessionRequest
import com.zhijia.app.data.api.model.ClaimRequest
import com.zhijia.app.data.api.model.CommissionedRequest
import com.zhijia.app.data.api.model.CommissionedResponse
import com.zhijia.app.data.api.model.CreateHomeRequest
import com.zhijia.app.data.api.model.DeviceDetail
import com.zhijia.app.data.api.model.DeviceListResponse
import com.zhijia.app.data.api.model.DiscoverableDeviceListResponse
import com.zhijia.app.data.api.model.OpenSessionRequest
import com.zhijia.app.data.api.model.OpenSessionResponse
import com.zhijia.app.data.api.model.ProbeCapabilitiesRequest
import com.zhijia.app.data.api.model.ProbeResponse
import com.zhijia.app.data.api.model.SessionStatusResponse
import com.zhijia.app.data.api.model.TransferRequest
import com.zhijia.app.data.api.model.TransferResponse
import com.zhijia.app.data.api.model.HomeDetail
import com.zhijia.app.data.api.model.HomeListResponse
import com.zhijia.app.data.api.model.HomeSummary
import com.zhijia.app.data.api.model.LogoutRequest
import com.zhijia.app.data.api.model.RefreshRequest
import com.zhijia.app.data.api.model.RefreshResult
import com.zhijia.app.data.api.model.SendOtpRequest
import com.zhijia.app.data.api.model.SendOtpResponse
import com.zhijia.app.data.api.model.SessionListResponse
import com.zhijia.app.data.api.model.UserProfile
import com.zhijia.app.data.api.model.VerifyOtpRequest
import com.zhijia.app.data.api.model.VerifyResult
import com.zhijia.app.data.session.UnauthorizedNotifier
import com.zhijia.app.data.session.isSessionUnauthorized
import java.io.IOException
import java.util.concurrent.TimeUnit
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.Response
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.POST
import retrofit2.http.Query

/**
 * Retrofit 真接口。只记录方法、路径和状态码，不记录头和正文，避免令牌进日志。
 * 由 [com.zhijia.app.di.AppGraph] 在 **App 接实验室（Wave1）** 模式下选用（baseUrl 来自 [com.zhijia.app.data.lab.DebugBackendPreferences]）。
 *
 * 路径里不再放 home_id、session_id、device_id：
 * POST 把编号放进 JSON Body；GET 和 DELETE 把编号放进查询参数。
 *
 * 以 `devices:` 开头的相对路径必须加 `./` 前缀，否则 OkHttp 会把 `devices` 当成协议名，解析失败。
 */
class RemoteZhijiaApi(
    baseUrl: String,
    private val unauthorizedNotifier: UnauthorizedNotifier? = null,
) : AuthApi, HomeApi, CommissioningApi {
    val normalizedBaseUrl: String = if (baseUrl.endsWith("/")) baseUrl else "$baseUrl/"
    private val service: ZhijiaService

    init {
        val client = OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .addInterceptor(ApiEnvelopeUnwrapInterceptor())
            .addInterceptor(ApiTraceInterceptor())
            .build()
        service = Retrofit.Builder()
            .baseUrl(normalizedBaseUrl)
            .client(client)
            .addConverterFactory(GsonConverterFactory.create(ZhijiaJson.gson))
            .build()
            .create(ZhijiaService::class.java)
    }

    override suspend fun sendOtp(body: SendOtpRequest, accessToken: String?): ApiResult<SendOtpResponse> =
        call { service.sendOtp(bearer(accessToken), body) }

    override suspend fun verifyOtp(body: VerifyOtpRequest, accessToken: String?): ApiResult<VerifyResult> {
        val wire = call { service.verifyOtp(bearer(accessToken), body) }
        return when (wire) {
            is ApiResult.Err -> wire
            is ApiResult.Ok -> wire.value.toResult()
        }
    }

    override suspend fun refresh(body: RefreshRequest): ApiResult<RefreshResult> =
        call { service.refresh(body) }

    override suspend fun logout(accessToken: String, body: LogoutRequest): ApiResult<Ack> =
        callAck { service.logout(bearer(accessToken).orEmpty(), body) }

    override suspend fun listSessions(accessToken: String): ApiResult<SessionListResponse> =
        call { service.sessions(bearer(accessToken).orEmpty()) }

    override suspend fun deleteSession(accessToken: String, sessionId: String): ApiResult<Ack> =
        // DELETE：会话编号放查询参数 session_id
        callAck { service.deleteSession(bearer(accessToken).orEmpty(), sessionId) }

    override suspend fun listHomes(accessToken: String): ApiResult<HomeListResponse> =
        call { service.homes(bearer(accessToken).orEmpty()) }

    override suspend fun createHome(accessToken: String, body: CreateHomeRequest): ApiResult<HomeSummary> =
        call { service.createHome(bearer(accessToken).orEmpty(), body) }

    override suspend fun getHome(accessToken: String, homeId: String): ApiResult<HomeDetail> =
        // GET：家庭编号放查询参数 home_id
        call { service.home(bearer(accessToken).orEmpty(), homeId) }

    override suspend fun deleteHome(
        accessToken: String,
        homeId: String,
        stepUpToken: String?,
    ): ApiResult<Ack> = callAck {
        // DELETE：家庭编号放查询参数，二次验证令牌仍走原来的请求头
        service.deleteHome(bearer(accessToken).orEmpty(), stepUpToken, homeId)
    }

    override suspend fun openSession(accessToken: String, homeId: String, body: OpenSessionRequest) =
        // POST：home_id 写入 Body，原来的 channel 等字段保留
        call { service.openSession(bearer(accessToken).orEmpty(), body.copy(homeId = homeId)) }

    override suspend fun getSession(accessToken: String, homeId: String, sessionId: String) =
        call { service.commissionSession(bearer(accessToken).orEmpty(), homeId, sessionId) }

    override suspend fun cancelSession(accessToken: String, homeId: String, sessionId: String) =
        call {
            service.cancelSession(
                bearer(accessToken).orEmpty(),
                CancelSessionRequest(homeId = homeId, sessionId = sessionId),
            )
        }

    override suspend fun allocateDeviceProgram(
        accessToken: String,
        homeId: String,
        sessionId: String,
        body: com.zhijia.app.data.api.model.DeviceProgramAllocateRequest,
    ) = call {
        service.allocateDeviceProgram(
            bearer(accessToken).orEmpty(),
            body.copy(homeId = homeId, sessionId = sessionId),
        )
    }

    override suspend fun reportCommissioned(accessToken: String, homeId: String, body: CommissionedRequest) =
        call { service.reportCommissioned(bearer(accessToken).orEmpty(), body.copy(homeId = homeId)) }

    override suspend fun listDevices(accessToken: String, homeId: String) =
        call { service.devices(bearer(accessToken).orEmpty(), homeId) }

    override suspend fun listDiscoverableDevices(accessToken: String, homeId: String) =
        call { service.discoverableDevices(bearer(accessToken).orEmpty(), homeId) }

    override suspend fun getDevice(accessToken: String, homeId: String, deviceId: String) =
        call { service.device(bearer(accessToken).orEmpty(), homeId, deviceId) }

    override suspend fun probeCapabilities(accessToken: String, homeId: String, deviceId: String) =
        call {
            service.probe(
                bearer(accessToken).orEmpty(),
                ProbeCapabilitiesRequest(homeId = homeId, deviceId = deviceId),
            )
        }

    override suspend fun unbindDevice(accessToken: String, homeId: String, deviceId: String, stepUpToken: String?) =
        callAck { service.unbindDevice(bearer(accessToken).orEmpty(), stepUpToken, homeId, deviceId) }

    override suspend fun transferDevice(
        accessToken: String,
        homeId: String,
        deviceId: String,
        stepUpToken: String?,
        body: TransferRequest,
    ) = call {
        service.transfer(
            bearer(accessToken).orEmpty(),
            stepUpToken,
            body.copy(homeId = homeId, deviceId = deviceId),
        )
    }

    override suspend fun claimDevice(accessToken: String, homeId: String, body: ClaimRequest) =
        call { service.claim(bearer(accessToken).orEmpty(), body.copy(homeId = homeId)) }

    private fun bearer(accessToken: String?): String? =
        accessToken?.takeIf { it.isNotBlank() }?.let { "Bearer $it" }

    private suspend fun <T> call(block: suspend () -> retrofit2.Response<T>): ApiResult<T> {
        return try {
            val response = block()
            val body = response.body()
            if (response.isSuccessful && body != null) {
                ApiResult.Ok(body)
            } else if (response.isSuccessful) {
                ApiResult.Err(ApiError("internal", "响应是空的", response.code()))
            } else {
                val err = parseError(response)
                notifyIfUnauthorized(err)
                ApiResult.Err(err)
            }
        } catch (_: IOException) {
            ApiResult.Err(ApiError("network", "网络不可用", 0))
        } catch (error: Exception) {
            Log.e("ZhijiaApi", "call failed: ${error.javaClass.simpleName}")
            ApiResult.Err(ApiError("internal", "服务暂时不可用", 500))
        }
    }

    private suspend fun callAck(block: suspend () -> retrofit2.Response<Ack>): ApiResult<Ack> {
        return try {
            val response = block()
            when {
                response.isSuccessful -> ApiResult.Ok(response.body() ?: Ack())
                else -> {
                    val err = parseError(response)
                    notifyIfUnauthorized(err)
                    ApiResult.Err(err)
                }
            }
        } catch (_: IOException) {
            ApiResult.Err(ApiError("network", "网络不可用", 0))
        } catch (error: Exception) {
            Log.e("ZhijiaApi", "call failed: ${error.javaClass.simpleName}")
            ApiResult.Err(ApiError("internal", "服务暂时不可用", 500))
        }
    }

    private fun notifyIfUnauthorized(error: ApiError) {
        if (error.isSessionUnauthorized()) {
            unauthorizedNotifier?.onUnauthorized()
        }
    }

    private fun parseError(response: retrofit2.Response<*>): ApiError {
        val raw = response.errorBody()?.string().orEmpty()
        val parsed = runCatching { ZhijiaJson.gson.fromJson(raw, ErrorEnvelope::class.java) }.getOrNull()?.error
        val numericEnvelope = runCatching { ZhijiaJson.gson.fromJson(raw, NumericErrorEnvelope::class.java) }.getOrNull()
        if (numericEnvelope != null && numericEnvelope.code != null && numericEnvelope.code != 0) {
            return ApiError(
                code = numericEnvelope.code.toString(),
                message = numericEnvelope.message ?: "服务暂时不可用",
                httpStatus = response.code(),
            )
        }
        return ApiError(
            code = parsed?.code ?: "internal",
            message = parsed?.message ?: "服务暂时不可用",
            httpStatus = response.code(),
            details = parsed?.details.orEmpty(),
        )
    }
}

internal object ZhijiaJson {
    val gson: Gson = GsonBuilder().create()
}

internal data class VerifyWire(
    @SerializedName("user") val user: UserProfile? = null,
    @SerializedName("access_token") val accessToken: String? = null,
    @SerializedName("access_expires_in") val accessExpiresIn: Long? = null,
    @SerializedName("refresh_token") val refreshToken: String? = null,
    @SerializedName("refresh_expires_in") val refreshExpiresIn: Long? = null,
    @SerializedName("session_id") val sessionId: String? = null,
    @SerializedName("is_new_user") val newUser: Boolean? = null,
    @SerializedName("step_up_token") val stepUpToken: String? = null,
    @SerializedName("expires_in") val expiresIn: Long? = null,
    @SerializedName("purpose") val purpose: String? = null,
) {
    fun toResult(): ApiResult<VerifyResult> {
        val stepUp = stepUpToken
        if (!stepUp.isNullOrBlank()) {
            return ApiResult.Ok(
                VerifyResult.StepUp(
                    stepUpToken = stepUp,
                    expiresIn = expiresIn ?: 0L,
                    purpose = purpose.orEmpty(),
                ),
            )
        }
        val access = accessToken
        val refresh = refreshToken
        val user = user
        val session = sessionId
        if (access.isNullOrBlank() || refresh.isNullOrBlank() || user == null || session.isNullOrBlank()) {
            return ApiResult.Err(ApiError("internal", "登录响应缺少令牌", 500))
        }
        return ApiResult.Ok(
            VerifyResult.Login(
                user = user,
                accessToken = access,
                accessExpiresIn = accessExpiresIn ?: 0L,
                refreshToken = refresh,
                refreshExpiresIn = refreshExpiresIn ?: 0L,
                sessionId = session,
                isNewUser = newUser == true,
            ),
        )
    }
}

private data class ErrorEnvelope(
    @SerializedName("error") val error: ErrorBody? = null,
)

private data class ErrorBody(
    @SerializedName("code") val code: String? = null,
    @SerializedName("message") val message: String? = null,
    @SerializedName("details") val details: Map<String, Any?>? = null,
)

private data class NumericErrorEnvelope(
    @SerializedName("code") val code: Int? = null,
    @SerializedName("message") val message: String? = null,
)

private interface ZhijiaService {
    @POST("auth/otp/send")
    suspend fun sendOtp(
        @Header("Authorization") authorization: String?,
        @Body body: SendOtpRequest,
    ): retrofit2.Response<SendOtpResponse>

    @POST("auth/otp/verify")
    suspend fun verifyOtp(
        @Header("Authorization") authorization: String?,
        @Body body: VerifyOtpRequest,
    ): retrofit2.Response<VerifyWire>

    @POST("auth/token/refresh")
    suspend fun refresh(@Body body: RefreshRequest): retrofit2.Response<RefreshResult>

    @POST("auth/logout")
    suspend fun logout(
        @Header("Authorization") authorization: String,
        @Body body: LogoutRequest,
    ): retrofit2.Response<Ack>

    @GET("auth/sessions")
    suspend fun sessions(
        @Header("Authorization") authorization: String,
    ): retrofit2.Response<SessionListResponse>

    @DELETE("auth/sessions")
    suspend fun deleteSession(
        @Header("Authorization") authorization: String,
        @Query("session_id") sessionId: String,
    ): retrofit2.Response<Ack>

    @GET("homes")
    suspend fun homes(
        @Header("Authorization") authorization: String,
    ): retrofit2.Response<HomeListResponse>

    @POST("homes")
    suspend fun createHome(
        @Header("Authorization") authorization: String,
        @Body body: CreateHomeRequest,
    ): retrofit2.Response<HomeSummary>

    @GET("homes/detail")
    suspend fun home(
        @Header("Authorization") authorization: String,
        @Query("home_id") homeId: String,
    ): retrofit2.Response<HomeDetail>

    @DELETE("homes")
    suspend fun deleteHome(
        @Header("Authorization") authorization: String,
        @Header("X-Step-Up-Token") stepUpToken: String?,
        @Query("home_id") homeId: String,
    ): retrofit2.Response<Ack>

    @POST("commissioning/sessions")
    suspend fun openSession(
        @Header("Authorization") authorization: String,
        @Body body: OpenSessionRequest,
    ): retrofit2.Response<OpenSessionResponse>

    @GET("commissioning/sessions/detail")
    suspend fun commissionSession(
        @Header("Authorization") authorization: String,
        @Query("home_id") homeId: String,
        @Query("session_id") sessionId: String,
    ): retrofit2.Response<SessionStatusResponse>

    @POST("commissioning/sessions/cancel")
    suspend fun cancelSession(
        @Header("Authorization") authorization: String,
        @Body body: CancelSessionRequest,
    ): retrofit2.Response<SessionStatusResponse>

    @POST("commissioning/sessions/device-program:allocate")
    suspend fun allocateDeviceProgram(
        @Header("Authorization") authorization: String,
        @Body body: com.zhijia.app.data.api.model.DeviceProgramAllocateRequest,
    ): retrofit2.Response<com.zhijia.app.data.api.model.DeviceProgramAllocateResponse>

    @POST("./devices:commissioned")
    suspend fun reportCommissioned(
        @Header("Authorization") authorization: String,
        @Body body: CommissionedRequest,
    ): retrofit2.Response<CommissionedResponse>

    @GET("devices")
    suspend fun devices(
        @Header("Authorization") authorization: String,
        @Query("home_id") homeId: String,
    ): retrofit2.Response<DeviceListResponse>

    @GET("./devices:discoverable")
    suspend fun discoverableDevices(
        @Header("Authorization") authorization: String,
        @Query("home_id") homeId: String,
    ): retrofit2.Response<DiscoverableDeviceListResponse>

    @GET("devices/detail")
    suspend fun device(
        @Header("Authorization") authorization: String,
        @Query("home_id") homeId: String,
        @Query("device_id") deviceId: String,
    ): retrofit2.Response<DeviceDetail>

    @POST("devices/capabilities:probe")
    suspend fun probe(
        @Header("Authorization") authorization: String,
        @Body body: ProbeCapabilitiesRequest,
    ): retrofit2.Response<ProbeResponse>

    @DELETE("devices")
    suspend fun unbindDevice(
        @Header("Authorization") authorization: String,
        @Header("X-Step-Up-Token") stepUpToken: String?,
        @Query("home_id") homeId: String,
        @Query("device_id") deviceId: String,
    ): retrofit2.Response<Ack>

    @POST("devices/transfer")
    suspend fun transfer(
        @Header("Authorization") authorization: String,
        @Header("X-Step-Up-Token") stepUpToken: String?,
        @Body body: TransferRequest,
    ): retrofit2.Response<TransferResponse>

    @POST("./devices:claim")
    suspend fun claim(
        @Header("Authorization") authorization: String,
        @Body body: ClaimRequest,
    ): retrofit2.Response<DeviceDetail>
}

private class ApiTraceInterceptor : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()
        val response = chain.proceed(request)
        Log.i(TAG, "${request.method()} ${request.url().encodedPath()} -> ${response.code()}")
        return response
    }

    private companion object {
        const val TAG = "ZhijiaApi"
    }
}
