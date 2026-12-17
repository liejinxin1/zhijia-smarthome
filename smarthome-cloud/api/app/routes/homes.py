"""
家庭 CRUD；删除家庭需要 step-up 令牌。
"""

from __future__ import annotations

from fastapi import APIRouter, Depends
from pydantic import BaseModel
from sqlalchemy import delete, select
from sqlalchemy.ext.asyncio import AsyncSession

from app.database import get_db
from app.deps import get_current_user, require_step_up
from app.api_response import success
from app.errors import api_error
from app.models import Device, Home, HomeMember, User

router = APIRouter(tags=["homes"])


class CreateHomeIn(BaseModel):
    name: str


async def _ensure_member(db: AsyncSession, user_id: str, home_id: str) -> Home | None:
    home = await db.get(Home, home_id)
    if not home:
        return None
    r = await db.execute(
        select(HomeMember).where(HomeMember.home_id == home_id, HomeMember.user_id == user_id)
    )
    if not r.scalar_one_or_none():
        return None
    return home


@router.get("/v1/homes")
async def list_homes(ctx=Depends(get_current_user), db: AsyncSession = Depends(get_db)):
    user, _ = ctx
    r = await db.execute(
        select(Home, HomeMember.role)
        .join(HomeMember, HomeMember.home_id == Home.id)
        .where(HomeMember.user_id == user.id)
    )
    homes = []
    for home, role in r.all():
        homes.append(
            {
                "id": home.id,
                "name": home.name,
                "role": role,
                "created_at": home.created_at.isoformat(),
            }
        )
    return success({"homes": homes})


@router.post("/v1/homes", status_code=201)
async def create_home(
    body: CreateHomeIn,
    ctx=Depends(get_current_user),
    db: AsyncSession = Depends(get_db),
):
    user, _ = ctx
    home = Home(name=body.name.strip() or "我的家", owner_id=user.id)
    db.add(home)
    await db.flush()
    db.add(HomeMember(home_id=home.id, user_id=user.id, role="owner"))
    await db.commit()
    return success(
        {
            "id": home.id,
            "name": home.name,
            "role": "owner",
            "created_at": home.created_at.isoformat(),
        }
    )


@router.get("/v1/homes/{home_id}")
async def get_home(home_id: str, ctx=Depends(get_current_user), db: AsyncSession = Depends(get_db)):
    user, _ = ctx
    home = await _ensure_member(db, user.id, home_id)
    if not home:
        raise api_error("not_found", "家庭不存在", 404)
    r = await db.execute(select(HomeMember).where(HomeMember.home_id == home_id))
    return success(
        {
            "id": home.id,
            "name": home.name,
            "role": "owner",
            "created_at": home.created_at.isoformat(),
            "member_count": len(r.scalars().all()),
        }
    )


@router.delete("/v1/homes/{home_id}")
async def delete_home(
    home_id: str,
    user: User = Depends(require_step_up("step_up_delete_home")),
    db: AsyncSession = Depends(get_db),
):
    home = await _ensure_member(db, user.id, home_id)
    if not home:
        raise api_error("not_found", "家庭不存在", 404)
    await db.execute(delete(Device).where(Device.home_id == home_id))
    await db.execute(delete(HomeMember).where(HomeMember.home_id == home_id))
    await db.delete(home)
    await db.commit()
    return success({"ok": True})