package com.zhijia.app.data.device

import com.zhijia.app.data.api.model.CloudDevice

/**
 * 首页列表与详情页共用的开关状态字段合并。
 *
 * 顺序（后写覆盖前写）：
 * 1. 详情探测写入的本地影子（可能早于本次列表刷新）；
 * 2. 列表/详情接口的 capabilities（云端快照，列表每次 refresh 更新）；
 * 3. MQTT 实时字段（设备 retain state，有则视为最新）。
 */
object DevicePowerState {
    fun mergeLiveFields(
        cloudCapabilities: Map<String, Any?>? = null,
        shadow: Map<String, Any?>? = null,
        mqttFields: Map<String, Any?>? = null,
    ): Map<String, Any?> {
        val merged = mutableMapOf<String, Any?>()
        shadow?.let { merged.putAll(it) }
        cloudCapabilities?.let { merged.putAll(it) }
        mqttFields?.let { merged.putAll(it) }
        merged["target_temp"]?.let { merged["target_temperature"] = it }
        merged["target_temperature"]?.let { merged["target_temp"] = it }
        return merged
    }

    fun isAirConditioner(device: CloudDevice, mergedFields: Map<String, Any?>): Boolean {
        val id = device.id.lowercase()
        if (id.startsWith("ac-") || id.startsWith("air")) return true
        val model = device.model.orEmpty()
        if (id.startsWith("dp-") && model.contains("AC", ignoreCase = true)) return true
        val lowerModel = model.lowercase()
        if (lowerModel.contains("zh-ac") || lowerModel.contains("aircon")) return true
        return mergedFields.containsKey("target_temp") || mergedFields.containsKey("target_temperature")
    }

    /** 空调以 power 为准，其它品类优先 on，避免 MQTT 里残留的 on=false 盖住 power=true。 */
    fun powerOn(device: CloudDevice, mergedFields: Map<String, Any?>): Boolean {
        val raw = if (isAirConditioner(device, mergedFields)) {
            mergedFields["power"] ?: mergedFields["on"]
        } else {
            mergedFields["on"] ?: mergedFields["power"]
        }
        return raw == true || raw.toString().equals("true", ignoreCase = true) || raw == 1.0 || raw == 1
    }
}