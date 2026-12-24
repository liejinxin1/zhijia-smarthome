package com.zhijia.app.data.deviceprogram

/**
 * 设备程序「一键重置」：经已有 MQTT event 主题上报，由真云桥接识别后仅对 dp-* 解绑。
 * 与控制端用户解绑（step-up）无关，真实设备不会发送该事件。
 */
object DeviceProgramSelfReset {
    const val MQTT_EVENT_WIRE = "device_program_self_reset"
}