use std::ffi::{CStr, CString};
use std::fs;
use std::path::Path;
use anyhow::{Context, Result, anyhow, ensure};
use libc::{syscall, SYS_reboot, c_char};
use log::{info, warn};

// Constants from kernel/susfs/susfs_abi.h
const KSU_INSTALL_MAGIC1: u64 = 0xDEADBEEF;
const SUSFS_MAGIC: u64 = 0xFAFAFAFA;

const CMD_SUSFS_ADD_SUS_PATH: u64 = 0x55550;
const CMD_SUSFS_ADD_SUS_PATH_LOOP: u64 = 0x55553;
const CMD_SUSFS_HIDE_SUS_MNTS_FOR_NON_SU_PROCS: u64 = 0x55561;
const CMD_SUSFS_SET_UNAME: u64 = 0x55590;
const CMD_SUSFS_ENABLE_LOG: u64 = 0x555a0;
const CMD_SUSFS_SET_CMDLINE_OR_BOOTCONFIG: u64 = 0x555b0;
const CMD_SUSFS_SHOW_VERSION: u64 = 0x555e1;
const CMD_SUSFS_SHOW_ENABLED_FEATURES: u64 = 0x555e2;
const CMD_SUSFS_SHOW_VARIANT: u64 = 0x555e3;
const CMD_SUSFS_ENABLE_AVC_LOG_SPOOFING: u64 = 0x60010;
const CMD_SUSFS_ADD_SUS_MAP: u64 = 0x60020;

const SUSFS_MAX_LEN_PATHNAME: usize = 256;
const SUSFS_FAKE_CMDLINE_OR_BOOTCONFIG_SIZE: usize = 8192;
const SUSFS_ENABLED_FEATURES_SIZE: usize = 8192;
const SUSFS_MAX_VERSION_BUFSIZE: usize = 16;
const SUSFS_MAX_VARIANT_BUFSIZE: usize = 16;
const NEW_UTS_LEN_PLUS_1: usize = 65;

const HYDRA_STEALTH_DIR: &str = "/data/adb/hydra";
const CFG_HIDE_MOUNTS: &str = "susfs_hide_mounts";
const CFG_LOG: &str = "susfs_log";
const CFG_AVC_SPOOF: &str = "susfs_avc_spoof";
const CFG_CMDLINE: &str = "susfs_cmdline";
const CFG_UNAME_RELEASE: &str = "susfs_uname_release";
const CFG_UNAME_VERSION: &str = "susfs_uname_version";
const CFG_PATHS: &str = "susfs_paths";
const CFG_MAPS: &str = "susfs_maps";

const ERR_CMD_NOT_SUPPORTED: i32 = 126;
const AUTOLOAD_CONFIG_MODULE_ID: &str = "internal.ksud.susfsd";
const AUTOLOAD_ENABLED_CONFIG_KEY: &str = "autoload.enabled";
const AUTOLOAD_FALLBACK_KMI_CONFIG_KEY: &str = "autoload.fallback_kmi";

struct AutoLoadConfig {
    enabled: bool,
    fallback_kmi: Option<String>,
}

fn validate_kmi(kmi: &str) -> Result<()> {
    ensure!(
        !kmi.is_empty()
            && kmi.len() <= 64
            && kmi.bytes().all(|byte| {
                byte.is_ascii_alphanumeric() || matches!(byte, b'.' | b'_' | b'-')
            }),
        "Invalid KMI '{kmi}'"
    );
    Ok(())
}

fn read_autoload_config() -> Result<AutoLoadConfig> {
    let enabled = crate::module_config::get_config_value(
        AUTOLOAD_CONFIG_MODULE_ID,
        AUTOLOAD_ENABLED_CONFIG_KEY,
        crate::module_config::ConfigType::Persist,
    )?;
    let fallback_kmi = crate::module_config::get_config_value(
        AUTOLOAD_CONFIG_MODULE_ID,
        AUTOLOAD_FALLBACK_KMI_CONFIG_KEY,
        crate::module_config::ConfigType::Persist,
    )?;
    if let Some(kmi) = &fallback_kmi {
        validate_kmi(kmi)?;
    }

    Ok(AutoLoadConfig {
        enabled: enabled
            .as_deref()
            .is_some_and(crate::module_config::parse_bool_config),
        fallback_kmi,
    })
}

pub fn autoload_enabled() -> Result<bool> {
    Ok(read_autoload_config()?.enabled)
}

