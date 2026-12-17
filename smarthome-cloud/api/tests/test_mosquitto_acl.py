"""Mosquitto 动态账号：宿主机 vs 容器内路径选择（不连真实 Docker）。"""

from __future__ import annotations

import unittest
from unittest import mock

from app.services import mosquitto_acl as macl


class MosquittoAclModeTest(unittest.TestCase):
    def tearDown(self) -> None:
        macl.settings.mosquitto_manage_mode = "auto"

    @mock.patch.object(macl, "reload_mosquitto")
    @mock.patch.object(macl, "append_device_acl")
    @mock.patch.object(macl, "_run_checked")
    @mock.patch.object(macl.shutil, "which", return_value="/usr/bin/docker")
    @mock.patch.object(macl, "_manage_via_local_files", return_value=False)
    def test_host_uses_docker_exec(
        self,
        _local: mock.MagicMock,
        _which: mock.MagicMock,
        run_checked: mock.MagicMock,
        _acl: mock.MagicMock,
        _reload: mock.MagicMock,
    ) -> None:
        macl.settings.mosquitto_container = "smarthome-cloud-mosquitto-1"
        macl.ensure_device_mqtt_user("dp-abc", "secret")
        passwd_calls = [
            c
            for c in run_checked.call_args_list
            if c[0][0][:3] == ["docker", "exec", "smarthome-cloud-mosquitto-1"]
            and "mosquitto_passwd" in c[0][0]
        ]
        self.assertEqual(len(passwd_calls), 1)
        cmd = passwd_calls[0][0][0]
        self.assertEqual(cmd[3], "mosquitto_passwd")

    @mock.patch.object(macl, "reload_mosquitto")
    @mock.patch.object(macl, "append_device_acl")
    @mock.patch.object(macl, "_run_checked")
    @mock.patch.object(macl, "_manage_via_local_files", return_value=True)
    @mock.patch.object(macl, "_local_dynamic_dir")
    def test_container_uses_local_passwd(
        self,
        local_dir: mock.MagicMock,
        _local: mock.MagicMock,
        run_checked: mock.MagicMock,
        _acl: mock.MagicMock,
        _reload: mock.MagicMock,
    ) -> None:
        passwd = mock.MagicMock()
        passwd.exists.return_value = True
        local_dir.return_value = mock.MagicMock()
        local_dir.return_value.__truediv__ = mock.MagicMock(return_value=passwd)
        macl.ensure_device_mqtt_user("dp-abc", "secret")
        run_checked.assert_called()
        self.assertEqual(run_checked.call_args[0][0][0], "mosquitto_passwd")


class ReloadMosquittoTest(unittest.TestCase):
    @mock.patch.object(macl.shutil, "which", return_value=None)
    def test_reload_raises_without_docker(self, _which: mock.MagicMock) -> None:
        with self.assertRaises(macl.MosquittoProvisionError):
            macl.reload_mosquitto()

    @mock.patch.object(macl, "_run_checked", side_effect=macl.MosquittoProvisionError("MQTT 账号写入失败"))
    @mock.patch.object(macl.shutil, "which", return_value="/usr/bin/docker")
    def test_reload_propagates_hup_failure(
        self, _which: mock.MagicMock, run_checked: mock.MagicMock
    ) -> None:
        macl.settings.mosquitto_container = "smarthome-cloud-mosquitto-1"
        with self.assertRaises(macl.MosquittoProvisionError):
            macl.reload_mosquitto()
        run_checked.assert_called_once_with(
            ["docker", "kill", "-s", "HUP", "smarthome-cloud-mosquitto-1"]
        )


class AclStripTest(unittest.TestCase):
    def test_strip_acl_user_block(self) -> None:
        raw = """
user dp-aaa
topic read home/+/device/dp-aaa/cmd
topic write home/+/device/dp-aaa/state

user dp-bbb
topic read home/+/device/dp-bbb/cmd
"""
        out = macl._strip_acl_user_block(raw, "dp-aaa")
        self.assertNotIn("dp-aaa", out)
        self.assertIn("dp-bbb", out)


if __name__ == "__main__":
    unittest.main()