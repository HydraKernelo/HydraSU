# Changelog

All notable changes to HydraSU are documented in this file.

## v2.19 (versionCode: 40219) — 2026-12-30

### Added & Synced
- **Upstream Stability Patches**:
  - `kernel/feature/selinux_hide.c`: Synced `tiann/KernelSU` PR #4141 (`READ_ONCE` callback reads, `hook_selinux_write` helper, preserve originals on unhook, slot-equality guards).
  - `userspace/ksud`: Synced PR #4137 (`ensure_module_dir` enforcing `0o755` with `O_DIRECTORY | O_NOFOLLOW` via `init_module_dirs()` in `post-fs-data`, `late-load`, and module install).
  - `WebUIActivity.kt`: Synced PR #4133 (`DOCUMENT_START_SCRIPT` bridge wrapper retention and assigning `webviewInterface` before `addJavascriptInterface`).
- **Quick Settings Quiet Mode Tile (`HydraQuietTileService`)**: Added Android 7.0+ Quick Settings tile for one-tap Quiet Inspection Mode toggle without opening the Manager, with live state/subtitle refresh and ProGuard keep rule.
- **Per-App Stealth Audit v2 (`HydraAppAuditCard.kt`)**: Added one-tap batch scanning across banking, payment, gaming, and detector apps, safe one-tap batch `umountModules` isolation for non-root apps only, and plain-text audit report copy for single and batch checks.
- **Declarative Module Cards Three-Way Parity & Dual Console `v3.7`**:
  - Added `parseHydraCardJson()` validator, empty-state hint, and live JSON preview/validator dialog in `HydraModExtCard.kt`.
  - Upgraded `ParasiteService.kt` and `HydraSU_Standalone_Console_v3.7.zip` (`versionCode=24`) with `GET /api/hydra/cards` and `POST /api/hydra/card/action` (server-side `hydra_card.json` command lookup only), `status`-tab auto rendering, and `window.hydra` version `2.19`.
- **Community Docs Sync**: Updated `community/hydra-module-guide.md` and `community/device-matrix.json` to `v2.19` / `v3.7`.

## v2.18 (versionCode: 40218) — 2026-12-28

### Added & Optimized
- **Minimalist Startup Animation (`MainActivity.kt`)**: Replaced the 6-turn 1400ms rotating splash with a restrained 380ms fade-in, slight scale (`0.94 -> 1.0`), and subtle vertical slide featuring the `HydraSU` mark and version label.
- **Jailbreak (`late-load`) Full Loop & Log Persistence (`late_load.rs` + `HydraMagicaCard.kt` + `Home.kt`)**:
  - Replays `susfsd::load_if_autoload_enabled()` and `susfsd::init_stealth_on_boot()` during `late-load`.
  - Persists timestamped stage logs to `/data/adb/hydra/late_load.log` with a viewer/copy dialog inside `HydraMagicaBetaCard`.
  - Added a dismissible memory-only soft-reboot reminder card on `Home.kt` to help attach Zygisk/LSPosed modules without losing root.
- **Upstream Stability Patches**:
  - `kernel/feature/selinux_hide.c`: Synced PR #4128 (call `orig_sel_open_handle_status` before swapping `fake_status`).
  - `userspace/ksud/src/boot_patch.rs`: Synced PR #4109 (`ensure_gki_kernel` major version check `version.0 > 5`).
  - `userspace/ksud/src/soft_reboot.rs`: Synced PR #4081 & PR #4124 (reset `crashrecovery.rescue_boot_count` and call `rustix::fs::sync()`).
- **Per-App Stealth Audit & Declarative Module Extension Cards**:
  - Added `HydraAppAuditCard.kt` (6-point target app stealth check + safe one-tap `umountModules` isolation fix for non-root apps).
  - Added `HydraModExtCard.kt` rendering native status/action cards from enabled modules' `hydra_card.json` plus `community/demo-module/hydra_card.json`.
