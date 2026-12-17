package com.rifsxd.ksunext.ui.screen

import android.content.ClipData
import android.content.ClipboardManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import android.system.Os
import android.util.Base64
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BugReport
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Memory
import androidx.compose.material.icons.outlined.Policy
import androidx.compose.material.icons.outlined.PowerSettingsNew
import androidx.compose.material.icons.outlined.RadioButtonChecked
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material.icons.outlined.RemoveModerator
import androidx.compose.material.icons.outlined.Restore
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.SettingsSuggest
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.Terminal
import androidx.compose.material.icons.outlined.Update
import androidx.compose.material.icons.outlined.Verified
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.rifsxd.ksunext.Natives
import com.rifsxd.ksunext.ParasiteService
import com.rifsxd.ksunext.R
import com.rifsxd.ksunext.ui.liquid.LiquidButton
import com.rifsxd.ksunext.ui.liquid.LiquidDialogSurface
import com.rifsxd.ksunext.ui.liquid.LiquidGlassCard
import com.rifsxd.ksunext.ui.liquid.LiquidTonalButton
import com.rifsxd.ksunext.ui.util.execKsud
import com.rifsxd.ksunext.ui.util.getFeaturePersistValue
import com.rifsxd.ksunext.ui.util.getFeatureStatus
import com.rifsxd.ksunext.ui.util.reboot
import com.topjohnwu.superuser.Shell
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.net.InetSocketAddress
import java.net.Socket
import java.util.UUID

internal const val AUTOSTART_ASSET = "modules/HydraSU_AutoStart_v2.5.zip"
internal const val STANDALONE_ASSET = "modules/HydraSU_Standalone_Console_v3.4.zip"

internal const val SELINUX_FIX_ZIP_B64 =
    "UEsDBBQAAAAIAMMUQV2jNFxctgAAANUAAAAMAAAAY3VzdG9taXplLnNoC/b2DAj1i/IMsDXgKs2MLyjKzCtRUNJV8KhMKUoMDlUIdvXJzCutUHDLrFBCUfBkx66nba3PFux4On/+syn7XizsUdBPSSxJ1E9MSdLPAOlWeLF+99P+ac/mNr+cOQFV88v23qcT1j+d0Pd8ykaF7OLSFIUX7auedq14umvK8ykrFIpTC/JzMpMrFV4sb3naMRNV77PpC17OaXjauu3J7mnPJvc+2Tvn/Z4eqIG9m5/2r1fiAgBQSwMEFAAAAAgAwxRBXRNwqdqeAAAAzQAAAAsAAABtb2R1bGUucHJvcDXOOw6CUBCF4Z5VTKkNyAIoiNGYaEesycAMMuF6h9wHj90rGMuTLyf5hYp+JYc+1p6N2LjUnSyJxTcXtw2qJ1SXxwZw/cLEzovaYsrT03+clbjIE4yhV/d73dlZNpoQ+9bJGLZLaYzOMOwCpG8UC0HBMRJkhAEzpCbba6BV28kLDnELgV6IYcbQ9uyOKZTjaIQJmhUGHwkwQKMa0uQDUEsDBBQAAAAIAMMUQV1Lhb3oTgAAAKoAAAANAAAAc2Vwb2xpY3kucnVsZY3LwQmAQAwEwL9VbB8Wc6wm6mG4kxjwIfYuCCIIgp/5Dc3qhlm9qIHSJWEwDdkUkh07Rg1GOFal9xPqogWuFBxtw+988ey/zcqcXvVeJ1BLAwQUAAAACADDFEFdrpBMTWwBAAC1AQAAKQAAAE1FVEEtSU5GL2NvbS9nb29nbGUvYW5kcm9pZC91cGRhdGUtYmluYXJ5TVBdSwJBFH2fX3EzQQh0+nguCFKQPqF66SVWZ3QXd3eWnd2yLwhqtSCyQIugIFHBlzaCHsKsHxPNrj35F1pdieDCvefewzmHOz6G+R63qIYzio65jMZhObkxH0+vpHCWaTjPWF6lWNKJyRSCbYNIFo0HXMncg6/jalDgPZZFuQSL1NSpur6Jl6W8wgvgtevi4Va4572GI+7awmmJSiPQF+6FV3v9OX7vfV771RffrftXpQGh5Pgf7h/fu2wFp373TLgnved3UbmBrM0tpin7NMHlfve8373wnpqiefr91hHOvejU0OrmRmphNjqNttJrqfRScjY6gzRm6xbgILgE03OY0B2s26qKbH1fMSDOIBIdsSMQ0xixVZowTGbEIPbfMICcmjtKdgQkYuGJoO9mcsNe0Ic4TkIrLJEMDtX4dvg2XCwWuL0tU9Wg5v8ocHgIBwiAZuUgzRiEyXKSolISGeyLigVT6AgNh0n0C1BLAwQUAAAACADDFEFdewtuYgoAAAAIAAAAKgAAAE1FVEEtSU5GL2NvbS9nb29nbGUvYW5kcm9pZC91cGRhdGVyLXNjcmlwdFP2dXT3DPbmAgBQSwECFAAUAAAACADDFEFdozRcXLYAAADVAAAADAAAAAAAAAAAAAAAtoEAAAAAY3VzdG9taXplLnNoUEsBAhQAFAAAAAgAwxRBXRNwqdqeAAAAzQAAAAsAAAAAAAAAAAAAALaB4AAAAG1vZHVsZS5wcm9wUEsBAhQAFAAAAAgAwxRBXUuFvehOAAAAqgAAAA0AAAAAAAAAAAAAALaBpwEAAHNlcG9saWN5LnJ1bGVQSwECFAAUAAAACADDFEFdrpBMTWwBAAC1AQAAKQAAAAAAAAAAAAAAtoEgAgAATUVUQS1JTkYvY29tL2dvb2dsZS9hbmRyb2lkL3VwZGF0ZS1iaW5hcnlQSwECFAAUAAAACADDFEFdewtuYgoAAAAIAAAAKgAAAAAAAAAAAAAAtoHTAwAATUVUQS1JTkYvY29tL2dvb2dsZS9hbmRyb2lkL3VwZGF0ZXItc2NyaXB0UEsFBgAAAAAFAAUAXQEAACUEAAAAAA=="

internal enum class HydraModuleStatus {
    ACTIVE,
    PENDING_REBOOT,
    DISABLED,
    PENDING_REMOVE,
    NOT_INSTALLED,
}

internal data class HydraModuleState(
    val id: String,
    val title: String,
    val expectedVersion: String,
    val expectedVersionCode: Int,
    val installedVersion: String = "",
    val installedVersionCode: Int = 0,
    val status: HydraModuleStatus = HydraModuleStatus.NOT_INSTALLED,
) {
    val isReadyOrPending: Boolean
        get() = status == HydraModuleStatus.ACTIVE || status == HydraModuleStatus.PENDING_REBOOT

    val hasUpdate: Boolean
        get() = isReadyOrPending && installedVersionCode > 0 && installedVersionCode < expectedVersionCode

    fun summaryLabel(): String {
        val ver = installedVersion.ifBlank { expectedVersion }
        return when (status) {
            HydraModuleStatus.ACTIVE -> if (hasUpdate) "已启用 ($ver · 可升级至 $expectedVersion)" else "已启用 ($ver)"
            HydraModuleStatus.PENDING_REBOOT -> if (hasUpdate) "已刷入 ($ver · 待重启 · 可升级至 $expectedVersion)" else "已刷入 ($ver · 待重启生效)"
            HydraModuleStatus.DISABLED -> "已禁用 ($ver)"
            HydraModuleStatus.PENDING_REMOVE -> "待重启卸载 ($ver)"
            HydraModuleStatus.NOT_INSTALLED -> "未安装 (内置 $expectedVersion)"
        }
    }
}

internal enum class HydraPortStatus {
    PARASITE_ONLINE,
    STANDALONE_ONLINE,
    OTHER_LISTENER,
    OFFLINE,
}

internal data class DisguiseOption(
    val mode: Int,
    val label: String,
    val summary: String,
    val aliasName: String,
)

