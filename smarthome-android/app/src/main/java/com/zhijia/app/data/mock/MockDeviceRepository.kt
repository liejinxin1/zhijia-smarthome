package com.zhijia.app.data.mock

import com.zhijia.app.data.DeviceRepository
import com.zhijia.app.data.model.Device
import com.zhijia.app.data.model.DeviceKind

class MockDeviceRepository : DeviceRepository {
    override fun loadDevices(): List<Device> = listOf(
        Device(
            id = "light-living",
            name = "客厅主灯",
            room = "客厅",
            kind = DeviceKind.Light,
            online = true,
            isOn = true,
        ),
        Device(
            id = "light-dining",
            name = "餐厅筒灯",
            room = "餐厅",
            kind = DeviceKind.Light,
            online = true,
            isOn = false,
        ),
        Device(
            id = "ac-master",
            name = "主卧空调",
            room = "主卧",
            kind = DeviceKind.AirConditioner,
            online = true,
            isOn = true,
        ),
        Device(
            id = "curtain-living",
            name = "客厅窗帘",
            room = "客厅",
            kind = DeviceKind.Curtain,
            online = true,
            isOn = false,
        ),
        Device(
            id = "sensor-entry",
            name = "玄关人体传感器",
            room = "玄关",
            kind = DeviceKind.Sensor,
            online = false,
            isOn = false,
        ),
        Device(
            id = "outlet-balcony",
            name = "阳台插座",
            room = "阳台",
            kind = DeviceKind.Outlet,
            online = true,
            isOn = true,
        ),
    )
}
