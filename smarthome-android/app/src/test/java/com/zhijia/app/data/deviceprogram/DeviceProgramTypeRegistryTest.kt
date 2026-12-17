package com.zhijia.app.data.deviceprogram

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 覆盖与 AppGraph 类似的类加载顺序：先碰到 [DeviceProgramType.Light]，再读 [DeviceProgramType.supportedTypes]。
 */
class DeviceProgramTypeRegistryTest {
    @Test
    fun supportedTypes_afterEarlyLightReference_hasNoNullsAndContainsLightAndLock() {
        // 模拟 BleDirectGattClient 在 Repository 构造时读取默认类型
        val earlyWire = DeviceProgramType.Light.wire
        assertEquals("light", earlyWire)

        val types = DeviceProgramType.supportedTypes
        assertEquals(4, types.size)
        types.forEach { type ->
            assertNotNull(type)
            assertTrue(type.displayName.isNotBlank())
            assertTrue(type.wire.isNotBlank())
        }
        assertTrue(types.contains(DeviceProgramType.Light))
        assertTrue(types.contains(DeviceProgramType.Lock))
        assertTrue(types.contains(DeviceProgramType.FanLight))
    }

    @Test
    fun fromWire_matchesRegistryTypes() {
        DeviceProgramType.supportedTypes.forEach { type ->
            assertEquals(type, DeviceProgramType.fromWire(type.wire))
        }
    }
}