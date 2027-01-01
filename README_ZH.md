<div align="center">

<img src="docs/assets/og-banner.png" alt="HydraSU Banner" width="760">

# HydraSU

**面向 Android GKI 2.0 的隐匿态纯 LKM Root 管理器：卸载管理器仍可网页控端、双槽按键自动救砖、0 秒内核隐匿与批量过检治理。**

[English](README.md) | **简体中文**

[![Latest Release](https://img.shields.io/github/v/release/HydraKernelo/HydraSU?label=Release&color=222222)](https://github.com/HydraKernelo/HydraSU/releases/latest)
[![Website](https://img.shields.io/badge/Website-hydrasu.bot.cd-222222)](https://hydrasu.bot.cd/)
[![Telegram](https://img.shields.io/badge/Telegram-%40hydrasuzzz-222222)](https://t.me/hydrasuzzz)
[![QQ Group](https://img.shields.io/badge/QQ%20Group-1125691496-222222)](https://hydrasu.bot.cd/)
[![License](https://img.shields.io/badge/License-GPL--3.0-222222)](LICENSE)

[官方网站](https://hydrasu.bot.cd/) · [Releases 下载](https://github.com/HydraKernelo/HydraSU/releases) · [无损迁移指南](docs/MIGRATION.md) · [模块适配指南](community/hydra-module-guide.md) · [实机兼容上报](https://github.com/HydraKernelo/HydraSU/issues/new?template=device_report.yml) · [更新日志](CHANGELOG.md)

</div>

> 当前正式版本：**`v2.19`**（`versionCode: 40219`，分支 `dev`）· 免费、开源、无广告、无遥测、遵循 GPL-3.0 协议。
>
> 基于 KernelSU-Next 演进，聚焦纯 GKI 2.0 LKM 免编译部署、独立隐匿防护、双槽救砖与无管理器控制台体验。

---

## 核心招牌（3 个最直观的区别）

### 1. 卸载管理器也能管 Root
HydraSU 在本地 `127.0.0.1:38214` 提供两种互斥浏览器控制台（强制校验 `/data/adb/hydra/token` 32 位随机密钥）：
- **寄生工作台**：托管于管理器进程内（默认关闭，需手动开启），适合日常添加到桌面 PWA 使用。
- **无管理器极致隐藏模式（`AutoStart v2.5` + `Standalone Console v3.7`）**：通过 4 步向导刷入配套模块并保存密钥地址后，可**彻底卸载管理器 APK**，继续在浏览器内管理 Root 授权、模块启停、WebUI（自动注入 `modbridge.js`）、声明式 `hydra_card.json` 卡片、场景预设与救砖备份。

### 2. A/B 双槽救砖护盾（主力机更敢刷）
- **原厂镜像自动备份**：直接安装、OTA 或本地修补时自动归档纯净 A/B 槽 `boot` / `init_boot` 镜像，自带防覆盖黄金备份保护。
- **硬件按键自动救砖（`KSU_FEATURE_HYDRA_RESCUE = 10006`）**：监听覆盖第二屏 `bootanim` 全程。卡屏时 **8 秒内连按 6 次音量减**，自动校验镜像（`ANDROID!` + SHA-256 + `BLKGETSIZE64`）、回刷原厂镜像并禁用全部模块（`3–5` 次保持为安全模式）。
- **PC Fastboot 一键救砖包**：自动导出 `rescue_fastboot_win.bat` / `rescue_fastboot.sh` 与 `manifest.json` 至 `Download/HydraSU_Backups/`。
- **越狱模式只读护栏**：在内存态 `late-load` 模式下，备份与导出保持只读安全，自动禁止分区回刷以保护未解锁 Bootloader。

### 3. 开箱即用隐匿与批量治理
- **0 秒原生内核隐匿**：内置 `hydra_uname`（`10004`）与 `hydra_pathhide`（`10005`）实时 ioctl 热切换、ARM64 fixmap `ksu_patch_text` `/proc/version` 同步、模块自隐藏、`dmesg` 静默，以及内核 `ksu_cred` 直读配置（`v2.06+` 彻底免装 `SELinux Fix`）。
- **SUSFS LKM `v2.3.0` 与一致性联锁**：内置全 8 路 `susfs_guard_lkm.ko`，支持 `hide-mounts`、`avc-spoof`、`resetprop` `ro.boot.*` 对齐及模块 `auto-adapt` 自动增删清理。
- **批量敏感应用过检 v2 与临检静音磁贴**：一键扫描金融、支付、游戏与环境检测类应用，仅为非 Root 应用一键补齐 `umountModules` 隔离并支持复制诊断报告；新增 Android 7.0+ 下拉控制中心**「临检静音」快捷磁贴**（`HydraQuietTileService`）。
- **声明式扩展卡片（`hydra_card.json`）**：模块只需一个 JSON 文件即可在管理器、寄生工作台与独立控制台 `v3.7` 三端同步渲染状态与快捷动作，服务端按索引安全查表执行，管理器内置 JSON 校验与预览弹窗。

---

## 核心定位对比

| 对比维度 | HydraSU | KernelSU | KernelSU-Next | SukiSU Nova |
|---|---|---|---|---|
| 核心定位 | GKI 2.0 纯 LKM（免编译） | GKI 2.0 官方基座 | GKI 2.0 增强基座 | GKI 2.0 + 非 GKI 老内核回移植 |
| 卸载管理器后网页控端 | 内置（`Standalone Console v3.7`） | 无 | 无 | 无 |
| A/B 双槽按键自动救砖 | 内置（6 次音量减 + Fastboot 包） | 仅安全模式 | 仅安全模式 | 仅安全模式 |
| 0 秒隐匿与批量过检 | 内置（`10004`/`10005` + 批量 v2） | 需手动搭模块 | 部分 | 内置扩展中心 |
| 下拉临检静音快捷磁贴 | 内置（`HydraQuietTileService`） | 无 | 无 | 无 |
| 声明式模块状态卡片 | `hydra_card.json`（三端闭环） | 仅 WebUI | 仅 WebUI | WebUI / KPM |
| 非 GKI 老内核（4.14 / 3.x） | 不作为目标 | 不作为目标 | 不作为目标 | 支持（需自编内核） |

不同项目各有侧重：需要老内核手工编译或重度定制扩展可选 SukiSU Nova；偏爱上游极简基座可选 KernelSU 或 KernelSU-Next；希望免编内核、卸载管理器后仍可控并拥有双槽救砖兜底，可选 HydraSU。

---

## 全 8 路 GKI 2.0 KMI 覆盖

每次正式 Release 均将全部 8 路 `.ko` 内嵌于 APK，并同步发布独立压缩包 `HydraSU_v2.19_LKM_all_kmi.zip`（含 `kernelsu.ko` 与 `susfs_guard_lkm.ko` 共 16 个文件）。

| Android 版本 | 内核 KMI | LKM 模块 | SUSFS 守护模块 | 状态 |
|---|---|---|---|---|
| Android 12 | `android12-5.10` | 内嵌 + Release `.ko` | 内嵌 + Release `.ko` | 支持 |
| Android 13 | `android13-5.10` | 内嵌 + Release `.ko` | 内嵌 + Release `.ko` | 支持 |
| Android 13 | `android13-5.15` | 内嵌 + Release `.ko` | 内嵌 + Release `.ko` | 支持 |
| Android 14 | `android14-5.15` | 内嵌 + Release `.ko` | 内嵌 + Release `.ko` | 支持 |
| Android 14 | `android14-6.1` | 内嵌 + Release `.ko` | 内嵌 + Release `.ko` | 支持 |
| Android 15 | `android15-6.6` | 内嵌 + Release `.ko` | 内嵌 + Release `.ko` | 支持 |
| Android 16 | `android16-6.12` | 内嵌 + Release `.ko` | 内嵌 + Release `.ko` | 支持 |
| Android 17 | `android17-6.18` | 内嵌 + Release `.ko` | 内嵌 + Release `.ko` | 支持 |

管理器 ABI 支持：`arm64-v8a`、`x86_64`、`riscv64`。

---

## 快速上手与 3 步无损迁移

### 首次安装
1. 前往 [hydrasu.bot.cd](https://hydrasu.bot.cd/) 或 [Releases](https://github.com/HydraKernelo/HydraSU/releases/latest) 下载 `HydraSU_2.19_40219-release.apk`。
2. 准备同版本原厂 `boot.img` 或 `init_boot.img`，在「主页 → 安装 → 选择并修补一个文件」生成修补镜像，建议先 `fastboot boot` 验证后再永久刷入。
3. 重启后进入 `Hydra` 页面执行隐匿体检并确认原厂救砖备份就绪。

### 从 KernelSU / KernelSU-Next 无损迁移（3 步）
原有 `/data/adb/modules` 完整保留，无需重装模块。详细说明见 [docs/MIGRATION.md](docs/MIGRATION.md)：
1. 备份当前原厂 `boot` / `init_boot` 镜像（可选导出已装模块清单）。
2. 安装官方 `0x307` 签名 HydraSU APK，执行「主页 → 安装 → 直接安装」。
3. 重启一次后确认 `hydra_uname` / `hydra_pathhide` 就绪，并在「Hydra → 救砖与备份」完成首次双槽备份。

---

## 官方签名校验

官方发布 APK 固定采用 v1 + v2 签名（v3 关闭）：

- **包名**：`io.hydra.kernel`
- **签名大小**：`0x307`
- **证书 SHA-256**：`5fab9586f7ec077701103949ecb4c24819e3f9e5648e9d5b54600069fa9292b7`

所有正式产物均由 GitHub Actions（`Build Manager CI`）公开透明构建。

---

## 社区与实机兼容榜征集

- **官方网站**：https://hydrasu.bot.cd/
- **Telegram 频道**：https://t.me/hydrasuzzz
- **Telegram 交流群**：https://t.me/hydrasuchat
- **QQ 交流群**：`1125691496`
- **提交实测机型**：如果你正在主力机稳定日用 HydraSU，欢迎通过 [实机兼容上报表单](https://github.com/HydraKernelo/HydraSU/issues/new?template=device_report.yml) 提交机型、系统版本与 KMI，我们将整理收录进官网兼容列表与致谢墙。

---

## 从源码构建

```bash
git clone https://github.com/HydraKernelo/HydraSU.git
cd HydraSU
git checkout dev
cd manager && ./gradlew :app:assembleRelease
```

全 8 路 KMI `.ko`、`ksud`、`ksuinit` 与管理器构建由 `.github/workflows/build-manager-ci.yml` 自动完成。

---

## 致谢与协议

- 上游基座：[KernelSU-Next](https://github.com/KernelSU-Next/KernelSU-Next) 与 [tiann/KernelSU](https://github.com/tiann/KernelSU)。
- 路径隐藏参考 [LyraVoid/FolkPatch](https://github.com/LyraVoid/FolkPatch)，浏览器控制台交互参考 7kimi。
- 官方域名 `hydrasu.bot.cd` 由 DNSHE 提供支持。
- 遵循 [GPL-3.0](LICENSE) 开源协议。
