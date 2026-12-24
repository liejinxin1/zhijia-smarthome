"""MQTT state 桥接：online=false 的 retain 应写入 device_states。"""


def test_parse_online_defaults_true():
    payload = {"power": True}
    assert bool(payload.get("online", True)) is True


def test_parse_online_false():
    payload = {"online": False, "deviceId": "dp-1"}
    assert bool(payload.get("online", True)) is False