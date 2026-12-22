package com.zhijia.app.data.storage

import android.content.Context
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import com.zhijia.app.data.model.SceneIcon
import java.util.UUID

/**
 * 用户创建的场景记录，仅保存在本机 SharedPreferences，按家庭 id 分桶。
 * 第一期不上云；deviceActions 的 key 为云端设备 id，value 为场景执行时希望的开关状态。
 */
data class SavedSceneRecord(
    val id: String,
    val name: String,
    val icon: SceneIcon,
    val deviceActions: Map<String, Boolean>,
)

interface HomeSceneStore {
    fun list(homeId: String): List<SavedSceneRecord>
    fun add(homeId: String, scene: SavedSceneRecord): Boolean
}

class PreferencesHomeSceneStore(
    context: Context,
    private val gson: Gson = Gson(),
) : HomeSceneStore {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    override fun list(homeId: String): List<SavedSceneRecord> {
        val json = prefs.getString(homeKey(homeId), null) ?: return emptyList()
        return try {
            val type = object : TypeToken<List<SavedSceneWire>>() {}.type
            val wires: List<SavedSceneWire>? = gson.fromJson(json, type)
            wires.orEmpty().mapNotNull { it.toRecord() }
        } catch (_: Exception) {
            emptyList()
        }
    }

    override fun add(homeId: String, scene: SavedSceneRecord): Boolean {
        val trimmed = scene.name.trim()
        if (trimmed.isEmpty()) return false
        val current = list(homeId).toMutableList()
        current.add(scene.copy(name = trimmed))
        save(homeId, current)
        return true
    }

    private fun save(homeId: String, scenes: List<SavedSceneRecord>) {
        val wires = scenes.map { SavedSceneWire.from(it) }
        prefs.edit().putString(homeKey(homeId), gson.toJson(wires)).apply()
    }

    /** Gson 友好结构，避免枚举序列化细节耦合 UI 模型。 */
    private data class SavedSceneWire(
        val id: String,
        val name: String,
        val iconWire: String,
        val deviceActions: Map<String, Boolean>,
    ) {
        fun toRecord(): SavedSceneRecord? {
            val icon = SceneIcon.fromWire(iconWire) ?: return null
            return SavedSceneRecord(id, name, icon, deviceActions)
        }

        companion object {
            fun from(record: SavedSceneRecord) = SavedSceneWire(
                id = record.id,
                name = record.name,
                iconWire = record.icon.wire,
                deviceActions = record.deviceActions,
            )
        }
    }

    private companion object {
        const val PREFS_NAME = "zhijia_home_scenes"
        fun homeKey(homeId: String) = "scenes_$homeId"
    }
}

/** 创建场景时生成新 id。 */
fun newHomeSceneId(): String = "scene-${UUID.randomUUID()}"