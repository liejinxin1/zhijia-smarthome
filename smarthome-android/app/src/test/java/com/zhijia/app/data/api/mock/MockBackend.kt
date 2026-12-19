package com.zhijia.app.data.api.mock

import com.zhijia.app.data.api.ApiError
import com.zhijia.app.data.api.ApiResult
import com.zhijia.app.data.api.AuthApi
import com.zhijia.app.data.api.DestinationRules
import com.zhijia.app.data.api.HomeApi
import com.zhijia.app.data.api.model.Ack
import com.zhijia.app.data.api.model.CreateHomeRequest
import com.zhijia.app.data.api.model.HomeDetail
import com.zhijia.app.data.api.model.HomeListResponse
import com.zhijia.app.data.api.model.HomeSummary
import com.zhijia.app.data.api.model.LogoutRequest
import com.zhijia.app.data.api.model.OtpPurpose
import com.zhijia.app.data.api.model.RefreshRequest
import com.zhijia.app.data.api.model.RefreshResult
import com.zhijia.app.data.api.model.SendOtpRequest
import com.zhijia.app.data.api.model.SendOtpResponse
import com.zhijia.app.data.api.model.SessionInfo
import com.zhijia.app.data.api.model.SessionListResponse
import com.zhijia.app.data.api.model.UserProfile
import com.zhijia.app.data.api.model.VerifyOtpRequest
import com.zhijia.app.data.api.model.VerifyResult
import java.time.Instant
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.UUID

/**
 * 单元测试用 Auth/Home 替身（仅 test 源码）。固定验证码 123456。
 * 000000 错码，111111 过期，999999 锁定。
 * +8613800000000 / rate@test.com 发码频控。
 * +8613800000001 / down@test.com 模拟网络失败。
 * 不打印令牌。
 */
