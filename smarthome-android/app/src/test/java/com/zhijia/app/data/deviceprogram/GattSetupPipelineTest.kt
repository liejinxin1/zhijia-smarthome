package com.zhijia.app.data.deviceprogram

import android.bluetooth.BluetoothGatt
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** 覆盖 API 33 以下旧版 onCharacteristicRead 与新版共用的队列推进判断。 */
class GattSetupPipelineTest {
    @Test
    fun setupRead_success_advances() {
        val result = GattSetupPipeline.characteristicReadDuringSetup(
            BluetoothGatt.GATT_SUCCESS,
            """{"type":"lock"}""".toByteArray(),
        )
        assertTrue(result.shouldAdvance)
        assertNull(result.errorMessage)
    }

    @Test
    fun setupRead_legacyPathWithValueBytes_advances() {
        val result = GattSetupPipeline.characteristicReadDuringSetup(
            BluetoothGatt.GATT_SUCCESS,
            byteArrayOf(0x7b, 0x22, 0x6f, 0x6e),
        )
        assertTrue(result.shouldAdvance)
    }

    @Test
    fun setupRead_failure_doesNotAdvance() {
        val result = GattSetupPipeline.characteristicReadDuringSetup(133, byteArrayOf(1))
        assertFalse(result.shouldAdvance)
        assertNotNull(result.errorMessage)
    }

    @Test
    fun setupRead_emptyValue_fails() {
        val result = GattSetupPipeline.characteristicReadDuringSetup(BluetoothGatt.GATT_SUCCESS, byteArrayOf())
        assertFalse(result.shouldAdvance)
    }
}