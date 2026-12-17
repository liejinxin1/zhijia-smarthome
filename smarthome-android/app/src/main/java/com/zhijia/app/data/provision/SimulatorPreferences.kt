package com.zhijia.app.data.provision

import android.content.Context

/**
 * 模拟设备开关。没有真机时全链路靠它。默认开启。
 * W1 只读写这个开关；配网仍放到 W2。
 */
class SimulatorPreferences(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    fun isEnabled(): Boolean = prefs.getBoolean(KEY, true)

    fun setEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY, enabled).apply()
    }

    private companion object {
        const val FILE = "zhijia_simulator"
        const val KEY = "simulated_devices"
    }
}
