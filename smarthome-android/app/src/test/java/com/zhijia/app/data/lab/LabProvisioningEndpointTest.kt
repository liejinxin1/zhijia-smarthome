package com.zhijia.app.data.lab

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LabProvisioningEndpointTest {
    @Test
    fun loopbackHost_detectsLocalAddresses() {
        assertTrue(LabProvisioningEndpoint.isLoopbackHost("127.0.0.1"))
        assertTrue(LabProvisioningEndpoint.isLoopbackHost("localhost"))
        assertTrue(LabProvisioningEndpoint.isLoopbackHost("::1"))
        assertFalse(LabProvisioningEndpoint.isLoopbackHost("192.168.1.10"))
        assertFalse(LabProvisioningEndpoint.isLoopbackHost("10.0.2.2"))
    }
}