package com.zhijia.app.data.api.mock

import com.zhijia.app.data.api.ApiError
import com.zhijia.app.data.api.ApiResult
import com.zhijia.app.data.api.CommissioningApi
import com.zhijia.app.data.api.model.Ack
import com.zhijia.app.data.api.model.ClaimRequest
import com.zhijia.app.data.api.model.CloudDevice
import com.zhijia.app.data.api.model.CommissionedRequest
import com.zhijia.app.data.api.model.CommissionedResponse
import com.zhijia.app.data.api.model.DeviceDetail
import com.zhijia.app.data.api.model.DeviceListResponse
import com.zhijia.app.data.api.model.DeviceProgramAllocateRequest
import com.zhijia.app.data.api.model.DeviceProgramAllocateResponse
import com.zhijia.app.data.api.model.DiscoverableDevice
import com.zhijia.app.data.api.model.DiscoverableDeviceListResponse
import com.zhijia.app.data.api.model.OtpPurpose
import com.zhijia.app.data.api.model.OpenSessionRequest
import com.zhijia.app.data.api.model.OpenSessionResponse
import com.zhijia.app.data.api.model.ProbeResponse
import com.zhijia.app.data.api.model.SessionStatusResponse
import com.zhijia.app.data.api.model.TransferRequest
import com.zhijia.app.data.api.model.TransferResponse
import com.zhijia.app.data.provision.DeviceCatalog
import com.zhijia.app.data.provision.DeviceLifecycleEvent
import com.zhijia.app.data.provision.FakeEventBus
import com.zhijia.app.data.provision.LifecycleEnvelope
import java.time.Instant
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.UUID

/**
 * 配网云侧替身。不读取、不保存 Wi-Fi 密码。
 * Mock 不拼 HTTP 路径；真接口已把 home_id / session_id / device_id 改到查询参数或 Body。
 * 无设备时仍用内存数据演示，字段含义与 Java 真云一致。
 */
