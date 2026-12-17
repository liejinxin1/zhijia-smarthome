package com.zhijia.app.data.lab

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LabDiscoverableParseTest {
    @Test
    fun parseDiscoverablePayload_usesProductFields() {
        val json = """
            {
              "devices": [
                {
                  "id": "light-002",
                  "name": "卧室灯",
                  "device_type": "light",
                  "adapter_hint": "lab"
                },
                {
                  "id": "lock-001",
                  "name": "大门",
                  "device_type": "lock"
                }
              ]
            }
        """.trimIndent()
        val entries = parseDiscoverablePayload(json)
        assertEquals(2, entries.size)
        assertEquals("light-002", entries[0].deviceId)
        assertEquals("light", entries[0].deviceType)
        assertEquals("lab", entries[0].adapterHint)
        assertTrue(entries[1].channel.name == "Matter")
    }

    @Test
    fun parseDiscoverablePayload_acceptsCapabilitiesHintArray() {
        val json = """
            {
              "devices": [
                {
                  "id": "light-001",
                  "device_type": "light",
                  "capabilities_hint": ["on", "brightness"]
                }
              ]
            }
        """.trimIndent()
        val entries = parseDiscoverablePayload(json)
        assertEquals(1, entries.size)
        assertEquals(true, entries[0].capabilities["on"])
        assertEquals(true, entries[0].capabilities["brightness"])
    }

    @Test
    fun discoverableDevice_toLabEntry_mapsIdAndType() {
        val entry = com.zhijia.app.data.api.model.DiscoverableDevice(
            id = "lock-002",
            name = "次卧锁",
            deviceType = "lock",
            adapterHint = "lab",
        ).toLabEntry()
        requireNotNull(entry)
        assertEquals("lock-002", entry.deviceId)
        assertEquals("lock", entry.deviceType)
    }
}
