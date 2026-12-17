"""
业务错误：抛出 HTTPException，detail 为统一响应体 { code, message, data }。
"""

from fastapi import HTTPException

from app.api_response import ERROR_CODES, error_body


def api_error(code: str, message: str, status: int = 400, details: dict | None = None) -> HTTPException:
    body = error_body(code_key=code, message=message, data=details)
    return HTTPException(status_code=status, detail=body)


def http_status_for_code_key(code_key: str) -> int:
    """根据业务码字符串推断 HTTP 状态（供校验错误等场景使用）。"""
    if code_key == "unauthorized":
        return 401
    if code_key in ("forbidden", "step_up_required", "step_up_invalid"):
        return 403
    if code_key == "not_found":
        return 404
    if code_key in ("conflict", "device_bound", "device_offline", "device_owned"):
        return 409
    if code_key == "rate_limited":
        return 429
    if code_key == "mqtt_provision_failed":
        return 503
    return 400