# 智家

## 5 分钟验收（Mock / App 接实验室 / 模拟器）

1. **编译**：`./gradlew :app:assembleDebug`，Run 到模拟器。Debug 默认 **设置 → App 接实验室**（需先起 **本机实验室（Wave0）**、`adb reverse`）；切 **Mock 内建** 可离线走原矩阵。
2. **登录**：欢迎页 → 手机号 `13812345678` → 验证码 **`123456`** → 无家庭则创建家庭 → 进首页。
3. **验证码矩阵（Mock 内建）**

   | 输入 | 结果 |
   | --- | --- |
   | 任意合法手机号或邮箱 + **123456** | 登录 / step-up 成功 |
   | **000000** | `otp_invalid` |
   | **111111** | `otp_expired` |
   | **999999** | `otp_locked` |
   | **13800000000** / **rate@test.com** | 发码频控 |
   | **13800000001** / **down@test.com** | 模拟网络失败 |

4. **模拟设备开关**：**设置 → 模拟设备**，默认 **开启**（可走完整模拟配网）；关闭后「添加设备」显示「真机未接」，不崩溃。
5. **配网主路径（约 3 分钟）**：首页 **添加设备** → 演示结果选 **成功**  
   - **Matter 佣码**：`34970112332`（成功 + **网关建议条**）；`22222222222`（纯云锁，仅 **能力降级条**）；`00000000000` 无效；`11111111111` **已属他人**（非超时）→ **我有转移令牌**  
   - **蓝牙**：选「卧室灯泡」+ 成功  
   - **SoftAP**：先点 **高级 / 其他方式** 展开 →「玄关网关」+ 成功  
   完成后 **填名称/房间 → 完成**，首页应出现 **新设备卡片**（含房间文案）。
6. **转移一步**：设备详情 → **转移设备** → 验证码 **123456** → 复制 24h 令牌 → 另一账号登录 → 添加设备 → **认领转移** 粘贴令牌。

智能家居 App「智家」的 Android 工程。界面是简体中文，用 Kotlin、Jetpack Compose 和 Material 3。W1 已接上账号会话和 step-up：手机号或邮箱验证码登录（登录即注册）、短 access 加可旋转 refresh、会话列表和踢端、没有家庭时创建家庭、删除家庭和解绑设备前再次验证。

设备卡片和场景仍是本地示例，不连接真实物联网协议，也不做远程开锁。

## 环境

- Android Studio 当前稳定版，需要能打开 **Android Gradle Plugin 9.5**（过旧的 IDE 会在同步时提示升级）
- JDK 17 或更新版本。用 Android Studio 自带的 JDK 即可
- Android SDK Platform **37**（`platforms;android-37.0` 或更新的 37.x）以及 Build-Tools 36 或 37

| 项 | 值 |
| --- | --- |
| 语言 | Kotlin |
| UI | Jetpack Compose、Material 3 |
| 最低 SDK | 24（Android 7.0，与当前 AndroidX 下限一致） |
| 编译 / 目标 SDK | 37（Android 17） |
| AGP | 9.5.0 |
| Gradle | 9.6.0 |
| Compose BOM | 2026.09.00 |

## 用 Android Studio 打开

1. 启动 Android Studio，选择 **Open**，选中本仓库根目录（里面有 `settings.gradle.kts`）。
2. 等待 Gradle Sync。第一次会下载 Gradle 9.6 和依赖，需要网络。
3. 如果提示缺少 SDK Platform 37 或 Build-Tools，在 SDK Manager 里安装并接受许可，然后再次同步。
4. 顶部设备下拉框里选一个模拟器或已打开 USB 调试的真机，点 **Run**。

不用手写 `local.properties`。Android Studio 同步时会按本机 SDK 位置生成 `sdk.dir`。

## 命令行

在仓库根目录：

```bash
./gradlew :app:assembleDebug
```

成功后 APK 在 `app/build/outputs/apk/debug/app-debug.apk`。

