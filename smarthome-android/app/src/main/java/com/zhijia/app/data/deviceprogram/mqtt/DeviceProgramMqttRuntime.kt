package com.zhijia.app.data.deviceprogram.mqtt

import android.util.Log
import com.google.gson.Gson
import com.zhijia.app.data.deviceprogram.DeviceControlCommand
import com.zhijia.app.data.deviceprogram.DeviceProgramCloudBundle
import com.zhijia.app.data.deviceprogram.DeviceProgramSelfReset
import com.zhijia.app.data.deviceprogram.DeviceProgramEvent
import com.zhijia.app.data.deviceprogram.DeviceProgramEvents
import com.zhijia.app.data.deviceprogram.DeviceProgramState
import com.zhijia.app.data.deviceprogram.DeviceProgramType
import com.zhijia.app.data.lab.LabEndpoints
import java.time.Instant
import java.util.UUID
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.eclipse.paho.client.mqttv3.IMqttDeliveryToken
import org.eclipse.paho.client.mqttv3.MqttCallback
import org.eclipse.paho.client.mqttv3.MqttClient
import org.eclipse.paho.client.mqttv3.MqttConnectOptions
import org.eclipse.paho.client.mqttv3.MqttMessage

/**
 * 设备程序端 MQTT 客户端：连云后上报 state、订阅 cmd，本地操作与云端遥控走同一主题。
 */
