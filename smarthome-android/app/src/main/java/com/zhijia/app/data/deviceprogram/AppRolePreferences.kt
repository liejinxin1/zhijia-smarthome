package com.zhijia.app.data.deviceprogram

import android.content.Context

/**
 * 记住本机是「正常智家控制端」还是「设备程序模式」。重启后仍生效；可从实验室入口退出。
 */
class AppRolePreferences(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    fun currentRole(): AppRole =
        AppRole.fromWire(prefs.getString(KEY_ROLE, AppRole.Controller.wire)) ?: AppRole.Controller

    fun setRole(role: AppRole) {
        prefs.edit().putString(KEY_ROLE, role.wire).apply()
    }

    fun selectedDeviceType(): DeviceProgramType =
        DeviceProgramType.fromWire(
            prefs.getString(KEY_DEVICE_TYPE, DeviceProgramType.Light.wire) ?: DeviceProgramType.Light.wire,
        ) ?: DeviceProgramType.Light

    fun setSelectedDeviceType(type: DeviceProgramType) {
        prefs.edit().putString(KEY_DEVICE_TYPE, type.wire).apply()
    }

    private companion object {
        const val FILE = "zhijia_app_role"
        const val KEY_ROLE = "role"
        const val KEY_DEVICE_TYPE = "device_type"
    }
}

enum class AppRole(val wire: String) {
    /** 默认：登录、首页、配网等 */
    Controller("controller"),

    /** 设备程序：不要求登录，本机扮演 BLE 外设 */
    DeviceProgram("device_program"),
    ;

    companion object {
        fun fromWire(value: String?): AppRole? = entries.find { it.wire == value }
    }
}