- **Dual Web Console `v3.6` (`ParasiteService.kt` + `Standalone Console v3.6`)**: Added `/api/hydra/stealth` and `/api/hydra/scenario` quick-switch routes (`banking`, `gaming`, `daily`), bumped `window.hydra` version to `2.18`, and added a status-tab quick-switch card.
- **Liquid Glass High-Refresh & Contrast Polish (`LiquidGlass.kt` + `LiquidComponents.kt` + `LiquidBottomBar.kt`)**: Skips heavy offscreen blur passes while actively scrolling, replaces cyan rim tints with neutral monochrome rims, lifts AMOLED/Light contrast, and adds unified subtle haptic feedback.

## v2.17 (versionCode: 40217) — 2026-12-27

### Fixed & Hardened
- **Fixed Navigation Back Loop on Hydra Feature Screen (`MainActivity.kt` + `LiquidBottomBar.kt`)**: Fixed `BackHandler` using `popUpTo(NavGraphs.root)` (missing `.startRoute`), which saved and immediately restored `Hydra` on top of `Home` and prevented returning to the launcher. Replaced with `popBackStack(startRoute, inclusive = false)` and aligned the `Home` tab tap behavior.
- **Browser Console (`ParasiteService`) Default OFF**: Changed `"parasite"` SharedPreferences `"enabled"` default from `true` to `false` across `KernelSUApplication.kt`, `ParasiteService.kt`, `HydraFeatureScreen.kt`, and `HydraStealthCenter.kt`, preventing port `127.0.0.1:38214` and its foreground notification from starting automatically on fresh installs.
- **Jailbreak Mode Rescue Shield Guard (`rescue.rs` + `HydraRescueCard.kt`)**: Added `if !dry_run && ksucalls::is_late_load()` refusal guard in `rescue::restore_auto()` to block accidental `boot`/`init_boot` flashing or `bootctl set-active-boot-slot` calls via CLI in jailbreak mode, and added a neutral read-only notice banner in `HydraRescueCard.kt`.

## v2.16 (versionCode: 40216) — 2026-12-27

### Added & Changed
- **Upstream KernelSU Magica Kernel Elevation (`Beta`)**:
  - Ported upstream `tiann/KernelSU` Magica (`AppZygotePreload`, `MagicaService`, `BootCompletedReceiver`) and `ksud late-load --magica` / `--post-magica` (new `userspace/ksud/src/magica.rs` with `adb_client` loopback ADB root). No CVE exploits are included; works only when SELinux is already `Permissive`, loads `kernelsu.ko` into memory, restores ADB properties, and restarts Manager (reverts on full reboot).
  - Added `manager/app/src/main/cpp/logging.h` (no `<string>` for `-DANDROID_STL=none`), JNI bridge `Java_com_rifsxd_ksunext_magica_AppZygotePreload_forkDontCareAndExecKsud` in `jni.cc`, manifest registrations (`useAppZygote="true"`, `isolatedProcess="true"`, `enabled="false"` receiver), and R8 keep rule in `proguard-rules.pro`.
  - Added `HydraMagicaBetaCard` under `HydraCategory.EXT` in `HydraFeatureScreen`, a conditional Permissive quick-start card in `Home.kt`, and `Auto Magica on boot (Beta)` switch (default OFF) in `Settings.kt`.
  - Updated `SELinuxChecker.kt` to detect raw SELinux state via unprivileged `sh` (`getenforce`), hid boot-flash LKM update prompts in late-load mode, and added reboot root-loss confirmation for non-soft reboots in late-load mode.
  - Added bilingual EN/`zh-rCN` strings and `check_v216_magica_beta()` in `scripts/regression_check.py`.

## v2.15 (versionCode: 40215) — 2026-12-26

