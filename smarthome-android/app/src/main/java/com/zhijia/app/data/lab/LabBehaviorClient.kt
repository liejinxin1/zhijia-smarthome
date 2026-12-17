package com.zhijia.app.data.lab

import android.util.Log
import com.google.gson.annotations.SerializedName
import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request

/**
 * 读取 Wave0 注入的 fake-device BEHAVIOR（非 App 内 Outcome chip）。
 * 合同：`GET {apiBase}lab/device-behavior` → `{ "behavior": "normal|timeout|claim_denied|reject" }`
 */
class LabBehaviorClient(
    private val apiBaseUrl: () -> String,
    private val client: OkHttpClient = defaultClient(),
) {
    suspend fun fetchDeviceBehavior(): LabDeviceBehavior = withContext(Dispatchers.IO) {
        val base = apiBaseUrl().trimEnd('/')
        for (path in CANDIDATE_PATHS) {
            val url = "$base/$path"
            runCatching {
                val request = Request.Builder().url(url).get().build()
                client.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) return@runCatching null
                    val body = response.body()?.string().orEmpty()
                    parseBody(body)
                }
            }.getOrNull()?.let { behavior ->
                if (behavior != LabDeviceBehavior.Normal) {
                    Log.i(TAG, "lab behavior=$behavior from $path")
                }
                return@withContext behavior
            }
        }
        LabDeviceBehavior.Normal
    }

    private fun parseBody(body: String): LabDeviceBehavior? {
        if (body.isBlank()) return null
        return runCatching {
            val wire = com.google.gson.Gson().fromJson(body, BehaviorWire::class.java)
            LabDeviceBehavior.parseWire(wire.behavior ?: wire.deviceBehavior)
        }.getOrNull()
    }

    private data class BehaviorWire(
        @SerializedName("behavior") val behavior: String? = null,
        @SerializedName("device_behavior") val deviceBehavior: String? = null,
    )

    private companion object {
        const val TAG = "LabBehavior"
        val CANDIDATE_PATHS = listOf(
            "lab/device-behavior",
            "debug/device-behavior",
        )

        fun defaultClient(): OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(3, TimeUnit.SECONDS)
            .readTimeout(3, TimeUnit.SECONDS)
            .build()
    }
}
