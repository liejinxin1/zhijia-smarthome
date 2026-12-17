"""
认证路由：OTP 登录即注册、刷新令牌、会话列表与踢下线。
"""

from __future__ import annotations

from datetime import timedelta

from fastapi import APIRouter, Depends
from pydantic import BaseModel, Field
from sqlalchemy import delete, select
from sqlalchemy.ext.asyncio import AsyncSession

from app.database import get_db
from app.deps import get_bearer_token, get_current_user
from app.api_response import success
from app.errors import api_error
from app.models import HomeMember, OtpChallenge, OtpSendWindow, Session, User
from app.services.security import (
    create_access_token,
    create_step_up_token,
    deliver_otp,
    generate_otp_code,
    hash_otp,
    hash_refresh,
    mask_destination,
    new_refresh_token,
    utcnow,
    verify_otp,
)
from app.config import settings

router = APIRouter(tags=["auth"])

STEP_UP_PURPOSES = {
    "step_up_delete_home",
    "step_up_unbind_device",
    "step_up_transfer_device",
}


class SendOtpIn(BaseModel):
    channel: str
    destination: str
    purpose: str
    device_id: str | None = None
    locale: str | None = None


class VerifyOtpIn(BaseModel):
    challenge_id: str
    code: str
    purpose: str
    device_id: str | None = None
    device_name: str | None = None


class RefreshIn(BaseModel):
    refresh_token: str
    device_id: str | None = None


class LogoutIn(BaseModel):
    refresh_token: str | None = None
    all_devices: bool | None = None


async def _rate_limit_send(db: AsyncSession, destination: str) -> int:
    now = utcnow()
    row = await db.get(OtpSendWindow, destination)
    if not row or now - row.window_start > timedelta(hours=1):
        if row:
            row.window_start = now
            row.send_count = 1
        else:
            db.add(OtpSendWindow(destination=destination, window_start=now, send_count=1))
        await db.commit()
        return settings.otp_resend_cooldown_seconds
    if row.send_count >= settings.otp_hourly_send_limit:
        raise api_error("rate_limited", "发送过于频繁", 429)
    row.send_count += 1
    await db.commit()
    return settings.otp_resend_cooldown_seconds


@router.post("/v1/auth/otp/send")
async def send_otp(body: SendOtpIn, db: AsyncSession = Depends(get_db)):
    if body.channel not in ("sms", "email"):
        raise api_error("invalid_request", "channel 必须是 sms 或 email")
    if body.purpose not in ("login", *STEP_UP_PURPOSES):
        raise api_error("invalid_request", "未知的 purpose")

    code = generate_otp_code()
    challenge = OtpChallenge(
        channel=body.channel,
        destination=body.destination.strip(),
        purpose=body.purpose,
        code_hash=hash_otp(code),
        expires_at=utcnow() + timedelta(seconds=settings.otp_ttl_seconds),
    )
    db.add(challenge)
    await db.commit()

    resend_after = await _rate_limit_send(db, body.destination)
    await deliver_otp(body.channel, body.destination, code)

    return success(
        {
            "challenge_id": challenge.id,
            "expires_in": settings.otp_ttl_seconds,
            "resend_after": resend_after,
            "destination_masked": mask_destination(body.channel, body.destination),
        }
    )


@router.post("/v1/auth/otp/verify")
async def verify_otp(body: VerifyOtpIn, db: AsyncSession = Depends(get_db)):
    challenge = await db.get(OtpChallenge, body.challenge_id)
    if not challenge or challenge.consumed_at:
        raise api_error("invalid_request", "挑战不存在或已使用", 400)
    if challenge.expires_at < utcnow():
        raise api_error("invalid_request", "验证码已过期", 400)
    if challenge.attempts >= settings.otp_max_attempts:
        raise api_error("invalid_request", "尝试次数过多", 400)
    if challenge.purpose != body.purpose:
        raise api_error("invalid_request", "purpose 不匹配", 400)

    challenge.attempts += 1
    if not verify_otp(body.code, challenge.code_hash):
        await db.commit()
        raise api_error("invalid_request", "验证码错误", 400)

    challenge.consumed_at = utcnow()
    await db.commit()

    # 二次验证只发 step_up_token，不创建新会话
    if body.purpose in STEP_UP_PURPOSES:
        # 需要已登录用户——此处简化：用 destination 找用户
        user = await _find_user_by_destination(db, challenge)
        if not user:
            raise api_error("unauthorized", "请先登录", 401)
        token, exp_in = create_step_up_token(user.id, body.purpose)
        return success(
            {
                "step_up_token": token,
                "expires_in": exp_in,
                "purpose": body.purpose,
            }
        )

    user, is_new = await _login_or_register(db, challenge)
    refresh = new_refresh_token()
    access, jti, access_exp = create_access_token(user.id, "")  # 先占位，插入 session 后回填 sid

    session = Session(
        user_id=user.id,
        refresh_token_hash=hash_refresh(refresh),
        access_jti=jti,
        device_id=body.device_id,
        device_name=body.device_name,
    )
    db.add(session)
    await db.flush()
    access, jti, access_exp = create_access_token(user.id, session.id)
    session.access_jti = jti
    await db.commit()

    return success(
        {
            "user": _user_profile(user),
            "access_token": access,
            "access_expires_in": access_exp,
            "refresh_token": refresh,
            "refresh_expires_in": settings.refresh_token_ttl_seconds,
            "session_id": session.id,
            "is_new_user": is_new,
        }
    )


