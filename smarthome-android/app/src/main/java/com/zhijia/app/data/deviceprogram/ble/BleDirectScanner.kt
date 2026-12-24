package com.zhijia.app.data.deviceprogram.ble

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothManager
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanFilter
import android.bluetooth.le.ScanResult
import android.bluetooth.le.ScanSettings
import android.content.Context
import android.os.ParcelUuid
import com.zhijia.app.data.deviceprogram.BleAdvertiseLayout
import com.zhijia.app.data.deviceprogram.BleDirectDiscoveryDedupe
import com.zhijia.app.data.deviceprogram.BleDirectDiscovered
import com.zhijia.app.data.deviceprogram.BleDirectDisplayNames
import com.zhijia.app.data.deviceprogram.BlePermissionHelper
import com.zhijia.app.data.deviceprogram.BlePermissionKind
import com.zhijia.app.data.deviceprogram.DeviceProgramType
import com.zhijia.app.data.deviceprogram.ZhijiaBleProtocol
import java.util.concurrent.ConcurrentHashMap

/**
 * 控制端：真实 BLE 扫描，只保留带智家服务 UUID 或广播名前缀的条目。
 */
class BleDirectScanner(private val context: Context) {
    private val bluetoothManager =
        context.getSystemService(Context.BLUETOOTH_SERVICE) as BluetoothManager
    private val adapter: BluetoothAdapter? get() = bluetoothManager.adapter
    private val leScanner get() = adapter?.bluetoothLeScanner

    private val seen = ConcurrentHashMap<String, BleDirectDiscovered>()
    private var callback: ScanCallback? = null
    var lastError: String? = null
        private set

    fun currentResults(): List<BleDirectDiscovered> {
        return BleDirectDiscoveryDedupe.visible(seen, System.currentTimeMillis())
    }

    @SuppressLint("MissingPermission")
    fun startScan(clearSeen: Boolean = true): Boolean {
        stopScan()
        if (clearSeen) {
            seen.clear()
        }
        lastError = null
        val snap = BlePermissionHelper.snapshot(context, adapter?.isEnabled == true)
        val missing = snap.userMessageMissing(BlePermissionKind.ScanAndConnect)
        if (missing != null) {
            lastError = missing
            return false
        }
        val scanner = leScanner ?: run {
            lastError = "本机不支持低功耗蓝牙扫描。"
            return false
        }
        val filters = listOf(
            ScanFilter.Builder()
                .setServiceUuid(ParcelUuid(ZhijiaBleProtocol.SERVICE_UUID))
                .build(),
        )
        val settings = ScanSettings.Builder()
            .setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY)
            .build()
        val cb = object : ScanCallback() {
            override fun onScanResult(callbackType: Int, result: ScanResult) {
                ingest(result)
            }

            override fun onScanFailed(errorCode: Int) {
                lastError = "蓝牙扫描失败（错误码 $errorCode）。"
            }
        }
        callback = cb
        return runCatching { scanner.startScan(filters, settings, cb) }
            .onFailure { lastError = "无法开始扫描：${it.message ?: "未知错误"}" }
            .isSuccess
    }

    @SuppressLint("MissingPermission")
    fun stopScan() {
        val scanner = leScanner
        val cb = callback
        if (scanner != null && cb != null) {
            runCatching { scanner.stopScan(cb) }
        }
        callback = null
    }

    @SuppressLint("MissingPermission")
    private fun ingest(result: ScanResult) {
        val record = result.scanRecord ?: return
        val mfg = record.getManufacturerSpecificData(BleAdvertiseLayout.MANUFACTURER_ID)
        val identity = ZhijiaBleProtocol.parseAdvertisePayload(mfg)
        // 有制造商类型时不用系统缓存的 result.device.name（切换类型后可能仍为旧「智能灯」）
        val bluetoothName = record.deviceName
            ?: if (identity == null) result.device.name else null
        val nameForFilter = bluetoothName ?: "未知设备"
        val hasService = record.serviceUuids?.any {
            it.uuid == ZhijiaBleProtocol.SERVICE_UUID
        } == true
        val nameOk = ZhijiaBleProtocol.matchesDiscoverableBluetoothName(nameForFilter)
        if (!hasService && !nameOk && identity == null) return
        val address = result.device.address ?: return
        val typeFromMfg = identity?.type
        val type = typeFromMfg
            ?: parseTypeFromName(nameForFilter)
            ?: DeviceProgramType.Light
        val slotId = identity?.slotId ?: ZhijiaBleProtocol.DEFAULT_SLOT_ID
        val displayName = BleDirectDisplayNames.forResolvedType(
            resolvedType = type,
            typeFromManufacturer = typeFromMfg != null,
            bluetoothName = bluetoothName ?: "",
        )
        // 按 slot 合并时地址会随轮播 stop/start 变化，始终覆盖为最新一次扫描到的条目
        BleDirectDiscoveryDedupe.upsert(
            seen,
            BleDirectDiscovered(
                address = address,
                slotId = slotId,
                displayName = displayName,
                deviceType = type,
                rssi = result.rssi,
                lastSeenEpochMs = System.currentTimeMillis(),
            ),
        )
    }

    private fun parseTypeFromName(name: String): DeviceProgramType? {
        return DeviceProgramType.supportedTypes
            .asSequence()
            .filterNotNull()
            .firstOrNull { name.contains(it.displayName) }
    }
}