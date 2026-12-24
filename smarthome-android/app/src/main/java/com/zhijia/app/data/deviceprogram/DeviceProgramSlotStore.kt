package com.zhijia.app.data.deviceprogram

import android.content.Context
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken

/**
 * 设备程序模式：本机持久化各槽位的连云身份，覆盖安装后仍可恢复（卸载清数据则无法恢复）。
 * 内容含 MQTT 密码，禁止写入日志。
 */
class DeviceProgramSlotStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val gson = Gson()

    fun load(): List<PersistedDeviceSlot> {
        val json = prefs.getString(KEY_SLOTS, null) ?: return emptyList()
        return runCatching {
            val type = object : TypeToken<List<PersistedDeviceSlot>>() {}.type
            gson.fromJson<List<PersistedDeviceSlot>>(json, type).orEmpty()
        }.getOrElse { emptyList() }
    }

    fun save(slots: List<SimulatedDeviceSlot>) {
        val records = slots.map { slot ->
            PersistedDeviceSlot(
                slotId = slot.id,
                typeWire = slot.type.wire,
                label = slot.label,
                cloudBundleJson = slot.cloudBundle?.toJson(),
                cloudLinked = slot.cloudLinked,
            )
        }
        prefs.edit().putString(KEY_SLOTS, gson.toJson(records)).apply()
    }

    fun clear() {
        prefs.edit().remove(KEY_SLOTS).apply()
    }

    data class PersistedDeviceSlot(
        val slotId: String,
        val typeWire: String,
        val label: String,
        val cloudBundleJson: String?,
        val cloudLinked: Boolean = false,
    )

    private companion object {
        const val PREFS_NAME = "zhijia_device_program_slots"
        const val KEY_SLOTS = "slots"
    }
}