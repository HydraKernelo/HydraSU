package com.rifsxd.ksunext.ui.util

import com.rifsxd.ksunext.R
import com.topjohnwu.superuser.Shell

/**
 * Returns the raw SELinux status string ("Enforcing", "Permissive", "Disabled", or "Unknown").
 * Safe to call from any thread (IO recommended). Uses an unprivileged shell so unrooted devices
 * can detect Permissive SELinux for Magica late-load (Beta).
 */
fun getSELinuxStatusRaw(): String {
    val stdoutList = ArrayList<String>()
    val stderrList = ArrayList<String>()
    val result = runCatching {
        Shell.Builder.create().build("sh").use { shell ->
            shell.newJob().add("getenforce").to(stdoutList, stderrList).exec()
        }
    }.getOrNull() ?: return "Unknown"

    val stdout = stdoutList.joinToString("\n").trim()
    val stderr = stderrList.joinToString("\n").trim()

    if (result.isSuccess) {
        return when (stdout) {
            "Enforcing", "Permissive", "Disabled" -> stdout
            else -> "Unknown"
        }
    }

    return if (stderr.endsWith("Permission denied")) {
        "Enforcing"
    } else {
        "Unknown"
    }
}

fun getSELinuxStatus(): Int = when (getSELinuxStatusRaw()) {
    "Enforcing" -> R.string.selinux_status_enforcing
    "Permissive" -> R.string.selinux_status_permissive
    "Disabled" -> R.string.selinux_status_disabled
    else -> R.string.selinux_status_unknown
}
