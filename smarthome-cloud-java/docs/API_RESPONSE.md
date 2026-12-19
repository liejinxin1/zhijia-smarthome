# HTTP JSON 响应规范（`/v1` App 接口）

与 Python 真云仓、Android App 一致。

## 成功

```json
{
  "code": 0,
  "message": "success",
  "data": { }
}
```

- `code`：整数，`0` 表示成功。
- `message`：给人看的说明，成功时为 `success`。
- `data`：业务载荷；无数据时为 `null`。原先接口顶层的业务字段（如 `devices`、`access_token`）现均放在 `data` 内，**字段名与含义不变**。

HTTP 状态码仍表示传输/授权语义（如 `200`、`201`、`401`）。

## 失败

```json
{
  "code": 40001,
  "message": "配网会话无效",
  "data": null
}
```

`code != 0` 为业务错误码；`message` 为错误说明。HTTP 状态码与错误类别一致（如 `404` + `40401`）。

## 错误码表

| code | 含义 | 典型 HTTP |
|------|------|-----------|
| 40001 | 请求参数/业务校验失败（`invalid_request`） | 400 |
| 40101 | 未登录或令牌无效（`unauthorized`） | 401 |
| 40301 | 无权限（`forbidden`） | 403 |
| 40302 | 需要二次验证（`step_up_required`） | 403 |
| 40303 | 二次验证无效（`step_up_invalid`） | 403 |
| 40401 | 资源不存在（`not_found`） | 404 |
| 40402 | 替身不可发现（`device_not_discoverable`） | 404 |
| 40901 | 冲突（`conflict`） | 409 |
| 40902 | 设备离线（`device_offline`） | 409 |
| 40903 | 替身已绑定（`device_bound`） | 409 |
| 40904 | 设备归属冲突（`device_owned`） | 409 |
| 42901 | 限流（`rate_limited`） | 429 |
| 50001 | 服务端内部错误（`internal`） | 500 |
| 50301 | Mosquitto 账号/ACL 写入失败（`mqtt_provision_failed`） | 503 |

## 例外（不套 `{code,message,data}`）

| 路径 | 说明 |
|------|------|
| `GET /v1/health` | 负载均衡/探活用原始 JSON：`{ "status": "ok", "base": "/v1", ... }` |
| `/_admin/**` | 管理接口，保持原返回形状，便于脚本与替身运维 |

## 设备解绑（`DELETE /v1/devices?home_id=...&device_id=...`）

成功时 `data` 示例：`{ "ok": true, "removed": true, "device_id": "dp-..." }`。

解绑流程：发布 MQTT `lifecycle` `type=removed`（`payload.deviceId` / `targetDeviceId` 指向被解绑设备）→ 删除 Mosquitto 用户与 ACL → 删除 `device_states` → `dp-*` 删除 `standin_devices` 行，实验室替身仅清空 `bound_home_id` → 删除 `devices` 记录。