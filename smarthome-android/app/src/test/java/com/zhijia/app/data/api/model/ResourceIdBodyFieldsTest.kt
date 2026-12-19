package com.zhijia.app.data.api.model

import com.google.gson.Gson
import org.junit.Assert.assertTrue
import org.junit.Test

/** 确认 POST Body 里的资源编号字段名与 Java 真云一致，都是 snake_case。 */
class ResourceIdBodyFieldsTest {
    private val gson = Gson()

    @Test
    fun postBodies_useSnakeCaseResourceIds() {
        val openJson = gson.toJson(OpenSessionRequest(channel = "ble", homeId = "home-1"))
        assertTrue(openJson.contains("\"home_id\":\"home-1\""))

        val cancelJson = gson.toJson(CancelSessionRequest(homeId = "home-1", sessionId = "sess-1"))
        assertTrue(cancelJson.contains("\"home_id\":\"home-1\""))
        assertTrue(cancelJson.contains("\"session_id\":\"sess-1\""))

        val probeJson = gson.toJson(ProbeCapabilitiesRequest(homeId = "home-1", deviceId = "dev-1"))
        assertTrue(probeJson.contains("\"home_id\":\"home-1\""))
        assertTrue(probeJson.contains("\"device_id\":\"dev-1\""))

        val transferJson = gson.toJson(TransferRequest(expiresIn = 86400, homeId = "home-1", deviceId = "dev-1"))
        assertTrue(transferJson.contains("\"home_id\":\"home-1\""))
        assertTrue(transferJson.contains("\"device_id\":\"dev-1\""))
        assertTrue(transferJson.contains("\"expires_in\":86400"))

        val claimJson = gson.toJson(ClaimRequest(transferToken = "tok", homeId = "home-1"))
        assertTrue(claimJson.contains("\"home_id\":\"home-1\""))
        assertTrue(claimJson.contains("\"transfer_token\":\"tok\""))
    }
}