pub fn set_autoload(enabled: bool, kmi: Option<&str>) -> Result<()> {
    if !enabled {
        crate::module_config::set_config_value(
            AUTOLOAD_CONFIG_MODULE_ID,
            AUTOLOAD_ENABLED_CONFIG_KEY,
            "false",
            crate::module_config::ConfigType::Persist,
        )
        .context("Failed to disable SUSFS auto-load")?;
        println!("SUSFS auto-load disabled");
        return Ok(());
    }

    anyhow::ensure!(
        cfg!(target_arch = "aarch64"),
        "SUSFS guard LKM is only available for arm64"
    );

    let kmi = match kmi {
        Some(kmi) => kmi.to_owned(),
        None => crate::boot_patch::get_current_kmi().context(
            "Failed to detect kernel KMI; specify it with `ksud susfs autoload enable --kmi <KMI>`",
        )?,
    };
    validate_kmi(&kmi)?;
    let asset_name = format!("{kmi}_susfs_guard_lkm.ko");
    crate::assets::get_asset_data(&asset_name)
        .with_context(|| format!("SUSFS guard asset is unavailable for KMI {kmi}"))?;

    crate::module_config::set_config_value(
        AUTOLOAD_CONFIG_MODULE_ID,
        AUTOLOAD_FALLBACK_KMI_CONFIG_KEY,
        &kmi,
        crate::module_config::ConfigType::Persist,
    )
    .context("Failed to save SUSFS auto-load config")?;
    crate::module_config::set_config_value(
        AUTOLOAD_CONFIG_MODULE_ID,
        AUTOLOAD_ENABLED_CONFIG_KEY,
        "true",
        crate::module_config::ConfigType::Persist,
    )
    .context("Failed to save SUSFS auto-load config")?;

    println!("SUSFS auto-load enabled (KMI fallback: {kmi})");
    Ok(())
}

fn detected_susfs_version() -> Option<String> {
    let mut cmd = SusfsVersion {
        version: [0; SUSFS_MAX_VERSION_BUFSIZE],
        err: ERR_CMD_NOT_SUPPORTED,
    };
    unsafe {
        syscall(
            SYS_reboot,
            KSU_INSTALL_MAGIC1,
            SUSFS_MAGIC,
            CMD_SUSFS_SHOW_VERSION,
            &mut cmd as *mut _,
        );
    }
    if cmd.err != 0 {
        return None;
    }

    let length = cmd
        .version
        .iter()
        .position(|byte| *byte == 0)
        .unwrap_or(cmd.version.len());
    (length != 0).then(|| String::from_utf8_lossy(&cmd.version[..length]).into_owned())
}

pub fn load_if_autoload_enabled() -> Result<()> {
    let config = read_autoload_config()?;
    if !config.enabled {
        return Ok(());
    }
    if !cfg!(target_arch = "aarch64") {
        warn!("SUSFS auto-load is enabled, but the SUSFS LKM is only available for arm64");
        return Ok(());
    }
    if let Some(version) = detected_susfs_version() {
        info!("SUSFS {version} is already available; skipping guard LKM load");
        return Ok(());
    }

    let kmi = crate::boot_patch::get_current_kmi()
        .ok()
        .or(config.fallback_kmi);
    let Some(kmi) = kmi else {
        warn!("SUSFS auto-load is enabled, but KMI detection failed and no fallback KMI is saved");
        return Ok(());
    };

    if let Err(error) = load(Some(&kmi)) {
        warn!("Failed to auto-load SUSFS guard LKM for KMI {kmi}: {error:#}");
    }
    Ok(())
}

pub fn init_stealth_on_boot() {
    if detected_susfs_version().is_none() {
        return;
    }
    if let Err(error) = apply_saved_stealth(false) {
        warn!("Failed to apply saved SUSFS stealth settings on boot: {error:#}");
    }
}

