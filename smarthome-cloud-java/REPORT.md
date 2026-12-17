# 构建与测试报告

## 执行环境

- 日期：2026-11-19
- 分支：`main`（Origin 未发布草稿）

## 结果摘要

| 步骤 | 结果 |
|------|------|
| `mvn -f api/pom.xml package -DskipTests` | **PASS** |
| `docker compose up --build -d` | **PASS** |
| `./scripts/smoke_test.sh` | **PASS**（见下方日志摘要） |
| 禁止项扫描（仓路径数字 / 个人邮箱后缀 / 无个人信息的 `Co-authored-by`） | **PASS** |

## 冒烟测试日志摘要

```
== health ==  status ok
OTP=584426 (from api logs, pattern code=)
== verify ==  access_token issued, is_new_user=true
== create home == HOME_ID=09988a05-...
== register & start standin == light-001
== discoverable == ok
== commissioning == adapter=lab, device bound
== MQTT cmd/state == STATE on=true
== PASS smoke_test ==
```

## 本地复现命令

```bash
cp .env.example .env
docker build -t smarthome-standin:local ./standin
docker compose up --build -d
curl -s http://127.0.0.1:18080/v1/health
./scripts/smoke_test.sh
```

（部分 Linux 环境若提示权限不足，可改用 `sudo -E docker compose up --build -d`。）

## 与 Python 版差异（已知）

- API：Java 21 / Spring Boot 3.4（设备/MQTT/配网行为对齐 App；会话为常规 JWT 实现）。
- Compose 项目名默认 `smarthome-cloud-java`；**宿主机端口默认值与 Python 版相同**，不可同机并行。
- 替身 `standin/main.py` 在本草稿中增强 `set_property`（未修改 Python 云端仓库）。