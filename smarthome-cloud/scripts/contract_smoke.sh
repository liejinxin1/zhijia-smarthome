#!/usr/bin/env bash
# 设备侧 App 契约离线校验（替身 MQTT 载荷）；账号/会话不在此 PR 范围
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
cd "$ROOT"
exec python3 "$ROOT/scripts/test_app_contract.py"