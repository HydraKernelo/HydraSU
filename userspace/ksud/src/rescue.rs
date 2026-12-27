//! HydraSU v2.13 Rescue Shield:
//! - Dual-slot A/B stock boot / init_boot backup with dirty-image overwrite guard
//! - PC Fastboot emergency rescue bundle export (.bat + .sh + manifest.json)
//! - Hardware key-combo auto-rescue watcher (kernel feature 10006 + /dev/input fallback)
//! - Optional consecutive boot-failure keyless auto-rescue
//! - Atomic rollback verification (`ANDROID!` magic, SHA-256, BLKGETSIZE64) & A/B slot fallback

use std::fmt::Write as _;
use std::fs::{self, File, OpenOptions};
use std::io::{self, Read, Seek, SeekFrom, Write};
use std::os::fd::AsRawFd;
use std::os::unix::fs::PermissionsExt;
use std::path::{Path, PathBuf};
use std::process::{Command, Stdio};
use std::thread;
use std::time::{Duration, Instant};

use anyhow::{Context, Result, anyhow, bail, ensure};
use chrono::Utc;
use log::{info, warn};
use serde::{Deserialize, Serialize};

use crate::assets::BOOTCTL_PATH;
use crate::boot_patch;
use crate::defs;
use crate::feature_id::FeatureId;
use crate::ksucalls;
use crate::utils;

const RESCUE_DIR: &str = "/data/adb/hydra/rescue";
const STOCK_DIR: &str = "/data/adb/hydra/rescue/stock";
const MANIFEST_PATH: &str = "/data/adb/hydra/rescue/stock/manifest.json";
const CONFIG_PATH: &str = "/data/adb/hydra/rescue/config.json";
const BOOT_ATTEMPTS_PATH: &str = "/data/adb/hydra/rescue/boot_attempts";
const LAST_RESCUE_LOG: &str = "/data/adb/hydra/rescue/last_rescue.log";
const LAST_EXPORT_PATH: &str = "/data/adb/hydra/rescue/last_export_dir";
const WATCH_PID_PATH: &str = "/data/adb/hydra/rescue/watch.pid";
const SDCARD_EXPORT_ROOT: &str = "/sdcard/Download/HydraSU_Backups";

const BOOT_MAGIC: &[u8; 8] = b"ANDROID!";
const MIN_BOOT_IMAGE_BYTES: u64 = 4096;
const COPY_BUF_SIZE: usize = 4 * 1024 * 1024;
const RESCUE_WINDOW: Duration = Duration::from_secs(8);
const WATCH_TIMEOUT: Duration = Duration::from_secs(180);
const WATCH_POLL_MS: u64 = 250;

const MODE_VOLDOWN_6X: &str = "voldown_6x";
const MODE_ALT_VOL_4X: &str = "alt_vol_4x";
const MODE_DISABLED: &str = "disabled";

const FEATURE_MODE_VOLDOWN_6X: u64 = 0;
const FEATURE_MODE_ALT_4X: u64 = 1;
const FEATURE_MODE_DISABLED: u64 = 2;
const FEATURE_CMD_RESET: u64 = 0xFF;

const EV_KEY: u16 = 0x01;
const KEY_VOLUMEDOWN: u16 = 114;
const KEY_VOLUMEUP: u16 = 115;

// Linux _IOR(0x12, 114, size_t) on 64-bit Android (aarch64 / x86_64 / riscv64)
const BLKGETSIZE64: libc::c_int = 0x8008_1272_u32 as libc::c_int;

#[derive(Debug, Clone, Serialize, Deserialize)]
pub struct RescueConfig {
    pub trigger_mode: String,
    pub bootloop_guard: bool,
    pub bootloop_threshold: u32,
    pub disable_modules_on_rescue: bool,
}

impl Default for RescueConfig {
    fn default() -> Self {
        Self {
            trigger_mode: MODE_VOLDOWN_6X.to_string(),
            bootloop_guard: false,
            bootloop_threshold: 3,
            disable_modules_on_rescue: true,
        }
    }
}

#[derive(Debug, Clone, Serialize, Deserialize)]
pub struct BackupPartitionEntry {
    pub partition: String,
    pub slot: String,
    pub block_device: String,
    pub file_name: String,
    pub size_bytes: u64,
    pub sha256: String,
    pub is_clean_stock: bool,
    pub backed_up_at: String,
}

#[derive(Debug, Clone, Serialize, Deserialize)]
pub struct BackupManifest {
    pub schema_version: u32,
    pub device: String,
    pub model: String,
    pub build_fingerprint: String,
    pub kmi: String,
    pub is_ab: bool,
    pub active_slot_at_backup: String,
    pub updated_at: String,
    pub partitions: Vec<BackupPartitionEntry>,
}

fn ensure_rescue_dirs() -> Result<()> {
    utils::ensure_dir_exists(Path::new(RESCUE_DIR))?;
    utils::ensure_dir_exists(Path::new(STOCK_DIR))?;
    Ok(())
}

