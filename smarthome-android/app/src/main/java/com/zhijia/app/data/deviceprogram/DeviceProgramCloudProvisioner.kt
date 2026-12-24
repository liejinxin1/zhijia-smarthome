package com.zhijia.app.data.deviceprogram

import android.content.Context
import com.zhijia.app.data.api.ApiResult
import com.zhijia.app.data.api.CommissioningApi
import com.zhijia.app.data.api.model.CommissionedRequest
import com.zhijia.app.data.api.model.CommissionedResponse
import com.zhijia.app.data.api.model.DeviceProgramAllocateRequest
import com.zhijia.app.data.api.model.OpenSessionRequest
import com.zhijia.app.data.deviceprogram.ble.BleCloudProvisionGattClient
import com.zhijia.app.data.lab.DebugBackendPreferences
import com.zhijia.app.data.lab.DeviceMqttStateHub
import com.zhijia.app.data.lab.LabProvisioningEndpoint
import kotlinx.coroutines.delay

/**
 * 控制端：开配网会话 → 云端分配 MQTT 位 → 蓝牙下发 → 等设备 MQTT 上线 → devices:commissioned。
 */
class DeviceProgramCloudProvisioner(
    context: Context,
    private val commissioning: CommissioningApi,
    private val debugBackend: DebugBackendPreferences,
    private val mqttHub: DeviceMqttStateHub,
    private val bleDirectRepository: BleDirectRepository,
) {
    private val bleClient = BleCloudProvisionGattClient(context)

    suspend fun bindBleDeviceProgram(
        accessToken: String,
        homeId: String,
        bleAddress: String,
        bleSlotId: String = ZhijiaBleProtocol.DEFAULT_SLOT_ID,
        deviceTypeWire: String,
        displayName: String,
    ): ApiResult<CommissionedResponse> {
        val type = DeviceProgramType.fromWire(deviceTypeWire) ?: DeviceProgramType.Light
        val endpoint = when (val resolved = LabProvisioningEndpoint.resolveForDeviceProgramProvisioning(debugBackend)) {
            is LabProvisioningEndpoint.Resolution.NeedUserConfig -> {
                return ApiResult.Err(
                    com.zhijia.app.data.api.apiError(
                        "lab_host_required",
                        400,
                        message = resolved.message,
                    ),
                )
            }
            is LabProvisioningEndpoint.Resolution.Ready -> resolved
        }
        val opened = commissioning.openSession(
            accessToken,
            homeId,
            OpenSessionRequest(channel = "ble", hint = bleAddress, clientSessionId = null),
        )
        val session = when (opened) {
            is ApiResult.Err -> return opened
            is ApiResult.Ok -> opened.value
        }
        val allocated = commissioning.allocateDeviceProgram(
            accessToken,
            homeId,
            session.sessionId,
            DeviceProgramAllocateRequest(deviceType = type.wire, name = displayName),
        )
        val slot = when (allocated) {
            is ApiResult.Err -> {
                commissioning.cancelSession(accessToken, homeId, session.sessionId)
                return allocated
            }
            is ApiResult.Ok -> allocated.value
        }
        val mqttPort = endpoint.mqttPort
        if (slot.mqttPort != mqttPort) {
            commissioning.cancelSession(accessToken, homeId, session.sessionId)
            return ApiResult.Err(
                com.zhijia.app.data.api.apiError(
                    "mqtt_port_mismatch",
                    400,
                    message = "App MQTT 端口（$mqttPort）与云端 allocate（${slot.mqttPort}）不一致，请在设置中改为 ${slot.mqttPort} 后重试。",
                ),
            )
        }
        val bundle = DeviceProgramCloudBundle(
            homeId = homeId,
            deviceId = slot.clientDeviceTempId,
            mqttHost = endpoint.mqttHost,
            mqttPort = mqttPort,
            mqttUsername = slot.mqttUsername,
            mqttPassword = slot.mqttPassword,
            deviceTypeWire = type.wire,
        )
        bleDirectRepository.beginProvisionScan()
        val writeResult = bleClient.writeCloudBundleWithRetries(
            initialAddress = bleAddress,
            json = bundle.toJson(),
            resolveAttempt = {
                bleDirectRepository.beginProvisionScan()
                bleDirectRepository.pollScanResults()
                bleDirectRepository.resolveProvisionAddressHint(bleSlotId, bleAddress)
            },
            shouldAbort = { connectedAddress ->
                bleDirectRepository.shouldAbortProvisionConnect(bleSlotId, connectedAddress)
            },
            betweenAttempts = {
                bleDirectRepository.beginProvisionScan()
                bleDirectRepository.pollScanResults()
            },
        )
        if (writeResult.isFailure) {
            commissioning.cancelSession(accessToken, homeId, session.sessionId)
            return ApiResult.Err(
                com.zhijia.app.data.api.apiError(
                    "ble_provision_failed",
                    502,
                    message = writeResult.exceptionOrNull()?.message ?: "蓝牙下发失败",
                ),
            )
        }
        mqttHub.syncForPhase(homeId, force = true)
        repeat(30) {
            val live = mqttHub.liveState(slot.clientDeviceTempId)
            if (live != null) {
                return report(accessToken, homeId, session, slot, type, displayName)
            }
            delay(500)
        }
        commissioning.cancelSession(accessToken, homeId, session.sessionId)
        return ApiResult.Err(
            com.zhijia.app.data.api.apiError(
                "mqtt_timeout",
                504,
                message = "设备尚未连云上报状态，请确认设备手机与电脑在同一局域网且 MQTT 端口可达。",
            ),
        )
    }

    private suspend fun report(
        accessToken: String,
        homeId: String,
        session: com.zhijia.app.data.api.model.OpenSessionResponse,
        slot: com.zhijia.app.data.api.model.DeviceProgramAllocateResponse,
        type: DeviceProgramType,
        displayName: String,
    ): ApiResult<CommissionedResponse> {
        val tplModel = when (type) {
            DeviceProgramType.Lock -> "ZH-LOCK-01"
            DeviceProgramType.Light -> "ZH-LIGHT-01"
            DeviceProgramType.FanLight -> "ZH-FANLIGHT-01"
            DeviceProgramType.AirConditioner -> "ZH-AC-01"
        }
        return commissioning.reportCommissioned(
            accessToken,
            homeId,
            CommissionedRequest(
                sessionId = session.sessionId,
                commissioningToken = session.commissioningToken,
                channel = "ble",
                adapter = "device_program",
                model = tplModel,
                manufacturer = "Zhijia",
                serialHint = slot.clientDeviceTempId,
                capabilitiesHint = null,
                clientDeviceTempId = slot.clientDeviceTempId,
            ),
        )
    }
}