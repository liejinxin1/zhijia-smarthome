"""
用 Docker 拉起/停止替身进程——每台设备一个容器，走真实 MQTT 协议。
"""

from __future__ import annotations

import logging
import secrets
import subprocess

from app.config import settings

logger = logging.getLogger("zhijia.standin")


def _docker(args: list[str]) -> subprocess.CompletedProcess:
    return subprocess.run(["docker", *args], capture_output=True, text=True)


def start_standin_container(
    device_id: str,
    device_type: str,
    mqtt_user: str,
    mqtt_password: str,
    name: str,
) -> tuple[str | None, str | None]:
    container_name = f"standin-{device_id}"
    # 先停掉同名容器（若有）
    _docker(["rm", "-f", container_name])

    # 使用 host 网络 + 宿主机映射端口，避免替身容器无法访问 broker 桥接地址
    mqtt_port = settings.host_mqtt_port
    env = [
        "-e",
        f"DEVICE_ID={device_id}",
        "-e",
        f"DEVICE_TYPE={device_type}",
        "-e",
        f"DEVICE_NAME={name}",
        "-e",
        "MQTT_HOST=127.0.0.1",
        "-e",
        f"MQTT_PORT={mqtt_port}",
        "-e",
        f"MQTT_USERNAME={mqtt_user}",
        "-e",
        f"MQTT_PASSWORD={mqtt_password}",
    ]
    cmd = [
        "run",
        "-d",
        "--name",
        container_name,
        "--network",
        "host",
        "--restart",
        "unless-stopped",
        *env,
        settings.standin_image,
    ]
    r = _docker(cmd)
    if r.returncode != 0:
        logger.error("docker run 失败: %s", r.stderr)
        return None, r.stderr
    cid = r.stdout.strip()[:12]
    return cid, None


def stop_standin_container(device_id: str) -> None:
    _docker(["rm", "-f", f"standin-{device_id}"])


def new_mqtt_password() -> str:
    return secrets.token_urlsafe(24)