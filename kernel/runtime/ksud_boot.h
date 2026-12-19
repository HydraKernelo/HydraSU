#ifndef __KSU_H_KSUD_BOOT
#define __KSU_H_KSUD_BOOT

#include <linux/types.h>

void on_post_fs_data(void);
void on_module_mounted(void);
void on_boot_completed(void);

bool ksu_is_safe_mode(void);
bool ksu_is_fastbootd_requested(void);
u64 ksu_get_hydra_rescue_state(void);
int ksu_set_hydra_rescue_mode(u64 val);

int nuke_ext4_sysfs(const char *mnt);

extern bool ksu_module_mounted;
extern bool ksu_boot_completed;

#endif // __KSU_H_KSUD_BOOT
