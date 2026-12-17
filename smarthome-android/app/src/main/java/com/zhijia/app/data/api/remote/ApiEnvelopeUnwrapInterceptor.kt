package com.zhijia.app.data.api.remote

import com.google.gson.JsonParser
import okhttp3.Interceptor
import okhttp3.MediaType
import okhttp3.Response
import okhttp3.ResponseBody

internal class ApiEnvelopeUnwrapInterceptor : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val response = chain.proceed(chain.request())
        val body = response.body() ?: return response
        val contentType = body.contentType()
        val raw = body.string()
        if (raw.isBlank()) return response

        val root = runCatching { JsonParser.parseString(raw).asJsonObject }.getOrNull()
            ?: return rebuild(response, raw, contentType)

        if (!root.has("code") || !root.get("code").isJsonPrimitive) {
            return rebuild(response, raw, contentType)
        }

        val bizCode = runCatching { root.get("code").asInt }.getOrNull()
            ?: return rebuild(response, raw, contentType)

        val message = root.get("message")?.takeUnless { it.isJsonNull }?.asString ?: ""

        if (bizCode != 0) {
            val legacyError = """{"error":{"code":"$bizCode","message":${jsonString(message)}}}"""
            val httpCode = if (response.code() in 200..299) 400 else response.code()
            return response.newBuilder()
                .code(httpCode)
                .body(ResponseBody.create(JSON, legacyError))
                .build()
        }

        val data = root.get("data")
        val unwrapped = when {
            data == null || data.isJsonNull -> "{}"
            data.isJsonObject || data.isJsonArray -> data.toString()
            else -> """{"value":${data}}"""
        }
        return rebuild(response, unwrapped, contentType)
    }

    private fun rebuild(response: Response, body: String, contentType: MediaType?): Response =
        response.newBuilder()
            .body(ResponseBody.create(contentType ?: JSON, body))
            .build()

    private fun jsonString(text: String): String {
        val escaped = text.replace("\\", "\\\\").replace("\"", "\\\"")
        return "\"$escaped\""
    }

    companion object {
        private val JSON: MediaType = MediaType.parse("application/json; charset=utf-8")!!
    }
}