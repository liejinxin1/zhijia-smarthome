#!/usr/bin/env python3
"""
命令行注册/启动替身（调用 _admin API，不必让 App 访问 /_lab）。

用法示例：
  python3 scripts/standin_cli.py register light --name 客厅灯
  python3 scripts/standin_cli.py start light-001
"""

from __future__ import annotations

import argparse
import json
import os
import sys
import urllib.request

HTTP = os.environ.get("CLOUD_HTTP", "http://127.0.0.1:18080")
ADMIN = os.environ.get("ADMIN_TOKEN", "dev-admin-change-me")


def call(method: str, path: str, body: dict | None = None) -> dict:
    url = f"{HTTP}{path}"
    data = json.dumps(body).encode() if body is not None else None
    req = urllib.request.Request(url, data=data, method=method)
    req.add_header("Content-Type", "application/json")
    req.add_header("X-Admin-Token", ADMIN)
    with urllib.request.urlopen(req) as resp:
        return json.load(resp)


def main() -> int:
    p = argparse.ArgumentParser(description="智家云替身 CLI")
    sub = p.add_subparsers(dest="cmd", required=True)

    reg = sub.add_parser("register")
    reg.add_argument("template")
    reg.add_argument("--name", default=None)
    reg.add_argument("--device-id", default=None)

    sub.add_parser("list")
    start = sub.add_parser("start")
    start.add_argument("device_id")
    stop = sub.add_parser("stop")
    stop.add_argument("device_id")

    args = p.parse_args()
    if args.cmd == "register":
        out = call("POST", "/_admin/standins/register", {
            "template": args.template,
            "name": args.name,
            "device_id": args.device_id,
        })
    elif args.cmd == "list":
        out = call("GET", "/_admin/standins")
    elif args.cmd == "start":
        out = call("POST", f"/_admin/standins/{args.device_id}/start")
    else:
        out = call("POST", f"/_admin/standins/{args.device_id}/stop")
    print(json.dumps(out, ensure_ascii=False, indent=2))
    return 0


if __name__ == "__main__":
    sys.exit(main())