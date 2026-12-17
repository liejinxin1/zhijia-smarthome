"""
令牌与 OTP 安全工具：只存哈希，绝不回传明文 OTP。
"""

from __future__ import annotations

import hashlib
import logging
import secrets
import string
from datetime import datetime, timedelta, timezone

import jwt
from passlib.context import CryptContext

from app.config import settings

logger = logging.getLogger("zhijia.security")
pwd_ctx = CryptContext(schemes=["bcrypt"], deprecated="auto")


def utcnow() -> datetime:
    return datetime.now(timezone.utc)


def hash_otp(code: str) -> str:
    """OTP 只存 bcrypt 哈希——数据库泄露也不会直接暴露验证码。"""
    return pwd_ctx.hash(code)


def verify_otp(code: str, code_hash: str) -> bool:
    return pwd_ctx.verify(code, code_hash)


def generate_otp_code() -> str:
    """
    生成 OTP 明文（仅 send 流程使用，入库前会 hash）。

    默认本机联调可走固定码（config.otp_dev_fixed_code_enabled）；
    关闭该开关后此处恢复真随机数字。
    """
    if settings.otp_dev_fixed_code_enabled:
        code = settings.otp_dev_fixed_code
        # 长度不对时仍返回配置值，但打日志提醒，避免 silently 通过 verify 却和文档不一致
        if len(code) != settings.otp_length or not code.isdigit():
            logger.warning(
                "[OTP] 固定联调码格式异常（期望 %d 位数字），当前=%r；请在 .env 调整 OTP_DEV_FIXED_CODE",
                settings.otp_length,
                code,
            )
        return code
    digits = string.digits
    return "".join(secrets.choice(digits) for _ in range(settings.otp_length))


def hash_refresh(token: str) -> str:
    return hashlib.sha256(token.encode()).hexdigest()


def mask_destination(channel: str, destination: str) -> str:
    if channel == "email" and "@" in destination:
        local, domain = destination.split("@", 1)
        show = local[:2] if len(local) > 2 else local[:1]
        return f"{show}***@{domain}"
    if len(destination) >= 7:
        return destination[:3] + "****" + destination[-4:]
    return "***"


def create_access_token(user_id: str, session_id: str) -> tuple[str, str, int]:
    jti = secrets.token_hex(16)
    exp = utcnow() + timedelta(seconds=settings.access_token_ttl_seconds)
    payload = {"sub": user_id, "sid": session_id, "jti": jti, "exp": exp}
    token = jwt.encode(payload, settings.jwt_secret, algorithm="HS256")
    return token, jti, settings.access_token_ttl_seconds


def create_step_up_token(user_id: str, purpose: str) -> tuple[str, int]:
    exp = utcnow() + timedelta(seconds=settings.step_up_ttl_seconds)
    payload = {"sub": user_id, "purpose": purpose, "typ": "step_up", "exp": exp}
    token = jwt.encode(payload, settings.jwt_secret, algorithm="HS256")
    return token, settings.step_up_ttl_seconds


def decode_token(token: str) -> dict:
    return jwt.decode(token, settings.jwt_secret, algorithms=["HS256"])


def new_refresh_token() -> str:
    return secrets.token_urlsafe(32)


async def deliver_otp(channel: str, destination: str, code: str) -> None:
    """
    开发环境：写日志 + 可选发 Mailpit。
    为什么不在 HTTP 里返回 code：防止中间人/日志滥用。
    """
    fixed_hint = " 固定联调码已开启" if settings.otp_dev_fixed_code_enabled else ""
    logger.info(
        "[OTP] channel=%s destination=%s code=%s (仅开发可见，勿用于生产)%s",
        channel,
        destination,
        code,
        fixed_hint,
    )
    if channel != "email":
        return
    try:
        import aiosmtplib
        from email.message import EmailMessage

        msg = EmailMessage()
        msg["From"] = "zhijia-cloud@localhost"
        msg["To"] = destination
        msg["Subject"] = "智家云验证码"
        msg.set_content(f"您的验证码是：{code}（{settings.otp_ttl_seconds // 60} 分钟内有效）")
        await aiosmtplib.send(
            msg,
            hostname=settings.smtp_host,
            port=settings.smtp_port,
        )
    except Exception as exc:  # noqa: BLE001 开发 SMTP 失败不阻断，日志已有码
        logger.warning("SMTP 发送失败，请从上方日志读取 OTP: %s", exc)