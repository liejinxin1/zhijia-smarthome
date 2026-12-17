#!/bin/sh
# 启动前根据环境变量决定是否允许 App 匿名订阅（本地开发妥协，见 README）

set -e
DYN=/mosquitto/dynamic
mkdir -p "$DYN" /mosquitto/data

# 默认空的密码文件，防止 Mosquitto 因缺失文件启动失败
touch "$DYN/passwd"
if [ ! -s "$DYN/passwd" ]; then
  # 占位用户；真实设备用户由 API 用 mosquitto_passwd 追加
  mosquitto_passwd -c -b "$DYN/passwd" _init _init 2>/dev/null || true
fi

: > "$DYN/acl"

# 设备用户的 ACL 由 API 写入；这里只写 App 侧（匿名）规则
if [ "${MQTT_APP_ANONYMOUS:-false}" = "true" ]; then
  cat >>"$DYN/acl" <<'EOF'
# 本地开发：未改 MQTT 账号的 App 可读整个家，可下发 cmd（远程部署应关闭 MQTT_APP_ANONYMOUS）
topic read home/#
topic write home/+/device/+/cmd
EOF
  # 覆盖 allow_anonymous（与密码认证并存：设备仍要带账号）
  sed -i 's/^allow_anonymous false/allow_anonymous true/' /mosquitto/config/mosquitto.conf
fi

exec /usr/sbin/mosquitto -c /mosquitto/config/mosquitto.conf