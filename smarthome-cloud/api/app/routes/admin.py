"""
管理接口（非 App 产品 API）：注册/启动替身。

用 Header `X-Admin-Token` 保护，避免未授权批量创建设备。
"""

from __future__ import annotations

from fastapi import APIRouter, Depends, Header
from pydantic import BaseModel
from sqlalchemy import select
from sqlalchemy.ext.asyncio import AsyncSession

from app.config import settings
from app.database import get_db
from app.errors import api_error
from app.models import StandinDevice
from app.services.mosquitto_acl import MosquittoProvisionError, ensure_device_mqtt_user
from app.services.standin_runner import new_mqtt_password, start_standin_container, stop_standin_container
from app.thing_templates import TEMPLATES, normalize_type, next_device_id

router = APIRouter(prefix="/_admin", tags=["admin"])


def require_admin(x_admin_token: str | None = Header(default=None, alias="X-Admin-Token")) -> None:
    if not x_admin_token or x_admin_token != settings.admin_token:
        raise api_error("forbidden", "管理口令错误", 403)


class RegisterIn(BaseModel):
    template: str
    name: str | None = None
    device_id: str | None = None


@router.post("/standins/register", dependencies=[Depends(require_admin)])
async def register_standins(body: RegisterIn, db: AsyncSession = Depends(get_db)):
    device_type = normalize_type(body.template)
    if device_type not in TEMPLATES:
        raise api_error("invalid_request", f"未知模板: {body.template}", 400)

    r = await db.execute(select(StandinDevice.id))
    existing = {row[0] for row in r.all()}
    device_id = body.device_id.strip() if body.device_id else next_device_id(existing, device_type)
    if device_id in existing:
        raise api_error("conflict", "device_id 已存在", 409)

    tpl = TEMPLATES[device_type]
    pwd = new_mqtt_password()
    row = StandinDevice(
        id=device_id,
        device_type=device_type,
        name=body.name or tpl["default_name"],
        status="registered",
        capabilities_hint=dict(tpl["capabilities_hint"]),
        mqtt_username=device_id,
        mqtt_password=pwd,
    )
    db.add(row)
    try:
        ensure_device_mqtt_user(device_id, pwd)
    except MosquittoProvisionError:
        await db.rollback()
        raise api_error(
            "mqtt_provision_failed",
            "无法在 Mosquitto 中注册设备 MQTT 账号，请确认 mosquitto 容器已启动且 MOSQUITTO_CONTAINER 配置正确",
            503,
        )
    await db.commit()
    return {
        "standin": {
            "id": row.id,
            "device_type": row.device_type,
            "name": row.name,
            "status": row.status,
            "capabilities_hint": row.capabilities_hint,
        }
    }


@router.post("/standins/{device_id}/start", dependencies=[Depends(require_admin)])
async def start_standins(device_id: str, db: AsyncSession = Depends(get_db)):
    row = await db.get(StandinDevice, device_id)
    if not row:
        raise api_error("not_found", "替身不存在", 404)
    if row.bound_home_id:
        raise api_error("device_bound", "已绑定家庭，请先解绑", 409)

    cid, err = start_standin_container(
        row.id, row.device_type, row.mqtt_username, row.mqtt_password, row.name
    )
    if err:
        row.status = "error"
        await db.commit()
        raise api_error("internal", err, 500)
    row.status = "running"
    row.docker_container_id = cid
    await db.commit()
    return {"standin": {"id": row.id, "status": row.status, "container_id": cid}}


@router.post("/standins/{device_id}/stop", dependencies=[Depends(require_admin)])
async def stop_standins(device_id: str, db: AsyncSession = Depends(get_db)):
    row = await db.get(StandinDevice, device_id)
    if not row:
        raise api_error("not_found", "替身不存在", 404)
    stop_standin_container(device_id)
    row.status = "stopped"
    row.docker_container_id = None
    await db.commit()
    return {"standin": {"id": row.id, "status": row.status}}


@router.get("/standins", dependencies=[Depends(require_admin)])
async def list_standins(db: AsyncSession = Depends(get_db)):
    r = await db.execute(select(StandinDevice).order_by(StandinDevice.id))
    return {
        "standins": [
            {
                "id": s.id,
                "device_type": s.device_type,
                "name": s.name,
                "status": s.status,
                "bound_home_id": s.bound_home_id,
                "discoverable": s.bound_home_id is None and s.status == "running",
            }
            for s in r.scalars()
        ]
    }