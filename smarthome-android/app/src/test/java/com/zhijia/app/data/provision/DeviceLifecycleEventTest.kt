package com.zhijia.app.data.provision

import org.junit.Assert.assertEquals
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
    fun commissionChannelSet_matchesFakeCommissionerContract() {
        assertEquals(
            setOf(CommissionChannel.Matter, CommissionChannel.Ble, CommissionChannel.SoftAp),
            CommissionChannel.entries.toSet(),
        )
    }
}