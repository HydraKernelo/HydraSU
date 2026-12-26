// SPDX-License-Identifier: GPL-2.0
// HydraSU pathhide v2 — hide configured paths from non-privileged processes.
#include "linux/file.h"
#include "linux/fcntl.h"
#include "linux/namei.h"
#include <linux/compiler_types.h>
#include <linux/preempt.h>
#include <linux/printk.h>
#include <linux/mm.h>
#include <linux/pgtable.h>
#include <linux/uaccess.h>
#include <asm/current.h>
#include <linux/cred.h>
#include <linux/fs.h>
#include <linux/types.h>
#include <linux/version.h>
#include <linux/sched/task_stack.h>
#include <linux/ptrace.h>
#include <linux/slab.h>
#include <linux/vmalloc.h>
#include <linux/errno.h>
#include <linux/string.h>
#include <linux/dirent.h>

#include "arch.h"
#include "policy/allowlist.h"
#include "klog.h"
#include "hook/syscall_hook.h"
#include "ksu.h"
#include "util.h"
#include "feature/pathhide.h"

#define PATHHIDE_MAX_PATHS 32
#define PATHHIDE_MAX_PATH_LEN 256
#define PATHHIDE_DIRENT_LEN 4096
#define DENT64_RECLEN_OFF 16
#define DENT64_NAME_OFF 19

#ifndef FIRST_APPLICATION_UID
#define FIRST_APPLICATION_UID 10000
#endif

extern struct cred *ksu_cred;

static char hide_paths[PATHHIDE_MAX_PATHS][PATHHIDE_MAX_PATH_LEN];
static char pathhide_cfg_buf[1024];
static int hide_path_count;
static bool pathhide_ready;
static DEFINE_MUTEX(pathhide_lock);

static syscall_fn_t orig_openat;
static syscall_fn_t orig_faccessat;
static syscall_fn_t orig_newfstatat;
static syscall_fn_t orig_getdents64;

static bool pathhide_should_filter(void)
{
	uid_t uid = current_uid().val;

	if (uid < FIRST_APPLICATION_UID)
		return false;
	return !ksu_is_allow_uid_for_current(uid);
}

static bool path_is_blocked(const char *p)
{
	int i;
	int cnt = READ_ONCE(hide_path_count);

	if (cnt > PATHHIDE_MAX_PATHS)
		cnt = PATHHIDE_MAX_PATHS;
	for (i = 0; i < cnt; i++) {
		size_t plen = strlen(hide_paths[i]);
		if (plen > 0 && strncmp(p, hide_paths[i], plen) == 0 &&
		    (p[plen] == '\0' || p[plen] == '/'))
			return true;
	}
	return false;
}

static long __nocfi hydra_openat(const struct pt_regs *regs)
{
	char resolved[PATHHIDE_MAX_PATH_LEN];
	const char __user *uname = (const char __user *)regs->__PT_PARM2_REG;

	if (!pathhide_should_filter())
		goto orig;
	if (strncpy_from_user_nofault(resolved, uname, sizeof(resolved)) <= 0)
		goto orig;
	if (path_is_blocked(resolved))
		return -ENOENT;
orig:
	return orig_openat(regs);
}

static long __nocfi hydra_faccessat(const struct pt_regs *regs)
{
	char resolved[PATHHIDE_MAX_PATH_LEN];
	const char __user *uname = (const char __user *)regs->__PT_PARM2_REG;

	if (!pathhide_should_filter())
		goto orig;
	if (strncpy_from_user_nofault(resolved, uname, sizeof(resolved)) <= 0)
		goto orig;
	if (path_is_blocked(resolved))
		return -ENOENT;
orig:
	return orig_faccessat(regs);
}

static long __nocfi hydra_newfstatat(const struct pt_regs *regs)
{
	char resolved[PATHHIDE_MAX_PATH_LEN];
	const char __user *uname = (const char __user *)regs->__PT_PARM2_REG;

	if (!pathhide_should_filter())
		goto orig;
	if (strncpy_from_user_nofault(resolved, uname, sizeof(resolved)) <= 0)
		goto orig;
	if (path_is_blocked(resolved))
		return -ENOENT;
orig:
	return orig_newfstatat(regs);
}

static int pathhide_filter_dirents(char *data, int len, const char *dir)
{
	int pos = 0, out = 0;
	char full[PATHHIDE_MAX_PATH_LEN];

	while (pos < len) {
		uint16_t record_len;
		char *name;
		int full_len;

		if (pos + DENT64_NAME_OFF >= len)
			return -EIO;
		record_len = *(uint16_t *)(data + pos + DENT64_RECLEN_OFF);
		if (record_len < DENT64_NAME_OFF + 1 || pos + record_len > len)
			return -EIO;
		name = data + pos + DENT64_NAME_OFF;
		if (!memchr(name, '\0', record_len - DENT64_NAME_OFF))
			return -EIO;
		full_len = snprintf(full, sizeof(full), "%s/%s", dir, name);
		if (full_len <= 0 || full_len >= sizeof(full) ||
		    !path_is_blocked(full)) {
			if (out != pos)
				memmove(data + out, data + pos, record_len);
			out += record_len;
		}
		pos += record_len;
	}
	return out;
}

