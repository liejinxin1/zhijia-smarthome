package com.zhijia.app.data.lab

import org.junit.Assert.assertEquals
import org.junit.Test

class LabDeviceBehaviorTest {
    @Test
    fun parseWire_mapsRejectAliasToClaimDenied() {
        assertEquals(LabDeviceBehavior.ClaimDenied, LabDeviceBehavior.parseWire("reject"))
        assertEquals(LabDeviceBehavior.ClaimDenied, LabDeviceBehavior.parseWire("claim_denied"))
        assertEquals(LabDeviceBehavior.Timeout, LabDeviceBehavior.parseWire("timeout"))
        assertEquals(LabDeviceBehavior.Normal, LabDeviceBehavior.parseWire("normal"))
    }
}
