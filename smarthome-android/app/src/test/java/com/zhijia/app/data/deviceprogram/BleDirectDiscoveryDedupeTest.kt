package com.zhijia.app.data.deviceprogram

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BleDirectDiscoveryDedupeTest {
    private fun item(
        address: String,
        slotId: String,
        name: String = "智家设备-灯",
        rssi: Int = -60,
        seenMs: Long = 1_000L,
    ) = BleDirectDiscovered(
        address = address,
        slotId = slotId,
        displayName = name,
        deviceType = DeviceProgramType.Light,
        rssi = rssi,
        lastSeenEpochMs = seenMs,
    )

    @Test
    fun storageKey_simulatedDevice_usesSlotOnly() {
        assertEquals(
            "slot:f9c25a3e",
            BleDirectDiscoveryDedupe.storageKey("42:FF:81:0D:AA:88", "f9c25a3e"),
        )
        assertEquals(
            "slot:f9c25a3e",
            BleDirectDiscoveryDedupe.storageKey("72:25:3F:FC:F2:38", "f9c25a3e"),
        )
    }

    @Test
    fun storageKey_noSlot_usesAddress() {
        assertEquals(
            "addr:AA:BB:CC:DD:EE:FF",
            BleDirectDiscoveryDedupe.storageKey("aa:bb:cc:dd:ee:ff", ZhijiaBleProtocol.DEFAULT_SLOT_ID),
        )
    }

    @Test
    fun upsert_sameSlot_replacesAddressAndKeepsSingleEntry() {
        val store = mutableMapOf<String, BleDirectDiscovered>()
        BleDirectDiscoveryDedupe.upsert(store, item("11:11:11:11:11:11", "ab12cd34"))
        BleDirectDiscoveryDedupe.upsert(
            store,
            item("22:22:22:22:22:22", "ab12cd34", rssi = -50, seenMs = 2_000L),
        )
        assertEquals(1, store.size)
        val visible = BleDirectDiscoveryDedupe.visible(store, nowEpochMs = 3_000L)
        assertEquals(1, visible.size)
        assertEquals("22:22:22:22:22:22", visible.single().address)
    }

    @Test
    fun upsert_differentSlots_doesNotMerge() {
        val store = mutableMapOf<String, BleDirectDiscovered>()
        BleDirectDiscoveryDedupe.upsert(store, item("11:11:11:11:11:11", "slot-a"))
        BleDirectDiscoveryDedupe.upsert(store, item("11:11:11:11:11:11", "slot-b"))
        assertEquals(2, store.size)
    }

    @Test
    fun visible_prunesStaleAfter12Seconds() {
        val store = mutableMapOf<String, BleDirectDiscovered>()
        val now = 20_000L
        BleDirectDiscoveryDedupe.upsert(
            store,
            item("11:11:11:11:11:11", "fresh", seenMs = now - 1_000L),
        )
        BleDirectDiscoveryDedupe.upsert(
            store,
            item("22:22:22:22:22:22", "stale", seenMs = now - BleDirectDiscoveryDedupe.STALE_MS - 1),
        )
        val visible = BleDirectDiscoveryDedupe.visible(store, now)
        assertEquals(1, visible.size)
        assertEquals("fresh", visible.single().slotId)
        assertTrue(store.size == 1)
    }
}