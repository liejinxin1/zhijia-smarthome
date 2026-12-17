"""
把设备/替身的 MQTT 账号写入 Mosquitto 动态 passwd/ACL 目录。

两种写入方式（由 MOSQUITTO_MANAGE_MODE 控制，默认 auto）：
- local：在本机进程里调用 mosquitto_passwd，直接写 MOSQUITTO_DYNAMIC_DIR（api 容器挂卷时走这条）。
- docker：docker exec 进 MOSQUITTO_CONTAINER，在容器内写 /mosquitto/dynamic（Windows/macOS 宿主机跑 API 时走这条）。

reload 一律对 MOSQUITTO_CONTAINER 发 docker kill -HUP，与 compose 注入的容器名一致。
"""

from __future__ import annotations

import logging
import shutil
import subprocess
from pathlib import Path

from app.config import settings

logger = logging.getLogger("zhijia.mosquitto")

# 容器内路径（与 mosquitto 镜像 entrypoint 一致）
_CONTAINER_DYNAMIC_DEFAULT = "/mosquitto/dynamic"


class MosquittoProvisionError(RuntimeError):
    """MQTT 账号/ACL 写入失败；调用方应中止 allocate，不要把凭据下发给设备。"""


def _dynamic_dir_path() -> str:
    return settings.mosquitto_dynamic_dir or _CONTAINER_DYNAMIC_DEFAULT


def _container_name() -> str:
    return settings.mosquitto_container


def _manage_via_local_files() -> bool:
    """是否在 API 进程内直接写动态目录文件。"""
    mode = (settings.mosquitto_manage_mode or "auto").strip().lower()
    if mode == "local":
        return True
    if mode == "docker":
        return False
    # auto：api 容器内有 mosquitto_passwd 且挂了 dynamic 卷
    if not shutil.which("mosquitto_passwd"):
        return False
    if Path("/.dockerenv").exists():
        return True
    # 宿主机跑 API 时，本机 /mosquitto/dynamic 往往不等于 compose 卷，必须用 docker exec
    return False


def _run_checked(cmd: list[str], *, input_data: bytes | None = None) -> None:
    """执行命令；失败时只记退出码，不把 stdout/stderr 打进日志（可能含密码）。"""
    try:
        subprocess.run(cmd, check=True, capture_output=True, input=input_data)
    except subprocess.CalledProcessError as e:
        logger.error("MQTT 动态配置命令失败，exit=%s", e.returncode)
        raise MosquittoProvisionError("MQTT 账号写入失败") from e
    except FileNotFoundError as e:
        logger.error("MQTT 动态配置缺少可执行文件: %s", e.filename)
        raise MosquittoProvisionError("MQTT 账号写入失败") from e


def _local_dynamic_dir() -> Path:
    p = Path(_dynamic_dir_path())
    p.mkdir(parents=True, exist_ok=True)
    return p


def _ensure_passwd_file_local(passwd: Path) -> None:
    if not passwd.exists():
        passwd.touch()


def _ensure_passwd_file_in_container(container: str, passwd: str) -> None:
    _run_checked(
        [
            "docker",
            "exec",
            container,
            "sh",
            "-c",
            f"test -f {passwd} || touch {passwd}",
        ]
    )


def ensure_device_mqtt_user(device_id: str, password: str) -> None:
    """追加设备用户密码（username = device_id）；失败抛 MosquittoProvisionError。"""
    dyn = _dynamic_dir_path()
    passwd = f"{dyn}/passwd"

    if _manage_via_local_files():
        passwd_path = _local_dynamic_dir() / "passwd"
        _ensure_passwd_file_local(passwd_path)
        _run_checked(
            ["mosquitto_passwd", "-b", str(passwd_path), device_id, password],
        )
        append_device_acl(device_id)
        reload_mosquitto()
        return

    if not shutil.which("docker"):
        logger.error("宿主机模式需要 docker CLI，但未找到 docker 命令")
        raise MosquittoProvisionError("MQTT 账号写入失败")

    container = _container_name()
    _ensure_passwd_file_in_container(container, passwd)
    _run_checked(
        [
            "docker",
            "exec",
            container,
            "mosquitto_passwd",
            "-b",
            passwd,
            device_id,
            password,
        ]
    )
    append_device_acl(device_id)
    reload_mosquitto()


def reload_mosquitto() -> None:
    """让 broker 重新读取 passwd/acl（修改 dynamic 后必须做）；失败抛 MosquittoProvisionError。"""
    if not shutil.which("docker"):
        logger.error("无法向 Mosquitto 发送 SIGHUP：本机未找到 docker 命令")
        raise MosquittoProvisionError("MQTT 账号写入失败")
    name = _container_name()
    _run_checked(["docker", "kill", "-s", "HUP", name])


