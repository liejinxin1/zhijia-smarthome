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
    if (httpOnline) return true
    if (!labMode || !mqttConnected) return false
    return mqttFields?.onlineFromMqttFields() == true
}
