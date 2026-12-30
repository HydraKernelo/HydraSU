# HydraSU 模块生态适配开发指南

HydraSU 对第三方 KernelSU / Zygisk / WebUI 模块保持**零改动兼容**：普通模块无需专门修改即可在 HydraSU 管理器、寄生工作台及无管理器 Standalone Console (`v3.7`) 下运行。如果你希望进一步利用 HydraSU 的声明式扩展卡片、自动隐蔽托管、刷前预检与浏览器控制台 WebUI 桥接，可参考本指南。

---

## 一、零配置自动兼容机制

1. **标准挂载与脚本生命周期**
   - 原生兼容标准 KernelSU `customize.sh`、`post-fs-data.sh`、`service.sh`、`action.sh` 与 `metamodule`。
   - 刷前预检机制会在安装确认前解析 `module.prop`，检测缺失清单、重复 ID 覆盖与多 `metamodule` 冲突并提醒用户。
   - 自 `v2.19` 起同步上游 PR #4137，`ksud` 在 `post-fs-data`、`late-load` 与模块安装前强制校准 `/data/adb/modules` 与 `/data/adb/modules_update` 为 `0755` 权限。
2. **Zygisk 动态库自动托管**
   - 在 `Hydra -> 隐匿防护 -> SUSFS 内核隐蔽引擎` 开启「模块隐蔽自动适配」后，`ksud susfs auto-adapt` 会自动扫描已启用模块的 `zygisk/*.so` 路径与映射，并在模块禁用或卸载后自动清理规则，避免规则残留。
3. **浏览器控制台 WebUI 自动垫片 (`v3.7`)**
   - 管理器内的「寄生工作台 (`ParasiteService.kt`)」与独立模块「Standalone Console v3.7 (`www/cgi-bin/hydra`)」在代理 `/modweb/<module_id>/` 页面时，如检测到页面尚未引入 `modbridge.js`，会自动在 `<head>` 末尾注入：
     - `window.__7K_BASE__`
     - `window.__7K_MODULE__`（含 `id`、`name`、`version`、`author`、`description`、`moduleDir`）
     - `window.hydra`（运行时版本 `2.19` 与模式元数据）
     - `<script src="/a/modbridge.js"></script>`

---

## 二、声明式扩展卡片：`hydra_card.json`（`hydrasu-card-v1`）

模块作者无需编写 APK 或复杂 WebUI，只需在模块根目录放置 `hydra_card.json`，即可在 **HydraSU 管理器（扩展与社区 -> 模块声明式扩展卡片）**、**寄生工作台** 以及 **独立控制台 (`v3.7`)** 三端统一渲染原生状态卡片与快捷动作：

```json
{
  "schema": "hydrasu-card-v1",
  "title": "HydraSU Demo Module",
  "subtitle": "Declarative native status card example without writing APK code.",
  "statusCmd": "echo active",
  "actions": [
    {
      "label": "Check",
      "cmd": "echo ok"
    },
    {
      "label": "Ping",
      "cmd": "date +%H:%M:%S"
    }
  ]
}
```

字段与安全约束：
- `schema`：固定为 `hydrasu-card-v1`（省略时默认兼容该值）。
- `title`：必填，卡片标题。
- `subtitle`：可选，卡片说明文案。
- `statusCmd`：可选，渲染状态文本时在模块目录执行（`timeout 4` 秒），注入 `KSU_MODULE`。
- `actions`：可选，最多 `3` 个动作按钮；每项包含 `label` 与 `cmd`。
- 文件大小上限为 `16 KB`，模块被禁用（存在 `disable` 文件）时自动隐藏。
- **双端执行安全模型**：Web 控制台通过 `GET /api/hydra/cards` 读取卡片列表，通过 `POST /api/hydra/card/action` 仅提交 `id` 与动作索引 `index`（`0` / `1` / `2`），由服务端直接从 `/data/adb/modules/<id>/hydra_card.json` 读取对应命令执行，不接受浏览器传入任意 shell 字符串。
- 可在管理器「扩展与社区 -> 校验并预览 JSON」弹窗中粘贴 JSON 实时校验与预览。

---

## 三、可选声明：`hydra_stealth.conf`

模块作者可在模块根目录放置纯文本文件 `hydra_stealth.conf`，声明需由 SUSFS 自动纳入托管与退出的隐藏路径或内存映射：

```ini
# 模块自带二进制或数据路径（随模块启用/禁用自动增删）
sus_path=/data/adb/modules/your_module/bin/helper

# 使用循环模式隐藏的目录或数据目录
sus_path_loop=/data/adb/your_module_data

# 需要屏蔽的内存映射库名或路径片段
sus_map=/data/adb/modules/your_module/lib/libhidden.so
```

规则说明：
- `#` 开头为空注释行；支持相对模块目录写法或以 `/data/adb/` 开头的绝对路径。
- 当用户禁用或卸载模块并触发 `auto-adapt`（或开机 `on_post_data_fs` 自动重算）时，对应托管规则会自动清除，不再产生「僵尸规则」。

---

## 四、配套能力说明（`v2.13` – `v2.19`）

- **Hydra Rescue Shield（双槽救砖护盾，`v2.13+`）**：修补或直刷时自动备份 A/B 槽 `boot`/`init_boot` 并支持 Fastboot 救砖包导出。
- **Magica 延迟加载越狱模式（Beta，`v2.16+`）**：仅适用于 SELinux 已为 `Permissive` 的 GKI 环境；越狱模式下救砖护盾自动切换为只读保护模式，禁止分区回刷；`v2.18+` 支持在 `late-load` 期间回放 SUSFS 配置并写入 `/data/adb/hydra/late_load.log`。
- **单应用与批量敏感应用过检（`v2.18` / `v2.19`）**：支持单应用 6 项体检、一键批量扫描银行/支付/游戏/检测类应用、一键为非 Root 应用补齐 `umountModules` 隔离并复制纯文本诊断报告。
- **下拉快捷磁贴「临检静音」（`v2.19`）**：通过 `HydraQuietTileService` 在 Android 下拉控制中心免打开管理器切换静音模式与恢复。

---

## 五、完整可运行示范模块

仓库内提供完整示范工程 [community/demo-module](demo-module/README.md)，涵盖：
- 标准 `module.prop` 与 `customize.sh` / `action.sh`
- `hydra_card.json` 声明式卡片示例
- `hydra_stealth.conf` 声明示例
- `webroot/index.html` 在系统 WebUI 与无管理器浏览器控制台下的自适应兼容示例
