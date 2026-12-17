#!/usr/bin/env python3
"""离线校验 App 契约：替身 set_property、无需启动 Docker。"""
from __future__ import annotations

import os
import sys

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), ".."))
sys.path.insert(0, os.path.join(ROOT, "standin"))

# 在导入 main 前钉死设备类型，避免共享全局 state 串台
os.environ.setdefault("DEVICE_ID", "curtain-test")
os.environ.setdefault("DEVICE_TYPE", "curtain")


def test_curtain_set_property():
    import standin.main as m

    m.DEVICE_TYPE = "curtain"
    m.state = m.base_state()
    m.mutate_state_for_command(
        {"action": "set_property", "property": "position", "value": 40, "position": 40}
    )
    assert m.state["position"] == 40, m.state


def test_curtain_open_action():
    import standin.main as m

    m.DEVICE_TYPE = "curtain"
    m.state = m.base_state()
    m.mutate_state_for_command({"action": "open"})
    assert m.state["position"] == 100


def test_light_set_property_brightness():
    import standin.main as m

    m.DEVICE_TYPE = "light"
    m.state = m.base_state()
    m.mutate_state_for_command(
        {"action": "set_property", "property": "color_temp", "value": 3000, "color_temp": 3000}
    )
    assert m.state["color_temp"] == 3000


def main() -> int:
    tests = [
        test_curtain_set_property,
        test_curtain_open_action,
        test_light_set_property_brightness,
    ]
    for t in tests:
        t()
    print("PASS test_app_contract")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())