fn atomic_write_bytes(path: &Path, content: &[u8]) -> Result<()> {
    if let Some(parent) = path.parent() {
        utils::ensure_dir_exists(parent)?;
    }
    let tmp = path.with_extension("tmp");
    let mut f = OpenOptions::new()
        .create(true)
        .truncate(true)
        .write(true)
        .open(&tmp)
        .with_context(|| format!("create temp file {}", tmp.display()))?;
    f.write_all(content)?;
    f.sync_all()?;
    drop(f);
    fs::rename(&tmp, path).with_context(|| format!("rename {} -> {}", tmp.display(), path.display()))?;
    Ok(())
}

pub fn load_config() -> RescueConfig {
    let Ok(raw) = fs::read_to_string(CONFIG_PATH) else {
        return RescueConfig::default();
    };
    let mut cfg: RescueConfig = serde_json::from_str(&raw).unwrap_or_default();
    if !matches!(
        cfg.trigger_mode.as_str(),
        MODE_VOLDOWN_6X | MODE_ALT_VOL_4X | MODE_DISABLED
    ) {
        cfg.trigger_mode = MODE_VOLDOWN_6X.to_string();
    }
    cfg.bootloop_threshold = cfg.bootloop_threshold.clamp(2, 10);
    cfg
}

fn save_config(cfg: &RescueConfig) -> Result<()> {
    ensure_rescue_dirs()?;
    let json = serde_json::to_string_pretty(cfg)?;
    atomic_write_bytes(Path::new(CONFIG_PATH), json.as_bytes())
}

fn mode_to_kernel_value(mode: &str) -> u64 {
    match mode {
        MODE_ALT_VOL_4X => FEATURE_MODE_ALT_4X,
        MODE_DISABLED => FEATURE_MODE_DISABLED,
        _ => FEATURE_MODE_VOLDOWN_6X,
    }
}

fn sync_mode_to_kernel(mode: &str) {
    let val = mode_to_kernel_value(mode);
    if let Err(e) = ksucalls::set_feature(FeatureId::HydraRescue as u32, val) {
        info!("Hydra Rescue kernel feature sync skipped: {e}");
    }
}

fn parse_bool_flag(raw: &str) -> Result<bool> {
    match raw.trim().to_ascii_lowercase().as_str() {
        "1" | "on" | "true" | "yes" | "enable" | "enabled" => Ok(true),
        "0" | "off" | "false" | "no" | "disable" | "disabled" => Ok(false),
        other => bail!("Invalid boolean value: {other}"),
    }
}

fn load_manifest() -> Option<BackupManifest> {
    let raw = fs::read_to_string(MANIFEST_PATH).ok()?;
    serde_json::from_str(&raw).ok()
}

fn save_manifest(manifest: &BackupManifest) -> Result<()> {
    ensure_rescue_dirs()?;
    let json = serde_json::to_string_pretty(manifest)?;
    atomic_write_bytes(Path::new(MANIFEST_PATH), json.as_bytes())
}

fn is_ab_device() -> bool {
    utils::getprop("ro.build.ab_update")
        .is_some_and(|v| v.trim().eq_ignore_ascii_case("true"))
}

fn has_boot_magic(path: &Path) -> Result<bool> {
    let mut f = File::open(path).with_context(|| format!("open {}", path.display()))?;
    let mut magic = [0u8; 8];
    let n = f.read(&mut magic)?;
    Ok(n == 8 && &magic == BOOT_MAGIC)
}

fn compute_sha256(path: &Path) -> Result<String> {
    sha256::try_digest(path)
        .map(|s| s.to_ascii_lowercase())
        .with_context(|| format!("compute sha256 for {}", path.display()))
}

fn verify_boot_image(path: &Path, expected_sha256: &str) -> Result<u64> {
    ensure!(path.is_file(), "backup image missing: {}", path.display());
    let size = fs::metadata(path)?.len();
    ensure!(
        size >= MIN_BOOT_IMAGE_BYTES,
        "backup image too small ({size} bytes): {}",
        path.display()
    );
    ensure!(
        has_boot_magic(path)?,
        "invalid ANDROID! boot image magic: {}",
        path.display()
    );
    if !expected_sha256.is_empty() {
        let actual = compute_sha256(path)?;
        ensure!(
            actual.eq_ignore_ascii_case(expected_sha256),
            "SHA-256 mismatch for {} (expected {expected_sha256}, got {actual})",
            path.display()
        );
    }
    Ok(size)
}

fn get_block_device_size(dev: &Path) -> Result<u64> {
    let mut f = OpenOptions::new()
        .read(true)
        .open(dev)
        .with_context(|| format!("open block device {}", dev.display()))?;
    let mut size: u64 = 0;
    // SAFETY: Valid open fd and stack pointer to u64 for BLKGETSIZE64.
    let rc = unsafe { libc::ioctl(f.as_raw_fd(), BLKGETSIZE64, &raw mut size) };
    if rc == 0 && size > 0 {
        return Ok(size);
    }
    let fallback = f.seek(SeekFrom::End(0))?;
    ensure!(fallback > 0, "cannot determine size of {}", dev.display());
    Ok(fallback)
}

