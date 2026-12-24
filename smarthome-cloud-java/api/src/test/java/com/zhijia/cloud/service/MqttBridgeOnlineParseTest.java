package com.zhijia.cloud.service;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;

/** MQTT state payload 中 online 字段解析（与 MqttBridgeService.saveState 逻辑一致）。 */
class MqttBridgeOnlineParseTest {
    @Test
    void onlineFalseInPayload() {
        Map<String, Object> payload = new HashMap<>();
        payload.put("online", false);
        Object onlineVal = payload.get("online");
        assertFalse(Boolean.valueOf(String.valueOf(onlineVal)));
    }

    @Test
    void onlineDefaultsWhenMissing() {
        Map<String, Object> payload = new HashMap<>();
        payload.put("power", true);
        Object onlineVal = payload.get("online");
        boolean online = onlineVal != null ? Boolean.parseBoolean(String.valueOf(onlineVal)) : true;
        assertTrue(online);
    }
}