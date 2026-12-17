package com.zhijia.app.ui.stepup

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.zhijia.app.data.api.ApiResult
import com.zhijia.app.data.stepup.StepUpRepository
import com.zhijia.app.data.api.model.OtpPurpose
import com.zhijia.app.data.api.model.TransferRequest
import com.zhijia.app.data.api.model.SendOtpRequest
import com.zhijia.app.data.api.model.VerifyOtpRequest
import com.zhijia.app.data.api.model.VerifyResult
import com.zhijia.app.data.provision.LocalPresentation
import com.zhijia.app.data.session.AuthSession
import com.zhijia.app.data.storage.DeviceCacheStore
import com.zhijia.app.data.unlock.RemoteUnlockGateway
import com.zhijia.app.ui.UserMessages
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch

class StepUpViewModel(
    private val session: AuthSession,
    private val messages: UserMessages,
    private val repository: StepUpRepository,
    private val purpose: String,
    private val deviceName: String,
    private val deviceId: String,
) : ViewModel() {
    var masked by mutableStateOf<String?>(null)
    var code by mutableStateOf("")
    var secondsLeft by mutableStateOf(0)
    var loading by mutableStateOf(false)
    var error by mutableStateOf<String?>(null)
    var missingDestination by mutableStateOf(false)
    var unbound by mutableStateOf(false)
        private set
    var transferToken by mutableStateOf<String?>(null)
        private set
    var transferExpires by mutableStateOf<String?>(null)
        private set

    private var challengeId: String? = null
    private var channel: String? = null
    private var destination: String? = null
    private var ticker: Job? = null
    private var verifying = false
    private val events = Channel<StepUpEvent>(Channel.BUFFERED)
    val eventFlow = events.receiveAsFlow()

    init {
        send()
    }

    fun onCode(value: String) {
        code = value.filter(Char::isDigit).take(6)
        error = null
        if (code.length == 6) verify()
    }

    fun send() {
        val target = session.accountDestination()
        if (target == null) {
            missingDestination = true
            return
        }
        missingDestination = false
        channel = target.first
        destination = target.second
        viewModelScope.launch {
            loading = true
            error = null
            val result = session.sendForPurpose(
                SendOtpRequest(
                    channel = target.first,
                    destination = target.second,
                    purpose = purpose,
                    deviceId = session.deviceId(),
                    locale = "zh-CN",
                ),
            )
            loading = false
            when (result) {
                is ApiResult.Ok -> {
                    challengeId = result.value.challengeId
                    masked = result.value.destinationMasked
                    code = ""
                    startCountdown(result.value.resendAfter.toInt())
                }
                is ApiResult.Err -> {
                    error = messages.of(result.error)
                    result.error.retryAfterSeconds()?.let(::startCountdown)
                }
            }
        }
    }

    fun verify() {
        val id = challengeId ?: return
        if (verifying || code.length != 6) return
        verifying = true
        viewModelScope.launch {
            loading = true
            error = null
            val result = session.verifyForPurpose(
                VerifyOtpRequest(
                    challengeId = id,
                    code = code,
                    purpose = purpose,
                    deviceId = session.deviceId(),
                    deviceName = session.deviceName(),
                ),
            )
            when (result) {
                is ApiResult.Err -> {
                    loading = false
                    verifying = false
                    error = messages.of(result.error)
                }
                is ApiResult.Ok -> when (val value = result.value) {
                    is VerifyResult.Login -> {
                        loading = false
                        verifying = false
                        error = messages.of(com.zhijia.app.data.api.apiError("purpose_mismatch", 400))
                    }
                    is VerifyResult.StepUp -> finish(value.stepUpToken)
                }
            }
        }
    }

    private suspend fun finish(stepUpToken: String) {
        // stepUpToken 只在这次调用里使用，不写入界面状态，也不打日志。
        // RemoteUnlockGateway 的 confirmToken 与这个令牌不是一回事，W1 不调用开锁。
        val ignored: RemoteUnlockGateway? = null
        check(ignored == null)
        when (purpose) {
            OtpPurpose.DELETE_HOME -> {
                when (val deleted = repository.deleteHome(stepUpToken)) {
                    is ApiResult.Ok -> events.send(StepUpEvent.HomeDeleted)
                    is ApiResult.Err -> error = messages.of(deleted.error)
                }
            }
            OtpPurpose.UNBIND_DEVICE -> {
                when (val removed = repository.unbindDevice(deviceId, stepUpToken)) {
                    is ApiResult.Ok -> {
                        repository.afterUnbind(deviceId)
                        unbound = true
                    }
                    is ApiResult.Err -> error = messages.of(removed.error)
                }
            }
            OtpPurpose.TRANSFER_DEVICE -> {
                when (
                    val moved = repository.transferDevice(deviceId, stepUpToken, TransferRequest(86_400))
                ) {
                    is ApiResult.Ok -> {
                        transferToken = moved.value.transferToken
                        transferExpires = moved.value.expiresAt
                    }
                    is ApiResult.Err -> error = messages.of(moved.error)
                }
            }
            else -> error = messages.of(com.zhijia.app.data.api.apiError("step_up_invalid", 403))
        }
        loading = false
        verifying = false
    }

    private fun startCountdown(seconds: Int) {
        ticker?.cancel()
        secondsLeft = seconds.coerceAtLeast(0)
        ticker = viewModelScope.launch {
            while (secondsLeft > 0) {
                delay(1_000)
                secondsLeft -= 1
            }
        }
    }

    override fun onCleared() {
        ticker?.cancel()
    }
}

sealed interface StepUpEvent {
    data object HomeDeleted : StepUpEvent
}
