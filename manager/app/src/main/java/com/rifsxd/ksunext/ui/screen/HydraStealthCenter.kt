package com.rifsxd.ksunext.ui.screen

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.system.Os
import android.util.Base64
import android.widget.Toast
import androidx.compose.foundation.background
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.Memory
import androidx.compose.material.icons.outlined.PowerSettingsNew
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.SettingsSuggest
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.Update
import androidx.compose.material.icons.outlined.Verified
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.rifsxd.ksunext.ParasiteService
import com.rifsxd.ksunext.ui.liquid.LiquidButton
import com.rifsxd.ksunext.ui.liquid.LiquidDialogSurface
import com.rifsxd.ksunext.ui.liquid.LiquidGlassCard
import com.rifsxd.ksunext.ui.liquid.LiquidTonalButton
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
internal const val STANDALONE_ASSET = "modules/HydraSU_Standalone_Console_v3.2.zip"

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
            if (unameHideEnabled && !selinuxReadyOrPending) count++
            if (ultStealthPrefOn && !allUltimateModulesPresent) count++
            if ((parasitePrefOn || ultStealthPrefOn) && token.length < 16) count++
            if (parasitePrefOn && portStatus == HydraPortStatus.OFFLINE) count++
            if (updatableModulesCount > 0) count++
            if (hasPendingReboot) count++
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

internal fun collectHydraStealthSnapshot(context: Context): HydraStealthSnapshot {
    val parasitePrefOn = context.getSharedPreferences("parasite", Context.MODE_PRIVATE).getBoolean("enabled", true)
    val ultStealthPrefOn = context.getSharedPreferences("ultstealth", Context.MODE_PRIVATE).getBoolean("enabled", false)
    val stealthPrefs = context.getSharedPreferences("stealth", Context.MODE_PRIVATE)
    val disguiseOn = stealthPrefs.getBoolean("disguise", false)
    val iconHidden = stealthPrefs.getBoolean("noicon", false)

    val hydraDirReady = Shell.cmd("[ -d /data/adb/hydra ]").exec().code == 0
    val token = readHydraConfigFile("token")
    val unameHideEnabled = readHydraConfigFile("uname_hide") == "1"
    val unameCustomName = readHydraConfigFile("uname_name")
    val liveKernelRelease = runCatching { Os.uname().release }.getOrDefault("Unknown")

    return HydraStealthSnapshot(
        selinuxFix = probeSingleModule("hydrasu_selinux_fix", "SELinux Fix 模块", "v1.0", 1),
        autoStart = probeSingleModule("hydrasu_autostart", "AutoStart 仲裁模块", "v2.5", 6),
        standaloneConsole = probeSingleModule("hydrasu_standalone_console", "独立控制台模块", "v3.2", 19),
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
        snap.issueCount == 0 -> "核心链路正常 · 各项状态一致"
        snap.hasPendingReboot && snap.issueCount == 1 -> "有待重启生效的配套模块"
        else -> "发现 ${snap.issueCount} 项待处理配置"
    }
    val statusColor = when {
        snap == null -> MaterialTheme.colorScheme.onSurfaceVariant
        snap.issueCount == 0 -> MaterialTheme.colorScheme.primary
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
                        text = "HydraSU 隐匿体检",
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
                    val unameText = if (snap.unameHideEnabled) {
                        if (snap.selinuxReadyOrPending) {
                            "已开启 · ${snap.liveKernelRelease}"
                        } else {
                            "已开启但缺少 SELinux Fix · ${snap.liveKernelRelease}"
                        }
                    } else {
                        "未开启 · ${snap.liveKernelRelease}"
                    }
                    HealthSummaryRow(
                        label = "内核名伪装",
                        value = unameText,
                    )
                }
            }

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
                        text = "HydraSU 隐匿链路诊断",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = "检测本地端口 38214、配套模块、SELinux 放行与访问密钥",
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
                        icon = Icons.Outlined.Security,
                        title = "SELinux Fix 模块",
                        detail = snap.selinuxFix.summaryLabel(),
                        ok = snap.selinuxFix.isReadyOrPending && !snap.selinuxFix.hasUpdate,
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

                    if (snap.missingOrUpdatableCount > 0) {
                        LiquidButton(
                            onClick = {
                                busyKey = "all"
                                scope.launch {
                                    val msg = withContext(Dispatchers.IO) {
                                        var okCount = 0
                                        var failCount = 0
                                        if (!snap.selinuxFix.isReadyOrPending || snap.selinuxFix.hasUpdate) {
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

                    val unameOk = !snap.unameHideEnabled || snap.selinuxReadyOrPending
                    val unameDetail = buildString {
                        append(if (snap.unameHideEnabled) "已开启" else "未开启")
                        if (snap.unameCustomName.isNotBlank()) {
                            append(" · 目标: ${snap.unameCustomName}")
                        }
                        append(" · 当前生效: ${snap.liveKernelRelease}")
                        if (snap.unameHideEnabled && !snap.selinuxReadyOrPending) {
                            append("（缺少 SELinux Fix，内核无法读取配置）")
                        }
                    }
                    DiagnosticActionRow(
                        icon = Icons.Outlined.Memory,
                        title = "内核名伪装",
                        detail = unameDetail,
                        ok = unameOk,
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
                        text = "极致隐藏 · 无管理器向导",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = "按顺序完成以下步骤后，卸载管理器即可通过浏览器访问 127.0.0.1:38214 管理 root",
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
                        text = "安装 SELinux 修复模块",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                }

                Text(
                    text = "检测到内核名伪装已开启，但尚未安装 HydraSU SELinux Fix 模块。系统默认会拦截内核读取 /data/adb/hydra 配置，安装此 2KB 放行模块并重启即可生效。",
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
