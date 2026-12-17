"""
设备与配网：discoverable 只来自 DB 中未绑定替身；绑定后走 MQTT lifecycle。
"""

from __future__ import annotations

import secrets
import uuid
from datetime import timedelta

from fastapi import APIRouter, Depends
from pydantic import BaseModel, Field
from sqlalchemy import select
from sqlalchemy.ext.asyncio import AsyncSession

from app.database import get_db
from app.deps import get_current_user, require_step_up
from app.api_response import success
from app.errors import api_error
from app.models import (
    CommissioningSession,
    Device,
    DeviceState,
    Home,
    StandinDevice,
    TransferToken,
    User,
)
from app.routes.homes import _ensure_member
from app.config import settings
from app.services.device_program_session import release_pending_device_program
from app.services.mosquitto_acl import MosquittoProvisionError, ensure_device_mqtt_user
from app.services.device_unbind import publish_device_removed_lifecycle, unbind_home_device
from app.services.mqtt_bridge import publish_lifecycle
from app.services.security import utcnow
from app.services.standin_runner import new_mqtt_password
from app.thing_templates import DEVICE_PROGRAM_TYPES, TEMPLATES, normalize_type

router = APIRouter(tags=["devices"])


class OpenSessionIn(BaseModel):
    channel: str
    hint: str | None = None
    client_session_id: str | None = None


class DeviceProgramAllocateIn(BaseModel):
    """设备程序（手机扮演设备）占位：创建可 MQTT 连云的 slot，凭据经 App 蓝牙下发，不走 Wi-Fi 明文上云。"""

    device_type: str
    name: str | None = None


class CommissionedIn(BaseModel):
    session_id: str
    commissioning_token: str
    channel: str
    adapter: str
    public_key: str | None = None
    node_ids: list[str] | None = None
    model: str | None = None
    manufacturer: str | None = None
    serial_hint: str | None = None
    capabilities_hint: dict | None = None
    client_device_temp_id: str | None = None


class TransferIn(BaseModel):
    expires_in: int | None = None


class ClaimIn(BaseModel):
    transfer_token: str


def _device_json(d: Device, state: DeviceState | None) -> dict:
    caps = {}
    if state and state.payload:
        caps = {k: v for k, v in state.payload.items() if k not in ("deviceId", "homeId", "ts", "name", "deviceType")}
    online = state.online if state and state.online is not None else bool(state and state.payload.get("online"))
    return {
        "id": d.id,
        "home_id": d.home_id,
        "name": d.name or d.id,
        "adapter": d.adapter,
        "status": d.status,
        "online": online,
        "capabilities_status": d.capabilities_status,
        "cloud_dependent": d.cloud_dependent,
        "model": d.model,
        "manufacturer": d.manufacturer,
        "capabilities": caps or None,
        "created_at": d.created_at.isoformat(),
    }


@router.post("/v1/homes/{home_id}/commissioning/sessions")
async def open_session(
    home_id: str,
    body: OpenSessionIn,
    ctx=Depends(get_current_user),
    db: AsyncSession = Depends(get_db),
):
    user, _ = ctx
    if not await _ensure_member(db, user.id, home_id):
        raise api_error("not_found", "家庭不存在", 404)
    token = secrets.token_urlsafe(24)
    session = CommissioningSession(
        home_id=home_id,
        channel=body.channel,
        commissioning_token=token,
        client_session_id=body.client_session_id,
        expires_at=utcnow() + timedelta(minutes=15),
    )
    db.add(session)
    await db.commit()
    return success(
        {
            "session_id": session.id,
            "expires_in": 900,
            "commissioning_token": token,
            "home_id": home_id,
            "channel": body.channel,
        }
    )


@router.get("/v1/homes/{home_id}/commissioning/sessions/{session_id}")
async def get_session(
    home_id: str,
    session_id: str,
    ctx=Depends(get_current_user),
    db: AsyncSession = Depends(get_db),
):
    user, _ = ctx
    if not await _ensure_member(db, user.id, home_id):
        raise api_error("not_found", "家庭不存在", 404)
    s = await db.get(CommissioningSession, session_id)
    if not s or s.home_id != home_id:
        raise api_error("not_found", "会话不存在", 404)
    return success(
        {
            "status": s.status,
            "channel": s.channel,
            "error_code": None,
            "device_id": None,
            "updated_at": s.created_at.isoformat(),
        }
    )


