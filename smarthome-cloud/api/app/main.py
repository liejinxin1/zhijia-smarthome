"""
FastAPI 入口：挂载 /v1 路由、启动时建表、拉起 MQTT 桥接。

阅读顺序建议：config → models → routes → services。
"""

from __future__ import annotations

import logging

from fastapi import FastAPI, Request
from fastapi.exceptions import HTTPException, RequestValidationError
from fastapi.responses import JSONResponse

from app.api_response import error_body
from app.database import Base, engine
from app.routes import admin, auth, devices, health, homes
from app.services.mqtt_bridge import start_mqtt_bridge

logging.basicConfig(level=logging.INFO, format="%(asctime)s %(name)s %(message)s")

app = FastAPI(title="Zhijia Cloud", version="0.1.0")
app.include_router(health.router)
app.include_router(auth.router)
app.include_router(homes.router)
app.include_router(devices.router)
app.include_router(admin.router)


@app.exception_handler(HTTPException)
async def http_error_handler(_request: Request, exc: HTTPException):
    if isinstance(exc.detail, dict) and "code" in exc.detail and "message" in exc.detail:
        return JSONResponse(status_code=exc.status_code, content=exc.detail)
    if isinstance(exc.detail, dict) and "error" in exc.detail:
        err = exc.detail["error"]
        body = error_body(
            code_key=str(err.get("code", "internal")),
            message=str(err.get("message", "error")),
            data=err.get("details"),
        )
        return JSONResponse(status_code=exc.status_code, content=body)
    return JSONResponse(
        status_code=exc.status_code,
        content=error_body(code_key="internal", message=str(exc.detail)),
    )


@app.exception_handler(RequestValidationError)
async def validation_error_handler(_request: Request, exc: RequestValidationError):
    return JSONResponse(
        status_code=422,
        content=error_body(
            code_key="invalid_request",
            message="请求参数不合法",
            data=exc.errors(),
        ),
    )


@app.on_event("startup")
async def on_startup() -> None:
    # 开发阶段用 create_all；远程可换 Alembic 迁移
    import asyncio

    last_err: Exception | None = None
    for attempt in range(30):
        try:
            async with engine.begin() as conn:
                await conn.run_sync(Base.metadata.create_all)
            last_err = None
            break
        except Exception as exc:  # noqa: BLE001 Postgres 刚就绪时可能短暂连不上
            last_err = exc
            await asyncio.sleep(1)
    if last_err:
        raise last_err
    start_mqtt_bridge()
    logging.getLogger("zhijia").info("API 已启动，MQTT 桥接线程已创建")