Debug 包使用仓库根目录 **`debug.keystore`**（标准 `androiddebugkey` / 密码 `android`）。`app/build.gradle.kts` 里 **`signingConfigs.zhijiaDebug`** 强制指向该文件；若文件缺失会直接构建失败，不会回落到各 VM 自带的 `~/.android/debug.keystore`。

- **首次**从旧版「云端随机 debug 签名」升级到仓内 keystore 时，本机需 **卸载一次** 旧 APK。
- **此后**凡由本仓库 `assembleDebug` 打出的包，Signer 证书相同，可直接 **覆盖安装**。

只跑不依赖设备的单元测试：

```bash
./gradlew :app:testDebugUnitTest
```

命令行编译前需要本机已有 Android SDK，并设置 `ANDROID_HOME`，或在 `local.properties` 里写 `sdk.dir`。

## 界面

未登录先到欢迎页，再输入手机号或邮箱，然后填验证码。没有家庭时创建家庭，有家庭后进入底部三个页签：

- **首页**：mock 设备卡片，包含名称、房间、在线状态和开关。离线设备的开关不可点。
- **场景**：回家、离家、睡眠、观影四张占位卡片。点击只会提示，不会下发控制。
- **设置**：进入账号与安全，查看已登录设备、踢端、退出登录、解绑占位和删除家庭。

## W1 范围

覆盖登录即注册、access / refresh 旋转、会话列表与踢端、无家庭创建 / 有家庭进首页、删除家庭前的 step-up，以及解绑设备的验证占位。没有第三方 OAuth。远程开锁只留 `RemoteUnlockGateway` 注释钩子，不签发 `confirmToken`。

合同以 Auth / Home API 为准，客户端按字段实现，不再另做假设：

- Base：`https://{api}/v1`
- `Authorization: Bearer {access_token}`
- 错误体 `{ error: { code, message, details? } }`，界面按 `code` 分支
- 时间是 ISO-8601 UTC，界面显示为 Asia/Shanghai

令牌存在 Android Keystore 保护的 EncryptedSharedPreferences 里。日志只打方法、路径和状态码，不打令牌、Authorization 或验证码。

## App 接实验室（Wave1）联调说明

**阶段叫法**：Wave0 **本机实验室**（smarthome-lab / Docker）→ Wave1 **App 接实验室**（本 App，当前）→ Wave2 **多设备操控**、Wave3 **场景联动**（尚未做）。

本机实验室仓库：smarthome-lab（`fake-cloud`、`fake-devices`、OTP **123456**、MQTT 主题与 BEHAVIOR 脚本见该仓 README）。

### 三处端口要对齐

| 位置 | 默认 | 宿主机 8080 被占用时（示例） |
| --- | --- | --- |
| ① lab Docker 宿主机映射 | `8080:8080`、MQTT **`1884:1883`**（smarthome-cloud 默认） | `18080:8080`（MQTT 仍 **1884** 或按需改） |
| ② App 设置 → 宿主机 / HTTP 端口 | 官方 AVD 可 **10.0.2.2**、HTTP **8080**、MQTT **1884**；**真机填电脑局域网 IP** | 宿主机 **10.0.2.2**、HTTP **18080** |
| ③ 模拟器 `adb reverse` | 见下 | 见下 |

模拟器访问宿主机方式因产品而异：

- **官方 Android 模拟器（AVD）**：宿主机填 **10.0.2.2**（App 默认），一般**无需** `adb reverse` 即可连 Wave0 HTTP/MQTT。
- **雷电模拟器（及同类）**：`10.0.2.2` 常超时；在 **登录页**（App 接实验室条）或欢迎页 **调试 / 实验室** 把宿主机改为 **127.0.0.1**，并对齐端口执行 `adb reverse`（见下）。登录后进 **设置** 也可改，效果相同。

HTTP 与 MQTT 都要 reverse（仅雷电等需 reverse 时），**端口与 ①② 一致**：

```bash
# 默认（雷电：宿主机填 127.0.0.1 后执行）
adb reverse tcp:8080 tcp:8080
adb reverse tcp:1884 tcp:1884

# 示例：本机实验室 HTTP 改映射到宿主机 18080
adb reverse tcp:18080 tcp:18080
adb reverse tcp:1884 tcp:1884
```

