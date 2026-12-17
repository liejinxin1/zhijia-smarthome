package com.zhijia.app.data.storage

import android.content.Context
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken

interface RoomStore {
    fun getRooms(homeId: String): List<String>
    fun addRoom(homeId: String, roomName: String): List<String>
    fun removeRoom(homeId: String, roomName: String): List<String>
}

class InMemoryRoomStore : RoomStore {
    private val data = mutableMapOf<String, MutableList<String>>()

    override fun getRooms(homeId: String): List<String> {
        return data[homeId] ?: DEFAULT_ROOMS
    }

    override fun addRoom(homeId: String, roomName: String): List<String> {
        val trimmed = roomName.trim()
        if (trimmed.isBlank()) return getRooms(homeId)
        val list = data.getOrPut(homeId) { DEFAULT_ROOMS.toMutableList() }
        if (!list.contains(trimmed)) {
            list.add(trimmed)
        }
        return list
    }

    override fun removeRoom(homeId: String, roomName: String): List<String> {
        val list = data.getOrPut(homeId) { DEFAULT_ROOMS.toMutableList() }
        list.remove(roomName.trim())
        return list
    }

    companion object {
        val DEFAULT_ROOMS = listOf("客厅", "主卧", "次卧", "厨房", "餐厅", "卫生间", "阳台", "玄关")
    }
}

class PreferencesRoomStore(
    context: Context,
    private val gson: Gson = Gson(),
) : RoomStore {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    override fun getRooms(homeId: String): List<String> {
        val json = prefs.getString(homeKey(homeId), null) ?: return InMemoryRoomStore.DEFAULT_ROOMS
        return try {
            val type = object : TypeToken<List<String>>() {}.type
            val list: List<String>? = gson.fromJson(json, type)
            if (list.isNullOrEmpty()) InMemoryRoomStore.DEFAULT_ROOMS else list
        } catch (_: Exception) {
            InMemoryRoomStore.DEFAULT_ROOMS
        }
    }

    override fun addRoom(homeId: String, roomName: String): List<String> {
        val trimmed = roomName.trim()
        if (trimmed.isBlank()) return getRooms(homeId)
        val current = getRooms(homeId).toMutableList()
        if (!current.contains(trimmed)) {
            current.add(trimmed)
            save(homeId, current)
        }
        return current
    }

    override fun removeRoom(homeId: String, roomName: String): List<String> {
        val current = getRooms(homeId).toMutableList()
        if (current.remove(roomName.trim())) {
            save(homeId, current)
        }
        return current
    }

    private fun save(homeId: String, rooms: List<String>) {
        val json = gson.toJson(rooms)
        prefs.edit().putString(homeKey(homeId), json).apply()
    }

    private companion object {
        const val PREFS_NAME = "zhijia_rooms"
        fun homeKey(homeId: String) = "rooms_$homeId"
    }
}

