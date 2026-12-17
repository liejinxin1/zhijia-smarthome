package com.zhijia.app.data.mock

import com.zhijia.app.data.DeviceRepository
import com.zhijia.app.data.model.Device

/** App 接实验室：首页只展示假云设备列表，不绑本地示例卡片。 */
class EmptyDeviceRepository : DeviceRepository {
    override fun loadDevices(): List<Device> = emptyList()
}