@router.post("/v1/homes/{home_id}/commissioning/sessions/{session_id}/cancel")
async def cancel_session(
    home_id: str,
    session_id: str,
    ctx=Depends(get_current_user),
    db: AsyncSession = Depends(get_db),
):
    user, _ = ctx
    if not await _ensure_member(db, user.id, home_id):
        raise api_error("not_found", "家庭不存在", 404)
    s = await db.get(CommissioningSession, session_id)
    if not s or s.home_id != home_id:
        raise api_error("not_found", "会话不存在", 404)
    try:
        await release_pending_device_program(db, s)
    except MosquittoProvisionError:
        await db.rollback()
        raise api_error(
            "mqtt_provision_failed",
            "无法在 Mosquitto 中撤销占位设备 MQTT 账号，请确认 mosquitto 容器已启动",
            503,
        )
    s.status = "cancelled"
    await db.commit()
    return success({"status": s.status, "channel": s.channel, "updated_at": utcnow().isoformat()})


@router.get("/v1/homes/{home_id}/devices:discoverable")
async def discoverable(home_id: str, ctx=Depends(get_current_user), db: AsyncSession = Depends(get_db)):
    user, _ = ctx
    if not await _ensure_member(db, user.id, home_id):
        raise api_error("not_found", "家庭不存在", 404)
    r = await db.execute(
        select(StandinDevice).where(
            StandinDevice.bound_home_id.is_(None),
            StandinDevice.status == "running",
            StandinDevice.id.not_like("dp-%"),
        )
    )
    devices = []
    for s in r.scalars():
        tpl = TEMPLATES.get(s.device_type, {})
        devices.append(
            {
                "id": s.id,
                "name": s.name,
                "device_type": s.device_type,
                "model": tpl.get("model"),
                "manufacturer": tpl.get("manufacturer"),
                "capabilities_hint": s.capabilities_hint,
                "adapter_hint": "lab",
            }
        )
    return success({"devices": devices})


@router.post("/v1/homes/{home_id}/commissioning/sessions/{session_id}/device-program:allocate")
async def allocate_device_program(
    home_id: str,
    session_id: str,
    body: DeviceProgramAllocateIn,
    ctx=Depends(get_current_user),
    db: AsyncSession = Depends(get_db),
):
    """为 open 的配网会话预分配设备 id 与 MQTT 账号（不启 Docker），供 App 经 BLE 下发给设备程序。"""
    user, _ = ctx
    if not await _ensure_member(db, user.id, home_id):
        raise api_error("not_found", "家庭不存在", 404)

    s = await db.get(CommissioningSession, session_id)
    if not s or s.home_id != home_id:
        raise api_error("invalid_request", "配网会话无效", 400)
    if s.status not in ("open", "completing"):
        raise api_error("invalid_request", "会话已结束", 400)
    if s.channel != "ble":
        raise api_error("invalid_request", "仅 channel=ble 的会话可分配设备程序位", 400)

    device_type = normalize_type(body.device_type)
    if device_type not in DEVICE_PROGRAM_TYPES:
        raise api_error(
            "invalid_request",
            "设备程序仅支持 light、lock、ac、fan_light",
            400,
        )
    if device_type not in TEMPLATES:
        raise api_error("invalid_request", f"未知设备类型: {body.device_type}", 400)

    tpl = TEMPLATES[device_type]
    try:
        await release_pending_device_program(db, s)
    except MosquittoProvisionError:
        await db.rollback()
        raise api_error(
            "mqtt_provision_failed",
            "无法在 Mosquitto 中撤销占位设备 MQTT 账号，请确认 mosquitto 容器已启动",
            503,
        )
    device_id = f"dp-{uuid.uuid4().hex[:16]}"
    pwd = new_mqtt_password()
    row = StandinDevice(
        id=device_id,
        device_type=device_type,
        name=body.name or tpl["default_name"],
        status="running",
        capabilities_hint=dict(tpl["capabilities_hint"]),
        mqtt_username=device_id,
        mqtt_password=pwd,
    )
    db.add(row)
    s.pending_device_temp_id = device_id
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
    return success(
        {
            "client_device_temp_id": device_id,
            "device_type": device_type,
            "mqtt_port": settings.host_mqtt_port,
            "mqtt_username": device_id,
            "mqtt_password": pwd,
        }
    )


