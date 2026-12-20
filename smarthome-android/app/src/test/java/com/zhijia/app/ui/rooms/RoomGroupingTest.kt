package com.zhijia.app.ui.rooms

import com.zhijia.app.data.api.model.CloudDevice
import com.zhijia.app.data.storage.UserCreatedRoomRecord
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RoomGroupingTest {
    @Test
    fun userCreatedEmptyRoomAppearsInGroups() {
        val groups = buildRoomGroups(
            devices = emptyList(),
            room = { null },
            poweredOn = { false },
            deviceIcon = { cloudDeviceTypeIcon(it) },
            userCreatedRooms = listOf(
                UserCreatedRoomRecord("书房", "img_room_study"),
            ),
        )
        assertEquals(1, groups.size)
        assertEquals("书房", groups[0].roomName)
        assertTrue(groups[0].devices.isEmpty())
        assertEquals(RoomPhotoResources.resIdForAsset("img_room_study"), groups[0].photoResId)
    }
}