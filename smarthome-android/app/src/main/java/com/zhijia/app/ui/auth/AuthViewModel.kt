package com.zhijia.app.ui.auth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.zhijia.app.data.api.ApiResult
import com.zhijia.app.data.api.DestinationRules
import com.zhijia.app.data.api.apiError
import com.zhijia.app.data.api.model.OtpChannel
import com.zhijia.app.data.api.model.OtpPurpose
import com.zhijia.app.data.api.model.SendOtpRequest
import com.zhijia.app.data.api.model.VerifyOtpRequest
import com.zhijia.app.data.api.model.VerifyResult
import com.zhijia.app.data.auth.AuthRepository
import com.zhijia.app.ui.UserMessages
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch

class AuthViewModel(
    private val repository: AuthRepository,
    private val messages: UserMessages,
) : ViewModel() {
    var channel = androidx.compose.runtime.mutableStateOf(OtpChannel.SMS)
    var destination = androidx.compose.runtime.mutableStateOf("")
    var code = androidx.compose.runtime.mutableStateOf("")
    var masked = androidx.compose.runtime.mutableStateOf<String?>(null)
    var secondsLeft = androidx.compose.runtime.mutableStateOf(0)
    var loading = androidx.compose.runtime.mutableStateOf(false)
    var error = androidx.compose.runtime.mutableStateOf<String?>(null)

    private var challengeId: String? = null
    private var ticker: Job? = null
    private var verifying = false
    private val events = Channel<AuthEvent>(Channel.BUFFERED)
    val eventFlow = events.receiveAsFlow()

    fun onChannel(value: String) {
        channel.value = value
        destination.value = ""
        error.value = null
    }

    fun onDestination(value: String) {
        destination.value = value
        error.value = null
    }

    fun onCode(value: String) {
        code.value = value.filter(Char::isDigit).take(6)
        error.value = null
        if (code.value.length == 6) verify()
    }

    fun sendCode() {
        val normalized = DestinationRules.normalize(channel.value, destination.value)
        if (normalized == null) {
            error.value = messages.of(apiError("invalid_destination", 400))
            return
        }
        viewModelScope.launch {
            loading.value = true
            error.value = null
            val result = repository.sendOtp(
                SendOtpRequest(
                    channel = channel.value,
                    destination = normalized,
                    purpose = OtpPurpose.LOGIN,
                    deviceId = repository.deviceId(),
                    locale = "zh-CN",
                ),
            )
            loading.value = false
            when (result) {
                is ApiResult.Ok -> {
                    val openOtp = challengeId == null
                    challengeId = result.value.challengeId
                    masked.value = result.value.destinationMasked
                    code.value = ""
                    startCountdown(result.value.resendAfter.toInt())
                    if (openOtp) events.send(AuthEvent.CodeSent)
                }
                is ApiResult.Err -> {
                    error.value = messages.of(result.error)
                    result.error.retryAfterSeconds()?.let(::startCountdown)
                }
            }
        }
    }

    fun verify() {
        val id = challengeId ?: return
        if (verifying || code.value.length != 6) return
        verifying = true
        viewModelScope.launch {
            loading.value = true
            error.value = null
            val result = repository.verifyOtp(
                VerifyOtpRequest(
                    challengeId = id,
                    code = code.value,
                    purpose = OtpPurpose.LOGIN,
                    deviceId = repository.deviceId(),
                    deviceName = repository.deviceName(),
                ),
            )
            loading.value = false
            verifying = false
            when (result) {
                is ApiResult.Err -> error.value = messages.of(result.error)
                is ApiResult.Ok -> when (val value = result.value) {
                    is VerifyResult.Login -> {
                        when (val saved = repository.completeLogin(value)) {
                            is ApiResult.Err -> error.value = messages.of(saved.error)
                            is ApiResult.Ok -> Unit
                        }
                    }
                    is VerifyResult.StepUp -> error.value = messages.of(apiError("purpose_mismatch", 400))
                }
            }
        }
    }

    private fun startCountdown(seconds: Int) {
        ticker?.cancel()
        secondsLeft.value = seconds.coerceAtLeast(0)
        ticker = viewModelScope.launch {
            while (secondsLeft.value > 0) {
                delay(1_000)
                secondsLeft.value -= 1
            }
        }
    }

    override fun onCleared() {
        ticker?.cancel()
    }
}

sealed interface AuthEvent {
    data object CodeSent : AuthEvent
}
