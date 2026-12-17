# smarthome-cloud（智家云 Phase-1）

面向 `smarthome-android` 的真实云端草稿：HTTP `/v1` + PostgreSQL + Eclipse Mosquitto（认证/ACL）+ 按设备独立的 MQTT 替身进程。**不是** smarthome-lab 里的 HTTP 假数据；OTP 不入库明文（默认本机可开固定联调码，见下节）。

技术栈：**Python 3.12 + FastAPI**（API）、**PostgreSQL 16**、**Mosquitto 2**、**Mailpit**（本地邮件）、替身容器 **Python + paho-mqtt**。

本仓库为 Origin 私有项目 **smarthome-cloud**。

## Git 提交身份

请使用项目身份，勿用个人姓名/邮箱（详见 [CONTRIBUTING.md](./CONTRIBUTING.md)）：

```bash
git config user.name "Zhijia"
git config user.email "zhijia@users.noreply.cursor.com"
```

## 默认端口（可用 `.env` 覆盖）

| 服务 | 环境变量 | 默认宿主机端口 |
|------|-----------|----------------|
| HTTP API | `HTTP_PORT` | **18080**（刻意避开 lab 的 8080） |
| MQTT | `MQTT_PORT` | **1884** |
| PostgreSQL | `POSTGRES_PORT` | **15432** |
| Mailpit SMTP / UI | `MAILPIT_SMTP_PORT` / `MAILPIT_UI_PORT` | **18025** / **18125** |

复制配置：`cp .env.example .env`

远程或生产部署前，必须把 `.env.example` 里的默认 JWT、Admin、数据库口令改成你自己的强随机值，并设置 **`OTP_DEV_FIXED_CODE_ENABLED=false`**；这些默认值仅供本机开发。

## 启动

```bash
cp .env.example .env   # 含 COMPOSE_PROJECT_NAME=smarthome-cloud
docker build -t smarthome-standin:local ./standin
sudo -E docker compose up --build -d   # Linux 下若 API 要拉替身，需挂载 docker.sock
curl -s http://127.0.0.1:18080/v1/health
```

说明：若你机器上 **容器之间无法直接 TCP**（少见），本仓库的 `docker-compose.yml` 已让 API 经 `host.docker.internal` 访问映射到宿主机的 Postgres/MQTT 端口；替身容器用 host 网络连 `127.0.0.1:${MQTT_PORT}`。详见 [REPORT.md](./REPORT.md)。

### 宿主机跑 API + Docker 只起基础设施（Windows / macOS 常见）

可以只 `docker compose up` **postgres、mosquitto、mailpit**，在宿主机用 IDE 跑 `api/`（HTTP 指向 `18080` 映射或本地 uvicorn）。此时 **不必**在 Windows 安装 Mosquitto：allocate / 注册替身时，API 会用 **docker exec** 在 mosquitto 容器里执行 `mosquitto_passwd`，并把 ACL 写入容器内 `/mosquitto/dynamic`。

| 环境变量 | 含义 | 本仓 compose 默认 |
|----------|------|-------------------|
| `MOSQUITTO_CONTAINER` | `docker exec` / HUP 重载目标容器名 | `smarthome-cloud-mosquitto-1`（`COMPOSE_PROJECT_NAME=smarthome-cloud`） |
| `MOSQUITTO_MANAGE_MODE` | `auto` / `local` / `docker` | `auto`：api 容器内走 local，宿主机走 docker |
| `MOSQUITTO_DYNAMIC_DIR` | 容器内动态 passwd/ACL 路径 | `/mosquitto/dynamic` |

若 MQTT 账号写入失败，`device-program:allocate` 返回 **503**（`error.code=mqtt_provision_failed`），**不会**把无法登录的 MQTT 密码下发给设备。请确认 Docker 已启动、mosquitto 容器健康、容器名与 `MOSQUITTO_CONTAINER` 一致（`docker ps --format '{{.Names}}'`）。