class MockBackend(
    private val clock: () -> Instant = { Instant.now() },
    private val ids: () -> String = { UUID.randomUUID().toString() },
) : AuthApi, HomeApi {
    private val challenges = mutableMapOf<String, Challenge>()
    private val usersByDestination = mutableMapOf<String, UserRecord>()
    private val sessions = mutableListOf<SessionRecord>()
    private val accesses = mutableMapOf<String, AccessRecord>()
    private val refreshes = mutableMapOf<String, RefreshRecord>()
    private val stepUps = mutableMapOf<String, StepUpRecord>()
    private val homes = mutableListOf<HomeRecord>()

    override suspend fun sendOtp(body: SendOtpRequest, accessToken: String?): ApiResult<SendOtpResponse> {
        synchronized(this) {
            if (body.channel != "sms" && body.channel != "email") {
                return fail("invalid_request", 400, "channel 只能是 sms 或 email")
            }
            if (body.purpose !in OtpPurpose.ALL) {
                return fail("invalid_request", 400, "purpose 不在合同范围内")
            }
            if (body.destination.isBlank()) {
                return fail("invalid_request", 400, "缺少 destination")
            }
            val destination = DestinationRules.normalize(body.channel, body.destination)
                ?: return fail("invalid_destination", 400, "手机号或邮箱不合法")
            if (OtpPurpose.isStepUp(body.purpose)) {
                if (authorized(accessToken) == null) {
                    return fail("unauthorized", 401, "登录已失效")
                }
            }
            if (isNetworkDown(destination)) {
                return fail("network", 0, "网络不可用")
            }
            if (isRateLimited(destination)) {
                return fail("otp_rate_limited", 429, "发送太频繁", mapOf("retry_after" to 60))
            }
            val id = ids()
            challenges[id] = Challenge(
                id = id,
                channel = body.channel,
                destination = destination,
                purpose = body.purpose,
                expiresAt = clock().plusSeconds(EXPIRES_IN),
            )
            return ApiResult.Ok(
                SendOtpResponse(
                    challengeId = id,
                    expiresIn = EXPIRES_IN,
                    resendAfter = RESEND_AFTER,
                    destinationMasked = DestinationRules.mask(body.channel, destination),
                ),
            )
        }
    }

    override suspend fun verifyOtp(body: VerifyOtpRequest, accessToken: String?): ApiResult<VerifyResult> {
        synchronized(this) {
            if (body.challengeId.isBlank() || body.purpose.isBlank() || body.code.isBlank()) {
                return fail("invalid_request", 400, "缺少 challenge_id、code 或 purpose")
            }
            if (!body.code.matches(Regex("\\d{6}"))) {
                return fail("invalid_request", 400, "验证码须为 6 位数字")
            }
            val challenge = challenges[body.challengeId]
                ?: return fail("challenge_not_found", 404, "challenge_id 无效")
            if (body.purpose != challenge.purpose) {
                return fail("purpose_mismatch", 400, "verify purpose 与 send 不一致")
            }
            val lockedUntil = challenge.lockedUntil
            if (lockedUntil != null && clock().isBefore(lockedUntil)) {
                val retry = java.time.Duration.between(clock(), lockedUntil).seconds.coerceAtLeast(1)
                return fail("otp_locked", 429, "试错过多", mapOf("retry_after" to retry))
            }
            if (!clock().isBefore(challenge.expiresAt) || body.code == CODE_EXPIRED) {
                return fail("otp_expired", 401, "验证码已过期")
            }
            if (body.code == CODE_LOCK || challenge.attempts >= MAX_ATTEMPTS) {
                challenge.lockedUntil = clock().plusSeconds(LOCK_SECONDS)
                return fail("otp_locked", 429, "试错过多", mapOf("retry_after" to LOCK_SECONDS))
            }
            if (body.code != CODE_OK) {
                challenge.attempts += 1
                if (challenge.attempts >= MAX_ATTEMPTS) {
                    challenge.lockedUntil = clock().plusSeconds(LOCK_SECONDS)
                    return fail("otp_locked", 429, "试错过多", mapOf("retry_after" to LOCK_SECONDS))
                }
                return fail("otp_invalid", 401, "验证码不正确")
            }
            challenges.remove(challenge.id)
            return if (challenge.purpose == OtpPurpose.LOGIN) {
                ApiResult.Ok(issueLogin(challenge, body))
            } else {
                val access = authorized(accessToken) ?: return fail("unauthorized", 401, "登录已失效")
                val token = "sut_" + ids()
                stepUps[token] = StepUpRecord(
                    token = token,
                    userId = access.userId,
                    purpose = challenge.purpose,
                    expiresAt = clock().plusSeconds(STEP_UP_SECONDS),
                )
                ApiResult.Ok(
                    VerifyResult.StepUp(
                        stepUpToken = token,
                        expiresIn = STEP_UP_SECONDS,
                        purpose = challenge.purpose,
                    ),
                )
            }
        }
    }

    override suspend fun refresh(body: RefreshRequest): ApiResult<RefreshResult> {
        synchronized(this) {
            if (body.refreshToken.isBlank()) {
                return fail("invalid_request", 400, "缺少 refresh_token")
            }
            val record = refreshes[body.refreshToken]
                ?: return fail("refresh_invalid", 401, "refresh 无效或过期")
            if (record.used) {
                revokeDeviceFamily(record.userId, record.deviceId)
                return fail("refresh_reuse", 401, "refresh 已复用，该设备上的登录已失效")
            }
            if (!clock().isBefore(record.expiresAt)) {
                return fail("refresh_invalid", 401, "refresh 无效或过期")
            }
            record.used = true
            accesses.entries.removeAll { it.value.sessionId == record.sessionId }
            val issued = issueTokens(
                userId = record.userId,
                sessionId = record.sessionId,
                deviceId = record.deviceId,
            )
            touch(record.sessionId)
            return ApiResult.Ok(issued)
        }
    }

    override suspend fun logout(accessToken: String, body: LogoutRequest): ApiResult<Ack> {
        synchronized(this) {
            val access = accessRecord(accessToken)
            val refresh = body.refreshToken?.let { refreshes[it] }
            val userId = access?.userId ?: refresh?.userId
                ?: return fail("unauthorized", 401, "登录已失效")
            if (body.allDevices == true) {
                revokeUser(userId)
            } else {
                val sessionId = access?.sessionId ?: refresh?.sessionId
                if (sessionId != null) revokeSession(sessionId)
            }
            return ApiResult.Ok(Ack())
        }
    }

    override suspend fun listSessions(accessToken: String): ApiResult<SessionListResponse> {
        synchronized(this) {
            val access = authorized(accessToken) ?: return fail("unauthorized", 401, "登录已失效")
            touch(access.sessionId)
            val list = sessions.filter { it.userId == access.userId }.map { record ->
                SessionInfo(
                    id = record.id,
                    deviceName = record.deviceName,
                    deviceId = record.deviceId,
                    createdAt = record.createdAt,
                    lastSeenAt = record.lastSeenAt,
                    isCurrent = record.id == access.sessionId,
                )
            }
            return ApiResult.Ok(SessionListResponse(list))
        }
    }

    override suspend fun deleteSession(accessToken: String, sessionId: String): ApiResult<Ack> {
        // Mock 不走 HTTP 路径。真接口里 session_id 放在 DELETE 查询参数，这里仍用同一个编号做演示。
        synchronized(this) {
            val access = authorized(accessToken) ?: return fail("unauthorized", 401, "登录已失效")
            val target = sessions.find { it.id == sessionId && it.userId == access.userId }
                ?: return fail("session_not_found", 404, "会话不存在")
            revokeSession(target.id)
            return ApiResult.Ok(Ack())
        }
    }

    override suspend fun listHomes(accessToken: String): ApiResult<HomeListResponse> {
        synchronized(this) {
            val access = authorized(accessToken) ?: return fail("unauthorized", 401, "登录已失效")
            val list = homes.filter { it.ownerId == access.userId }.map { it.toSummary() }
            return ApiResult.Ok(HomeListResponse(list))
        }
    }

    override suspend fun createHome(accessToken: String, body: CreateHomeRequest): ApiResult<HomeSummary> {
        synchronized(this) {
            val access = authorized(accessToken) ?: return fail("unauthorized", 401, "登录已失效")
            val name = body.name.trim()
            if (name.isEmpty() || name.length > 40) {
                return fail("invalid_request", 400, "家庭名称需要 1 到 40 个字")
            }
            val duplicated = homes.any { it.ownerId == access.userId && it.name == name }
            if (duplicated) {
                return fail("conflict", 409, "已经有同名家庭")
            }
            val record = HomeRecord(
                id = ids(),
                ownerId = access.userId,
                name = name,
                role = "owner",
                createdAt = isoNow(),
            )
            homes += record
            return ApiResult.Ok(record.toSummary())
        }
    }

    override suspend fun getHome(accessToken: String, homeId: String): ApiResult<HomeDetail> {
        // Mock 不走 HTTP 路径。真接口里 home_id 放在 GET 查询参数。
        synchronized(this) {
            val access = authorized(accessToken) ?: return fail("unauthorized", 401, "登录已失效")
            val home = homes.find { it.id == homeId } ?: return fail("not_found", 404, "找不到该家庭")
            if (home.ownerId != access.userId) {
                return fail("forbidden", 403, "不是该家庭的成员")
            }
            return ApiResult.Ok(
                HomeDetail(
                    id = home.id,
                    name = home.name,
                    role = home.role,
                    createdAt = home.createdAt,
                    memberCount = 1,
                ),
            )
        }
    }

    override suspend fun deleteHome(
        accessToken: String,
        homeId: String,
        stepUpToken: String?,
    ): ApiResult<Ack> {
        // Mock 不走 HTTP 路径。真接口里 home_id 放在 DELETE 查询参数，不放 Body。
        synchronized(this) {
            val access = authorized(accessToken) ?: return fail("unauthorized", 401, "登录已失效")
            val home = homes.find { it.id == homeId } ?: return fail("not_found", 404, "找不到该家庭")
            if (home.ownerId != access.userId) {
                return fail("forbidden", 403, "不是该家庭的成员")
            }
            if (stepUpToken.isNullOrBlank()) {
                return fail("step_up_required", 403, "删除家庭需要再次验证")
            }
            val stepUp = stepUps[stepUpToken]
            if (stepUp == null || stepUp.used || stepUp.userId != access.userId || !clock().isBefore(stepUp.expiresAt)) {
                return fail("step_up_required", 403, "安全验证已失效")
            }
            if (stepUp.purpose != OtpPurpose.DELETE_HOME) {
                return fail("step_up_invalid", 403, "这次验证不能用于删除家庭")
            }
            stepUp.used = true
            homes.removeAll { it.id == homeId }
            return ApiResult.Ok(Ack())
        }
    }

    internal fun requireOwner(accessToken: String?, homeId: String): ApiResult<String> {
        synchronized(this) {
            val access = authorized(accessToken) ?: return fail("unauthorized", 401, "登录已失效")
            val home = homes.find { it.id == homeId } ?: return fail("not_found", 404, "找不到该家庭")
            if (home.ownerId != access.userId) return fail("forbidden", 403, "不是该家庭的成员")
            return ApiResult.Ok(access.userId)
        }
    }

    internal fun consumeStepUp(
        accessToken: String?,
        stepUpToken: String?,
        purpose: String,
    ): ApiResult<Unit> {
        synchronized(this) {
            val access = authorized(accessToken) ?: return fail("unauthorized", 401, "登录已失效")
            if (stepUpToken.isNullOrBlank()) return fail("step_up_required", 403, "需要再次验证")
            val stepUp = stepUps[stepUpToken]
            if (stepUp == null || stepUp.used || stepUp.userId != access.userId || !clock().isBefore(stepUp.expiresAt)) {
                return fail("step_up_required", 403, "安全验证已失效")
            }
            if (stepUp.purpose != purpose) return fail("step_up_invalid", 403, "这次验证不能用于当前操作")
            stepUp.used = true
            return ApiResult.Ok(Unit)
        }
    }

    private fun issueLogin(challenge: Challenge, body: VerifyOtpRequest): VerifyResult.Login {
        val existing = usersByDestination[challenge.destination]
        val isNew = existing == null
        val user = existing ?: UserRecord(
            id = ids(),
            phone = if (challenge.channel == "sms") challenge.destination else null,
            email = if (challenge.channel == "email") challenge.destination else null,
            createdAt = isoNow(),
        ).also { usersByDestination[challenge.destination] = it }
        val deviceId = body.deviceId?.takeIf { it.isNotBlank() } ?: "unknown"
        sessions.removeAll { it.userId == user.id && it.deviceId == deviceId }
        val session = SessionRecord(
            id = ids(),
            userId = user.id,
            deviceName = body.deviceName?.takeIf { it.isNotBlank() } ?: "Android",
            deviceId = deviceId,
            createdAt = isoNow(),
            lastSeenAt = isoNow(),
        )
        sessions += session
        if (sessions.none { it.userId == user.id && it.deviceId.startsWith("seed-") }) {
            sessions += SessionRecord(
                id = ids(),
                userId = user.id,
                deviceName = "客厅平板",
                deviceId = "seed-tablet",
                createdAt = isoNow(),
                lastSeenAt = isoNow(),
            )
            sessions += SessionRecord(
                id = ids(),
                userId = user.id,
                deviceName = "备用手机",
                deviceId = "seed-phone",
                createdAt = isoNow(),
                lastSeenAt = isoNow(),
            )
        }
        val tokens = issueTokens(user.id, session.id, deviceId)
        return VerifyResult.Login(
            user = UserProfile(
                id = user.id,
                phone = user.phone,
                email = user.email,
                createdAt = user.createdAt,
            ),
            accessToken = tokens.accessToken,
            accessExpiresIn = tokens.accessExpiresIn,
            refreshToken = tokens.refreshToken,
            refreshExpiresIn = tokens.refreshExpiresIn,
            sessionId = tokens.sessionId,
            isNewUser = isNew,
        )
    }

    private fun issueTokens(userId: String, sessionId: String, deviceId: String): RefreshResult {
        val access = "atk_" + ids()
        val refresh = "rtk_" + ids()
        accesses[access] = AccessRecord(access, userId, sessionId, clock().plusSeconds(ACCESS_SECONDS))
        refreshes[refresh] = RefreshRecord(
            token = refresh,
            userId = userId,
            sessionId = sessionId,
            deviceId = deviceId,
            expiresAt = clock().plusSeconds(REFRESH_SECONDS),
            used = false,
        )
        return RefreshResult(
            accessToken = access,
            accessExpiresIn = ACCESS_SECONDS,
            refreshToken = refresh,
            refreshExpiresIn = REFRESH_SECONDS,
            sessionId = sessionId,
        )
    }

    private fun authorized(token: String?): AccessRecord? {
        val record = accessRecord(token) ?: return null
        if (!clock().isBefore(record.expiresAt)) return null
        touch(record.sessionId)
        return record
    }

    private fun accessRecord(token: String?): AccessRecord? {
        if (token.isNullOrBlank()) return null
        return accesses[token]
    }

    private fun touch(sessionId: String) {
        val index = sessions.indexOfFirst { it.id == sessionId }
        if (index >= 0) {
            sessions[index] = sessions[index].copy(lastSeenAt = isoNow())
        }
    }

    private fun revokeSession(sessionId: String) {
        sessions.removeAll { it.id == sessionId }
        accesses.entries.removeAll { it.value.sessionId == sessionId }
        refreshes.values.filter { it.sessionId == sessionId }.forEach { it.used = true }
    }

    private fun revokeUser(userId: String) {
        val ids = sessions.filter { it.userId == userId }.map { it.id }
        ids.forEach { revokeSession(it) }
    }

    private fun revokeDeviceFamily(userId: String, deviceId: String) {
        val ids = sessions.filter { it.userId == userId && it.deviceId == deviceId }.map { it.id }
        ids.forEach { revokeSession(it) }
        refreshes.values.filter { it.userId == userId && it.deviceId == deviceId }.forEach { it.used = true }
    }

    private fun isoNow(): String =
        DateTimeFormatter.ISO_INSTANT.format(clock().truncatedTo(ChronoUnit.SECONDS))

    private fun HomeRecord.toSummary() = HomeSummary(id, name, role, createdAt)

    private fun <T> fail(
        code: String,
        httpStatus: Int,
        message: String,
        details: Map<String, Any?> = emptyMap(),
    ): ApiResult<T> = ApiResult.Err(ApiError(code, message, httpStatus, details))

    private fun isRateLimited(destination: String): Boolean =
        destination == RATE_PHONE || destination == RATE_EMAIL

    private fun isNetworkDown(destination: String): Boolean =
        destination == DOWN_PHONE || destination == DOWN_EMAIL

    private data class Challenge(
        val id: String,
        val channel: String,
        val destination: String,
        val purpose: String,
        val expiresAt: Instant,
        var attempts: Int = 0,
        var lockedUntil: Instant? = null,
    )

    private data class UserRecord(
        val id: String,
        val phone: String?,
        val email: String?,
        val createdAt: String,
    )

    private data class SessionRecord(
        val id: String,
        val userId: String,
        val deviceName: String?,
        val deviceId: String,
        val createdAt: String,
        val lastSeenAt: String,
    )

    private data class AccessRecord(
        val token: String,
        val userId: String,
        val sessionId: String,
        val expiresAt: Instant,
    )

    private data class RefreshRecord(
        val token: String,
        val userId: String,
        val sessionId: String,
        val deviceId: String,
        val expiresAt: Instant,
        var used: Boolean,
    )

    private data class StepUpRecord(
        val token: String,
        val userId: String,
        val purpose: String,
        val expiresAt: Instant,
        var used: Boolean = false,
    )

    private data class HomeRecord(
        val id: String,
        val ownerId: String,
        val name: String,
        val role: String,
        val createdAt: String,
    )

    companion object {
        const val CODE_OK = "123456"
        const val CODE_EXPIRED = "111111"
        const val CODE_LOCK = "999999"
        const val RATE_PHONE = "+8613800000000"
        const val RATE_EMAIL = "rate@test.com"
        const val DOWN_PHONE = "+8613800000001"
        const val DOWN_EMAIL = "down@test.com"
        private const val EXPIRES_IN = 300L
        private const val RESEND_AFTER = 60L
        private const val ACCESS_SECONDS = 900L
        private const val REFRESH_SECONDS = 30L * 24 * 60 * 60
        private const val STEP_UP_SECONDS = 600L
        private const val LOCK_SECONDS = 300L
        private const val MAX_ATTEMPTS = 5
    }
}
