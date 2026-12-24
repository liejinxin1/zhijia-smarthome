package com.zhijia.app.data.deviceprogram.ble

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothGattCharacteristic
import android.bluetooth.BluetoothGattDescriptor
import android.bluetooth.BluetoothGattServer
import android.bluetooth.BluetoothGattServerCallback
import android.bluetooth.BluetoothGattService
import android.bluetooth.BluetoothManager
import android.bluetooth.le.AdvertiseCallback
import android.bluetooth.le.AdvertiseData
import android.bluetooth.le.AdvertiseSettings
import android.content.Context
import android.os.ParcelUuid
import com.zhijia.app.data.deviceprogram.BleAdvertiseLayout
import com.zhijia.app.data.deviceprogram.BleAdvertiseMfgCodec
import com.zhijia.app.data.deviceprogram.BluetoothNameStore
import com.zhijia.app.data.deviceprogram.DeviceControlCommand
import com.zhijia.app.data.deviceprogram.DeviceProgramCloudBundle
import com.zhijia.app.data.deviceprogram.DeviceProgramCodec
import com.zhijia.app.data.deviceprogram.DeviceProgramEvent
import com.zhijia.app.data.deviceprogram.DeviceProgramState
import com.zhijia.app.data.deviceprogram.DeviceProgramType
import com.zhijia.app.data.deviceprogram.ZhijiaBleProtocol
import java.util.Collections
import java.util.UUID
import java.util.concurrent.atomic.AtomicBoolean

/**
 * 设备程序端：BLE 广播 + GATT 配网；连云后状态与控制走 MQTT，不再用 GATT Notify 同步。
 */
class BleDeviceProgramServer(context: Context) {
    private val appContext = context.applicationContext
    private val bluetoothNameStore = BluetoothNameStore(appContext)
    private val bluetoothManager =
        appContext.getSystemService(Context.BLUETOOTH_SERVICE) as BluetoothManager

    private var gattServer: BluetoothGattServer? = null
    private var deviceType: DeviceProgramType = DeviceProgramType.Light
    /** 广播名后缀，便于同一手机多台模拟设备区分（如 智能灯-a1b2） */
    private var advertiseLabel: String = deviceType.displayName
    private var advertiseSlotId: String = ZhijiaBleProtocol.DEFAULT_SLOT_ID
    private var state: DeviceProgramState = DeviceProgramCodec.initialState(DeviceProgramType.Light)
    private var stateCharacteristic: BluetoothGattCharacteristic? = null
    private var infoCharacteristic: BluetoothGattCharacteristic? = null
    private var eventCharacteristic: BluetoothGattCharacteristic? = null
    private var provisionCharacteristic: BluetoothGattCharacteristic? = null
    private var provisionStatusCharacteristic: BluetoothGattCharacteristic? = null
    private val advertising = AtomicBoolean(false)
    private var connectedCount = 0
    /** API 33+ 上 [BluetoothGattServer.getConnectedDevices] 会抛异常，自行在连接回调里维护地址集合。 */
    private val connectedAddresses = Collections.synchronizedSet(mutableSetOf<String>())
    /**
     * 控制端对连云特征做「长写入」时，会按 offset 分包并在最后 execute。
     * 键为对端蓝牙地址，值为按 offset 拼好的完整字节。
     */
    private val cloudProvisionPreparedByAddress =
        Collections.synchronizedMap(mutableMapOf<String, ByteArray>())
    private var cloudLinked = false
    var peripheralSupported: Boolean = true
        private set
    var lastError: String? = null
        private set

    var onAdvertisingChanged: ((Boolean) -> Unit)? = null
    var onConnectedCountChanged: ((Int) -> Unit)? = null
    var onStateChanged: ((DeviceProgramState) -> Unit)? = null
    /** 广播异步失败时回调（供界面展示 onStartFailure 原因） */
    var onAdvertiseFailed: ((String) -> Unit)? = null

    /** App 经 BLE 写入连云参数后回调（由 [DeviceProgramViewModel] 启动 MQTT） */
    var onCloudProvisionBundle: ((DeviceProgramCloudBundle) -> Unit)? = null

    fun setDeviceType(type: DeviceProgramType, label: String = type.displayName, slotId: String = advertiseSlotId) {
        deviceType = type
        advertiseLabel = label.ifBlank { type.displayName }
        advertiseSlotId = slotId.ifBlank { ZhijiaBleProtocol.DEFAULT_SLOT_ID }
        state = DeviceProgramCodec.initialState(type)
        refreshDeviceInfoBytes()
        onStateChanged?.invoke(state)
        pushStateToBleSubscribersIfNeeded()
        restartAdvertiseIfRunning()
    }

