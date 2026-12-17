package com.zhijia.app.data.storage

import android.content.Context
import com.google.gson.Gson

data class PersistedPresentation(
    val name: String? = null,
    val room: String? = null,
    val shadow: Map<String, Any?>? = null,
    val cloudDependent: Boolean? = null,
    val suggestGateway: Boolean? = null,
)

interface DevicePresentationStore {
    fun loadAll(homeId: String): Map<String, PersistedPresentation>
    fun save(homeId: String, deviceId: String, presentation: PersistedPresentation)
    fun remove(homeId: String, deviceId: String)
    fun clear(homeId: String)
    fun clearAll()
}

class InMemoryDevicePresentationStore : DevicePresentationStore {
    private val data = mutableMapOf<String, MutableMap<String, PersistedPresentation>>()

    override fun loadAll(homeId: String): Map<String, PersistedPresentation> {
        val h = normalizeHome(homeId)
        return data[h]?.toMap().orEmpty()
    }

    override fun save(homeId: String, deviceId: String, presentation: PersistedPresentation) {
        val h = normalizeHome(homeId)
        val homeMap = data.getOrPut(h) { mutableMapOf() }
        homeMap[deviceId] = presentation
    }

    override fun remove(homeId: String, deviceId: String) {
        val h = normalizeHome(homeId)
        data[h]?.remove(deviceId)
    }

    override fun clear(homeId: String) {
        val h = normalizeHome(homeId)
        data.remove(h)
    }

    override fun clearAll() {
        data.clear()
    }

    private fun normalizeHome(homeId: String): String = homeId.ifBlank { "default" }
}

class PreferencesDevicePresentationStore(
    context: Context,
    private val gson: Gson = Gson(),
) : DevicePresentationStore {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    override fun loadAll(homeId: String): Map<String, PersistedPresentation> {
        val prefix = makePrefix(homeId)
        val all = prefs.all
        val result = mutableMapOf<String, PersistedPresentation>()
        for ((key, value) in all) {
            if (key.startsWith(prefix) && value is String) {
                val deviceId = key.removePrefix(prefix)
                try {
                    val p: PersistedPresentation? = gson.fromJson(value, PersistedPresentation::class.java)
                    if (p != null) {
                        result[deviceId] = p
                    }
                } catch (_: Exception) {
                }
            }
        }
        return result
    }

    override fun save(homeId: String, deviceId: String, presentation: PersistedPresentation) {
        val json = gson.toJson(presentation)
        val key = makeKey(homeId, deviceId)
        prefs.edit().putString(key, json).apply()
    }

    override fun remove(homeId: String, deviceId: String) {
        val key = makeKey(homeId, deviceId)
        prefs.edit().remove(key).apply()
    }

    override fun clear(homeId: String) {
        val prefix = makePrefix(homeId)
        val editor = prefs.edit()
        for (key in prefs.all.keys) {
            if (key.startsWith(prefix)) {
                editor.remove(key)
            }
        }
        editor.apply()
    }

    override fun clearAll() {
        prefs.edit().clear().apply()
    }

    private companion object {
        const val PREFS_NAME = "zhijia_device_presentation"
        fun makePrefix(homeId: String) = "p_${homeId.ifBlank { "default" }}_"
        fun makeKey(homeId: String, deviceId: String) = "${makePrefix(homeId)}$deviceId"
    }
}
