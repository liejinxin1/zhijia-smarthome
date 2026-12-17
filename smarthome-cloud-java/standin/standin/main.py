"""
单台替身设备：用 MQTT 账号连 broker，订阅 cmd，上报 state。

为什么独立进程/容器：与 HTTP mock 不同，这里走的是与真硬件相同的主题与载荷形状。
"""

from __future__ import annotations

import json
import os
import random
import time
from datetime import datetime, timezone

import paho.mqtt.client as mqtt

DEVICE_ID = os.environ.get("DEVICE_ID", "device-001")
DEVICE_TYPE = os.environ.get("DEVICE_TYPE", "light")
DEVICE_NAME = os.environ.get("DEVICE_NAME", DEVICE_ID)
MQTT_HOST = os.environ.get("MQTT_HOST", "127.0.0.1")
MQTT_PORT = int(os.environ.get("MQTT_PORT", "1884"))
MQTT_USERNAME = os.environ.get("MQTT_USERNAME", DEVICE_ID)
MQTT_PASSWORD = os.environ.get("MQTT_PASSWORD", "")

home_id: str | None = os.environ.get("HOME_ID") or None


def now_iso() -> str:
    return datetime.now(timezone.utc).isoformat()


def base_state() -> dict:
    """各类初始状态——属性名与 StandardDeviceRegistry 一致。"""
    if DEVICE_TYPE == "lock":
        return {"locked": True, "battery": 88, "door_open": False}
    if DEVICE_TYPE == "light":
        return {"on": False, "brightness": 70, "color_temp": 4000}
    if DEVICE_TYPE == "fan_light":
        return {
            "on": False,
            "brightness": 70,
            "color_temp": 4000,
            "fan_on": False,
            "fan_speed": 50,
        }
    if DEVICE_TYPE == "ac":
        return {
            "power": False,
            "mode": "cool",
            "target_temperature": 26.0,
            "current_temperature": 26.5,
            "fan_speed": "auto",
        }
    if DEVICE_TYPE == "curtain":
        return {"position": 0, "state": "stopped"}
    if DEVICE_TYPE == "plug":
        return {"power": False, "current_power_w": 0.0, "voltage_v": 220.0, "total_energy_kwh": 0.0}
    if DEVICE_TYPE == "sensor":
        return {"temperature": 26.0, "humidity": 58, "battery": 92}
    if DEVICE_TYPE == "motion":
        return {"presence": False, "illuminance_lux": 350, "battery": 96}
    return {}


state = base_state()


def topics(h_id: str) -> dict[str, str]:
    prefix = f"home/{h_id}/device/{DEVICE_ID}"
    return {"cmd": f"{prefix}/cmd", "state": f"{prefix}/state", "event": f"{prefix}/event"}


def publish_state(client: mqtt.Client, h_id: str) -> None:
    t = topics(h_id)
    body = {
        **state,
        "online": True,
        "name": DEVICE_NAME,
        "deviceType": DEVICE_TYPE,
        "deviceId": DEVICE_ID,
        "homeId": h_id,
        "ts": now_iso(),
    }
    client.publish(t["state"], json.dumps(body), qos=1, retain=True)
    print(f"[{DEVICE_ID}] state -> {t['state']} {body}")


def _coerce_value(prop: str, val):  # 与 App ThingModel 常见类型对齐
    if isinstance(val, bool):
        return val
    if prop in ("brightness", "color_temp", "position", "humidity", "battery", "illuminance_lux"):
        try:
            return int(val)
        except (TypeError, ValueError):
            return val
    if prop in ("target_temperature", "current_temperature", "temperature", "current_power_w", "voltage_v", "total_energy_kwh"):
        try:
            return float(val)
        except (TypeError, ValueError):
            return val
    return val


def _apply_property(prop: str, val) -> None:
    """处理 App 发来的 set_property（含 property / value 及同名键）。"""
    if not prop:
        return
    coerced = _coerce_value(prop, val)
    state[prop] = coerced
    if prop == "position" and DEVICE_TYPE == "curtain":
        state["state"] = "stopped" if coerced in (0, 100) else "moving"
    if prop == "power" and DEVICE_TYPE == "plug":
        state["current_power_w"] = 48.5 if coerced else 0.0


def _apply_set_property(cmd: dict) -> None:
    prop = cmd.get("property")
    if prop:
        raw = cmd.get("value", cmd.get(prop))
        _apply_property(str(prop), raw)
    for key, val in cmd.items():
        if key in ("action", "command", "property", "value"):
            continue
        if key in state or key in (
            "on",
            "brightness",
            "color_temp",
            "locked",
            "door_open",
            "power",
            "mode",
            "fan_speed",
            "target_temperature",
            "current_temperature",
            "position",
            "state",
            "presence",
            "humidity",
            "temperature",
        ):
            _apply_property(key, val)


