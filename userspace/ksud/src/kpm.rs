use std::fs;
use std::path::{Path, PathBuf};

use anyhow::{Context, Result, anyhow, ensure};
use libc::{SYS_reboot, syscall};
use log::{info, warn};

const HYDRA_KPM_DIR: &str = "/data/adb/hydra/kpm";
const HYDRA_KPM_AUTOLOAD: &str = "/data/adb/hydra/kpm_autoload";

// Standard KernelPatch / SukiSU SuperCall ABI constants (reboot(2) bridge)
const KSU_INSTALL_MAGIC1: u64 = 0xDEAD_BEEF;
const KSU_KPM_MAGIC2: u64 = 0x544B_504D; // 'TKPM'
const CMD_KPM_PROBE_VER: u64 = 0x70001;
const CMD_KPM_LIST: u64 = 0x70002;
const CMD_KPM_LOAD: u64 = 0x70003;
const CMD_KPM_UNLOAD: u64 = 0x70004;
const CMD_KPM_CONTROL: u64 = 0x70005;
const ERR_KPM_UNSUPPORTED: i32 = 126;

#[repr(C)]
struct KpmCmdPayload {
    arg1: [u8; 256],
    arg2: [u8; 512],
    err: i32,
}

#[derive(Debug, Default)]
pub struct KpmMeta {
    pub name: String,
    pub version: String,
    pub author: String,
    pub license: String,
    pub description: String,
    pub args: String,
}

