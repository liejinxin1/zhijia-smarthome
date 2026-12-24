package com.zhijia.app.data.deviceprogram.ble

import android.annotation.SuppressLint
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothGatt
import android.bluetooth.BluetoothGattCallback
import android.bluetooth.BluetoothGattCharacteristic
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.content.Context
import android.os.Handler
import android.os.Looper
import com.zhijia.app.data.deviceprogram.BleProvisionAddressLogic
import com.zhijia.app.data.deviceprogram.ZhijiaBleProtocol
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference
import kotlin.coroutines.resume
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull

/**
 * 控制端：仅用于把连云参数写入设备程序 GATT，不做 GATT 直连控制。
 */
class BleCloudProvisionGattClient(private val context: Context) {
    private val appContext = context.applicationContext

    @SuppressLint("MissingPermission")
    suspend fun writeCloudBundle(
        address: String,
        json: String,
        attemptTimeoutMs: Long = DEFAULT_TOTAL_TIMEOUT_MS,
        shouldAbort: suspend () -> Boolean = { false },
    ): Result<String> {
        return withTimeoutOrNull(attemptTimeoutMs) {
            connectWriteAndReadProvisionStatus(address, json, shouldAbort)
        } ?: Result.failure(IllegalStateException("蓝牙连接或写入超时"))
    }

    /**
     * 在总时限内多次尝试连接：每次用 [resolveAddress] 取最新地址（模拟设备轮播会换 MAC）。
     */
    @SuppressLint("MissingPermission")
    suspend fun writeCloudBundleWithRetries(
        initialAddress: String,
        json: String,
        totalTimeoutMs: Long = DEFAULT_TOTAL_TIMEOUT_MS,
        resolveAttempt: suspend () -> BleProvisionAddressLogic.ResolveResult,
        shouldAbort: suspend (connectedAddress: String) -> Boolean = { false },
        betweenAttempts: suspend () -> Unit = {},
    ): Result<String> {
        val deadline = System.currentTimeMillis() + totalTimeoutMs
        var lastError: Throwable? = null
        while (System.currentTimeMillis() < deadline) {
            val hint = resolveAttempt()
            val address = hint.address.ifBlank { initialAddress }
            val remaining = deadline - System.currentTimeMillis()
            if (remaining < 800) break
            val attemptMs = BleProvisionAddressLogic.suggestAttemptTimeoutMs(hint, remaining)
            val result = writeCloudBundle(
                address = address,
                json = json,
                attemptTimeoutMs = attemptMs,
                shouldAbort = { shouldAbort(address) },
            )
            if (result.isSuccess) return result
            lastError = result.exceptionOrNull()
            betweenAttempts()
            delay(280)
        }
        return Result.failure(lastError ?: IllegalStateException("蓝牙配网超时"))
    }

