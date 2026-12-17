package com.zhijia.app.data.commission

import com.zhijia.app.data.api.ApiResult
import com.zhijia.app.data.api.CommissioningApi
import com.zhijia.app.data.api.model.ClaimRequest
import com.zhijia.app.data.api.model.CommissionedRequest
import com.zhijia.app.data.api.model.OpenSessionRequest
import com.zhijia.app.data.deviceprogram.BleDirectRepository
import com.zhijia.app.data.deviceprogram.toMockDevice
import com.zhijia.app.data.lab.LabBehaviorClient
import com.zhijia.app.data.lab.LabCommissioning
import com.zhijia.app.data.lab.LabDeviceBehavior
import com.zhijia.app.data.lab.LabDiscoverableStore
import com.zhijia.app.data.provision.CommissionChannel
import com.zhijia.app.data.provision.FakeCommissioner
import com.zhijia.app.data.provision.LocalOutcome
import com.zhijia.app.data.provision.LocalPresentation
import com.zhijia.app.data.provision.LocalRunRequest
import com.zhijia.app.data.provision.LocalRunResult
import com.zhijia.app.data.provision.MockDevice
import com.zhijia.app.data.session.AuthSession

/**
 * 配网与发现列表数据层：聚合实验室替身、BLE 扫描与 commissioning API。
 */
class CommissioningRepository(
    private val session: AuthSession,
    private val commissioning: () -> CommissioningApi,
    private val commissioner: FakeCommissioner,
    private val labDiscoverableStore: LabDiscoverableStore,
    private val labBehaviorClient: LabBehaviorClient,
    private val bleDirectRepository: BleDirectRepository?,
    private val apiBaseUrl: () -> String,
    private val labMode: () -> Boolean,
) {
    suspend fun refreshDiscoverable(homeId: String, access: String): ApiResult<Int> =
        when (val result = labDiscoverableStore.refresh(access, homeId)) {
            is ApiResult.Err -> result
            is ApiResult.Ok -> ApiResult.Ok(result.value)
        }

    fun bleDiscoveredAsMock(): List<MockDevice> =
        bleDirectRepository?.discovered?.value?.map { it.toMockDevice() }.orEmpty()

    fun discoverForChannel(channel: CommissionChannel): List<MockDevice> =
        commissioner.discover(channel)

    fun mergeDiscoverable(channel: CommissionChannel): List<MockDevice> {
        val mock = discoverForChannel(channel)
        if (channel != CommissionChannel.Ble) return mock
        return (bleDiscoveredAsMock() + mock).distinctBy { it.id }
    }

    fun allDiscoverable(): List<MockDevice> {
        val mock = CommissionChannel.entries.flatMap { commissioner.discover(it) }.distinctBy { it.id }
        return (bleDiscoveredAsMock() + mock).distinctBy { it.id }
    }

    suspend fun openSession(channel: CommissionChannel, hint: String?, clientSessionId: String) =
        session.authorizedAccess()?.let { access ->
            session.currentHomeId()?.let { homeId ->
                commissioning().openSession(
                    access,
                    homeId,
                    OpenSessionRequest(channel = channel.wire, hint = hint, clientSessionId = clientSessionId),
                )
            }
        }

    suspend fun fetchLabBehavior(): LabDeviceBehavior =
        if (labMode()) labBehaviorClient.fetchDeviceBehavior() else LabDeviceBehavior.Normal

    suspend fun runLabTimeoutDrive(access: String, homeId: String, sessionId: String) {
        LabCommissioning.triggerLabDrive(apiBaseUrl(), access, homeId, sessionId)
    }

    suspend fun pollLabFailure(access: String, homeId: String, sessionId: String) =
        LabCommissioning.pollSessionForLabFailure(commissioning(), access, homeId, sessionId)

    suspend fun cancelSession(homeId: String, access: String, sessionId: String) =
        commissioning().cancelSession(access, homeId, sessionId)

    fun runLocal(request: LocalRunRequest): LocalRunResult = commissioner.run(request)

    suspend fun reportCommissioned(
        homeId: String,
        access: String,
        request: CommissionedRequest,
    ) = commissioning().reportCommissioned(access, homeId, request)

    suspend fun claimDevice(homeId: String, access: String, token: String) =
        commissioning().claimDevice(access, homeId, ClaimRequest(token))

    fun adapterWire(lab: Boolean, channel: CommissionChannel): String =
        if (lab) {
            "lab"
        } else {
            when (channel) {
                CommissionChannel.Matter -> "matter"
                CommissionChannel.Ble -> "vendor_ble"
                CommissionChannel.SoftAp -> "softap"
            }
        }
}