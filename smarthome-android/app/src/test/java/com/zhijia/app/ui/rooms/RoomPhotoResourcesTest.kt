package com.zhijia.app.ui.rooms

import org.junit.Assert.assertEquals
import org.junit.Test

class RoomPhotoResourcesTest {
    @Test
    fun sameRoomNameMapsToSamePhoto() {
        val first = RoomPhotoResources.photoResId("书房")
        val second = RoomPhotoResources.photoResId("书房")
        assertEquals(first, second)
    }

    @Test
    fun bedroomNameUsesBedroomAsset() {
        assertEquals(
            com.zhijia.app.R.drawable.img_room_bedroom,
            RoomPhotoResources.photoResId("主卧"),
        )
    }
}