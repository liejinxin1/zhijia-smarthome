package com.zhijia.app.ui.rooms

import androidx.compose.ui.graphics.vector.ImageVector
import com.zhijia.app.data.api.model.CloudDevice

data class RoomGroup(
    val roomName: String,
    val devices: List<CloudDevice>,
    val photoResId: Int,
    /** 该房间内出现过的设备类型图标（去重、稳定顺序） */
    val typeIcons: List<ImageVector>,
    val poweredOnCount: Int,
)

data class DeviceTypeSummary(
    val icon: ImageVector,
    val count: Int,
)

fun buildRoomGroups(
    devices: List<CloudDevice>,
    room: (CloudDevice) -> String?,
    poweredOn: (CloudDevice) -> Boolean,
    deviceIcon: (CloudDevice) -> ImageVector,
): List<RoomGroup> {
    val byRoom = linkedMapOf<String, MutableList<CloudDevice>>()
    devices.forEach { device ->
        val roomName = room(device)?.trim().orEmpty()
        if (roomName.isEmpty()) return@forEach
        byRoom.getOrPut(roomName) { mutableListOf() }.add(device)
    }
    return byRoom.entries.map { (name, list) ->
        val icons = linkedSetOf<ImageVector>()
        list.forEach { icons.add(deviceIcon(it)) }
        RoomGroup(
            roomName = name,
            devices = list,
            photoResId = RoomPhotoResources.photoResId(name),
            typeIcons = icons.toList(),
            poweredOnCount = list.count(poweredOn),
        )
    }
}

/** 汇总当前家庭已添加设备的类型数量，用于房间列表底部统计行。 */
fun buildDeviceTypeSummaries(
    devices: List<CloudDevice>,
    deviceIcon: (CloudDevice) -> ImageVector,
): List<DeviceTypeSummary> {
    if (devices.isEmpty()) return emptyList()
    val counts = linkedMapOf<ImageVector, Int>()
    devices.forEach { device ->
        val icon = deviceIcon(device)
        counts[icon] = (counts[icon] ?: 0) + 1
    }
    return counts.map { (icon, count) -> DeviceTypeSummary(icon, count) }
}

fun devicesInRoom(
    devices: List<CloudDevice>,
    roomName: String,
    room: (CloudDevice) -> String?,
): List<CloudDevice> {
    val target = roomName.trim()
    if (target.isEmpty()) return emptyList()
    return devices.filter { room(it)?.trim() == target }
}