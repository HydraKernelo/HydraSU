# HydraSU

基于 KernelSU-Next 的纯 LKM 内核级 Root 管理器，聚焦 0 秒内核隐匿、无管理器浏览器控制台、全 8 路 GKI 2.0 KMI 覆盖与原生液态玻璃界面。

[官方网站](https://hydrasu.bot.cd/) · [Releases 下载](https://github.com/HydraKernelo/HydraSU/releases) · [发展路线图](ROADMAP.md) · [Telegram 频道 @hydrasuzzz](https://t.me/hydrasuzzz) · [GPL-3.0](LICENSE)

> 当前正式 Release 与主线版本：`v2.19`（`versionCode: 40219`，分支 `dev`）· 免费、开源、无广告、遵循 GPL-3.0 协议。

[更新日志](CHANGELOG.md) · [贡献指南](CONTRIBUTING.md) · [模块适配指南](community/hydra-module-guide.md) · [发布通知接入](docs/NOTIFY_SETUP.md)

---

## 核心特性

### 纯 LKM 全 KMI 覆盖（不换内核）
- **全 8 路 GKI 2.0 支持**：完整覆盖 `5.10 ~ 6.18`（`android12` ~ `android17`），每条 KMI 独立编译 `.ko` 并内嵌于管理器 APK，修补 boot 时自动匹配当前设备内核。
- **全量内核模块归档**：每次正式 Release 同步提供全部 8 路 KMI 的独立 `.ko` 压缩包，便于手动注入与调试。
- **证书信任链校验**：管理器签名即内核凭证，不依赖固定包名，配合外观伪装或重命名仍可正常授权。

| Android 版本 | 内核分支 KMI | 支持状态 |
|---|---|---|
| Android 12 | `android12-5.10` | 内嵌 + Release `.ko` |
| Android 13 | `android13-5.10` | 内嵌 + Release `.ko` |
| Android 13 | `android13-5.15` | 内嵌 + Release `.ko` |
| Android 14 | `android14-5.15` | 内嵌 + Release `.ko` |
| Android 14 | `android14-6.1` | 内嵌 + Release `.ko` |
| Android 15 | `android15-6.6` | 内嵌 + Release `.ko` |
| Android 16 | `android16-6.12` | 内嵌 + Release `.ko` |
| Android 17 | `android17-6.18` | 内嵌 + Release `.ko` |

### 0 秒内核级实时隐匿（v2.06–v2.08）
- **原生 ioctl 毫秒级热切换**：内置 `hydra_uname`（Feature ID `10004`）与 `hydra_pathhide`（Feature ID `10005`）内核通信接口，界面开关与内核隐匿状态即时同步，无需重启即可双向切换。
- **ARM64 `/proc/version` 安全原位同步**：内核侧基于 fixmap 分页的 `ksu_patch_text` 机制写入伪装版本串，并完整保留原始 `linux_banner`，避免 `.rodata` 只读页写崩溃。
- **内核直读配置，彻底免装 SELinux Fix**：`v2.06+` 起通过内核 `ksu_cred` 直接读取 `/data/adb/hydra/` 持久化配置，不再依赖额外的 `SELinux Fix` 修复模块。
- **内核模块自隐藏**：对 `/proc/modules`、`lsmod` 与 `/sys/module/kernelsu` 隐藏模块痕迹。
- **路径隐藏**：对无权限进程屏蔽 `/data/adb`（返回 `ENOENT` 并过滤目录列表，移植自 FolkPatch 的 syscall 钩子思路）。
- **dmesg 零指纹静默**：内核驱动日志标签中性化并抑制 info 级冗余输出。

### 隐匿体检、清痕与多外观伪装
- **LKM 能力实时探活**：内核隐匿中心自动检测当前加载驱动是否具备 `hydra_uname` 与 `hydra_pathhide` 能力，遇到旧版 LKM 时直接高亮提示升级。
- **隐匿体检与一键清痕**：自动检测 ADB / 无线调试、SELinux 状态、`/data/local/tmp` 与 Magisk 残留、TrickyStore / Zygisk 环境，并支持一键清理临时目录残留。
- **一键「临检静音模式」与下拉快捷磁贴**：遇到临时检查时支持在管理器或 Android 下拉控制中心「临检静音」磁贴（`HydraQuietTileService`）一键关闭调试端口、敏感日志与对外暴露项并自动保存状态快照，检查结束后一键恢复原状。
- **探测审计与 4 套系统外观伪装**：支持 `sulog` / AVC 探测记录排查，并提供「系统更新 / 日历 / 计算器 / 笔记」4 套桌面伪装及隐藏桌面图标能力。

### 双模式浏览器控制台
- **寄生工作台**：在管理器进程内托管 `http://127.0.0.1:38214/` 本地控制台（Token 路径鉴权，支持 PWA 添加至主屏），完整提供状态概览、超级用户授权、模块管理与日志查看；开关关闭后即刻停服并拦截自启拉起。
- **极致隐藏 · 无管理器模式**：独立 `Hydra` 页向导一键刷入 `AutoStart v2.5`（含 MIUI 冻结豁免与双模式互斥仲裁）与 `Standalone Console v3.7`（自带 busybox HTTP + `/modweb/` WebUI 兼容垫片自动注入 + 救砖状态/双槽备份/日志接口 + 声明式 `hydra_card.json` 模块卡片渲染）；重启并复制持久化密钥（`/data/adb/hydra/token`）后即可彻底卸载管理器 App，直接通过浏览器管理 Root 与模块。
- 二者在系统层互斥，避免端口与服务抢占冲突。

### 原生液态玻璃界面与多源更新检测
- **原生液态玻璃 UI**：基于 Jetpack Compose 与 Android AGSL 着色器实现原生折射液态玻璃视觉效果，支持浅色、暗色与 AMOLED 纯黑主题。
- **主页 LKM 与多源 APK 更新检测**：主页自动对比当前运行的 LKM 版本与 APK 内置版本，落后时直接提示刷入新版 LKM；内置 GitHub API、镜像代理（`gh-proxy.com` / `ghfast.top`）及 jsDelivr 多源更新检查，优化国内网络可用性。

### 模块生态兼容、双语与安全护栏（v2.09–v2.12）
- **零改动兼容上游与模块 WebUI**：原生支持标准 KernelSU Magic Mount 与 Metamodule；寄生工作台与 `Standalone Console v3.7` 会在 `/modweb/<id>/` 自动注入 `modbridge.js` 与 `window.hydra`，第三方模块无需单独适配即可直接在浏览器打开 WebUI；并支持通过 `hydra_card.json`（`hydrasu-card-v1`）在管理器、寄生工作台与独立控制台三端渲染原生状态与动作卡片。
- **独立 `Hydra` 标签页与 SUSFS 内核隐蔽引擎**：
  - 底部第 5 个专属 `Hydra` 标签页集中管理隐蔽状态、健康体检、内核级 `uname` / `pathhide` 与 `SUSFS v2.3.0` 控制（`hide-mounts`、`AVC` 日志伪装、`Bootconfig/Cmdline` 本机脱敏绿色预设、自定义 `sus_path` / `sus_map`），支持开机自动重放与 `resetprop` 一致性联锁对齐 `ro.boot.*`。
  - **模块自动适配**：自动扫描已启用模块的 `hydra_stealth.conf`（可选声明）及 `zygisk/*.so` 动态库生成托管规则，模块禁用或卸载后自动清理零残留，并检测 Metamodule 冲突。
- **社区配置订阅、仓库镜像与 KPM（Beta）**：
  - 支持隐蔽规则 JSON 脱敏导出 / URL 订阅（带变更预览与一键回滚快照）、一键复制脱敏 Markdown 诊断报告，以及模块仓库可选 GitHub 镜像加速前缀；
  - 新增 **`KPM 内核补丁模块 (Beta)`** 管理面板（`ksud kpm`），支持 `.kpm` 文件 ELF64 元数据解析、`/data/adb/hydra/kpm/` 本地托管、标准 KernelPatch SuperCall 探测及控制指令（开机自启默认关闭，安全模式自动跳过）。
- **全量中英双语、刷前预检与工程保障（`v2.12`）**：
  - **EN / `zh-rCN` 全量双语**：抽离 `Hydra` 功能页、社区扩展面板与隐匿体检中心全部界面文案至中英文资源文件；
  - **模块刷前安全预检 & 内置预设**：刷入模块压缩包前自动解析 `module.prop` 并提示元模块冲突/缺失清单/版本覆盖风险；App Profile 页内置 3 套最小权限隔离模板；
  - **社区静态源、自动化回归与通知**：新增 [community/stealth-presets.json](community/stealth-presets.json)、[community/device-matrix.json](community/device-matrix.json)、`scripts/regression_check.py` 回归套件，以及 Telegram 频道 + NapCatQQ 群聊发布通知脚本 [scripts/notify_release.py](scripts/notify_release.py)。

---

## 安装与升级指南

### 首次安装
1. 前往 [官方网站](https://hydrasu.bot.cd/) 或 [Releases](https://github.com/HydraKernelo/HydraSU/releases) 下载最新版管理器 APK 并安装。
2. 打开管理器 → **安装** → 选择待修补的 `boot` 或 `init_boot` 镜像（自动匹配并内嵌对应 KMI 的 LKM）→ 刷入镜像并重启设备。
3. 重启后打开管理器，确认主页显示正常版本与运行状态。

### 从旧版升级（重要）
- 从 `v2.06` 或更早版本升级到 `v2.15` 时，覆盖安装新版 APK 后，**必须在管理器「主页 → 更新 / 安装 → 直接安装」重新刷入新版 LKM 并重启一次**，才能激活 0 秒原生 `hydra_uname`、`hydra_pathhide`、`Hydra Rescue Shield` 与 `SUSFS` 防冲突保护能力。
- **`v2.06` 及以上版本已彻底移除对 `SELinux Fix` 模块的依赖**，升级后无需安装或保留旧版修复模块。

---

## 两种浏览器管理模式对比

| 对比项 | 寄生工作台 | 极致隐藏（无管理器模式） |
|---|---|---|
| 管理器 App | 保留 | 可彻底卸载删除 |
| 服务提供方 | 管理器进程内本地服务 | 独立控制台模块（自带 busybox HTTP） |
| 桌面与包名痕迹 | 保留（可配合隐藏桌面图标） | 无应用列表与包名扫描痕迹 |
| 核心组件 | 管理器内置服务 | `AutoStart v2.5` + `Standalone Console v3.7` |
| 适用场景 | 日常高频使用 | 交机、强包名扫描与极致隐蔽场景 |

- **开启寄生工作台**：设置 → 开启「寄生工作台」→ 复制完整 Token 访问地址 → 在浏览器打开或添加至主屏幕。
- **开启极致隐藏**：设置 → 进入「极致隐藏」4 步向导 → 自动刷入双模块并重启 → 回到向导复制持久化访问密钥（`/data/adb/hydra/token`）→ 按需卸载管理器 App → 浏览器访问 `http://127.0.0.1:38214/`。

---

## 官方签名校验

官方发布的 APK 固定采用以下签名配置，建议在安装或替换前校验签名指纹：

- **签名方案**：APK Signature Scheme v1 + v2（v3 关闭）
- **签名大小**：`0x307`
- **证书 SHA-256**：`5fab9586f7ec077701103949ecb4c24819e3f9e5648e9d5b54600069fa9292b7`

---

## 从源码构建

```bash
git clone https://github.com/HydraKernelo/HydraSU.git
cd HydraSU
git checkout dev
# Android Studio 或命令行构建管理器 APK：
./gradlew :manager:app:assembleRelease
```

全 8 路 KMI 内核模块（`.ko`）与正式发布构建由 GitHub Actions（`Build Manager CI`）自动完成。

---

## 演进路线

详细演进记录与路线规划如下（见 [ROADMAP.md](ROADMAP.md)）：

1. **`v2.09`（已完成）**：修复寄生工作台与 `Standalone Console v3.3` 模块/授权/WebUI 协议，将 Hydra 自研隐蔽与控制台能力拆分为底部第 5 个独立 `Hydra` 标签页。
2. **`v2.10`（已完成）**：在 `ksud susfs` 与 `Hydra` 页接入完整 SUSFS 隐蔽控制（挂载隐藏、AVC 伪装、Cmdline 伪装、路径/Map 规则持久化与开机重放），APK 产物命名统一切换为 `HydraSU_*`。
3. **`v2.11`（已完成）**：落地 SUSFS + `resetprop` 一致性联锁、模块自动适配与 WebUI 垫片（控制台 `v3.4`）、社区规则订阅与脱敏诊断导出、仓库镜像加速，以及 **`KPM (Beta)`** 支持。
4. **`v2.12`（已完成）**：全量中英文双语国际化、模块刷前安全预检与内置 3 套隔离预设模板、`scripts/regression_check.py` 自动化回归套件、官方静态社区规则/设备矩阵源，以及 Telegram / NapCatQQ 发版通知流水线。
5. **`v2.13`（已完成）**：**A/B 双槽原厂备份与自动救砖护盾（Hydra Rescue Shield）**——修补镜像时自动备份 A/B 双槽纯净原厂 `boot` / `init_boot`（内置防脏镜像覆盖校验并同步导出 PC Fastboot 一键救砖脚本）；卡第一屏末段或第二屏开机动画时 8 秒内连按 6 次音量下自动校验回刷原厂镜像并禁用全部模块重启（3–5 次保持为常规安全模式）；支持可选开启连续 3 次启动失败无按键自动救砖与 A/B 槽位兜底回切；同步修复「设置」页回退栈卡住与异步读取稳定性，补全 65 条简体中文词条并接入 Telegram 群/频道双端发版通知。
6. **`v2.14`（已完成）**：**场景化隐匿预设、完整配置包迁移、双端控制台 `v3.5` 与正式发版**——新增金融支付 / 竞技游戏 / 日常均衡一键隐匿预设（自动识别已安装目标应用，不撤销已授权 Root，应用前保存可回滚快照）；在备份与恢复页新增 SHA-256 校验的 HydraSU 完整配置包导出与恢复（可选包含控制台密钥并即时重载内核配置）；寄生工作台与独立控制台 `v3.5` 统一新增救砖状态、双槽备份与日志接口；CI 流水线对 `macos-latest` 增加容错隔离；发布官方 `0x307` 签名 Release `v2.14` 并同步官网与更新检测。
7. **`v2.15`（已完成）**：**特色功能页 4 分类重构、SUSFS 加载与软重启卡死修复**——`Hydra` 专页按 **隐匿防护 / 控制与外观 / 救砖与备份 / 扩展与社区** 分类并修复空密钥地址、开关背景及窄屏按钮挤压；内核 `pathhide.c` 补充 `__nocfi` 与 `susfs_guard_lkm` 防冲突保护，`ksud susfs load` 改用内核辅助符号解析并避免与内置 `avc_spoof` 重复挂载 `slow_avc_audit`；分离软重启专属 `post-fs-data` 流程并增加 `sys.boot_completed` 90 秒超时，管理器改用 `nohup` 后台脱离执行并将全部重启调用移出主线程。

---

## 致谢

| 项目 / 贡献者 | 说明 |
|---|---|
| [KernelSU](https://github.com/tiann/KernelSU) | tiann —— 原版内核级 Root 方案 |
| [KernelSU-Next](https://github.com/KernelSU-Next/KernelSU-Next) | rifsxd 及社区 —— Next 分支基座 |
| [FolkPatch](https://github.com/LyraVoid/FolkPatch) | 路径隐藏实现参考 |
| `7kimi` | 浏览器控制方案参考 |
| `HydraKernelo` | HydraSU 维护者（与 `青凤`） |
| QQ 群友 | `happy` / `我的错` / `晚雾渡星河` / `沐神` / `爱吃肉的棒男孩` |
| [DNSHE](https://hydrasu.bot.cd/) | 提供 `hydrasu.bot.cd` 官方域名支持 |

---

## 许可证

[GPL-3.0](LICENSE) —— HydraSU 为自由软件，基于 KernelSU-Next 修改，遵循同等开源协议。