### Fixed & Changed
- **Fixed SUSFS LKM Load Freeze (`pathhide.c` + `susfsd.rs` + `Settings.kt` + `KsuCli.kt`)**:
  - Marked all four `pathhide.c` syscall handlers `__nocfi` and added `pathhide_susfs_lkm_active()` to skip patching `sys_call_table` while `susfs_guard_lkm` is active.
  - Disarmed `FeatureId::HydraPathhide` before loading `susfs_guard_lkm.ko`, switched `susfsd.rs` to kernel-assisted symbol lookup (`ksucalls::lookup_symbols`) on UAPI >= 6 with `/proc/kallsyms` fallback, and skipped SUSFS `avc_spoof` when built-in KernelSU `FeatureId::AvcSpoof` (`10003`) is already active.
  - Dismissed `SusfsLoadBottomSheet` before opening the KMI picker dialog, added 25s bounded timeout and detailed error reporting, and fixed root shell leaks in `isSusfsGuardLkmLoaded()` and `getSusfsAutoLoadEnabled()`.
- **Fixed Soft-Reboot Freeze (`init_event.rs` + `soft_reboot.rs` + `KsuCli.kt` + `Home.kt`)**:
  - Added `on_post_fs_data_soft_reboot()` skipping rescue boot-failure counting, bootlog capture, driver autoload, and stealth/KPM boot replay during emulated soft reboot.
  - Resolved `/system/bin/stop` and `/system/bin/start` and added a 90s timeout to `rp.wait("sys.boot_completed", ...)`.
  - Detached `soft-reboot` via `nohup` in `KsuCli.kt`, moved all `reboot(...)` calls onto `Dispatchers.IO` (`Home.kt`, `Module.kt`, `BackupRestore.kt`), and separated `reboot_soft` from `reboot_userspace`.
- **Categorized Hydra Feature Center & UI Fixes (`HydraFeatureScreen.kt` + `HydraRescueCard.kt` + `HydraCommunityExt.kt`)**:
  - Organized `HydraFeatureScreen` into 4 neutral monochrome categories (`Stealth`, `Control`, `Rescue`, `Extensions`) with a direct Backup & Restore shortcut card.
  - Fixed blank-token URL copying/opening via `ensureHydraToken()`, transparent switch styling and optimistic updates with busy guard in `HydraRescueCard`, and equal-width ellipsized preset action buttons in `HydraCommunityExt`.

## v2.14 (versionCode: 40214) — 2026-12-26

### Added & Changed
- **Scenario-Based Stealth Presets (`HydraScenarioCard.kt`)**: Added three reversible presets (`Banking and Payment`, `Competitive Gaming`, `Balanced Daily`) in `HydraFeatureScreen` that coordinate kernel `uname`/`pathhide`, `SUSFS` (`hideMounts`, `avcSpoof`, `syncProps`, `autoAdapt`), and automatic `umountModules = true` isolation for detected installed target apps without revoking already-granted root apps, with automatic pre-apply snapshot and one-tap rollback.
- **Hydra Complete Config Backup & Migration (`BackupRestore.kt`)**: Added SHA-256-verified `hydrasu-config-bundle-v1` (`.tar.gz`) export and restore covering `/data/adb/hydra/` configs (excluding large `.img`/`.bin`/`.bak` files, optional console `token` toggle) and `/data/adb/ksu/profile/templates/`, with path-traversal rejection, manifest verification via `SuFile`, and immediate kernel/SUSFS live reload.
- **Dual Console Alignment (`ParasiteService.kt` + `Standalone Console v3.5`)**: Unified `/api/rescue`, `/api/rescue/backup`, and `/api/rescue/log` routes across Parasite Workbench and Standalone Console (`HydraSU_Standalone_Console_v3.5.zip`), added a compact Rescue Shield status card in `www/a/app.js`, and bumped `window.hydra` version to `2.14`.
- **CI Pipeline Hardening (`.github/workflows/ksud.yml`)**: Added `continue-on-error: ${{ inputs.os == 'macos-latest' }}` inside `ksud.yml` so transient macOS desktop runner queues or cancellations do not block Android/LKM/Manager CI runs.
- **Official GitHub Release `v2.14` & Extended Regression Checks**: Added matching EN/`zh-rCN` strings, extended `scripts/regression_check.py` with live `/rescue` and `/rescue/log` CGI tests plus `v2.14` contract assertions, re-signed the release APK with the official `xxksu.keystore` (`size: 0x307`), bundled all 16 GKI KMI `.ko` modules into `HydraSU_v2.14_LKM_all_kmi.zip`, and published official GitHub Release `v2.14`.

