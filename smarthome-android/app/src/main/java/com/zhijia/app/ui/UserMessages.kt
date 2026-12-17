package com.zhijia.app.ui

import android.content.Context
import com.zhijia.app.R
import com.zhijia.app.data.api.ApiError

class UserMessages(private val context: Context) {
    fun of(error: ApiError): String {
        val retry = error.retryAfterSeconds()
        return when (error.code) {
            "invalid_request" -> context.getString(R.string.err_invalid_request)
            "invalid_destination" -> context.getString(R.string.err_invalid_destination)
            "otp_invalid" -> context.getString(R.string.err_otp_invalid)
            "otp_expired" -> context.getString(R.string.err_otp_expired)
            "otp_locked" -> retry?.let { context.getString(R.string.err_otp_locked_after, it) }
                ?: context.getString(R.string.err_otp_locked)
            "otp_rate_limited" -> retry?.let { context.getString(R.string.err_rate_after, it) }
                ?: context.getString(R.string.err_rate)
            "challenge_not_found" -> context.getString(R.string.err_challenge)
            "purpose_mismatch" -> context.getString(R.string.err_purpose)
            "unauthorized" -> context.getString(R.string.err_unauthorized)
            "refresh_invalid" -> context.getString(R.string.err_refresh_invalid)
            "refresh_reuse" -> context.getString(R.string.err_refresh_reuse)
            "step_up_required" -> context.getString(R.string.err_step_up_required)
            "step_up_invalid" -> context.getString(R.string.err_step_up_invalid)
            "session_not_found" -> context.getString(R.string.err_session)
            "forbidden" -> context.getString(R.string.err_forbidden)
            "not_found" -> context.getString(R.string.err_not_found)
            "session_expired" -> context.getString(R.string.err_session_expired)
            "session_not_open" -> context.getString(R.string.err_session_not_open)
            "device_not_found" -> context.getString(R.string.err_device_not_found)
            "device_owned" -> context.getString(R.string.err_device_owned)
            "transfer_invalid" -> context.getString(R.string.err_transfer_invalid)
            "transfer_expired" -> context.getString(R.string.err_transfer_expired)
            "transfer_used" -> context.getString(R.string.err_transfer_used)
            "commissioning_failed" -> context.getString(R.string.err_commissioning_failed)
            "probe_failed" -> context.getString(R.string.err_probe_failed)
            "conflict" -> context.getString(R.string.err_conflict)
            "network" -> context.getString(R.string.err_network)
            "keystore" -> context.getString(R.string.err_keystore)
            else -> context.getString(R.string.err_internal)
        }
    }
}
