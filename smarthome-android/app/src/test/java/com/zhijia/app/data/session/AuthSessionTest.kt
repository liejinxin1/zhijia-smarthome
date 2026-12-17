package com.zhijia.app.data.session

import com.zhijia.app.data.api.ApiResult
import com.zhijia.app.data.api.mock.MockBackend
import com.zhijia.app.data.api.model.OtpPurpose
import com.zhijia.app.data.api.model.RefreshRequest
import com.zhijia.app.data.api.model.SendOtpRequest
import com.zhijia.app.data.api.model.VerifyOtpRequest
import com.zhijia.app.data.api.model.VerifyResult
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AuthSessionTest {
    @Test
    fun expiredAccess_refreshesThenReuseSignsOut() = runBlocking {
        val backend = MockBackend()
        val login = login(backend)
        val store = MemorySessionStore()
        store.write(
            StoredSession(
                accessToken = login.accessToken,
                accessExpiresAtMs = 0L,
                refreshToken = login.refreshToken,
                refreshExpiresAtMs = Long.MAX_VALUE,
                sessionId = login.sessionId,
                userId = login.user.id,
                phone = login.user.phone,
                email = null,
                selectedHomeId = null,
                selectedHomeName = null,
            ),
        )
        val device = FakeDevice()
        val apis = object : SessionApis {
            override val authApi = backend
            override val homeApi = backend
        }
        val session = AuthSession(store, apis, device, text = { it.code })
        session.bootstrap()

        val saved = store.read()
        assertNotEquals(login.accessToken, saved?.accessToken)
        assertTrue(session.phase.value is AppPhase.NeedsHome)

        val again = backend.refresh(RefreshRequest(login.refreshToken, device.deviceId))
        assertEquals("refresh_reuse", (again as ApiResult.Err).error.code)
    }

    @Test
    fun invalidRefresh_returnsToSignedOut() = runBlocking {
        val backend = MockBackend()
        val store = MemorySessionStore()
        store.write(
            StoredSession(
                accessToken = "gone",
                accessExpiresAtMs = 0L,
                refreshToken = "gone",
                refreshExpiresAtMs = Long.MAX_VALUE,
                sessionId = "s",
                userId = "u",
                phone = "+8613811112222",
                email = null,
                selectedHomeId = null,
                selectedHomeName = null,
            ),
        )
        val apis = object : SessionApis {
            override val authApi = backend
            override val homeApi = backend
        }
        val session = AuthSession(store, apis, FakeDevice(), text = { it.code })
        session.bootstrap()
        assertTrue(session.phase.value is AppPhase.SignedOut)
        assertTrue(store.read() == null)
    }

    private suspend fun login(backend: MockBackend): VerifyResult.Login {
        val sent = backend.sendOtp(
            SendOtpRequest("sms", "13811112222", OtpPurpose.LOGIN, "phone", "zh-CN"),
            null,
        ) as ApiResult.Ok
        val verified = backend.verifyOtp(
            VerifyOtpRequest(sent.value.challengeId, "123456", OtpPurpose.LOGIN, "phone", "Phone"),
            null,
        ) as ApiResult.Ok
        return verified.value as VerifyResult.Login
    }
}

private class MemorySessionStore : SessionStore {
    private var current: StoredSession? = null

    override fun read(): StoredSession? = current

    override fun write(session: StoredSession): Boolean {
        current = session
        return true
    }

    override fun clear() {
        current = null
    }
}

private class FakeDevice : DeviceIdentity {
    override val deviceId: String = "phone"
    override val deviceName: String = "Phone"
}
