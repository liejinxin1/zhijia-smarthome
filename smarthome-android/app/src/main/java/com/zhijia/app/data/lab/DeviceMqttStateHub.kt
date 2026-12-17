package com.zhijia.app.data.lab

import android.util.Log
import com.google.gson.Gson
import java.util.UUID
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.eclipse.paho.client.mqttv3.IMqttDeliveryToken
import org.eclipse.paho.client.mqttv3.MqttCallback
import org.eclipse.paho.client.mqttv3.MqttClient
import org.eclipse.paho.client.mqttv3.MqttConnectOptions
import org.eclipse.paho.client.mqttv3.MqttMessage

enum class MqttConnectionStatus {
    /** Mock 内建或未进家 */
    Idle,
    Connecting,
    Connected,
    Disconnected,
    Reconnecting,
}

/**
 * App 接实验室（Wave1）下订阅 `home/{homeId}/#`，解析 state 与 lifecycle 事件。
 */
class DeviceMqttStateHub(
    private val backendPrefs: DebugBackendPreferences,
    private val scope: CoroutineScope,
    private val gson: Gson = Gson(),
) {
    private val _states = MutableStateFlow<Map<String, DeviceLiveState>>(emptyMap())
    val states: StateFlow<Map<String, DeviceLiveState>> = _states.asStateFlow()

    private val _connectionStatus = MutableStateFlow(MqttConnectionStatus.Idle)
    val connectionStatus: StateFlow<MqttConnectionStatus> = _connectionStatus.asStateFlow()

    private val _lifecyclePulse = MutableSharedFlow<Unit>(extraBufferCapacity = 8)
    val lifecyclePulse: SharedFlow<Unit> = _lifecyclePulse.asSharedFlow()

    private val _deviceEvents = MutableSharedFlow<DeviceMqttEvent>(extraBufferCapacity = 16)
    val deviceEvents: SharedFlow<DeviceMqttEvent> = _deviceEvents.asSharedFlow()

    private val clientRef = AtomicReference<MqttClient?>(null)
    private var activeHomeId: String? = null
    private val reconnecting = AtomicBoolean(false)
    private var reconnectAttempts = 0

    fun onBackendConfigChanged() {
        reconnectAttempts = 0
        scope.launch {
            disconnectInternal(clearStates = true)
            _connectionStatus.value = MqttConnectionStatus.Idle
        }
    }

    fun syncForPhase(homeId: String?, force: Boolean = false) {
        if (!backendPrefs.usesLocalFakeCloud() || homeId.isNullOrBlank()) {
            disconnect()
            return
        }
        if (!force && homeId == activeHomeId && clientRef.get()?.isConnected == true) return
        reconnectAttempts = 0
        scope.launch { connect(homeId) }
    }

    fun disconnect() {
        scope.launch {
            disconnectInternal(clearStates = true)
            _connectionStatus.value = MqttConnectionStatus.Idle
        }
    }

    fun liveState(deviceId: String): DeviceLiveState? = _states.value[deviceId]

    fun isLabConnected(): Boolean = _connectionStatus.value == MqttConnectionStatus.Connected

    suspend fun publishCommand(
        homeId: String,
        deviceId: String,
        fields: Map<String, Any?>,
    ): Boolean = withContext(Dispatchers.IO) {
        val client = clientRef.get() ?: return@withContext false
        if (!client.isConnected) return@withContext false
        val topic = LabEndpoints.deviceCmdTopic(homeId, deviceId)
        val payload = gson.toJson(fields).toByteArray()
        runCatching {
            client.publish(topic, MqttMessage(payload).apply { qos = 1 })
            Log.i(TAG, "MQTT cmd $topic")
            true
        }.getOrElse { error ->
            Log.w(TAG, "MQTT publish failed: ${error.message}")
            false
        }
    }

    private suspend fun connect(homeId: String) = withContext(Dispatchers.IO) {
        disconnectInternal(clearStates = false)
        activeHomeId = homeId
        _connectionStatus.value = MqttConnectionStatus.Connecting
        val broker = backendPrefs.mqttBrokerUrl()
        val clientId = "zhijia-${UUID.randomUUID()}"
        val client = MqttClient(broker, clientId, null)
        client.setCallback(object : MqttCallback {
            override fun connectionLost(cause: Throwable?) {
                Log.i(TAG, "MQTT connection lost: ${cause?.message}")
                clientRef.compareAndSet(client, null)
                _connectionStatus.value = MqttConnectionStatus.Disconnected
                scheduleReconnect()
            }

            override fun messageArrived(topic: String?, message: MqttMessage?) {
                val t = topic ?: return
                val payload = message?.payload?.decodeToString().orEmpty()
                if (isLifecycleTopic(t)) {
                    _lifecyclePulse.tryEmit(Unit)
                }
                parseStateMessage(t, payload)?.let { (deviceId, state) ->
                    _states.value = _states.value + (deviceId to state)
                }
                parseEventMessage(t, payload)?.let { event ->
                    _deviceEvents.tryEmit(event)
                }
            }

            override fun deliveryComplete(token: IMqttDeliveryToken?) = Unit
        })
        val options = MqttConnectOptions().apply {
            isCleanSession = true
            connectionTimeout = 10
            keepAliveInterval = 30
            isAutomaticReconnect = false
        }
        runCatching {
            client.connect(options)
            client.subscribe(LabEndpoints.homeTopicFilter(homeId), 1)
            clientRef.set(client)
            reconnectAttempts = 0
            _connectionStatus.value = MqttConnectionStatus.Connected
            Log.i(TAG, "MQTT subscribed ${LabEndpoints.homeTopicFilter(homeId)} @ $broker")
        }.onFailure { error ->
            Log.w(TAG, "MQTT connect failed: ${error.message}")
            runCatching { client.disconnectForcibly(500) }
            clientRef.set(null)
            activeHomeId = null
            _connectionStatus.value = MqttConnectionStatus.Disconnected
            scheduleReconnect()
        }
    }

    private fun scheduleReconnect() {
        val homeId = activeHomeId ?: return
        if (!backendPrefs.usesLocalFakeCloud()) return
        if (!reconnecting.compareAndSet(false, true)) return
        scope.launch(Dispatchers.IO) {
            try {
                if (reconnectAttempts >= MAX_RECONNECT_ATTEMPTS) {
                    _connectionStatus.value = MqttConnectionStatus.Disconnected
                    return@launch
                }
                reconnectAttempts++
                _connectionStatus.value = MqttConnectionStatus.Reconnecting
                delay(RECONNECT_DELAY_MS * reconnectAttempts)
                if (activeHomeId == homeId && backendPrefs.usesLocalFakeCloud()) {
                    connect(homeId)
                }
            } finally {
                reconnecting.set(false)
            }
        }
    }

    private suspend fun disconnectInternal(clearStates: Boolean) {
        runCatching { clientRef.getAndSet(null)?.disconnectForcibly(1_000) }
        activeHomeId = null
        if (clearStates) {
            _states.value = emptyMap()
        }
    }

    private fun isLifecycleTopic(topic: String): Boolean {
        if (topic.contains("/lifecycle")) return true
        if (topic.contains("/events")) return true
        return topic.endsWith("/commissioned") || topic.contains("commissioned")
    }

    private fun parseEventMessage(topic: String, payload: String): DeviceMqttEvent? {
        if (!topic.contains("/device/") || !topic.endsWith("/event")) return null
        val parts = topic.split('/')
        if (parts.size < 5 || parts[0] != "home" || parts[2] != "device" || parts[4] != "event") {
            return null
        }
        val deviceId = parts[3]
        val map = runCatching {
            @Suppress("UNCHECKED_CAST")
            gson.fromJson(payload, Map::class.java) as Map<String, Any?>
        }.getOrNull()
        val eventWire = map?.get("event")?.toString().orEmpty()
        val message = map?.get("message")?.toString().orEmpty()
        val summary = when (eventWire) {
            "motion_linger" -> message.ifBlank { "有人徘徊" }
            "lamp_fault" -> message.ifBlank { "灯芯过热保护" }
            "door_unlocked" -> message.ifBlank { "门外有人" }
            "fan_stall" -> message.ifBlank { "风扇堵转" }
            "filter_reminder" -> message.ifBlank { "滤网需清洗" }
            eventWire -> message.ifBlank { eventWire }
            else -> message.ifBlank { payload }
        }
        return DeviceMqttEvent(deviceId = deviceId, summary = summary, raw = payload)
    }

    private fun parseStateMessage(topic: String, payload: String): Pair<String, DeviceLiveState>? {
        if (!topic.contains("/device/") || !topic.endsWith("/state")) return null
        val parts = topic.split('/')
        if (parts.size < 5 || parts[0] != "home" || parts[2] != "device" || parts[4] != "state") {
            return null
        }
        val deviceId = parts[3]
        val map = runCatching {
            @Suppress("UNCHECKED_CAST")
            gson.fromJson(payload, Map::class.java) as Map<String, Any?>
        }.getOrElse {
            if (payload.isBlank()) emptyMap() else return deviceId to DeviceLiveState(raw = payload, summary = payload)
        }
        return deviceId to DeviceLiveState(
            raw = payload,
            summary = summarize(deviceId, map),
            fields = map,
        )
    }

    private fun summarize(deviceId: String, fields: Map<String, Any?>): String {
        val id = deviceId.lowercase()
        if (id.startsWith("lock-") || fields.containsKey("lock_state") || fields.containsKey("locked")) {
            val lockedLabel = when (val locked = fields["locked"]) {
                is Boolean -> if (locked) "locked" else "unlocked"
                else -> fields["lock_state"]?.toString()
            }
            return listOfNotNull(
                lockedLabel?.let { "锁：$it" },
                fields["battery"]?.let { "电量：$it" },
            ).joinToString(" · ").ifBlank { gson.toJson(fields) }
        }
        if (id.startsWith("light-") || fields.containsKey("on") || fields.containsKey("brightness")) {
            val on = fields["on"] ?: fields["power"]
            if (on != null) {
                val lit = on == true || on.toString() == "true" || on == 1.0
                return "灯：${if (lit) "开" else "关"}"
            }
        }
        if (id.startsWith("ac-") || fields.containsKey("target_temp")) {
            return listOfNotNull(
                fields["power"]?.let { "空调：$it" },
                fields["target_temp"]?.let { "目标 ${it}°" },
            ).joinToString(" · ").ifBlank { gson.toJson(fields) }
        }
        if (id.startsWith("curtain-") || fields.containsKey("position")) {
            return fields["position"]?.let { "窗帘：$it%" } ?: gson.toJson(fields)
        }
        return gson.toJson(fields)
    }

    private companion object {
        const val TAG = "ZhijiaMqtt"
        const val MAX_RECONNECT_ATTEMPTS = 5
        const val RECONNECT_DELAY_MS = 1_500L
    }
}

data class DeviceLiveState(
    val raw: String,
    val summary: String,
    val fields: Map<String, Any?> = emptyMap(),
)

/** 设备经 MQTT `.../event` 上报的 JSON（如 motion_linger） */
data class DeviceMqttEvent(
    val deviceId: String,
    val summary: String,
    val raw: String,
)
