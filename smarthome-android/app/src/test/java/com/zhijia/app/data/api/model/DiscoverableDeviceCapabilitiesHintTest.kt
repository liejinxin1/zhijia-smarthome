package com.zhijia.app.data.api.model

import com.zhijia.app.data.api.remote.ZhijiaJson
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DiscoverableDeviceCapabilitiesHintTest {
    @Test
    fun gson_parsesCapabilitiesHint_objectMap() {
        val json = """
            {
              "devices": [
                {
                  "id": "lock-001",
                  "name": "大门",
                  "device_type": "lock",
                  "capabilities_hint": { "lock_state": true, "battery": 80 },
                  "adapter_hint": "lab"
                }
              ]
            }
        """.trimIndent()
        val body = ZhijiaJson.gson.fromJson(json, DiscoverableDeviceListResponse::class.java)
        assertEquals(1, body.devices.size)
        assertEquals(true, body.devices[0].capabilitiesHint?.get("lock_state"))
        assertEquals(80.0, (body.devices[0].capabilitiesHint?.get("battery") as Number).toDouble(), 0.0)
    }

    @Test
    fun gson_parsesCapabilitiesHint_stringArray() {
        val json = """
            {
              "devices": [
                {
                  "id": "light-001",
                  "device_type": "light",
                  "capabilities_hint": ["on", "brightness"]
                },
                {
                  "id": "light-002",
                  "device_type": "light",
                  "capabilities_hint": ["on"]
                }
              ]
            }
        """.trimIndent()
        val body = ZhijiaJson.gson.fromJson(json, DiscoverableDeviceListResponse::class.java)
        assertEquals(2, body.devices.size)
        assertEquals(true, body.devices[0].capabilitiesHint?.get("on"))
        assertEquals(true, body.devices[0].capabilitiesHint?.get("brightness"))
        assertEquals(1, body.devices[1].capabilitiesHint?.size)
    }

    @Test
    fun gson_parsesCapabilitiesHint_absentOrNull() {
        val json = """
            {
              "devices": [
                { "id": "plug-001", "device_type": "plug" },
                { "id": "ac-001", "device_type": "ac", "capabilities_hint": null }
              ]
            }
        """.trimIndent()
        val body = ZhijiaJson.gson.fromJson(json, DiscoverableDeviceListResponse::class.java)
        assertEquals(2, body.devices.size)
        assertNull(body.devices[0].capabilitiesHint)
        assertNull(body.devices[1].capabilitiesHint)
    }

    @Test
    fun parseCapabilitiesHint_malformedPrimitive_returnsEmptyMap() {
        val hint = parseCapabilitiesHint(com.google.gson.JsonParser.parseString("42"))
        assertTrue(hint!!.isEmpty())
    }
}