fn copy_file_buffered(src: &Path, dst: &Path) -> Result<u64> {
    let mut reader = OpenOptions::new()
        .read(true)
        .open(src)
        .with_context(|| format!("open source {}", src.display()))?;
    let mut writer = OpenOptions::new()
        .create(true)
        .truncate(true)
        .write(true)
        .open(dst)
        .with_context(|| format!("open destination {}", dst.display()))?;

    let mut buf = vec![0u8; COPY_BUF_SIZE];
    let mut total: u64 = 0;
    loop {
        let n = reader.read(&mut buf)?;
        if n == 0 {
            break;
        }
        writer.write_all(&buf[..n])?;
        total += n as u64;
    }
    writer.sync_all()?;
    Ok(total)
}

fn slot_of_partition(partition: &str) -> String {
    if partition.ends_with("_a") {
        "_a".to_string()
    } else if partition.ends_with("_b") {
        "_b".to_string()
    } else {
        String::new()
    }
}

fn sanitize_device_name(raw: &str) -> String {
    let cleaned: String = raw
        .trim()
        .chars()
        .map(|c| {
            if c.is_ascii_alphanumeric() || c == '-' || c == '_' {
                c
            } else {
                '_'
            }
        })
        .collect();
    if cleaned.is_empty() {
        "device".to_string()
    } else {
        cleaned
    }
}

fn candidate_partitions(is_ab: bool) -> Vec<&'static str> {
    if is_ab {
        vec!["boot_a", "boot_b", "init_boot_a", "init_boot_b"]
    } else {
        vec!["boot", "init_boot"]
    }
}

fn build_fastboot_bat(entries: &[BackupPartitionEntry], manifest: &BackupManifest) -> String {
    let mut out = String::new();
    out.push_str("@echo off\r\n");
    out.push_str("setlocal\r\n");
    out.push_str("echo ==========================================\r\n");
    let _ = write!(
        out,
        "echo HydraSU Rescue Shield - Fastboot Restore ({})\r\n",
        manifest.device
    );
    let slot_label = if manifest.active_slot_at_backup.is_empty() {
        "non-ab"
    } else {
        manifest.active_slot_at_backup.as_str()
    };
    let _ = write!(out, "echo Active slot at backup: {slot_label}\r\n");
    out.push_str("echo ==========================================\r\n");
    out.push_str("cd /d \"%~dp0\"\r\n");
    out.push_str("echo Checking fastboot connection...\r\n");
    out.push_str("fastboot devices\r\n");
    out.push_str("echo.\r\n");
    out.push_str("echo Press any key to restore backed-up stock images, or Ctrl+C to cancel.\r\n");
    out.push_str("pause >nul\r\n");
    for entry in entries {
        if entry.is_clean_stock {
            let _ = write!(
                out,
                "if exist \"{}\" fastboot flash {} \"{}\"\r\n",
                entry.file_name, entry.partition, entry.file_name
            );
        }
    }
    out.push_str("echo.\r\n");
    out.push_str("echo Restore complete. Rebooting device...\r\n");
    out.push_str("fastboot reboot\r\n");
    out.push_str("pause\r\n");
    out
}

fn build_fastboot_sh(entries: &[BackupPartitionEntry], manifest: &BackupManifest) -> String {
    let mut out = String::new();
    out.push_str("#!/usr/bin/env sh\n");
    out.push_str("set -eu\n");
    out.push_str("SCRIPT_DIR=\"$(CDPATH= cd -- \"$(dirname -- \"$0\")\" && pwd)\"\n");
    out.push_str("cd \"$SCRIPT_DIR\"\n");
    let _ = writeln!(
        out,
        "echo \"HydraSU Rescue Shield - Fastboot Restore ({})\"",
        manifest.device
    );
    out.push_str("fastboot devices\n");
    for entry in entries {
        if entry.is_clean_stock {
            let _ = writeln!(
                out,
                "if [ -f \"{}\" ]; then fastboot flash {} \"{}\"; fi",
                entry.file_name, entry.partition, entry.file_name
            );
        }
    }
    out.push_str("echo \"Restore complete. Rebooting device...\"\n");
    out.push_str("fastboot reboot\n");
    out
}