@router.post("/v1/homes/{home_id}/devices:commissioned")
async def commissioned(
    home_id: str,
    body: CommissionedIn,
    ctx=Depends(get_current_user),
    db: AsyncSession = Depends(get_db),
):
    user, _ = ctx
    if not await _ensure_member(db, user.id, home_id):
        raise api_error("not_found", "家庭不存在", 404)

    s = await db.get(CommissioningSession, body.session_id)
    if not s or s.home_id != home_id:
        raise api_error("invalid_request", "配网会话无效", 400)
    if s.commissioning_token != body.commissioning_token:
        raise api_error("invalid_request", "commissioning_token 错误", 400)
    if s.status not in ("open", "completing"):
        raise api_error("invalid_request", "会话已结束", 400)

    temp_id = body.client_device_temp_id
    if not temp_id:
        raise api_error("invalid_request", "client_device_temp_id 必填", 400)

    standin = await db.get(StandinDevice, temp_id)
    if not standin or standin.bound_home_id:
        raise api_error("device_not_discoverable", "替身不可发现", 404)
    if standin.status != "running":
        raise api_error("device_offline", "替身未运行", 409)

    # App 允许 adapter=lab；不因非 cloud 拒绝
    device = Device(
        id=temp_id,
        home_id=home_id,
        name=standin.name,
        adapter=body.adapter or "lab",
        status="ready",
        capabilities_status="ready",
        model=body.model or TEMPLATES.get(standin.device_type, {}).get("model"),
        manufacturer=body.manufacturer or TEMPLATES.get(standin.device_type, {}).get("manufacturer"),
    )
    db.add(device)
    standin.bound_home_id = home_id
    s.status = "succeeded"
    s.pending_device_temp_id = None
    await db.commit()

    event_id = str(uuid.uuid4())
    lifecycle = {
        "eventId": event_id,
        "homeId": home_id,
        "domain": "device",
        "type": "commissioned",
        "ts": utcnow().isoformat(),
        "sourceDeviceId": device.id,
        "severity": "info",
        "payload": {"deviceId": device.id},
    }
    publish_lifecycle(lifecycle)

    return success(
        {
        "device": {
            "id": device.id,
            "home_id": device.home_id,
            "name": device.name,
            "adapter": device.adapter,
            "status": device.status,
            "online": False,
            "capabilities_status": device.capabilities_status,
            "cloud_dependent": False,
            "model": device.model,
            "manufacturer": device.manufacturer,
            "created_at": device.created_at.isoformat(),
        },
        "lifecycle_event_id": event_id,
        "capabilities_status": "ready",
        }
    )


@router.get("/v1/homes/{home_id}/devices")
async def list_devices(home_id: str, ctx=Depends(get_current_user), db: AsyncSession = Depends(get_db)):
    user, _ = ctx
    if not await _ensure_member(db, user.id, home_id):
        raise api_error("not_found", "家庭不存在", 404)
    r = await db.execute(select(Device).where(Device.home_id == home_id))
    out = []
    for d in r.scalars():
        st = await db.get(DeviceState, d.id)
        out.append(_device_json(d, st))
    return success({"devices": out})


@router.get("/v1/homes/{home_id}/devices/{device_id}")
async def get_device(
    home_id: str,
    device_id: str,
    ctx=Depends(get_current_user),
    db: AsyncSession = Depends(get_db),
):
    user, _ = ctx
    if not await _ensure_member(db, user.id, home_id):
        raise api_error("not_found", "家庭不存在", 404)
    d = await db.get(Device, device_id)
    if not d or d.home_id != home_id:
        raise api_error("not_found", "设备不存在", 404)
    st = await db.get(DeviceState, device_id)
    return success(_device_json(d, st))


