package com.zhijia.app.ui.deviceprogram

/** 设备模式顶部提示（成功/说明与错误分开展示） */
data class DeviceProgramStatus(
    val text: String,
    val kind: Kind,
) {
    enum class Kind { Info, Success, Error }
}