pub fn export_pc_bundle() -> Result<PathBuf> {
    let manifest = load_manifest()
        .ok_or_else(|| anyhow!("No backup manifest found. Run backup-slots first."))?;
    let ts = Utc::now().format("%Y%m%d_%H%M%S");
    let dev = sanitize_device_name(&manifest.device);
    let export_dir = PathBuf::from(SDCARD_EXPORT_ROOT).join(format!("{ts}_{dev}"));
    utils::ensure_dir_exists(&export_dir)?;

    let mut copied: Vec<BackupPartitionEntry> = Vec::new();
    for entry in &manifest.partitions {
        let src = Path::new(STOCK_DIR).join(&entry.file_name);
        if !src.is_file() {
            continue;
        }
        let dst = export_dir.join(&entry.file_name);
        let _ = copy_file_buffered(&src, &dst)?;
        copied.push(entry.clone());
    }

    ensure!(
        !copied.is_empty(),
        "No stock backup image files exist in {STOCK_DIR}"
    );

    let manifest_json = serde_json::to_string_pretty(&manifest)?;
    fs::write(export_dir.join("manifest.json"), manifest_json)?;

    let bat = build_fastboot_bat(&copied, &manifest);
    fs::write(export_dir.join("rescue_fastboot_win.bat"), bat)?;

    let sh_path = export_dir.join("rescue_fastboot.sh");
    let sh = build_fastboot_sh(&copied, &manifest);
    fs::write(&sh_path, sh)?;
    let _ = fs::set_permissions(&sh_path, fs::Permissions::from_mode(0o755));

    let dir_str = export_dir.display().to_string();
    let _ = atomic_write_bytes(Path::new(LAST_EXPORT_PATH), dir_str.as_bytes());
    println!("[Hydra Rescue] Exported PC rescue bundle: {dir_str}");
    Ok(export_dir)
}

pub fn backup_slots(export_sdcard: bool, force: bool) -> Result<String> {
    ensure_rescue_dirs()?;
    let is_ab = is_ab_device();
    let active_slot = boot_patch::get_slot_suffix(false);
    let device = utils::getprop("ro.product.device").unwrap_or_else(|| "unknown".to_string());
    let model = utils::getprop("ro.product.model").unwrap_or_else(|| "unknown".to_string());
    let fingerprint = utils::getprop("ro.build.fingerprint").unwrap_or_default();
    let kmi = boot_patch::get_current_kmi().unwrap_or_default();

    let prev_manifest = load_manifest();
    let mut new_entries: Vec<BackupPartitionEntry> = Vec::new();
    let now_rfc3339 = Utc::now().to_rfc3339();
    let mut backed_up_count = 0usize;

    for part in candidate_partitions(is_ab) {
        let dev_path = PathBuf::from(format!("/dev/block/by-name/{part}"));
        if !dev_path.exists() {
            continue;
        }
        let file_name = format!("{part}.img");
        let dst_path = Path::new(STOCK_DIR).join(&file_name);
        let tmp_path = Path::new(STOCK_DIR).join(format!("{part}.img.tmp"));

        let prev_entry = prev_manifest
            .as_ref()
            .and_then(|m| m.partitions.iter().find(|e| e.partition == part));

        let size = match copy_file_buffered(&dev_path, &tmp_path) {
            Ok(sz) => sz,
            Err(e) => {
                let _ = fs::remove_file(&tmp_path);
                warn!("Hydra Rescue: skip {part}, dump failed: {e}");
                continue;
            }
        };

        if size < MIN_BOOT_IMAGE_BYTES || !has_boot_magic(&tmp_path).unwrap_or(false) {
            let _ = fs::remove_file(&tmp_path);
            info!("Hydra Rescue: skip {part}, not a valid ANDROID! boot image");
            continue;
        }

        let is_patched = boot_patch::is_image_patched(&tmp_path);
        let is_clean_stock = !is_patched;
        let sha256 = match compute_sha256(&tmp_path) {
            Ok(h) => h,
            Err(e) => {
                let _ = fs::remove_file(&tmp_path);
                warn!("Hydra Rescue: skip {part}, sha256 failed: {e}");
                continue;
            }
        };

        // Golden stock guard: never overwrite a verified clean stock backup with a patched image.
        let prev_clean_valid = prev_entry.is_some_and(|e| {
            e.is_clean_stock && verify_boot_image(&dst_path, &e.sha256).is_ok()
        });
        if prev_clean_valid && !is_clean_stock {
            let _ = fs::remove_file(&tmp_path);
            if let Some(prev) = prev_entry {
                new_entries.push(prev.clone());
            }
            println!(
                "[Hydra Rescue] Preserved existing clean stock backup for {part}; skipped patched image"
            );
            continue;
        }

        if prev_clean_valid && !force && prev_entry.is_some_and(|e| e.sha256 == sha256) {
            let _ = fs::remove_file(&tmp_path);
            if let Some(prev) = prev_entry {
                new_entries.push(prev.clone());
            }
            backed_up_count += 1;
            continue;
        }

        fs::rename(&tmp_path, &dst_path)
            .with_context(|| format!("finalize backup {}", dst_path.display()))?;
        let entry = BackupPartitionEntry {
            partition: part.to_string(),
            slot: slot_of_partition(part),
            block_device: dev_path.display().to_string(),
            file_name,
            size_bytes: size,
            sha256,
            is_clean_stock,
            backed_up_at: now_rfc3339.clone(),
        };
        let state = if is_clean_stock { "clean" } else { "patched" };
        println!("[Hydra Rescue] Backed up {part} ({state}, {} bytes)", entry.size_bytes);
        new_entries.push(entry);
        backed_up_count += 1;
    }

    let manifest = BackupManifest {
        schema_version: 1,
        device,
        model,
        build_fingerprint: fingerprint,
        kmi,
        is_ab,
        active_slot_at_backup: active_slot,
        updated_at: now_rfc3339,
        partitions: new_entries,
    };
    save_manifest(&manifest)?;

    if export_sdcard && !manifest.partitions.is_empty() {
        match export_pc_bundle() {
            Ok(dir) => return Ok(dir.display().to_string()),
            Err(e) => warn!("Hydra Rescue: PC bundle export skipped: {e:#}"),
        }
    }

    Ok(format!("backed_up={backed_up_count}"))
}