pub fn load(kmi: Option<&str>) -> Result<()> {
    anyhow::ensure!(
        cfg!(target_arch = "aarch64"),
        "SUSFS guard LKM is only available for arm64"
    );

    if let Some(version) = detected_susfs_version() {
        info!("SUSFS {version} is already available; skipping guard LKM load");
        println!("SUSFS {version} is already loaded");
        if let Err(error) = apply_saved_stealth(false) {
            warn!("Failed to apply saved SUSFS stealth settings: {error:#}");
        }
        return Ok(());
    }

    let kmi = match kmi {
        Some(kmi) => kmi.to_owned(),
        None => crate::boot_patch::get_current_kmi().context(
            "Failed to detect kernel KMI; specify it explicitly with `ksud susfs load --kmi <KMI>`",
        )?,
    };

    let asset_name = format!("{kmi}_susfs_guard_lkm.ko");
    let module_data = crate::assets::get_asset_data(&asset_name)
        .with_context(|| format!("Failed to load SUSFS guard asset {asset_name}"))?;
    let params = CString::new("").expect("empty module parameters are valid");

    info!("Loading SUSFS guard LKM for KMI {kmi}");
    ksuinit::load_module(&module_data, &params).context("Failed to load SUSFS guard LKM")?;
    println!("Loaded SUSFS guard LKM for KMI {kmi}");
    if let Err(error) = apply_saved_stealth(false) {
        warn!("Failed to apply saved SUSFS stealth settings after load: {error:#}");
    }
    Ok(())
}

pub fn unload() -> Result<()> {
    rustix::system::delete_module(c"susfs_guard_lkm", 0)
        .context("Failed to unload SUSFS guard LKM")?;
    println!("Unloaded SUSFS guard LKM");
    Ok(())
}

#[repr(C)]
struct SusfsVersion {
    version: [u8; SUSFS_MAX_VERSION_BUFSIZE],
    err: i32,
}

#[repr(C)]
struct SusfsVariant {
    variant: [u8; SUSFS_MAX_VARIANT_BUFSIZE],
    err: i32,
}

#[repr(C)]
struct SusfsEnabledFeatures {
    features: [u8; SUSFS_ENABLED_FEATURES_SIZE],
    err: i32,
}

pub fn show_version() -> Result<()> {
    let mut cmd = SusfsVersion {
        version: [0; SUSFS_MAX_VERSION_BUFSIZE],
        err: ERR_CMD_NOT_SUPPORTED,
    };

    unsafe {
        syscall(SYS_reboot, KSU_INSTALL_MAGIC1, SUSFS_MAGIC, CMD_SUSFS_SHOW_VERSION, &mut cmd as *mut _);
    }

    check_unsupported(cmd.err, CMD_SUSFS_SHOW_VERSION)?;

    if cmd.err == 0 {
        let version = unsafe { CStr::from_ptr(cmd.version.as_ptr() as *const c_char) }.to_string_lossy();
        println!("{}", version);
        Ok(())
    } else {
        Err(anyhow!("Invalid (Error: {})", cmd.err))
    }
}

pub fn show_variant() -> Result<()> {
    let mut cmd = SusfsVariant {
        variant: [0; SUSFS_MAX_VARIANT_BUFSIZE],
        err: ERR_CMD_NOT_SUPPORTED,
    };

    unsafe {
        syscall(SYS_reboot, KSU_INSTALL_MAGIC1, SUSFS_MAGIC, CMD_SUSFS_SHOW_VARIANT, &mut cmd as *mut _);
    }

    check_unsupported(cmd.err, CMD_SUSFS_SHOW_VARIANT)?;

    if cmd.err == 0 {
        let variant = unsafe { CStr::from_ptr(cmd.variant.as_ptr() as *const c_char) }.to_string_lossy();
        println!("{}", variant);
        Ok(())
    } else {
        Err(anyhow!("Invalid (Error: {})", cmd.err))
    }
}

pub fn show_features(check_only: bool) -> Result<()> {
    let mut cmd = SusfsEnabledFeatures {
        features: [0; SUSFS_ENABLED_FEATURES_SIZE],
        err: ERR_CMD_NOT_SUPPORTED,
    };

    unsafe {
        syscall(SYS_reboot, KSU_INSTALL_MAGIC1, SUSFS_MAGIC, CMD_SUSFS_SHOW_ENABLED_FEATURES, &mut cmd as *mut _);
    }

    check_unsupported(cmd.err, CMD_SUSFS_SHOW_ENABLED_FEATURES)?;

    let features_cstr = unsafe { CStr::from_ptr(cmd.features.as_ptr() as *const c_char) };
    let has_features = cmd.err == 0 && !features_cstr.to_bytes().is_empty();

    if check_only {
        if has_features {
            println!("Supported");
            Ok(())
        } else {
            Err(anyhow!("Unsupported"))
        }
    } else if has_features {
        print!("{}", features_cstr.to_string_lossy());
        Ok(())
    } else {
        Err(anyhow!("Invalid (Error: {})", cmd.err))
    }
}