internal val HYDRA_DISGUISE_OPTIONS = listOf(
    DisguiseOption(0, "HydraSU 原版", "默认蛇形图标与名称", "com.rifsxd.ksunext.ui.LauncherDefault"),
    DisguiseOption(1, "系统更新", "伪装为「系统更新」与齿轮图标", "com.rifsxd.ksunext.ui.LauncherStealth"),
    DisguiseOption(2, "系统服务", "伪装为「系统服务」与齿轮图标", "com.rifsxd.ksunext.ui.LauncherService"),
    DisguiseOption(3, "设备维护", "伪装为「设备维护」与齿轮图标", "com.rifsxd.ksunext.ui.LauncherMaintenance"),
)

internal data class HydraEnvAudit(
    val tmpSuspiciousFiles: List<String> = emptyList(),
    val tmpPermMode: String = "",
    val adbEnabled: Boolean = false,
    val selinuxEnforcing: Boolean = true,
    val magiskLogResidues: List<String> = emptyList(),
    val trickyStoreActive: Boolean = false,
    val trickyKeyboxPresent: Boolean = false,
    val zygiskActiveName: String = "",
) {
    val envIssueCount: Int
        get() {
            var count = 0
            if (tmpSuspiciousFiles.isNotEmpty() || magiskLogResidues.isNotEmpty()) count++
            if (adbEnabled) count++
            if (!selinuxEnforcing) count++
            return count
        }
}

internal data class HydraStealthSnapshot(
    val selinuxFix: HydraModuleState,
    val autoStart: HydraModuleState,
    val standaloneConsole: HydraModuleState,
    val hydraDirReady: Boolean,
    val token: String,
    val unameHideEnabled: Boolean,
    val unameCustomName: String,
    val liveKernelRelease: String,
    val portStatus: HydraPortStatus,
    val parasitePrefOn: Boolean,
    val ultStealthPrefOn: Boolean,
    val disguiseOn: Boolean,
    val iconHidden: Boolean,
    val envAudit: HydraEnvAudit = HydraEnvAudit(),
    val quietModeActive: Boolean = false,
    val pathHideEnabled: Boolean = false,
    val hydraKernelReady: Boolean = false,
    val hydraUnameLiveActive: Boolean = false,
    val hydraPathhideReady: Boolean = false,
    val hydraPathhideLiveActive: Boolean = false,
) {
    val hasPendingReboot: Boolean
        get() = listOf(selinuxFix, autoStart, standaloneConsole).any {
            it.status == HydraModuleStatus.PENDING_REBOOT || it.status == HydraModuleStatus.PENDING_REMOVE
        }

    val allUltimateModulesPresent: Boolean
        get() = autoStart.isReadyOrPending && standaloneConsole.isReadyOrPending

    val selinuxReadyOrPending: Boolean
        get() = selinuxFix.isReadyOrPending

    val readyModulesCount: Int
        get() = listOf(selinuxFix, autoStart, standaloneConsole).count { it.isReadyOrPending }

    val updatableModulesCount: Int
        get() = listOf(selinuxFix, autoStart, standaloneConsole).count { it.hasUpdate }

    val missingOrUpdatableCount: Int
        get() = listOf(selinuxFix, autoStart, standaloneConsole).count { !it.isReadyOrPending || it.hasUpdate }

    val issueCount: Int
        get() {
            var count = 0
            if (ultStealthPrefOn && !allUltimateModulesPresent) count++
            if ((parasitePrefOn || ultStealthPrefOn) && token.length < 16) count++
            if (parasitePrefOn && portStatus == HydraPortStatus.OFFLINE) count++
            if (updatableModulesCount > 0) count++
            if (hasPendingReboot) count++
            if (!hydraKernelReady) count++
            count += envAudit.envIssueCount
            return count
        }
}

internal fun isSelinuxFixPresent(): Boolean {
    val r = Shell.cmd(
        "[ -f /data/adb/modules/hydrasu_selinux_fix/module.prop ] || [ -f /data/adb/modules_update/hydrasu_selinux_fix/module.prop ]"
    ).exec()
    return r.code == 0
}

private fun probeSingleModule(
    id: String,
    title: String,
    expectedVersion: String,
    expectedVersionCode: Int,
): HydraModuleState {
    val updateProp = "/data/adb/modules_update/$id/module.prop"
    val activeDir = "/data/adb/modules/$id"
    val activeProp = "$activeDir/module.prop"

    val hasPendingFile = Shell.cmd("[ -f '$updateProp' ]").exec().code == 0
    if (hasPendingFile) {
        val pendingVer = Shell.cmd("grep -m1 '^version=' '$updateProp' | cut -d= -f2-").exec().out.joinToString("").trim()
        val pendingCode = Shell.cmd("grep -m1 '^versionCode=' '$updateProp' | cut -d= -f2-").exec().out.joinToString("").trim().toIntOrNull() ?: 0
        return HydraModuleState(
            id = id,
            title = title,
            expectedVersion = expectedVersion,
            expectedVersionCode = expectedVersionCode,
            installedVersion = pendingVer,
            installedVersionCode = pendingCode,
            status = HydraModuleStatus.PENDING_REBOOT,
        )
    }

    val hasActiveFile = Shell.cmd("[ -f '$activeProp' ]").exec().code == 0
    if (!hasActiveFile) {
        return HydraModuleState(
            id = id,
            title = title,
            expectedVersion = expectedVersion,
            expectedVersionCode = expectedVersionCode,
            status = HydraModuleStatus.NOT_INSTALLED,
        )
    }

    val ver = Shell.cmd("grep -m1 '^version=' '$activeProp' | cut -d= -f2-").exec().out.joinToString("").trim()
    val code = Shell.cmd("grep -m1 '^versionCode=' '$activeProp' | cut -d= -f2-").exec().out.joinToString("").trim().toIntOrNull() ?: 0
    val pendingRemove = Shell.cmd("[ -f '$activeDir/remove' ]").exec().code == 0
    val disabled = Shell.cmd("[ -f '$activeDir/disable' ]").exec().code == 0
    val status = when {
        pendingRemove -> HydraModuleStatus.PENDING_REMOVE
        disabled -> HydraModuleStatus.DISABLED
        else -> HydraModuleStatus.ACTIVE
    }
    return HydraModuleState(
        id = id,
        title = title,
        expectedVersion = expectedVersion,
        expectedVersionCode = expectedVersionCode,
        installedVersion = ver,
        installedVersionCode = code,
        status = status,
    )
}

private fun sendLocalHttpGet(pathAndQuery: String): String? {
    return try {
        Socket().use { sock ->
            sock.connect(InetSocketAddress("127.0.0.1", ParasiteService.PORT), 1200)
            sock.soTimeout = 1200
            val out = sock.getOutputStream()
            val req = "GET $pathAndQuery HTTP/1.0\r\nHost: 127.0.0.1\r\nConnection: close\r\n\r\n"
            out.write(req.toByteArray(Charsets.UTF_8))
            out.flush()
            sock.getInputStream().bufferedReader(Charsets.UTF_8).readText()
        }
    } catch (_: Throwable) {
        null
    }
}

private fun probeConsolePort(): HydraPortStatus {
    val pingResp = sendLocalHttpGet("/cgi-bin/hydra?ping=1") ?: return HydraPortStatus.OFFLINE
    if (pingResp.contains("200") && pingResp.contains("pong")) {
        return HydraPortStatus.STANDALONE_ONLINE
    }
    if (pingResp.contains("HydraSU 寄生控制台") || pingResp.contains("403")) {
        return HydraPortStatus.PARASITE_ONLINE
    }
    val rootResp = sendLocalHttpGet("/") ?: return HydraPortStatus.OTHER_LISTENER
    return if (rootResp.contains("HydraSU 寄生控制台")) {
        HydraPortStatus.PARASITE_ONLINE
    } else {
        HydraPortStatus.OTHER_LISTENER
    }
}

private fun readHydraConfigFile(name: String): String =
    Shell.cmd("cat /data/adb/hydra/$name 2>/dev/null").exec().out.joinToString("").trim()

internal fun ensureHydraToken(): String {
    val existing = readHydraConfigFile("token")
    if (existing.length >= 16) return existing
    val generated = UUID.randomUUID().toString().replace("-", "")
    Shell.cmd("mkdir -p /data/adb/hydra && echo '$generated' > /data/adb/hydra/token && chmod 600 /data/adb/hydra/token").exec()
    return readHydraConfigFile("token").ifBlank { generated }
}

