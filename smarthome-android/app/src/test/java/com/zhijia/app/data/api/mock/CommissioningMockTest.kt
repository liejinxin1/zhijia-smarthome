package com.zhijia.app.data.api.mock

import com.google.gson.Gson
import com.zhijia.app.data.api.ApiResult
import com.zhijia.app.data.api.model.CommissionedRequest
import com.zhijia.app.data.api.model.CreateHomeRequest
import com.zhijia.app.data.api.model.OpenSessionRequest
import com.zhijia.app.data.api.model.OtpPurpose
import com.zhijia.app.data.api.model.SendOtpRequest
import com.zhijia.app.data.api.model.TransferRequest
import com.zhijia.app.data.api.model.VerifyOtpRequest
import com.zhijia.app.data.api.model.VerifyResult
import com.zhijia.app.data.provision.CommissionChannel
import com.zhijia.app.data.provision.DeviceCatalog
import com.zhijia.app.data.provision.DeviceLifecycleEvent
import com.zhijia.app.data.provision.FakeEventBus
import com.zhijia.app.data.provision.InMemoryFakeCommissioner
import com.zhijia.app.data.provision.LocalOutcome
import com.zhijia.app.data.provision.LocalRunRequest
import java.time.Instant
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CommissioningMockTest {
    @Test
    fun threeChannelsSucceedAndProbeBecomesReady() = runBlocking {
        var now = Instant.parse("2026-10-31T00:00:00Z")
        val world = world(clock = { now }, probeDelayMs = 2_000)
        val login = login(world.backend)
        val home = (world.backend.createHome(login.accessToken, CreateHomeRequest("南屋")) as ApiResult.Ok).value
        listOf("matter", "ble", "softap").forEach { channel ->
            commission(world, login.accessToken, home.id, channel, LocalOutcome.Success, "34970112332", null)
        }
        val listed = (world.api.listDevices(login.accessToken, home.id) as ApiResult.Ok).value.devices
        assertEquals(3, listed.size)
        assertTrue(listed.all { it.capabilitiesStatus == "pending" })
        assertEquals(3, world.api.bus.ofType(DeviceLifecycleEvent.CommissioningStarted).size)
        assertEquals(3, world.api.bus.ofType(DeviceLifecycleEvent.Commissioned).size)

        val first = listed.first().id
        val running = world.api.probeCapabilities(login.accessToken, home.id, first) as ApiResult.Ok
        assertEquals("running", running.value.status)
        now = now.plusSeconds(3)
        val ready = world.api.probeCapabilities(login.accessToken, home.id, first) as ApiResult.Ok
        assertEquals("ready", ready.value.status)
        assertEquals(false, ready.value.capabilities?.get("door_ajar"))
        assertTrue(ready.value.capabilities?.containsKey("remote_unlock") == true)
    }

    @Test
    fun eachChannelCanTimeOutCancelAndBeClaimDenied() = runBlocking {
        val world = world()
        val login = login(world.backend)
        val home = (world.backend.createHome(login.accessToken, CreateHomeRequest("南屋")) as ApiResult.Ok).value
        CommissionChannel.entries.forEach { channel ->
            assertEquals(
                LocalOutcome.Timeout,
                world.commissioner.run(LocalRunRequest(channel, LocalOutcome.Timeout)).outcome,
            )
            val opened = world.api.openSession(
                login.accessToken,
                home.id,
                OpenSessionRequest(channel.wire, null, "cancel-${channel.wire}"),
            ) as ApiResult.Ok
            val cancelled = world.api.cancelSession(
                login.accessToken,
                home.id,
                opened.value.sessionId,
            ) as ApiResult.Ok
            assertEquals("cancelled", cancelled.value.status)
            val denied = commission(
                world,
                login.accessToken,
                home.id,
                channel.wire,
                LocalOutcome.ClaimDenied,
                null,
                null,
            )
            assertEquals("device_owned", denied)
        }
    }

    @Test
    fun timeoutCancelAndClaimDenied() = runBlocking {
        val world = world()
        val login = login(world.backend)
        val home = (world.backend.createHome(login.accessToken, CreateHomeRequest("南屋")) as ApiResult.Ok).value
        val timeout = world.commissioner.run(LocalRunRequest(CommissionChannel.Ble, LocalOutcome.Timeout))
        assertEquals(LocalOutcome.Timeout, timeout.outcome)

        val opened = world.api.openSession(
            login.accessToken,
            home.id,
            OpenSessionRequest("softap", null, "soft"),
        ) as ApiResult.Ok
        val cancelled = world.api.cancelSession(login.accessToken, home.id, opened.value.sessionId) as ApiResult.Ok
        assertEquals("cancelled", cancelled.value.status)

        val denied = commission(
            world,
            login.accessToken,
            home.id,
            "matter",
            LocalOutcome.Success,
            "11111111111", // 已属他人佣码，应返回 device_owned
            "matter-owned",
        )
        assertEquals("device_owned", denied)
        assertEquals(1, world.api.bus.ofType(DeviceLifecycleEvent.ClaimDenied).size)
    }

    @Test
    fun unbindRequiresStepUpAndTransferCanBeClaimed() = runBlocking {
        val world = world()
        val owner = login(world.backend, "13800001111")
        val other = login(world.backend, "13800002222")
        val home = (world.backend.createHome(owner.accessToken, CreateHomeRequest("老家")) as ApiResult.Ok).value
        val next = (world.backend.createHome(other.accessToken, CreateHomeRequest("新家")) as ApiResult.Ok).value
        assertEquals("ok", commission(world, owner.accessToken, home.id, "ble", LocalOutcome.Success, null, "ble-bulb"))
        val deviceId = (world.api.listDevices(owner.accessToken, home.id) as ApiResult.Ok).value.devices.single().id

        val missing = world.api.unbindDevice(owner.accessToken, home.id, deviceId, null)
        assertEquals("step_up_required", (missing as ApiResult.Err).error.code)

        val unbind = stepUp(world.backend, owner.accessToken, "13800001111", OtpPurpose.UNBIND_DEVICE)
        assertTrue(world.api.unbindDevice(owner.accessToken, home.id, deviceId, unbind) is ApiResult.Ok)
        assertEquals(1, world.api.bus.ofType(DeviceLifecycleEvent.Removed).size)

        assertEquals("ok", commission(world, owner.accessToken, home.id, "softap", LocalOutcome.Success, null, "softap-gateway"))
        val moved = (world.api.listDevices(owner.accessToken, home.id) as ApiResult.Ok).value.devices.single().id
        val transferStep = stepUp(world.backend, owner.accessToken, "13800001111", OtpPurpose.TRANSFER_DEVICE)
        val token = (
            world.api.transferDevice(
                owner.accessToken,
                home.id,
                moved,
                transferStep,
                TransferRequest(86_400),
            ) as ApiResult.Ok
            ).value.transferToken
        val claimed = world.api.claimDevice(other.accessToken, next.id, com.zhijia.app.data.api.model.ClaimRequest(token))
        assertTrue(claimed is ApiResult.Ok)
        assertTrue((world.api.listDevices(other.accessToken, next.id) as ApiResult.Ok).value.devices.any { it.id == moved })
        val used = world.api.claimDevice(other.accessToken, next.id, com.zhijia.app.data.api.model.ClaimRequest(token))
        assertEquals("transfer_used", (used as ApiResult.Err).error.code)
    }

    @Test
    fun wifiPasswordStaysInMemoryAndOutOfCloudBody() {
        val commissioner = InMemoryFakeCommissioner()
        commissioner.wifiVault.save("local-1", "Zhijia-Sim", "secret-password")
        assertTrue(commissioner.wifiVault.contains("local-1"))
        val body = CommissionedRequest(
            sessionId = "s",
            commissioningToken = "t",
            channel = "ble",
            adapter = "vendor_ble",
            model = "Zhijia Bulb",
        )
        val json = Gson().toJson(body)
        assertFalse(json.contains("wifi"))
        assertFalse(json.contains("secret-password"))
        assertFalse(json.contains("ssid"))
    }

    private fun world(clock: () -> Instant = { Instant.parse("2026-10-31T00:00:00Z") }, probeDelayMs: Long = 0): World {
        val backend = MockBackend(clock = clock)
        val bus = FakeEventBus()
        val api = MockCommissioning(backend, DeviceCatalog(), bus, clock, probeDelayMs = probeDelayMs)
        return World(backend, api, InMemoryFakeCommissioner(), bus)
    }

    private suspend fun commission(
        world: World,
        access: String,
        homeId: String,
        channel: String,
        outcome: LocalOutcome,
        hint: String?,
        deviceId: String?,
    ): String {
        val opened = world.api.openSession(access, homeId, OpenSessionRequest(channel, hint, "client")) as ApiResult.Ok
        val local = world.commissioner.run(
            LocalRunRequest(CommissionChannel.fromWire(channel)!!, outcome, hint, deviceId, "client"),
        )
        if (local.outcome != LocalOutcome.Success && local.outcome != LocalOutcome.ClaimDenied) {
            return local.outcome.name
        }
        val reported = world.api.reportCommissioned(
            access,
            homeId,
            CommissionedRequest(
                sessionId = opened.value.sessionId,
                commissioningToken = opened.value.commissioningToken,
                channel = channel,
                adapter = if (channel == "matter") "matter" else if (channel == "ble") "vendor_ble" else "softap",
                publicKey = local.publicKey,
                nodeIds = local.nodeIds,
                model = local.model,
                manufacturer = local.manufacturer,
                serialHint = local.serialHint,
                capabilitiesHint = if (local.cloudDependent) mapOf("cloud_dependent" to true) else local.capabilitiesHint,
                clientDeviceTempId = local.clientDeviceTempId,
            ),
        )
        return when (reported) {
            is ApiResult.Ok -> "ok"
            is ApiResult.Err -> reported.error.code
        }
    }

    private suspend fun login(backend: MockBackend, phone: String = "13812348000"): VerifyResult.Login {
        val sent = backend.sendOtp(SendOtpRequest("sms", phone, OtpPurpose.LOGIN, "dev", "zh-CN"), null) as ApiResult.Ok
        val verified = backend.verifyOtp(
            VerifyOtpRequest(sent.value.challengeId, "123456", OtpPurpose.LOGIN, "dev", "Phone"),
            null,
        ) as ApiResult.Ok
        return verified.value as VerifyResult.Login
    }

    private suspend fun stepUp(backend: MockBackend, access: String, phone: String, purpose: String): String {
        val sent = backend.sendOtp(SendOtpRequest("sms", phone, purpose, "dev", "zh-CN"), access) as ApiResult.Ok
        val verified = backend.verifyOtp(
            VerifyOtpRequest(sent.value.challengeId, "123456", purpose, "dev", "Phone"),
            access,
        ) as ApiResult.Ok
        return (verified.value as VerifyResult.StepUp).stepUpToken
    }

    private class World(
        val backend: MockBackend,
        val api: MockCommissioning,
        val commissioner: InMemoryFakeCommissioner,
        val bus: FakeEventBus,
    )
}
