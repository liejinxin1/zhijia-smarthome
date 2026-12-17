# Phase-1 验证报告

执行环境：本地 Docker Compose（`COMPOSE_PROJECT_NAME=smarthome-cloud`）。

## 启动命令

```bash
cp .env.example .env
docker build -t smarthome-standin:local ./standin
sudo dockerd &   # 若守护进程未运行
sudo -E docker compose up --build -d
```

默认端口：HTTP **18080**、MQTT **1884**、Postgres **15432**、Mailpit UI **18125** / SMTP **18025**。

## OTP 读取方式（实测）

- `docker compose logs api | grep '\\[OTP\\]'`，从 `code=` 后读取 6 位数字（示例：`909320`）。
- 邮箱通道可同时查 Mailpit：http://127.0.0.1:18125

## 替身启动

```bash
export ADMIN_TOKEN=dev-admin-change-me
python3 scripts/standin_cli.py register light --name 客厅灯
python3 scripts/standin_cli.py start light-005
```

## App 指向

- HTTP：`http://<host>:18080/v1/`
- MQTT：`<host>` 端口 `1884`，调试设置里填写；`MQTT_APP_ANONYMOUS=true` 时 App 可无账号订阅 `home/{homeId}/#`。

## 烟雾测试结果

脚本：`./scripts/smoke_test.sh`（2026-11-19 本机执行 **PASS**）

| 步骤 | 结果 |
|------|------|
| `/v1/health` | 200 OK |
| OTP send → 日志取码 → verify | 新用户 + access_token |
| POST `/v1/homes` | 创建家庭 |
| `/_admin/standins/register` + `start` | 替身 `light-005` running |
| `devices:discoverable` | 列表含未绑定替身 |
| commissioning → `devices:commissioned` | `adapter=lab`，设备入库 |
| MQTT `cmd` on → `state` retain | `on: true` |

摘录 state 载荷：

```json
{"on": true, "brightness": 70, "color_temp": 4000, "online": true, "deviceId": "light-005", ...}
```

## 残余差距

- **App MQTT 认证**：仍依赖 `MQTT_APP_ANONYMOUS` 本地开关；远程应关闭并等 App 传 MQTT 凭据。
- **Docker 桥接**：个别环境容器间 TCP 不通，Compose 已用 `host.docker.internal` + 宿主机端口访问 DB/MQTT；替身容器使用 `--network host` 连 `127.0.0.1:1884`。
- **二次验证 OTP**：step-up 流程可与 Bearer 会话做更强绑定（Phase-2）。