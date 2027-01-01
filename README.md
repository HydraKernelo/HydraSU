<div align="center">

<img src="docs/assets/og-banner.png" alt="HydraSU Banner" width="760">

# HydraSU

**Stealth-oriented Android GKI 2.0 LKM root manager with managerless browser control, A/B dual-slot rescue shield, and batch stealth governance.**

**English** | [简体中文](README_ZH.md)

[![Latest Release](https://img.shields.io/github/v/release/HydraKernelo/HydraSU?label=Release&color=222222)](https://github.com/HydraKernelo/HydraSU/releases/latest)
[![Website](https://img.shields.io/badge/Website-hydrasu.bot.cd-222222)](https://hydrasu.bot.cd/)
[![Telegram](https://img.shields.io/badge/Telegram-%40hydrasuzzz-222222)](https://t.me/hydrasuzzz)
[![QQ Group](https://img.shields.io/badge/QQ%20Group-1125691496-222222)](https://hydrasu.bot.cd/)
[![License](https://img.shields.io/badge/License-GPL--3.0-222222)](LICENSE)

[Official Website](https://hydrasu.bot.cd/) · [Releases](https://github.com/HydraKernelo/HydraSU/releases) · [Migration Guide](docs/MIGRATION.md) · [Module Guide](community/hydra-module-guide.md) · [Device Report](https://github.com/HydraKernelo/HydraSU/issues/new?template=device_report.yml) · [Changelog](CHANGELOG.md)

</div>

> Current stable release: **`v2.19`** (`versionCode: 40219`, branch `dev`) · Free, open source, zero ads, zero telemetry, GPL-3.0.
>
> Evolved from KernelSU-Next with an independent stealth, rescue, and managerless console architecture built strictly for pure GKI 2.0 LKM deployment (no custom kernel compilation required).

---

## Why HydraSU (3 Signature Capabilities)

### 1. Uninstall the Manager and Keep Full Root Control
HydraSU hosts two mutually exclusive local web consoles on `127.0.0.1:38214` (protected by a root-only 32-char token inside `/data/adb/hydra/token`):
- **Parasite Workbench**: Runs inside the Manager process (default OFF until manually enabled) for convenient daily PWA access.
- **Managerless Mode (`AutoStart v2.5` + `Standalone Console v3.7`)**: After flashing the bundled modules via the 4-step wizard and saving your token URL, you can **uninstall the Manager APK completely** and continue managing Root allowlists, modules, WebUI (`modbridge.js` auto-shim), declarative `hydra_card.json` cards, scenario presets, and rescue backups straight from any local browser.

### 2. A/B Dual-Slot Rescue Shield (Confidence for Daily Drivers)
- **Clean Stock Backup**: Automatically archives clean stock `boot` / `init_boot` images across A/B slots during Direct Install, OTA, or local image patching, guarded against overwriting golden stock backups.
- **Hardware Key Rescue (`KSU_FEATURE_HYDRA_RESCUE = 10006`)**: Keeps the `input_event` hook active through second-screen `bootanim`. Pressing `Volume Down` **6 times within 8 seconds** verifies integrity (`ANDROID!` + SHA-256 + `BLKGETSIZE64`), rolls back stock images, and disables modules automatically (`3-5` presses remain Safe Mode).
- **PC Fastboot Export**: Exports a ready-to-run `rescue_fastboot_win.bat` / `rescue_fastboot.sh` bundle alongside `manifest.json` under `Download/HydraSU_Backups/`.
- **Jailbreak Read-Only Guard**: In memory-only `late-load` mode, backup and export stay read-only while automatic partition flashing is blocked to protect locked bootloaders.

### 3. Out-of-the-Box Stealth & Batch Governance
- **0-Second Kernel Hide**: Native ioctl toggles `hydra_uname` (`10004`) and `hydra_pathhide` (`10005`), ARM64 fixmap `ksu_patch_text` `/proc/version` sync, module self-hide, silent `dmesg`, and `ksu_cred` direct config reading (no `SELinux Fix` module needed on `v2.06+`).
- **SUSFS LKM `v2.3.0` + Consistency Interlock**: Built-in `susfs_guard_lkm.ko` across all 8 KMI targets with `hide-mounts`, `avc-spoof`, `resetprop` `ro.boot.*` alignment, and zero-config module `auto-adapt` cleanup.
- **Batch Sensitive App Audit v2 & Quiet Mode Tile**: One-tap batch scanning across banking, payment, gaming, and detector apps, safe one-tap `umountModules` isolation for non-root apps only, plain-text diagnostic report export, and an Android 7.0+ **Quick Settings Quiet Mode tile** (`HydraQuietTileService`).
- **Declarative Module Extensions (`hydra_card.json`)**: Modules drop a single JSON file to render native status/action cards in the Manager, Parasite Workbench, and Standalone Console `v3.7` simultaneously, with server-side command lookup and an in-app JSON validator.

---

## How HydraSU Compares

| Dimension | HydraSU | KernelSU | KernelSU-Next | SukiSU Nova |
|---|---|---|---|---|
| Primary Target | GKI 2.0 pure LKM (zero compile) | GKI 2.0 official baseline | GKI 2.0 enhanced baseline | GKI 2.0 + non-GKI backports |
| Managerless Browser Control | Built-in (`Standalone Console v3.7`) | No | No | No |
| A/B Dual-Slot Key Rescue | Built-in (`6x VolDown` + Fastboot pack) | Safe Mode only | Safe Mode only | Safe Mode only |
| 0s Kernel Hide & Batch Audit | Built-in (`10004`/`10005` + Batch v2) | Manual modules | Partial | Built-in extension center |
| Quick Settings Quiet Tile | Built-in (`HydraQuietTileService`) | No | No | No |
| Declarative Module Cards | `hydra_card.json` (3-way parity) | WebUI only | WebUI only | WebUI / KPM |
| Legacy Non-GKI (4.14 / 3.x) | Not targeted | Not targeted | Not targeted | Yes (manual kernel build) |

All projects above serve different needs. If you need legacy 4.x/3.x manual kernel compilation or heavy built-in customization, consider SukiSU Nova; if you want upstream minimalism, consider KernelSU or KernelSU-Next; if you want pure GKI 2.0 LKM portability, post-uninstall browser control, and dual-slot rescue safety, HydraSU is built for that workflow.

---

## GKI 2.0 KMI Coverage

Every Release embeds all 8 KMI drivers inside the Manager APK and publishes a standalone archive (`HydraSU_v2.19_LKM_all_kmi.zip`, 16 `.ko` files including `kernelsu.ko` and `susfs_guard_lkm.ko`).

| Android | Kernel KMI | LKM Module | SUSFS Guard LKM | Status |
|---|---|---|---|---|
| Android 12 | `android12-5.10` | Embedded + Release `.ko` | Embedded + Release `.ko` | Supported |
| Android 13 | `android13-5.10` | Embedded + Release `.ko` | Embedded + Release `.ko` | Supported |
| Android 13 | `android13-5.15` | Embedded + Release `.ko` | Embedded + Release `.ko` | Supported |
| Android 14 | `android14-5.15` | Embedded + Release `.ko` | Embedded + Release `.ko` | Supported |
| Android 14 | `android14-6.1` | Embedded + Release `.ko` | Embedded + Release `.ko` | Supported |
| Android 15 | `android15-6.6` | Embedded + Release `.ko` | Embedded + Release `.ko` | Supported |
| Android 16 | `android16-6.12` | Embedded + Release `.ko` | Embedded + Release `.ko` | Supported |
| Android 17 | `android17-6.18` | Embedded + Release `.ko` | Embedded + Release `.ko` | Supported |

Manager ABIs: `arm64-v8a`, `x86_64`, `riscv64`.

---

## Quick Start & Lossless Migration

### Fresh Install
1. Download `HydraSU_2.19_40219-release.apk` from [hydrasu.bot.cd](https://hydrasu.bot.cd/) or [Releases](https://github.com/HydraKernelo/HydraSU/releases/latest).
2. Extract your matching stock `boot.img` or `init_boot.img`, patch it inside **Home -> Install -> Select and patch a file**, test with `fastboot boot`, then flash permanently.
3. Reboot and open the **Hydra** tab to run the stealth health check and verify your Rescue Shield backup.

### Migrate from KernelSU / KernelSU-Next in 3 Steps
Existing `/data/adb/modules` stay intact. See the full guide in [docs/MIGRATION.md](docs/MIGRATION.md):
1. Back up your stock `boot`/`init_boot` image and optionally export your current module list.
2. Install the official `0x307`-signed HydraSU APK and run **Home -> Install -> Direct Install**.
3. Reboot once, confirm `hydra_uname` / `hydra_pathhide` readiness, and verify your first A/B backup under **Hydra -> Rescue**.

---

## Official Signature Verification

All official HydraSU APKs are signed with a fixed v1 + v2 keystore (v3 disabled):

- **Package ID**: `io.hydra.kernel`
- **Signature Size**: `0x307`
- **Certificate SHA-256**: `5fab9586f7ec077701103949ecb4c24819e3f9e5648e9d5b54600069fa9292b7`

Transparent builds are produced via GitHub Actions (`Build Manager CI`).

---

## Community & Verified Devices

- **Website**: https://hydrasu.bot.cd/
- **Telegram Channel**: https://t.me/hydrasuzzz
- **Telegram Group**: https://t.me/hydrasuchat
- **QQ Group**: `1125691496`
- **Submit Your Device**: Running HydraSU stably on your phone? Submit a short report via the [Verified Device Report form](https://github.com/HydraKernelo/HydraSU/issues/new?template=device_report.yml) to appear on the official compatibility list and credits page.

---

## Build from Source

```bash
git clone https://github.com/HydraKernelo/HydraSU.git
cd HydraSU
git checkout dev
cd manager && ./gradlew :app:assembleRelease
```

Full 8-target KMI `.ko` compilation, `ksud`, `ksuinit`, and Manager artifacts are built automatically in `.github/workflows/build-manager-ci.yml`.

---

## Credits & License

- Built on [KernelSU-Next](https://github.com/KernelSU-Next/KernelSU-Next) and [tiann/KernelSU](https://github.com/tiann/KernelSU).
- Path hiding design references [LyraVoid/FolkPatch](https://github.com/LyraVoid/FolkPatch); browser console interaction references 7kimi.
- Official domain `hydrasu.bot.cd` provided by DNSHE.
- Licensed under [GPL-3.0](LICENSE).
