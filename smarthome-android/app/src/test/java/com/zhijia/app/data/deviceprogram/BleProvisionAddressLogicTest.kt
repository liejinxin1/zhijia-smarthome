package com.zhijia.app.data.deviceprogram

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BleProvisionAddressLogicTest {
    private fun disc(address: String, slotId: String) = BleDirectDiscovered(
        address = address,
        slotId = slotId,
        displayName = "智家设备-灯",
        deviceType = DeviceProgramType.Light,
        rssi = -55,
        lastSeenEpochMs = 0L,
    )

    @Test
    fun resolve_simulatedSlot_usesLatestVisibleAddress() {
        val r = BleProvisionAddressLogic.resolve(
            slotId = "f9c25a3e",
            fallbackAddress = "11:11:11:11:11:11",
            visible = listOf(disc("22:22:22:22:22:22", "f9c25a3e")),
        )
        assertEquals("22:22:22:22:22:22", r.address)
        assertTrue(r.targetVisibleInScan)
    }

    @Test
    fun resolve_noSlot_doesNotSubstituteOtherDefaultDevice() {
        val r = BleProvisionAddressLogic.resolve(
            slotId = ZhijiaBleProtocol.DEFAULT_SLOT_ID,
            fallbackAddress = "AA:AA:AA:AA:AA:AA",
            visible = listOf(disc("BB:BB:BB:BB:BB:BB", ZhijiaBleProtocol.DEFAULT_SLOT_ID)),
        )
        assertEquals("AA:AA:AA:AA:AA:AA", r.address)
        assertFalse(r.targetVisibleInScan)
    }

    @Test
    fun shouldAbort_whenSlotHasNewMac() {
        val abort = BleProvisionAddressLogic.shouldAbortForNewerAddress(
            slotId = "ab12cd34",
            connectedAddress = "11:11:11:11:11:11",
            visible = listOf(disc("22:22:22:22:22:22", "ab12cd34")),
        )
        assertTrue(abort)
    }

    @Test
    fun suggestTimeout_shorterWhenTargetNotVisible() {
        val ms = BleProvisionAddressLogic.suggestAttemptTimeoutMs(
            BleProvisionAddressLogic.ResolveResult("AA", targetVisibleInScan = false),
            remainingMs = 20_000L,
        )
        assertEquals(2_500L, ms)
    }
}