    fun setAdvertiseSlotId(slotId: String) {
        advertiseSlotId = slotId.ifBlank { ZhijiaBleProtocol.DEFAULT_SLOT_ID }
        refreshDeviceInfoBytes()
        restartAdvertiseIfRunning()
    }

    @SuppressLint("MissingPermission")
    private fun restartAdvertiseIfRunning() {
        if (!advertising.get()) return
        val adapter = bluetoothManager.adapter ?: return
        // 制造商数据在扫描响应里，Android 无法热更新，只能 stop/start；部分机型会换随机 MAC。
        adapter.bluetoothLeAdvertiser?.stopAdvertising(advertiseCallback)
        startAdvertise(adapter)
    }

    fun currentState(): DeviceProgramState = state

    fun setCloudLinked(linked: Boolean) {
        cloudLinked = linked
    }

    fun isCloudLinked(): Boolean = cloudLinked

    /** 设备界面本地操作：未连云时仅更新本机 UI；连云后由 MQTT 运行时处理。 */
    fun applyLocalControl(command: DeviceControlCommand) {
        if (cloudLinked) return
        val next = DeviceProgramCodec.applyCommand(deviceType, state, command) ?: return
        state = next
        onStateChanged?.invoke(state)
        pushStateToBleSubscribersIfNeeded()
    }

    /** 由 MQTT 运行时回写云端状态到本机 UI */
    fun applyStateFromCloud(next: DeviceProgramState) {
        state = next
        onStateChanged?.invoke(state)
    }

    /** 设备界面主动上报事件（配网前走 BLE；配网后请走 MQTT） */
    fun emitEvent(event: DeviceProgramEvent) {
        if (cloudLinked) return
        pushEventToBleSubscribers(event)
    }

    @SuppressLint("MissingPermission")
    fun start(): Boolean {
        stop()
        lastError = null
        val adapter = bluetoothManager.adapter
        if (adapter == null || !adapter.isEnabled) {
            lastError = "请先打开手机蓝牙。"
            return false
        }
        if (!adapter.isMultipleAdvertisementSupported) {
            peripheralSupported = false
            lastError = "本机不支持 BLE 外设广播，无法扮演设备。请换一台支持 peripheral 模式的手机。"
            return false
        }
        peripheralSupported = true
        if (adapter.bluetoothLeAdvertiser == null) {
            peripheralSupported = false
            lastError = "本机未提供 BLE 广播器，无法开启设备程序模式。"
            return false
        }
        if (!openGattServer(adapter)) return false
        return startAdvertise(adapter)
    }

    @SuppressLint("MissingPermission")
    fun stop() {
        val adapter = bluetoothManager.adapter
        adapter?.bluetoothLeAdvertiser?.stopAdvertising(advertiseCallback)
        advertising.set(false)
        onAdvertisingChanged?.invoke(false)
        restoreAdapterName(adapter)
        gattServer?.close()
        gattServer = null
        stateCharacteristic = null
        infoCharacteristic = null
        eventCharacteristic = null
        provisionCharacteristic = null
        provisionStatusCharacteristic = null
        connectedCount = 0
        connectedAddresses.clear()
        onConnectedCountChanged?.invoke(0)
    }

