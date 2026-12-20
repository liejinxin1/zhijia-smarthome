package com.zhijia.app.ui.rooms

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AcUnit
import androidx.compose.material.icons.filled.Air
import androidx.compose.material.icons.filled.Curtains
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Power
import androidx.compose.material.icons.filled.Sensors
import androidx.compose.ui.graphics.vector.ImageVector
import com.zhijia.app.data.api.model.CloudDevice
import com.zhijia.app.ui.home.cloudDeviceIcon

/** 根据设备 id、型号与能力字段解析展示用小图标（与首页常用设备卡一致扩展）。 */
fun cloudDeviceTypeIcon(device: CloudDevice): ImageVector {
    val id = device.id.lowercase()
    val model = device.model.orEmpty().lowercase()
    val nameHint = device.name.orEmpty().lowercase()
    return when {
        id.startsWith("light-") || model.contains("light") || nameHint.contains("灯") ->
            Icons.Filled.Lightbulb
        model.contains("fan") || nameHint.contains("扇") || id.contains("fan") ->
            Icons.Filled.Air
        id.startsWith("lock-") || model.contains("lock") || nameHint.contains("锁") ->
            Icons.Filled.Lock
        id.startsWith("ac-") || model.contains("ac") || nameHint.contains("空调") ->
            Icons.Filled.AcUnit
        id.startsWith("curtain") || model.contains("curtain") || nameHint.contains("窗帘") ->
            Icons.Filled.Curtains
        id.startsWith("sensor") || model.contains("sensor") || nameHint.contains("传感") ->
            Icons.Filled.Sensors
        else -> cloudDeviceIcon(device.id)
    }
}