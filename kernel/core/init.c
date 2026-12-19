#include <linux/random.h>
#include <linux/export.h>
#include <linux/fs.h>
#include <linux/kobject.h>
#include <linux/module.h>
#include <linux/utsname.h>
#include <linux/rcupdate.h>
#include <linux/sched.h>
#include <asm/page.h>
#include <linux/workqueue.h>
#include <linux/delay.h>
#include <linux/mutex.h>

#include "policy/allowlist.h"
#include "policy/app_profile.h"
#include "policy/feature.h"
#include "klog.h" // IWYU pragma: keep
#include "manager/manager_observer.h"
#include "manager/throne_tracker.h"
#include "hook/syscall_event_bridge.h"
#include "hook/syscall_hook_manager.h"
#include "hook/lsm_hook.h"
#include "hook/patch_memory.h"
#include "runtime/ksud.h"
#include "runtime/ksud_boot.h"
#include "supercall/supercall.h"
#include "ksu.h"
#include "infra/file_wrapper.h"
#include "selinux/selinux.h"
#include "hook/syscall_hook.h"
#include "feature/adb_root.h"
#include "feature/selinux_hide.h"
#include "feature/module_blacklist.h"
#include "feature/shell_su_adb_only.h"
#include "feature/sulog.h"
#include "feature/pathhide.h"
#include "infra/symbol_resolver.h"
#include "preinit/preinit.h"

#if defined(__x86_64__) && !defined(CONFIG_KSU_X86_PATCH_SYSCALL_DISPATCHER)
#include <asm/cpufeature.h>
#include <linux/version.h>
#ifndef X86_FEATURE_INDIRECT_SAFE
#error "FATAL: Your kernel is missing the indirect syscall bypass patches!"
#endif
#endif

// workaround for A12-5.10 kernel
// Some third-party kernel (e.g. linegaeOS) uses wrong toolchain, which supports
// CC_HAVE_STACKPROTECTOR_SYSREG while gki's toolchain doesn't.
// Therefore, ksu lkm, which uses gki toolchain, requires this __stack_chk_guard,
// while those third-party kernel can't provide.
// Thus, we manually provide it instead of using kernel's
#if defined(CONFIG_STACKPROTECTOR) &&                                          \
    (defined(CONFIG_ARM64) && defined(MODULE) &&                               \
     !defined(CONFIG_STACKPROTECTOR_PER_TASK))
#include <linux/stackprotector.h>
#include <linux/random.h>
unsigned long __stack_chk_guard __ro_after_init
    __attribute__((visibility("hidden")));

__attribute__((no_stack_protector)) void __init ksu_setup_stack_chk_guard()
{
    unsigned long canary;

    /* Try to get a semi random initial value. */
    get_random_bytes(&canary, sizeof(canary));
    canary ^= LINUX_VERSION_CODE;
    canary &= CANARY_MASK;
    __stack_chk_guard = canary;
}

__attribute__((naked)) int __init kernelsu_init_early(void)
{
    asm("mov x19, x30;\n"
        "bl ksu_setup_stack_chk_guard;\n"
        "mov x30, x19;\n"
        "b kernelsu_init;\n");
}
#define NEED_OWN_STACKPROTECTOR 1
#else
#define NEED_OWN_STACKPROTECTOR 0
#endif

struct cred *ksu_cred;
bool ksu_late_loaded;

#ifdef CONFIG_KSU_DEBUG
bool allow_shell = true;
#else
bool allow_shell = false;
#endif
module_param(allow_shell, bool, 0);

bool ksu_no_custom_rc = false;
module_param_named(norc, ksu_no_custom_rc, bool, 0);

#ifdef MODULE
bool ksu_bundled = false;
module_param_named(bundled, ksu_bundled, bool, 0);
#endif