**雷电联调速查**：Wave0 起 fake-cloud → `adb reverse tcp:8080 tcp:8080`（MQTT 端口同理）→ 欢迎页 **调试 / 实验室** 或登录页宿主机 **127.0.0.1**、HTTP **8080** → 浏览器或 `curl http://127.0.0.1:8080/v1/health` 在模拟器内应可达（经 reverse 到宿主机）。

### 真机联调（Wave0 + App 接实验室）

Debug 包在 `src/debug/res/xml/network_security_config.xml` 允许联调用的明文 HTTP（含电脑局域网 `192.168.x.x`）；Release 仍仅放行 `10.0.2.2` / `localhost` / `127.0.0.1`。

任选一种连 Wave0 的方式（HTTP / MQTT 端口与 Docker 映射、App 设置里填写的端口一致）：

| 方式 | App 宿主机 | 说明 |
| --- | --- | --- |
| **真机与电脑同一 Wi‑Fi** | 电脑局域网 IP（如 `192.168.31.156`） | `curl http://192.168.x.x:8080/v1/health` 返回 200；HTTP **8080**，MQTT **1884**（smarthome-cloud 默认映射）。勿用 10.0.2.2。 |
| **USB / 无线 adb 调试** | **127.0.0.1** | 先执行端口转发，再在 App 填 loopback（与雷电模拟器 reverse 相同）： |

```bash
adb reverse tcp:8080 tcp:8080
adb reverse tcp:1884 tcp:1884
# 若 lab HTTP 映射到宿主机 18080，则：adb reverse tcp:18080 tcp:18080
```

官方 AVD 仍优先用 **10.0.2.2**；真机不要用 `10.0.2.2`（那是模拟器专用别名）。

在 App **设置 → App 接实验室（Wave1）** 里可切：

- **Mock 内建**：`MockBackend` + `MockCommissioning`，不连 Broker（离线 / CI 兜底；Gradle 仍保留 `useMockApi` 字段）。
- **App 接实验室**（Debug 默认）：`RemoteZhijiaApi` 连 Wave0 本机实验室 + 登录后 MQTT 订阅 `home/{homeId}/#`；配网 UI 仍走 `FakeCommissioner` 本地通道模拟，**发现列表只读产品接口** `GET /v1/devices:discoverable?home_id=`（需登录）；成功回调 `POST /v1/devices:commissioned`（`home_id` 在 Body），`adapter=lab` 且 `client_device_temp_id` **必须等于仓内 id**（如 `light-002`）。**禁止** App 调用 `/_lab/*` 或 `/v1/lab/discoverable-devices` 作主发现源；Mock 内建模式仍用内存演示列表给 CI。

HTTP / MQTT **宿主机地址**与端口可在同一张卡片里修改（官方 AVD 默认可 **10.0.2.2**、HTTP **8080**、MQTT **1884**；**真机须填电脑局域网 IP**）。**改模式、宿主机或端口后会热重建** Retrofit/MQTT（见设置卡片文案，无需杀进程）。

### App 接实验室：联调步骤

1. **本机实验室（Wave0）**：在 smarthome-lab 根目录 `docker compose up`（或按该仓 README 启动 fake-cloud + MQTT）。
2. 官方 AVD 可跳过 reverse；雷电等将宿主机设为 **127.0.0.1** 并执行与映射一致的 `adb reverse`（见上表）。
3. `./gradlew :app:assembleDebug`，Run 到模拟器；设置里确认 **App 接实验室**、宿主机与端口。
4. 登录（手机号 + OTP **123456**）→ 创建家庭 → 首页可见已配设备；**添加设备** 时列表来自 `devices:discoverable`（仓内未绑定的替身，如 **lock-001**、**light-002**）。在 Wave0 改假设备 state 或详情页发 MQTT `cmd`（锁 `action=lock|unlock`，灯 `on|off`），首页 / 详情应出现 **MQTT 状态** 行并随动。
5. **模拟设备** 保持开启时可走 Matter / BLE / SoftAP 演示配网；接实验室时须**先选列表中的替身 id**，禁止手填 demo id（matter-lock / ble-bulb 仅 Mock 内建）。