fn read_boot_attempts() -> u32 {
    fs::read_to_string(BOOT_ATTEMPTS_PATH)
        .ok()
        .and_then(|s| s.trim().parse::<u32>().ok())
        .unwrap_or(0)
}

fn write_boot_attempts(count: u32) {
    let _ = atomic_write_bytes(Path::new(BOOT_ATTEMPTS_PATH), count.to_string().as_bytes());
}

fn read_last_rescue_summary() -> String {
    let Ok(content) = fs::read_to_string(LAST_RESCUE_LOG) else {
        return String::new();
    };
    content
        .lines()
        .map(str::trim)
        .filter(|l| !l.is_empty())
        .collect::<Vec<_>>()
        .join("; ")
}

fn read_last_export_dir() -> String {
    fs::read_to_string(LAST_EXPORT_PATH)
        .unwrap_or_default()
        .trim()
        .to_string()
}

pub fn show_status() -> Result<()> {
    let cfg = load_config();
    let is_ab = is_ab_device();
    let active_slot = boot_patch::get_slot_suffix(false);
    let attempts = read_boot_attempts();
    let feat = ksucalls::get_feature(FeatureId::HydraRescue as u32).ok();
    let kernel_supported = feat.is_some_and(|f| f.supported);
    let hook_active = feat.is_some_and(|f| (f.value & (1 << 1)) != 0);
    let last_rescue = read_last_rescue_summary();
    let last_export = read_last_export_dir();

    println!("active_slot={active_slot}");
    println!("is_ab={is_ab}");
    println!("trigger_mode={}", cfg.trigger_mode);
    println!("bootloop_guard={}", cfg.bootloop_guard);
    println!("bootloop_threshold={}", cfg.bootloop_threshold);
    println!("disable_modules_on_rescue={}", cfg.disable_modules_on_rescue);
    println!("boot_attempts={attempts}");
    println!("kernel_supported={kernel_supported}");
    println!("input_hook_active={hook_active}");
    println!("last_rescue={last_rescue}");
    println!("last_export_dir={last_export}");

    let manifest = load_manifest();
    for part in candidate_partitions(is_ab) {
        let dev_path = PathBuf::from(format!("/dev/block/by-name/{part}"));
        if !dev_path.exists() {
            continue;
        }
        let slot = slot_of_partition(part);
        if let Some(entry) = manifest
            .as_ref()
            .and_then(|m| m.partitions.iter().find(|e| e.partition == part))
        {
            let img_path = Path::new(STOCK_DIR).join(&entry.file_name);
            let exists = img_path.is_file();
            let short_sha = entry.sha256.chars().take(16).collect::<String>();
            println!(
                "part={part}|slot={slot}|size={}|sha256={short_sha}|clean={}|exists={exists}|updated={}",
                entry.size_bytes, entry.is_clean_stock, entry.backed_up_at
            );
        } else {
            println!("part={part}|slot={slot}|size=0|sha256=|clean=false|exists=false|updated=");
        }
    }
    Ok(())
}

pub fn set_config(
    trigger: Option<&str>,
    bootloop_guard: Option<&str>,
    threshold: Option<u32>,
    disable_modules: Option<&str>,
) -> Result<()> {
    let mut cfg = load_config();
    if let Some(t) = trigger {
        let norm = t.trim().to_ascii_lowercase();
        ensure!(
            matches!(
                norm.as_str(),
                MODE_VOLDOWN_6X | MODE_ALT_VOL_4X | MODE_DISABLED
            ),
            "Invalid trigger mode: {t} (expected voldown_6x, alt_vol_4x, or disabled)"
        );
        cfg.trigger_mode = norm;
    }
    if let Some(g) = bootloop_guard {
        cfg.bootloop_guard = parse_bool_flag(g)?;
    }
    if let Some(th) = threshold {
        cfg.bootloop_threshold = th.clamp(2, 10);
    }
    if let Some(dm) = disable_modules {
        cfg.disable_modules_on_rescue = parse_bool_flag(dm)?;
    }
    save_config(&cfg)?;
    sync_mode_to_kernel(&cfg.trigger_mode);
    println!(
        "[Hydra Rescue] Config saved: trigger={}, bootloop_guard={}, threshold={}, disable_modules={}",
        cfg.trigger_mode, cfg.bootloop_guard, cfg.bootloop_threshold, cfg.disable_modules_on_rescue
    );
    Ok(())
}

