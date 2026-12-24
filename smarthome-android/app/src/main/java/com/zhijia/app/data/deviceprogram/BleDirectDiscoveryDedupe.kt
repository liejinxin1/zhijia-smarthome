package com.zhijia.app.data.deviceprogram

import java.util.Locale

/**
 * 控制端 BLE 发现列表去重：模拟设备制造商数据带 slotId 时按 slot 合并（华为等机型轮播
 * stop/start 会换随机 MAC）；无 slotId 的真实设备仍按蓝牙地址区分。
 */
object BleDirectDiscoveryDedupe {
    /** 与 [BleDirectScanner] 一致：超过该时间未见则剔除 */
    const val STALE_MS = 12_000L

    /**
     * 内部 Map 的键：有 slot 用 `slot:`，否则用 `addr:`（地址统一大写）。
     */
    fun storageKey(address: String, slotId: String): String =
        if (slotId != ZhijiaBleProtocol.DEFAULT_SLOT_ID) {
            "slot:${slotId.lowercase(Locale.ROOT)}"
        } else {
            "addr:${address.uppercase(Locale.ROOT)}"
        }

    fun upsert(store: MutableMap<String, BleDirectDiscovered>, item: BleDirectDiscovered) {
        val key = storageKey(item.address, item.slotId)
        store[key] = item
    }

    /** 剔除过期条目并返回按 RSSI 排序的可见列表。 */
    fun visible(store: MutableMap<String, BleDirectDiscovered>, nowEpochMs: Long): List<BleDirectDiscovered> {
        store.entries.removeIf { nowEpochMs - it.value.lastSeenEpochMs > STALE_MS }
        return store.values.sortedByDescending { it.rssi }
    }
}