def handle_command(client: mqtt.Client, h_id: str, cmd: dict) -> None:
    action = cmd.get("action") or cmd.get("command") or "unknown"
    print(f"[{DEVICE_ID}] cmd action={action} payload={cmd}")

    if action == "set_property":
        _apply_set_property(cmd)
        publish_state(client, h_id)
        return

    if DEVICE_TYPE == "lock":
        if action == "unlock":
            state["locked"] = False
        elif action == "lock":
            state["locked"] = True
        else:
            _apply_set_property(cmd)
    elif DEVICE_TYPE in ("light", "fan_light"):
        if DEVICE_TYPE == "fan_light" and action in ("fan_on", "fan_off", "set_fan_speed"):
            if action == "fan_on":
                state["fan_on"] = True
            elif action == "fan_off":
                state["fan_on"] = False
            elif action == "set_fan_speed":
                state["fan_speed"] = int(cmd.get("fan_speed", state.get("fan_speed", 50)))
                state["fan_on"] = True
            publish_state(client, h_id)
            return
        if action in ("on", "toggle"):
            state["on"] = not state["on"] if action == "toggle" else True
        elif action == "off":
            state["on"] = False
        elif action == "set_brightness":
            state["brightness"] = int(cmd.get("brightness", state.get("brightness", 50)))
            state["on"] = True
        else:
            _apply_set_property(cmd)
    elif DEVICE_TYPE == "plug":
        if action in ("on", "toggle"):
            nxt = not state["power"] if action == "toggle" else True
            if "power" in cmd:
                nxt = bool(cmd["power"])
            state["power"] = nxt
            state["current_power_w"] = 48.5 if nxt else 0.0
        elif action == "off":
            state["power"] = False
            state["current_power_w"] = 0.0
        else:
            _apply_set_property(cmd)
    elif DEVICE_TYPE == "ac":
        if action in ("on", "power_on"):
            state["power"] = True
        elif action in ("off", "power_off"):
            state["power"] = False
        elif action == "set_temp":
            t = float(cmd.get("temp") or cmd.get("target_temperature", 26))
            state["target_temperature"] = t
            state["current_temperature"] = t
            state["power"] = True
        else:
            _apply_set_property(cmd)
    elif DEVICE_TYPE == "curtain":
        if action in ("open", "close", "stop"):
            if action == "open":
                state["position"] = 100
            elif action == "close":
                state["position"] = 0
            state["state"] = "stopped" if action == "stop" else "moving"
        else:
            _apply_set_property(cmd)
    elif DEVICE_TYPE == "motion":
        if action == "simulate_presence":
            state["presence"] = bool(cmd.get("presence", True))
        else:
            _apply_set_property(cmd)
    else:
        _apply_set_property(cmd)

    # triggerAction 可能附带额外字段，一并写入 state
    for key, val in cmd.items():
        if key in ("action", "command"):
            continue
        if key in state:
            state[key] = _coerce_value(key, val)

    publish_state(client, h_id)


def on_connect(client, _userdata, _flags, reason_code, _properties=None):
    if reason_code != 0:
        print(f"[{DEVICE_ID}] 连接失败 rc={reason_code}")
        return
    print(f"[{DEVICE_ID}] 已连接 {MQTT_HOST}:{MQTT_PORT} 用户={MQTT_USERNAME}")
    client.subscribe(f"home/+/device/{DEVICE_ID}/cmd", qos=1)
    client.subscribe("home/+/lifecycle", qos=1)
    if home_id:
        publish_state(client, home_id)


def on_message(client, _userdata, msg):
    global home_id
    text = msg.payload.decode("utf-8")
    try:
        payload = json.loads(text)
    except json.JSONDecodeError:
        payload = {"raw": text}

    if msg.topic.endswith("/lifecycle"):
        if payload.get("sourceDeviceId") == DEVICE_ID:
            evt_type = payload.get("type")
            pl = payload.get("payload") or {}
            target = payload.get("targetDeviceId") or pl.get("deviceId")
            if evt_type == "commissioned":
                home_id = payload.get("homeId") or msg.topic.split("/")[1]
                print(f"[{DEVICE_ID}] 绑定到家庭 {home_id}")
                publish_state(client, home_id)
                time.sleep(0.25)
                publish_state(client, home_id)
            elif evt_type == "removed" and (target == DEVICE_ID or pl.get("deviceId") == DEVICE_ID):
                print(f"[{DEVICE_ID}] 已从家庭解绑，停止上报")
                home_id = None
        return

    parts = msg.topic.split("/")
    if len(parts) >= 5 and parts[2] == "device" and parts[4] == "cmd":
        h_id = parts[1]
        home_id = h_id
        handle_command(client, h_id, payload)


def sensor_loop(client: mqtt.Client):
    if DEVICE_TYPE != "sensor" or not home_id:
        return
    while True:
        time.sleep(6)
        if not home_id:
            continue
        state["temperature"] = round(state.get("temperature", 26) + random.uniform(-0.2, 0.2), 1)
        state["humidity"] = max(20, min(95, state.get("humidity", 50) + random.randint(-1, 1)))
        publish_state(client, home_id)


def main():
    client = mqtt.Client(mqtt.CallbackAPIVersion.VERSION2, client_id=f"standin-{DEVICE_ID}")
    client.username_pw_set(MQTT_USERNAME, MQTT_PASSWORD)
    client.on_connect = on_connect
    client.on_message = on_message
    client.connect(MQTT_HOST, MQTT_PORT, 60)

    import threading

    threading.Thread(target=sensor_loop, args=(client,), daemon=True).start()
    client.loop_forever()


if __name__ == "__main__":
    main()