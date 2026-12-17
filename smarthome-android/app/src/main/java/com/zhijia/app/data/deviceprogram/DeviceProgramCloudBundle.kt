package com.zhijia.app.data.deviceprogram

import com.google.gson.Gson
import com.google.gson.annotations.SerializedName

/**
 * App 经蓝牙下发给设备程序的连云参数（不含 Wi-Fi 明文）。
 * MQTT 密码禁止写入日志；[toString] 已脱敏。
 */
data class DeviceProgramCloudBundle(
    @SerializedName("v") val version: Int = 1,
    @SerializedName("homeId") val homeId: String,
    @SerializedName("deviceId") val deviceId: String,
    @SerializedName("mqttHost") val mqttHost: String,
    @SerializedName("mqttPort") val mqttPort: Int,
    @SerializedName("mqttUsername") val mqttUsername: String,
    @SerializedName("mqttPassword") val mqttPassword: String,
    @SerializedName("deviceType") val deviceTypeWire: String,
) {
    fun toJson(): String = Gson().toJson(this)

    override fun toString(): String =
        "DeviceProgramCloudBundle(homeId=$homeId, deviceId=$deviceId, mqttHost=$mqttHost, mqttPort=$mqttPort, " +
            "mqttUsername=$mqttUsername, mqttPassword=***, deviceType=$deviceTypeWire)"

    companion object {
        fun fromJson(text: String): DeviceProgramCloudBundle? =
            runCatching { Gson().fromJson(text, DeviceProgramCloudBundle::class.java) }.getOrNull()
    }
}