package com.zhijia.app.data.model

enum class DeviceKind {
    Light,
    AirConditioner,
    Curtain,
    Sensor,
    Outlet,
}

data class Device(
    val id: String,
    val name: String,
    val room: String,
    val kind: DeviceKind,
    val online: Boolean,
    val isOn: Boolean,
)