### App 接实验室：添加替身（Parity-A）

1. 在 **smarthome-lab** 按文档启动 Wave0（fake-cloud + MQTT），并用 **`/_lab/standins` 或管理脚本** 在仓内登记/启动替身（App **不**直接调 `/_lab`）。
2. App：**App 接实验室** → 登录进家 → **添加设备** → 选 Matter / BLE 等通道 → 列表应等于 `GET /v1/devices:discoverable?home_id=` 返回的 `devices`。
3. 选中一台（如 **light-002**）→ **开始绑定** → 成功后假云设备主键即为该 id；详情页可 **开锁/上锁、开灯/关灯**（MQTT `home/{homeId}/device/{deviceId}/cmd`，payload `{ "action": "unlock" }` 等）。
4. 若列表为空：先在 lab 仓创建替身并确认其 `discoverable=true`；**不要**在 App 手填设备 id。

Gradle `app/build.gradle.kts` 里 **`useMockApi = true` 未删除**：仅作 CI / 文档说明；运行时以后端模式开关为准。Release 或非 Debug 包默认 Mock 内建。

### App 接实验室：已知缺口与 follow-up

| 项 | 本轮 | 说明 |
| --- | --- | --- |
| Checklist #9 / lab BEHAVIOR | **可验收** | 见下节「Checklist #9：实验室 BEHAVIOR」 |
| 踢端双端演示 | **可验收** | 见下节「双端踢端演示」 |

### Checklist #9：实验室 BEHAVIOR → 可恢复 UI

**与 Outcome chip 的关系**：Mock 内建或接实验室时，配网页 **Outcome chip** 仍演示本地错态（超时 / 取消 / 已属他人等）。**接实验室**且 Outcome 选 **成功** 时，App 会读 Wave0 注入的 BEHAVIOR（非 chip），映射到同一套可恢复界面（失败页 **重试**、已属他人页 **我有转移令牌**）。

**命名对齐**（设备侧 vs 假云）：

| 实验室注入 | fake-devices `BEHAVIOR` | App 读取 `GET /v1/lab/device-behavior` | UI |
| --- | --- | --- | --- |
| 超时 | `timeout` | `timeout` | 失败页 + 重试 |
| 已属他人 / 拒绝 | `reject`（cmd 侧） | `reject` 或 `claim_denied` | 已属他人 / 转移令牌 |
| 假云再绑预置设备 | （假云 `device_owned`） | `claim_denied` 或保持 `normal` 且上报 `serial_hint=lock-001` | 已属他人 |

Wave0 需暴露 **`GET /v1/lab/device-behavior`**（smarthome-lab 配套 PR），正文 `{ "behavior": "normal|timeout|claim_denied|reject" }`，与 `fake-devices/device.js` 环境变量一致。可选 **`POST /v1/lab/commissioning/sessions/{id}/drive`** 或 `POST .../homes/{homeId}/commissioning/sessions/{id}/drive` 触发假设备应答；App 在 `timeout` 时会轮询 `GET /v1/commissioning/sessions/detail?home_id=&session_id=` 直至 `failed` / `commission_timeout`。

**本机步骤（claim_denied）**：

1. Wave0 起 fake-cloud + MQTT；App **App 接实验室**，登录 OTP **123456**，进已有预置设备（**lock-001**）的家庭。
2. 在 smarthome-lab 将 fake-devices **`BEHAVIOR=claim_denied`**（或 `reject`，或仅依赖假云对已绑定设备再 commission），并确保 `GET /v1/lab/device-behavior` 返回 `claim_denied` / `reject`。
3. **添加设备** → Matter（或 BLE）→ Outcome 选 **成功** → **开始绑定**。
4. 应进入 **设备已属他人** 页（非仅 chip 演示）；可点 **我有转移令牌** 走转移流程。

**本机步骤（timeout）**：