internal fun writeHydraUltMode(enabled: Boolean) {
    val v = if (enabled) "1" else "0"
    Shell.cmd("mkdir -p /data/adb/hydra && echo '$v' > /data/adb/hydra/ult_mode && chmod 600 /data/adb/hydra/ult_mode").exec()
}

internal fun getDisguiseMode(context: Context): Int {
    val prefs = context.getSharedPreferences("stealth", Context.MODE_PRIVATE)
    if (prefs.contains("disguise_mode")) {
        return prefs.getInt("disguise_mode", 0).coerceIn(0, HYDRA_DISGUISE_OPTIONS.lastIndex)
    }
    return if (prefs.getBoolean("disguise", false)) 1 else 0
}

internal fun applyLauncherAppearance(context: Context, mode: Int, noIcon: Boolean) {
    val safeMode = mode.coerceIn(0, HYDRA_DISGUISE_OPTIONS.lastIndex)
    val pm = context.packageManager
    HYDRA_DISGUISE_OPTIONS.forEach { option ->
        val enableThis = !noIcon && option.mode == safeMode
        val cn = ComponentName(context.packageName, option.aliasName)
        runCatching {
            pm.setComponentEnabledSetting(
                cn,
                if (enableThis) PackageManager.COMPONENT_ENABLED_STATE_ENABLED
                else PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                PackageManager.DONT_KILL_APP,
            )
        }
    }
    context.getSharedPreferences("stealth", Context.MODE_PRIVATE).edit()
        .putInt("disguise_mode", safeMode)
        .putBoolean("disguise", safeMode != 0)
        .putBoolean("noicon", noIcon)
        .apply()
}

private fun collectEnvAudit(): HydraEnvAudit {
    val tmpCmd = """
        for f in /data/local/tmp/*; do
            [ -e "${'$'}f" ] || continue
            b=${'$'}{f##*/}
            case "${'$'}b" in
                *.apk|*.zip|*.sh|*.ko|*ksud*|*busybox*|*magisk*|*hydra*|*skroot*)
                    echo "${'$'}b"
                    ;;
            esac
        done
    """.trimIndent()
    val tmpFiles = Shell.cmd(tmpCmd).exec().out
        .map { it.trim() }
        .filter { it.isNotEmpty() }

    val tmpPerm = Shell.cmd("stat -c '%a' /data/local/tmp 2>/dev/null").exec().out.joinToString("").trim()
    val adbEnabled = Shell.cmd("settings get global adb_enabled 2>/dev/null").exec().out.joinToString("").trim() == "1"
    val selinuxEnforcing = Shell.cmd("getenforce 2>/dev/null").exec().out.joinToString("").trim().equals("Enforcing", ignoreCase = true)

    val magiskResidues = listOf("/cache/magisk.log", "/data/cache/magisk.log", "/data/adb/magisk.db").filter { path ->
        Shell.cmd("[ -e '$path' ]").exec().code == 0
    }

    val trickyActive = Shell.cmd("[ -f /data/adb/modules/tricky_store/module.prop ] && [ ! -f /data/adb/modules/tricky_store/disable ]").exec().code == 0
    val trickyKeybox = Shell.cmd("[ -f /data/adb/tricky_store/keybox.xml ]").exec().code == 0

    var zygiskName = ""
    for ((modId, label) in listOf(
        "zygisksu" to "Zygisk Next",
        "rezygisk" to "ReZygisk",
        "zygisk_next" to "Zygisk Next",
        "neozygisk" to "NeoZygisk",
    )) {
        if (Shell.cmd("[ -f /data/adb/modules/$modId/module.prop ] && [ ! -f /data/adb/modules/$modId/disable ]").exec().code == 0) {
            zygiskName = label
            break
        }
    }

    return HydraEnvAudit(
        tmpSuspiciousFiles = tmpFiles,
        tmpPermMode = tmpPerm,
        adbEnabled = adbEnabled,
        selinuxEnforcing = selinuxEnforcing,
        magiskLogResidues = magiskResidues,
        trickyStoreActive = trickyActive,
        trickyKeyboxPresent = trickyKeybox,
        zygiskActiveName = zygiskName,
    )
}

internal fun cleanDataLocalTmpTraces(): Pair<Int, String> {
    val cmd = """
        cnt=0
        for f in /data/local/tmp/*; do
            [ -e "${'$'}f" ] || continue
            b=${'$'}{f##*/}
            case "${'$'}b" in
                *.apk|*.zip|*.sh|*.ko|*ksud*|*busybox*|*magisk*|*hydra*|*skroot*)
                    rm -rf "/data/local/tmp/${'$'}b" 2>/dev/null && cnt=${'$'}((cnt+1))
                    ;;
            esac
        done
        chmod 771 /data/local/tmp 2>/dev/null
        chown shell:shell /data/local/tmp 2>/dev/null
        for l in /cache/magisk.log /data/cache/magisk.log; do
            [ -e "${'$'}l" ] && rm -f "${'$'}l" 2>/dev/null && cnt=${'$'}((cnt+1))
        done
        echo "${'$'}cnt"
    """.trimIndent()
    val r = Shell.cmd(cmd).exec()
    val n = r.out.lastOrNull()?.trim()?.toIntOrNull() ?: 0
    return n to "已清理 $n 项残留并校准 /data/local/tmp 权限"
}

internal fun disableAdbDebugging(): Boolean {
    Shell.cmd("settings put global adb_enabled 0").exec()
    return Shell.cmd("settings get global adb_enabled 2>/dev/null").exec().out.joinToString("").trim() != "1"
}

internal fun isQuietModeActive(context: Context): Boolean =
    context.getSharedPreferences("hydra_quiet", Context.MODE_PRIVATE).getBoolean("active", false)

internal fun enterQuietInspectionMode(context: Context, alsoHideIcon: Boolean): Pair<Boolean, String> {
    val quietPrefs = context.getSharedPreferences("hydra_quiet", Context.MODE_PRIVATE)
    if (!quietPrefs.getBoolean("active", false)) {
        val prevSu = Natives.isSuEnabled()
        val prevParasite = context.getSharedPreferences("parasite", Context.MODE_PRIVATE).getBoolean("enabled", true)
        val prevNoIcon = context.getSharedPreferences("stealth", Context.MODE_PRIVATE).getBoolean("noicon", false)
        quietPrefs.edit()
            .putBoolean("active", true)
            .putBoolean("prev_su_compat", prevSu)
            .putBoolean("prev_parasite", prevParasite)
            .putBoolean("prev_noicon", prevNoIcon)
            .apply()
    } else {
        quietPrefs.edit().putBoolean("active", true).apply()
    }

    val suOff = Natives.setSuEnabled(false)
    if (suOff) {
        execKsud("feature save", true)
        context.getSharedPreferences("settings", Context.MODE_PRIVATE).edit().putInt("su_compat_mode", 2).apply()
    }
    context.getSharedPreferences("parasite", Context.MODE_PRIVATE).edit().putBoolean("enabled", false).apply()
    context.stopService(Intent(context, ParasiteService::class.java))
    val (cleaned, _) = cleanDataLocalTmpTraces()
    if (alsoHideIcon) {
        applyLauncherAppearance(context, getDisguiseMode(context), noIcon = true)
    }
    return true to "已进入临检静音模式（su_compat 已关闭，已清理 $cleaned 项痕迹）"
}

internal fun exitQuietInspectionMode(context: Context): Pair<Boolean, String> {
    val quietPrefs = context.getSharedPreferences("hydra_quiet", Context.MODE_PRIVATE)
    val prevSu = quietPrefs.getBoolean("prev_su_compat", true)
    val prevParasite = quietPrefs.getBoolean("prev_parasite", true)
    val prevNoIcon = quietPrefs.getBoolean("prev_noicon", false)

    if (Natives.setSuEnabled(prevSu)) {
        execKsud("feature save", true)
        context.getSharedPreferences("settings", Context.MODE_PRIVATE)
            .edit().putInt("su_compat_mode", if (prevSu) 0 else 2).apply()
    }

    val ultOn = context.getSharedPreferences("ultstealth", Context.MODE_PRIVATE).getBoolean("enabled", false)
    val restoreParasite = prevParasite && !ultOn
    context.getSharedPreferences("parasite", Context.MODE_PRIVATE).edit().putBoolean("enabled", restoreParasite).apply()
    if (restoreParasite) {
        val si = Intent(context, ParasiteService::class.java)
        if (android.os.Build.VERSION.SDK_INT >= 26) {
            context.startForegroundService(si)
        } else {
            context.startService(si)
        }
    }

    applyLauncherAppearance(context, getDisguiseMode(context), noIcon = prevNoIcon)
    quietPrefs.edit().putBoolean("active", false).apply()
    return true to "已退出临检静音模式并恢复原有配置"
}