/* HydraSU stealth: read a small config file from /data/adb/hydra/ */
static int ksu_read_cfg(const char *path, char *buf, size_t size)
{
	const struct cred *saved = NULL;
	struct file *fp;
	loff_t pos = 0;
	ssize_t n;

	if (size < 1)
		return -1;
	if (ksu_cred)
		saved = override_creds(ksu_cred);
	fp = filp_open(path, O_RDONLY, 0);
	if (IS_ERR(fp)) {
		if (saved)
			revert_creds(saved);
		return -1;
	}
	n = kernel_read(fp, buf, size - 1, &pos);
	fput(fp);
	if (saved)
		revert_creds(saved);
	if (n <= 0)
		return -1;
	buf[n] = '\0';
	return (int)n;
}

/* HydraSU stealth: sync /proc/version banner in place with active uname release.
 * The banner lives in .rodata (often huge/section-mapped on ARM64), so unlock/write
 * safely via ksu_patch_text fixmap chunked by page boundaries instead of set_memory_rw. */
static DEFINE_MUTEX(ksu_uname_mutex);
static size_t ksu_banner_cap;
static char ksu_orig_banner[512];
static char ksu_banner_tmp[512];
static char ksu_orig_release[__NEW_UTS_LEN + 1];
static char ksu_last_custom[__NEW_UTS_LEN + 1];
static int ksu_uname_applied;
static int ksu_uname_tries;

static int ksu_patch_rodata(void *dst, char *src, size_t len)
{
	size_t off = 0;

	while (off < len) {
		unsigned long cur = (unsigned long)dst + off;
		size_t page_rem = PAGE_SIZE - (cur & ~PAGE_MASK);
		size_t chunk = (len - off) < page_rem ? (len - off) : page_rem;
		int ret = ksu_patch_text((void *)cur, src + off, chunk,
					 KSU_PATCH_TEXT_FLUSH_DCACHE);
		if (ret)
			return ret;
		off += chunk;
	}
	return 0;
}

static void ksu_stealth_sync_banner(const char *target_rel)
{
	unsigned long addr = find_kernel_symbol_exact("linux_banner");
	char *banner, *orig_paren;
	int written;

	if (!addr)
		return;
	banner = (char *)addr;
	if (!ksu_banner_cap) {
		size_t cap;

		if (strncmp(banner, "Linux version ", 14) != 0)
			return;
		cap = strlen(banner);
		if (cap == 0 || cap >= sizeof(ksu_orig_banner))
			return;
		strscpy(ksu_orig_banner, banner, sizeof(ksu_orig_banner));
		ksu_banner_cap = cap;
	}

	orig_paren = strchr(ksu_orig_banner + 14, '(');
	if (!target_rel || !target_rel[0] || !orig_paren ||
	    (ksu_orig_release[0] && strcmp(target_rel, ksu_orig_release) == 0)) {
		memcpy(ksu_banner_tmp, ksu_orig_banner, ksu_banner_cap + 1);
	} else {
		written = scnprintf(ksu_banner_tmp, sizeof(ksu_banner_tmp),
				    "Linux version %s %s", target_rel, orig_paren);
		if (written <= 0)
			return;
		if ((size_t)written > ksu_banner_cap) {
			if (ksu_banner_cap > 1 &&
			    ksu_orig_banner[ksu_banner_cap - 1] == '\n') {
				ksu_banner_tmp[ksu_banner_cap - 1] = '\n';
			}
			ksu_banner_tmp[ksu_banner_cap] = '\0';
		} else if ((size_t)written < ksu_banner_cap) {
			memset(ksu_banner_tmp + written, 0,
			       ksu_banner_cap - (size_t)written + 1);
		} else {
			ksu_banner_tmp[ksu_banner_cap] = '\0';
		}
	}

	ksu_patch_rodata(banner, ksu_banner_tmp, ksu_banner_cap);
}

static void ksu_uname_work_fn(struct work_struct *ws);
static DECLARE_DELAYED_WORK(ksu_uname_work, ksu_uname_work_fn);
/* standalone grant polling - separate fn keeps stack frames small (v1.1.3) */
static char grant_buf[2048];
static struct app_profile grant_fresh;

