package com.zhijia.app.ui.commission

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.zhijia.app.data.api.ApiResult
import com.zhijia.app.data.api.CommissioningApi
import com.zhijia.app.data.api.model.ClaimRequest
import com.zhijia.app.data.api.model.CommissionedRequest
import com.zhijia.app.data.lab.LabCommissioning
import com.zhijia.app.data.lab.LabDeviceBehavior
import com.zhijia.app.data.commission.CommissioningRepository
import com.zhijia.app.data.deviceprogram.BleDirectRepository
import com.zhijia.app.data.provision.CommissionChannel
import com.zhijia.app.data.provision.FakeCommissioner
import com.zhijia.app.data.provision.LocalOutcome
import com.zhijia.app.data.provision.LocalPresentation
import com.zhijia.app.data.provision.LocalRunRequest
import com.zhijia.app.data.provision.LocalRunResult
import com.zhijia.app.data.provision.MockDevice
import com.zhijia.app.data.session.AuthSession
import com.zhijia.app.data.storage.InMemoryRoomStore
import com.zhijia.app.data.storage.RoomStore
import com.zhijia.app.ui.UserMessages
import java.util.UUID
import kotlinx.coroutines.launch

class CommissioningViewModel(
    private val repository: CommissioningRepository,
    private val session: AuthSession,
    private val commissioning: () -> CommissioningApi,
    private val commissioner: FakeCommissioner,
    private val presentation: LocalPresentation,
    private val messages: UserMessages,
    private val simulatorEnabled: () -> Boolean,
    private val labMode: () -> Boolean,
    private val apiBaseUrl: () -> String,
    private val roomStore: RoomStore? = null,
    private val bleDirectRepository: BleDirectRepository? = null,
) : ViewModel() {
    var channel by mutableStateOf(CommissionChannel.Matter)
    var outcome by mutableStateOf(LocalOutcome.Success)
    var hint by mutableStateOf("34970112332")
    var selectedId by mutableStateOf<String?>(null)
    var ssid by mutableStateOf("Zhijia-Sim")
    var wifiPassword by mutableStateOf("local-only")
    var stage by mutableStateOf(CommissionStage.Form)
    var message by mutableStateOf<String?>(null)
    var deviceId by mutableStateOf<String?>(null)
    var suggestGateway by mutableStateOf(false)
    var cloudDependent by mutableStateOf(false)
    var displayName by mutableStateOf("")
    var room by mutableStateOf("")
    var claimToken by mutableStateOf("")
    var loading by mutableStateOf(false)
    var labBehaviorHint by mutableStateOf<String?>(null)
    var discoverableLoading by mutableStateOf(false)
    var discoverableError by mutableStateOf<String?>(null)
    var bleScanHint by mutableStateOf<String?>(null)
    private var discoverableRevision by mutableStateOf(0)
    private var bleDirectRevision by mutableStateOf(0)

    fun simulatorOn(): Boolean = simulatorEnabled()

    fun refreshDiscoverableList() {
        if (!labMode()) return
        viewModelScope.launch {
            discoverableLoading = true
            discoverableError = null
            val homeId = session.currentHomeId()
            val access = session.authorizedAccess()
            if (homeId == null || access == null) {
                discoverableError = "请先登录并进入家庭后再刷新可发现替身。"
                discoverableLoading = false
                return@launch
            }
            when (val result = repository.refreshDiscoverable(homeId, access)) {
                is ApiResult.Err -> {
                    discoverableError = messages.of(result.error)
                }
                is ApiResult.Ok -> {
                    discoverableRevision++
                    if (result.value == 0) {
                        discoverableError = "当前没有可发现的替身，请先在实验室仓内登记并启动替身（见 smarthome-lab 文档）。"
                    }
                }
            }
            discoverableLoading = false
        }
    }

    fun refreshBleDirectScan() {
        val repo = bleDirectRepository ?: return
        repo.refreshScan()
        bleDirectRevision++
        bleScanHint = repo.scanHint.value
    }

    fun pollBleDirectScan() {
        bleDirectRepository?.pollScanResults()
        bleDirectRevision++
    }

    fun stopBleDirectScan() {
        bleDirectRepository?.stopScan()
        bleDirectRevision++
    }

    fun devices(): List<MockDevice> {
        discoverableRevision
        bleDirectRevision
        return repository.mergeDiscoverable(channel)
    }

    /** 获取所有通道下发现的设备列表（雷达扫描汇总） */
    fun allDiscoverableDevices(): List<MockDevice> {
        discoverableRevision
        bleDirectRevision
        return repository.allDiscoverable()
    }

    /** 快速针对指定设备发起入网绑定（商业标准一键配对） */
    fun startForDevice(device: MockDevice) {
        channel = device.channel
        selectedId = device.id
        displayName = device.name
        if (!device.matterCode.isNullOrBlank()) {
            hint = device.matterCode
        }
        outcome = LocalOutcome.Success
        start()
    }

    /** 直接根据 Matter 纯数字佣码发起绑定 */
    fun startMatterWithCode(code: String) {
        channel = CommissionChannel.Matter
        hint = code.trim()
        outcome = LocalOutcome.Success
        start()
    }

    fun resetToForm() {
        loading = false
        message = null
        stage = CommissionStage.Form
    }

    fun start() {
        if (!simulatorEnabled()) {
            stage = CommissionStage.SimulatorOff
            return
        }
        viewModelScope.launch {
            loading = true
            message = null
            stage = CommissionStage.Binding
            val homeId = session.currentHomeId()
            val access = session.authorizedAccess()
            if (homeId == null || access == null) {
                fail("登录已失效，请重新登录。")
                return@launch
            }
            if (labMode() && outcome == LocalOutcome.Success) {
                val picked = selectedId ?: devices().firstOrNull()?.id
                if (picked.isNullOrBlank()) {
                    fail("请先从实验室可发现列表选择一台替身。")
                    return@launch
                }
                selectedId = picked
            }
            val clientSessionId = UUID.randomUUID().toString()
            if (channel != CommissionChannel.Matter && ssid.isNotBlank()) {
                commissioner.wifiVault.save(clientSessionId, ssid, wifiPassword)
            }
            val labBehavior = if (labMode() && outcome == LocalOutcome.Success) {
                repository.fetchLabBehavior()
            } else {
                LabDeviceBehavior.Normal
            }
            labBehaviorHint = labBehaviorHintText(labBehavior)

            val opened = commissioning().openSession(
                access,
                homeId,
                com.zhijia.app.data.api.model.OpenSessionRequest(
                    channel = channel.wire,
                    hint = hint.ifBlank { null },
                    clientSessionId = clientSessionId,
                ),
            )
            val openedSession = when (opened) {
                is ApiResult.Err -> {
                    fail(messages.of(opened.error))
                    return@launch
                }
                is ApiResult.Ok -> opened.value
            }

            if (labMode() && outcome == LocalOutcome.Success && labBehavior == LabDeviceBehavior.Timeout) {
                repository.runLabTimeoutDrive(access, homeId, openedSession.sessionId)
                val terminal = repository.pollLabFailure(access, homeId, openedSession.sessionId)
                if (terminal == null || !LabCommissioning.isLabFailure(terminal)) {
                    commissioning().cancelSession(access, homeId, openedSession.sessionId)
                    fail(LabCommissioning.failureMessage(labBehavior, terminal))
                } else {
                    commissioning().cancelSession(access, homeId, openedSession.sessionId)
                    fail(LabCommissioning.failureMessage(labBehavior, terminal))
                }
                return@launch
            }

            val localRequest = LocalRunRequest(
                channel = channel,
                outcome = outcome,
                hint = hint.ifBlank { null },
                deviceId = selectedId,
                clientSessionId = clientSessionId,
            )
            val local = when {
                labMode() && outcome == LocalOutcome.Success && labBehavior == LabDeviceBehavior.ClaimDenied ->
                    commissioner.run(localRequest).withLabClaimDeniedSerial()
                else -> commissioner.run(localRequest)
            }
            when (local.outcome) {
                LocalOutcome.Cancel -> {
                    commissioning().cancelSession(access, homeId, openedSession.sessionId)
                    fail("已取消")
                }
                LocalOutcome.Timeout -> fail("本地通道超时。Wi-Fi 密码仍只在本机内存里。")
                LocalOutcome.InvalidCode -> fail("佣码无效")
                LocalOutcome.Success, LocalOutcome.ClaimDenied -> report(
                    access,
                    homeId,
                    openedSession.commissioningToken,
                    openedSession.sessionId,
                    local,
                )
            }
        }
    }

    private suspend fun report(
        access: String,
        homeId: String,
        token: String,
        sessionId: String,
        local: LocalRunResult,
    ) {
        val adapter = repository.adapterWire(labMode(), channel)
        val hintMap = mutableMapOf<String, Any?>()
        local.capabilitiesHint?.let { hintMap.putAll(it) }
        if (local.cloudDependent) hintMap["cloud_dependent"] = true
        val reported = commissioning().reportCommissioned(
            access,
            homeId,
            CommissionedRequest(
                sessionId = sessionId,
                commissioningToken = token,
                channel = channel.wire,
                adapter = adapter,
                publicKey = local.publicKey,
                nodeIds = local.nodeIds,
                model = local.model,
                manufacturer = local.manufacturer,
                serialHint = local.serialHint,
                capabilitiesHint = hintMap.ifEmpty { null },
                clientDeviceTempId = local.clientDeviceTempId,
            ),
        )
        loading = false
        when (reported) {
            is ApiResult.Ok -> {
                deviceId = reported.value.device.id
                displayName = reported.value.device.name ?: local.model.orEmpty()
                cloudDependent = local.cloudDependent
                suggestGateway = local.suggestGateway && !local.cloudDependent
                val homeId = session.currentHomeId() ?: "default"
                presentation.saveCommissionHints(
                    reported.value.device.id,
                    cloudDependent,
                    suggestGateway,
                    homeId = homeId,
                )
                stage = CommissionStage.Success
            }
            is ApiResult.Err -> {
                if (reported.error.code == "device_owned") {
                    cloudDependent = local.cloudDependent
                    suggestGateway = local.suggestGateway && !local.cloudDependent
                    stage = CommissionStage.Owned
                } else {
                    fail(messages.of(reported.error))
                }
            }
        }
    }

    fun saveName() {
        val id = deviceId ?: return
        val homeId = session.currentHomeId() ?: "default"
        presentation.save(id, displayName, room, homeId = homeId)
        presentation.saveCommissionHints(id, cloudDependent, suggestGateway, homeId = homeId)
        if (room.isNotBlank()) {
            roomStore?.addRoom(homeId, room)
        }
    }

    fun availableRooms(): List<String> {
        val homeId = session.currentHomeId() ?: "default"
        return roomStore?.getRooms(homeId) ?: InMemoryRoomStore.DEFAULT_ROOMS
    }

    fun claim() {
        viewModelScope.launch {
            loading = true
            message = null
            val homeId = session.currentHomeId()
            val access = session.authorizedAccess()
            if (homeId == null || access == null) {
                fail("登录已失效，请重新登录。")
                return@launch
            }
            when (val result = commissioning().claimDevice(access, homeId, ClaimRequest(claimToken.trim()))) {
                is ApiResult.Ok -> {
                    deviceId = result.value.id
                    displayName = result.value.name.orEmpty()
                    stage = CommissionStage.Success
                }
                is ApiResult.Err -> message = messages.of(result.error)
            }
            loading = false
        }
    }

    private fun fail(text: String) {
        loading = false
        message = text
        stage = CommissionStage.Failed
    }

    private fun labBehaviorHintText(behavior: LabDeviceBehavior): String? {
        if (!labMode()) return null
        return when (behavior) {
            LabDeviceBehavior.Timeout ->
                "实验室 BEHAVIOR=timeout：Outcome 选成功也会走假设备超时，失败页可重试。"
            LabDeviceBehavior.ClaimDenied ->
                "实验室 BEHAVIOR=claim_denied（设备侧 reject 同名）：将用 ${LabDeviceBehavior.BOUND_DEVICE_SERIAL} 触发假云 device_owned。"
            LabDeviceBehavior.Normal -> null
        }
    }

    private fun LocalRunResult.withLabClaimDeniedSerial(): LocalRunResult =
        copy(
            outcome = LocalOutcome.Success,
            serialHint = LabDeviceBehavior.BOUND_DEVICE_SERIAL,
            clientDeviceTempId = LabDeviceBehavior.BOUND_DEVICE_SERIAL,
            model = model ?: "Zhijia Lock",
            manufacturer = manufacturer ?: "Zhijia",
        )
}

enum class CommissionStage {
    Form,
    Binding,
    Success,
    Owned,
    Failed,
    Done,
    SimulatorOff,
}