## v2.13 (versionCode: 40213) — 2026-12-19

### Added & Changed
- **Hydra Rescue Shield (Kernel Feature `10006` + `ksud rescue`)**:
  - Added `KSU_FEATURE_HYDRA_RESCUE = 10006` with an 8-second sliding-window hardware key-combo state machine (default `6x Volume Down` within 8s, optional `4x alternating VolUp/VolDown`; `3–5x` Volume Down remains Safe Mode).
  - Kept `input_event` kprobe active through second-screen `bootanim` by moving `ksu_stop_input_hook_runtime()` from `on_post_fs_data()` to `on_boot_completed()`, and removed early hook stops from `ksu_handle_input_handle_event()` and `ksu_is_safe_mode()`.
  - Added `ksud rescue` (`backup-slots`, `export`, `status`, `config`, `restore`, `watch`) with clean-stock detection, golden-stock overwrite guard, `ANDROID!` + SHA-256 + `BLKGETSIZE64` atomic rollback verification, module auto-disable, A/B slot fallback via `bootctl`, PC Fastboot rescue script export (`.bat` + `.sh` + `manifest.json`), and optional consecutive boot-failure keyless auto-rescue (default OFF).
  - Added `HydraRescueShieldCard` in `HydraFeatureScreen`, rescue banner in `Install.kt`, and post-patch backup/Fastboot summary card in `Flash.kt` (including non-root `SelectFile` local original image archiving).
- **Settings Stability & Backstack Fix**: Fixed `SettingScreen` tab-return trap by disabling stale nested-state restoration on the Settings tab and using tab-switching navigation flags on the Hydra entry card; moved `rootAvailable()`, `getSelinuxEnforce()`, and `getFeatureStatus()` calls onto `Dispatchers.IO` with `runCatching` guards and wrapped `Natives.*` reads; switched `getFeatureStatus()`/`readFeatureValue()` to `withNewRootShell` to prevent shell leaks.
- **100% Simplified Chinese Localization**: Translated all 65 remaining untranslated English strings in `values-zh-rCN/strings.xml`, added `hydra_settings_entry_*` keys, and updated `issue_report_github_link` (`HydraKernelo/HydraSU/issues`) and `issue_report_telegram_link` (`https://t.me/hydrasuchat`).
- **Official Release Signing & Multi-Chat Broadcast**: Re-signed release APKs with the official `xxksu.keystore` (`v1+v2`, v3 disabled, `size: 0x307`); upgraded `scripts/notify_release.py` to support comma-separated Telegram targets (`@hydrasuchat`, `@hydrasuzzz`) with `file_id` reuse and Windows Schannel TLS fallback.

## v2.12 (versionCode: 40212) — 2026-12-18