static void ksu_grant_poll(void)
{
	if (ksu_read_cfg("/data/adb/hydra/allow_uids", grant_buf, sizeof(grant_buf) - 1) > 0) {
		char *line = grant_buf;
		while (line && *line) {
			char *eol = strchr(line, '\n');
			if (eol)
				*eol = '\0';
			int revoke = (*line == '!');
			u32 uid = (u32)simple_strtol(revoke ? line + 1 : line, NULL, 10);
			if (uid >= FIRST_APPLICATION_UID && uid <= LAST_APPLICATION_UID) {
				bool now = ksu_is_allow_uid(uid);
				if (!revoke && !now) {
					struct app_profile *p = ksu_get_app_profile(uid);
										bool fresh_used = false;
					if (!p) {
						memset(&grant_fresh, 0, sizeof(grant_fresh));
						grant_fresh.version = KSU_APP_PROFILE_VER;
						strscpy(grant_fresh.key, "hydra_console", sizeof(grant_fresh.key));
						grant_fresh.curr_uid = uid;
						grant_fresh.allow_su = true;
						grant_fresh.rp_config.use_default = true;
						strscpy_pad(grant_fresh.rp_config.profile.selinux_domain, "u:r:su:s0",
							sizeof(grant_fresh.rp_config.profile.selinux_domain));
						grant_fresh.rp_config.profile.uid = uid;
						p = &grant_fresh;
						fresh_used = true;
					} else {
						p->allow_su = true;
						p->rp_config.use_default = true;
						if (strnlen(p->rp_config.profile.selinux_domain,
							sizeof(p->rp_config.profile.selinux_domain)) == 0) {
							strscpy_pad(p->rp_config.profile.selinux_domain, "u:r:su:s0",
								sizeof(p->rp_config.profile.selinux_domain));
						}
					}
					ksu_set_app_profile(p);
					if (!fresh_used)
						ksu_put_app_profile(p);
				} else if (revoke && now) {
					struct app_profile *p = ksu_get_app_profile(uid);
					if (p) {
						p->allow_su = false;
						p->nrp_config.use_default = true;
						ksu_set_app_profile(p);
						ksu_put_app_profile(p);
					}
				}
			}
			line = eol ? eol + 1 : NULL;
		}
	}
}

/* mode: -1 = poll /data/adb/hydra/uname_hide; 0 = force disable/restore;
 *        1 = enable/apply if needed; 2 = force re-apply / re-randomize.
 * Caller must hold ksu_uname_mutex. */
