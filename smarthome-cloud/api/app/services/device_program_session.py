"""设备程序配网会话：释放未绑定的 dp-* 占位，避免进入 devices:discoverable。"""

from __future__ import annotations

from sqlalchemy.ext.asyncio import AsyncSession

import logging

from app.models import CommissioningSession, StandinDevice
from app.services.mosquitto_acl import MosquittoProvisionError, revoke_device_mqtt_user

logger = logging.getLogger("zhijia.device_program")


async def release_pending_device_program(db: AsyncSession, session: CommissioningSession | None) -> None:
    if session is None:
        return
    device_id = session.pending_device_temp_id
    if not device_id or not str(device_id).startswith("dp-"):
        session.pending_device_temp_id = None
        return
    row = await db.get(StandinDevice, device_id)
    if row is not None and row.bound_home_id is None:
        try:
            revoke_device_mqtt_user(device_id)
        except MosquittoProvisionError:
            logger.error("释放 dp 占位时撤销 MQTT 失败: %s", device_id)
            raise
        await db.delete(row)
    session.pending_device_temp_id = None