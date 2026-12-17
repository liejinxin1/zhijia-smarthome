package com.zhijia.app.data.api.remote

import com.zhijia.app.data.api.model.VerifyResult
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class VerifyWireTest {
    @Test
    fun parsesLoginAndStepUpAndErrorEnvelope() {
        val login = ZhijiaJson.gson.fromJson(
            """
            {"user":{"id":"u1","phone":"+8613800138000","created_at":"2026-10-31T00:00:00Z"},
             "access_token":"a","access_expires_in":900,"refresh_token":"r",
             "refresh_expires_in":100,"session_id":"s","is_new_user":true}
            """.trimIndent(),
            VerifyWire::class.java,
        ).toResult()
        val value = (login as com.zhijia.app.data.api.ApiResult.Ok).value as VerifyResult.Login
        assertEquals("a", value.accessToken)
        assertEquals("r", value.refreshToken)
        assertTrue(value.isNewUser)
        assertEquals("+8613800138000", value.user.phone)

        val stepUp = ZhijiaJson.gson.fromJson(
            """{"step_up_token":"sut","expires_in":600,"purpose":"step_up_delete_home"}""",
            VerifyWire::class.java,
        ).toResult()
        val token = (stepUp as com.zhijia.app.data.api.ApiResult.Ok).value as VerifyResult.StepUp
        assertEquals("sut", token.stepUpToken)
        assertEquals("step_up_delete_home", token.purpose)

        val error = ZhijiaJson.gson.fromJson(
            """{"error":{"code":"otp_invalid","message":"bad","details":{"retry_after":60}}}""",
            ErrorEnvelopeHolder::class.java,
        )
        assertEquals("otp_invalid", error.error?.code)
        assertEquals(60.0, error.error?.details?.get("retry_after"))
    }
}

private data class ErrorEnvelopeHolder(
    val error: ErrorBodyHolder? = null,
)

private data class ErrorBodyHolder(
    val code: String? = null,
    val details: Map<String, Any?>? = null,
)
