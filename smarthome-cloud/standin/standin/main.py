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
            "brightness": 80,
            "color_temp": 4000,
            "fan_on": False,
            "fan_speed": 2,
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


def _coerce_property(key: str, value) -> object:
    """把 App 传来的属性值转成与物模型一致的类型。"""
    if value is None:
        return value
    if key in ("on", "locked", "power", "door_open", "presence", "fan_on"):
        if isinstance(value, bool):
            return value
        if isinstance(value, (int, float)):
            return bool(value)
        s = str(value).lower()
        return s in ("true", "1", "on", "yes")
    if key in ("brightness", "color_temp", "position", "battery", "humidity", "illuminance_lux", "fan_speed"):
        return int(float(value))
    if key in ("target_temperature", "current_temperature", "current_power_w", "voltage_v", "total_energy_kwh"):
        return float(value)
    if key == "state":
        return str(value)
    return value


def _write_prop(key: str, value) -> None:
    if key not in state and key not in base_state():
        return
    state[key] = _coerce_property(key, value)
    # App 调亮度/开灯时通常会顺带打开开关
    if key == "brightness" and DEVICE_TYPE == "light":
        state["on"] = True
    if key == "power" and DEVICE_TYPE == "plug":
        state["current_power_w"] = 48.5 if state["power"] else 0.0


def mutate_state_for_command(cmd: dict) -> None:
    """
    按 DeviceDetailViewModel 发出的 MQTT 载荷更新 state。
    支持 set_property（含 position 等）以及各类具名 action。
    """
    action = cmd.get("action") or cmd.get("command") or "unknown"

    # App 对非 on/brightness/power 的属性走 set_property，并重复 property 键
    if action == "set_property":
        prop = cmd.get("property")
        if not prop:
            return
        val = cmd.get("value")
        if val is None and prop in cmd:
            val = cmd[prop]
        if val is not None:
            _write_prop(str(prop), val)
        return

    if DEVICE_TYPE == "lock":
        if action == "unlock":
            state["locked"] = False
        elif action == "lock":
            state["locked"] = True
    elif DEVICE_TYPE in ("light", "fan_light"):
        if DEVICE_TYPE == "fan_light" and action in ("fan_on", "fan_off"):
            state["fan_on"] = action == "fan_on"
        if DEVICE_TYPE == "fan_light" and action == "set_fan_speed":
            state["fan_speed"] = int(float(cmd.get("fan_speed", state.get("fan_speed", 2))))
            state["fan_on"] = state["fan_speed"] > 0
        if action == "toggle":
            state["on"] = not bool(state.get("on"))
        elif action == "on":
            state["on"] = True
            if "power" in cmd:
                state["on"] = _coerce_property("on", cmd["power"])
        elif action == "off":
            state["on"] = False
        elif action == "set_brightness":
            b = cmd.get("brightness", state.get("brightness", 50))
            state["brightness"] = int(float(b))
            state["on"] = True
        else:
            keys = ("brightness", "color_temp", "on", "fan_on", "fan_speed") if DEVICE_TYPE == "fan_light" else ("brightness", "color_temp", "on")
            for k in keys:
                if k in cmd:
                    _write_prop(k, cmd[k])
    elif DEVICE_TYPE == "plug":
        if action == "toggle":
            nxt = not bool(state.get("power"))
            state["power"] = nxt
            state["current_power_w"] = 48.5 if nxt else 0.0
        elif action == "on":
            state["power"] = True
            state["current_power_w"] = 48.5
            if "power" in cmd:
                on = _coerce_property("power", cmd["power"])
                state["power"] = on
                state["current_power_w"] = 48.5 if on else 0.0
        elif action == "off":
            state["power"] = False
            state["current_power_w"] = 0.0
        else:
            if "power" in cmd:
                _write_prop("power", cmd["power"])
    elif DEVICE_TYPE == "ac":
        if action in ("on", "power_on", "set_power"):
            state["power"] = True
        elif action in ("off", "power_off"):
            state["power"] = False
        elif action == "set_temp":
            t = float(cmd.get("temp") or cmd.get("target_temperature", 26))
            state["target_temperature"] = t
            state["current_temperature"] = t
            state["power"] = True
        else:
            for k in ("mode", "fan_speed", "target_temperature", "power"):
                if k in cmd:
                    _write_prop(k, cmd[k])
    elif DEVICE_TYPE == "curtain":
        if action == "open":
            state["position"] = 100
            state["state"] = "stopped"
        elif action == "close":
            state["position"] = 0
            state["state"] = "stopped"
        elif action == "stop":
            state["state"] = "stopped"
        elif "position" in cmd:
            _write_prop("position", cmd["position"])
    else:
        # 其余类型：把载荷里除 action 外的键当作属性写入（与 App triggerAction 带 params 一致）
        for k, v in cmd.items():
            if k in ("action", "command"):
                continue
            if k in state or k in base_state():
                _write_prop(k, v)


def handle_command(client: mqtt.Client, h_id: str, cmd: dict) -> None:
    action = cmd.get("action") or cmd.get("command") or "unknown"
    print(f"[{DEVICE_ID}] cmd action={action} payload={cmd}")
    mutate_state_for_command(cmd)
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
        ev_type = payload.get("type")
        src = payload.get("sourceDeviceId") or (payload.get("payload") or {}).get("deviceId")
        if ev_type == "commissioned" and payload.get("sourceDeviceId") == DEVICE_ID:
            home_id = payload.get("homeId") or msg.topic.split("/")[1]
            print(f"[{DEVICE_ID}] 绑定到家庭 {home_id}")
            publish_state(client, home_id)
            time.sleep(0.25)
            publish_state(client, home_id)
        elif ev_type == "removed" and src == DEVICE_ID:
            old_home = home_id
            home_id = None
            print(f"[{DEVICE_ID}] 已从家庭解绑（lifecycle removed）")
            if old_home:
                t = topics(old_home)
                offline = {
                    **base_state(),
                    "online": False,
                    "name": DEVICE_NAME,
                    "deviceType": DEVICE_TYPE,
                    "deviceId": DEVICE_ID,
                    "homeId": old_home,
                    "ts": now_iso(),
                }
                client.publish(t["state"], json.dumps(offline), qos=1, retain=True)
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