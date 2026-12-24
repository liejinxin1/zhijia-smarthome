package com.zhijia.app.data.deviceprogram

/**
 * 设备程序槽位「连云 / 错误」状态变更的纯逻辑，便于单测（不依赖 Android）。
 */
object DeviceSlotCloudStateLogic {
    data class SlotCloudFields(
        val cloudLinked: Boolean,
        val cloudLastError: String?,
        val cloudProvisionPending: Boolean,
    )

    /**
     * 应用 [setSlotCloudError] 语义：有错误文案时打回未连云；仅清除错误时保留 cloudLinked。
     */
    fun applyCloudError(
        message: String?,
        before: SlotCloudFields,
        hasCloudBundle: Boolean,
    ): SlotCloudFields {
        val err = message?.takeIf { it.isNotBlank() }
        return if (err == null) {
            before.copy(
                cloudLastError = null,
                cloudProvisionPending = hasCloudBundle && !before.cloudLinked,
            )
        } else {
            before.copy(
                cloudLinked = false,
                cloudLastError = err,
                cloudProvisionPending = hasCloudBundle && !before.cloudLinked,
            )
        }
    }
}