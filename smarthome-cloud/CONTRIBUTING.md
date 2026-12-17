# 贡献与 Git 提交规范

## 提交者身份（必填）

本仓库草稿阶段即使用**项目级** Git 身份，请勿写入个人姓名或个人邮箱（例如 `@qq.com`）：

```bash
git config user.name "Zhijia"
git config user.email "zhijia@users.noreply.cursor.com"
```

也可在单次提交时指定：

```bash
GIT_AUTHOR_NAME=Zhijia GIT_AUTHOR_EMAIL=zhijia@users.noreply.cursor.com \
GIT_COMMITTER_NAME=Zhijia GIT_COMMITTER_EMAIL=zhijia@users.noreply.cursor.com \
git commit -m "你的说明"
```

## 代码风格

- HTTP `/v1` 与 MQTT 主题须与 `smarthome-android` 中 `RemoteZhijiaApi` / 物模型保持一致。
- 禁止硬编码 OTP、禁止内存假设备目录。
- 关键逻辑用**简体中文**注释说明「做什么 / 为什么」。