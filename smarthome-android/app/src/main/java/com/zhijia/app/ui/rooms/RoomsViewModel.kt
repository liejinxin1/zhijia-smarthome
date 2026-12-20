package com.zhijia.app.ui.rooms

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import com.zhijia.app.data.api.model.CloudDevice
import com.zhijia.app.data.provision.LocalPresentation
import com.zhijia.app.data.session.AuthSession
import com.zhijia.app.data.storage.AddUserRoomResult
import com.zhijia.app.data.storage.UserCreatedRoomRecord
import com.zhijia.app.data.storage.UserCreatedRoomsStore

class RoomsViewModel(
    private val session: AuthSession,
    private val userCreatedRoomsStore: UserCreatedRoomsStore,
    private val presentation: LocalPresentation,
) : ViewModel() {
    var userCreatedRooms by mutableStateOf<List<UserCreatedRoomRecord>>(emptyList())
        private set

    fun reload() {
        val homeId = session.currentHomeId() ?: run {
            userCreatedRooms = emptyList()
            return
        }
        userCreatedRooms = userCreatedRoomsStore.list(homeId)
    }

    /** 当前列表上已显示的房间名（含设备归纳与用户创建）。 */
    fun visibleRoomNames(
        devices: List<CloudDevice>,
        room: (CloudDevice) -> String?,
    ): Set<String> = buildRoomGroups(
        devices = devices,
        room = room,
        poweredOn = { false },
        deviceIcon = { cloudDeviceTypeIcon(it) },
        userCreatedRooms = userCreatedRooms,
    ).map { it.roomName }.toSet()

    fun addUserRoom(
        roomName: String,
        photoAsset: String,
        selectedDeviceIds: Set<String>,
        devices: List<CloudDevice>,
        displayExistingNames: Set<String>,
        deviceTitle: (CloudDevice) -> String,
    ): AddUserRoomResult {
        val trimmed = roomName.trim()
        if (trimmed.isEmpty()) return AddUserRoomResult.InvalidName
        if (displayExistingNames.contains(trimmed)) return AddUserRoomResult.Duplicate
        val homeId = session.currentHomeId() ?: return AddUserRoomResult.InvalidName
        when (
            userCreatedRoomsStore.add(
                homeId,
                UserCreatedRoomRecord(name = trimmed, photoAsset = photoAsset),
            )
        ) {
            AddUserRoomResult.Duplicate -> return AddUserRoomResult.Duplicate
            AddUserRoomResult.InvalidName -> return AddUserRoomResult.InvalidName
            AddUserRoomResult.Ok -> Unit
        }
        selectedDeviceIds.forEach { deviceId ->
            val device = devices.firstOrNull { it.id == deviceId } ?: return@forEach
            val name = deviceTitle(device)
            presentation.save(deviceId, name, trimmed, homeId)
        }
        reload()
        return AddUserRoomResult.Ok
    }
}