    @SuppressLint("MissingPermission")
    private fun openGattServer(adapter: BluetoothAdapter): Boolean {
        val server = bluetoothManager.openGattServer(appContext, serverCallback) ?: run {
            lastError = "无法打开 GATT 服务端。"
            return false
        }
        gattServer = server
        val service = BluetoothGattService(
            ZhijiaBleProtocol.SERVICE_UUID,
            BluetoothGattService.SERVICE_TYPE_PRIMARY,
        )
        val info = BluetoothGattCharacteristic(
            ZhijiaBleProtocol.CHAR_DEVICE_INFO,
            BluetoothGattCharacteristic.PROPERTY_READ,
            BluetoothGattCharacteristic.PERMISSION_READ,
        )
        info.value = ZhijiaBleProtocol.deviceInfoJson(deviceType).toByteArray(Charsets.UTF_8)
        infoCharacteristic = info

        val stateChar = BluetoothGattCharacteristic(
            ZhijiaBleProtocol.CHAR_STATE,
            BluetoothGattCharacteristic.PROPERTY_READ or BluetoothGattCharacteristic.PROPERTY_NOTIFY,
            BluetoothGattCharacteristic.PERMISSION_READ,
        )
        stateCharacteristic = stateChar
        pushStateBytes()

        val control = BluetoothGattCharacteristic(
            ZhijiaBleProtocol.CHAR_CONTROL,
            BluetoothGattCharacteristic.PROPERTY_WRITE,
            BluetoothGattCharacteristic.PERMISSION_WRITE,
        )

        val eventChar = BluetoothGattCharacteristic(
            ZhijiaBleProtocol.CHAR_EVENTS,
            BluetoothGattCharacteristic.PROPERTY_NOTIFY,
            BluetoothGattCharacteristic.PERMISSION_READ,
        )
        eventCharacteristic = eventChar

        val stateCccd = BluetoothGattDescriptor(
            CLIENT_CONFIG,
            BluetoothGattDescriptor.PERMISSION_READ or BluetoothGattDescriptor.PERMISSION_WRITE,
        )
        stateChar.addDescriptor(stateCccd)

        val eventCccd = BluetoothGattDescriptor(
            CLIENT_CONFIG,
            BluetoothGattDescriptor.PERMISSION_READ or BluetoothGattDescriptor.PERMISSION_WRITE,
        )
        eventChar.addDescriptor(eventCccd)

        val provision = BluetoothGattCharacteristic(
            ZhijiaBleProtocol.CHAR_CLOUD_PROVISION,
            BluetoothGattCharacteristic.PROPERTY_WRITE,
            BluetoothGattCharacteristic.PERMISSION_WRITE,
        )
        provisionCharacteristic = provision

        val provisionStatus = BluetoothGattCharacteristic(
            ZhijiaBleProtocol.CHAR_CLOUD_PROVISION_STATUS,
            BluetoothGattCharacteristic.PROPERTY_READ,
            BluetoothGattCharacteristic.PERMISSION_READ,
        )
        provisionStatus.value = """{"status":"waiting"}""".toByteArray(Charsets.UTF_8)
        provisionStatusCharacteristic = provisionStatus

        service.addCharacteristic(info)
        service.addCharacteristic(stateChar)
        service.addCharacteristic(control)
        service.addCharacteristic(eventChar)
        service.addCharacteristic(provision)
        service.addCharacteristic(provisionStatus)
        return server.addService(service)
    }

    @SuppressLint("MissingPermission")
    private fun startAdvertise(adapter: BluetoothAdapter): Boolean {
        val gapName = ZhijiaBleProtocol.gapBroadcastName(deviceType)
        applyAdvertiseAdapterName(adapter, gapName)
        val settings = AdvertiseSettings.Builder()
            .setAdvertiseMode(AdvertiseSettings.ADVERTISE_MODE_LOW_LATENCY)
            .setConnectable(true)
            .setTimeout(0)
            .setTxPowerLevel(AdvertiseSettings.ADVERTISE_TX_POWER_HIGH)
            .build()
        // 主广播仅保留 Flags + 128 位服务 UUID（约 21 字节），供 ScanFilter.setServiceUuid 匹配
        val data = AdvertiseData.Builder()
            .setIncludeDeviceName(false)
            .addServiceUuid(ParcelUuid(ZhijiaBleProtocol.SERVICE_UUID))
            .build()
        // 扫描响应：优先塞入二进制制造商类型（约 12 字节 AD），再视剩余空间决定是否带完整本地名
        val typeTag = BleAdvertiseMfgCodec.encode(deviceType, advertiseSlotId)
        val scanBuilder = AdvertiseData.Builder()
            .addManufacturerData(BleAdvertiseLayout.MANUFACTURER_ID, typeTag)
        if (BleAdvertiseLayout.fitsScanResponseWithBinaryMfg(gapName)) {
            scanBuilder.setIncludeDeviceName(true)
        } else {
            scanBuilder.setIncludeDeviceName(false)
        }
        val scanResponse = scanBuilder.build()
        val advertiser = adapter.bluetoothLeAdvertiser ?: run {
            lastError = "本机未提供 BLE 广播器，无法开启设备程序模式。"
            return false
        }
        advertiser.startAdvertising(
            settings,
            data,
            scanResponse,
            advertiseCallback,
        )
        return true
    }

    @SuppressLint("MissingPermission")
    private fun applyAdvertiseAdapterName(adapter: BluetoothAdapter, gapName: String) {
        bluetoothNameStore.rememberOriginalIfNeeded(adapter.name)
        adapter.name = gapName
    }

    @SuppressLint("MissingPermission")
    private fun restoreAdapterName(adapter: BluetoothAdapter?) {
        val previous = bluetoothNameStore.originalName() ?: return
        adapter?.name = previous
        bluetoothNameStore.clearOriginal()
    }

