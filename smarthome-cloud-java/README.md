# smarthome-cloud-java（智家云 Phase-1 · Java 版）

面向 `smarthome-android` 的云端草稿：**Spring Boot** HTTP `/v1` + PostgreSQL + Eclipse Mosquitto（认证/ACL）+ 按设备独立的 MQTT 替身进程。

**`/v1` App 接口 JSON** 统一为 `{ "code", "message", "data" }`（`code=0` 成功），详见 [docs/API_RESPONSE.md](./docs/API_RESPONSE.md)。`GET /v1/health` 与 `/_admin/**` 为例外。设备协议（主题、cmd/state 载荷、配网、`adapter=lab`）与 App 物模型一致；**不是** HTTP 层假设备。OTP 仅存 bcrypt 哈希；**本机默认**可开固定验证码联调（见下文），**关掉开关后**恢复真随机。

技术栈：**Java 21 + Spring Boot 3.4**（API）、**PostgreSQL 16**、**Mosquitto 2**、**Mailpit**（本地邮件）、替身容器 **Python + paho-mqtt**（`smarthome-standin:local`）。

本仓库为 Origin **未发布草稿**；建议发布后命名为 `smarthome-cloud-java`，不会自动发布。

> **勿与 Python 版同机同端口同时运行**（默认均占用 18080 / 1884 / 15432 等）。若本机已在跑 Python 版 `smarthome-cloud`，请先停掉再启 Java 版。

## Git 提交身份

见 [CONTRIBUTING.md](./CONTRIBUTING.md)：

```bash
git config user.name "Zhijia"
git config user.email "zhijia@users.noreply.cursor.com"
```

## 默认端口（`.env` 可覆盖）

| 服务 | 环境变量 | 默认宿主机端口 |
|------|-----------|----------------|
| HTTP API | `HTTP_PORT` | **18080** |
| MQTT | `MQTT_PORT` | **1884** |
| PostgreSQL | `POSTGRES_PORT` | **15432** |
| Mailpit SMTP / UI | `MAILPIT_SMTP_PORT` / `MAILPIT_UI_PORT` | **18025** / **18125** |

```bash
cp .env.example .env
```

远程或生产部署前，必须将 `.env.example` 中的 JWT、`ADMIN_TOKEN`、数据库口令改为强随机值；默认值仅用于本机。

## 启动

```bash
cp .env.example .env
docker build -t smarthome-standin:local ./standin
docker compose up --build -d
curl -s http://127.0.0.1:18080/v1/health
```

- `COMPOSE_PROJECT_NAME` 默认 `smarthome-cloud-java`，与 Python 版的 Docker 网络名不同，但仍会争抢**宿主机端口**。
- API 容器挂载 `docker.sock`，用于 `_admin` 拉起替身。
- 部分 **Linux** 环境访问 Docker 守护进程仍需：`sudo -E docker compose up --build -d`（Windows / macOS 桌面版 Docker 一般无需 `sudo`）。

## IDEA 本机跑 API + Docker 只开中间件（设备程序蓝牙配网）

常见联调方式：**PostgreSQL / Mosquitto / Mailpit 用 `docker compose` 拉起**，**Spring Boot 在 IntelliJ IDEA 里直跑**（例如 `http://localhost:18080`）。此时不要在 Windows 上单独安装 Mosquitto，也不要把 `APP_MOSQUITTO_DYNAMIC_DIR` 指到本机盘符路径——那会与 compose 卷 `mosquitto_dynamic` 不是同一份文件，设备会 MQTT「无权连接」。

API 会为 `dp-*` 设备在 Broker 里创建账号：本机若没有 `mosquitto_passwd`，会自动用 **`docker exec`** 在 Mosquitto 容器内写 `/mosquitto/dynamic/passwd` 与 `acl`，再 **`docker kill -s HUP`** 让配置生效。若写账号失败，**`device-program:allocate` 直接返回 HTTP 503**（`error.code=mqtt_provision_failed`），不会把无效的 MQTT 密码下发给手机。

| 配置项（`application.yml`） | 环境变量 | 默认值 | 说明 |
|---------------------------|----------|--------|------|
| `app.mosquitto-container` | **`MOSQUITTO_CONTAINER`**（compose 已注入）或 `APP_MOSQUITTO_CONTAINER` | **`smarthome-cloud-java-mosquitto-1`** | Mosquitto 容器名；若 `COMPOSE_PROJECT_NAME` 改了，需与此一致 |
| `app.mosquitto-manage-via-docker` | **`APP_MOSQUITTO_MANAGE_VIA_DOCKER`**（仅环境变量，**勿写进 `application.yml`**） | *不设置=自动* | `true` 强制 docker exec；`false` 强制本机 `mosquitto_passwd` + 动态卷（适合 API 在 compose 里） |
| `app.mosquitto-dynamic-dir` | `APP_MOSQUITTO_DYNAMIC_DIR` | `/mosquitto/dynamic` | 仅 **本机管理模式** 使用；IDEA 直跑时一般勿改 |

**IDEA 需要**：本机已安装 **Docker CLI** 且能访问守护进程（与 `docker compose` 相同）；Mosquitto 容器保持运行。修改上表环境变量后 **重启 API 进程**。无需重启 Mosquitto 以外容器（SIGHUP 由 API 触发）。

## 固定验证码（仅本机临时）

为方便本机用 App 点验（例如沿用旧假云习惯填 **123456**），可通过配置临时固定登录验证码。**仅本机联调使用**；上架或连正式环境前必须关闭，恢复随机验证码。