fn check_unsupported(err: i32, cmd: u64) -> Result<()> {
    if err == ERR_CMD_NOT_SUPPORTED {
        return Err(anyhow!("CMD: '0x{:x}', SUSFS operation not supported, please enable it in kernel", cmd));
    }
    Ok(())
}

#[repr(C)]
struct SusfsPath {
    target_pathname: [u8; SUSFS_MAX_LEN_PATHNAME],
    err: i32,
}

#[repr(C)]
struct SusfsBoolFlag {
    enabled: u8,
    err: i32,
}

#[repr(C)]
struct SusfsUname {
    release: [u8; NEW_UTS_LEN_PLUS_1],
    version: [u8; NEW_UTS_LEN_PLUS_1],
    err: i32,
}

#[repr(C)]
struct SusfsCmdline {
    fake_cmdline_or_bootconfig: [u8; SUSFS_FAKE_CMDLINE_OR_BOOTCONFIG_SIZE],
    err: i32,
}

const _: () = assert!(std::mem::size_of::<SusfsPath>() == 260);
const _: () = assert!(std::mem::size_of::<SusfsBoolFlag>() == 8);
const _: () = assert!(std::mem::size_of::<SusfsUname>() == 136);
const _: () = assert!(std::mem::size_of::<SusfsCmdline>() == 8196);

fn copy_cstr_buf(buf: &mut [u8], value: &str, label: &str) -> Result<()> {
    let bytes = value.as_bytes();
    ensure!(
        bytes.len() < buf.len(),
        "{label} exceeds max length ({} bytes)",
        buf.len() - 1
    );
    buf.fill(0);
    buf[..bytes.len()].copy_from_slice(bytes);
    Ok(())
}

pub fn parse_toggle_arg(raw: &str) -> Result<bool> {
    match raw.trim().to_ascii_lowercase().as_str() {
        "1" | "true" | "on" | "enable" | "enabled" | "yes" => Ok(true),
        "0" | "false" | "off" | "disable" | "disabled" | "no" => Ok(false),
        _ => Err(anyhow!("Invalid boolean toggle value '{raw}' (expected on/off/1/0/true/false)")),
    }
}

fn read_cfg(name: &str) -> Option<String> {
    let path = Path::new(HYDRA_STEALTH_DIR).join(name);
    fs::read_to_string(path).ok().map(|s| s.trim().to_string())
}

fn write_cfg(name: &str, value: &str) -> Result<()> {
    let dir = Path::new(HYDRA_STEALTH_DIR);
    fs::create_dir_all(dir).with_context(|| format!("Failed to create {}", dir.display()))?;
    let path = dir.join(name);
    fs::write(&path, format!("{value}\n"))
        .with_context(|| format!("Failed to write {}", path.display()))
}

fn remove_cfg(name: &str) {
    let path = Path::new(HYDRA_STEALTH_DIR).join(name);
    let _ = fs::remove_file(path);
}

fn read_cfg_lines(name: &str) -> Vec<String> {
    let path = Path::new(HYDRA_STEALTH_DIR).join(name);
    let Ok(content) = fs::read_to_string(path) else {
        return Vec::new();
    };
    content
        .lines()
        .map(str::trim)
        .filter(|line| !line.is_empty() && !line.starts_with('#'))
        .map(ToOwned::to_owned)
        .collect()
}

fn write_cfg_lines(name: &str, lines: &[String]) -> Result<()> {
    if lines.is_empty() {
        remove_cfg(name);
        return Ok(());
    }
    let dir = Path::new(HYDRA_STEALTH_DIR);
    fs::create_dir_all(dir).with_context(|| format!("Failed to create {}", dir.display()))?;
    let path = dir.join(name);
    let mut joined = lines.join("\n");
    joined.push('\n');
    fs::write(&path, joined).with_context(|| format!("Failed to write {}", path.display()))
}

fn send_bool_cmd(cmd: u64, enabled: bool) -> Result<()> {
    let mut payload = SusfsBoolFlag {
        enabled: u8::from(enabled),
        err: ERR_CMD_NOT_SUPPORTED,
    };
    unsafe {
        syscall(
            SYS_reboot,
            KSU_INSTALL_MAGIC1,
            SUSFS_MAGIC,
            cmd,
            &mut payload as *mut _,
        );
    }
    check_unsupported(payload.err, cmd)?;
    ensure!(payload.err == 0, "SUSFS command 0x{cmd:x} failed (err={})", payload.err);
    Ok(())
}

