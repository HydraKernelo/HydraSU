# HydraSU 发布通知接入指南（Telegram 频道 + NapCatQQ 群聊）

本文档说明如何将 HydraSU 的版本发布通知接入 **Telegram 频道**（GitHub Actions 全自动推送，附带 APK 安装包、SHA-256、官网与 Star 按钮）以及 **QQ 群聊**（基于 NapCatQQ OneBot v11 HTTP API）。

核心脚本 [scripts/notify_release.py](../scripts/notify_release.py) 仅使用 Python 3 标准库，无需安装第三方依赖。

---

## 一、Telegram 频道配置（全自动主通道）

### 1. 创建 Bot 并授权频道

1. 在 Telegram 中私聊 `@BotFather`，发送 `/newbot`，按指引完成命名，保存生成的 `TG_BOT_TOKEN`。
2. 打开你的发布频道，进入频道管理，将刚才创建的 Bot 添加为**管理员**（仅保留发布消息权限即可）。
3. 记录 `TG_CHANNEL_ID`：
   - 公开频道：直接填 `@你的频道用户名`
   - 私密频道：填 `-100` 开头的数字 ID（可临时转发频道一条消息给 `@userinfobot` 获取）
4. 如需推到超级群组的某个话题分区，可额外记录 `TG_THREAD_ID`。

### 2. 在 GitHub 仓库写入 Secrets

打开 GitHub 仓库 `Settings -> Secrets and variables -> Actions -> New repository secret`，添加：

| Secret 名称 | 必填 | 说明 |
| :--- | :--- | :--- |
| `TG_BOT_TOKEN` | 是 | `@BotFather` 提供的 Bot Token |
| `TG_CHANNEL_ID` | 是 | 频道 `@username` 或 `-100xxxxxxxxxx` |
| `TG_THREAD_ID` | 否 | 超级群组话题 ID |

> Telegram Bot API 支持直接发送不超过 49 MiB 的 `.apk` 附件；HydraSU 发布包约 22–24 MB，可直接作为频道附件送达。

---

## 二、QQ 群聊配置（NapCatQQ OneBot v11 HTTP）

### 1. 部署 NapCatQQ 并开启 HTTP 服务

- **推荐方式**：使用专门的小号登录 NapCatQQ（Windows 本地客户端或 Linux/云服务器 Docker 均可），避免主号因第三方协议风控受影响。
- 在 NapCatQQ 的 OneBot v11 网络配置中新增 **HTTP Server**：
  - 监听端口：`3000`（本地调试推荐绑定 `127.0.0.1:3000`）
  - Token（`access_token`）：设置强随机密钥（切勿留空暴露公网）

如果希望 GitHub Actions 在云端自动触发 QQ 群推送：
- 需要在云服务器或通过反向代理（Caddy / Nginx / Cloudflare Tunnel）为 NapCatQQ HTTP 接口提供 HTTPS 域名（如 `https://qqbot.example.com`），并务必配置 `NAPCAT_ACCESS_TOKEN` 鉴权。
- 如果只在本地发版时顺便推送 QQ 群，保持 `http://127.0.0.1:3000` 即可，无需公网暴露。

### 2. 本地与 CI 变量说明

| 变量 / Secret 名称 | 必填 | 说明 |
| :--- | :--- | :--- |
| `NAPCAT_HTTP_URL` | 是 | NapCatQQ HTTP 服务地址（末尾不加 `/`） |
| `NAPCAT_GROUP_IDS` | 是 | 目标 QQ 群号，多个群用英文逗号分隔 |
| `NAPCAT_ACCESS_TOKEN` | 建议 | NapCatQQ 配置的 Bearer Token |
| `NAPCAT_UPLOAD_FILE` | 否 | 设为 `1` 时在发送群文字公告后同步上传群文件 |
| `NAPCAT_ZIP_FOR_QQ` | 否 | 设为 `1` 时上传前将 `.apk` 自动打包为临时 `.zip` |

---

## 三、使用方式

### 1. GitHub Actions 自动与手动触发

- **标签发版自动触发**：推送 `v*` 标签触发 [release.yml](../.github/workflows/release.yml) 完成构建与发版后，末尾 `notify` 任务会自动播报新版通知；或在 GitHub 网页手动 `Publish` Release 时触发 [notify-release.yml](../.github/workflows/notify-release.yml)。
- **手动补发 / 测试推送**：在仓库 `Actions -> Notify Release -> Run workflow` 中选择目标 Tag、追加说明文本、指定推送通道（`all` / `tg` / `qq`）及是否上传 QQ 群文件。

### 2. 本地一键推送或预览

1. 复制 [scripts/notify.env.example](../scripts/notify.env.example) 为 `scripts/.env.notify.local`（已被 `.gitignore` 忽略，不会提交到仓库）。
2. 先执行一次本地预览确认排版与校验和：

```bash
python scripts/notify_release.py \
  --version 2.11 \
  --apk ..\HydraSU-releases\v2.11\HydraSU_2.11_40211-release.apk \
  --notes "SUSFS + resetprop 联动、零配置模块自适应、KPM Beta 集成" \
  --dry-run
```

3. 正式推送到已配置的目标平台：

```bash
python scripts/notify_release.py \
  --version 2.11 \
  --apk ..\HydraSU-releases\v2.11\HydraSU_2.11_40211-release.apk \
  --notes "SUSFS + resetprop 联动、零配置模块自适应、KPM Beta 集成"
```

如需同时把安装包以 `.zip` 形式传进 QQ 群文件，可追加 `--upload-qq-file --zip-for-qq`。

---

## 四、风控与安全注意事项

1. **严禁提交凭据**：仅将本地秘钥写在 `.env.notify.local` 或 `*.local.env` 中，脚本遇到 HTTP 错误会自动脱敏替换 Token。
2. **QQ 群传包防误报建议**：Root 类 `.apk` 直接上传 QQ 群文件偶尔会被安全扫描拦截，默认推荐在群公告中附带官网（`https://hydrasu.bot.cd/`）与 GitHub Release 下载地址；确需传群文件时请开启 `--zip-for-qq`。
3. **小号与低频策略**：QQ 群建议仅在正式版本发布时单次播报，避免高频调试或刷屏。
