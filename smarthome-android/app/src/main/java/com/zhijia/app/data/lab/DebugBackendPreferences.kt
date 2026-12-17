package com.zhijia.app.data.lab

import android.content.Context
import com.zhijia.app.BuildConfig

/**
 * App 接实验室（Wave1）：Debug 后端模式与 Wave0 HTTP/MQTT 端口。
 * 默认 Debug 包走 App 接实验室；[BuildConfig.USE_MOCK_API] 仍保留作 Gradle 兜底说明。
 */
enum class BackendMode {
    /** 内建 MockBackend + MockCommissioning，离线 / CI 验收。 */
    MOCK_BUILTIN,

    /** App 接实验室（Wave1）：Retrofit + MQTT，对接本机实验室（Wave0）。 */
    LOCAL_FAKE_CLOUD,
}

class DebugBackendPreferences(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    fun getMode(): BackendMode {
        val raw = prefs.getString(KEY_MODE, null)
        if (raw != null) {
            return runCatching { BackendMode.valueOf(raw) }.getOrDefault(defaultMode())
        }
        return defaultMode()
    }

    fun setMode(mode: BackendMode) {
        prefs.edit().putString(KEY_MODE, mode.name).apply()
    }

    fun getHttpPort(): Int {
        val default = when (getMode()) {
            BackendMode.LOCAL_FAKE_CLOUD -> DEFAULT_HTTP_PORT_REAL_CLOUD
            BackendMode.MOCK_BUILTIN -> DEFAULT_HTTP_PORT_LAB_LEGACY
        }
        return prefs.getInt(KEY_HTTP_PORT, default).coerceIn(1, 65535)
    }

    /** 用户是否在设置里保存过 HTTP 端口（保存后不会随版本默认变更自动改写）。 */
    fun hasUserSavedHttpPort(): Boolean = prefs.contains(KEY_HTTP_PORT)

    fun setHttpPort(port: Int) {
        prefs.edit().putInt(KEY_HTTP_PORT, port.coerceIn(1, 65535)).apply()
    }

    fun getMqttPort(): Int = prefs.getInt(KEY_MQTT_PORT, DEFAULT_MQTT_PORT).coerceIn(1, 65535)

    fun setMqttPort(port: Int) {
        prefs.edit().putInt(KEY_MQTT_PORT, port.coerceIn(1, 65535)).apply()
    }

    /** 用户是否在设置里保存过非空宿主机（真机配网必须显式配置）。 */
    fun readStoredLabHostOrNull(): String? =
        prefs.getString(KEY_LAB_HOST, null)?.trim()?.takeIf { it.isNotEmpty() }

    /** 实验室 HTTP/MQTT 宿主机。未配置时回退 [DEFAULT_LAB_HOST]（仅供模拟器/已默认场景；真机配网见 [LabProvisioningEndpoint]）。 */
    fun getLabHost(): String = readStoredLabHostOrNull() ?: DEFAULT_LAB_HOST

    fun setLabHost(host: String) {
        prefs.edit().putString(KEY_LAB_HOST, host.trim()).apply()
    }

    fun usesBuiltInMock(): Boolean = getMode() == BackendMode.MOCK_BUILTIN

    fun usesLocalFakeCloud(): Boolean = getMode() == BackendMode.LOCAL_FAKE_CLOUD

    fun apiBaseUrl(): String = LabEndpoints.httpBaseUrl(getHttpPort(), getLabHost())

    fun mqttBrokerUrl(): String = LabEndpoints.mqttBrokerUrl(getMqttPort(), getLabHost())

    private fun defaultMode(): BackendMode =
        if (BuildConfig.DEBUG) BackendMode.LOCAL_FAKE_CLOUD else BackendMode.MOCK_BUILTIN

    companion object {
        /** smarthome-lab Wave0 等旧实验室 HTTP 映射 */
        const val DEFAULT_HTTP_PORT_LAB_LEGACY = 8080
        /** smarthome-cloud docker-compose 默认 ${HTTP_PORT:-18080}:8000 */
        const val DEFAULT_HTTP_PORT_REAL_CLOUD = 18080
        /** 与 smarthome-cloud docker-compose 默认宿主机映射 ${MQTT_PORT:-1884}:1883 一致 */
        const val DEFAULT_MQTT_PORT = 1884
        const val DEFAULT_LAB_HOST = LabEndpoints.EMULATOR_HOST
        private const val FILE = "zhijia_debug_backend"
        private const val KEY_MODE = "backend_mode"
        private const val KEY_HTTP_PORT = "http_port"
        private const val KEY_MQTT_PORT = "mqtt_port"
        private const val KEY_LAB_HOST = "lab_host"
    }
}

object LabEndpoints {
    const val EMULATOR_HOST = "10.0.2.2"

    fun httpBaseUrl(port: Int, host: String = EMULATOR_HOST): String = "http://$host:$port/v1/"

    fun mqttBrokerUrl(port: Int, host: String = EMULATOR_HOST): String = "tcp://$host:$port"

    fun homeTopicFilter(homeId: String): String = "home/$homeId/#"

    fun deviceStateTopic(homeId: String, deviceId: String): String =
        "home/$homeId/device/$deviceId/state"

    fun deviceCmdTopic(homeId: String, deviceId: String): String =
        "home/$homeId/device/$deviceId/cmd"
}
