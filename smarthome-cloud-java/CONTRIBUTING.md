# 贡献与 Git 提交规范

## 提交者身份（必填）

本仓库为未发布草稿，请使用**项目级** Git 身份，勿写入个人姓名、个人邮箱或 `Co-authored-by` 个人联系方式：

```bash
git config user.name "Zhijia"
git config user.email "zhijia@users.noreply.cursor.com"
```

## 代码约定

- 设备/MQTT 侧须与 `smarthome-android` 物模型与主题一致（`/v1` 路径、snake_case、`home/{homeId}/device/{deviceId}/cmd|state|event`）。
- 禁止硬编码 OTP、禁止内存假设备目录。
- 关键逻辑用**简体中文**注释说明用途。
- 建议发布名：`smarthome-cloud-java`（当前 Origin 草稿不会自动发布）。