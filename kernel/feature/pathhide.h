/* SPDX-License-Identifier: GPL-2.0 */
#ifndef __KSU_H_PATHHIDE
#define __KSU_H_PATHHIDE

#include <linux/types.h>

void ksu_pathhide_init(void);
void ksu_pathhide_exit(void);
void ksu_pathhide_load_config(void);
void ksu_pathhide_set_enabled(bool enabled);
bool ksu_pathhide_is_enabled(void);

#endif