internal fun collectHydraStealthSnapshot(context: Context): HydraStealthSnapshot {
    val parasitePrefOn = context.getSharedPreferences("parasite", Context.MODE_PRIVATE).getBoolean("enabled", true)
    val ultStealthPrefOn = context.getSharedPreferences("ultstealth", Context.MODE_PRIVATE).getBoolean("enabled", false)
    val stealthPrefs = context.getSharedPreferences("stealth", Context.MODE_PRIVATE)
    val disguiseOn = getDisguiseMode(context) != 0
    val iconHidden = stealthPrefs.getBoolean("noicon", false)

    val hydraDirReady = Shell.cmd("[ -d /data/adb/hydra ]").exec().code == 0
    val token = readHydraConfigFile("token")
    val unameHideEnabled = readHydraConfigFile("uname_hide") == "1"
    val unameCustomName = readHydraConfigFile("uname_name")
    val pathHideEnabled = readHydraConfigFile("pathhide_enable") == "1"
    val liveKernelRelease = runCatching { Os.uname().release }.getOrDefault("Unknown")
    val hydraKernelReady = runCatching { Natives.isHydraUnameSupported() }.getOrDefault(false)
    val hydraUnameLiveActive = if (hydraKernelReady) runCatching { Natives.isHydraUnameEnabled() }.getOrDefault(false) else false
    val hydraPathhideReady = runCatching { Natives.isHydraPathhideSupported() }.getOrDefault(false)
    val hydraPathhideLiveActive = if (hydraPathhideReady) runCatching { Natives.isHydraPathhideEnabled() }.getOrDefault(false) else false

    return HydraStealthSnapshot(
        selinuxFix = probeSingleModule("hydrasu_selinux_fix", "SELinux Fix 模块", "v1.0", 1),
        autoStart = probeSingleModule("hydrasu_autostart", "AutoStart 仲裁模块", "v2.5", 6),
        standaloneConsole = probeSingleModule("hydrasu_standalone_console", "独立控制台模块", "v3.4", 21),
        hydraDirReady = hydraDirReady,
        token = token,
        unameHideEnabled = unameHideEnabled,
        unameCustomName = unameCustomName,
        liveKernelRelease = liveKernelRelease,
        portStatus = probeConsolePort(),
        parasitePrefOn = parasitePrefOn,
        ultStealthPrefOn = ultStealthPrefOn,
        disguiseOn = disguiseOn,
        iconHidden = iconHidden,
        envAudit = collectEnvAudit(),
        quietModeActive = isQuietModeActive(context),
        pathHideEnabled = pathHideEnabled,
        hydraKernelReady = hydraKernelReady,
        hydraUnameLiveActive = hydraUnameLiveActive,
        hydraPathhideReady = hydraPathhideReady,
        hydraPathhideLiveActive = hydraPathhideLiveActive,
    )
}

internal fun installSelinuxFixModule(context: Context): Pair<Boolean, String> {
    return try {
        val f = File(context.cacheDir, "selfix.zip")
        FileOutputStream(f).use { it.write(Base64.decode(SELINUX_FIX_ZIP_B64, Base64.DEFAULT)) }
        val r = Shell.cmd("/data/adb/ksu/bin/ksud module install '${f.absolutePath}'").exec()
        f.delete()
        if (r.code == 0) {
            true to "SELinux Fix 已安装，重启生效"
        } else {
            false to "安装失败（exit ${r.code}）"
        }
    } catch (e: Throwable) {
        false to "安装异常: ${e.message}"
    }
}

internal fun installBundledAssetModule(context: Context, assetPath: String, tmpName: String): Pair<Boolean, String> {
    return try {
        val f = File(context.cacheDir, tmpName)
        context.assets.open(assetPath).use { input ->
            FileOutputStream(f).use { output -> input.copyTo(output) }
        }
        val r = Shell.cmd("/data/adb/ksu/bin/ksud module install '${f.absolutePath}'").exec()
        f.delete()
        if (r.code == 0) {
            true to "刷入成功，重启生效"
        } else {
            false to "刷入失败（exit ${r.code}）"
        }
    } catch (e: Throwable) {
        false to "刷入异常: ${e.message}"
    }
}

internal fun copyHydraText(context: Context, label: String, text: String) {
    val cb = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    cb.setPrimaryClip(ClipData.newPlainText(label, text))
}

internal fun openHydraUrl(context: Context, url: String) {
    try {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
    } catch (_: Throwable) {
        Toast.makeText(context, "没有可用浏览器", Toast.LENGTH_SHORT).show()
    }
}

private fun portStatusLabel(status: HydraPortStatus): String = when (status) {
    HydraPortStatus.PARASITE_ONLINE -> "寄生工作台在线 (127.0.0.1:38214)"
    HydraPortStatus.STANDALONE_ONLINE -> "独立控制台在线 (127.0.0.1:38214)"
    HydraPortStatus.OTHER_LISTENER -> "端口 38214 已被其他进程占用"
    HydraPortStatus.OFFLINE -> "端口 38214 未监听"
}

@Composable
fun HydraStealthHealthCard(
    refreshTick: Int,
    onRefresh: () -> Unit,
    onOpenDiagnostics: () -> Unit,
    onOpenWizard: () -> Unit,
    onOpenQuietMode: () -> Unit,
    onOpenAudit: () -> Unit,
) {
    val context = LocalContext.current
    var snapshot by remember { mutableStateOf<HydraStealthSnapshot?>(null) }

    LaunchedEffect(refreshTick) {
        snapshot = withContext(Dispatchers.IO) {
            collectHydraStealthSnapshot(context)
        }
    }

    val snap = snapshot
    val statusText = when {
        snap == null -> "正在检测隐藏链路与配套模块"
        snap.quietModeActive -> "临检静音模式开启中 · su_compat 与寄生服务已暂停"
        snap.issueCount == 0 -> "核心链路正常 · 环境无异常痕迹"
        snap.hasPendingReboot && snap.issueCount == 1 -> "有待重启生效的配套模块"
        else -> "发现 ${snap.issueCount} 项待处理或环境痕迹"
    }
    val statusColor = when {
        snap == null -> MaterialTheme.colorScheme.onSurfaceVariant
        snap.quietModeActive || snap.issueCount == 0 -> MaterialTheme.colorScheme.primary
        else -> MaterialTheme.colorScheme.secondary
    }

    LiquidGlassCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Icon(
                    imageVector = Icons.Outlined.Shield,
                    contentDescription = null,
                    tint = statusColor,
                    modifier = Modifier.size(22.dp),
                )
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = stringResource(R.string.hydra_center_health_title),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = statusText,
                        style = MaterialTheme.typography.bodySmall,
                        color = statusColor,
                    )
                }
                IconButton(
                    onClick = onRefresh,
                    modifier = Modifier.size(36.dp),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Update,
                        contentDescription = "刷新",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }

            if (snap != null) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    HealthSummaryRow(
                        label = "内核隐匿驱动",
                        value = if (snap.hydraKernelReady) {
                            "v2.07+ 即时驱动已就绪（0 秒热切换）"
                        } else {
                            "旧版 LKM 运行中 · 请到主页「安装 → 直接安装」更新并重启"
                        },
                    )
                    HealthSummaryRow(
                        label = "控制台通道",
                        value = portStatusLabel(snap.portStatus),
                    )
                    val modsText = when {
                        snap.updatableModulesCount > 0 -> "可升级 ${snap.updatableModulesCount} 个配套模块（已就绪 ${snap.readyModulesCount}/3）"
                        snap.hasPendingReboot -> "已刷入 ${snap.readyModulesCount}/3（部分待重启生效）"
                        else -> "已就绪 ${snap.readyModulesCount}/3（Fix / AutoStart / Console）"
                    }
                    HealthSummaryRow(
                        label = "配套模块",
                        value = modsText,
                    )
                    val unameText = buildString {
                        when {
                            snap.hydraKernelReady && snap.hydraUnameLiveActive -> append("内核已生效 · ${snap.liveKernelRelease}")
                            snap.unameHideEnabled && !snap.hydraKernelReady -> append("配置已开但驱动未升级 · ${snap.liveKernelRelease}")
                            snap.unameHideEnabled -> append("配置已开 · ${snap.liveKernelRelease}")
                            else -> append("未开启 · ${snap.liveKernelRelease}")
                        }
                        if (snap.pathHideEnabled) {
                            append(if (snap.hydraPathhideLiveActive) " · 路径隐藏生效中" else " · 路径隐藏待驱动更新")
                        }
                    }
                    HealthSummaryRow(
                        label = "内核名伪装",
                        value = unameText,
                    )
                    val envText = if (snap.envAudit.envIssueCount == 0) {
                        "无高风险残留" + if (snap.envAudit.trickyStoreActive) " · TrickyStore 已启用" else ""
                    } else {
                        "发现 ${snap.envAudit.envIssueCount} 项环境痕迹（可在详情一键清理）"
                    }
                    HealthSummaryRow(
                        label = "环境与 TEE",
                        value = envText,
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    LiquidButton(
                        onClick = onOpenDiagnostics,
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                    ) {
                        Text("详情与一键修复")
                    }
                    LiquidTonalButton(
                        onClick = onOpenWizard,
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                    ) {
                        Text("极致隐藏向导")
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    LiquidTonalButton(
                        onClick = onOpenQuietMode,
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                    ) {
                        Text(if (snap?.quietModeActive == true) "退出临检模式" else "临检静音模式")
                    }
                    LiquidTonalButton(
                        onClick = onOpenAudit,
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                    ) {
                        Text("探测审计日志")
                    }
                }
            }
        }
    }
}

