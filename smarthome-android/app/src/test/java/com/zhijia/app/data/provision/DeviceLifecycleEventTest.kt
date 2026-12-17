package com.zhijia.app.data.provision

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DeviceLifecycleEventTest {
    @Test
    fun wiresMatchContractNames() {
        assertEquals("commissioning_started", DeviceLifecycleEvent.CommissioningStarted.wire)
        assertEquals("commissioned", DeviceLifecycleEvent.Commissioned.wire)
        assertEquals("claim_denied", DeviceLifecycleEvent.ClaimDenied.wire)
        assertEquals("removed", DeviceLifecycleEvent.Removed.wire)
    }

    @Test
    fun fakeCommissionerListsThreeChannels() {
        val commissioner = InMemoryFakeCommissioner()
        assertEquals(
            setOf(CommissionChannel.Matter, CommissionChannel.Ble, CommissionChannel.SoftAp),
            commissioner.channels,
        )
        assertTrue(commissioner.discover(CommissionChannel.Ble).isNotEmpty())
    }
}
