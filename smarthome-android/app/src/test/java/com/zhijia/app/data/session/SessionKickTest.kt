package com.zhijia.app.data.session

import com.zhijia.app.data.api.ApiResult
import com.zhijia.app.data.api.apiError
import com.zhijia.app.data.api.mock.MockBackend
import com.zhijia.app.data.api.model.CreateHomeRequest
import com.zhijia.app.data.api.model.OtpPurpose
import com.zhijia.app.data.api.model.SendOtpRequest
import com.zhijia.app.data.api.model.VerifyOtpRequest
import com.zhijia.app.data.api.model.VerifyResult
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SessionKickTest {
    @Test
    fun kickedSessionTokenFailsProtectedApi_andSignsOut() = runBlocking {
        val backend = MockBackend()
        val loginA = login(backend, "13811112222", "客厅平板")
        val loginB = login(backend, "13811112222", "备用手机")
        val home = (backend.createHome(loginA.accessToken, CreateHomeRequest("Kick 家")) as ApiResult.Ok).value

        val sessions = (backend.listSessions(loginA.accessToken) as ApiResult.Ok).value.sessions
        val victim = sessions.first { it.id == loginB.sessionId }

        val deleted = backend.deleteSession(loginA.accessToken, victim.id)
        assertTrue(deleted is ApiResult.Ok)

        val listHomes = backend.listHomes(loginB.accessToken)
        assertEquals("unauthorized", (listHomes as ApiResult.Err).error.code)

        val store = KickMemorySessionStore()
        store.write(
            StoredSession(
                accessToken = loginB.accessToken,
                accessExpiresAtMs = Long.MAX_VALUE,
                refreshToken = loginB.refreshToken,
                refreshExpiresAtMs = Long.MAX_VALUE,
                sessionId = loginB.sessionId,
                userId = loginB.user.id,
                phone = loginB.user.phone,
                email = null,
                selectedHomeId = home.id,
                selectedHomeName = home.name,
            ),
        )
        val apis = object : SessionApis {
            override val authApi = backend
            override val homeApi = backend
        }
        val session = AuthSession(store, apis, KickFakeDevice(), text = { it.code })
        session.validateSessionActive()
        assertTrue(session.phase.value is AppPhase.SignedOut)
        assertTrue(store.read() == null)
    }

    private suspend fun login(backend: MockBackend, phone: String, deviceName: String): VerifyResult.Login {
        val sent = backend.sendOtp(
            SendOtpRequest("sms", phone, OtpPurpose.LOGIN, "phone", deviceName),
            null,
        ) as ApiResult.Ok
        val verified = backend.verifyOtp(
            VerifyOtpRequest(sent.value.challengeId, "123456", OtpPurpose.LOGIN, "phone", deviceName),
            null,
        ) as ApiResult.Ok
        return verified.value as VerifyResult.Login
    }
}

private class KickMemorySessionStore : SessionStore {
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

private class KickFakeDevice : DeviceIdentity {
    override val deviceId: String = "phone"
    override val deviceName: String = "Phone"
}
