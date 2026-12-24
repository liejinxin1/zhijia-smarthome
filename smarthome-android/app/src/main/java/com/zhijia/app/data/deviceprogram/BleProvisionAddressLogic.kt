package com.zhijia.app.data.deviceprogram

/**
 * 蓝牙连云配网时如何选取、监视目标地址（纯逻辑，便于单测）。
 */
object BleProvisionAddressLogic {
    data class ResolveResult(
        val address: String,
        /** 扫描列表里当前可见（未过期）的该 slot，或原地址仍在列表中 */
        val targetVisibleInScan: Boolean,
    )

    /**
     * @param visible 当前未过期的扫描条目（已按 slot 去重）
     */
    fun resolve(
        slotId: String,
        fallbackAddress: String,
        visible: List<BleDirectDiscovered>,
    ): ResolveResult {
        if (slotId != ZhijiaBleProtocol.DEFAULT_SLOT_ID) {
            val hit = visible.firstOrNull { it.slotId == slotId }
            return if (hit != null) {
                ResolveResult(hit.address, targetVisibleInScan = true)
            } else {
                ResolveResult(fallbackAddress, targetVisibleInScan = false)
            }
        }
        val exact = visible.firstOrNull { it.address.equals(fallbackAddress, ignoreCase = true) }
        return if (exact != null) {
            ResolveResult(exact.address, targetVisibleInScan = true)
        } else {
            // 无 slot 设备：不在列表则仍用用户点选的地址，绝不换成别的 default 设备
            ResolveResult(fallbackAddress, targetVisibleInScan = false)
        }
    }

    /** 模拟设备：扫描里该 slot 已出现比当前连接更新的 MAC 时应尽快放弃本次连接 */
    fun shouldAbortForNewerAddress(
        slotId: String,
        connectedAddress: String,
        visible: List<BleDirectDiscovered>,
    ): Boolean {
        if (slotId == ZhijiaBleProtocol.DEFAULT_SLOT_ID) return false
        val hit = visible.firstOrNull { it.slotId == slotId } ?: return false
        return !hit.address.equals(connectedAddress, ignoreCase = true)
    }

    /** 目标在扫描中不可见时用较短单次超时，避免在过期 MAC 上耗满 9 秒 */
    fun suggestAttemptTimeoutMs(resolve: ResolveResult, remainingMs: Long): Long {
        val cap = if (resolve.targetVisibleInScan) 9_000L else 2_500L
        return minOf(cap, remainingMs)
    }
}