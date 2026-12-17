package com.zhijia.app.ui.settings

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.zhijia.app.data.api.ApiResult
import com.zhijia.app.data.api.model.SessionInfo
import com.zhijia.app.data.settings.AccountRepository
import com.zhijia.app.ui.UserMessages
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch

class AccountViewModel(
    private val repository: AccountRepository,
    private val messages: UserMessages,
) : ViewModel() {
    var sessions by mutableStateOf<List<SessionInfo>>(emptyList())
    var loading by mutableStateOf(false)
    var error by mutableStateOf<String?>(null)

    private val events = Channel<AccountEvent>(Channel.BUFFERED)
    val eventFlow = events.receiveAsFlow()

    init {
        refresh()
    }

    fun refresh() {
        viewModelScope.launch {
            loading = true
            error = null
            when (val result = repository.listSessions()) {
                is ApiResult.Ok -> sessions = result.value.sessions
                is ApiResult.Err -> {
                    error = messages.of(result.error)
                    repository.signOutIfUnauthorized(result.error)
                }
            }
            loading = false
        }
    }

    fun kick(sessionId: String) {
        viewModelScope.launch {
            loading = true
            error = null
            when (val result = repository.revokeSession(sessionId)) {
                is ApiResult.Ok -> {
                    events.send(AccountEvent.Kicked)
                    if (repository.isInHome()) {
                        when (val list = repository.listSessions()) {
                            is ApiResult.Ok -> sessions = list.value.sessions
                            is ApiResult.Err -> error = messages.of(list.error)
                        }
                    }
                }
                is ApiResult.Err -> {
                    error = messages.of(result.error)
                    repository.signOutIfUnauthorized(result.error)
                }
            }
            loading = false
        }
    }

    fun logout() {
        viewModelScope.launch { repository.logout() }
    }
}

sealed interface AccountEvent {
    data object Kicked : AccountEvent
}