| 配置 | 环境变量（Compose / 容器） | 本仓库默认值 | 说明 |
|------|---------------------------|--------------|------|
| `app.otp-dev-fixed-enabled` | `APP_OTP_DEV_FIXED_ENABLED`（`.env` 里可写 `OTP_DEV_FIXED_ENABLED`） | **true** | `true` = 每次下发固定码；`false` = 恢复随机 |
| `app.otp-dev-fixed-code` | `APP_OTP_DEV_FIXED_CODE`（`.env` 里可写 `OTP_DEV_FIXED_CODE`） | **123456** | 固定码内容，仅在上面开关为 `true` 时生效 |

**怎么打开（默认已是打开）**

- Docker：`cp .env.example .env` 后保持 `OTP_DEV_FIXED_ENABLED=true`，执行 `docker compose up`（改 `.env` 后需重启 `api` 容器）。
- IDEA 直跑 `api` 模块：不改配置即默认固定 **123456**；或在 Run Configuration 里加环境变量 `APP_OTP_DEV_FIXED_ENABLED=true`、`APP_OTP_DEV_FIXED_CODE=123456`。

**怎么关掉（恢复随机验证码）**

- `.env` 设 `OTP_DEV_FIXED_ENABLED=false`（或 IDEA / 部署环境里设 `APP_OTP_DEV_FIXED_ENABLED=false`），**重启 API 进程**。
- 启动日志若不再出现 `[OTP] 固定验证码联调已开启`，且下发后日志里的 `code=` 为随机六位，即已恢复随机。

实现位置：`SecurityService.generateOtpCode()`（勿删开关逻辑时只改默认值，正式环境用环境变量关闭即可）。

## 读取 OTP（开发）

验证码**不会**出现在 HTTP 响应中，仅：

1. **API 日志**：`docker compose logs -f api`，查找 `[OTP] ... code=XXXXXX`（联调开关打开时恒为配置的固定码，默认 123456）
2. **邮箱通道**：打开 Mailpit `http://127.0.0.1:18125`

## 替身（独立 MQTT 进程）

```bash
export ADMIN_TOKEN=dev-admin-change-me   # 与 .env 一致

curl -X POST http://127.0.0.1:18080/_admin/standins/register \
  -H "X-Admin-Token: $ADMIN_TOKEN" -H 'Content-Type: application/json' \
  -d '{"template":"light","name":"客厅灯"}'

curl -X POST http://127.0.0.1:18080/_admin/standins/light-001/start \
  -H "X-Admin-Token: $ADMIN_TOKEN"
```

模板：`lock` `light` `sensor` `ac` `curtain` `plug` `motion`。

替身订阅 `home/+/device/{id}/cmd` 与 `home/+/lifecycle`，支持 App 下发的 `on`/`off`、`lock`/`unlock`、`set_brightness`，以及 **`set_property`**（`property` + `value`，如窗帘 `position`）。

## Android App 指向

- **HTTP**：`http://<电脑IP>:18080/v1/`（模拟器可用 `http://10.0.2.2:18080/v1/`）
- **MQTT**：主机 `<IP>`，端口 **1884**

### 本地 MQTT 匿名（仅开发）

默认 `.env` 中 `MQTT_APP_ANONYMOUS=true`：当前 App 未配置 MQTT 账号时，仍可订阅 `home/#` 并发布 `cmd`。**仅限本机**；远程/生产务必设为 `false`，并在 App 支持 MQTT 凭据后再开放。

## 冒烟测试

```bash
./scripts/smoke_test.sh
```

流程：OTP（日志）→ 登录 → 建家 → 注册/启动替身 → discoverable → 绑定 → MQTT `{"action":"on"}` → 校验 state 中 `on: true`。

## 数据库迁移（设备程序 `dp-*` 会话）

- **本仓库（Java）**：`api/src/main/resources/application.yml` 中 **`spring.jpa.hibernate.ddl-auto: update`**，启动 API 时 Hibernate 通常会自动添加 `commissioning_sessions.pending_device_temp_id`。
- **Python 兄弟仓 `smarthome-cloud`**：不会自动加列，需手动执行：

```sql
ALTER TABLE commissioning_sessions ADD COLUMN pending_device_temp_id VARCHAR(128);
```

或重建 PostgreSQL 数据卷。

MQTT 桥接已订阅 `home/+/device/+/state` 与 `.../event`（事件以日志记录；控制端 App 直连 Broker 收 event）。

## 模块说明

| 目录 | 作用 |
|------|------|
| `api/` | Spring Boot：`/v1` App API、`/_admin` 替身管理、MQTT 桥接写库 |
| `standin/` | 单设备 MQTT 替身镜像构建上下文 |
| `mosquitto/` | Broker 镜像（动态 passwd/ACL） |
| `scripts/` | `smoke_test.sh` |

认证/会话采用常规后端设计（JWT + 刷新令牌 + 可选 step-up）；设备与 MQTT 侧与 App 契约对齐。未实现 `/_lab/*` 与 `GET /v1/lab/device-behavior`。

## 接口路径约定

App 用到的 `/v1` 接口，路径里不再放 `home_id`、`session_id`、`device_id` 这类资源编号。

- **POST**：编号放在 JSON Body。后端先检查编号是否合规，再查库或继续处理。原来 Body 里已有的业务字段保留。
- **GET**：编号放在查询参数（URL 的 `?` 后面），例如 `GET /v1/homes/detail?home_id=...`。
- **DELETE**：编号也放在查询参数，不放 Body。例如 `DELETE /v1/auth/sessions?session_id=...`。

没有路径编号的接口保持不变，例如 `GET /v1/homes`、`POST /v1/homes`、登录验证码相关接口。管理接口 `/_admin/**` 仍按原路径工作。