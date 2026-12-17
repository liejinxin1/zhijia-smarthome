package com.zhijia.app.data.lab

import com.zhijia.app.data.api.ApiResult
import com.zhijia.app.data.api.CommissioningApi
import com.zhijia.app.data.api.model.SessionStatusResponse
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.delay

/**
 * App 接实验室下，由 Wave0 BEHAVIOR 驱动的配网结果（与 Outcome chip 并行存在）。
 */
object LabCommissioning {

    suspend fun pollSessionForLabFailure(
        commissioning: CommissioningApi,
        accessToken: String,
        homeId: String,
        sessionId: String,
        maxWaitMs: Long = 20_000L,
        pollMs: Long = 400L,
    ): SessionStatusResponse? {
        val deadline = System.currentTimeMillis() + maxWaitMs
        while (System.currentTimeMillis() < deadline) {
            when (val status = commissioning.getSession(accessToken, homeId, sessionId)) {
                is ApiResult.Ok -> {
                    val value = status.value
                    if (isLabFailure(value)) return value
                    if (value.status == "succeeded" || value.status == "cancelled") return value
                }
                is ApiResult.Err -> Unit
            }
            delay(pollMs)
        }
        return null
    }

    fun isLabFailure(status: SessionStatusResponse): Boolean {
        if (status.status == "failed" || status.status == "expired") return true
        val code = status.errorCode?.lowercase().orEmpty()
        return code.contains("timeout") || code.contains("commission_timeout")
    }

    suspend fun triggerLabDrive(
        apiBaseUrl: String,
        accessToken: String,
        homeId: String,
        sessionId: String,
    ) {
        val base = apiBaseUrl.trimEnd('/')
        val paths = listOf(
            "lab/commissioning/sessions/$sessionId/drive",
            "homes/$homeId/commissioning/sessions/$sessionId/drive",
        )
        for (path in paths) {
            val url = URL("$base/$path")
            runCatching {
                val connection = (url.openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"
                    doOutput = true
                    setRequestProperty("Authorization", "Bearer $accessToken")
                    setRequestProperty("Content-Type", "application/json")
                    outputStream.use { it.write("{}".toByteArray()) }
                    connectTimeout = 5_000
                    readTimeout = 15_000
                }
                connection.inputStream.close()
                connection.disconnect()
            }
        }
    }

    fun failureMessage(behavior: LabDeviceBehavior, status: SessionStatusResponse?): String {
        return when {
            status?.errorCode?.contains("timeout", ignoreCase = true) == true ->
                "实验室假设备 BEHAVIOR=timeout：绑定超时，请改回 normal 后重试。"
            behavior == LabDeviceBehavior.Timeout ->
                "实验室假设备 BEHAVIOR=timeout：等待设备应答超时，可重试或取消。"
            else -> "实验室配网失败，请重试。"
        }
    }
}
