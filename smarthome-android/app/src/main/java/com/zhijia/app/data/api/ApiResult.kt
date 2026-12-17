package com.zhijia.app.data.api

data class ApiError(
    val code: String,
    val message: String,
    val httpStatus: Int,
    val details: Map<String, Any?> = emptyMap(),
) {
    fun retryAfterSeconds(): Int? {
        val raw = details["retry_after"] ?: return null
        return when (raw) {
            is Number -> raw.toInt()
            is String -> raw.toIntOrNull()
            else -> null
        }
    }
}

sealed class ApiResult<out T> {
    data class Ok<T>(val value: T) : ApiResult<T>()
    data class Err(val error: ApiError) : ApiResult<Nothing>()
}

fun apiError(
    code: String,
    httpStatus: Int,
    details: Map<String, Any?> = emptyMap(),
    message: String = code,
): ApiError = ApiError(code, message, httpStatus, details)
