package com.zhijia.app.data.session

import android.content.Context
import android.os.Build
import java.util.UUID

interface DeviceIdentity {
    val deviceId: String
    val deviceName: String
}

class AndroidDeviceIdentity(context: Context) : DeviceIdentity {
    private val prefs = context.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    override val deviceId: String = prefs.getString(KEY, null) ?: UUID.randomUUID().toString().also { created ->
        prefs.edit().putString(KEY, created).apply()
    }

    override val deviceName: String = listOf(Build.MANUFACTURER, Build.MODEL)
        .map { it.trim() }
        .filter { it.isNotEmpty() && !it.equals("unknown", ignoreCase = true) }
        .distinct()
        .joinToString(" ")
        .ifBlank { "Android" }

    private companion object {
        const val FILE = "zhijia_install"
        const val KEY = "device_id"
    }
}
