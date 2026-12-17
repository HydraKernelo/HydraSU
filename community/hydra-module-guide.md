# HydraSU 模块生态适配开发指南

HydraSU 对第三方 KernelSU / Zygisk / WebUI 模块保持**零改动兼容**：普通模块无需专门修改即可在 HydraSU 管理器、寄生工作台及无管理器 Standalone Console 下运行。如果你希望进一步利用 HydraSU 的自动隐蔽托管、刷前预检与浏览器控制台 WebUI 桥接，可参考本指南。

---

## 一、零配置自动兼容机制

1. **标准挂载与脚本生命周期**
   - 原生兼容标准 KernelSU `customize.sh`、`post-fs-data.sh`、`service.sh`、`action.sh` 与 `metamodule`。
   - 刷前预检机制会在安装确认前解析 `module.prop`，检测缺失清单、重复 ID 覆盖与多 `metamodule` 冲突并提醒用户。
2. **Zygisk 动态库自动托管**
   - 在 `Hydra -> SUSFS 内核隐蔽引擎` 开启「模块隐蔽自动适配」后，`ksud susfs auto-adapt` 会自动扫描已启用模块的 `zygisk/*.so` 路径与映射，并在模块禁用或卸载后自动清理规则，避免规则残留。
3. **浏览器控制台 WebUI 自动垫片 (`v3.4`)**
   - 管理器内的「寄生工作台 (`ParasiteService.kt`)」与独立模块「Standalone Console v3.4 (`www/cgi-bin/hydra`)」在代理 `/modweb/<module_id>/` 页面时，如检测到页面尚未引入 `modbridge.js`，会自动在 `<head>` 末尾注入：
     - `window.__7K_BASE__`
     - `window.__7K_MODULE__`（含 `id`、`name`、`version`、`author`、`description`、`moduleDir`）
     - `window.hydra`（运行时版本与模式元数据）
     - `<script src="/a/modbridge.js"></script>`

---

## 二、可选声明：`hydra_stealth.conf`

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

## 三、完整可运行示范模块

仓库内提供完整示范工程 [community/demo-module](demo-module/README.md)，涵盖：
- 标准 `module.prop` 与 `customize.sh` / `action.sh`
- `hydra_stealth.conf` 声明示例
- `webroot/index.html` 在系统 WebUI 与无管理器浏览器控制台下的自适应兼容示例
