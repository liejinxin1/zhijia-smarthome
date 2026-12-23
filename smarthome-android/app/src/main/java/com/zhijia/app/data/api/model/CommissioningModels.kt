package com.zhijia.app.data.api.model

import com.google.gson.annotations.JsonAdapter
import com.google.gson.annotations.SerializedName

data class DeviceProgramAllocateRequest(
    @SerializedName("device_type") val deviceType: String,
    @SerializedName("name") val name: String? = null,
    // home_id、session_id 从路径改到 Body，字段名与 Java 一致
    @SerializedName("home_id") val homeId: String? = null,
    @SerializedName("session_id") val sessionId: String? = null,
)

data class DeviceProgramAllocateResponse(
    @SerializedName("client_device_temp_id") val clientDeviceTempId: String,
    @SerializedName("device_type") val deviceType: String,
    @SerializedName("mqtt_port") val mqttPort: Int,
    @SerializedName("mqtt_username") val mqttUsername: String,
    @SerializedName("mqtt_password") val mqttPassword: String,
) {
    override fun toString(): String =
        "DeviceProgramAllocateResponse(id=$clientDeviceTempId, port=$mqttPort, user=$mqttUsername, password=***)"
}

data class OpenSessionRequest(
    @SerializedName("channel") val channel: String,
    @SerializedName("hint") val hint: String? = null,
    @SerializedName("client_session_id") val clientSessionId: String? = null,
    // 打开配网会话时，家庭编号放在 Body，不再放进路径
    @SerializedName("home_id") val homeId: String? = null,
)

/** 取消配网会话：原来路径里的编号改到 Body。 */
data class CancelSessionRequest(
    @SerializedName("home_id") val homeId: String,
    @SerializedName("session_id") val sessionId: String,
)

data class OpenSessionResponse(
    @SerializedName("session_id") val sessionId: String,
    @SerializedName("expires_in") val expiresIn: Long,
    @SerializedName("commissioning_token") val commissioningToken: String,
    @SerializedName("home_id") val homeId: String,
    @SerializedName("channel") val channel: String,
) {
    override fun toString(): String = "OpenSessionResponse(sessionId=$sessionId, channel=$channel)"
}

data class SessionStatusResponse(
    @SerializedName("status") val status: String,
    @SerializedName("channel") val channel: String,
    @SerializedName("error_code") val errorCode: String? = null,
    @SerializedName("device_id") val deviceId: String? = null,
    @SerializedName("updated_at") val updatedAt: String,
)

data class CommissionedRequest(
    @SerializedName("session_id") val sessionId: String,
    @SerializedName("commissioning_token") val commissioningToken: String,
    @SerializedName("channel") val channel: String,
    @SerializedName("adapter") val adapter: String,
    @SerializedName("public_key") val publicKey: String? = null,
    @SerializedName("node_ids") val nodeIds: List<String>? = null,
    @SerializedName("model") val model: String? = null,
    @SerializedName("manufacturer") val manufacturer: String? = null,
    @SerializedName("serial_hint") val serialHint: String? = null,
    @SerializedName("capabilities_hint") val capabilitiesHint: Map<String, Any?>? = null,
    @SerializedName("client_device_temp_id") val clientDeviceTempId: String? = null,
    // 家庭编号从路径改到 Body；session_id 本来就在 Body 里
    @SerializedName("home_id") val homeId: String? = null,
) {
    override fun toString(): String = "CommissionedRequest(sessionId=$sessionId, channel=$channel, adapter=$adapter)"
}

data class CloudDevice(
    @SerializedName("id") val id: String,
    @SerializedName("home_id") val homeId: String,
    @SerializedName("name") val name: String?,
    @SerializedName("adapter") val adapter: String,
    @SerializedName("status") val status: String,
    @SerializedName("created_at") val createdAt: String,
    @SerializedName("online") val online: Boolean = false,
    @SerializedName("capabilities_status") val capabilitiesStatus: String = "pending",
    @SerializedName("cloud_dependent") val cloudDependent: Boolean = false,
    @SerializedName("model") val model: String? = null,
    @SerializedName("manufacturer") val manufacturer: String? = null,
    /** 列表接口返回的云端能力/状态快照（与详情 capabilities 同源字段）。 */
    @SerializedName("capabilities") val capabilities: Map<String, Any?>? = null,
)

data class CommissionedResponse(
    @SerializedName("device") val device: CloudDevice,
    @SerializedName("lifecycle_event_id") val lifecycleEventId: String,
    @SerializedName("capabilities_status") val capabilitiesStatus: String,
)

data class DeviceListResponse(
    @SerializedName("devices") val devices: List<CloudDevice>,
)

/** 产品发现接口：`GET /v1/devices:discoverable?home_id=` */
data class DiscoverableDevice(
    @SerializedName("id") val id: String,
    @SerializedName("name") val name: String? = null,
    @SerializedName("device_type") val deviceType: String? = null,
    @SerializedName("model") val model: String? = null,
    @SerializedName("manufacturer") val manufacturer: String? = null,
    @JsonAdapter(CapabilitiesHintDeserializer::class)
    @SerializedName("capabilities_hint") val capabilitiesHint: Map<String, Any?>? = null,
    @SerializedName("adapter_hint") val adapterHint: String? = null,
)

data class DiscoverableDeviceListResponse(
    @SerializedName("devices") val devices: List<DiscoverableDevice> = emptyList(),
)

data class DeviceDetail(
    @SerializedName("id") val id: String,
    @SerializedName("home_id") val homeId: String,
    @SerializedName("name") val name: String?,
    @SerializedName("adapter") val adapter: String,
    @SerializedName("online") val online: Boolean,
    @SerializedName("capabilities_status") val capabilitiesStatus: String,
    @SerializedName("cloud_dependent") val cloudDependent: Boolean,
    @SerializedName("model") val model: String?,
    @SerializedName("manufacturer") val manufacturer: String?,
    @SerializedName("capabilities") val capabilities: Map<String, Any?>? = null,
    @SerializedName("created_at") val createdAt: String,
)

/** 能力探测：home_id、device_id 放在 Body。 */
data class ProbeCapabilitiesRequest(
    @SerializedName("home_id") val homeId: String,
    @SerializedName("device_id") val deviceId: String,
)

data class ProbeResponse(
    @SerializedName("job_id") val jobId: String,
    @SerializedName("status") val status: String,
    @SerializedName("capabilities") val capabilities: Map<String, Any?>? = null,
    @SerializedName("probed_at") val probedAt: String? = null,
)

data class TransferRequest(
    @SerializedName("expires_in") val expiresIn: Long? = null,
    // 转移设备：家庭和设备编号放进 Body，expires_in 仍是原来的业务字段
    @SerializedName("home_id") val homeId: String? = null,
    @SerializedName("device_id") val deviceId: String? = null,
)

data class TransferResponse(
    @SerializedName("transfer_token") val transferToken: String,
    @SerializedName("expires_at") val expiresAt: String,
    @SerializedName("redeem_url_hint") val redeemUrlHint: String,
) {
    override fun toString(): String = "TransferResponse(expiresAt=$expiresAt)"
}

data class ClaimRequest(
    @SerializedName("transfer_token") val transferToken: String,
    // 认领转移：home_id 从路径改到 Body；transfer_token 保留
    @SerializedName("home_id") val homeId: String? = null,
) {
    override fun toString(): String = "ClaimRequest"
}