1. 实验室设 **`BEHAVIOR=timeout`**，`GET /v1/lab/device-behavior` 返回 `timeout`。
2. 同上进入配网，Outcome **成功** → **开始绑定**。
3. 应停在 **没有配上** 页，文案含实验室 timeout；点 **重试** 可回到表单（Wave0 改回 `normal` 后可成功）。

### 双端踢端演示

假云 **`DELETE /v1/auth/sessions?session_id=`** 会删除会话并作废该 session 的 access token。App **账号与安全** 已调用 `RemoteZhijiaApi.deleteSession`；被踢端在 **下一次受保护 API** 收到 `401` + `error.code=unauthorized` 时会 **清本地令牌并回到欢迎页**（Retrofit 统一处理 + 接实验室时每 15s `listHomes` 探测）。

**两会话步骤（推荐：curl 第二会话）**：

1. Wave0 起 fake-cloud；App 接实验室登录账号 A（如 `13812345678` / **123456**），记当前 access（或从日志外的调试手段获取；验收可用下面 curl 双登录）。
2. **会话 B（curl）**：`POST /v1/auth/otp/send` + `verify` 同一手机号，请求体里 **`device_name` 填「备用手机」**（与 A 的「Phone」区分），得到 `access_token_B` 与 `session_id_B`。
3. App A：**设置 → 账号与安全**，在已登录设备里对 **备用手机** 点 **退出该设备**（即 DELETE `session_id_B`）。
4. 验证 B 失效：`curl -H "Authorization: Bearer $access_token_B" http://127.0.0.1:8080/v1/homes` 应 **401 unauthorized**。
5. 若 B 也是 App/模拟器实例：数秒内应自动回到欢迎页；或切页触发 `listHomes` 立即失效。

**双模拟器**：雷电双开或两 AVD，同一账号登录（设备名不同），A 踢 B，B 应显示 **登录已失效** 并回欢迎页。

**curl 自测片段**（宿主机端口按 Wave0 映射调整）：

```bash
BASE=http://127.0.0.1:8080/v1
# 登录 B…
curl -s -H "Authorization: Bearer $ACCESS_B" "$BASE/homes"   # 踢前 200
curl -s -X DELETE -H "Authorization: Bearer $ACCESS_A" "$BASE/auth/sessions?session_id=$SESSION_B"
curl -s -H "Authorization: Bearer $ACCESS_B" "$BASE/homes"   # 踢后 401
```

### 有条件五项（App 接实验室 · 合入前）

1. **后端热重建**：设置切 Mock / App 接实验室或改宿主机 / 端口 → `AppGraph.applyDebugBackendChange()` 重建 Retrofit/MQTT（见设置卡片文案）。
2. **pending→ready**：`HomeDevicesViewModel` 在接实验室时每 2.5s 轮询 pending 设备，并订阅 MQTT lifecycle 脉冲刷新列表（不仅 ON_RESUME）。
3. **详情网关条**：与配网一致，依 `LocalPresentation.suggestGateway` 且与 `cloudDependent` 互斥。
4. **MQTT**：`connectionLost` 有限重连；首页/设置显示 **MQTT 未连接** 横幅。
5. **构建**：本地执行 `./gradlew :app:assembleDebug :app:testDebugUnitTest`（含 `LabEndpointsTest`）。Cloud Agent 无 Android SDK 时以本地日志为准。

## 切换 mock 和真 API（Gradle 兜底）

Debug 包已合并 `INTERNET`（`src/debug/AndroidManifest.xml`），App 接实验室需要网络。

在 `app/build.gradle.kts` 的 `defaultConfig` 里仍可改：

- `useMockApi = true`：保留字段；**推荐在设置里切 Mock 内建 / App 接实验室**
- `useMockApi = false`：Release 等变体合并 `src/liveApi/AndroidManifest.xml` 走 Retrofit，`apiBaseUrl` 需以 `/v1/` 结尾

演示验证码 Mock 内建下仍是 **123456**；接本机实验室时以 smarthome-lab 为准（**123456**）。

