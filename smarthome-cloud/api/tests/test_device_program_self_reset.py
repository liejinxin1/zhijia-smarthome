"""设备程序 MQTT 自助解绑事件常量与识别逻辑（单元级）。"""

from app.services.device_unbind import (
    DEVICE_PROGRAM_SELF_RESET_EVENT,
    is_device_program_id,
)


def test_self_reset_event_wire():
    assert DEVICE_PROGRAM_SELF_RESET_EVENT == "device_program_self_reset"


def test_is_device_program_id():
    assert is_device_program_id("dp-abc123")
    assert not is_device_program_id("light-001")