def append_device_acl(device_id: str) -> None:
    """每台设备只能读写自己的 cmd/state/event，并监听 lifecycle。"""
    block = f"""
user {device_id}
topic read home/+/device/{device_id}/cmd
topic read home/+/lifecycle
topic write home/+/device/{device_id}/state
topic write home/+/device/{device_id}/event
"""
    marker = f"user {device_id}"

    if _manage_via_local_files():
        acl = _local_dynamic_dir() / "acl"
        current = acl.read_text(encoding="utf-8") if acl.exists() else ""
        if marker not in current:
            with acl.open("a", encoding="utf-8") as f:
                f.write(block)
            logger.info("已写入 MQTT ACL: %s", device_id)
        return

    container = _container_name()
    dyn = _dynamic_dir_path()
    acl = f"{dyn}/acl"
    probe = subprocess.run(
        ["docker", "exec", container, "cat", acl],
        capture_output=True,
    )
    current = probe.stdout.decode("utf-8", errors="replace") if probe.returncode == 0 else ""
    if marker in current:
        return
    _run_checked(
        ["docker", "exec", "-i", container, "sh", "-c", f"cat >> {acl}"],
        input_data=block.encode("utf-8"),
    )
    logger.info("已写入 MQTT ACL: %s", device_id)


def _strip_acl_user_block(current: str, device_id: str) -> str:
    """从 acl 文件内容中去掉指定 user 段落（幂等）。"""
    marker = f"user {device_id}"
    if marker not in current:
        return current
    lines = current.splitlines(keepends=True)
    out: list[str] = []
    skip = False
    for line in lines:
        stripped = line.strip()
        if stripped == marker:
            skip = True
            continue
        if skip:
            if stripped.startswith("user ") and stripped != marker:
                skip = False
                out.append(line)
            elif stripped.startswith("topic "):
                continue
            elif stripped == "":
                continue
            else:
                skip = False
                out.append(line)
            continue
        out.append(line)
    return "".join(out)


def _write_acl_content_local(content: str) -> None:
    acl = _local_dynamic_dir() / "acl"
    acl.write_text(content, encoding="utf-8")


def _write_acl_content_in_container(container: str, content: str) -> None:
    dyn = _dynamic_dir_path()
    acl = f"{dyn}/acl"
    _run_checked(
        ["docker", "exec", "-i", container, "sh", "-c", f"cat > {acl}"],
        input_data=content.encode("utf-8"),
    )


def _read_acl_content_local() -> str:
    acl = _local_dynamic_dir() / "acl"
    return acl.read_text(encoding="utf-8") if acl.exists() else ""


def _read_acl_content_in_container(container: str) -> str:
    dyn = _dynamic_dir_path()
    acl = f"{dyn}/acl"
    probe = subprocess.run(
        ["docker", "exec", container, "cat", acl],
        capture_output=True,
    )
    return probe.stdout.decode("utf-8", errors="replace") if probe.returncode == 0 else ""


def _delete_passwd_user_local(device_id: str) -> bool:
    passwd_path = _local_dynamic_dir() / "passwd"
    if not passwd_path.exists():
        return False
    try:
        subprocess.run(
            ["mosquitto_passwd", "-D", str(passwd_path), device_id],
            check=True,
            capture_output=True,
        )
        return True
    except subprocess.CalledProcessError:
        return False


def _delete_passwd_user_in_container(container: str, device_id: str) -> bool:
    dyn = _dynamic_dir_path()
    passwd = f"{dyn}/passwd"
    try:
        subprocess.run(
            ["docker", "exec", container, "mosquitto_passwd", "-D", passwd, device_id],
            check=True,
            capture_output=True,
        )
        return True
    except subprocess.CalledProcessError:
        return False


def revoke_device_mqtt_user(device_id: str) -> None:
    """解绑设备程序时删除 Broker 账号与 ACL；失败抛 MosquittoProvisionError。"""
    changed = False

    if _manage_via_local_files():
        if _delete_passwd_user_local(device_id):
            changed = True
        current = _read_acl_content_local()
        new_acl = _strip_acl_user_block(current, device_id)
        if new_acl != current:
            _write_acl_content_local(new_acl)
            changed = True
            logger.info("已删除 MQTT ACL: %s", device_id)
    else:
        if not shutil.which("docker"):
            logger.error("撤销 MQTT 账号需要 docker CLI")
            raise MosquittoProvisionError("MQTT 账号撤销失败")
        container = _container_name()
        if _delete_passwd_user_in_container(container, device_id):
            changed = True
        current = _read_acl_content_in_container(container)
        new_acl = _strip_acl_user_block(current, device_id)
        if new_acl != current:
            _write_acl_content_in_container(container, new_acl)
            changed = True
            logger.info("已删除 MQTT ACL: %s", device_id)

    if changed:
        reload_mosquitto()