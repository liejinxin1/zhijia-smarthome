"""
API 内 MQTT 客户端：订阅 state 写入 DB，并向 cmd 下发（探活等）。

主题与 App/Wave0 一致：home/{homeId}/device/{deviceId}/state|cmd|event
"""

from __future__ import annotations

import json
import logging
import threading
from datetime import datetime, timezone

import paho.mqtt.client as mqtt
from sqlalchemy import select

from app.config import settings
from app.database import SessionLocal
from app.models import DeviceState
from app.services.device_unbind import try_device_program_self_reset_from_mqtt

logger = logging.getLogger("zhijia.mqtt")

_client: mqtt.Client | None = None


def _on_message(_client, _userdata, msg):
    try:
        text = msg.payload.decode("utf-8")
        payload = json.loads(text)
    except Exception:  # noqa: BLE001
        return
    parts = msg.topic.split("/")
    if len(parts) < 5 or parts[0] != "home" or parts[2] != "device":
        return
    suffix = parts[4]
    home_id = parts[1]
    device_id = parts[3]

    if suffix == "event":

        async def _handle_event():
            async with SessionLocal() as db:
                handled = await try_device_program_self_reset_from_mqtt(
                    db,
                    home_id=home_id,
                    device_id=device_id,
                    payload=payload,
                )
                if handled:
                    logger.info("设备程序自助解绑 home=%s device=%s", home_id, device_id)
                else:
                    logger.info("设备事件 topic=%s（未触发解绑）", msg.topic)

        import asyncio

        asyncio.run(_handle_event())
        return

    if suffix != "state":
        return

    async def _save():
        async with SessionLocal() as db:
            row = await db.get(DeviceState, device_id)
            if not row:
                row = DeviceState(device_id=device_id, home_id=home_id, payload=payload)
                row.online = bool(payload.get("online", True))
                row.updated_at = datetime.now(timezone.utc)
                db.add(row)
            else:
                row.home_id = home_id
                row.payload = payload
                row.online = bool(payload.get("online", True))
                row.updated_at = datetime.now(timezone.utc)
            await db.commit()

    import asyncio

    # MQTT 回调在独立线程里，用新事件循环写库，避免和 FastAPI 主循环打架
    asyncio.run(_save())


def publish_lifecycle(event: dict) -> None:
    """绑定/解绑后通知设备订阅 lifecycle。"""
    if not _client:
        return
    topic = f"home/{event['homeId']}/lifecycle"
    _client.publish(topic, json.dumps(event), qos=1)


def publish_cmd(home_id: str, device_id: str, body: dict) -> None:
    topic = f"home/{home_id}/device/{device_id}/cmd"
    if _client:
        _client.publish(topic, json.dumps(body), qos=1)


def start_mqtt_bridge() -> None:
    global _client

    def _run():
        global _client
        _client = mqtt.Client(mqtt.CallbackAPIVersion.VERSION2)
        _client.on_message = _on_message
        _client.connect(settings.mqtt_host, settings.mqtt_port, 60)
        _client.subscribe(
            [
                ("home/+/device/+/state", 1),
                ("home/+/device/+/event", 1),
            ],
        )
        logger.info("MQTT 桥接已订阅 home/+/device/+/state 与 .../event")
        _client.loop_forever()

    threading.Thread(target=_run, name="mqtt-bridge", daemon=True).start()