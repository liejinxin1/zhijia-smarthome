package com.zhijia.app.data.model.tsl

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TslTest {

    @Test
    fun standardRegistry_resolvesAllMajorSmartHomeCategories() {
        val lockSpec = StandardDeviceRegistry.resolveThingSpec("lock-001")
        assertEquals(DeviceCategory.Lock, lockSpec.category)
        assertTrue(lockSpec.properties.any { it.id == "locked" })
        assertTrue(lockSpec.actions.any { it.id == "unlock" })

        val lightSpec = StandardDeviceRegistry.resolveThingSpec("light-001")
        assertEquals(DeviceCategory.Light, lightSpec.category)
        assertTrue(lightSpec.properties.any { it.id == "brightness" })

        val sensorSpec = StandardDeviceRegistry.resolveThingSpec("sensor-001")
        assertEquals(DeviceCategory.ClimateSensor, sensorSpec.category)
        assertTrue(sensorSpec.properties.any { it.id == "temperature" })
        assertTrue(sensorSpec.properties.any { it.id == "humidity" })

        val acSpec = StandardDeviceRegistry.resolveThingSpec("ac-001")
        assertEquals(DeviceCategory.AirConditioner, acSpec.category)
        assertTrue(acSpec.properties.any { it.id == "target_temp" })
        assertTrue(acSpec.properties.any { it.id == "mode" })

        val curtainSpec = StandardDeviceRegistry.resolveThingSpec("curtain-001")
        assertEquals(DeviceCategory.Curtain, curtainSpec.category)
        assertTrue(curtainSpec.properties.any { it.id == "position" })
        assertTrue(curtainSpec.actions.any { it.id == "open" })

        val plugSpec = StandardDeviceRegistry.resolveThingSpec("plug-001")
        assertEquals(DeviceCategory.SmartPlug, plugSpec.category)
        assertTrue(plugSpec.properties.any { it.id == "current_power_w" })

        val motionSpec = StandardDeviceRegistry.resolveThingSpec("motion-001")
        assertEquals(DeviceCategory.MotionSensor, motionSpec.category)
        assertTrue(motionSpec.properties.any { it.id == "presence" })
    }

    @Test
    fun standardRegistry_autoInfersExtraDynamicProperties() {
        val spec = StandardDeviceRegistry.resolveThingSpec(
            deviceId = "sensor-custom",
            liveFields = mapOf(
                "temperature" to 25.5,
                "humidity" to 60,
                "air_quality_index" to 42,
                "co2_ppm" to 650,
            ),
        )

        assertEquals(DeviceCategory.ClimateSensor, spec.category)
        // Standard properties
        assertTrue(spec.properties.any { it.id == "temperature" })
        assertTrue(spec.properties.any { it.id == "humidity" })
        // Inferred extra properties
        assertTrue(spec.properties.any { it.id == "air_quality_index" })
        assertTrue(spec.properties.any { it.id == "co2_ppm" })
    }
}