## 登录验证码（OTP）

验证码**不会**出现在 HTTP 响应里。HTTP 字段与流程不变：先 `POST /v1/auth/otp/send`，再 `POST /v1/auth/otp/verify` 带上 `challenge_id` 与 6 位 `code`。

### 本机临时固定码（默认开启）

**仅适合本机 docker compose 联调**；上线或任何共享环境请关闭，恢复随机验证码。

| 环境变量 | 含义 | 本机默认 |
|----------|------|----------|
| `OTP_DEV_FIXED_CODE_ENABLED` | `true` 时每次发送都用固定码 | `true` |
| `OTP_DEV_FIXED_CODE` | 固定码内容（须 6 位数字） | `123456` |

- **打开（本机默认）**：复制 `.env.example` 后无需改即可在 App 里填 **123456**；日志 `[OTP]` 行仍会打印同一码，并带「固定联调码已开启」提示。
- **关掉（正式环境应如此）**：在项目根 `.env` 写 `OTP_DEV_FIXED_CODE_ENABLED=false`，然后 **重启 API**（`docker compose up -d --build api` 或整栈 `up -d`）。之后须从下面途径取随机码，填错会提示「验证码错误」。

关闭固定码后，读取途径：

1. **API 容器日志**：`docker compose logs -f api`，搜索 `[OTP]` 行内的 `code=`
2. **邮箱通道**：Mailpit Web `http://127.0.0.1:18125`

## 注册并启动替身（仓外设备模拟）

```bash
# 管理 API（非 App 接口）
export ADMIN_TOKEN=dev-admin-change-me   # 与 .env 一致

python3 scripts/standin_cli.py register light --name 客厅灯
python3 scripts/standin_cli.py start light-001
python3 scripts/standin_cli.py list
```

或用 curl：

```bash
curl -X POST http://127.0.0.1:18080/_admin/standins/register \
  -H "X-Admin-Token: $ADMIN_TOKEN" -H 'Content-Type: application/json' \
  -d '{"template":"light","name":"客厅灯"}'
curl -X POST http://127.0.0.1:18080/_admin/standins/light-001/start \
  -H "X-Admin-Token: $ADMIN_TOKEN"
```

模板：`lock` `light` `sensor`（温湿度） `ac` `curtain` `plug`（插座） `motion`（人体）。

## Android App 指向

- **HTTP baseUrl**：`http://<电脑IP>:18080/v1/`（模拟器可用 `http://10.0.2.2:18080/v1/`）
- **MQTT**：调试设置里主机 `<IP>`，端口 **1884**（与 `MQTT_PORT` 一致）

### App MQTT 认证缺口（重要）

当前 App **未设置** MQTT 用户名/密码。默认 `MQTT_APP_ANONYMOUS=true` 时，broker 允许匿名客户端订阅 `home/{homeId}/#` 并发布 `.../cmd`，**仅用于本地联调**；替身设备仍使用每设备 MQTT 账号 + ACL。远程部署请在 `.env` 设 `MQTT_APP_ANONYMOUS=false` 并在 App 支持 MQTT 凭据后再开放。

配网：`adapter=lab`，`client_device_temp_id` **必须等于**已注册替身 id（如 `light-001`）。

## curl 烟雾路径（简版）

```bash
# 1. 发 OTP
curl -X POST http://127.0.0.1:18080/v1/auth/otp/send \
  -H 'Content-Type: application/json' \
  -d '{"channel":"sms","destination":"13900001111","purpose":"login"}'
# 2. 验证码：本机默认固定 123456；若 OTP_DEV_FIXED_CODE_ENABLED=false 则从 logs 取 6 位 code。再 verify 得 access_token
# 3. POST /v1/homes 创建家庭
# 4. _admin 注册并 start 替身 → GET .../devices:discoverable
# 5. commissioning session → devices:commissioned
# 6. mosquitto_pub .../cmd {"action":"on"} → sub .../state 见 on:true
```

