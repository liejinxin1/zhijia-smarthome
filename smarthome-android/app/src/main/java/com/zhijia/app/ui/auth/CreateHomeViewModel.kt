package com.zhijia.app.ui.auth

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.zhijia.app.data.api.ApiResult
import com.zhijia.app.data.api.apiError
import com.zhijia.app.data.auth.CreateHomeRepository
import com.zhijia.app.ui.UserMessages
import kotlinx.coroutines.launch

class CreateHomeViewModel(
    private val repository: CreateHomeRepository,
    private val messages: UserMessages,
) : ViewModel() {
    var name by mutableStateOf("")
    var loading by mutableStateOf(false)
    var error by mutableStateOf<String?>(null)

    fun onName(value: String) {
        name = value.take(40)
        error = null
    }

    fun create() {
        val trimmed = name.trim()
        if (trimmed.isEmpty() || trimmed.length > 40) {
            error = messages.of(apiError("invalid_request", 400))
            return
        }
        viewModelScope.launch {
            loading = true
            error = null
            when (val result = repository.createHome(trimmed)) {
                is ApiResult.Ok -> Unit
                is ApiResult.Err -> error = messages.of(result.error)
            }
            loading = false
        }
    }

    fun logout() {
        viewModelScope.launch { repository.logout() }
    }
}