fn copy_cstr(buf: &mut [u8], value: &str, label: &str) -> Result<()> {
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

fn read_le_u16(data: &[u8], off: usize) -> Result<u16> {
    let slice = data.get(off..off + 2).ok_or_else(|| anyhow!("EOF reading u16"))?;
    Ok(u16::from_le_bytes([slice[0], slice[1]]))
}

fn read_le_u64(data: &[u8], off: usize) -> Result<u64> {
    let slice = data.get(off..off + 8).ok_or_else(|| anyhow!("EOF reading u64"))?;
    Ok(u64::from_le_bytes([
        slice[0], slice[1], slice[2], slice[3], slice[4], slice[5], slice[6], slice[7],
    ]))
}

fn read_cstr(table: &[u8], offset: usize) -> &str {
    let Some(rest) = table.get(offset..) else {
        return "";
    };
    let end = rest.iter().position(|&b| b == 0).unwrap_or(rest.len());
    std::str::from_utf8(&rest[..end]).unwrap_or("")
}

/// Parse ELF64 `.kpm.info` metadata section cleanly without executing untrusted kernel code.
pub fn parse_kpm_meta(bytes: &[u8]) -> Result<KpmMeta> {
    ensure!(bytes.len() >= 64, "File too small to be a valid ELF64 .kpm");
    ensure!(&bytes[0..4] == b"\x7fELF", "Invalid ELF magic header");
    ensure!(bytes[4] == 2, "Only 64-bit ELF64 .kpm modules are supported");
    ensure!(bytes[5] == 1, "Only little-endian ELF64 .kpm modules are supported");

    let e_shoff = usize::try_from(read_le_u64(bytes, 40)?).context("Section offset overflow")?;
    let e_shentsize = usize::from(read_le_u16(bytes, 58)?);
    let e_shnum = usize::from(read_le_u16(bytes, 60)?);
    let e_shstrndx = usize::from(read_le_u16(bytes, 62)?);

    ensure!(e_shentsize >= 64 && e_shnum > 0, "Missing ELF section table");
    ensure!(e_shstrndx < e_shnum, "Invalid e_shstrndx");

    let shstr_hdr_off = e_shoff
        .checked_add(e_shstrndx * e_shentsize)
        .ok_or_else(|| anyhow!("shstrndx offset overflow"))?;
    let shstr_off = usize::try_from(read_le_u64(bytes, shstr_hdr_off + 24)?)?;
    let shstr_size = usize::try_from(read_le_u64(bytes, shstr_hdr_off + 32)?)?;
    let shstr = bytes
        .get(shstr_off..shstr_off.saturating_add(shstr_size))
        .ok_or_else(|| anyhow!("Invalid .shstrtab bounds"))?;

    let mut meta = KpmMeta::default();
    let mut found = false;

    for idx in 0..e_shnum {
        let hdr_off = e_shoff
            .checked_add(idx * e_shentsize)
            .ok_or_else(|| anyhow!("Section header overflow"))?;
        if hdr_off + 64 > bytes.len() {
            break;
        }
        let sh_name_slice = &bytes[hdr_off..hdr_off + 4];
        let sh_name_off = u32::from_le_bytes([
            sh_name_slice[0],
            sh_name_slice[1],
            sh_name_slice[2],
            sh_name_slice[3],
        ]) as usize;
        let name = read_cstr(shstr, sh_name_off);
        if name == ".kpm.info" {
            let sec_off = usize::try_from(read_le_u64(bytes, hdr_off + 24)?)?;
            let sec_size = usize::try_from(read_le_u64(bytes, hdr_off + 32)?)?;
            let sec = bytes
                .get(sec_off..sec_off.saturating_add(sec_size))
                .ok_or_else(|| anyhow!("Invalid .kpm.info bounds"))?;
            found = true;
            for raw_entry in sec.split(|&b| b == 0) {
                let entry = std::str::from_utf8(raw_entry).unwrap_or("").trim();
                if let Some((k, v)) = entry.split_once('=') {
                    match k.trim() {
                        "name" => meta.name = v.trim().to_string(),
                        "version" => meta.version = v.trim().to_string(),
                        "author" => meta.author = v.trim().to_string(),
                        "license" => meta.license = v.trim().to_string(),
                        "description" => meta.description = v.trim().to_string(),
                        "args" => meta.args = v.trim().to_string(),
                        _ => {}
                    }
                }
            }
            break;
        }
    }

    ensure!(found, "ELF64 binary does not contain a .kpm.info section");
    Ok(meta)
}

fn runtime_probe_version() -> Option<String> {
    let mut payload = KpmCmdPayload {
        arg1: [0; 256],
        arg2: [0; 512],
        err: ERR_KPM_UNSUPPORTED,
    };
    unsafe {
        syscall(
            SYS_reboot,
            KSU_INSTALL_MAGIC1,
            KSU_KPM_MAGIC2,
            CMD_KPM_PROBE_VER,
            &raw mut payload,
        );
    }
    if payload.err != 0 {
        return None;
    }
    let end = payload.arg1.iter().position(|&b| b == 0).unwrap_or(256);
    let ver = String::from_utf8_lossy(&payload.arg1[..end]).trim().to_string();
    Some(if ver.is_empty() { "ready".to_string() } else { ver })
}

fn invoke_kpm_cmd(cmd: u64, arg1: &str, arg2: &str) -> Result<String> {
    let mut payload = KpmCmdPayload {
        arg1: [0; 256],
        arg2: [0; 512],
        err: ERR_KPM_UNSUPPORTED,
    };
    if !arg1.is_empty() {
        copy_cstr(&mut payload.arg1, arg1, "kpm arg1")?;
    }
    if !arg2.is_empty() {
        copy_cstr(&mut payload.arg2, arg2, "kpm arg2")?;
    }
    unsafe {
        syscall(
            SYS_reboot,
            KSU_INSTALL_MAGIC1,
            KSU_KPM_MAGIC2,
            cmd,
            &raw mut payload,
        );
    }
    if payload.err == ERR_KPM_UNSUPPORTED {
        bail_unsupported()?;
    }
    ensure!(payload.err == 0, "KPM supercall failed (err={})", payload.err);
    let end = payload.arg2.iter().position(|&b| b == 0).unwrap_or(512);
    Ok(String::from_utf8_lossy(&payload.arg2[..end]).trim().to_string())
}

fn bail_unsupported() -> Result<()> {
    Err(anyhow!(
        "KPM runtime is not embedded in this stock GKI LKM kernel (Beta: stage/inspect works; runtime execution requires a KPM-enabled kernel)"
    ))
}

fn validate_kpm_name(raw: &str) -> Result<&str> {
    let s = raw.trim();
    ensure!(
        !s.is_empty()
            && !s.contains('/')
            && !s.contains("..")
            && s.bytes().all(|b| b.is_ascii_alphanumeric() || matches!(b, b'.' | b'_' | b'-')),
        "Invalid KPM module name '{s}'"
    );
    Ok(s)
}

pub fn autoload_enabled() -> bool {
    fs::read_to_string(HYDRA_KPM_AUTOLOAD)
        .ok()
        .is_some_and(|v| v.trim() == "1")
}

pub fn set_autoload(enabled: bool) -> Result<()> {
    fs::create_dir_all(HYDRA_KPM_DIR)?;
    fs::write(HYDRA_KPM_AUTOLOAD, if enabled { "1\n" } else { "0\n" })?;
    println!("kpm_autoload={enabled}");
    Ok(())
}

pub fn list_staged_files() -> Vec<PathBuf> {
    let Ok(entries) = fs::read_dir(HYDRA_KPM_DIR) else {
        return Vec::new();
    };
    let mut files: Vec<PathBuf> = entries
        .flatten()
        .map(|e| e.path())
        .filter(|p| p.is_file() && p.extension().and_then(|s| s.to_str()) == Some("kpm"))
        .collect();
    files.sort();
    files
}

pub fn status() -> Result<()> {
    let rt = runtime_probe_version();
    let staged = list_staged_files();
    println!("beta=true");
    println!("runtime_supported={}", rt.is_some());
    println!("runtime_version={}", rt.unwrap_or_default());
    println!("autoload={}", autoload_enabled());
    println!("staged_count={}", staged.len());
    for path in staged {
        let fname = path.file_name().and_then(|s| s.to_str()).unwrap_or("");
        let meta = fs::read(&path)
            .ok()
            .and_then(|b| parse_kpm_meta(&b).ok())
            .unwrap_or_default();
        println!(
            "staged={fname}|name={}|version={}|author={}|desc={}",
            meta.name,
            meta.version,
            meta.author,
            meta.description.replace('|', " ")
        );
    }
    Ok(())
}

pub fn info(file: &str) -> Result<()> {
    let bytes = fs::read(file).with_context(|| format!("Failed to read {file}"))?;
    let meta = parse_kpm_meta(&bytes)?;
    println!("file={file}");
    println!("name={}", meta.name);
    println!("version={}", meta.version);
    println!("author={}", meta.author);
    println!("license={}", meta.license);
    println!("description={}", meta.description);
    println!("args={}", meta.args);
    Ok(())
}

pub fn store(src: &str) -> Result<()> {
    let bytes = fs::read(src).with_context(|| format!("Failed to read {src}"))?;
    let meta = parse_kpm_meta(&bytes)?;
    let raw_stem = Path::new(src)
        .file_stem()
        .and_then(|s| s.to_str())
        .unwrap_or("module");
    let chosen = if meta.name.is_empty() { raw_stem } else { meta.name.as_str() };
    let clean: String = chosen
        .chars()
        .map(|c| if c.is_ascii_alphanumeric() || matches!(c, '.' | '_' | '-') { c } else { '_' })
        .collect();
    let file_name = if clean.ends_with(".kpm") {
        clean
    } else {
        format!("{clean}.kpm")
    };
    validate_kpm_name(&file_name)?;
    fs::create_dir_all(HYDRA_KPM_DIR)?;
    let dest = Path::new(HYDRA_KPM_DIR).join(&file_name);
    fs::write(&dest, bytes).with_context(|| format!("Failed to store {}", dest.display()))?;
    println!("Stored KPM (Beta): {} ({})", dest.display(), meta.version);
    Ok(())
}

pub fn remove(name: &str) -> Result<()> {
    let valid = validate_kpm_name(name)?;
    let file_name = if valid.ends_with(".kpm") {
        valid.to_string()
    } else {
        format!("{valid}.kpm")
    };
    let target = Path::new(HYDRA_KPM_DIR).join(file_name);
    if target.exists() {
        fs::remove_file(&target)?;
    }
    println!("Removed staged KPM: {valid}");
    Ok(())
}

pub fn list_loaded() -> Result<()> {
    let out = invoke_kpm_cmd(CMD_KPM_LIST, "", "")?;
    println!("{out}");
    Ok(())
}

pub fn load(file: &str, args: Option<&str>) -> Result<()> {
    let path = Path::new(file);
    ensure!(path.is_file(), "KPM file not found: {file}");
    let bytes = fs::read(path)?;
    let _ = parse_kpm_meta(&bytes)?;
    let out = invoke_kpm_cmd(CMD_KPM_LOAD, file, args.unwrap_or(""))?;
    println!("{}", if out.is_empty() { format!("Loaded KPM: {file}") } else { out });
    Ok(())
}

pub fn unload(name: &str) -> Result<()> {
    let clean = validate_kpm_name(name)?;
    let out = invoke_kpm_cmd(CMD_KPM_UNLOAD, clean, "")?;
    println!("{}", if out.is_empty() { format!("Unloaded KPM: {clean}") } else { out });
    Ok(())
}

pub fn control(name: &str, args: &str) -> Result<()> {
    let clean = validate_kpm_name(name)?;
    let out = invoke_kpm_cmd(CMD_KPM_CONTROL, clean, args)?;
    println!("{out}");
    Ok(())
}

pub fn init_kpm_on_boot() {
    if !autoload_enabled() {
        return;
    }
    if runtime_probe_version().is_none() {
        info!("KPM auto-load enabled (Beta), but kernel KPM runtime is unavailable; skipping");
        return;
    }
    for file in list_staged_files() {
        let Some(s) = file.to_str() else { continue };
        if let Err(e) = load(s, None) {
            warn!("KPM (Beta) auto-load failed for {s}: {e:#}");
        }
    }
}
