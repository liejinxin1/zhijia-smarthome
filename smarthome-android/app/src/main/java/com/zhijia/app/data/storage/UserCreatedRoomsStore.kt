package com.zhijia.app.data.storage

import android.content.Context
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken

/** 用户通过「添加房间」入口创建的房间记录（与配网房间候选列表无关）。 */
data class UserCreatedRoomRecord(
    val name: String,
    /** drawable 资源 entry 名，例如 img_room_study */
    val photoAsset: String,
)

sealed class AddUserRoomResult {
    data object Ok : AddUserRoomResult()
    data object Duplicate : AddUserRoomResult()
    data object InvalidName : AddUserRoomResult()
}

interface UserCreatedRoomsStore {
    fun list(homeId: String): List<UserCreatedRoomRecord>
    fun add(homeId: String, room: UserCreatedRoomRecord): AddUserRoomResult
    fun photoAsset(homeId: String, roomName: String): String?
    fun contains(homeId: String, roomName: String): Boolean
}

class PreferencesUserCreatedRoomsStore(
    context: Context,
    private val gson: Gson = Gson(),
) : UserCreatedRoomsStore {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    override fun list(homeId: String): List<UserCreatedRoomRecord> {
        val json = prefs.getString(homeKey(homeId), null) ?: return emptyList()
        return try {
            val type = object : TypeToken<List<UserCreatedRoomRecord>>() {}.type
            gson.fromJson<List<UserCreatedRoomRecord>>(json, type).orEmpty()
        } catch (_: Exception) {
            emptyList()
        }
    }

    override fun add(homeId: String, room: UserCreatedRoomRecord): AddUserRoomResult {
        val trimmed = room.name.trim()
        if (trimmed.isEmpty()) return AddUserRoomResult.InvalidName
        val current = list(homeId).toMutableList()
        if (current.any { it.name == trimmed }) return AddUserRoomResult.Duplicate
        current.add(UserCreatedRoomRecord(name = trimmed, photoAsset = room.photoAsset))
        save(homeId, current)
        return AddUserRoomResult.Ok
    }

    override fun photoAsset(homeId: String, roomName: String): String? =
        list(homeId).firstOrNull { it.name == roomName.trim() }?.photoAsset

    override fun contains(homeId: String, roomName: String): Boolean =
        list(homeId).any { it.name == roomName.trim() }

    private fun save(homeId: String, rooms: List<UserCreatedRoomRecord>) {
        prefs.edit().putString(homeKey(homeId), gson.toJson(rooms)).apply()
    }

    private companion object {
        const val PREFS_NAME = "zhijia_user_created_rooms"
        fun homeKey(homeId: String) = "user_rooms_$homeId"
    }
}