    private fun advertiseFailureMessage(code: Int): String =
        when (code) {
            AdvertiseCallback.ADVERTISE_FAILED_DATA_TOO_LARGE ->
                "BLE 广播数据过长（ADVERTISE_FAILED_DATA_TOO_LARGE），请重试或切换设备类型。"
            AdvertiseCallback.ADVERTISE_FAILED_TOO_MANY_ADVERTISERS ->
                "BLE 广播器占用已满（ADVERTISE_FAILED_TOO_MANY_ADVERTISERS）。"
            AdvertiseCallback.ADVERTISE_FAILED_ALREADY_STARTED ->
                "BLE 广播已在运行（ADVERTISE_FAILED_ALREADY_STARTED）。"
            AdvertiseCallback.ADVERTISE_FAILED_INTERNAL_ERROR ->
                "BLE 广播内部错误（ADVERTISE_FAILED_INTERNAL_ERROR）。"
            AdvertiseCallback.ADVERTISE_FAILED_FEATURE_UNSUPPORTED ->
                "本机不支持当前 BLE 广播参数（ADVERTISE_FAILED_FEATURE_UNSUPPORTED）。"
            else -> "BLE 广播启动失败（错误码 $code）。"
        }

    private val advertiseCallback = object : AdvertiseCallback() {
        override fun onStartSuccess(settingsInEffect: AdvertiseSettings?) {
            advertising.set(true)
            onAdvertisingChanged?.invoke(true)
        }

        override fun onStartFailure(errorCode: Int) {
            val adapter = bluetoothManager.adapter
            val message = advertiseFailureMessage(errorCode)
            lastError = message
            advertising.set(false)
            restoreAdapterName(adapter)
            onAdvertisingChanged?.invoke(false)
            onAdvertiseFailed?.invoke(message)
        }
    }

    private val serverCallback = object : BluetoothGattServerCallback() {
        @SuppressLint("MissingPermission")
        override fun onConnectionStateChange(device: android.bluetooth.BluetoothDevice, status: Int, newState: Int) {
            val address = device.address
            when (newState) {
                android.bluetooth.BluetoothProfile.STATE_CONNECTED -> {
                    if (address != null) connectedAddresses.add(address)
                }
                android.bluetooth.BluetoothProfile.STATE_DISCONNECTED -> {
                    if (address != null) {
                        connectedAddresses.remove(address)
                        cloudProvisionPreparedByAddress.remove(address)
                    }
                }
            }
            connectedCount = connectedAddresses.size
            onConnectedCountChanged?.invoke(connectedCount)
        }

        override fun onCharacteristicReadRequest(
            device: android.bluetooth.BluetoothDevice,
            requestId: Int,
            offset: Int,
            characteristic: BluetoothGattCharacteristic,
        ) {
            val server = gattServer ?: return
            server.sendResponse(
                device,
                requestId,
                android.bluetooth.BluetoothGatt.GATT_SUCCESS,
                offset,
                characteristic.value,
            )
        }

        @SuppressLint("MissingPermission")
        override fun onCharacteristicWriteRequest(
            device: android.bluetooth.BluetoothDevice,
            requestId: Int,
            characteristic: BluetoothGattCharacteristic,
            preparedWrite: Boolean,
            responseNeeded: Boolean,
            offset: Int,
            value: ByteArray,
        ) {
            val server = gattServer ?: return
            if (characteristic.uuid == ZhijiaBleProtocol.CHAR_CLOUD_PROVISION) {
                val address = device.address
                if (preparedWrite) {
                    if (address != null) {
                        mergeCloudProvisionPreparedChunk(address, offset, value)
                    }
                    if (responseNeeded) {
                        server.sendResponse(
                            device,
                            requestId,
                            android.bluetooth.BluetoothGatt.GATT_SUCCESS,
                            offset,
                            value,
                        )
                    }
                    return
                }
                handleCloudProvisionWrite(value)
            } else if (characteristic.uuid == ZhijiaBleProtocol.CHAR_CONTROL && !cloudLinked) {
                val cmd = ZhijiaBleProtocol.decodeControl(value)
                if (cmd != null) {
                    applyLocalControl(cmd)
                }
            }
            if (responseNeeded) {
                server.sendResponse(
                    device,
                    requestId,
                    android.bluetooth.BluetoothGatt.GATT_SUCCESS,
                    offset,
                    value,
                )
            }
        }

        override fun onDescriptorReadRequest(
            device: android.bluetooth.BluetoothDevice,
            requestId: Int,
            offset: Int,
            descriptor: BluetoothGattDescriptor,
        ) {
            val server = gattServer ?: return
            server.sendResponse(
                device,
                requestId,
                android.bluetooth.BluetoothGatt.GATT_SUCCESS,
                offset,
                descriptor.value,
            )
        }

        override fun onDescriptorWriteRequest(
            device: android.bluetooth.BluetoothDevice,
            requestId: Int,
            descriptor: BluetoothGattDescriptor,
            preparedWrite: Boolean,
            responseNeeded: Boolean,
            offset: Int,
            value: ByteArray,
        ) {
            val server = gattServer ?: return
            if (responseNeeded) {
                descriptor.value = value
                server.sendResponse(
                    device,
                    requestId,
                    android.bluetooth.BluetoothGatt.GATT_SUCCESS,
                    offset,
                    value,
                )
            }
        }

        @SuppressLint("MissingPermission")
        override fun onExecuteWrite(
            device: android.bluetooth.BluetoothDevice,
            requestId: Int,
            execute: Boolean,
        ) {
            val server = gattServer ?: return
            val address = device.address
            if (address != null) {
                val assembled = cloudProvisionPreparedByAddress.remove(address)
                if (execute && assembled != null && assembled.isNotEmpty()) {
                    handleCloudProvisionWrite(assembled)
                }
            }
            server.sendResponse(
                device,
                requestId,
                android.bluetooth.BluetoothGatt.GATT_SUCCESS,
                0,
                null,
            )
        }
    }

