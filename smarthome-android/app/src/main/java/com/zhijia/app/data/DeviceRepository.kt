package com.zhijia.app.data

import com.zhijia.app.data.model.Device

/**
 * 设备数据入口。
 *
 * 壳工程由 [com.zhijia.app.data.mock.MockDeviceRepository] 返回本地示例。
 * 接入「智家架构」时，在这里扩展读取方式（例如 `suspend fun refresh()` 或 `Flow<List<Device>>`），
 * 用网络实现替换 mock，界面不要直接写协议。
 *
 * 登录、会话和家庭不走这里，见 data/api 与 data/session。
 */
interface DeviceRepository {
    fun loadDevices(): List<Device>
}
