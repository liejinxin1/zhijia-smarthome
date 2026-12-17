package com.zhijia.app.data.deviceprogram

import android.content.Context

/**
 * 持久化保存用户原始系统蓝牙名，避免进程重启后把「智家设备-…」误当成原名。
 */
class BluetoothNameStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    /** 在改名为设备广播名之前调用：仅当当前名不是智家前缀且尚未保存过时写入。 */
    fun rememberOriginalIfNeeded(currentAdapterName: String?) {
        val name = currentAdapterName?.trim().orEmpty()
        if (name.isEmpty()) return
        if (name.startsWith(ZhijiaBleProtocol.ADVERTISE_NAME_PREFIX)) return
        if (DeviceProgramType.supportedTypes.any { name == it.displayName }) return
        if (prefs.contains(KEY_ORIGINAL)) return
        prefs.edit().putString(KEY_ORIGINAL, name).apply()
    }

    fun originalName(): String? = prefs.getString(KEY_ORIGINAL, null)?.takeIf { it.isNotBlank() }

    fun clearOriginal() {
        prefs.edit().remove(KEY_ORIGINAL).apply()
    }

    private companion object {
        const val FILE = "zhijia_bt_name"
        const val KEY_ORIGINAL = "original_adapter_name"
    }
}