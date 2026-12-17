package com.zhijia.app.data.storage

import android.content.Context
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import com.zhijia.app.data.api.model.CloudDevice

interface DeviceCacheStore {
    fun loadDevices(homeId: String): List<CloudDevice>
    fun saveDevices(homeId: String, devices: List<CloudDevice>)
    fun removeDevice(homeId: String, deviceId: String)
    fun clear(homeId: String)
}

class InMemoryDeviceCacheStore : DeviceCacheStore {
    private val data = mutableMapOf<String, List<CloudDevice>>()

    override fun loadDevices(homeId: String): List<CloudDevice> = data[homeId].orEmpty()

    override fun saveDevices(homeId: String, devices: List<CloudDevice>) {
        data[homeId] = devices
    }

    override fun removeDevice(homeId: String, deviceId: String) {
        val current = data[homeId].orEmpty().toMutableList()
        current.removeAll { it.id == deviceId }
        data[homeId] = current
    }

    override fun clear(homeId: String) {
        data.remove(homeId)
    }
}

class PreferencesDeviceCacheStore(
    context: Context,
    private val gson: Gson = Gson(),
) : DeviceCacheStore {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    override fun loadDevices(homeId: String): List<CloudDevice> {
        val json = prefs.getString(homeKey(homeId), null) ?: return emptyList()
        return try {
            val type = object : TypeToken<List<CloudDevice>>() {}.type
            gson.fromJson<List<CloudDevice>>(json, type).orEmpty()
        } catch (_: Exception) {
            emptyList()
        }
    }

    override fun saveDevices(homeId: String, devices: List<CloudDevice>) {
        val json = gson.toJson(devices)
        prefs.edit().putString(homeKey(homeId), json).apply()
    }

    override fun removeDevice(homeId: String, deviceId: String) {
        val current = loadDevices(homeId).toMutableList()
        if (current.removeAll { it.id == deviceId }) {
            saveDevices(homeId, current)
        }
    }

    override fun clear(homeId: String) {
        prefs.edit().remove(homeKey(homeId)).apply()
    }

    private companion object {
        const val PREFS_NAME = "zhijia_device_cache"
        fun homeKey(homeId: String) = "devices_$homeId"
    }
}