@Composable
private fun HealthSummaryRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.width(76.dp),
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
fun HydraStealthDiagnosticsDialog(
    refreshTick: Int,
    onRefresh: () -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var snapshot by remember { mutableStateOf<HydraStealthSnapshot?>(null) }
    var busyKey by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(refreshTick) {
        snapshot = withContext(Dispatchers.IO) {
            collectHydraStealthSnapshot(context)
        }
    }

    Dialog(onDismissRequest = onDismiss) {
        LiquidDialogSurface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(22.dp),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 560.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = stringResource(R.string.hydra_center_diag_title),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = stringResource(R.string.hydra_center_diag_subtitle),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                val snap = snapshot
                if (snap == null) {
                    Text(
                        text = "正在扫描系统状态…",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    DiagnosticActionRow(
                        icon = Icons.Outlined.Memory,
                        title = "内核隐匿驱动 (LKM)",
                        detail = if (snap.hydraKernelReady) {
                            "v2.07+ 即时同步驱动运行中（内核名与路径隐藏均可毫秒级热切换）"
                        } else {
                            "当前加载的是旧版 LKM，更新 APK 不会自动替换内核驱动；请前往主页「安装 → 直接安装」刷入新版并重启"
                        },
                        ok = snap.hydraKernelReady,
                        actionLabel = null,
                        enabled = false,
                        onAction = {},
                    )

                    DiagnosticActionRow(
                        icon = Icons.Outlined.Security,
                        title = "SELinux Fix 模块",
                        detail = when {
                            snap.selinuxFix.isReadyOrPending -> snap.selinuxFix.summaryLabel()
                            snap.hydraKernelReady -> "v2.07+ 内核已内置直读提权，无需安装"
                            else -> "旧版内核若开启内核名隐藏建议安装"
                        },
                        ok = !snap.selinuxFix.hasUpdate && (snap.hydraKernelReady || snap.selinuxFix.isReadyOrPending || !snap.unameHideEnabled),
                        actionLabel = when {
                            busyKey == "selfix" -> "安装中…"
                            snap.selinuxFix.hasUpdate -> "升级"
                            snap.selinuxFix.isReadyOrPending -> "重装"
                            else -> "安装"
                        },
                        enabled = busyKey == null,
                    ) {
                        busyKey = "selfix"
                        scope.launch {
                            val (_, msg) = withContext(Dispatchers.IO) { installSelinuxFixModule(context) }
                            busyKey = null
                            Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                            onRefresh()
                        }
                    }

                    DiagnosticActionRow(
                        icon = Icons.Outlined.SettingsSuggest,
                        title = "AutoStart 仲裁模块",
                        detail = snap.autoStart.summaryLabel(),
                        ok = snap.autoStart.isReadyOrPending && !snap.autoStart.hasUpdate,
                        actionLabel = when {
                            busyKey == "autostart" -> "刷入中…"
                            snap.autoStart.hasUpdate -> "升级"
                            snap.autoStart.isReadyOrPending -> "重装"
                            else -> "安装"
                        },
                        enabled = busyKey == null,
                    ) {
                        busyKey = "autostart"
                        scope.launch {
                            val (_, msg) = withContext(Dispatchers.IO) {
                                installBundledAssetModule(context, AUTOSTART_ASSET, "diag_autostart.zip")
                            }
                            busyKey = null
                            Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                            onRefresh()
                        }
                    }

                    DiagnosticActionRow(
                        icon = Icons.Outlined.Language,
                        title = "独立控制台模块",
                        detail = snap.standaloneConsole.summaryLabel(),
                        ok = snap.standaloneConsole.isReadyOrPending && !snap.standaloneConsole.hasUpdate,
                        actionLabel = when {
                            busyKey == "console" -> "刷入中…"
                            snap.standaloneConsole.hasUpdate -> "升级"
                            snap.standaloneConsole.isReadyOrPending -> "重装"
                            else -> "安装"
                        },
                        enabled = busyKey == null,
                    ) {
                        busyKey = "console"
                        scope.launch {
                            val (_, msg) = withContext(Dispatchers.IO) {
                                installBundledAssetModule(context, STANDALONE_ASSET, "diag_console.zip")
                            }
                            busyKey = null
                            Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                            onRefresh()
                        }
                    }

                    val coreNeedAction = !snap.autoStart.isReadyOrPending || snap.autoStart.hasUpdate ||
                        !snap.standaloneConsole.isReadyOrPending || snap.standaloneConsole.hasUpdate ||
                        snap.selinuxFix.hasUpdate
                    if (coreNeedAction) {
                        LiquidButton(
                            onClick = {
                                busyKey = "all"
                                scope.launch {
                                    val msg = withContext(Dispatchers.IO) {
                                        var okCount = 0
                                        var failCount = 0
                                        if (snap.selinuxFix.hasUpdate) {
                                            if (installSelinuxFixModule(context).first) okCount++ else failCount++
                                        }
                                        if (!snap.autoStart.isReadyOrPending || snap.autoStart.hasUpdate) {
                                            if (installBundledAssetModule(context, AUTOSTART_ASSET, "diag_autostart.zip").first) okCount++ else failCount++
                                        }
                                        if (!snap.standaloneConsole.isReadyOrPending || snap.standaloneConsole.hasUpdate) {
                                            if (installBundledAssetModule(context, STANDALONE_ASSET, "diag_console.zip").first) okCount++ else failCount++
                                        }
                                        if (failCount == 0) {
                                            "已处理 $okCount 个配套模块，重启后生效"
                                        } else {
                                            "成功 $okCount 个，失败 $failCount 个，请检查 root 权限"
                                        }
                                    }
                                    busyKey = null
                                    Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                                    onRefresh()
                                }
                            },
                            enabled = busyKey == null,
                            modifier = Modifier.fillMaxWidth(),
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                        ) {
                            Text(if (busyKey == "all") "正在处理配套模块…" else "一键安装 / 升级全部配套模块")
                        }
                    }

                    DiagnosticActionRow(
                        icon = Icons.Outlined.Verified,
                        title = "控制台访问密钥",
                        detail = if (snap.token.length >= 16) {
                            "已就绪 (${snap.token.take(6)}…${snap.token.takeLast(4)})"
                        } else {
                            "未初始化（/data/adb/hydra/token）"
                        },
                        ok = snap.token.length >= 16,
                        actionLabel = if (snap.token.length >= 16) "复制地址" else "生成",
                        enabled = busyKey == null,
                    ) {
                        if (snap.token.length >= 16) {
                            copyHydraText(context, "hydra_url", "http://127.0.0.1:${ParasiteService.PORT}/${snap.token}/")
                            Toast.makeText(context, "完整控制台地址已复制", Toast.LENGTH_SHORT).show()
                        } else {
                            busyKey = "token"
                            scope.launch {
                                withContext(Dispatchers.IO) { ensureHydraToken() }
                                busyKey = null
                                Toast.makeText(context, "访问密钥已生成", Toast.LENGTH_SHORT).show()
                                onRefresh()
                            }
                        }
                    }

                    val portOk = when {
                        snap.portStatus == HydraPortStatus.PARASITE_ONLINE -> true
                        snap.portStatus == HydraPortStatus.STANDALONE_ONLINE -> true
                        !snap.parasitePrefOn && !snap.ultStealthPrefOn -> true
                        else -> false
                    }
                    val portBtnLabel = when {
                        snap.portStatus == HydraPortStatus.OFFLINE && snap.parasitePrefOn -> "启动寄生"
                        (snap.portStatus == HydraPortStatus.PARASITE_ONLINE || snap.portStatus == HydraPortStatus.STANDALONE_ONLINE) && snap.token.length >= 16 -> "打开"
                        else -> null
                    }
                    DiagnosticActionRow(
                        icon = Icons.Outlined.Build,
                        title = "本地端口 38214",
                        detail = portStatusLabel(snap.portStatus),
                        ok = portOk,
                        actionLabel = portBtnLabel,
                        enabled = busyKey == null,
                    ) {
                        if (snap.portStatus == HydraPortStatus.OFFLINE && snap.parasitePrefOn) {
                            val si = Intent(context, ParasiteService::class.java)
                            if (android.os.Build.VERSION.SDK_INT >= 26) {
                                context.startForegroundService(si)
                            } else {
                                context.startService(si)
                            }
                            Toast.makeText(context, "已请求启动寄生工作台", Toast.LENGTH_SHORT).show()
                            onRefresh()
                        } else if (snap.token.length >= 16) {
                            openHydraUrl(context, "http://127.0.0.1:${ParasiteService.PORT}/${snap.token}/")
                        }
                    }

                    val unameDetail = buildString {
                        when {
                            snap.hydraKernelReady && snap.hydraUnameLiveActive -> append("内核已生效")
                            snap.unameHideEnabled && !snap.hydraKernelReady -> append("配置已开启（需更新 LKM 驱动并重启）")
                            snap.unameHideEnabled -> append("配置已开启（等待同步）")
                            else -> append("未开启")
                        }
                        if (snap.unameCustomName.isNotBlank()) {
                            append(" · 目标: ${snap.unameCustomName}")
                        }
                        append(" · 当前生效: ${snap.liveKernelRelease}")
                    }
                    DiagnosticActionRow(
                        icon = Icons.Outlined.Memory,
                        title = "内核名伪装",
                        detail = unameDetail,
                        ok = snap.hydraKernelReady || !snap.unameHideEnabled,
                        actionLabel = null,
                        enabled = false,
                        onAction = {},
                    )

                    val pathDetail = when {
                        snap.hydraPathhideReady && snap.hydraPathhideLiveActive -> "内核路径隐藏已实时生效（/data/adb 对普通应用不可见）"
                        snap.pathHideEnabled && !snap.hydraPathhideReady -> "配置已开启，但需刷入 v2.07+ LKM 并重启后生效"
                        snap.hydraPathhideReady -> "已就绪 · 当前未开启（可在设置页即时切换）"
                        else -> "未开启（且当前 LKM 不支持路径隐藏动态开关）"
                    }
                    DiagnosticActionRow(
                        icon = Icons.Outlined.Policy,
                        title = "内核路径隐藏 (/data/adb/hydra)",
                        detail = pathDetail,
                        ok = snap.hydraPathhideReady || !snap.pathHideEnabled,
                        actionLabel = null,
                        enabled = false,
                        onAction = {},
                    )

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))

                    Text(
                        text = "环境痕迹与 TEE 生态",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                    )

                    val env = snap.envAudit
                    val tmpHasResidue = env.tmpSuspiciousFiles.isNotEmpty() || env.magiskLogResidues.isNotEmpty()
                    val tmpDetail = buildString {
                        if (env.tmpSuspiciousFiles.isEmpty()) {
                            append("/data/local/tmp 无可疑包或脚本")
                        } else {
                            append("发现 ${env.tmpSuspiciousFiles.size} 项: ")
                            append(env.tmpSuspiciousFiles.take(3).joinToString(", "))
                            if (env.tmpSuspiciousFiles.size > 3) append(" 等")
                        }
                        if (env.tmpPermMode.isNotEmpty()) {
                            append(" · 权限 ${env.tmpPermMode}")
                        }
                        if (env.magiskLogResidues.isNotEmpty()) {
                            append(" · 旧日志残留 ${env.magiskLogResidues.size} 项")
                        }
                    }
                    DiagnosticActionRow(
                        icon = Icons.Outlined.Delete,
                        title = "/data/local/tmp 残留与权限",
                        detail = tmpDetail,
                        ok = !tmpHasResidue,
                        actionLabel = if (busyKey == "clean_tmp") "清理中…" else if (tmpHasResidue) "一键清理" else null,
                        enabled = busyKey == null,
                    ) {
                        busyKey = "clean_tmp"
                        scope.launch {
                            val (_, msg) = withContext(Dispatchers.IO) { cleanDataLocalTmpTraces() }
                            busyKey = null
                            Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                            onRefresh()
                        }
                    }

                    DiagnosticActionRow(
                        icon = Icons.Outlined.BugReport,
                        title = "ADB / USB 调试",
                        detail = if (env.adbEnabled) "已开启（金融与高风控应用常检测此项）" else "已关闭",
                        ok = !env.adbEnabled,
                        actionLabel = if (busyKey == "adb_off") "关闭中…" else if (env.adbEnabled) "关闭 ADB" else null,
                        enabled = busyKey == null,
                    ) {
                        busyKey = "adb_off"
                        scope.launch {
                            val ok = withContext(Dispatchers.IO) { disableAdbDebugging() }
                            busyKey = null
                            Toast.makeText(context, if (ok) "已关闭 ADB 调试" else "关闭失败", Toast.LENGTH_SHORT).show()
                            onRefresh()
                        }
                    }

                    DiagnosticActionRow(
                        icon = Icons.Outlined.Policy,
                        title = "SELinux 运行模式",
                        detail = if (env.selinuxEnforcing) "Enforcing（正常强制模式）" else "非 Enforcing（存在风险特征）",
                        ok = env.selinuxEnforcing,
                        actionLabel = null,
                        enabled = false,
                        onAction = {},
                    )

                    val teeDetail = buildString {
                        append(if (env.trickyStoreActive) "TrickyStore 已启用" else "TrickyStore 未安装或未启用")
                        if (env.trickyStoreActive) {
                            append(if (env.trickyKeyboxPresent) " · Keybox 已就绪" else " · 缺少 keybox.xml")
                        }
                        append(" · ")
                        append(if (env.zygiskActiveName.isNotEmpty()) env.zygiskActiveName else "未启用 Zygisk 模块")
                    }
                    DiagnosticActionRow(
                        icon = Icons.Outlined.Lock,
                        title = "BL / TEE 生态",
                        detail = teeDetail,
                        ok = env.trickyStoreActive && env.trickyKeyboxPresent,
                        actionLabel = null,
                        enabled = false,
                        onAction = {},
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                ) {
                    LiquidTonalButton(
                        onClick = onRefresh,
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                    ) {
                        Text("重新检测")
                    }
                    LiquidButton(
                        onClick = onDismiss,
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                    ) {
                        Text("关闭")
                    }
                }
            }
        }
    }
}