fn write_rescue_log(reason: &str, action: &str, detail: &str, modules_disabled: bool) {
    let body = format!(
        "timestamp={}\nreason={reason}\naction={action}\ndetail={detail}\nmodules_disabled={modules_disabled}\n",
        Utc::now().to_rfc3339()
    );
    let _ = atomic_write_bytes(Path::new(LAST_RESCUE_LOG), body.as_bytes());
}

fn vibrate_pulse(ms: u64) {
    if let Ok(mut f) = OpenOptions::new().write(true).open("/sys/class/leds/vibrator/duration") {
        let _ = write!(f, "{ms}");
        drop(f);
        if let Ok(mut act) = OpenOptions::new().write(true).open("/sys/class/leds/vibrator/activate") {
            let _ = write!(act, "1");
        }
        return;
    }
    if let Ok(mut f) = OpenOptions::new().write(true).open("/sys/class/timed_output/vibrator/enable") {
        let _ = write!(f, "{ms}");
    }
}

fn vibrate_rescue_feedback() {
    vibrate_pulse(200);
    thread::sleep(Duration::from_millis(250));
    vibrate_pulse(200);
}

const LINUX_REBOOT_MAGIC1: libc::c_uint = 0xfee1_dead;
const LINUX_REBOOT_MAGIC2: libc::c_uint = 0x2812_1969;
const LINUX_REBOOT_CMD_RESTART: libc::c_uint = 0x0123_4567;

fn reboot_now() {
    // SAFETY: sync() and syscall(SYS_reboot) / __system_property_set take valid C values.
    unsafe {
        libc::sync();
        let ret = libc::__system_property_set(c"sys.powerctl".as_ptr(), c"reboot".as_ptr());
        if ret == 0 {
            thread::sleep(Duration::from_secs(3));
        }
        let _ = libc::syscall(
            libc::SYS_reboot,
            LINUX_REBOOT_MAGIC1,
            LINUX_REBOOT_MAGIC2,
            LINUX_REBOOT_CMD_RESTART,
            std::ptr::null::<libc::c_void>(),
        );
    }
}

fn try_switch_other_slot() -> Result<i32> {
    let bootctl = if Path::new(BOOTCTL_PATH).exists() {
        BOOTCTL_PATH
    } else {
        "/system/bin/bootctl"
    };
    let out = Command::new(bootctl)
        .arg("get-current-slot")
        .output()
        .context("run bootctl get-current-slot")?;
    ensure!(out.status.success(), "bootctl get-current-slot failed");
    let cur = String::from_utf8_lossy(&out.stdout);
    let target = i32::from(cur.trim() == "0");
    let status = Command::new(bootctl)
        .args(["set-active-boot-slot", &target.to_string()])
        .status()
        .context("run bootctl set-active-boot-slot")?;
    ensure!(status.success(), "bootctl set-active-boot-slot failed");
    Ok(target)
}

fn pick_restore_candidates(active_slot: &str) -> Vec<String> {
    let mut order: Vec<String> = Vec::new();
    let kmi = boot_patch::get_current_kmi().unwrap_or_default();
    let default_name = boot_patch::choose_boot_partition(&kmi, false, &None);
    order.push(format!("{default_name}{active_slot}"));
    for base in ["init_boot", "boot"] {
        let full = format!("{base}{active_slot}");
        if !order.contains(&full) {
            order.push(full);
        }
    }
    order
}