fn send_path_cmd(cmd: u64, path: &str) -> Result<()> {
    let trimmed = path.trim();
    ensure!(!trimmed.is_empty(), "Path cannot be empty");
    let mut payload = SusfsPath {
        target_pathname: [0; SUSFS_MAX_LEN_PATHNAME],
        err: ERR_CMD_NOT_SUPPORTED,
    };
    copy_cstr_buf(&mut payload.target_pathname, trimmed, "SUSFS path")?;
    unsafe {
        syscall(
            SYS_reboot,
            KSU_INSTALL_MAGIC1,
            SUSFS_MAGIC,
            cmd,
            &mut payload as *mut _,
        );
    }
    check_unsupported(payload.err, cmd)?;
    ensure!(
        payload.err == 0,
        "SUSFS path command 0x{cmd:x} for '{trimmed}' failed (err={})",
        payload.err
    );
    Ok(())
}

fn send_cmdline_cmd(value: &str) -> Result<()> {
    let mut payload = SusfsCmdline {
        fake_cmdline_or_bootconfig: [0; SUSFS_FAKE_CMDLINE_OR_BOOTCONFIG_SIZE],
        err: ERR_CMD_NOT_SUPPORTED,
    };
    copy_cstr_buf(&mut payload.fake_cmdline_or_bootconfig, value, "Cmdline/Bootconfig")?;
    unsafe {
        syscall(
            SYS_reboot,
            KSU_INSTALL_MAGIC1,
            SUSFS_MAGIC,
            CMD_SUSFS_SET_CMDLINE_OR_BOOTCONFIG,
            &mut payload as *mut _,
        );
    }
    check_unsupported(payload.err, CMD_SUSFS_SET_CMDLINE_OR_BOOTCONFIG)?;
    ensure!(
        payload.err == 0,
        "SUSFS cmdline spoof failed (err={})",
        payload.err
    );
    Ok(())
}

fn send_uname_cmd(release: &str, version: &str) -> Result<()> {
    ensure!(!release.trim().is_empty(), "Kernel release cannot be empty");
    let mut payload = SusfsUname {
        release: [0; NEW_UTS_LEN_PLUS_1],
        version: [0; NEW_UTS_LEN_PLUS_1],
        err: ERR_CMD_NOT_SUPPORTED,
    };
    copy_cstr_buf(&mut payload.release, release.trim(), "SUSFS uname release")?;
    copy_cstr_buf(&mut payload.version, version.trim(), "SUSFS uname version")?;
    unsafe {
        syscall(
            SYS_reboot,
            KSU_INSTALL_MAGIC1,
            SUSFS_MAGIC,
            CMD_SUSFS_SET_UNAME,
            &mut payload as *mut _,
        );
    }
    check_unsupported(payload.err, CMD_SUSFS_SET_UNAME)?;
    ensure!(payload.err == 0, "SUSFS set_uname failed (err={})", payload.err);
    Ok(())
}

pub fn set_hide_mounts(enabled: bool, persist: bool) -> Result<()> {
    if persist {
        write_cfg(CFG_HIDE_MOUNTS, if enabled { "1" } else { "0" })?;
    }
    if detected_susfs_version().is_some() {
        send_bool_cmd(CMD_SUSFS_HIDE_SUS_MNTS_FOR_NON_SU_PROCS, enabled)?;
    }
    println!("SUSFS hide_sus_mnts_for_non_su_procs: {enabled}");
    Ok(())
}

pub fn set_log_enabled(enabled: bool, persist: bool) -> Result<()> {
    if persist {
        write_cfg(CFG_LOG, if enabled { "1" } else { "0" })?;
    }
    if detected_susfs_version().is_some() {
        send_bool_cmd(CMD_SUSFS_ENABLE_LOG, enabled)?;
    }
    println!("SUSFS log: {enabled}");
    Ok(())
}

pub fn set_avc_spoof(enabled: bool, persist: bool) -> Result<()> {
    if persist {
        write_cfg(CFG_AVC_SPOOF, if enabled { "1" } else { "0" })?;
    }
    if detected_susfs_version().is_some() {
        send_bool_cmd(CMD_SUSFS_ENABLE_AVC_LOG_SPOOFING, enabled)?;
    }
    println!("SUSFS avc_spoof: {enabled}");
    Ok(())
}

