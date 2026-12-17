package com.zhijia.app.data.lab

/**
 * 本机实验室 fake-devices 的 BEHAVIOR（与 Outcome chip 无关的注入路径）。
 * 设备侧 `reject` 与假云 lifecycle `claim_denied` 均映射到 [ClaimDenied]。
 */
enum class LabDeviceBehavior {
    Normal,
    Timeout,
    ClaimDenied,
    ;

    companion object {
        /** 实验室预置、已绑定设备 id，用于假云 `device_owned` / lifecycle claim_denied。 */
        const val BOUND_DEVICE_SERIAL = "lock-001"

        fun parseWire(raw: String?): LabDeviceBehavior {
            return when (raw?.trim()?.lowercase()) {
                "timeout" -> Timeout
                "claim_denied", "reject", "device_owned" -> ClaimDenied
                "normal", null, "" -> Normal
                else -> Normal
            }
        }
    }
}