@router.post("/v1/homes/{home_id}/devices/{device_id}/capabilities:probe")
async def probe_capabilities(
    home_id: str,
    device_id: str,
    ctx=Depends(get_current_user),
    db: AsyncSession = Depends(get_db),
):
    user, _ = ctx
    if not await _ensure_member(db, user.id, home_id):
        raise api_error("not_found", "家庭不存在", 404)
    d = await db.get(Device, device_id)
    if not d or d.home_id != home_id:
        raise api_error("not_found", "设备不存在", 404)
    st = await db.get(DeviceState, device_id)
    caps = st.payload if st else {}
    return success(
        {
            "job_id": str(uuid.uuid4()),
            "status": "done",
            "capabilities": {k: v for k, v in caps.items() if k not in ("deviceId", "homeId", "ts")},
            "probed_at": utcnow().isoformat(),
        }
    )


@router.delete("/v1/homes/{home_id}/devices/{device_id}")
async def unbind_device(
    home_id: str,
    device_id: str,
    user: User = Depends(require_step_up("step_up_unbind_device")),
    db: AsyncSession = Depends(get_db),
):
    if not await _ensure_member(db, user.id, home_id):
        raise api_error("not_found", "家庭不存在", 404)
    d = await db.get(Device, device_id)
    if not d or d.home_id != home_id:
        raise api_error("not_found", "设备不存在", 404)
    try:
        await unbind_home_device(db, home_id=home_id, device_id=device_id)
        await db.commit()
    except MosquittoProvisionError:
        await db.rollback()
        raise api_error(
            "mqtt_provision_failed",
            "无法在 Mosquitto 中撤销设备 MQTT 账号，请确认 mosquitto 容器已启动且 MOSQUITTO_CONTAINER 正确",
            503,
        )
    event_id = publish_device_removed_lifecycle(home_id=home_id, device_id=device_id)
    return success({"removed": True, "lifecycle_event_id": event_id})


@router.post("/v1/homes/{home_id}/devices/{device_id}/transfer")
async def transfer_device(
    home_id: str,
    device_id: str,
    body: TransferIn,
    user: User = Depends(require_step_up("step_up_transfer_device")),
    db: AsyncSession = Depends(get_db),
):
    if not await _ensure_member(db, user.id, home_id):
        raise api_error("not_found", "家庭不存在", 404)
    d = await db.get(Device, device_id)
    if not d or d.home_id != home_id:
        raise api_error("not_found", "设备不存在", 404)
    token = secrets.token_urlsafe(32)
    # 转让令牌默认 24 小时：给另一账号足够时间扫码/输码认领，与短期 access token 无关
    exp = utcnow() + timedelta(seconds=body.expires_in or 86400)
    db.add(TransferToken(token=token, device_id=device_id, home_id=home_id, expires_at=exp))
    await db.commit()
    return success(
        {
            "transfer_token": token,
            "expires_at": exp.isoformat(),
            "redeem_url_hint": f"/v1/homes/{home_id}/devices:claim",
        }
    )


@router.post("/v1/homes/{home_id}/devices:claim")
async def claim_device(
    home_id: str,
    body: ClaimIn,
    ctx=Depends(get_current_user),
    db: AsyncSession = Depends(get_db),
):
    user, _ = ctx
    if not await _ensure_member(db, user.id, home_id):
        raise api_error("not_found", "家庭不存在", 404)
    tt = await db.get(TransferToken, body.transfer_token)
    if not tt or tt.used_at or tt.expires_at < utcnow():
        raise api_error("invalid_request", "转让令牌无效", 400)
    d = await db.get(Device, tt.device_id)
    if not d:
        raise api_error("not_found", "设备不存在", 404)
    if d.home_id != tt.home_id:
        raise api_error("device_owned", "设备归属冲突", 409)
    # 简化：同用户另一家庭 claim —— 仅改 home_id
    d.home_id = home_id
    tt.used_at = utcnow()
    await db.commit()
    st = await db.get(DeviceState, d.id)
    return success(_device_json(d, st))