package com.zhijia.app.data.lab

import android.util.Log
import com.google.gson.JsonArray
import com.google.gson.JsonElement
import com.google.gson.JsonObject
import com.zhijia.app.data.api.ApiResult
import com.zhijia.app.data.api.CommissioningApi
import com.zhijia.app.data.api.model.DiscoverableDevice
import com.zhijia.app.data.api.model.parseCapabilitiesHint
import com.zhijia.app.data.provision.CommissionChannel
import com.zhijia.app.data.provision.MockDevice

data class LabDiscoverableEntry(
    val deviceId: String,
    val name: String,
    val deviceType: String,
    val channel: CommissionChannel,
    val model: String,
    val manufacturer: String,
    val matterCode: String? = null,
    val capabilities: Map<String, Any?> = emptyMap(),
    val suggestGateway: Boolean = false,
    val adapterHint: String? = null,
) {
    fun toMockDevice(): MockDevice = MockDevice(
        id = deviceId,
        name = name,
        channel = channel,
        matterCode = matterCode,
        model = model,
        manufacturer = manufacturer,
        suggestGateway = suggestGateway,
    )
}

fun DiscoverableDevice.toLabEntry(): LabDiscoverableEntry? {
    val stableId = id.trim()
    if (stableId.isEmpty()) return null
    val type = deviceType?.trim().orEmpty().ifBlank { inferTypeFromId(stableId) }
    return LabDiscoverableEntry(
        deviceId = stableId,
        name = name?.trim().orEmpty().ifBlank { stableId },
        deviceType = type,
        channel = inferChannel(type, stableId),
        model = model?.trim().orEmpty().ifBlank { defaultModel(type, stableId) },
        manufacturer = manufacturer?.trim().orEmpty().ifBlank { "Zhijia" },
        capabilities = capabilitiesHint.orEmpty(),
        suggestGateway = inferChannel(type, stableId) == CommissionChannel.Matter,
        adapterHint = adapterHint,
    )
}

/** App 接实验室：只读产品发现接口，缓存供 FakeCommissioner 渲染。 */
class LabDiscoverableStore(
    private val debugBackend: DebugBackendPreferences,
    private val commissioning: () -> CommissioningApi,
) {
    private val lock = Any()
    @Volatile
    private var entries: List<LabDiscoverableEntry> = emptyList()

    fun entriesFor(channel: CommissionChannel): List<LabDiscoverableEntry> =
        synchronized(lock) { entries.filter { it.channel == channel } }

    fun findById(id: String?): LabDiscoverableEntry? =
        id?.let { deviceId -> synchronized(lock) { entries.find { it.deviceId == deviceId } } }

    fun findByMatterHint(hint: String?, channel: CommissionChannel): LabDiscoverableEntry? {
        if (hint.isNullOrBlank()) return null
        return synchronized(lock) {
            entries.find { entry ->
                entry.channel == channel &&
                    (entry.matterCode == hint || entry.deviceId == hint)
            }
        }
    }

    fun invalidate() {
        synchronized(lock) { entries = emptyList() }
    }

    suspend fun refresh(accessToken: String, homeId: String): ApiResult<Int> {
        if (!debugBackend.usesLocalFakeCloud()) {
            invalidate()
            return ApiResult.Ok(0)
        }
        return when (val result = commissioning().listDiscoverableDevices(accessToken, homeId)) {
            is ApiResult.Err -> result
            is ApiResult.Ok -> {
                val mapped = result.value.devices.mapNotNull { it.toLabEntry() }
                synchronized(lock) { entries = mapped }
                Log.i(TAG, "discoverable devices=${mapped.size} home=$homeId")
                ApiResult.Ok(mapped.size)
            }
        }
    }

    private companion object {
        const val TAG = "LabDiscoverable"
    }
}

internal fun parseDiscoverablePayload(body: String): List<LabDiscoverableEntry> {
    if (body.isBlank()) return emptyList()
    val gson = com.google.gson.Gson()
    val root = runCatching { gson.fromJson(body, JsonElement::class.java) }.getOrNull() ?: return emptyList()
    val array = when {
        root.isJsonArray -> root.asJsonArray
        root.isJsonObject -> extractDevicesArray(root.asJsonObject)
        else -> null
    } ?: return emptyList()
    return array.mapNotNull { element -> element.asJsonObjectOrNull()?.toLegacyEntry() }
}

private fun extractDevicesArray(obj: JsonObject): JsonArray? {
    val el = obj.get("devices") ?: return null
    return if (el.isJsonArray) el.asJsonArray else null
}

private fun JsonElement.asJsonObjectOrNull(): JsonObject? =
    if (isJsonObject) asJsonObject else null

private fun JsonObject.toLegacyEntry(): LabDiscoverableEntry? {
    val deviceId = stringField("id", "deviceId", "device_id") ?: return null
    val name = stringField("name") ?: deviceId
    val type = stringField("device_type", "deviceType", "type").orEmpty()
    val capabilities = capabilitiesField("capabilities_hint", "capabilitiesHint", "capabilities").orEmpty()
    return LabDiscoverableEntry(
        deviceId = deviceId,
        name = name,
        deviceType = type.ifBlank { inferTypeFromId(deviceId) },
        channel = inferChannel(type, deviceId),
        model = stringField("model") ?: defaultModel(type, deviceId),
        manufacturer = stringField("manufacturer") ?: "Zhijia",
        capabilities = capabilities,
        adapterHint = stringField("adapter_hint", "adapterHint"),
    )
}

private fun JsonObject.stringField(vararg keys: String): String? {
    for (key in keys) {
        val el = get(key) ?: continue
        if (el.isJsonPrimitive && el.asJsonPrimitive.isString) {
            return el.asString.trim().takeIf { it.isNotEmpty() }
        }
    }
    return null
}

private fun JsonObject.capabilitiesField(vararg keys: String): Map<String, Any?>? {
    for (key in keys) {
        val el = get(key) ?: continue
        return parseCapabilitiesHint(el)
    }
    return null
}

@Suppress("UNCHECKED_CAST")
private fun JsonObject.objectField(vararg keys: String): Map<String, Any?>? {
    for (key in keys) {
        val el = get(key) ?: continue
        if (!el.isJsonObject) continue
        return com.google.gson.Gson().fromJson(el, Map::class.java) as Map<String, Any?>
    }
    return null
}

internal fun inferChannel(type: String, deviceId: String): CommissionChannel {
    val t = type.lowercase()
    val id = deviceId.lowercase()
    return when {
        t == "lock" || t.contains("door") || id.startsWith("lock-") -> CommissionChannel.Matter
        t == "gateway" || id.startsWith("gateway-") -> CommissionChannel.SoftAp
        else -> CommissionChannel.Ble
    }
}

internal fun inferTypeFromId(deviceId: String): String {
    val prefix = deviceId.substringBefore('-', deviceId)
    return prefix.ifBlank { "device" }
}

internal fun defaultModel(type: String, deviceId: String): String {
    val t = type.ifBlank { inferTypeFromId(deviceId) }.lowercase()
    return when {
        t.contains("lock") -> "Zhijia Lock"
        t.contains("light") || t.contains("bulb") -> "Zhijia Light"
        t.contains("ac") || t.contains("air") -> "Zhijia AC"
        t.contains("curtain") -> "Zhijia Curtain"
        t.contains("plug") || t.contains("switch") -> "Zhijia Switch"
        t.contains("sensor") -> "Zhijia Sensor"
        t.contains("gateway") -> "Zhijia Gateway"
        else -> "Zhijia Device"
    }
}
