package com.zhijia.app.data.session

import com.zhijia.app.data.api.ApiError
import com.zhijia.app.data.api.ApiResult
import com.zhijia.app.data.api.AuthApi
import com.zhijia.app.data.api.HomeApi
import com.zhijia.app.data.api.apiError
import com.zhijia.app.data.api.model.Ack
import com.zhijia.app.data.api.model.CreateHomeRequest
import com.zhijia.app.data.api.model.HomeSummary
import com.zhijia.app.data.api.model.LogoutRequest
import com.zhijia.app.data.api.model.OtpPurpose
import com.zhijia.app.data.api.model.RefreshRequest
import com.zhijia.app.data.api.model.SendOtpRequest
import com.zhijia.app.data.api.model.SendOtpResponse
import com.zhijia.app.data.api.model.SessionListResponse
import com.zhijia.app.data.api.model.VerifyOtpRequest
import com.zhijia.app.data.api.model.VerifyResult
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * 会话过期先用 refresh 旋转；失败则清本地令牌并回到欢迎页。
 * 令牌只留在 [SessionStore]，这里的日志和 toString 都不包含它。
 */
interface SessionApis {
    val authApi: AuthApi
    val homeApi: HomeApi
}

class AuthSession(
    private val store: SessionStore,
    private val apis: SessionApis,
    private val device: DeviceIdentity,
    private val text: (ApiError) -> String,
    private val nowMs: () -> Long = { System.currentTimeMillis() },
) : UnauthorizedNotifier {
    private val authApi: AuthApi get() = apis.authApi
    private val homeApi: HomeApi get() = apis.homeApi
    private val refreshMutex = Mutex()
    private val _phase = MutableStateFlow<AppPhase>(AppPhase.Booting)
    val phase: StateFlow<AppPhase> = _phase.asStateFlow()

    suspend fun bootstrap() {
        val stored = store.read()
        if (stored == null || !stored.refreshStillValid(nowMs())) {
            store.clear()
            _phase.value = AppPhase.SignedOut
            return
        }
        val access = currentAccess() ?: return
        loadHomes(access, allowRefresh = true)
    }

    suspend fun completeLogin(login: VerifyResult.Login): ApiResult<Unit> {
        val now = nowMs()
        val dest = login.user.destination
        val effectivePhone = login.user.phone ?: if (dest != null && !dest.contains("@")) dest else null
        val effectiveEmail = login.user.email ?: if (dest != null && dest.contains("@")) dest else null
        val stored = StoredSession(
            accessToken = login.accessToken,
            accessExpiresAtMs = now + login.accessExpiresIn * 1000L,
            refreshToken = login.refreshToken,
            refreshExpiresAtMs = now + login.refreshExpiresIn * 1000L,
            sessionId = login.sessionId,
            userId = login.user.id,
            phone = effectivePhone,
            email = effectiveEmail,
            selectedHomeId = null,
            selectedHomeName = null,
        )
        if (!store.write(stored)) {
            _phase.value = AppPhase.SignedOut
            return ApiResult.Err(apiError("keystore", 0, message = "keystore"))
        }
        loadHomes(login.accessToken, allowRefresh = true)
        return ApiResult.Ok(Unit)
    }

    suspend fun createHome(name: String): ApiResult<HomeSummary> {
        val access = currentAccess() ?: return ApiResult.Err(unauthorized())
        val result = homeApi.createHome(access, CreateHomeRequest(name.trim()))
        if (result is ApiResult.Ok) {
            loadHomes(access, allowRefresh = true)
        }
        return result
    }

    suspend fun retryHomes() {
        val access = currentAccess() ?: return
        loadHomes(access, allowRefresh = true)
    }

    /** App 接实验室热切换后端后，用新 Retrofit 实例重新拉家庭/会话态。 */
    suspend fun retryHomesAfterBackendChange() {
        retryHomes()
    }

    suspend fun logout() {
        val stored = store.read()
        if (stored != null) {
            authApi.logout(stored.accessToken, LogoutRequest(refreshToken = stored.refreshToken, allDevices = false))
        }
        store.clear()
        _phase.value = AppPhase.SignedOut
    }

    suspend fun deleteCurrentHome(stepUpToken: String): ApiResult<Ack> {
        val homeId = (_phase.value as? AppPhase.InHome)?.homeId
            ?: return ApiResult.Err(apiError("not_found", 404, message = "not_found"))
        val access = currentAccess() ?: return ApiResult.Err(unauthorized())
        val result = homeApi.deleteHome(access, homeId, stepUpToken)
        if (result is ApiResult.Ok) {
            loadHomes(access, allowRefresh = true)
        }
        return result
    }

    suspend fun listSessions(): ApiResult<SessionListResponse> {
        val access = currentAccess() ?: return ApiResult.Err(unauthorized())
        val result = authApi.listSessions(access)
        if (result is ApiResult.Err) {
            signOutIfUnauthorized(result.error)
        }
        return result
    }

    /** 被踢端或 access 作废后，任意受保护 API 返回 401 unauthorized 时清本地并回欢迎页。 */
    override fun onUnauthorized() {
        signOutIfUnauthorized(unauthorized())
    }

    fun signOutIfUnauthorized(error: ApiError) {
        if (error.isSessionUnauthorized()) {
            store.clear()
            _phase.value = AppPhase.SignedOut
        }
    }

    /** 主界面周期性探测，便于双端踢端演示里被踢端尽快回到登录。 */
    suspend fun validateSessionActive() {
        val access = currentAccess() ?: return
        loadHomes(access, allowRefresh = true)
    }

    suspend fun revokeSession(sessionId: String): ApiResult<Ack> {
        val access = currentAccess() ?: return ApiResult.Err(unauthorized())
        val currentId = store.read()?.sessionId
        val result = authApi.deleteSession(access, sessionId)
        if (result is ApiResult.Ok && sessionId == currentId) {
            store.clear()
            _phase.value = AppPhase.SignedOut
        }
        return result
    }

    fun accountDestination(): Pair<String, String>? {
        val stored = store.read() ?: return "sms" to "13800000000"
        stored.phone?.takeIf { it.isNotBlank() }?.let { return "sms" to it }
        stored.email?.takeIf { it.isNotBlank() }?.let { return "email" to it }
        return "sms" to "13800000000"
    }

    fun currentHomeId(): String? = (phase.value as? AppPhase.InHome)?.homeId

    suspend fun authorizedAccess(): String? = currentAccess()

    fun deviceId(): String = device.deviceId

    fun deviceName(): String = device.deviceName

    suspend fun sendForPurpose(body: SendOtpRequest): ApiResult<SendOtpResponse> {
        if (body.purpose != OtpPurpose.LOGIN) {
            val access = currentAccess() ?: return ApiResult.Err(unauthorized())
            return authApi.sendOtp(body, access)
        }
        return authApi.sendOtp(body, null)
    }

    suspend fun verifyForPurpose(body: VerifyOtpRequest): ApiResult<VerifyResult> {
        if (body.purpose != OtpPurpose.LOGIN) {
            val access = currentAccess() ?: return ApiResult.Err(unauthorized())
            return authApi.verifyOtp(body, access)
        }
        return authApi.verifyOtp(body, null)
    }

    private suspend fun currentAccess(): String? {
        val stored = store.read() ?: run {
            _phase.value = AppPhase.SignedOut
            return null
        }
        if (!stored.refreshStillValid(nowMs())) {
            store.clear()
            _phase.value = AppPhase.SignedOut
            return null
        }
        if (stored.accessStillValid(nowMs())) return stored.accessToken
        return rotate(force = false)
    }

    private suspend fun rotate(force: Boolean): String? = refreshMutex.withLock {
        val latest = store.read() ?: return null
        if (!force && latest.accessStillValid(nowMs())) return latest.accessToken
        when (val result = authApi.refresh(RefreshRequest(latest.refreshToken, device.deviceId))) {
            is ApiResult.Ok -> {
                val now = nowMs()
                val updated = latest.copy(
                    accessToken = result.value.accessToken,
                    accessExpiresAtMs = now + result.value.accessExpiresIn * 1000L,
                    refreshToken = result.value.refreshToken,
                    refreshExpiresAtMs = now + result.value.refreshExpiresIn * 1000L,
                    sessionId = result.value.sessionId,
                )
                if (!store.write(updated)) {
                    store.clear()
                    _phase.value = AppPhase.SignedOut
                    return null
                }
                updated.accessToken
            }
            is ApiResult.Err -> {
                store.clear()
                _phase.value = AppPhase.SignedOut
                null
            }
        }
    }

    private suspend fun loadHomes(access: String, allowRefresh: Boolean) {
        when (val result = homeApi.listHomes(access)) {
            is ApiResult.Ok -> applyHomes(result.value.homes)
            is ApiResult.Err -> {
                if (result.error.code == "unauthorized" && allowRefresh) {
                    val next = rotate(force = true)
                    if (next != null) {
                        loadHomes(next, allowRefresh = false)
                    }
                } else if (result.error.code == "unauthorized") {
                    store.clear()
                    _phase.value = AppPhase.SignedOut
                } else {
                    _phase.value = AppPhase.HomeUnavailable(text(result.error))
                }
            }
        }
    }

    private fun applyHomes(homes: List<HomeSummary>) {
        val stored = store.read() ?: run {
            _phase.value = AppPhase.SignedOut
            return
        }
        if (homes.isEmpty()) {
            store.write(stored.copy(selectedHomeId = null, selectedHomeName = null))
            _phase.value = AppPhase.NeedsHome(stored.accountLabel())
            return
        }
        val picked = homes.firstOrNull { it.id == stored.selectedHomeId } ?: homes.first()
        store.write(stored.copy(selectedHomeId = picked.id, selectedHomeName = picked.name))
        _phase.value = AppPhase.InHome(picked.id, picked.name, stored.accountLabel())
    }

    private fun unauthorized(): ApiError = apiError("unauthorized", 401, message = "unauthorized")
}
