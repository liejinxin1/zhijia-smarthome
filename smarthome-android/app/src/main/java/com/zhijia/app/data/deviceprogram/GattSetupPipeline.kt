package com.zhijia.app.data.deviceprogram

import android.bluetooth.BluetoothGatt

/**
 * GATT 初始化队列在「特征读完成」时的纯逻辑，便于单测覆盖 API 33 以下旧版读回调路径。
 */
object GattSetupPipeline {
    data class ReadStepResult(
        val shouldAdvance: Boolean,
        val errorMessage: String? = null,
    )

    fun characteristicReadDuringSetup(status: Int, value: ByteArray?): ReadStepResult {
        if (status != BluetoothGatt.GATT_SUCCESS) {
            return ReadStepResult(shouldAdvance = false, errorMessage = "读取特征失败（状态码 $status）。")
        }
        if (value == null || value.isEmpty()) {
            return ReadStepResult(shouldAdvance = false, errorMessage = "读取特征成功但数据为空。")
        }
        return ReadStepResult(shouldAdvance = true)
    }
}