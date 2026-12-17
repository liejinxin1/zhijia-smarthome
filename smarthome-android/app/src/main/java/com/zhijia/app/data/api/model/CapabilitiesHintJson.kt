package com.zhijia.app.data.api.model

import com.google.gson.JsonDeserializationContext
import com.google.gson.JsonDeserializer
import com.google.gson.JsonElement
import com.google.gson.JsonParseException
import java.lang.reflect.Type

/**
 * 假云 discoverable 的 `capabilities_hint` 可能是 object map 或 string 数组；解析失败时降级为空 map，不拖垮整表。
 */
fun parseCapabilitiesHint(element: JsonElement?): Map<String, Any?>? {
    if (element == null || element.isJsonNull) return null
    return runCatching {
        when {
            element.isJsonObject -> jsonObjectToMap(element.asJsonObject)
            element.isJsonArray -> {
                element.asJsonArray.mapNotNull { item ->
                    if (item.isJsonPrimitive && item.asJsonPrimitive.isString) {
                        item.asString.trim().takeIf { it.isNotEmpty() }
                    } else {
                        null
                    }
                }.associateWith { true }
            }
            element.isJsonPrimitive && element.asJsonPrimitive.isString -> {
                val key = element.asString.trim()
                if (key.isEmpty()) emptyMap() else mapOf(key to true)
            }
            else -> emptyMap()
        }
    }.getOrDefault(emptyMap())
}

private fun jsonObjectToMap(obj: com.google.gson.JsonObject): Map<String, Any?> {
    val out = linkedMapOf<String, Any?>()
    for ((key, value) in obj.entrySet()) {
        out[key] = when {
            value.isJsonNull -> null
            value.isJsonPrimitive -> {
                val p = value.asJsonPrimitive
                when {
                    p.isBoolean -> p.asBoolean
                    p.isNumber -> p.asNumber
                    else -> p.asString
                }
            }
            value.isJsonArray -> value.asJsonArray.map { it.toString() }
            else -> value.toString()
        }
    }
    return out
}

class CapabilitiesHintDeserializer : JsonDeserializer<Map<String, Any?>?> {
    override fun deserialize(
        json: JsonElement?,
        typeOfT: Type?,
        context: JsonDeserializationContext?,
    ): Map<String, Any?>? = parseCapabilitiesHint(json)

    companion object {
        /** Gson 在单字段失败时可能抛异常；注册为 fallback 时仍走 [parseCapabilitiesHint]。 */
        fun safeDeserialize(json: JsonElement?): Map<String, Any?>? =
            try {
                parseCapabilitiesHint(json)
            } catch (_: JsonParseException) {
                emptyMap()
            }
    }
}