@Composable
private fun DiagnosticActionRow(
    icon: ImageVector,
    title: String,
    detail: String,
    ok: Boolean,
    actionLabel: String?,
    enabled: Boolean,
    onAction: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.65f))
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(
            imageVector = if (ok) icon else Icons.Outlined.ErrorOutline,
            contentDescription = null,
            tint = if (ok) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondary,
            modifier = Modifier.size(20.dp),
        )
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = detail,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (actionLabel != null) {
            LiquidTonalButton(
                onClick = onAction,
                enabled = enabled,
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
            ) {
                Text(actionLabel)
            }
        }
    }
}

@Composable
fun HydraUltimateStealthWizardDialog(
    refreshTick: Int,
    onStateChanged: () -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var snapshot by remember { mutableStateOf<HydraStealthSnapshot?>(null) }
    var installing by remember { mutableStateOf(false) }
    var tokenCopied by remember { mutableStateOf(false) }
    var confirmReboot by remember { mutableStateOf(false) }

    LaunchedEffect(refreshTick) {
        snapshot = withContext(Dispatchers.IO) {
            collectHydraStealthSnapshot(context)
        }
    }

    val snap = snapshot
    val step1Ready = snap != null && snap.allUltimateModulesPresent && !snap.parasitePrefOn && snap.ultStealthPrefOn
    val step2Ready = snap != null && snap.token.length >= 16

    Dialog(onDismissRequest = onDismiss) {
        LiquidDialogSurface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(22.dp),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 580.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = stringResource(R.string.hydra_center_ult_title),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = stringResource(R.string.hydra_center_ult_subtitle),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                // Step 1
                WizardStepCard(
                    stepNumber = "步骤 1",
                    title = "停用寄生服务并刷入双内置模块",
                    done = step1Ready,
                    description = if (snap == null) {
                        "正在读取模块状态…"
                    } else {
                        "AutoStart: ${snap.autoStart.summaryLabel()}\n独立控制台: ${snap.standaloneConsole.summaryLabel()}\nSELinux Fix: ${snap.selinuxFix.summaryLabel()}"
                    },
                ) {
                    LiquidButton(
                        onClick = {
                            installing = true
                            scope.launch {
                                val result = withContext(Dispatchers.IO) {
                                    context.getSharedPreferences("parasite", Context.MODE_PRIVATE)
                                        .edit().putBoolean("enabled", false).apply()
                                    context.stopService(Intent(context, ParasiteService::class.java))

                                    ensureHydraToken()
                                    val (okAuto, _) = installBundledAssetModule(
                                        context,
                                        AUTOSTART_ASSET,
                                        "ult_autostart.zip",
                                    )
                                    val (okConsole, _) = installBundledAssetModule(
                                        context,
                                        STANDALONE_ASSET,
                                        "ult_console.zip",
                                    )
                                    if (!isSelinuxFixPresent() || snap?.selinuxFix?.hasUpdate == true) {
                                        installSelinuxFixModule(context)
                                    }
                                    if (okAuto && okConsole) {
                                        writeHydraUltMode(true)
                                        context.getSharedPreferences("ultstealth", Context.MODE_PRIVATE)
                                            .edit().putBoolean("enabled", true).apply()
                                        true to "双模块已刷入并开启极致隐藏，请保存密钥后重启"
                                    } else {
                                        false to "刷入失败（AutoStart=$okAuto, Console=$okConsole）"
                                    }
                                }
                                installing = false
                                Toast.makeText(context, result.second, Toast.LENGTH_LONG).show()
                                onStateChanged()
                            }
                        },
                        enabled = !installing,
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                    ) {
                        Text(
                            if (installing) "正在停用寄生并刷入…"
                            else if (step1Ready) "重新刷入模块"
                            else "停用寄生并刷入模块"
                        )
                    }
                }

                // Step 2
                WizardStepCard(
                    stepNumber = "步骤 2",
                    title = "备份控制台访问密钥",
                    done = tokenCopied,
                    description = if (step2Ready && snap != null) {
                        "当前密钥: ${snap.token}\n地址: http://127.0.0.1:${ParasiteService.PORT}/${snap.token}/"
                    } else {
                        "尚未检测到持久化密钥，请先执行步骤 1 或立即生成"
                    },
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        LiquidButton(
                            onClick = {
                                scope.launch {
                                    val tok = withContext(Dispatchers.IO) { ensureHydraToken() }
                                    val url = "http://127.0.0.1:${ParasiteService.PORT}/$tok/"
                                    copyHydraText(context, "hydra_url", url)
                                    tokenCopied = true
                                    Toast.makeText(context, "完整地址已复制，请妥善保存", Toast.LENGTH_LONG).show()
                                    onStateChanged()
                                }
                            },
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                        ) {
                            Text("复制完整地址")
                        }
                        if (step2Ready && snap != null) {
                            LiquidTonalButton(
                                onClick = {
                                    copyHydraText(context, "hydra_token", snap.token)
                                    tokenCopied = true
                                    Toast.makeText(context, "密钥已复制", Toast.LENGTH_SHORT).show()
                                },
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                            ) {
                                Text("复制密钥")
                            }
                        }
                    }
                }

                // Step 3
                WizardStepCard(
                    stepNumber = "步骤 3",
                    title = "重启设备使模块与规则生效",
                    done = snap != null && snap.allUltimateModulesPresent && !snap.hasPendingReboot,
                    description = if (snap?.hasPendingReboot == true) {
                        "检测到待重启生效的模块，请先保存密钥再重启设备"
                    } else {
                        "若刚刚刷入模块或开启内核名伪装，需重启后由独立控制台接管端口"
                    },
                ) {
                    LiquidTonalButton(
                        onClick = {
                            if (!confirmReboot) {
                                confirmReboot = true
                            } else {
                                confirmReboot = false
                                reboot("")
                            }
                        },
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.PowerSettingsNew,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(if (confirmReboot) "再次点击确认重启" else "重启设备")
                    }
                }

                // Step 4
                WizardStepCard(
                    stepNumber = "步骤 4",
                    title = "卸载 HydraSU 管理器（重启验证后执行）",
                    done = false,
                    description = "重启后先在浏览器测试能否打开 127.0.0.1:38214 控制台，确认无误后再卸载本应用；AutoStart 模块会自动移交端口。",
                ) {
                    LiquidTonalButton(
                        onClick = {
                            val intent = Intent(
                                Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                Uri.parse("package:${context.packageName}"),
                            )
                            context.startActivity(intent)
                        },
                        enabled = snap?.allUltimateModulesPresent == true && step2Ready,
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Delete,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(Modifier.width(6.dp))
                        Text("打开应用信息以卸载")
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                ) {
                    LiquidTonalButton(
                        onClick = onStateChanged,
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                    ) {
                        Text("刷新状态")
                    }
                    LiquidButton(
                        onClick = onDismiss,
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                    ) {
                        Text("完成")
                    }
                }
            }
        }
    }
}

