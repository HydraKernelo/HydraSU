# Migration Guide / 无损迁移指南

Move to HydraSU (`v2.19+`, pure GKI 2.0 LKM) without losing installed modules or risking your daily driver.

从 KernelSU、KernelSU-Next 或 Magisk 迁移到 HydraSU（`v2.19+` 纯 GKI 2.0 LKM）时，原有模块与数据可完整保留并随时回滚。

---

## 中文指南：从 KernelSU / KernelSU-Next 无损迁移

### 迁移前准备
1. 确认设备为 GKI 2.0 内核（`5.10` – `6.18`，`arm64-v8a`）。
2. 从当前系统完整包提取对应版本的原厂 `boot.img` 或 `init_boot.img` 留作兜底。
3. （可选）记录当前已授权 Root 应用与模块列表；原有 `/data/adb/modules/` 会在迁移过程中原样保留，无需重装。

### 3 步无损换车
1. **安装官方签名 HydraSU APK**
   - 前往 [hydrasu.bot.cd](https://hydrasu.bot.cd/) 或 [Releases](https://github.com/HydraKernelo/HydraSU/releases/latest) 下载 `HydraSU_2.19_40219-release.apk`。
   - HydraSU 使用独立包名 `io.hydra.kernel` 与固定签名（`size: 0x307`），可直接安装而不覆盖原管理器数据。
2. **主页直接安装新版 LKM**
   - 打开 HydraSU，前往「主页 → 安装 → 直接安装（推荐）」，管理器会自动匹配当前 KMI 写入 `kernelsu.ko`，并自动触发原厂 A/B 槽位备份（如检测到干净原厂镜像）。
   - 如果原有内核是内置编译的 KernelSU（非 LKM），请改用「选择并修补一个文件」，修补原厂 `boot.img` / `init_boot.img` 后先执行 `fastboot boot` 测试再永久刷入。
3. **重启与校验**
   - 重启设备一次，打开 HydraSU 确认 `Hydra` 页中 `hydra_uname` 与 `hydra_pathhide` 显示就绪。
   - 前往「Hydra → 隐匿防护 → 批量扫描」检查敏感应用是否已开启 `umountModules` 隔离；确认无误后再按需卸载旧版管理器 App。
   - 若旧系统曾安装 `SELinux Fix` 兼容模块，在 `v2.06+` 下可直接卸载。

### 从 Magisk 迁移说明
1. 在 Magisk 管理器中点击「卸载 Magisk → 还原原厂镜像」（先勿清除用户数据）。
2. 按 HydraSU 首次安装流程修补同版本原厂 `boot.img` / `init_boot.img`，先 `fastboot boot` 测试进系统后再 `fastboot flash`。
3. 常用模块可重新刷入；`v2.19` 内置刷前安全预检与双槽救砖护盾，大幅降低翻车风险。

### 校验与安全回滚
```bash
su -c 'ksud feature list'
su -c 'ksud rescue status'
```
如需回滚，只需通过 Fastboot 刷回原厂 `boot.img` / `init_boot.img`，或在「Hydra → 救砖与备份」导出并运行 Fastboot 救砖脚本（卡第二屏也可 8 秒内连按 6 次音量减触发自动回滚并禁用模块）。

---

## English Guide: Lossless Migration from KernelSU / KernelSU-Next

### Prerequisites
1. Confirm your device runs an `arm64-v8a` GKI 2.0 kernel (`5.10` – `6.18`).
2. Keep a matching stock `boot.img` or `init_boot.img` from your current firmware as a fallback.
3. Your existing `/data/adb/modules/` directory remains intact during LKM migration.

### 3-Step Migration
1. **Install the Official HydraSU APK**: Download `HydraSU_2.19_40219-release.apk` (`io.hydra.kernel`, signature size `0x307`).
2. **Direct Install LKM**: Open **Home -> Install -> Direct Install** to write the matching KMI driver and archive clean stock A/B backups. (If migrating from a built-in compiled kernel rather than LKM, patch your stock `boot`/`init_boot` image and test with `fastboot boot` first.)
3. **Reboot & Verify**: After rebooting, confirm `hydra_uname` and `hydra_pathhide` readiness inside the **Hydra** tab, run **Batch scan** for sensitive apps, and optionally uninstall the previous manager APK. Remove legacy `SELinux Fix` modules if present (`v2.06+` no longer needs them).

### Verification & Rollback
```bash
su -c 'ksud feature list'
su -c 'ksud rescue status'
```
To roll back at any time, flash your saved stock `boot`/`init_boot` image, run the exported PC Fastboot rescue script from `Download/HydraSU_Backups/`, or press `Volume Down` **6 times within 8 seconds** during a late boot hang to trigger automatic rollback and module disabling.
