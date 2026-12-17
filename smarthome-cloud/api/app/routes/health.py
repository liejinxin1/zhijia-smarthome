"""健康检查：App 调试页可用 curl 探活。"""

from fastapi import APIRouter

router = APIRouter(tags=["health"])


@router.get("/v1/health")
async def health():
    return {"status": "ok", "base": "/v1", "service": "zhijia-cloud"}