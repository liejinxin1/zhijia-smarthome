package com.zhijia.app.data.storage

import com.zhijia.app.data.api.model.CloudDevice
import com.zhijia.app.data.provision.LocalPresentation
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class StorageTest {

    @Test
    fun presentationStore_savesAndReloadsAcrossInstances() {
        val store = InMemoryDevicePresentationStore()
        val presentation1 = LocalPresentation(store)
        presentation1.switchHome("home-A")

        presentation1.save("dev-1", "客厅大灯", "客厅")
        presentation1.rememberShadow("dev-1", mapOf("brightness" to 80))
        presentation1.saveCommissionHints("dev-1", cloudDependent = false, suggestGateway = true)

        assertEquals("客厅大灯", presentation1.name("dev-1"))
        assertEquals("客厅", presentation1.room("dev-1"))
        assertEquals(80, presentation1.shadow("dev-1")?.get("brightness"))
        assertTrue(presentation1.suggestGateway("dev-1"))

        // Create a new LocalPresentation instance simulating app restart in home-A
        val presentation2 = LocalPresentation(store)
        presentation2.switchHome("home-A")
        assertEquals("客厅大灯", presentation2.name("dev-1"))
        assertEquals("客厅", presentation2.room("dev-1"))
        assertEquals(80, presentation2.shadow("dev-1")?.get("brightness"))
        assertTrue(presentation2.suggestGateway("dev-1"))

        // Test remove
        presentation2.remove("dev-1")
        assertNull(presentation2.name("dev-1"))
        assertNull(presentation2.room("dev-1"))

        val presentation3 = LocalPresentation(store)
        presentation3.switchHome("home-A")
        assertNull(presentation3.name("dev-1"))
    }

    @Test
    fun presentationStore_isolatesDataBetweenDifferentHomesAndUsers() {
        val store = InMemoryDevicePresentationStore()
        val presentation = LocalPresentation(store)

        // User A (Home A) configures shared lab device light-002
        presentation.switchHome("home-A")
        presentation.save("light-002", "张三的书房灯", "书房")
        presentation.rememberShadow("light-002", mapOf("on" to true))

        assertEquals("张三的书房灯", presentation.name("light-002"))
        assertEquals("书房", presentation.room("light-002"))

        // User A logs out -> clearMemory called
        presentation.clearMemory()
        assertNull(presentation.name("light-002"))

        // User B (Home B) logs in on same phone/sim and configures light-002
        presentation.switchHome("home-B")
        assertNull(presentation.name("light-002"))
        assertNull(presentation.room("light-002"))

        presentation.save("light-002", "李四的阳台灯", "阳台")
        assertEquals("李四的阳台灯", presentation.name("light-002"))
        assertEquals("阳台", presentation.room("light-002"))

        // Switching back to Home A returns User A's data without interference
        presentation.switchHome("home-A")
        assertEquals("张三的书房灯", presentation.name("light-002"))
        assertEquals("书房", presentation.room("light-002"))

        // Switching back to Home B returns User B's data
        presentation.switchHome("home-B")
        assertEquals("李四的阳台灯", presentation.name("light-002"))
        assertEquals("阳台", presentation.room("light-002"))

        // Deleting Home A clears its disk data but leaves Home B intact
        presentation.clearHome("home-A")
        presentation.switchHome("home-A")
        assertNull(presentation.name("light-002"))

        presentation.switchHome("home-B")
        assertEquals("李四的阳台灯", presentation.name("light-002"))
    }

    @Test
    fun deviceCacheStore_savesAndLoadsDevices() {
        val cache = InMemoryDeviceCacheStore()
        val homeId = "home-100"
        val device = CloudDevice(
            id = "light-001",
            homeId = homeId,
            name = "模拟台灯",
            adapter = "lab",
            status = "ready",
            createdAt = "2026-11-07T00:00:00Z",
            online = true,
        )

        cache.saveDevices(homeId, listOf(device))
        val loaded = cache.loadDevices(homeId)
        assertEquals(1, loaded.size)
        assertEquals("light-001", loaded.first().id)
        assertTrue(loaded.first().online)

        cache.removeDevice(homeId, "light-001")
        assertTrue(cache.loadDevices(homeId).isEmpty())
    }

    @Test
    fun roomStore_managesRoomsPerHome() {
        val roomStore = InMemoryRoomStore()
        val homeId = "home-100"

        val initialRooms = roomStore.getRooms(homeId)
        assertTrue(initialRooms.contains("客厅"))
        assertTrue(initialRooms.contains("主卧"))

        roomStore.addRoom(homeId, "影音室")
        val updatedRooms = roomStore.getRooms(homeId)
        assertTrue(updatedRooms.contains("影音室"))

        roomStore.removeRoom(homeId, "影音室")
        assertFalse(roomStore.getRooms(homeId).contains("影音室"))
    }
}