    @SuppressLint("MissingPermission")
    private suspend fun connectWriteAndReadProvisionStatus(
        address: String,
        json: String,
        shouldAbort: suspend () -> Boolean,
    ): Result<String> = coroutineScope {
        val gattHolder = AtomicReference<BluetoothGatt?>(null)
        val watchJob = launch {
            while (isActive) {
                delay(ADDRESS_WATCH_INTERVAL_MS)
                if (shouldAbort()) {
                    gattHolder.get()?.disconnect()
                    break
                }
            }
        }
        try {
            suspendCancellableCoroutine { cont ->
                val manager = appContext.getSystemService(Context.BLUETOOTH_SERVICE) as BluetoothManager
                val device = manager.adapter?.getRemoteDevice(address)
                if (device == null) {
                    cont.resume(Result.failure(IllegalStateException("无效蓝牙地址")))
                    return@suspendCancellableCoroutine
                }
                var gatt: BluetoothGatt? = null
                val mainHandler = Handler(Looper.getMainLooper())
                var mtuFallbackTask: Runnable? = null
                val serviceDiscoveryStarted = AtomicBoolean(false)

                fun finishFailure(message: String, gattCb: BluetoothGatt?) {
                    if (!cont.isCompleted) {
                        cont.resume(Result.failure(IllegalStateException(message)))
                    }
                    gattCb?.disconnect()
                    gattCb?.close()
                }

                fun beginReadProvisionStatus(gattCb: BluetoothGatt) {
                    val statusChar = gattCb.getService(ZhijiaBleProtocol.SERVICE_UUID)
                        ?.getCharacteristic(ZhijiaBleProtocol.CHAR_CLOUD_PROVISION_STATUS)
                    if (statusChar == null) {
                        finishFailure("设备未提供配网状态特征", gattCb)
                        return
                    }
                    val ok = gattCb.readCharacteristic(statusChar)
                    if (!ok) {
                        finishFailure("读取配网状态失败", gattCb)
                    }
                }

                /** 无论 MTU 协商成败，服务发现只触发一次，避免重复 discoverServices。 */
                fun beginDiscoverServicesOnce(gattCb: BluetoothGatt) {
                    if (cont.isCompleted) return
                    if (!serviceDiscoveryStarted.compareAndSet(false, true)) return
                    gattCb.discoverServices()
                }

                val callback = object : BluetoothGattCallback() {
                    override fun onConnectionStateChange(gattCb: BluetoothGatt, status: Int, newState: Int) {
                        if (newState != BluetoothProfile.STATE_CONNECTED) {
                            if (newState == BluetoothProfile.STATE_DISCONNECTED && !cont.isCompleted) {
                                cont.resume(Result.failure(IllegalStateException("蓝牙已断开（$status）")))
                                gattCb.close()
                            }
                            return
                        }
                        // 尽量拉大 ATT MTU，减少走「准备写入 + 执行」的概率；长写入仍由设备端拼接处理。
                        val mtuRequested = gattCb.requestMtu(REQUEST_MTU)
                        if (!mtuRequested) {
                            beginDiscoverServicesOnce(gattCb)
                            return
                        }
                        mtuFallbackTask = Runnable { beginDiscoverServicesOnce(gattCb) }
                        mainHandler.postDelayed(mtuFallbackTask!!, MTU_DISCOVER_FALLBACK_MS)
                    }

                    override fun onMtuChanged(gattCb: BluetoothGatt, mtu: Int, status: Int) {
                        mtuFallbackTask?.let { mainHandler.removeCallbacks(it) }
                        mtuFallbackTask = null
                        if (cont.isCompleted) return
                        beginDiscoverServicesOnce(gattCb)
                    }

                    override fun onServicesDiscovered(gattCb: BluetoothGatt, status: Int) {
                        if (status != BluetoothGatt.GATT_SUCCESS) {
                            finishFailure("发现服务失败（$status）", gattCb)
                            return
                        }
                        val service = gattCb.getService(ZhijiaBleProtocol.SERVICE_UUID)
                        val characteristic = service?.getCharacteristic(ZhijiaBleProtocol.CHAR_CLOUD_PROVISION)
                        if (characteristic == null) {
                            finishFailure("设备不支持连云配网特征", gattCb)
                            return
                        }
                        characteristic.writeType = BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT
                        characteristic.value = json.toByteArray(Charsets.UTF_8)
                        val ok = gattCb.writeCharacteristic(characteristic)
                        if (!ok) {
                            finishFailure("写入配网数据失败", gattCb)
                        }
                    }

                    override fun onCharacteristicWrite(
                        gattCb: BluetoothGatt,
                        characteristic: BluetoothGattCharacteristic,
                        status: Int,
                    ) {
                        if (characteristic.uuid != ZhijiaBleProtocol.CHAR_CLOUD_PROVISION) return
                        if (status != BluetoothGatt.GATT_SUCCESS) {
                            finishFailure("写入失败（$status）", gattCb)
                            return
                        }
                        beginReadProvisionStatus(gattCb)
                    }

                    override fun onCharacteristicRead(
                        gattCb: BluetoothGatt,
                        characteristic: BluetoothGattCharacteristic,
                        value: ByteArray,
                        status: Int,
                    ) {
                        if (characteristic.uuid != ZhijiaBleProtocol.CHAR_CLOUD_PROVISION_STATUS) return
                        if (status != BluetoothGatt.GATT_SUCCESS) {
                            finishFailure("读取配网状态失败（$status）", gattCb)
                            return
                        }
                        val ack = value.decodeToString().trim()
                        if (ack.isEmpty()) {
                            finishFailure("配网状态为空", gattCb)
                            return
                        }
                        if (!cont.isCompleted) {
                            cont.resume(Result.success(ack))
                        }
                        gattCb.disconnect()
                        gattCb.close()
                    }

                    @Deprecated("Deprecated in Java")
                    override fun onCharacteristicRead(
                        gattCb: BluetoothGatt,
                        characteristic: BluetoothGattCharacteristic,
                        status: Int,
                    ) {
                        if (characteristic.uuid != ZhijiaBleProtocol.CHAR_CLOUD_PROVISION_STATUS) return
                        if (status != BluetoothGatt.GATT_SUCCESS) {
                            finishFailure("读取配网状态失败（$status）", gattCb)
                            return
                        }
                        val ack = characteristic.value?.decodeToString()?.trim().orEmpty()
                        if (ack.isEmpty()) {
                            finishFailure("配网状态为空", gattCb)
                            return
                        }
                        if (!cont.isCompleted) {
                            cont.resume(Result.success(ack))
                        }
                        gattCb.disconnect()
                        gattCb.close()
                    }
                }
                gatt = device.connectGatt(appContext, false, callback, BluetoothDevice.TRANSPORT_LE)
                gattHolder.set(gatt)
                cont.invokeOnCancellation {
                    mtuFallbackTask?.let { mainHandler.removeCallbacks(it) }
                    gatt?.disconnect()
                    gatt?.close()
                    gattHolder.set(null)
                }
            }
        } finally {
            watchJob.cancel()
        }
    }

    private companion object {
        const val ADDRESS_WATCH_INTERVAL_MS = 280L
        const val DEFAULT_TOTAL_TIMEOUT_MS = 25_000L
        const val REQUEST_MTU = 517
        /** requestMtu 已提交但 onMtuChanged 未到时，尽快开始服务发现，避免一直卡住。 */
        const val MTU_DISCOVER_FALLBACK_MS = 1_500L
    }
}