package com.zhijia.app.data.deviceprogram.mqtt

/**
 * 解析云端 lifecycle removed 消息中的设备 id（兼容 Python snake_case 与 Java 驼峰）。
 */
object DeviceLifecycleIds {
    fun removedDeviceId(map: Map<String, Any?>): String? {
        listOf(
            "targetDeviceId",
            "target_device_id",
            "sourceDeviceId",
            "source_device_id",
        ).forEach { key ->
            map[key]?.toString()?.takeIf { it.isNotBlank() }?.let { return it }
        }
        @Suppress("UNCHECKED_CAST")
        val payload = map["payload"] as? Map<String, Any?>
        if (payload != null) {
            listOf("deviceId", "device_id").forEach { key ->
                payload[key]?.toString()?.takeIf { it.isNotBlank() }?.let { return it }
            }
        }
        return null
    }
}