| 输入 | 结果 |
| --- | --- |
| 任意合法手机号或邮箱 + 123456 | 登录成功 |
| 验证码 000000 | `otp_invalid` |
| 验证码 111111 | `otp_expired` |
| 验证码 999999 | `otp_locked` |
| 手机号 13800000000 或邮箱 rate@test.com | 发码 `otp_rate_limited` |
| 手机号 13800000001 或邮箱 down@test.com | 网络失败 |

本地可以这样走一遍：欢迎页 → 输入 `13812345678` → 验证码 `123456` → 创建家庭 → 首页 → 设置 → 账号与安全 → 退出「客厅平板」或「备用手机」→ 删除家庭（再收一次 123456）→ 解绑设备只完成验证，不会下发指令。会话过期会先刷新；刷新失败回到欢迎页。

## 验收标准

验收以模拟器 / mock 为准（无真机也可完成），真机联调可选，不阻塞验收。

W1 是纯软件账号。W2 的配网也没有真机：`InMemoryFakeCommissioner` 走 Matter、BLE、SoftAP，云侧是 `MockCommissioning`。设置里的「模拟设备」默认开启。关掉之后，添加设备会停在「真机未接」，不会崩溃。

Wi-Fi 名称和密码只进内存里的 `WifiVault`，不会出现在 `devices:commissioned` 请求、日志或转移令牌里。名称和房间只保存在本机，因为合同没有这两个上报字段。

### 无真机演示

先登录（`13812345678` / `123456`）并创建家庭，然后：

1. 首页点「添加设备」。
2. Matter：佣码可用 `34970112332`。页面上有「建议先添加网关」。选「成功」后绑定，再填名称和房间。
3. 蓝牙：选「卧室灯泡」，Wi-Fi 只留在本机，选「成功」。
4. SoftAP：在添加设备页 **展开「高级 / 其他方式」** 后选「玄关网关」。
5. 打开设备详情。一开始是「能力同步中」，过一两秒点「刷新能力」，变成已同步，并看到影子样例。
6. 详情里「下次探测失败一次」再刷新，会看到失败提示，再刷新可以恢复。
7. 错态：演示结果可选「超时」「取消」或「已属他人」。Matter 佣码 `00000000000` 无效；`11111111111` 表示 **已属他人**（与 OTP `111111` 过期无关）；`22222222222` 纯云锁仅能力降级条（不叠网关建议）。
8. 详情里「转移设备」会再要一次验证码 `123456`，屏幕上给出 24 小时令牌。用另一个账号在「认领转移」里贴上。
9. 「解绑设备」同样要验证码，成功后设备从家里消失，并留下 `removed` 事件。

合同路径：`POST /v1/commissioning/sessions`（`home_id` 在 Body），`POST /v1/devices:commissioned`（`home_id` 在 Body）。GET / DELETE 的家庭、会话、设备编号放在查询参数。能力探测、解绑和转移都按冻结字段实现。路径里不再放资源编号。

后续 M3～M5 仍按模拟器验收：

- 一键走完 Matter / BLE / SoftAP 的成功和失败。用假设备、假佣码，并能切换错态。
- Wi-Fi 本地下发用模拟器，不依赖真热点。
- 转移令牌、设备已属他人、能力探测都是纯软件占位，能演出来即可。
- 真机联调可以后补，不作为关门条件。

## 设备程序第一期（蓝牙配网 · 经真云控制）

同一 Debug APK 既可当智家 **控制端**（需登录），也可当 **设备程序**外设（可不登录）。配网完成后，**设备本地操作与 App 控制均经电脑 Docker 上的 smarthome-cloud MQTT**，不再依赖两台手机之间的蓝牙 GATT 直连开关/同步。

设备模式可维护多台模拟设备（灯/门锁/风扇灯/空调）。同一手机只有一个蓝牙 MAC，**不能**同时以多台独立物理外设出现在空中；未连云的多台通过 **约 2.5 秒轮播广播** 陆续进入控制端发现列表。扫描响应内 **二进制制造商数据**（类型序号 + 8 字节 slot）始终发出；空口蓝牙名为短名（如「智能门锁」，**不含「智家设备」**），App 列表仍显示「智家设备-智能门锁」。已连云各 slot 仍同时保持 MQTT。智能灯主事件为 **灯芯过热（lamp_fault）**，与门锁/风扇/空调事件不同。