class MockCommissioning(
    private val backend: MockBackend,
    private val catalog: DeviceCatalog = DeviceCatalog(),
    val bus: FakeEventBus = FakeEventBus(),
    private val clock: () -> Instant = { Instant.now() },
    private val ids: () -> String = { UUID.randomUUID().toString() },
    private val probeDelayMs: Long = 0,
) : CommissioningApi {
    private val sessions = mutableMapOf<String, SessionRecord>()
    private val devices = mutableListOf<DeviceRecord>()
    private val deviceProgramSlots = mutableMapOf<String, DeviceProgramAllocateResponse>()
    private val transfers = mutableMapOf<String, TransferRecord>()
    private var failNextProbe = false

    override fun failNextProbe() {
        failNextProbe = true
    }

    override suspend fun openSession(
        accessToken: String,
        homeId: String,
        body: OpenSessionRequest,
    ): ApiResult<OpenSessionResponse> {
        val owner = backend.requireOwner(accessToken, homeId)
        if (owner is ApiResult.Err) return owner
        if (body.channel !in CHANNELS) return fail("invalid_request", 400, "channel 只能是 matter、ble 或 softap")
        val now = clock()
        val id = ids()
        val token = "cst_" + ids()
        sessions[id] = SessionRecord(
            id = id,
            homeId = homeId,
            channel = body.channel,
            token = token,
            status = "open",
            expiresAt = now.plusSeconds(SESSION_SECONDS),
            updatedAt = iso(now),
        )
        emit(
            homeId = homeId,
            type = DeviceLifecycleEvent.CommissioningStarted,
            payload = mapOf("session_id" to id, "channel" to body.channel, "home_id" to homeId),
        )
        return ApiResult.Ok(
            OpenSessionResponse(
                sessionId = id,
                expiresIn = SESSION_SECONDS,
                commissioningToken = token,
                homeId = homeId,
                channel = body.channel,
            ),
        )
    }

    override suspend fun getSession(
        accessToken: String,
        homeId: String,
        sessionId: String,
    ): ApiResult<SessionStatusResponse> {
        val owner = backend.requireOwner(accessToken, homeId)
        if (owner is ApiResult.Err) return owner
        val session = sessions[sessionId] ?: return fail("session_not_found", 404, "配网会话不存在")
        if (session.homeId != homeId) return fail("session_not_found", 404, "配网会话不存在")
        expireIfNeeded(session)
        return ApiResult.Ok(session.toStatus())
    }

    override suspend fun allocateDeviceProgram(
        accessToken: String,
        homeId: String,
        sessionId: String,
        body: DeviceProgramAllocateRequest,
    ): ApiResult<DeviceProgramAllocateResponse> {
        val owner = backend.requireOwner(accessToken, homeId)
        if (owner is ApiResult.Err) return owner
        val session = sessions[sessionId] ?: return fail("session_not_found", 404, "配网会话不存在")
        if (session.homeId != homeId) return fail("session_not_found", 404, "配网会话不存在")
        if (session.channel != "ble") return fail("invalid_request", 400, "仅 ble 会话可分配")
        val deviceId = "dp-" + ids().replace("-", "").take(16)
        val slot = DeviceProgramAllocateResponse(
            clientDeviceTempId = deviceId,
            deviceType = body.deviceType,
            mqttPort = 1884,
            mqttUsername = deviceId,
            mqttPassword = "mock-mqtt-" + ids().take(12),
        )
        deviceProgramSlots[deviceId] = slot
        return ApiResult.Ok(slot)
    }

    override suspend fun cancelSession(
        accessToken: String,
        homeId: String,
        sessionId: String,
    ): ApiResult<SessionStatusResponse> {
        val owner = backend.requireOwner(accessToken, homeId)
        if (owner is ApiResult.Err) return owner
        val session = sessions[sessionId] ?: return fail("session_not_found", 404, "配网会话不存在")
        if (session.homeId != homeId) return fail("session_not_found", 404, "配网会话不存在")
        expireIfNeeded(session)
        if (session.status == "expired") return fail("session_expired", 410, "配网会话已过期")
        if (session.status != "open" && session.status != "completing") {
            return fail("session_not_open", 409, "这个配网会话已经结束")
        }
        session.status = "cancelled"
        session.updatedAt = iso(clock())
        return ApiResult.Ok(session.toStatus())
    }

    override suspend fun reportCommissioned(
        accessToken: String,
        homeId: String,
        body: CommissionedRequest,
    ): ApiResult<CommissionedResponse> {
        val owner = backend.requireOwner(accessToken, homeId)
        if (owner is ApiResult.Err) return owner
        if (body.sessionId.isBlank() || body.commissioningToken.isBlank() || body.channel.isBlank() || body.adapter.isBlank()) {
            return fail("invalid_request", 400, "缺少配网上报字段")
        }
        if (body.adapter !in ADAPTERS) return fail("invalid_request", 400, "adapter 不在合同范围内")
        val session = sessions[body.sessionId] ?: return fail("session_not_found", 404, "配网会话不存在")
        if (session.homeId != homeId) return fail("session_not_found", 404, "配网会话不存在")
        expireIfNeeded(session)
        if (session.status == "expired") return fail("session_expired", 410, "配网会话已过期")
        if (session.token != body.commissioningToken) return fail("invalid_request", 400, "commissioning_token 不匹配")
        if (session.channel != body.channel) return fail("invalid_request", 400, "channel 与会话不一致")
        if (session.status != "open" && session.status != "completing") {
            return fail("session_not_open", 409, "这个配网会话已经结束")
        }
        session.status = "completing"
        session.updatedAt = iso(clock())
        if (catalog.owned(body.serialHint, body.clientDeviceTempId)) {
            session.status = "failed"
            session.errorCode = "device_owned"
            session.updatedAt = iso(clock())
            val eventId = emit(
                homeId = homeId,
                type = DeviceLifecycleEvent.ClaimDenied,
                payload = mapOf(
                    "reason" to "device_owned",
                    "conflicting_home_id" to DeviceCatalog.OTHER_HOME,
                ),
                severity = "warning",
            )
            return fail(
                "device_owned",
                409,
                "设备已属于其他家庭",
                mapOf("lifecycle_event_id" to eventId, "conflicting_home_id" to DeviceCatalog.OTHER_HOME),
            )
        }
        val resolvedId = body.clientDeviceTempId?.takeIf { it.isNotBlank() }
            ?: ids()
        val device = DeviceRecord(
            id = resolvedId,
            homeId = homeId,
            name = body.model,
            adapter = body.adapter,
            model = body.model,
            manufacturer = body.manufacturer,
            cloudDependent = body.capabilitiesHint?.get("cloud_dependent") == true,
            createdAt = iso(clock()),
            readyAt = clock().plusMillis(probeDelayMs),
        )
        devices += device
        session.status = "succeeded"
        session.deviceId = device.id
        session.updatedAt = iso(clock())
        val eventId = emit(
            homeId = homeId,
            type = DeviceLifecycleEvent.Commissioned,
            sourceDeviceId = device.id,
            payload = mapOf(
                "device_id" to device.id,
                "home_id" to homeId,
                "adapter" to body.adapter,
                "node_ids" to body.nodeIds,
                "capabilities_status" to "pending",
            ),
        )
        return ApiResult.Ok(
            CommissionedResponse(
                device = device.toCloud(),
                lifecycleEventId = eventId,
                capabilitiesStatus = "pending",
            ),
        )
    }

    override suspend fun listDevices(accessToken: String, homeId: String): ApiResult<DeviceListResponse> {
        val owner = backend.requireOwner(accessToken, homeId)
        if (owner is ApiResult.Err) return owner
        val list = devices.filter { it.homeId == homeId }.map { it.toCloud() }
        return ApiResult.Ok(DeviceListResponse(list))
    }

    override suspend fun listDiscoverableDevices(
        accessToken: String,
        homeId: String,
    ): ApiResult<DiscoverableDeviceListResponse> {
        val owner = backend.requireOwner(accessToken, homeId)
        if (owner is ApiResult.Err) return owner
        val discoverable = catalog.devices
            .filter { !it.ownedByOtherHome && !it.cloudDependent }
            .map { mock ->
                DiscoverableDevice(
                    id = mock.id,
                    name = mock.name,
                    deviceType = mock.id.substringBefore('-'),
                    model = mock.model,
                    manufacturer = mock.manufacturer,
                    adapterHint = "mock",
                )
            }
        return ApiResult.Ok(DiscoverableDeviceListResponse(discoverable))
    }

    override suspend fun getDevice(
        accessToken: String,
        homeId: String,
        deviceId: String,
    ): ApiResult<DeviceDetail> {
        val owner = backend.requireOwner(accessToken, homeId)
        if (owner is ApiResult.Err) return owner
        val device = devices.find { it.id == deviceId && it.homeId == homeId }
            ?: return fail("device_not_found", 404, "找不到设备")
        refreshReady(device)
        return ApiResult.Ok(device.toDetail())
    }

    override suspend fun probeCapabilities(
        accessToken: String,
        homeId: String,
        deviceId: String,
    ): ApiResult<ProbeResponse> {
        val owner = backend.requireOwner(accessToken, homeId)
        if (owner is ApiResult.Err) return owner
        val device = devices.find { it.id == deviceId && it.homeId == homeId }
            ?: return fail("device_not_found", 404, "找不到设备")
        if (failNextProbe) {
            failNextProbe = false
            device.capabilitiesStatus = "failed"
            return fail("probe_failed", 422, "能力探测失败，可以重试")
        }
        refreshReady(device)
        val jobId = ids()
        return if (device.capabilitiesStatus == "ready") {
            ApiResult.Ok(
                ProbeResponse(
                    jobId = jobId,
                    status = "ready",
                    capabilities = device.capabilities,
                    probedAt = iso(clock()),
                ),
            )
        } else {
            ApiResult.Ok(
                ProbeResponse(
                    jobId = jobId,
                    status = "running",
                    capabilities = null,
                    probedAt = null,
                ),
            )
        }
    }

    override suspend fun unbindDevice(
        accessToken: String,
        homeId: String,
        deviceId: String,
        stepUpToken: String?,
    ): ApiResult<Ack> {
        val stepped = backend.consumeStepUp(accessToken, stepUpToken, OtpPurpose.UNBIND_DEVICE)
        if (stepped is ApiResult.Err) return stepped
        val device = devices.find { it.id == deviceId && it.homeId == homeId }
            ?: return fail("device_not_found", 404, "找不到设备")
        devices.remove(device)
        emit(
            homeId = homeId,
            type = DeviceLifecycleEvent.Removed,
            sourceDeviceId = deviceId,
            payload = mapOf("device_id" to deviceId, "home_id" to homeId, "reason" to "unbind"),
        )
        return ApiResult.Ok(Ack())
    }

    override suspend fun transferDevice(
        accessToken: String,
        homeId: String,
        deviceId: String,
        stepUpToken: String?,
        body: TransferRequest,
    ): ApiResult<TransferResponse> {
        val stepped = backend.consumeStepUp(accessToken, stepUpToken, OtpPurpose.TRANSFER_DEVICE)
        if (stepped is ApiResult.Err) return stepped
        val device = devices.find { it.id == deviceId && it.homeId == homeId }
            ?: return fail("device_not_found", 404, "找不到设备")
        val seconds = body.expiresIn ?: DEFAULT_TRANSFER_SECONDS
        if (seconds <= 0) return fail("invalid_request", 400, "expires_in 无效")
        val token = "xfer_" + ids()
        val expiresAt = clock().plusSeconds(seconds)
        transfers[token] = TransferRecord(token, device.id, homeId, expiresAt, used = false)
        return ApiResult.Ok(
            TransferResponse(
                transferToken = token,
                expiresAt = iso(expiresAt),
                redeemUrlHint = "zhijia://devices/claim",
            ),
        )
    }

    override suspend fun claimDevice(
        accessToken: String,
        homeId: String,
        body: ClaimRequest,
    ): ApiResult<DeviceDetail> {
        val owner = backend.requireOwner(accessToken, homeId)
        if (owner is ApiResult.Err) return owner
        if (body.transferToken.isBlank()) return fail("transfer_invalid", 400, "转移令牌无效")
        val transfer = transfers[body.transferToken] ?: return fail("transfer_invalid", 400, "转移令牌无效")
        if (transfer.used) return fail("transfer_used", 409, "转移令牌已经用过")
        if (!clock().isBefore(transfer.expiresAt)) return fail("transfer_expired", 410, "转移令牌已过期")
        val device = devices.find { it.id == transfer.deviceId }
            ?: return fail("device_not_found", 404, "找不到设备")
        val fromHome = device.homeId
        transfer.used = true
        device.homeId = homeId
        emit(
            homeId = fromHome,
            type = DeviceLifecycleEvent.Removed,
            sourceDeviceId = device.id,
            payload = mapOf("device_id" to device.id, "home_id" to fromHome, "reason" to "transfer_out"),
        )
        return ApiResult.Ok(device.toDetail())
    }

    private fun expireIfNeeded(session: SessionRecord) {
        if ((session.status == "open" || session.status == "completing") && !clock().isBefore(session.expiresAt)) {
            session.status = "expired"
            session.errorCode = "session_expired"
            session.updatedAt = iso(clock())
        }
    }

    private fun refreshReady(device: DeviceRecord) {
        if (device.capabilitiesStatus == "pending" && !clock().isBefore(device.readyAt)) {
            device.capabilitiesStatus = "ready"
            device.online = true
            device.capabilities = capabilitiesOf(device.cloudDependent)
        }
    }

    private fun emit(
        homeId: String,
        type: DeviceLifecycleEvent,
        sourceDeviceId: String? = null,
        payload: Map<String, Any?>,
        severity: String = "info",
    ): String {
        val id = ids()
        bus.emit(
            LifecycleEnvelope(
                eventId = id,
                homeId = homeId,
                type = type.wire,
                ts = iso(clock()),
                sourceDeviceId = sourceDeviceId,
                severity = severity,
                payload = payload,
            ),
        )
        return id
    }

    private fun iso(instant: Instant): String =
        DateTimeFormatter.ISO_INSTANT.format(instant.truncatedTo(ChronoUnit.SECONDS))

    private fun <T> fail(
        code: String,
        http: Int,
        message: String,
        details: Map<String, Any?> = emptyMap(),
    ): ApiResult<T> = ApiResult.Err(ApiError(code, message, http, details))

    private class SessionRecord(
        val id: String,
        val homeId: String,
        val channel: String,
        val token: String,
        var status: String,
        val expiresAt: Instant,
        var updatedAt: String,
        var errorCode: String? = null,
        var deviceId: String? = null,
    ) {
        fun toStatus() = SessionStatusResponse(status, channel, errorCode, deviceId, updatedAt)
    }

    private class DeviceRecord(
        val id: String,
        var homeId: String,
        val name: String?,
        val adapter: String,
        val model: String?,
        val manufacturer: String?,
        val cloudDependent: Boolean,
        val createdAt: String,
        val readyAt: Instant,
        var capabilitiesStatus: String = "pending",
        var online: Boolean = false,
        var capabilities: Map<String, Any?>? = null,
    ) {
        fun toCloud() = CloudDevice(
            id = id,
            homeId = homeId,
            name = name,
            adapter = adapter,
            status = "active",
            createdAt = createdAt,
            online = online,
            capabilitiesStatus = capabilitiesStatus,
            cloudDependent = cloudDependent,
            model = model,
            manufacturer = manufacturer,
        )

        fun toDetail() = DeviceDetail(
            id = id,
            homeId = homeId,
            name = name,
            adapter = adapter,
            online = online,
            capabilitiesStatus = capabilitiesStatus,
            cloudDependent = cloudDependent,
            model = model,
            manufacturer = manufacturer,
            capabilities = capabilities,
            createdAt = createdAt,
        )
    }

    private class TransferRecord(
        val token: String,
        val deviceId: String,
        val fromHomeId: String,
        val expiresAt: Instant,
        var used: Boolean,
    )

    companion object {
        private val CHANNELS = setOf("matter", "ble", "softap")
        private val ADAPTERS = setOf("matter", "vendor_ble", "softap", "mock", "lab", "device_program")
        private const val SESSION_SECONDS = 900L
        private const val DEFAULT_TRANSFER_SECONDS = 86_400L

        fun capabilitiesOf(cloudDependent: Boolean): Map<String, Any?> = mapOf(
            "remote_unlock" to !cloudDependent,
            "lock_state" to "locked",
            "door_ajar" to false,
            "battery" to 80,
            "tamper" to false,
            "offline_notify" to true,
            "cloud_dependent" to cloudDependent,
        )
    }
}
