"""
物模型模板：属性 id 与 smarthome-android 的 StandardDeviceRegistry 对齐。

capabilities_hint 必须是 JSON **对象**（dict），不能是数组——App Gson 会按 Map 解析。
"""

from __future__ import annotations

from typing import Any

# 每种 device_type 的默认 capabilities_hint（注册替身时写入 DB，可被 MQTT 实时值覆盖）
TEMPLATES: dict[str, dict[str, Any]] = {
    "lock": {
        "id_prefix": "lock",
        "model": "ZH-LOCK-01",
        "manufacturer": "Zhijia",
        "default_name": "智能门锁",
        "capabilities_hint": {"locked": True, "battery": 88, "door_open": False},
        "device_type": "lock",
    },
    "light": {
        "id_prefix": "light",
        "model": "ZH-LIGHT-01",
        "manufacturer": "Zhijia",
        "default_name": "智能灯",
        "capabilities_hint": {"on": False, "brightness": 70, "color_temp": 4000},
        "device_type": "light",
    },
    "fan_light": {
        "id_prefix": "fanlight",
        "model": "ZH-FANLIGHT-01",
        "manufacturer": "Zhijia",
        "default_name": "风扇灯",
        "capabilities_hint": {
            "on": False,
            "brightness": 80,
            "color_temp": 4000,
            "fan_on": False,
            "fan_speed": 2,
        },
        "device_type": "fan_light",
    },
    "sensor": {
        "id_prefix": "sensor",
        "model": "ZH-TH-01",
        "manufacturer": "Zhijia",
        "default_name": "温湿度传感器",
        "capabilities_hint": {"temperature": 26.0, "humidity": 58, "battery": 92},
        "device_type": "sensor",
    },
    "ac": {
        "id_prefix": "ac",
        "model": "ZH-AC-01",
        "manufacturer": "Zhijia",
        "default_name": "空调",
        "capabilities_hint": {
            "power": False,
            "target_temperature": 26.0,
            "current_temperature": 26.5,
            "mode": "cool",
            "fan_speed": "auto",
        },
        "device_type": "ac",
    },
    "curtain": {
        "id_prefix": "curtain",
        "model": "ZH-CURTAIN-01",
        "manufacturer": "Zhijia",
        "default_name": "电动窗帘",
        "capabilities_hint": {"position": 0, "state": "stopped"},
        "device_type": "curtain",
    },
    "plug": {
        "id_prefix": "plug",
        "model": "ZH-PLUG-01",
        "manufacturer": "Zhijia",
        "default_name": "智能插座",
        "capabilities_hint": {
            "power": False,
            "current_power_w": 0.0,
            "voltage_v": 220.0,
            "total_energy_kwh": 0.0,
        },
        "device_type": "plug",
    },
    "motion": {
        "id_prefix": "motion",
        "model": "ZH-PIR-01",
        "manufacturer": "Zhijia",
        "default_name": "人体传感器",
        "capabilities_hint": {"presence": False, "illuminance_lux": 350, "battery": 96},
        "device_type": "motion",
    },
}


def normalize_type(template: str) -> str:
    """把别名统一成模板键（例如 outlet → plug）。"""
    aliases = {
        "outlet": "plug",
        "climate_sensor": "sensor",
        "pir": "motion",
        "air_conditioner": "ac",
        "ceiling_fan_light": "fan_light",
        "fanlight": "fan_light",
    }
    return aliases.get(template, template)


# 设备程序 BLE 配网 allocate 支持的类型（须与 App 模拟多设备一致）
DEVICE_PROGRAM_TYPES: frozenset[str] = frozenset({"light", "lock", "ac", "fan_light"})


def next_device_id(existing_ids: set[str], device_type: str) -> str:
    tpl = TEMPLATES.get(device_type)
    if not tpl:
        raise ValueError("invalid_template")
    prefix = f"{tpl['id_prefix']}-"
    max_n = 0
    for did in existing_ids:
        if did.startswith(prefix):
            tail = did[len(prefix) :]
            if tail.isdigit():
                max_n = max(max_n, int(tail))
    return f"{prefix}{max_n + 1:03d}"