pub fn set_cmdline(value: Option<&str>, clear: bool) -> Result<()> {
    if clear {
        remove_cfg(CFG_CMDLINE);
        if detected_susfs_version().is_some() {
            let _ = send_cmdline_cmd("");
        }
        println!("SUSFS cmdline/bootconfig spoof cleared");
        return Ok(());
    }
    let val = value
        .map(str::trim)
        .filter(|s| !s.is_empty())
        .ok_or_else(|| anyhow!("Provide a fake cmdline/bootconfig string or pass --clear"))?;
    write_cfg(CFG_CMDLINE, val)?;
    if detected_susfs_version().is_some() {
        send_cmdline_cmd(val)?;
    }
    println!("SUSFS cmdline/bootconfig updated ({} bytes)", val.len());
    Ok(())
}

pub fn set_uname(release: Option<&str>, version: Option<&str>, clear: bool) -> Result<()> {
    if clear {
        remove_cfg(CFG_UNAME_RELEASE);
        remove_cfg(CFG_UNAME_VERSION);
        println!("SUSFS persisted uname cleared (takes effect cleanly after reboot)");
        return Ok(());
    }
    let rel = release
        .map(str::trim)
        .filter(|s| !s.is_empty())
        .ok_or_else(|| anyhow!("Provide a kernel release string or pass --clear"))?;
    let ver = version.unwrap_or("").trim();
    write_cfg(CFG_UNAME_RELEASE, rel)?;
    write_cfg(CFG_UNAME_VERSION, ver)?;
    if detected_susfs_version().is_some() {
        send_uname_cmd(rel, ver)?;
    }
    println!("SUSFS uname applied: {rel}");
    Ok(())
}

pub fn add_path(path: &str, loop_mode: bool) -> Result<()> {
    let trimmed = path.trim();
    ensure!(!trimmed.is_empty(), "Path cannot be empty");
    let entry = if loop_mode {
        format!("loop:{trimmed}")
    } else {
        trimmed.to_string()
    };
    let mut lines = read_cfg_lines(CFG_PATHS);
    let plain = trimmed;
    let looped = format!("loop:{trimmed}");
    lines.retain(|l| l != plain && l != &looped);
    lines.push(entry);
    write_cfg_lines(CFG_PATHS, &lines)?;

    if detected_susfs_version().is_some() {
        let cmd = if loop_mode {
            CMD_SUSFS_ADD_SUS_PATH_LOOP
        } else {
            CMD_SUSFS_ADD_SUS_PATH
        };
        send_path_cmd(cmd, trimmed)?;
    }
    println!("SUSFS path added (loop={loop_mode}): {trimmed}");
    Ok(())
}

pub fn remove_path(path: &str) -> Result<()> {
    let trimmed = path.trim();
    ensure!(!trimmed.is_empty(), "Path cannot be empty");
    let mut lines = read_cfg_lines(CFG_PATHS);
    let looped = format!("loop:{trimmed}");
    lines.retain(|l| l != trimmed && l != &looped);
    write_cfg_lines(CFG_PATHS, &lines)?;
    println!("SUSFS persisted path removed: {trimmed}");
    Ok(())
}

pub fn add_map(path: &str) -> Result<()> {
    let trimmed = path.trim();
    ensure!(!trimmed.is_empty(), "Map path cannot be empty");
    let mut lines = read_cfg_lines(CFG_MAPS);
    if !lines.iter().any(|l| l == trimmed) {
        lines.push(trimmed.to_string());
        write_cfg_lines(CFG_MAPS, &lines)?;
    }
    if detected_susfs_version().is_some() {
        send_path_cmd(CMD_SUSFS_ADD_SUS_MAP, trimmed)?;
    }
    println!("SUSFS map hidden: {trimmed}");
    Ok(())
}

pub fn remove_map(path: &str) -> Result<()> {
    let trimmed = path.trim();
    ensure!(!trimmed.is_empty(), "Map path cannot be empty");
    let mut lines = read_cfg_lines(CFG_MAPS);
    lines.retain(|l| l != trimmed);
    write_cfg_lines(CFG_MAPS, &lines)?;
    println!("SUSFS persisted map removed: {trimmed}");
    Ok(())
}