    /** 把长写入的一个分包按 offset 写入缓存，供 [onExecuteWrite] 拼成完整 JSON。 */
    private fun mergeCloudProvisionPreparedChunk(address: String, offset: Int, chunk: ByteArray) {
        synchronized(cloudProvisionPreparedByAddress) {
            val existing = cloudProvisionPreparedByAddress[address] ?: ByteArray(0)
            val neededSize = offset + chunk.size
            val base = if (existing.size >= neededSize) {
                existing
            } else {
                val grown = ByteArray(neededSize)
                existing.copyInto(grown, endIndex = existing.size)
                grown
            }
            chunk.copyInto(base, destinationOffset = offset)
            cloudProvisionPreparedByAddress[address] = base
        }
    }

    private fun handleCloudProvisionWrite(value: ByteArray) {
        val text = value.toString(Charsets.UTF_8)
        val bundle = DeviceProgramCloudBundle.fromJson(text)
        val statusBytes = if (bundle == null) {
            """{"status":"error","message":"JSON 无效"}""".toByteArray(Charsets.UTF_8)
        } else {
            onCloudProvisionBundle?.invoke(bundle)
            """{"status":"ok"}""".toByteArray(Charsets.UTF_8)
        }
        provisionStatusCharacteristic?.value = statusBytes
    }

    @SuppressLint("MissingPermission")
    private fun pushStateToBleSubscribersIfNeeded() {
        if (cloudLinked) return
        pushStateBytes()
        val server = gattServer ?: return
        val characteristic = stateCharacteristic ?: return
        val adapter = bluetoothManager.adapter ?: return
        connectedAddresses.forEach { address ->
            val device = runCatching { adapter.getRemoteDevice(address) }.getOrNull() ?: return@forEach
            server.notifyCharacteristicChanged(device, characteristic, false)
        }
    }

    private fun pushStateBytes() {
        val bytes = ZhijiaBleProtocol.encodeState(state).toByteArray(Charsets.UTF_8)
        stateCharacteristic?.value = bytes
    }

    private fun refreshDeviceInfoBytes() {
        val bytes = ZhijiaBleProtocol.deviceInfoJson(deviceType, advertiseSlotId).toByteArray(Charsets.UTF_8)
        infoCharacteristic?.value = bytes
    }

    @SuppressLint("MissingPermission")
    private fun pushEventToBleSubscribers(event: DeviceProgramEvent) {
        if (cloudLinked) return
        val server = gattServer ?: return
        val characteristic = eventCharacteristic ?: return
        val bytes = ZhijiaBleProtocol.encodeEvent(event).toByteArray(Charsets.UTF_8)
        characteristic.value = bytes
        val adapter = bluetoothManager.adapter ?: return
        connectedAddresses.forEach { address ->
            val device = runCatching { adapter.getRemoteDevice(address) }.getOrNull() ?: return@forEach
            server.notifyCharacteristicChanged(device, characteristic, false)
        }
    }

    fun isAdvertising(): Boolean = advertising.get()

    /** 退出设备程序模式时恢复系统蓝牙名（若曾修改） */
    @SuppressLint("MissingPermission")
    fun restoreSystemBluetoothName() {
        restoreAdapterName(bluetoothManager.adapter)
    }

    private companion object {
        val CLIENT_CONFIG: UUID = UUID.fromString("00002902-0000-1000-8000-00805f9b34fb")
    }
}