package com.zhijia.app.data.lab

import org.junit.Assert.assertTrue
import org.junit.Test

class LabCommissioningTest {
    @Test
    fun isLabFailure_detectsTimeoutCodes() {
        assertTrue(
            LabCommissioning.isLabFailure(
                com.zhijia.app.data.api.model.SessionStatusResponse(
                    status = "failed",
                    channel = "matter",
                    errorCode = "commission_timeout",
                    deviceId = null,
                    updatedAt = "2026-01-01T00:00:00Z",
                ),
            ),
        )
    }
}