async def _find_user_by_destination(db: AsyncSession, challenge: OtpChallenge) -> User | None:
    if challenge.channel == "email":
        r = await db.execute(select(User).where(User.email == challenge.destination))
    else:
        r = await db.execute(select(User).where(User.phone == challenge.destination))
    return r.scalar_one_or_none()


async def _login_or_register(db: AsyncSession, challenge: OtpChallenge) -> tuple[User, bool]:
    user = await _find_user_by_destination(db, challenge)
    is_new = False
    if not user:
        is_new = True
        user = User()
        if challenge.channel == "email":
            user.email = challenge.destination
        else:
            user.phone = challenge.destination
        db.add(user)
        await db.flush()
    return user, is_new


def _user_profile(user: User) -> dict:
    return {
        "id": user.id,
        "phone": user.phone,
        "email": user.email,
        "destination": user.phone or user.email,
        "created_at": user.created_at.isoformat() if user.created_at else None,
    }


@router.post("/v1/auth/token/refresh")
async def refresh(body: RefreshIn, db: AsyncSession = Depends(get_db)):
    rh = hash_refresh(body.refresh_token)
    r = await db.execute(select(Session).where(Session.refresh_token_hash == rh))
    session = r.scalar_one_or_none()
    if not session or session.revoked_at:
        raise api_error("unauthorized", "刷新令牌无效", 401)
    user = await db.get(User, session.user_id)
    if not user:
        raise api_error("unauthorized", "用户不存在", 401)

    access, jti, access_exp = create_access_token(user.id, session.id)
    session.access_jti = jti
    await db.commit()
    return success(
        {
            "access_token": access,
            "access_expires_in": access_exp,
            "refresh_token": body.refresh_token,
            "refresh_expires_in": settings.refresh_token_ttl_seconds,
            "session_id": session.id,
        }
    )


@router.get("/v1/auth/sessions")
async def list_sessions(
    ctx=Depends(get_current_user),
    db: AsyncSession = Depends(get_db),
):
    user, current = ctx
    r = await db.execute(select(Session).where(Session.user_id == user.id).order_by(Session.created_at.desc()))
    sessions = []
    for s in r.scalars():
        sessions.append(
            {
                "id": s.id,
                "device_name": s.device_name,
                "device_id": s.device_id,
                "created_at": s.created_at.isoformat(),
                "last_seen_at": s.last_seen_at.isoformat(),
                "is_current": s.id == current.id,
            }
        )
    return success({"sessions": sessions})


@router.delete("/v1/auth/sessions/{session_id}")
async def delete_session(
    session_id: str,
    ctx=Depends(get_current_user),
    db: AsyncSession = Depends(get_db),
):
    user, _ = ctx
    target = await db.get(Session, session_id)
    if not target or target.user_id != user.id:
        raise api_error("not_found", "会话不存在", 404)
    target.revoked_at = utcnow()
    await db.commit()
    return success({"ok": True})


@router.post("/v1/auth/logout")
async def logout(
    body: LogoutIn,
    token: str = Depends(get_bearer_token),
    db: AsyncSession = Depends(get_db),
):
    try:
        from app.services.security import decode_token

        payload = decode_token(token)
        sid = payload.get("sid")
        if sid:
            session = await db.get(Session, sid)
            if session:
                session.revoked_at = utcnow()
        if body.all_devices and payload.get("sub"):
            await db.execute(
                delete(Session).where(Session.user_id == payload["sub"])  # type: ignore[arg-type]
            )
        await db.commit()
    except Exception:  # noqa: BLE001
        pass
    return success({"ok": True})