@Composable
private fun WizardStepCard(
    stepNumber: String,
    title: String,
    done: Boolean,
    description: String,
    action: @Composable () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.72f))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                imageVector = if (done) Icons.Outlined.CheckCircle else Icons.Outlined.Info,
                contentDescription = null,
                tint = if (done) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp),
            )
            Text(
                text = "$stepNumber · $title",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
        Text(
            text = description,
            style = MaterialTheme.typography.bodySmall,
            fontFamily = FontFamily.Default,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        action()
    }
}

@Composable
fun HydraSelinuxFixPromptDialog(
    onInstalled: () -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }

    Dialog(onDismissRequest = onDismiss) {
        LiquidDialogSurface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(22.dp),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.VisibilityOff,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(22.dp),
                    )
                    Text(
                        text = stringResource(R.string.hydra_center_selinux_title),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                }

                Text(
                    text = stringResource(R.string.hydra_center_selinux_subtitle),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                ) {
                    LiquidTonalButton(
                        onClick = onDismiss,
                        enabled = !busy,
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                    ) {
                        Text("暂不")
                    }
                    LiquidButton(
                        onClick = {
                            busy = true
                            scope.launch {
                                val (ok, msg) = withContext(Dispatchers.IO) { installSelinuxFixModule(context) }
                                busy = false
                                Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                                if (ok) {
                                    onInstalled()
                                }
                                onDismiss()
                            }
                        },
                        enabled = !busy,
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                    ) {
                        Text(if (busy) "安装中…" else "自动安装")
                    }
                }
            }
        }
    }
}

