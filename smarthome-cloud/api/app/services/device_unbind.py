"""
正式解绑：清理 DB、MQTT 与 lifecycle 通知（设备程序 dp-* 与 lab 替身区分处理）。
"""

from __future__ import annotations

from sqlalchemy import delete
from sqlalchemy.ext.asyncio import AsyncSession

from app.models import Device, DeviceState, StandinDevice, TransferToken
from app.services.mosquitto_acl import revoke_device_mqtt_user
from app.services.mqtt_bridge import publish_lifecycle
from app.services.security import utcnow


def is_device_program_id(device_id: str) -> bool:
    return str(device_id).startswith("dp-")


async def unbind_home_device(
    db: AsyncSession,
    *,
    home_id: str,
    device_id: str,
) -> None:
    """
    删除家庭内设备绑定。dp-*：删除 standin、撤销 MQTT；lab 替身：仅解绑 standin。
    调用方负责事务边界；MQTT 失败时不应 commit。
    """
    if is_device_program_id(device_id):
        revoke_device_mqtt_user(device_id)

    state = await db.get(DeviceState, device_id)
    if state:
        await db.delete(state)

    standin = await db.get(StandinDevice, device_id)
    if standin:
        if is_device_program_id(device_id):
            await db.delete(standin)
        else:
            standin.bound_home_id = None

    device = await db.get(Device, device_id)
    if device:
        await db.delete(device)

    await db.execute(
        delete(TransferToken).where(
            TransferToken.device_id == device_id,
            TransferToken.home_id == home_id,
        )
    )


def publish_device_removed_lifecycle(*, home_id: str, device_id: str) -> str:
    """向 home/{homeId}/lifecycle 发布 removed；设备端用 sourceDeviceId / payload.deviceId 识别自身。"""
    import uuid

    event_id = str(uuid.uuid4())
    publish_lifecycle(
        {
            "eventId": event_id,
            "homeId": home_id,
            "domain": "device",
            "type": "removed",
            "ts": utcnow().isoformat(),
            "sourceDeviceId": device_id,
            "severity": "info",
            "payload": {"deviceId": device_id, "unbind": True},
        }
    )
    return event_id