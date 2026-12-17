"""
FastAPI 依赖：解析 Bearer、校验会话是否被踢。
"""

from __future__ import annotations

from fastapi import Depends, Header
from sqlalchemy import select
from sqlalchemy.ext.asyncio import AsyncSession

from app.database import get_db
from app.errors import api_error
from app.models import Session, User
from app.services.security import decode_token, utcnow


async def get_bearer_token(authorization: str | None = Header(default=None)) -> str:
    if not authorization or not authorization.lower().startswith("bearer "):
        raise api_error("unauthorized", "需要登录", 401)
    return authorization.split(" ", 1)[1].strip()


async def get_current_user(
    token: str = Depends(get_bearer_token),
    db: AsyncSession = Depends(get_db),
) -> tuple[User, Session]:
    try:
        payload = decode_token(token)
    except Exception:  # noqa: BLE001
        raise api_error("unauthorized", "令牌无效或已过期", 401)

    session_id = payload.get("sid")
    user_id = payload.get("sub")
    if not session_id or not user_id:
        raise api_error("unauthorized", "令牌无效", 401)

    session = await db.get(Session, session_id)
    if not session or session.user_id != user_id:
        raise api_error("unauthorized", "会话不存在", 401)
    if session.revoked_at is not None:
        # 被踢会话必须 401 + code=unauthorized，App 会清 token 回欢迎页
        raise api_error("unauthorized", "会话已失效", 401)

    user = await db.get(User, user_id)
    if not user:
        raise api_error("unauthorized", "用户不存在", 401)

    session.last_seen_at = utcnow()
    await db.commit()
    return user, session


def require_step_up(purpose: str):
    async def _inner(
        x_step_up_token: str | None = Header(default=None, alias="X-Step-Up-Token"),
        user_session: tuple[User, Session] = Depends(get_current_user),
    ) -> User:
        user, _ = user_session
        if not x_step_up_token:
            raise api_error("step_up_required", "需要二次验证", 403)
        try:
            payload = decode_token(x_step_up_token)
        except Exception:  # noqa: BLE001
            raise api_error("step_up_invalid", "二次验证无效", 403)
        if payload.get("typ") != "step_up" or payload.get("purpose") != purpose:
            raise api_error("step_up_invalid", "二次验证用途不匹配", 403)
        if payload.get("sub") != user.id:
            raise api_error("step_up_invalid", "二次验证用户不匹配", 403)
        return user

    return _inner