@Composable
fun HydraDisguisePickerDialog(
    currentMode: Int,
    iconHidden: Boolean,
    onApplied: (Int) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    var selectedMode by remember(currentMode) { mutableIntStateOf(currentMode) }

    Dialog(onDismissRequest = onDismiss) {
        LiquidDialogSurface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(22.dp),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = stringResource(R.string.hydra_center_disguise_title),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = stringResource(
                            if (iconHidden) R.string.hydra_center_disguise_hidden else R.string.hydra_center_disguise_hint
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                HYDRA_DISGUISE_OPTIONS.forEach { option ->
                    val selected = selectedMode == option.mode
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainer.copy(alpha = if (selected) 0.92f else 0.55f))
                            .clickable { selectedMode = option.mode }
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Icon(
                            imageVector = if (selected) Icons.Outlined.RadioButtonChecked else Icons.Outlined.RadioButtonUnchecked,
                            contentDescription = null,
                            tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp),
                        )
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Text(
                                text = option.label,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Medium,
                            )
                            Text(
                                text = option.summary,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                ) {
                    LiquidTonalButton(
                        onClick = onDismiss,
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                    ) {
                        Text("取消")
                    }
                    LiquidButton(
                        onClick = {
                            applyLauncherAppearance(context, selectedMode, iconHidden)
                            val label = HYDRA_DISGUISE_OPTIONS.firstOrNull { it.mode == selectedMode }?.label ?: "HydraSU 原版"
                            Toast.makeText(context, "桌面外观已设为「$label」", Toast.LENGTH_SHORT).show()
                            onApplied(selectedMode)
                            onDismiss()
                        },
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                    ) {
                        Text("应用")
                    }
                }
            }
        }
    }
}

@Composable
fun HydraQuietModeDialog(
    refreshTick: Int,
    onStateChanged: () -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var active by remember { mutableStateOf(isQuietModeActive(context)) }
    var alsoHideIcon by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }

    LaunchedEffect(refreshTick) {
        active = isQuietModeActive(context)
    }

    Dialog(onDismissRequest = onDismiss) {
        LiquidDialogSurface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(22.dp),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(
                        imageVector = if (active) Icons.Outlined.Restore else Icons.Outlined.RemoveModerator,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(22.dp),
                    )
                    Text(
                        text = stringResource(if (active) R.string.hydra_center_quiet_exit else R.string.hydra_center_quiet_enter),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                }

                Text(
                    text = if (active) {
                        "当前处于临检静音状态（su_compat 与寄生服务已暂停）。点击下方按钮将按进入前的状态快照一键恢复。"
                    } else {
                        "打开强风控应用前一键静默环境：自动记录当前状态快照，并暂停 su_compat、停止寄生工作台服务、清理 /data/local/tmp 残留。"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                if (!active) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.65f))
                            .clickable { alsoHideIcon = !alsoHideIcon }
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Checkbox(
                            checked = alsoHideIcon,
                            onCheckedChange = { alsoHideIcon = it },
                        )
                        Text(
                            text = "同时隐藏桌面图标（建议已记下控制台地址后勾选）",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                ) {
                    LiquidTonalButton(
                        onClick = onDismiss,
                        enabled = !busy,
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                    ) {
                        Text("取消")
                    }
                    LiquidButton(
                        onClick = {
                            busy = true
                            scope.launch {
                                val (_, msg) = withContext(Dispatchers.IO) {
                                    if (active) {
                                        exitQuietInspectionMode(context)
                                    } else {
                                        enterQuietInspectionMode(context, alsoHideIcon)
                                    }
                                }
                                busy = false
                                Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                                onStateChanged()
                                onDismiss()
                            }
                        },
                        enabled = !busy,
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                    ) {
                        Text(
                            when {
                                busy -> "执行中…"
                                active -> "恢复原有配置"
                                else -> "进入静音模式"
                            }
                        )
                    }
                }
            }
        }
    }
}

private data class HydraAuditSnapshot(
    val sulogSupported: Boolean,
    val sulogEnabled: Boolean,
    val ksuLines: List<String>,
    val avcLines: List<String>,
)

private suspend fun collectAuditSnapshot(): HydraAuditSnapshot {
    val supported = getFeatureStatus("sulog") == "supported"
    val enabled = supported && getFeaturePersistValue("sulog") == 1L

    val ksuCmd = """
        for f in $(ls -t /data/adb/ksu/log/*.log 2>/dev/null | head -n 2); do
            tail -n 30 "${'$'}f" 2>/dev/null
        done
        dmesg 2>/dev/null | grep -iE 'kernelsu|ksu|hydrasu|su_compat|umount|sulog' | tail -n 50
    """.trimIndent()
    val ksuLines = Shell.cmd(ksuCmd).exec().out.filter { it.isNotBlank() }.takeLast(60)

    val avcCmd = "dmesg 2>/dev/null | grep -i 'avc:.*denied' | tail -n 50"
    val avcLines = Shell.cmd(avcCmd).exec().out.filter { it.isNotBlank() }.takeLast(50)

    return HydraAuditSnapshot(
        sulogSupported = supported,
        sulogEnabled = enabled,
        ksuLines = ksuLines,
        avcLines = avcLines,
    )
}

@Composable
fun HydraAuditLogDialog(
    onStateChanged: () -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var snapshot by remember { mutableStateOf<HydraAuditSnapshot?>(null) }
    var filterTab by remember { mutableIntStateOf(0) }
    var reloadTick by remember { mutableIntStateOf(0) }
    var busy by remember { mutableStateOf(false) }

    LaunchedEffect(reloadTick) {
        snapshot = withContext(Dispatchers.IO) {
            collectAuditSnapshot()
        }
    }

    val snap = snapshot
    val displayLines = remember(snap, filterTab) {
        if (snap == null) {
            emptyList()
        } else {
            when (filterTab) {
                1 -> snap.ksuLines
                2 -> snap.avcLines
                else -> (snap.ksuLines + snap.avcLines).takeLast(80)
            }
        }
    }

    Dialog(onDismissRequest = onDismiss) {
        LiquidDialogSurface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(22.dp),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 580.dp)
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Terminal,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp),
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.hydra_center_audit_title),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            text = when {
                                snap == null -> stringResource(R.string.hydra_center_audit_loading)
                                !snap.sulogSupported -> stringResource(R.string.hydra_center_audit_no_sulog)
                                snap.sulogEnabled -> stringResource(R.string.hydra_center_audit_sulog_on)
                                else -> stringResource(R.string.hydra_center_audit_sulog_off)
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    if (snap?.sulogSupported == true) {
                        LiquidTonalButton(
                            onClick = {
                                val nextVal = if (snap.sulogEnabled) 0 else 1
                                busy = true
                                scope.launch {
                                    val ok = withContext(Dispatchers.IO) {
                                        execKsud("feature set sulog $nextVal", true) && execKsud("feature save", true)
                                    }
                                    busy = false
                                    if (ok) {
                                        Toast.makeText(
                                            context,
                                            if (nextVal == 1) "sulog 审计已开启" else "sulog 审计已关闭",
                                            Toast.LENGTH_SHORT,
                                        ).show()
                                        reloadTick++
                                        onStateChanged()
                                    }
                                }
                            },
                            enabled = !busy,
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        ) {
                            Text(if (snap.sulogEnabled) "关闭 sulog" else "开启 sulog")
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(0 to "全部", 1 to "KSU 与提权", 2 to "SELinux AVC").forEach { (idx, title) ->
                        val activeTab = filterTab == idx
                        if (activeTab) {
                            LiquidButton(
                                onClick = { filterTab = idx },
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            ) {
                                Text(title)
                            }
                        } else {
                            LiquidTonalButton(
                                onClick = { filterTab = idx },
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            ) {
                                Text(title)
                            }
                        }
                    }
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 180.dp, max = 320.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.78f))
                        .verticalScroll(rememberScrollState())
                        .padding(12.dp),
                ) {
                    SelectionContainer {
                        Text(
                            text = when {
                                snap == null -> "加载中…"
                                displayLines.isEmpty() -> "当前筛选下暂无相关审计或探测日志"
                                else -> displayLines.joinToString("\n")
                            },
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontFamily = FontFamily.Monospace,
                                fontSize = 11.sp,
                                lineHeight = 15.sp,
                            ),
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                ) {
                    LiquidTonalButton(
                        onClick = {
                            busy = true
                            scope.launch {
                                withContext(Dispatchers.IO) { Shell.cmd("dmesg -c >/dev/null 2>&1").exec() }
                                busy = false
                                Toast.makeText(context, "已清空内核环形日志", Toast.LENGTH_SHORT).show()
                                reloadTick++
                            }
                        },
                        enabled = !busy,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    ) {
                        Text("清空 dmesg")
                    }
                    LiquidTonalButton(
                        onClick = { reloadTick++ },
                        enabled = !busy,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    ) {
                        Text("刷新")
                    }
                    LiquidButton(
                        onClick = onDismiss,
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                    ) {
                        Text("关闭")
                    }
                }
            }
        }
    }
}