static void ksu_apply_uname_locked(int mode)
{
	static char flag[8];
	static char custom[__NEW_UTS_LEN + 1];
	static char newrel[__NEW_UTS_LEN + 1];
	static char suffix[48];
	const char hexc[] = "0123456789abcdef";
	char *base, *dash;
	size_t n;
	int i, sl, hide;

	custom[0] = '\0';
	newrel[0] = '\0';

	if (mode < 0) {
		flag[0] = flag[1] = '\0';
		hide = ksu_read_cfg("/data/adb/hydra/uname_hide", flag,
				    sizeof(flag) - 1);
		if (hide <= 0)
			return;
		mode = (flag[0] == '1') ? 1 : 0;
	}

	if (mode == 0) {
		if (ksu_uname_applied && ksu_orig_release[0]) {
			strscpy(init_uts_ns.name.release, ksu_orig_release,
				sizeof(init_uts_ns.name.release));
			ksu_stealth_sync_banner(ksu_orig_release);
		}
		ksu_last_custom[0] = '\0';
		ksu_uname_applied = 0;
		return;
	}

	if (ksu_read_cfg("/data/adb/hydra/uname_name", custom, __NEW_UTS_LEN) > 0) {
		char *e = custom + strlen(custom);
		while (e > custom && (e[-1] == '\n' || e[-1] == '\r' || e[-1] == ' '))
			*--e = '\0';
	}

	if (mode < 2 && ksu_uname_applied && strcmp(custom, ksu_last_custom) == 0)
		return;

	if (!ksu_orig_release[0])
		strscpy(ksu_orig_release, init_uts_ns.name.release,
			sizeof(ksu_orig_release));
	base = ksu_orig_release[0] ? ksu_orig_release : init_uts_ns.name.release;
	if (custom[0]) {
		strscpy(newrel, custom, sizeof(newrel));
	} else {
		dash = strchr(base, '-');
		n = dash ? (size_t)(dash - base) : strlen(base);
		if (n > __NEW_UTS_LEN - 40)
			n = __NEW_UTS_LEN - 40;
		memcpy(newrel, base, n);
		newrel[n] = '\0';
#if LINUX_VERSION_CODE < KERNEL_VERSION(5, 15, 0)
		scnprintf(suffix, sizeof(suffix), "-android12-0-g");
#elif LINUX_VERSION_CODE < KERNEL_VERSION(6, 1, 0)
		scnprintf(suffix, sizeof(suffix), "-android13-0-g");
#elif LINUX_VERSION_CODE < KERNEL_VERSION(6, 6, 0)
		scnprintf(suffix, sizeof(suffix), "-android14-0-g");
#elif LINUX_VERSION_CODE < KERNEL_VERSION(6, 12, 0)
		scnprintf(suffix, sizeof(suffix), "-android15-0-g");
#elif LINUX_VERSION_CODE < KERNEL_VERSION(6, 18, 0)
		scnprintf(suffix, sizeof(suffix), "-android16-0-g");
#else
		scnprintf(suffix, sizeof(suffix), "-android17-0-g");
#endif
		sl = strlen(suffix);
		for (i = 0; i < 12; i++) {
			u8 rb;
			get_random_bytes(&rb, 1);
			suffix[sl + i] = hexc[rb % 16];
			suffix[sl + i + 1] = '\0';
		}
		strncat(newrel, suffix, sizeof(newrel) - strlen(newrel) - 1);
	}
	strscpy(init_uts_ns.name.release, newrel,
		sizeof(init_uts_ns.name.release));
	ksu_stealth_sync_banner(newrel);
	strscpy(ksu_last_custom, custom, sizeof(ksu_last_custom));
	ksu_uname_applied = 1;
}

static int hydra_uname_get_handler(u64 *value)
{
	mutex_lock(&ksu_uname_mutex);
	*value = ksu_uname_applied ? 1 : 0;
	mutex_unlock(&ksu_uname_mutex);
	return 0;
}

static int hydra_uname_set_handler(u64 value)
{
	int mode = (value == 0) ? 0 : (value >= 2 ? 2 : 1);

	mutex_lock(&ksu_uname_mutex);
	ksu_apply_uname_locked(mode);
	mutex_unlock(&ksu_uname_mutex);
	return 0;
}

static const struct ksu_feature_handler hydra_uname_handler = {
	.feature_id = KSU_FEATURE_HYDRA_UNAME,
	.name = "hydra_uname",
	.get_handler = hydra_uname_get_handler,
	.set_handler = hydra_uname_set_handler,
};

static int hydra_pathhide_get_handler(u64 *value)
{
	*value = ksu_pathhide_is_enabled() ? 1 : 0;
	return 0;
}

static int hydra_pathhide_set_handler(u64 value)
{
	if (value >= 2) {
		ksu_pathhide_load_config();
		ksu_pathhide_set_enabled(true);
	} else {
		ksu_pathhide_set_enabled(value != 0);
	}
	return 0;
}

static const struct ksu_feature_handler hydra_pathhide_handler = {
	.feature_id = KSU_FEATURE_HYDRA_PATHHIDE,
	.name = "hydra_pathhide",
	.get_handler = hydra_pathhide_get_handler,
	.set_handler = hydra_pathhide_set_handler,
};

static int hydra_rescue_get_handler(u64 *value)
{
	*value = ksu_get_hydra_rescue_state();
	return 0;
}

static int hydra_rescue_set_handler(u64 value)
{
	return ksu_set_hydra_rescue_mode(value);
}

static const struct ksu_feature_handler hydra_rescue_handler = {
	.feature_id = KSU_FEATURE_HYDRA_RESCUE,
	.name = "hydra_rescue",
	.get_handler = hydra_rescue_get_handler,
	.set_handler = hydra_rescue_set_handler,
};

