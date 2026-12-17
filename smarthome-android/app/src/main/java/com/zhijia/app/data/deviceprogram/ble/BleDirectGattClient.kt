package com.zhijia.app.data.deviceprogram.ble

import android.annotation.SuppressLint
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothGatt
import android.bluetooth.BluetoothGattCallback
import android.bluetooth.BluetoothGattCharacteristic
import android.bluetooth.BluetoothGattDescriptor
import android.bluetooth.BluetoothGattService
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.content.Context
import android.os.Handler
import android.os.Looper
import com.zhijia.app.data.deviceprogram.DeviceControlCommand
import com.zhijia.app.data.deviceprogram.DeviceProgramCodec
import com.zhijia.app.data.deviceprogram.DeviceProgramEvent
import com.zhijia.app.data.deviceprogram.DeviceProgramState
import com.zhijia.app.data.deviceprogram.DeviceProgramType
import com.zhijia.app.data.deviceprogram.GattSetupPipeline
import com.zhijia.app.data.deviceprogram.ZhijiaBleProtocol
import java.util.ArrayDeque
import java.util.UUID

/**
 * 控制端：连接设备程序 GATT 服务。Android 同一时刻只允许一个 GATT 操作，故用队列串行执行。
 * API 33 以下只有旧版 [onCharacteristicRead]（无 byte[] 参数），必须与新版共用同一套队列推进逻辑。
 */