class DeviceProgramMqttRuntime(
    private val scope: CoroutineScope,
    private val gson: Gson = Gson(),
) {
    private var client: MqttClient? = null
    private var bundle: DeviceProgramCloudBundle? = null
    private var deviceType: DeviceProgramType = DeviceProgramType.Light
    private val fields = mutableMapOf<String, Any?>()
    /** 连续遥控时合并 state 上报，避免 Paho「过多发布」导致进程崩溃。 */
    private var coalescedStatePublishJob: Job? = null

    var onStateChanged: ((DeviceProgramState) -> Unit)? = null
    var onCloudStatusLine: ((String) -> Unit)? = null
    /** MQTT 真正连上或断开时通知（用于 cloudLinked，不要在收到蓝牙 bundle 时提前置 true） */
    var onMqttConnectedChanged: ((Boolean) -> Unit)? = null
    /** 云端 lifecycle removed 命中本设备时回调 */
    var onLifecycleUnbound: (() -> Unit)? = null
    /** 连接尝试失败（非用户主动 disconnect） */
    var onMqttConnectFailed: ((String) -> Unit)? = null

    fun isConnected(): Boolean = client?.isConnected == true

    fun snapshotFields(): Map<String, Any?> = fields.toMap()

    fun connect(cloud: DeviceProgramCloudBundle) {
        disconnect(notifyListeners = false)
        bundle = cloud
        deviceType = DeviceProgramType.fromWire(cloud.deviceTypeWire) ?: DeviceProgramType.Light
        fields.clear()
        fields.putAll(DeviceProgramMqttStateLogic.initialFields(deviceType))
        scope.launch { connectInternal(cloud) }
    }

    fun disconnect(notifyListeners: Boolean = true) {
        val cloud = bundle
        val mqtt = client
        if (mqtt?.isConnected == true && cloud != null) {
            publishOfflineRetain(cloud)
        }
        runCatching { mqtt?.disconnectForcibly(500) }
        client = null
        if (notifyListeners) {
            bundle = null
            onMqttConnectedChanged?.invoke(false)
        }
    }

    fun applyLocal(command: DeviceControlCommand) {
        if (!isConnected()) return
        DeviceProgramMqttStateLogic.applyLocalCommand(deviceType, fields, command)
        notifyUiState()
        schedulePublishState()
    }

    fun publishDeviceEvent(event: DeviceProgramEvent) {
        if (!isConnected()) return
        val cloud = bundle ?: return
        val (wire, message) = DeviceProgramEvents.mqttPayload(event)
        val topic = "home/${cloud.homeId}/device/${cloud.deviceId}/event"
        val body = mapOf(
            "event" to wire,
            "message" to message,
            "ts" to Instant.now().toString(),
        )
        scope.launch {
            publishJson(topic, body, qos = 1, retain = false)
        }
    }

    fun publishPrimaryEvent() {
        val event = DeviceProgramEvents.primaryFor(deviceType) ?: return
        publishDeviceEvent(event)
    }

    /**
     * 请求云端解除本模拟设备绑定（仅 dp-*；凭设备 MQTT 身份发 event，不走控制端账号）。
     */
    fun publishSelfResetRequest() {
        if (!isConnected()) return
        val cloud = bundle ?: return
        val topic = "home/${cloud.homeId}/device/${cloud.deviceId}/event"
        val body = mapOf(
            "event" to DeviceProgramSelfReset.MQTT_EVENT_WIRE,
            "deviceId" to cloud.deviceId,
            "homeId" to cloud.homeId,
        )
        scope.launch {
            publishJson(topic, body, qos = 1, retain = false)
        }
    }

    private fun notifyUiState() {
        val state = DeviceProgramMqttStateLogic.decodeState(deviceType, fields) ?: return
        onStateChanged?.invoke(state)
    }

    private suspend fun connectInternal(cloud: DeviceProgramCloudBundle) = withContext(Dispatchers.IO) {
        onCloudStatusLine?.invoke("正在连接 MQTT…")
        val broker = "tcp://${cloud.mqttHost}:${cloud.mqttPort}"
        val mqtt = MqttClient(broker, "dp-device-${UUID.randomUUID()}", null)
        mqtt.setCallback(object : MqttCallback {
            override fun connectionLost(cause: Throwable?) {
                client = null
                onMqttConnectedChanged?.invoke(false)
                onCloudStatusLine?.invoke("MQTT 已断开")
                Log.i(TAG, "device mqtt lost: ${cause?.message}")
            }

            override fun messageArrived(topic: String?, message: MqttMessage?) {
                val t = topic ?: return
                val text = message?.payload?.decodeToString().orEmpty()
                if (t.contains("/lifecycle")) {
                    handleLifecycleMessage(text, cloud)
                    return
                }
                if (!t.endsWith("/cmd")) return
                val map = runCatching {
                    @Suppress("UNCHECKED_CAST")
                    gson.fromJson(text, Map::class.java) as Map<String, Any?>
                }.getOrNull() ?: return
                DeviceProgramMqttStateLogic.applyMqttCommand(deviceType, fields, map)
                notifyUiState()
                schedulePublishState()
            }

            override fun deliveryComplete(token: IMqttDeliveryToken?) = Unit
        })
        val willTopic = LabEndpoints.deviceStateTopic(cloud.homeId, cloud.deviceId)
        val willPayload = gson.toJson(
            linkedMapOf(
                "online" to false,
                "deviceId" to cloud.deviceId,
                "homeId" to cloud.homeId,
            ),
        ).toByteArray()
        val options = MqttConnectOptions().apply {
            isCleanSession = true
            userName = cloud.mqttUsername
            password = cloud.mqttPassword.toCharArray()
            connectionTimeout = 12
            keepAliveInterval = 30
            setWill(willTopic, willPayload, 1, true)
        }
        runCatching {
            mqtt.connect(options)
            val cmdFilter = LabEndpoints.deviceCmdTopic(cloud.homeId, cloud.deviceId)
            mqtt.subscribe(cmdFilter, 1)
            mqtt.subscribe("home/${cloud.homeId}/lifecycle", 1)
            client = mqtt
            schedulePublishState(immediate = true)
            onMqttConnectedChanged?.invoke(true)
            onCloudStatusLine?.invoke("已连云，可通过 MQTT 同步")
            Log.i(TAG, "device mqtt connected to $broker as ${cloud.mqttUsername}")
        }.onFailure { error ->
            onMqttConnectFailed?.invoke(error.message ?: "未知错误")
            onCloudStatusLine?.invoke("MQTT 连接失败：${error.message}")
            Log.w(TAG, "device mqtt connect failed: ${error.message}")
        }
    }

    private fun schedulePublishState(immediate: Boolean = false) {
        coalescedStatePublishJob?.cancel()
        coalescedStatePublishJob = scope.launch {
            if (!immediate) {
                delay(STATE_PUBLISH_COALESCE_MS)
            }
            publishState()
        }
    }

    private suspend fun publishState() = withContext(Dispatchers.IO) {
        val cloud = bundle ?: return@withContext
        val mqtt = client ?: return@withContext
        if (!mqtt.isConnected) return@withContext
        val topic = LabEndpoints.deviceStateTopic(cloud.homeId, cloud.deviceId)
        val body = linkedMapOf<String, Any?>().apply {
            putAll(fields)
            put("online", true)
            put("deviceId", cloud.deviceId)
            put("homeId", cloud.homeId)
            put("deviceType", cloud.deviceTypeWire)
            put("ts", Instant.now().toString())
        }
        publishJson(topic, body, qos = 1, retain = true)
    }

    private fun handleLifecycleMessage(text: String, cloud: DeviceProgramCloudBundle) {
        val map = runCatching {
            @Suppress("UNCHECKED_CAST")
            gson.fromJson(text, Map::class.java) as Map<String, Any?>
        }.getOrNull() ?: return
        val eventType = map["type"]?.toString()
        if (eventType != "removed") return
        val targetId = DeviceLifecycleIds.removedDeviceId(map) ?: return
        if (targetId != cloud.deviceId) return
        disconnect()
        onLifecycleUnbound?.invoke()
        onCloudStatusLine?.invoke("云端已解绑本设备，MQTT 已断开。")
    }

    /** 主动断开前上报离线，与遗嘱互补。 */
    private fun publishOfflineRetain(cloud: DeviceProgramCloudBundle) {
        val topic = LabEndpoints.deviceStateTopic(cloud.homeId, cloud.deviceId)
        val body = linkedMapOf<String, Any?>(
            "online" to false,
            "deviceId" to cloud.deviceId,
            "homeId" to cloud.homeId,
        )
        publishJson(topic, body, qos = 1, retain = true)
    }

    private fun publishJson(topic: String, body: Any, qos: Int, retain: Boolean) {
        val mqtt = client ?: return
        if (!mqtt.isConnected) return
        runCatching {
            val bytes = gson.toJson(body).toByteArray()
            mqtt.publish(topic, MqttMessage(bytes).apply {
                this.qos = qos
                isRetained = retain
            })
        }.onFailure { error ->
            Log.w(TAG, "mqtt publish failed on $topic: ${error.message}")
        }
    }

    private companion object {
        const val TAG = "DpMqttRuntime"
        const val STATE_PUBLISH_COALESCE_MS = 200L
    }
}