完整脚本：`./scripts/smoke_test.sh`（见 [REPORT.md](./REPORT.md) 运行记录）。

## 数据库迁移（设备程序 `dp-*` 会话）

从旧库升级时，若 `commissioning_sessions` 缺少 `pending_device_temp_id`，**allocate / 取消配网** 会 SQL 报错（服务仍可启动）。请任选其一：

```sql
ALTER TABLE commissioning_sessions ADD COLUMN pending_device_temp_id VARCHAR(128);
```

或在开发环境 **重建库**（`docker compose down -v` 后重新 `up`）。Java 版见兄弟仓 `smarthome-cloud-java`（JPA `ddl-auto: update` 可自动加列）。

MQTT 桥接已订阅 `home/+/device/+/state` 与 `.../event`（事件以日志记录；控制端 App 直连 Broker 收 event）。

## HTTP 统一响应（`/v1/*` 产品接口）

除下列**例外**外，成功与失败均使用同一 JSON 外形（与 Java 仓、App 对齐）：

```json
{ "code": 0, "message": "success", "data": { } }
```

| 字段 | 含义 |
|------|------|
| `code` | 整数；`0` 成功，非 `0` 为业务错误码 |
| `message` | 给人看的说明 |
| `data` | 业务数据；无数据时为 `null`。列表、设备对象等**原字段整体放入 `data`**，含义不变 |

**例外（不包装）**

- `GET /v1/health`：仍为 `{"status":"ok",...}`，便于探活
- `/_admin/*`：管理 API，保持原 JSON

完整规范与错误码表见 [docs/API_RESPONSE.md](./docs/API_RESPONSE.md)（与 Java 仓 `BizErrorCode` 一致）。`POST /v1/auth/logout` 成功时返回 `code=0`，`data` 为 `{"ok":true}`。

## 解绑（DELETE `/v1/homes/{homeId}/devices/{deviceId}`）

需要 step-up 令牌。成功后：

- 删除 `devices` 记录、`device_states` 快照、该设备未使用的 `transfer_tokens`
- **设备程序 `dp-*`**：删除 `standin_devices` 行，并在 Mosquitto 容器/动态卷中 **`mosquitto_passwd -D` 与 ACL 清理**，再 SIGHUP；失败返回 **503** `mqtt_provision_failed`，不下发新凭据
- **lab 替身**（非 `dp-*`）：仅清空 `bound_home_id`，保留替身与 MQTT 账号供再次配网
- 向 `home/{homeId}/lifecycle` 发布 `type=removed`，`sourceDeviceId` 与 `payload.deviceId` 均为设备 id，设备端可据此识别自身

## 设备程序类型与事件

`device-program:allocate` 支持 **`light` / `lock` / `ac` / `fan_light`**（智能灯、门锁、空调、风扇灯），模板见 `api/app/thing_templates.py`。替身进程 `standin/` 按 `DEVICE_TYPE` 上报 **state**；**不向 event 主题推送「有人徘徊」等人感事件**（人感仅 `motion` 模板；灯/锁/ac/fan_light 无徘徊类模拟）。具体 event 由真设备或 App 侧模拟逻辑产生，云端桥接只记录日志。

## 目录说明

- `api/` FastAPI 与 MQTT 桥接
- `standin/` 单设备 MQTT 替身镜像
- `mosquitto/` Broker 配置与匿名 App 开关
- `scripts/` 烟雾测试与 CLI

## 残余差距（Phase-1）

- App MQTT 账号未对接；依赖 `MQTT_APP_ANONYMOUS` 本地妥协
- 二次验证 OTP 在已登录态下的校验仍可加强（purpose 与 Bearer 绑定）
- 无真实短信网关；`sms` 通道开发期仅日志/Mailpit 同类策略（日志为主）