配套真云接口见 **smarthome-cloud** / **smarthome-cloud-java** 分支 `cursor/device-program-cloud-25a5`（`device-program:allocate`）。

### 准备

1. 在电脑上启动 **smarthome-cloud**（Python 或 Java 真云分支）：HTTP 宿主机映射默认 **18080**、MQTT **1884**（见各仓 `docker-compose.yml` 的 `HTTP_PORT` / `MQTT_PORT`）。
2. `./gradlew :app:assembleDebug`，两台手机安装同一 `app-debug.apk`。
3. **控制端真机**：**设置 → App 接实验室** 填写 **电脑局域网 IP**（勿用 10.0.2.2）与 MQTT **1884**（须与 allocate 返回端口、App 设置一致）。
4. 两台手机打开蓝牙并授予扫描/连接/广播权限。

| 场景 | 实验室宿主机 | MQTT 端口 | 说明 |
| --- | --- | --- | --- |
| **官方 AVD** | 留空或 **10.0.2.2** | **1884** | 模拟器访问宿主机专用别名 |
| **雷电等模拟器** | **127.0.0.1** + `adb reverse` | **1884** | `adb reverse tcp:18080 tcp:18080` 与 `adb reverse tcp:1884 tcp:1884`；HTTP 端口填 **18080** |
| **真机（控制端）** | **电脑局域网 IP**（如 192.168.x.x） | **1884** | 与设备手机同一 Wi‑Fi；设备端收到的 MQTT 地址由控制端经蓝牙下发 |

### 设备端

1. **进入设备程序模式** → 选灯/锁 → **开始广播**。
2. 等待控制端完成「蓝牙发现并绑定」；界面提示 **MQTT 已连云** 后，本机开关/锁与「有人徘徊」走 **MQTT**（非 BLE Notify）。
3. 若长时间停在「正在连接 MQTT」，请让控制端核对宿主机 IP 与 1884 端口。

### 控制端

1. 登录进家庭 → **添加设备** → 扫描到 **智家设备-…** → **蓝牙发现并绑定**。
2. 流程：开 `channel=ble` 会话 → 真云 **allocate** → 蓝牙下发连云 JSON（**不含 Wi‑Fi 明文**）→ 等设备 MQTT **state** → `devices:commissioned`。
3. 在 **设备详情** 用既有 MQTT 控制（灯 on/off、锁 lock/unlock）；设备 **「有人徘徊」** 经 `.../device/{id}/event` 上报，详情页显示 **设备事件**；与设备端本机操作通过云同步。

### 蓝牙在配网之后

- 仍可保持广播/GATT，便于重新下发连云参数；**状态与控制不再依赖 GATT Notify**。
- GATT 特征 `…0006` 写连云参数、`…0007` 读配网结果；`…0002`–`…0005` 保留兼容，连云后设备端以 MQTT 为准。

### 说明

- **模拟设备** 与云端 discoverable 默认仍开启；设备程序 `dp-*` 不会进入 discoverable 列表。
- 配网失败/取消会话时，真云会清理未绑定的 `dp-*` 占位。
- 真机全链路请在两台手机上验收；CI 覆盖单元测试与 `assembleDebug`。

## 目录

```
app/src/main/java/com/zhijia/app/
  MainActivity.kt              唯一 Activity
  data/api/                    合同模型、AuthApi、HomeApi
  data/api/mock/MockBackend.kt 本地 OTP、令牌、会话、家庭
  data/api/remote/             Retrofit 真接口
  data/session/                Keystore 会话与过期刷新
  data/unlock/                 远程开锁 confirmToken 钩子，未实现
  ui/auth/                     欢迎、标识、验证码、创建家庭
  ui/settings/                 设置与账号安全
  ui/stepup/                   删除家庭 / 解绑前的再次验证
  ui/home/                     首页设备卡片
```

设备列表仍由 `DeviceRepository` 提供。场景执行接到架构接口后再替换卡片上的提示。