static long __nocfi hydra_getdents64(const struct pt_regs *regs)
{
	long ret = orig_getdents64(regs);
	char *snapshot;
	void __user *user_data;
	int filtered, dfd;
	struct file *f;
	char *base;
	char fdpath[PATHHIDE_MAX_PATH_LEN];

	if (ret <= 0 || ret > PATHHIDE_DIRENT_LEN || !pathhide_should_filter())
		return ret;

	dfd = (int)regs->__PT_PARM1_REG;
	if (dfd == AT_FDCWD)
		return ret;
	f = fget_raw(dfd);
	if (!f)
		return ret;
	base = d_path(&f->f_path, fdpath, sizeof(fdpath));
	fput(f);
	if (IS_ERR(base) || strncmp(base, "/data", 5) != 0)
		return ret;
	memmove(fdpath, base, strlen(base) + 1);

	user_data = (void __user *)regs->__PT_PARM2_REG;
	snapshot = vmalloc(ret);
	if (!snapshot)
		return ret;
	if (copy_from_user(snapshot, user_data, ret)) {
		vfree(snapshot);
		return ret;
	}
	filtered = pathhide_filter_dirents(snapshot, (int)ret, fdpath);
	if (filtered >= 0 && filtered < ret) {
		if (copy_to_user(user_data, snapshot, filtered) == 0)
			ret = filtered;
	}
	vfree(snapshot);
	return ret;
}

static void pathhide_set_defaults_locked(void)
{
	int cnt = 0;

	strscpy(hide_paths[cnt++], "/data/adb", PATHHIDE_MAX_PATH_LEN);
	strscpy(hide_paths[cnt++], "/data/adb/ksu", PATHHIDE_MAX_PATH_LEN);
	strscpy(hide_paths[cnt++], "/data/adb/hydra", PATHHIDE_MAX_PATH_LEN);
	WRITE_ONCE(hide_path_count, cnt);
}

static void pathhide_load_config_locked(void)
{
	const struct cred *saved = NULL;
	struct file *fp;
	loff_t pos = 0;
	ssize_t n;
	char *line;
	int new_cnt = 0;

	if (ksu_cred)
		saved = override_creds(ksu_cred);
	fp = filp_open("/data/adb/hydra/pathhide", O_RDONLY, 0);
	if (IS_ERR(fp)) {
		if (saved)
			revert_creds(saved);
		if (READ_ONCE(hide_path_count) == 0)
			pathhide_set_defaults_locked();
		return;
	}
	n = kernel_read(fp, pathhide_cfg_buf, sizeof(pathhide_cfg_buf) - 1, &pos);
	fput(fp);
	if (saved)
		revert_creds(saved);

	if (n <= 0) {
		if (READ_ONCE(hide_path_count) == 0)
			pathhide_set_defaults_locked();
		return;
	}
	pathhide_cfg_buf[n] = '\0';
	line = pathhide_cfg_buf;
	while (new_cnt < PATHHIDE_MAX_PATHS && line) {
		char *e = strchr(line, '\n');
		if (e)
			*e = '\0';
		if (line[0] == '/' && strlen(line) < PATHHIDE_MAX_PATH_LEN) {
			strscpy(hide_paths[new_cnt], line, PATHHIDE_MAX_PATH_LEN);
			new_cnt++;
		}
		line = e ? e + 1 : NULL;
	}
	if (new_cnt > 0) {
		WRITE_ONCE(hide_path_count, new_cnt);
	} else if (READ_ONCE(hide_path_count) == 0) {
		pathhide_set_defaults_locked();
	}
}

void ksu_pathhide_load_config(void)
{
	mutex_lock(&pathhide_lock);
	pathhide_load_config_locked();
	mutex_unlock(&pathhide_lock);
}

bool ksu_pathhide_is_enabled(void)
{
	return READ_ONCE(pathhide_ready);
}

static bool pathhide_susfs_lkm_active(void)
{
	const struct cred *saved = NULL;
	struct path p;
	int err;

	if (ksu_cred)
		saved = override_creds(ksu_cred);
	err = kern_path("/sys/module/susfs_guard_lkm", 0, &p);
	if (!err)
		path_put(&p);
	if (saved)
		revert_creds(saved);
	return err == 0;
}

void ksu_pathhide_set_enabled(bool enabled)
{
	mutex_lock(&pathhide_lock);
	if (enabled == READ_ONCE(pathhide_ready)) {
		mutex_unlock(&pathhide_lock);
		return;
	}
	if (enabled) {
		if (pathhide_susfs_lkm_active()) {
			pr_info("pathhide: skipping sys_call_table hook while susfs_guard_lkm is active\n");
			mutex_unlock(&pathhide_lock);
			return;
		}
		if (READ_ONCE(hide_path_count) == 0)
			pathhide_set_defaults_locked();
		pathhide_load_config_locked();
		ksu_syscall_table_hook(__NR_openat, hydra_openat, &orig_openat);
		ksu_syscall_table_hook(__NR_faccessat, hydra_faccessat, &orig_faccessat);
		ksu_syscall_table_hook(__NR_newfstatat, hydra_newfstatat, &orig_newfstatat);
		ksu_syscall_table_hook(__NR_getdents64, hydra_getdents64, &orig_getdents64);
		WRITE_ONCE(pathhide_ready, true);
	} else {
		ksu_syscall_table_unhook(__NR_openat);
		ksu_syscall_table_unhook(__NR_faccessat);
		ksu_syscall_table_unhook(__NR_newfstatat);
		ksu_syscall_table_unhook(__NR_getdents64);
		WRITE_ONCE(pathhide_ready, false);
	}
	mutex_unlock(&pathhide_lock);
}

void ksu_pathhide_init(void)
{
	ksu_pathhide_set_enabled(true);
}

void ksu_pathhide_exit(void)
{
	ksu_pathhide_set_enabled(false);
}