pub fn restore_auto(reason: &str, dry_run: bool) -> Result<()> {
    if !dry_run && ksucalls::is_late_load() {
        bail!(
            "Hydra Rescue: refusing to flash boot/init_boot or switch slots in late-load (jailbreak) mode"
        );
    }
    let cfg = load_config();
    let is_ab = is_ab_device();
    let active_slot = boot_patch::get_slot_suffix(false);
    let candidates = pick_restore_candidates(&active_slot);
    let manifest = load_manifest();

    let mut chosen: Option<(BackupPartitionEntry, PathBuf, PathBuf)> = None;
    if let Some(ref m) = manifest {
        for cand in &candidates {
            let Some(entry) = m.partitions.iter().find(|e| e.partition == *cand) else {
                continue;
            };
            if !entry.is_clean_stock {
                continue;
            }
            let img_path = Path::new(STOCK_DIR).join(&entry.file_name);
            let dev_path = PathBuf::from(&entry.block_device);
            if !dev_path.exists() {
                continue;
            }
            let img_size = match verify_boot_image(&img_path, &entry.sha256) {
                Ok(sz) => sz,
                Err(e) => {
                    warn!("Hydra Rescue: backup verification failed for {cand}: {e}");
                    continue;
                }
            };
            let dev_size = match get_block_device_size(&dev_path) {
                Ok(sz) => sz,
                Err(e) => {
                    warn!("Hydra Rescue: block device size check failed for {cand}: {e}");
                    continue;
                }
            };
            if img_size > dev_size {
                warn!("Hydra Rescue: backup {cand} ({img_size}) > device ({dev_size})");
                continue;
            }
            chosen = Some((entry.clone(), img_path, dev_path));
            break;
        }
    }

    if let Some((entry, img_path, dev_path)) = chosen {
        if dry_run {
            println!(
                "[Hydra Rescue] DRY-RUN would restore {} from {} (sha256={}) reason={reason}",
                dev_path.display(),
                img_path.display(),
                entry.sha256
            );
            return Ok(());
        }

        let data = fs::read(&img_path)
            .with_context(|| format!("read verified stock image {}", img_path.display()))?;
        let dev_str = dev_path.display().to_string();
        boot_patch::flash_partition(&dev_str, &data)?;

        let mut modules_disabled = false;
        if cfg.disable_modules_on_rescue {
            if let Err(e) = crate::module::disable_all_modules() {
                warn!("Hydra Rescue: disable_all_modules failed: {e}");
            } else {
                modules_disabled = true;
            }
        }

        write_boot_attempts(0);
        let _ = ksucalls::set_feature(FeatureId::HydraRescue as u32, FEATURE_CMD_RESET);
        write_rescue_log(
            reason,
            "restored_partition",
            &format!("{} ({})", entry.partition, entry.sha256),
            modules_disabled,
        );
        vibrate_rescue_feedback();
        println!(
            "[Hydra Rescue] Restored clean stock {} (reason={reason}), rebooting",
            entry.partition
        );
        reboot_now();
        return Ok(());
    }

    // Fallback 1: A/B slot switch
    if is_ab {
        if dry_run {
            println!("[Hydra Rescue] DRY-RUN no valid clean backup; would switch A/B slot");
            return Ok(());
        }
        if let Ok(target_slot) = try_switch_other_slot() {
            let mut modules_disabled = false;
            if cfg.disable_modules_on_rescue && crate::module::disable_all_modules().is_ok() {
                modules_disabled = true;
            }
            write_boot_attempts(0);
            let _ = ksucalls::set_feature(FeatureId::HydraRescue as u32, FEATURE_CMD_RESET);
            write_rescue_log(
                reason,
                "switched_slot",
                &format!("slot={target_slot}"),
                modules_disabled,
            );
            vibrate_rescue_feedback();
            reboot_now();
            return Ok(());
        }
    }

    // Fallback 2: Disable modules only without corrupting partitions
    if !dry_run && cfg.disable_modules_on_rescue {
        let disabled = crate::module::disable_all_modules().is_ok();
        write_rescue_log(reason, "safe_mode_fallback", "no_valid_stock_backup", disabled);
    }
    bail!("No valid clean stock backup available for active slot {active_slot}")
}

fn kernel_state_triggered(value: u64, trigger_mode: &str) -> bool {
    if (value & 1) != 0 {
        return true;
    }
    match trigger_mode {
        MODE_VOLDOWN_6X => (value & (1 << 24)) != 0,
        MODE_ALT_VOL_4X => (value & (1 << 25)) != 0,
        _ => false,
    }
}

pub fn on_post_fs_data_check() {
    if let Err(e) = ensure_rescue_dirs() {
        warn!("Hydra Rescue: ensure dirs failed: {e}");
    }
    let cfg = load_config();
    sync_mode_to_kernel(&cfg.trigger_mode);

    if cfg.trigger_mode != MODE_DISABLED
        && let Ok(feat) = ksucalls::get_feature(FeatureId::HydraRescue as u32)
        && feat.supported
        && kernel_state_triggered(feat.value, &cfg.trigger_mode)
    {
        warn!("Hydra Rescue: early-boot key combo detected, starting auto-rescue");
        if let Err(e) = restore_auto("early_boot_key_combo", false) {
            warn!("Hydra Rescue: early-boot restore failed: {e:#}");
        }
        return;
    }

    let attempts = read_boot_attempts().saturating_add(1);
    write_boot_attempts(attempts);

    if cfg.bootloop_guard {
        if attempts >= cfg.bootloop_threshold {
            warn!(
                "Hydra Rescue: consecutive boot failures ({attempts}/{}) reached, auto-rescuing",
                cfg.bootloop_threshold
            );
            if let Err(e) = restore_auto("consecutive_boot_failures", false) {
                warn!("Hydra Rescue: bootloop auto-rescue failed: {e:#}");
            }
            return;
        }
        if attempts == 2 {
            warn!("Hydra Rescue: 2nd consecutive failed boot, disabling all modules");
            if let Err(e) = crate::module::disable_all_modules() {
                warn!("Hydra Rescue: disable modules failed: {e}");
            }
        }
    }

    if cfg.trigger_mode != MODE_DISABLED {
        let spawn_res = Command::new(defs::DAEMON_PATH)
            .args(["rescue", "watch"])
            .stdin(Stdio::null())
            .stdout(Stdio::null())
            .stderr(Stdio::null())
            .spawn();
        if let Err(e) = spawn_res {
            warn!("Hydra Rescue: failed to spawn watch daemon: {e}");
        }
    }
}

pub fn on_boot_completed() {
    write_boot_attempts(0);
}

#[derive(Default)]
struct UserspaceKeyWindow {
    vd_ts: Vec<Instant>,
    alt_seq: Vec<(u16, Instant)>,
}

