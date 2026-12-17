package com.zhijia.app.data.api.model

import com.google.gson.annotations.SerializedName

object OtpChannel {
    const val SMS = "sms"
    const val EMAIL = "email"
}

object OtpPurpose {
    const val LOGIN = "login"
    const val DELETE_HOME = "step_up_delete_home"
    const val UNBIND_DEVICE = "step_up_unbind_device"
    const val TRANSFER_DEVICE = "step_up_transfer_device"

    val ALL = setOf(LOGIN, DELETE_HOME, UNBIND_DEVICE, TRANSFER_DEVICE)

    fun isStepUp(purpose: String): Boolean = purpose.startsWith("step_up_")
}

data class SendOtpRequest(
    @SerializedName("channel") val channel: String,
    @SerializedName("destination") val destination: String,
    @SerializedName("purpose") val purpose: String,
    @SerializedName("device_id") val deviceId: String? = null,
    @SerializedName("locale") val locale: String? = null,
)

data class SendOtpResponse(
    @SerializedName("challenge_id") val challengeId: String,
    @SerializedName("expires_in") val expiresIn: Long,
    @SerializedName("resend_after") val resendAfter: Long,
    @SerializedName("destination_masked") val destinationMasked: String,
)

data class VerifyOtpRequest(
    @SerializedName("challenge_id") val challengeId: String,
    @SerializedName("code") val code: String,
    @SerializedName("purpose") val purpose: String,
    @SerializedName("device_id") val deviceId: String? = null,
    @SerializedName("device_name") val deviceName: String? = null,
)

data class UserProfile(
    @SerializedName("id") val id: String,
    @SerializedName("phone") val phone: String? = null,
    @SerializedName("email") val email: String? = null,
    @SerializedName("destination") val destination: String? = null,
    @SerializedName("created_at") val createdAt: String? = null,
)

sealed class VerifyResult {
    data class Login(
        val user: UserProfile,
        val accessToken: String,
        val accessExpiresIn: Long,
        val refreshToken: String,
        val refreshExpiresIn: Long,
        val sessionId: String,
        val isNewUser: Boolean,
    ) : VerifyResult() {
        override fun toString(): String =
            "Login(user=${user.id}, sessionId=$sessionId, isNewUser=$isNewUser)"
    }

    data class StepUp(
        val stepUpToken: String,
        val expiresIn: Long,
        val purpose: String,
    ) : VerifyResult() {
        override fun toString(): String = "StepUp(purpose=$purpose, expiresIn=$expiresIn)"
    }
}

data class RefreshRequest(
    @SerializedName("refresh_token") val refreshToken: String,
    @SerializedName("device_id") val deviceId: String? = null,
) {
    override fun toString(): String = "RefreshRequest(deviceId=$deviceId)"
}

data class RefreshResult(
    @SerializedName("access_token") val accessToken: String,
    @SerializedName("access_expires_in") val accessExpiresIn: Long,
    @SerializedName("refresh_token") val refreshToken: String,
    @SerializedName("refresh_expires_in") val refreshExpiresIn: Long,
    @SerializedName("session_id") val sessionId: String,
) {
    override fun toString(): String = "RefreshResult(sessionId=$sessionId)"
}

data class LogoutRequest(
    @SerializedName("refresh_token") val refreshToken: String? = null,
    @SerializedName("all_devices") val allDevices: Boolean? = null,
) {
    override fun toString(): String = "LogoutRequest(allDevices=$allDevices)"
}

data class Ack(
    @SerializedName("ok") val ok: Boolean = true,
)

data class SessionInfo(
    @SerializedName("id") val id: String,
    @SerializedName("device_name") val deviceName: String?,
    @SerializedName("device_id") val deviceId: String,
    @SerializedName("created_at") val createdAt: String,
    @SerializedName("last_seen_at") val lastSeenAt: String,
    @SerializedName("is_current") val isCurrent: Boolean,
)

data class SessionListResponse(
    @SerializedName("sessions") val sessions: List<SessionInfo>,
)
