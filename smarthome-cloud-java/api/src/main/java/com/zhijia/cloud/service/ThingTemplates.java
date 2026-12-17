package com.zhijia.cloud.service;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import org.springframework.stereotype.Component;

/** 物模型模板：与 Android StandardDeviceRegistry 属性 id 对齐。 */
@Component
public class ThingTemplates {

    public record TemplateInfo(
            String idPrefix,
            String model,
            String manufacturer,
            String defaultName,
            Map<String, Object> capabilitiesHint,
            String deviceType) {}

    private static final Map<String, TemplateInfo> TEMPLATES = new HashMap<>();

    static {
        TEMPLATES.put("lock", new TemplateInfo(
                "lock", "ZH-LOCK-01", "Zhijia", "智能门锁",
                Map.of("locked", true, "battery", 88, "door_open", false), "lock"));
        TEMPLATES.put("light", new TemplateInfo(
                "light", "ZH-LIGHT-01", "Zhijia", "智能灯",
                Map.of("on", false, "brightness", 70, "color_temp", 4000), "light"));
        Map<String, Object> fanLightCaps = new HashMap<>();
        fanLightCaps.put("on", false);
        fanLightCaps.put("brightness", 70);
        fanLightCaps.put("color_temp", 4000);
        fanLightCaps.put("fan_on", false);
        fanLightCaps.put("fan_speed", 50);
        TEMPLATES.put("fan_light", new TemplateInfo(
                "fanlight", "ZH-FANLIGHT-01", "Zhijia", "风扇灯", fanLightCaps, "fan_light"));
        TEMPLATES.put("sensor", new TemplateInfo(
                "sensor", "ZH-TH-01", "Zhijia", "温湿度传感器",
                Map.of("temperature", 26.0, "humidity", 58, "battery", 92), "sensor"));
        Map<String, Object> acCaps = new HashMap<>();
        acCaps.put("power", false);
        acCaps.put("target_temperature", 26.0);
        acCaps.put("current_temperature", 26.5);
        acCaps.put("mode", "cool");
        acCaps.put("fan_speed", "auto");
        TEMPLATES.put("ac", new TemplateInfo(
                "ac", "ZH-AC-01", "Zhijia", "空调", acCaps, "ac"));
        TEMPLATES.put("curtain", new TemplateInfo(
                "curtain", "ZH-CURTAIN-01", "Zhijia", "电动窗帘",
                Map.of("position", 0, "state", "stopped"), "curtain"));
        Map<String, Object> plugCaps = new HashMap<>();
        plugCaps.put("power", false);
        plugCaps.put("current_power_w", 0.0);
        plugCaps.put("voltage_v", 220.0);
        plugCaps.put("total_energy_kwh", 0.0);
        TEMPLATES.put("plug", new TemplateInfo(
                "plug", "ZH-PLUG-01", "Zhijia", "智能插座", plugCaps, "plug"));
        TEMPLATES.put("motion", new TemplateInfo(
                "motion", "ZH-PIR-01", "Zhijia", "人体传感器",
                Map.of("presence", false, "illuminance_lux", 350, "battery", 96), "motion"));
    }

    private static final Map<String, String> ALIASES = Map.of(
            "outlet", "plug",
            "climate_sensor", "sensor",
            "pir", "motion",
            "air_conditioner", "ac",
            "fan-light", "fan_light",
            "fanlight", "fan_light");

    public static Map<String, TemplateInfo> templates() {
        return TEMPLATES;
    }

    public static TemplateInfo get(String deviceType) {
        return TEMPLATES.get(deviceType);
    }

    public static String normalizeType(String template) {
        return ALIASES.getOrDefault(template, template);
    }

    public static String nextDeviceId(Set<String> existingIds, String deviceType) {
        TemplateInfo tpl = TEMPLATES.get(deviceType);
        if (tpl == null) {
            throw new IllegalArgumentException("invalid_template");
        }
        String prefix = tpl.idPrefix() + "-";
        int maxN = 0;
        for (String did : existingIds) {
            if (did.startsWith(prefix)) {
                String tail = did.substring(prefix.length());
                if (tail.matches("\\d+")) {
                    maxN = Math.max(maxN, Integer.parseInt(tail));
                }
            }
        }
        return String.format("%s%03d", prefix, maxN + 1);
    }
}