impl UserspaceKeyWindow {
    fn push(&mut self, code: u16, now: Instant, trigger_mode: &str) -> bool {
        self.vd_ts.retain(|t| now.duration_since(*t) <= RESCUE_WINDOW);
        if code == KEY_VOLUMEDOWN {
            self.vd_ts.push(now);
            if trigger_mode == MODE_VOLDOWN_6X && self.vd_ts.len() >= 6 {
                return true;
            }
        }

        if code == KEY_VOLUMEDOWN || code == KEY_VOLUMEUP {
            let keep = self.alt_seq.last().is_some_and(|(last_code, last_t)| {
                *last_code != code && now.duration_since(*last_t) <= RESCUE_WINDOW
            });
            if !keep {
                self.alt_seq.clear();
            }
            self.alt_seq.push((code, now));
            self.alt_seq
                .retain(|(_, t)| now.duration_since(*t) <= RESCUE_WINDOW);
            if trigger_mode == MODE_ALT_VOL_4X && self.alt_seq.len() >= 4 {
                return true;
            }
        }
        false
    }
}

fn open_input_event_fds() -> Vec<File> {
    let mut fds = Vec::new();
    let Ok(entries) = fs::read_dir("/dev/input") else {
        return fds;
    };
    for entry in entries.flatten() {
        let name = entry.file_name();
        let name_s = name.to_string_lossy();
        if !name_s.starts_with("event") {
            continue;
        }
        let path = entry.path();
        if let Ok(f) = OpenOptions::new().read(true).open(&path) {
            let fd = f.as_raw_fd();
            // SAFETY: Setting O_NONBLOCK on our newly opened input fd.
            unsafe {
                let flags = libc::fcntl(fd, libc::F_GETFL);
                if flags >= 0 {
                    let _ = libc::fcntl(fd, libc::F_SETFL, flags | libc::O_NONBLOCK);
                }
            }
            fds.push(f);
        }
    }
    fds
}

#[repr(C)]
#[derive(Clone, Copy, Default)]
struct RawInputEvent {
    tv_sec: libc::c_long,
    tv_usec: libc::c_long,
    ev_type: u16,
    code: u16,
    value: i32,
}

fn poll_input_events(files: &mut [File], window: &mut UserspaceKeyWindow, trigger_mode: &str) -> bool {
    let ev_size = std::mem::size_of::<RawInputEvent>();
    let mut raw = vec![0u8; ev_size * 8];
    let now = Instant::now();
    for f in files.iter_mut() {
        loop {
            match f.read(&mut raw) {
                    Ok(n) if n >= ev_size => {
                    let count = n / ev_size;
                    for i in 0..count {
                        let start = i * ev_size;
                        let mut ev = RawInputEvent::default();
                        // SAFETY: RawInputEvent is POD and slice length matches size_of.
                        unsafe {
                            std::ptr::copy_nonoverlapping(
                                raw[start..start + ev_size].as_ptr(),
                                (&raw mut ev).cast::<u8>(),
                                ev_size,
                            );
                        }
                        if ev.ev_type == EV_KEY && ev.value == 1 && window.push(ev.code, now, trigger_mode) {
                            return true;
                        }
                    }
                }
                Err(ref e) if e.kind() == io::ErrorKind::WouldBlock => break,
                Ok(_) | Err(_) => break,
            }
        }
    }
    false
}

pub fn run_watcher() -> Result<()> {
    ensure_rescue_dirs()?;
    let pid = std::process::id();
    let _ = atomic_write_bytes(Path::new(WATCH_PID_PATH), pid.to_string().as_bytes());

    let cfg = load_config();
    if cfg.trigger_mode == MODE_DISABLED {
        let _ = fs::remove_file(WATCH_PID_PATH);
        return Ok(());
    }
    sync_mode_to_kernel(&cfg.trigger_mode);

    let start = Instant::now();
    let mut input_files = open_input_event_fds();
    let mut key_win = UserspaceKeyWindow::default();
    let trigger_mode = cfg.trigger_mode;

    while start.elapsed() < WATCH_TIMEOUT {
        if utils::getprop("sys.boot_completed").as_deref() == Some("1") {
            info!("Hydra Rescue watcher: boot completed, exiting cleanly");
            break;
        }

        if let Ok(feat) = ksucalls::get_feature(FeatureId::HydraRescue as u32)
            && feat.supported
            && kernel_state_triggered(feat.value, &trigger_mode)
        {
            warn!("Hydra Rescue watcher: kernel key combo triggered during boot");
            let _ = restore_auto("second_screen_key_combo", false);
            break;
        }

        if poll_input_events(&mut input_files, &mut key_win, &trigger_mode) {
            warn!("Hydra Rescue watcher: userspace /dev/input fallback triggered during boot");
            let _ = restore_auto("second_screen_input_fallback", false);
            break;
        }

        thread::sleep(Duration::from_millis(WATCH_POLL_MS));
    }

    let _ = fs::remove_file(WATCH_PID_PATH);
    Ok(())
}
