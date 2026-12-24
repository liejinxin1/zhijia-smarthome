package com.zhijia.app.data.lab

/**
 * Wave1 实验室：HTTP listDevices 常不带 online，在线以 MQTT state 的 `online` 为准（连接可用时）。
 */
fun Map<String, Any?>.onlineFromMqttFields(): Boolean? {
    if (!containsKey("online")) return null
    return when (val value = this["online"]) {
        is Boolean -> value
        is Number -> value.toInt() != 0
        is String -> value.equals("true", ignoreCase = true) || value == "1"
        else -> null
    }
}

fun resolveLabDeviceOnline(
    httpOnline: Boolean,
    labMode: Boolean,
    mqttConnected: Boolean,
    mqttFields: Map<String, Any?>?,
): Boolean {
    if (labMode && mqttConnected) {
        // 实验室 App 已订阅 MQTT：以 retain state 为准，避免 HTTP/DB 残留 online=true。
        mqttFields?.onlineFromMqttFields()?.let { return it }
        return false
    }
    return httpOnline
}
