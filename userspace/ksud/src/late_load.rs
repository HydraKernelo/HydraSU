use anyhow::{Context, Result};
use chrono::Utc;
use log::{info, warn};
use rustix::cstr;
use std::fs::{self, OpenOptions};
use std::io::Write;
use std::path::Path;
use std::process::Command;
use std::time::Instant;

use crate::module::{ScriptWait, handle_updated_modules, prune_modules};
use crate::{assets, defs, init_event, metamodule, restorecon, utils};

const LATE_LOAD_LOG_PATH: &str = "/data/adb/hydra/late_load.log";

fn reset_late_load_log() {
    if let Some(parent) = Path::new(LATE_LOAD_LOG_PATH).parent() {
        let _ = fs::create_dir_all(parent);
    }
    let _ = fs::write(LATE_LOAD_LOG_PATH, "");
}

fn log_stage(msg: &str) {
    info!("{msg}");
    if let Some(parent) = Path::new(LATE_LOAD_LOG_PATH).parent() {
        let _ = fs::create_dir_all(parent);
    }
    if let Ok(mut f) = OpenOptions::new()
        .create(true)
        .append(true)
        .open(LATE_LOAD_LOG_PATH)
    {
        let ts = Utc::now().to_rfc3339();
        let _ = writeln!(f, "[{ts}] {msg}");
    }
}

fn dump_process_info(label: &str) {
    use rustix::process::{getgid, getgroups, getpid, getuid};

    let pid = getpid().as_raw_nonzero();
    let uid = getuid().as_raw();
    let gid = getgid().as_raw();
    let groups: Vec<String> = getgroups()
        .unwrap_or_default()
        .iter()
        .map(|g| g.as_raw().to_string())
        .collect();
    let selinux = std::fs::read_to_string("/proc/self/attr/current")
        .unwrap_or_else(|_| "unknown".to_string());
    let seccomp = std::fs::read_to_string("/proc/self/status")
        .ok()
        .and_then(|s| {
            s.lines()
                .find(|l| l.starts_with("Seccomp:"))
                .map(|l| l.trim().to_string())
        })
        .unwrap_or_else(|| "unknown".to_string());

    log_stage(&format!(
        "[{label}] pid={pid}, uid={uid}, gid={gid}, groups=[{}], selinux={}, {seccomp}",
        groups.join(","),
        selinux.trim(),
    ));
}

pub fn run(package_name: &str, kmi: Option<String>, allow_shell: bool) -> Result<()> {
    utils::daemonize(false)?;
    reset_late_load_log();
    log_stage("late-load command triggered");
    dump_process_info("late-load start");

    // 1. Check if KernelSU is already loaded
    if ksuinit::has_kernelsu() {
        log_stage("KernelSU already loaded, skip loading ko");
    } else {
        // 2. Detect current KMI version
        let kmi = kmi.map_or_else(
            || crate::boot_patch::get_current_kmi().context("Failed to detect current KMI version"),
            Ok,
        )?;
        log_stage(&format!("Detected KMI: {kmi}"));

        // 3. Get kernelsu.ko from embedded assets
        let ko_name = format!("{kmi}_kernelsu.ko");
        let ko_data = assets::get_asset_data(&ko_name)
            .with_context(|| format!("Failed to get {ko_name} from assets"))?;

        // 4. Load kernelsu.ko from memory with manual relocation
        log_stage(&format!("Loading kernelsu.ko for KMI {kmi}"));
        // bundled flag is meaningless in jailbreak mode since we can't flash boot to update it.
        let params = if allow_shell {
            cstr!("allow_shell=1")
        } else {
            cstr!("")
        };
        if let Err(e) = ksuinit::load_module(&ko_data, params) {
            log_stage(&format!("Failed to load kernelsu.ko: {e:#}"));
            return Err(e).context("Failed to load kernelsu.ko");
        }
        log_stage("kernelsu.ko loaded successfully");
        dump_process_info("after load_module");
    }

    // We need to reset stdin/stdout/stderr; otherwise, sending file descriptors via cmd transactions
    // will be blocked by SELinux because its fsec->sid is still u:r:su:s0 instead of u:r:ksu:s0.
    utils::reset_std()?;

    // Late-load inherits the caller's mount namespace, so switch to init's.
    utils::switch_mnt_ns(1).context("Failed to switch to init mount namespace")?;

    utils::umask(0);

    if let Err(e) = crate::module_config::clear_all_temp_configs() {
        warn!("clear temp configs failed: {e}");
    }

    utils::install(None).context("Failed to install ksud")?;

    crate::module::init_module_dirs();
    crate::hot_install::clean_trash();

    // 5. Handle module updates
    if let Err(e) = handle_updated_modules() {
        warn!("handle updated modules failed: {e}");
    }

    if let Err(e) = prune_modules() {
        warn!("prune modules failed: {e}");
    }

    if let Err(e) = restorecon::restorecon() {
        warn!("restorecon failed: {e}");
    }

    // 6. Load SELinux rules
    if crate::module::load_sepolicy_rule().is_err() {
        warn!("load sepolicy.rule failed");
    }

    if let Err(e) = crate::profile::apply_sepolies() {
        warn!("apply root profile sepolicy failed: {e}");
    }

    // 7. Initialize features
    crate::feature::init_forced_features();
    if let Err(e) = crate::feature::init_features() {
        log_stage(&format!("init features failed: {e}"));
    }

    // 7.5. Replay SUSFS auto-load and stealth configuration in jailbreak mode
    if let Err(e) = crate::susfsd::load_if_autoload_enabled() {
        log_stage(&format!("SUSFS auto-load skipped/failed: {e:#}"));
    }
    crate::susfsd::init_stealth_on_boot();
    log_stage("SUSFS stealth rules replayed in late-load");

    // 8. Execute late-load stage scripts with a shared boot deadline
    let wait = ScriptWait::Until(Instant::now() + defs::BOOT_STAGE_TIMEOUT);
    log_stage("Running late-load stage scripts");
    init_event::run_stage("late-load", wait);

    // 9. Load system.prop
    if let Err(e) = crate::module::load_system_prop() {
        warn!("load system.prop failed: {e}");
    }

    // 10. Execute metamodule mount script (OverlayFS)
    if let Err(e) = metamodule::exec_mount_script(defs::MODULE_DIR) {
        warn!("execute metamodule mount failed: {e}");
    }

    // 11. Execute post-mount stage scripts using the same deadline
    log_stage("Running post-mount stage scripts");
    init_event::run_stage("post-mount", wait);

    // 12. Execute service stage scripts (non-blocking)
    log_stage("Running service stage scripts");
    init_event::run_stage("service", ScriptWait::NoWait);

    // 13. Execute boot-completed stage scripts (non-blocking)
    log_stage("Running boot-completed stage scripts");
    init_event::run_stage("boot-completed", ScriptWait::NoWait);

    // 14. Restart Manager so it gets a fresh ksu fd from the newly loaded kernel module
    log_stage(&format!("Restarting HydraSU Manager {package_name}"));
    let _ = Command::new("am").args(["force-stop", package_name]).status();
    let _ = Command::new("am")
        .args([
            "start",
            "-n",
            &format!("{package_name}/com.rifsxd.ksunext.ui.MainActivity"),
        ])
        .status();

    Ok(())
}