### Added & Changed
- **Full EN / zh-rCN i18n Extraction**: Extracted hardcoded Chinese UI copy in `HydraFeatureScreen.kt`, `HydraCommunityExt.kt`, and core titles/subtitles in `HydraStealthCenter.kt` into synchronized `values/strings.xml` and `values-zh-rCN/strings.xml` resources.
- **Pre-Flash Module Safety Audit**: Added `ZipUtils.inspectModuleZip` and `PreFlashSafetyDialog` in `Module.kt` to parse `module.prop`, surface capability badges (`WebUI`, `Hydra Stealth`, `Zygisk`, `System Overlay`, `Metamodule`), warn on missing `module.prop`, flag active `metamodule` conflicts, and indicate existing module overwrites before launching `FlashScreen`.
- **3 Built-in App Profile Security Presets**: Added one-click preset templates (`hydrasu.minimal_shell`, `hydrasu.scoped_debug`, `hydrasu.isolated_net`) in `Template.kt` with bilingual locale metadata and top-menu restore support.
- **Automated Regression Suite**: Added `scripts/regression_check.py` testing Standalone Console v3.4 archive syntax (`sh -n`), simulated CGI routing (`ping`, 403 rejection, `/status`, `/modules`, `/modweb` shim injection), `community/demo-module`, synthetic `.kpm` ELF64 parser boundary cases, and EN/zh-rCN string parity.
- **Release Broadcast Pipeline**: Added `scripts/notify_release.py`, `.github/workflows/notify-release.yml`, `release.yml` notify job, and `docs/NOTIFY_SETUP.md` for automated Telegram Channel and NapCatQQ OneBot v11 release notifications.
- **Community Catalog & Developer Docs**: Added `community/stealth-presets.json`, `community/device-matrix.json`, `community/hydra-module-guide.md`, `CHANGELOG.md`, and `CONTRIBUTING.md`.

## v2.11 (versionCode: 40211) — 2026-12-17

### Added & Changed
- **SUSFS & resetprop Consistency Interlock**: Added `ksud susfs sync-props` and `auto-cmdline` to align `ro.boot.*` Verified Boot properties with spoofed kernel parameters.
- **Zero-Config Module Auto-Adapt**: Added `ksud susfs auto-adapt` scanning enabled modules for `hydra_stealth.conf` and `zygisk/*.so`, auto-cleaning rules upon disable/uninstall, and surfacing active metamodule conflict hints.
- **WebUI Compatibility Shim (`Standalone Console v3.4` + `ParasiteService.kt`)**: Automatically injects `window.__7K_BASE__`, `window.__7K_MODULE__`, `window.hydra`, and `/a/modbridge.js` into `/modweb/*.html`.
- **Community Presets, Diagnostics & Repo Mirror**: Added sanitized stealth preset JSON export/import/URL subscription with automatic rollback backup, one-tap sanitized Markdown diagnostics report, and optional mirror prefix in `ModuleRepo.kt`.
- **KPM (Beta) Staging & SuperCall Manager**: Added `ksud kpm` ELF64 `.kpm.info` metadata parser, `/data/adb/hydra/kpm/` staging, safe-mode-aware autoload toggle, and `HydraKpmBetaCard`.
- **Neutral Monochrome Assets & Demo Module**: Added `community/demo-module/` and refreshed the 3 launcher disguise icons plus website OG/Hero visuals.

## v2.10 (versionCode: 40210) — 2026-12-16

- Integrated full `ksud susfs` userspace control subcommands (`hide-mounts`, `log`, `avc-spoof`, `spoof-cmdline`, `set-uname`, `add-path`, `remove-path`, `add-map`, `remove-map`, `apply`, `status`, boot replay) and wired `HydraSusfsStealthCard` into `HydraFeatureScreen`.
- Added APK artifact naming `"HydraSU_${managerVersionName}_${managerVersionCode}-$name.apk"`.

## v2.09 (versionCode: 40209)

- Rewrote `ParasiteService.kt` streaming multipart handling and ksud module controls, updated standalone console `/apps` and `/modweb/` routing, and split Hydra stealth features into the dedicated 5th bottom tab (`HydraFeatureScreen`).

## v2.04 – v2.08

- Pure LKM full 8-target GKI 2.0 coverage (`android12-5.10` to `android17-6.18`), instant ioctl `10004` (`hydra_uname`) / `10005` (`hydra_pathhide`), ARM64 fixmap `ksu_patch_text`, `ksu_cred` direct config reading without SELinux Fix, stealth health diagnostics, quiet inspection mode, dual browser console modes, and native Liquid Glass UI.