static void ksu_uname_work_fn(struct work_struct *ws)
{
	static char ph_flag[8];

	mutex_lock(&ksu_uname_mutex);
	ksu_apply_uname_locked(-1);
	mutex_unlock(&ksu_uname_mutex);

	ph_flag[0] = ph_flag[1] = '\0';
	if (ksu_read_cfg("/data/adb/hydra/pathhide_enable", ph_flag, sizeof(ph_flag) - 1) > 0) {
		ksu_pathhide_set_enabled(ph_flag[0] == '1');
	}

	ksu_grant_poll();

	/* permanent watcher: 5s for the first hour, then every 60s forever */
	ksu_uname_tries++;
	if (ksu_uname_tries < 720)
		schedule_delayed_work(&ksu_uname_work, msecs_to_jiffies(5000));
	else
		schedule_delayed_work(&ksu_uname_work, msecs_to_jiffies(60000));
}

int __init kernelsu_init(void)
{
	int ret;

#ifdef KSU_MANAGER_PACKAGE
	pr_info("welcome to KernelSU version " __stringify(KERNEL_SU_VERSION) ", package name " KSU_MANAGER_PACKAGE "\n");
#else
	pr_info("welcome to KernelSU version " __stringify(KERNEL_SU_VERSION) "\n");
#endif
#if defined(__x86_64__) && !defined(CONFIG_KSU_X86_PATCH_SYSCALL_DISPATCHER)
    // If the kernel has the hardening patch, X86_FEATURE_INDIRECT_SAFE must be set
    if (!boot_cpu_has(X86_FEATURE_INDIRECT_SAFE)) {
        pr_alert("*************************************************************");
        pr_alert("**     NOTICE NOTICE NOTICE NOTICE NOTICE NOTICE NOTICE    **");
        pr_alert("**                                                         **");
        pr_alert("**        X86_FEATURE_INDIRECT_SAFE is not enabled!        **");
        pr_alert("**      KernelSU will abort initialization to prevent      **");
        pr_alert("**                     kernel panic.                       **");
        pr_alert("**                                                         **");
        pr_alert("**     NOTICE NOTICE NOTICE NOTICE NOTICE NOTICE NOTICE    **");
        pr_alert("*************************************************************");
        return -ENOSYS;
    }
#endif

#ifdef MODULE
	ksu_late_loaded = (current->pid != 1);
#else
	ksu_late_loaded = false;
#endif

#ifdef CONFIG_KSU_DEBUG
	pr_alert("*************************************************************");
	pr_alert("**     NOTICE NOTICE NOTICE NOTICE NOTICE NOTICE NOTICE    **");
	pr_alert("**                                                         **");
	pr_alert("**         You are running KernelSU in DEBUG mode          **");
	pr_alert("**                                                         **");
	pr_alert("**     NOTICE NOTICE NOTICE NOTICE NOTICE NOTICE NOTICE    **");
	pr_alert("*************************************************************");
#endif
	if (allow_shell) {
		pr_alert("shell is allowed at init!");
	}

	ksu_cred = prepare_creds();
	if (!ksu_cred) {
		pr_err("prepare cred failed!\n");
		return -ENOSYS;
	}

	pr_info("initializing symbol resolver\n");
	ksu_init_symbol_resolver();

	ret = ksu_selinux_inode_init();
	if (ret) {
		put_cred(ksu_cred);
		ksu_cred = NULL;
		return ret;
	}

	ksu_syscall_hook_init();

	// Block modules early, before vendor modules are loaded in second stage.
	ksu_module_blacklist_init();

	ksu_feature_init();
	ksu_register_feature_handler(&hydra_uname_handler);
	ksu_register_feature_handler(&hydra_pathhide_handler);
	ksu_register_feature_handler(&hydra_rescue_handler);
	ksu_sulog_init();
	ksu_adb_root_init();
	ksu_lsm_hook_init();
	ksu_selinux_hide_init();
	ksu_shell_su_adb_only_init();

	ksu_supercalls_init();
	ksu_app_profile_init();

	if (ksu_late_loaded) {
		pr_info("late load mode, skipping kprobe hooks\n");

		apply_kernelsu_rules();
		cache_sid();
		setup_ksu_cred();

		// Grant current process (ksud late-load) root
		// with KSU SELinux domain before enforcing SELinux, so it
		// can continue to access /data/app etc. after enforcement.
		escape_to_root_for_init();

		ksu_allowlist_init();
		ksu_load_allow_list();

		ksu_stop_ksud_execve_hook();
		ksu_syscall_hook_manager_init();

		ksu_throne_tracker_init();
		ksu_observer_init();
		ksu_file_wrapper_init();

		ksu_boot_completed = true;
		track_throne(false);

		ksu_feature_apply_forced();

		if (!getenforce()) {
			pr_info("Permissive SELinux, enforcing\n");
			setenforce(true);
		}

	} else {
		ksu_syscall_hook_manager_init();

		ksu_allowlist_init();

		ksu_throne_tracker_init();

		ksu_ksud_init();

		ksu_preinit_init();

		ksu_file_wrapper_init();
	}

#ifdef MODULE
#ifndef CONFIG_KSU_DEBUG
	kobject_del(&THIS_MODULE->mkobj.kobj);
	/* HydraSU stealth: also remove from the modules list so that
	 * /proc/modules and lsmod show nothing (Diamorphine technique).
	 * After this the module cannot be rmmod'ed - that is intended. */
	list_del_init(&THIS_MODULE->list);

	/* HydraSU stealth: poll /data/adb/hydra config via delayed work -
	 * the filesystem is usually not mounted when the module loads. */
	schedule_delayed_work(&ksu_uname_work, msecs_to_jiffies(10000));

#endif
#endif
	return 0;
}