pub fn apply_saved_stealth(strict: bool) -> Result<()> {
    ensure!(
        detected_susfs_version().is_some(),
        "SUSFS is not active in the running kernel"
    );

    let mut applied = 0usize;
    if let Some(v) = read_cfg(CFG_HIDE_MOUNTS).filter(|s| !s.is_empty()) {
        if let Err(e) = send_bool_cmd(CMD_SUSFS_HIDE_SUS_MNTS_FOR_NON_SU_PROCS, v == "1") {
            if strict { return Err(e); }
            warn!("SUSFS hide_mounts apply failed: {e:#}");
        } else {
            applied += 1;
        }
    }
    if let Some(v) = read_cfg(CFG_LOG).filter(|s| !s.is_empty()) {
        if let Err(e) = send_bool_cmd(CMD_SUSFS_ENABLE_LOG, v == "1") {
            if strict { return Err(e); }
            warn!("SUSFS log apply failed: {e:#}");
        } else {
            applied += 1;
        }
    }
    if let Some(v) = read_cfg(CFG_AVC_SPOOF).filter(|s| !s.is_empty()) {
        if let Err(e) = send_bool_cmd(CMD_SUSFS_ENABLE_AVC_LOG_SPOOFING, v == "1") {
            if strict { return Err(e); }
            warn!("SUSFS avc_spoof apply failed: {e:#}");
        } else {
            applied += 1;
        }
    }
    if let Some(cmd) = read_cfg(CFG_CMDLINE).filter(|s| !s.is_empty()) {
        if let Err(e) = send_cmdline_cmd(&cmd) {
            if strict { return Err(e); }
            warn!("SUSFS cmdline apply failed: {e:#}");
        } else {
            applied += 1;
        }
    }
    if let Some(rel) = read_cfg(CFG_UNAME_RELEASE).filter(|s| !s.is_empty()) {
        let ver = read_cfg(CFG_UNAME_VERSION).unwrap_or_default();
        if let Err(e) = send_uname_cmd(&rel, &ver) {
            if strict { return Err(e); }
            warn!("SUSFS uname apply failed: {e:#}");
        } else {
            applied += 1;
        }
    }
    for raw in read_cfg_lines(CFG_PATHS) {
        let (cmd, target) = if let Some(stripped) = raw.strip_prefix("loop:") {
            (CMD_SUSFS_ADD_SUS_PATH_LOOP, stripped.trim())
        } else {
            (CMD_SUSFS_ADD_SUS_PATH, raw.as_str())
        };
        if let Err(e) = send_path_cmd(cmd, target) {
            if strict { return Err(e); }
            warn!("SUSFS path '{target}' apply failed: {e:#}");
        } else {
            applied += 1;
        }
    }
    for target in read_cfg_lines(CFG_MAPS) {
        if let Err(e) = send_path_cmd(CMD_SUSFS_ADD_SUS_MAP, &target) {
            if strict { return Err(e); }
            warn!("SUSFS map '{target}' apply failed: {e:#}");
        } else {
            applied += 1;
        }
    }

    println!("SUSFS stealth rules applied ({applied} items)");
    Ok(())
}

pub fn show_status() -> Result<()> {
    let ver = detected_susfs_version().unwrap_or_default();
    let hide_mounts = read_cfg(CFG_HIDE_MOUNTS).is_some_and(|v| v == "1");
    let log_enabled = read_cfg(CFG_LOG).is_some_and(|v| v == "1");
    let avc_spoof = read_cfg(CFG_AVC_SPOOF).is_some_and(|v| v == "1");
    let cmdline = read_cfg(CFG_CMDLINE).unwrap_or_default();
    let uname_rel = read_cfg(CFG_UNAME_RELEASE).unwrap_or_default();
    let uname_ver = read_cfg(CFG_UNAME_VERSION).unwrap_or_default();
    let paths = read_cfg_lines(CFG_PATHS);
    let maps = read_cfg_lines(CFG_MAPS);

    println!("supported={}", !ver.is_empty());
    println!("version={ver}");
    println!("hide_mounts={hide_mounts}");
    println!("log={log_enabled}");
    println!("avc_spoof={avc_spoof}");
    println!("cmdline_len={}", cmdline.len());
    println!("cmdline={cmdline}");
    println!("uname_release={uname_rel}");
    println!("uname_version={uname_ver}");
    println!("path_count={}", paths.len());
    println!("paths={}", paths.join(";"));
    println!("map_count={}", maps.len());
    println!("maps={}", maps.join(";"));
    Ok(())
}
