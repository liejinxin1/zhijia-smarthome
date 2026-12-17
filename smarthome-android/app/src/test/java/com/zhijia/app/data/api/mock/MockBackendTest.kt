package com.zhijia.app.data.api.mock

import com.zhijia.app.data.api.ApiResult
import com.zhijia.app.data.api.model.CreateHomeRequest
import com.zhijia.app.data.api.model.OtpPurpose
import com.zhijia.app.data.api.model.RefreshRequest
import com.zhijia.app.data.api.model.SendOtpRequest
import com.zhijia.app.data.api.model.VerifyOtpRequest
import com.zhijia.app.data.api.model.VerifyResult
import java.time.Instant
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MockBackendTest {
    @Test
    fun login_registersAndReturnsTokens() = runBlocking {
        val backend = MockBackend()
        val first = login(backend, "13812348000")
        assertTrue(first.isNewUser)
        assertEquals("+8613812348000", first.user.phone)
        assertTrue(first.accessToken.isNotBlank())
        assertTrue(first.refreshToken.isNotBlank())

        val second = login(backend, "13812348000")
        assertFalse(second.isNewUser)
        assertEquals(first.user.id, second.user.id)
    }

    @Test
    fun verify_wrongCode_isOtpInvalid() = runBlocking {
        val backend = MockBackend()
        val sent = send(backend, "13812348001", OtpPurpose.LOGIN, null)
        val result = backend.verifyOtp(verify(sent, "000000", OtpPurpose.LOGIN), null)
        assertEquals("otp_invalid", result.errorCode())
    }

    @Test
    fun send_rateLimitedDestination() = runBlocking {
        val backend = MockBackend()
        val result = backend.sendOtp(SendOtpRequest("sms", "13800000000", OtpPurpose.LOGIN), null)
        val error = (result as ApiResult.Err).error
        assertEquals("otp_rate_limited", error.code)
        assertEquals(429, error.httpStatus)
        assertEquals(60, error.retryAfterSeconds())
    }

    @Test
    fun refresh_rotatesAndReuseRevokesFamily() = runBlocking {
        val backend = MockBackend()
        val login = login(backend, "13812348002")
        val rotated = backend.refresh(RefreshRequest(login.refreshToken, "dev-1")) as ApiResult.Ok
        assertNotEquals(login.accessToken, rotated.value.accessToken)
        assertNotEquals(login.refreshToken, rotated.value.refreshToken)

        val reused = backend.refresh(RefreshRequest(login.refreshToken, "dev-1"))
        assertEquals("refresh_reuse", reused.errorCode())

        val family = backend.refresh(RefreshRequest(rotated.value.refreshToken, "dev-1"))
        assertEquals("refresh_reuse", family.errorCode())
    }

    @Test
    fun sessions_kickRemovesDevice() = runBlocking {
        val backend = MockBackend()
        val login = login(backend, "13812348003")
        val before = (backend.listSessions(login.accessToken) as ApiResult.Ok).value.sessions
        assertTrue(before.any { it.isCurrent })
        val other = before.first { !it.isCurrent }
        val deleted = backend.deleteSession(login.accessToken, other.id)
        assertTrue(deleted is ApiResult.Ok)
        val after = (backend.listSessions(login.accessToken) as ApiResult.Ok).value.sessions
        assertTrue(after.none { it.id == other.id })
        assertEquals("session_not_found", backend.deleteSession(login.accessToken, other.id).errorCode())
    }

    @Test
    fun stepUp_deleteHomeRequiresToken() = runBlocking {
        val backend = MockBackend()
        val login = login(backend, "13812348004")
        val home = (backend.createHome(login.accessToken, CreateHomeRequest("南屋")) as ApiResult.Ok).value

        val missing = backend.deleteHome(login.accessToken, home.id, null)
        assertEquals("step_up_required", missing.errorCode())
        assertEquals(403, (missing as ApiResult.Err).error.httpStatus)

        val unbind = stepUp(backend, login.accessToken, OtpPurpose.UNBIND_DEVICE)
        val wrong = backend.deleteHome(login.accessToken, home.id, unbind)
        assertEquals("step_up_invalid", wrong.errorCode())

        val token = stepUp(backend, login.accessToken, OtpPurpose.DELETE_HOME)
        val deleted = backend.deleteHome(login.accessToken, home.id, token)
        assertTrue(deleted is ApiResult.Ok)
        val homes = (backend.listHomes(login.accessToken) as ApiResult.Ok).value.homes
        assertTrue(homes.isEmpty())
    }

    @Test
    fun stepUpWithoutLogin_isUnauthorized() = runBlocking {
        val backend = MockBackend()
        val result = backend.sendOtp(
            SendOtpRequest("email", "a@test.com", OtpPurpose.DELETE_HOME),
            null,
        )
        assertEquals("unauthorized", result.errorCode())
    }

    @Test
    fun expiredChallenge_byClock() = runBlocking {
        var now = Instant.parse("2026-10-31T00:00:00Z")
        val backend = MockBackend(clock = { now })
        val sent = send(backend, "13812348005", OtpPurpose.LOGIN, null)
        now = now.plusSeconds(301)
        val result = backend.verifyOtp(verify(sent, "123456", OtpPurpose.LOGIN), null)
        assertEquals("otp_expired", result.errorCode())
    }

    private suspend fun login(backend: MockBackend, phone: String): VerifyResult.Login {
        val sent = send(backend, phone, OtpPurpose.LOGIN, null)
        val verified = backend.verifyOtp(verify(sent, "123456", OtpPurpose.LOGIN), null) as ApiResult.Ok
        return verified.value as VerifyResult.Login
    }

    private suspend fun send(
        backend: MockBackend,
        phone: String,
        purpose: String,
        access: String?,
    ): String {
        val result = backend.sendOtp(
            SendOtpRequest("sms", phone, purpose, "dev-1", "zh-CN"),
            access,
        ) as ApiResult.Ok
        return result.value.challengeId
    }

    private suspend fun stepUp(backend: MockBackend, access: String, purpose: String): String {
        val sent = backend.sendOtp(
            SendOtpRequest("sms", "13812348004", purpose, "dev-1", "zh-CN"),
            access,
        ) as ApiResult.Ok
        val verified = backend.verifyOtp(
            VerifyOtpRequest(sent.value.challengeId, "123456", purpose, "dev-1", "Test"),
            access,
        ) as ApiResult.Ok
        return (verified.value as VerifyResult.StepUp).stepUpToken
    }

    private fun verify(challengeId: String, code: String, purpose: String) = VerifyOtpRequest(
        challengeId = challengeId,
        code = code,
        purpose = purpose,
        deviceId = "dev-1",
        deviceName = "Test",
    )

    private fun ApiResult<*>.errorCode(): String = (this as ApiResult.Err).error.code
}