void __exit kernelsu_exit(void)
{
	// Phase 1: Stop all hooks first to prevent new callbacks
	cancel_delayed_work_sync(&ksu_uname_work);
	ksu_pathhide_exit();
	ksu_syscall_hook_manager_exit();

	ksu_supercalls_exit();

	if (!ksu_late_loaded) {
		ksu_ksud_exit();
		ksu_preinit_exit();
	}

	// Wait for any in-flight RCU readers (e.g. handler traversing allow_list)
	synchronize_rcu();

	// Phase 2: Now safe to release data structures
	ksu_observer_exit();

	ksu_throne_tracker_exit();

	ksu_allowlist_exit();

	ksu_shell_su_adb_only_exit();
	ksu_selinux_hide_exit();
	ksu_lsm_hook_exit();
	ksu_adb_root_exit();
	ksu_sulog_exit();
	ksu_unregister_feature_handler(KSU_FEATURE_HYDRA_RESCUE);
	ksu_unregister_feature_handler(KSU_FEATURE_HYDRA_PATHHIDE);
	ksu_unregister_feature_handler(KSU_FEATURE_HYDRA_UNAME);
	ksu_feature_exit();
	ksu_module_blacklist_exit();

	put_cred(ksu_cred);
}

#if NEED_OWN_STACKPROTECTOR
module_init(kernelsu_init_early);
#else
module_init(kernelsu_init);
#endif
module_exit(kernelsu_exit);

MODULE_LICENSE("GPL");
MODULE_AUTHOR("weishu");
MODULE_DESCRIPTION("Android KernelSU");
#if LINUX_VERSION_CODE >= KERNEL_VERSION(6, 13, 0)
MODULE_IMPORT_NS("VFS_internal_I_am_really_a_filesystem_and_am_NOT_a_driver");
MODULE_IMPORT_NS("ANDROID_GKI_VFS_internal_I_am_really_a_filesystem_and_am_NOT_a_driver");
#elif LINUX_VERSION_CODE >= KERNEL_VERSION(5, 0, 0)
MODULE_IMPORT_NS(VFS_internal_I_am_really_a_filesystem_and_am_NOT_a_driver);
#endif