class BleDirectGattClient(
    context: Context,
    private val onConnectionChanged: (Boolean) -> Unit,
    private val onDeviceType: (String) -> Unit,
    private val onState: (DeviceProgramState?) -> Unit,
    private val onEvent: (DeviceProgramEvent) -> Unit,
    private val onSetupFinished: (Boolean) -> Unit,
    private val onError: (String) -> Unit,
) {
    private val appContext = context.applicationContext
    private val mainHandler = Handler(Looper.getMainLooper())
    private var gatt: BluetoothGatt? = null
    private var deviceTypeWire: String = DeviceProgramType.Light.wire
    private var wasConnected: Boolean = false

    private val setupQueue = ArrayDeque<SetupStep>()
    private var setupActive: Boolean = false

    private val setupTimeoutRunnable = Runnable {
        failSetup("GATT 初始化超时（15 秒），请返回重新扫描并连接。")
    }

    private sealed class SetupStep {
        data class ReadCharacteristic(val characteristic: BluetoothGattCharacteristic) : SetupStep()
        data class EnableNotify(val characteristic: BluetoothGattCharacteristic) : SetupStep()
    }

    @SuppressLint("MissingPermission")
    fun connect(address: String) {
        disconnect(notifyDisconnected = false)
        val manager = appContext.getSystemService(Context.BLUETOOTH_SERVICE) as BluetoothManager
        val device: BluetoothDevice =
            manager.adapter?.getRemoteDevice(address) ?: run {
                onError("无效蓝牙地址。")
                return
            }
        setupQueue.clear()
        setupActive = false
        cancelSetupTimeout()
        gatt = device.connectGatt(appContext, false, gattCallback, BluetoothDevice.TRANSPORT_LE)
    }

    @SuppressLint("MissingPermission")
    fun disconnect(notifyDisconnected: Boolean = true) {
        val hadConnection = wasConnected
        val hadGatt = gatt != null
        cancelSetupTimeout()
        gatt?.let {
            it.disconnect()
            it.close()
        }
        gatt = null
        wasConnected = false
        setupQueue.clear()
        setupActive = false
        if (notifyDisconnected && (hadConnection || hadGatt)) {
            mainHandler.post { onConnectionChanged(false) }
        }
    }

    @SuppressLint("MissingPermission")
    fun send(command: DeviceControlCommand) {
        val characteristic = gatt?.getService(ZhijiaBleProtocol.SERVICE_UUID)
            ?.getCharacteristic(ZhijiaBleProtocol.CHAR_CONTROL)
        if (characteristic == null) {
            onError("尚未连上设备或找不到控制特征。")
            return
        }
        characteristic.writeType = BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT
        characteristic.value = ZhijiaBleProtocol.encodeControl(command).toByteArray(Charsets.UTF_8)
        val ok = gatt?.writeCharacteristic(characteristic) == true
        if (!ok) onError("控制指令写入失败（GATT 忙或未连接）。")
    }

    private val gattCallback = object : BluetoothGattCallback() {
        @SuppressLint("MissingPermission")
        override fun onConnectionStateChange(gatt: BluetoothGatt, status: Int, newState: Int) {
            when (newState) {
                BluetoothProfile.STATE_CONNECTED -> {
                    if (status != BluetoothGatt.GATT_SUCCESS) {
                        failConnectionImmediately("蓝牙连接异常（状态码 $status）。")
                        return
                    }
                    wasConnected = true
                    mainHandler.post { onConnectionChanged(true) }
                    gatt.discoverServices()
                }
                BluetoothProfile.STATE_DISCONNECTED -> {
                    val hadBeenConnected = wasConnected
                    wasConnected = false
                    cancelSetupTimeout()
                    setupQueue.clear()
                    setupActive = false
                    mainHandler.post {
                        onConnectionChanged(false)
                        if (!hadBeenConnected || status != BluetoothGatt.GATT_SUCCESS) {
                            val hint = when (status) {
                                133 -> "蓝牙连接失败（133，可重启蓝牙或靠近设备后重试）。"
                                else -> "蓝牙连接失败（状态码 $status）。"
                            }
                            onError(hint)
                        }
                    }
                }
            }
        }

        @SuppressLint("MissingPermission")
        override fun onServicesDiscovered(gatt: BluetoothGatt, status: Int) {
            if (status != BluetoothGatt.GATT_SUCCESS) {
                failSetup("读取 GATT 服务失败（$status）。")
                return
            }
            val service = gatt.getService(ZhijiaBleProtocol.SERVICE_UUID) ?: run {
                failSetup("未找到智家设备程序服务。")
                return
            }
            buildSetupQueue(service)
            setupActive = true
            armSetupTimeout()
            runNextSetupStep(gatt)
        }

        override fun onCharacteristicRead(
            gatt: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic,
            value: ByteArray,
            status: Int,
        ) {
            completeCharacteristicRead(gatt, characteristic, status, value)
        }

        @Suppress("DEPRECATION")
        override fun onCharacteristicRead(
            gatt: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic,
            status: Int,
        ) {
            @Suppress("DEPRECATION")
            val value = characteristic.value
            completeCharacteristicRead(gatt, characteristic, status, value)
        }

        override fun onCharacteristicChanged(
            gatt: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic,
            value: ByteArray,
        ) {
            handlePayload(characteristic.uuid, value)
        }

        @Suppress("DEPRECATION")
        override fun onCharacteristicChanged(
            gatt: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic,
        ) {
            @Suppress("DEPRECATION")
            val value = characteristic.value ?: return
            handlePayload(characteristic.uuid, value)
        }

        override fun onDescriptorWrite(
            gatt: BluetoothGatt,
            descriptor: BluetoothGattDescriptor,
            status: Int,
        ) {
            if (!setupActive) return
            if (status != BluetoothGatt.GATT_SUCCESS) {
                failSetup("订阅通知失败（${descriptor.uuid}，$status）。")
                return
            }
            runNextSetupStep(gatt)
        }
    }

    private fun completeCharacteristicRead(
        gatt: BluetoothGatt,
        characteristic: BluetoothGattCharacteristic,
        status: Int,
        value: ByteArray?,
    ) {
        if (!setupActive) {
            if (status == BluetoothGatt.GATT_SUCCESS && value != null) {
                handlePayload(characteristic.uuid, value)
            }
            return
        }
        val step = GattSetupPipeline.characteristicReadDuringSetup(status, value)
        if (!step.shouldAdvance) {
            failSetup(step.errorMessage ?: "读取特征失败。")
            return
        }
        handlePayload(characteristic.uuid, value!!)
        runNextSetupStep(gatt)
    }

    private fun buildSetupQueue(service: BluetoothGattService) {
        setupQueue.clear()
        service.getCharacteristic(ZhijiaBleProtocol.CHAR_DEVICE_INFO)?.let {
            setupQueue.add(SetupStep.ReadCharacteristic(it))
        }
        service.getCharacteristic(ZhijiaBleProtocol.CHAR_STATE)?.let { stateChar ->
            setupQueue.add(SetupStep.EnableNotify(stateChar))
            setupQueue.add(SetupStep.ReadCharacteristic(stateChar))
        }
        service.getCharacteristic(ZhijiaBleProtocol.CHAR_EVENTS)?.let { eventChar ->
            setupQueue.add(SetupStep.EnableNotify(eventChar))
        }
    }

    @SuppressLint("MissingPermission")
    private fun runNextSetupStep(gatt: BluetoothGatt) {
        val step = setupQueue.poll() ?: run {
            finishSetupSuccess()
            return
        }
        when (step) {
            is SetupStep.ReadCharacteristic -> {
                if (!gatt.readCharacteristic(step.characteristic)) {
                    failSetup("无法发起读取 ${step.characteristic.uuid}（GATT 忙）。")
                }
            }
            is SetupStep.EnableNotify -> {
                if (!gatt.setCharacteristicNotification(step.characteristic, true)) {
                    failSetup("无法打开本地通知开关。")
                    return
                }
                val cccd = step.characteristic.getDescriptor(CLIENT_CONFIG_DESCRIPTOR)
                if (cccd == null) {
                    failSetup("特征缺少 CCCD 描述符。")
                    return
                }
                cccd.value = BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE
                if (!gatt.writeDescriptor(cccd)) {
                    failSetup("无法写入 CCCD（GATT 忙）。")
                }
            }
        }
    }

    private fun finishSetupSuccess() {
        setupActive = false
        cancelSetupTimeout()
        mainHandler.post { onSetupFinished(true) }
    }

    private fun failSetup(message: String) {
        setupActive = false
        setupQueue.clear()
        cancelSetupTimeout()
        mainHandler.post {
            onError(message)
            onSetupFinished(false)
        }
    }

    private fun failConnectionImmediately(message: String) {
        wasConnected = false
        mainHandler.post {
            onConnectionChanged(false)
            onError(message)
        }
    }

    private fun armSetupTimeout() {
        cancelSetupTimeout()
        mainHandler.postDelayed(setupTimeoutRunnable, SETUP_TIMEOUT_MS)
    }

    private fun cancelSetupTimeout() {
        mainHandler.removeCallbacks(setupTimeoutRunnable)
    }

    private fun handlePayload(uuid: UUID, value: ByteArray) {
        when (uuid) {
            ZhijiaBleProtocol.CHAR_DEVICE_INFO -> {
                val text = value.toString(Charsets.UTF_8)
                val type = DeviceProgramCodec.parseTypeFromDeviceInfo(text) ?: deviceTypeWire
                deviceTypeWire = type
                mainHandler.post { onDeviceType(type) }
            }
            ZhijiaBleProtocol.CHAR_STATE -> {
                val text = value.toString(Charsets.UTF_8)
                val state = ZhijiaBleProtocol.decodeState(deviceTypeWire, text)
                mainHandler.post { onState(state) }
            }
            ZhijiaBleProtocol.CHAR_EVENTS -> {
                val event = ZhijiaBleProtocol.decodeEvent(value) ?: return
                mainHandler.post { onEvent(event) }
            }
        }
    }

    private companion object {
        val CLIENT_CONFIG_DESCRIPTOR: UUID = UUID.fromString("00002902-0000-1000-8000-00805f9b34fb")
        const val SETUP_TIMEOUT_MS = 15_000L
    }
}