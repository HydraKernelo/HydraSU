# Changelog

All notable changes to HydraSU are documented in this file.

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
