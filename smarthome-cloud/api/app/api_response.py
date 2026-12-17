"""
统一 HTTP JSON 响应体（与 Java 仓、App 约定一致）。

成功：{ "code": 0, "message": "success", "data": <业务载荷|null> }
失败：{ "code": <非0整数>, "message": "<说明>", "data": <可选细节|null> }

健康检查 GET /v1/health、管理接口 /_admin/* 不在此包装范围内。
"""

from __future__ import annotations

from typing import Any

# 字符串业务码 -> 整数（与 Java BizErrorCode 一致，见 docs/API_RESPONSE.md）
ERROR_CODES: dict[str, int] = {
    "invalid_request": 40001,
    "unauthorized": 40101,
    "forbidden": 40301,
    "step_up_required": 40302,
    "step_up_invalid": 40303,
    "not_found": 40401,
    "device_not_discoverable": 40402,
    "conflict": 40901,
    "device_offline": 40902,
    "device_bound": 40903,
    "device_owned": 40904,
    "rate_limited": 42901,
    "internal": 50001,
    "mqtt_provision_failed": 50301,
}


def success(data: Any = None, message: str = "success") -> dict[str, Any]:
    return {"code": 0, "message": message, "data": data}


def error_body(
    *,
    code_key: str,
    message: str,
    data: Any = None,
    numeric_code: int | None = None,
) -> dict[str, Any]:
    # 未知字符串码与 Java fromLegacy default 一致 -> 50001 internal
    code = numeric_code if numeric_code is not None else ERROR_CODES.get(code_key, 50001)
    return {"code": code, "message": message, "data": data}