package com.zhijia.app.data.deviceprogram

import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DeviceSlotCloudStateLogicTest {
    private fun fields(
        linked: Boolean,
        err: String? = null,
        pending: Boolean = false,
    ) = DeviceSlotCloudStateLogic.SlotCloudFields(linked, err, pending)

    @Test
    fun clearError_keepsCloudLinkedTrue() {
        val after = DeviceSlotCloudStateLogic.applyCloudError(
            message = null,
            before = fields(linked = true, err = "旧错误", pending = false),
            hasCloudBundle = true,
        )
        assertTrue(after.cloudLinked)
        assertNull(after.cloudLastError)
        assertFalse(after.cloudProvisionPending)
    }

    @Test
    fun setError_marksNotLinked() {
        val after = DeviceSlotCloudStateLogic.applyCloudError(
            message = "连接失败",
            before = fields(linked = true),
            hasCloudBundle = true,
        )
        assertFalse(after.cloudLinked)
        assertTrue(after.cloudLastError == "连接失败")
    }
}