package com.rifsxd.ksunext.ui.screen

import android.content.Context
import android.content.pm.ApplicationInfo
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.FactCheck
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.rifsxd.ksunext.Natives
import com.rifsxd.ksunext.R
import com.rifsxd.ksunext.ui.liquid.LiquidButton
import com.rifsxd.ksunext.ui.liquid.LiquidGlassCard
import com.rifsxd.ksunext.ui.liquid.LiquidTonalButton
import com.rifsxd.ksunext.ui.util.HydraSusfsStatus
import com.rifsxd.ksunext.ui.util.getHydraSusfsStatus
import com.rifsxd.ksunext.ui.util.getSELinuxStatusRaw
import com.topjohnwu.superuser.Shell
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val SENSITIVE_PKG_KEYWORDS = listOf(
    "bank", "pay", "wallet", "alipay", "eg.android.alipaygphone",
    "unionpay", "icbc", "chinamworld", "cmb", "abchina", "boc",
    "psbc", "bocom", "cib", "citic", "pingan", "spdb", "cebbank",
    "tencent.mm", "jd.jrapp", "xueqiu", "eastmoney", "ths",
    "mihoyo", "genshin", "yuanshen", "starrail", "zenless",
    "tencent.tmgp", "netease", "hypergryph", "arknights", "pubg",
    "reveny", "nativetest", "momo", "hunter", "tbchecker", "holmes",
    "keyattestation", "integrity", "safetynet", "rootbeer", "applistdetector",
    "gov", "tax", "12123", "12306", "hsbc", "chase", "citibank", "revolut",
)

private data class AuditAppItem(
    val pkg: String,
    val label: String,
    val uid: Int,
)

private data class AuditCheckRow(
    val titleRes: Int,
    val passed: Boolean,
    val detail: String,
)

private data class AppAuditResult(
    val app: AuditAppItem,
    val allowSu: Boolean,
    val umountEnabled: Boolean,
    val checks: List<AuditCheckRow>,
)

private data class GlobalStealthState(
    val unameOn: Boolean,
    val pathhideOn: Boolean,
    val susfs: HydraSusfsStatus,
    val selinux: String,
    val tmpTraces: List<String>,
) {
    val issuesCount: Int
        get() {
            var n = 0
            if (!(unameOn && pathhideOn)) n++
            if (!(susfs.supported && susfs.hideMounts && susfs.syncProps)) n++
            if (selinux != "Enforcing") n++
            if (tmpTraces.isNotEmpty()) n++
            return n
        }
}

private data class BatchAuditSummary(
    val totalMatched: Int,
    val passedCount: Int,
    val unisolatedApps: List<AuditAppItem>,
    val rootGrantedApps: List<AuditAppItem>,
    val globalState: GlobalStealthState,
)

private fun loadAuditableApps(context: Context): List<AuditAppItem> {
    val pm = context.packageManager
    val selfPkg = context.packageName
    return runCatching { pm.getInstalledApplications(0) }
        .getOrDefault(emptyList())
        .asSequence()
        .filter { info ->
            val pkg = info.packageName ?: return@filter false
            pkg != selfPkg && (info.flags and ApplicationInfo.FLAG_SYSTEM) == 0
        }
        .map { info ->
            AuditAppItem(
                pkg = info.packageName,
                label = runCatching { pm.getApplicationLabel(info).toString() }.getOrDefault(info.packageName),
                uid = info.uid,
            )
        }
        .sortedBy { it.label.lowercase() }
        .toList()
}

private fun isSensitiveApp(app: AuditAppItem): Boolean {
    val pkgLow = app.pkg.lowercase()
    return SENSITIVE_PKG_KEYWORDS.any { pkgLow.contains(it) }
}

private suspend fun collectGlobalStealthState(): GlobalStealthState {
    val unameOn = runCatching { Natives.isHydraUnameEnabled() }.getOrDefault(false)
    val pathhideOn = runCatching { Natives.isHydraPathhideEnabled() }.getOrDefault(false)
    val susfs = runCatching { getHydraSusfsStatus() }.getOrDefault(HydraSusfsStatus())
    val selinux = getSELinuxStatusRaw()
    val tmpTraces = runCatching {
        Shell.cmd("ls -1 /data/local/tmp 2>/dev/null | grep -iE 'ksu|magisk|frida|hydra' | head -n 5")
            .exec()
            .out
            .filter { it.isNotBlank() }
    }.getOrDefault(emptyList())
    return GlobalStealthState(
        unameOn = unameOn,
        pathhideOn = pathhideOn,
        susfs = susfs,
        selinux = selinux,
        tmpTraces = tmpTraces,
    )
}

private suspend fun runAppStealthAudit(app: AuditAppItem): AppAuditResult {
    val profile = runCatching { Natives.getAppProfile(app.pkg, app.uid) }.getOrNull()
    val allowSu = profile?.allowSu == true
    val umountEnabled = runCatching {
        Natives.uidShouldUmount(app.uid) || profile?.umountModules == true
    }.getOrDefault(false)
    val global = collectGlobalStealthState()

    val checks = listOf(
        AuditCheckRow(
            titleRes = R.string.hydra_audit_chk_not_root,
            passed = !allowSu,
            detail = if (!allowSu) "OK" else "allowSu=true",
        ),
        AuditCheckRow(
            titleRes = R.string.hydra_audit_chk_umount,
            passed = umountEnabled,
            detail = if (umountEnabled) "umount=on" else "umount=off",
        ),
        AuditCheckRow(
            titleRes = R.string.hydra_audit_chk_kernel,
            passed = global.unameOn && global.pathhideOn,
            detail = "uname=${if (global.unameOn) "on" else "off"} · pathhide=${if (global.pathhideOn) "on" else "off"}",
        ),
        AuditCheckRow(
            titleRes = R.string.hydra_audit_chk_susfs,
            passed = global.susfs.supported && global.susfs.hideMounts && global.susfs.syncProps,
            detail = "lkm=${if (global.susfs.supported) "on" else "off"} · mnts=${if (global.susfs.hideMounts) "on" else "off"} · props=${if (global.susfs.syncProps) "on" else "off"}",
        ),
        AuditCheckRow(
            titleRes = R.string.hydra_audit_chk_selinux,
            passed = global.selinux == "Enforcing",
            detail = global.selinux,
        ),
        AuditCheckRow(
            titleRes = R.string.hydra_audit_chk_tmp,
            passed = global.tmpTraces.isEmpty(),
            detail = if (global.tmpTraces.isEmpty()) "clean" else "${global.tmpTraces.size} items",
        ),
    )
    return AppAuditResult(
        app = app,
        allowSu = allowSu,
        umountEnabled = umountEnabled,
        checks = checks,
    )
}

private suspend fun runBatchSensitiveAudit(allApps: List<AuditAppItem>): BatchAuditSummary {
    val targets = allApps.filter { isSensitiveApp(it) }
    val global = collectGlobalStealthState()
    val unisolated = ArrayList<AuditAppItem>()
    val rootGranted = ArrayList<AuditAppItem>()
    var passed = 0
    for (app in targets) {
        val profile = runCatching { Natives.getAppProfile(app.pkg, app.uid) }.getOrNull()
        val allowSu = profile?.allowSu == true
        val umountEnabled = runCatching {
            Natives.uidShouldUmount(app.uid) || profile?.umountModules == true
        }.getOrDefault(false)
        if (allowSu) {
            rootGranted.add(app)
        } else if (!umountEnabled) {
            unisolated.add(app)
        } else {
            passed++
        }
    }
    return BatchAuditSummary(
        totalMatched = targets.size,
        passedCount = passed,
        unisolatedApps = unisolated,
        rootGrantedApps = rootGranted,
        globalState = global,
    )
}

private fun buildSingleAuditReport(context: Context, res: AppAuditResult): String = buildString {
    appendLine("HydraSU App Stealth Audit")
    appendLine("App: ${res.app.label} (${res.app.pkg}, uid=${res.app.uid})")
    appendLine("Score: ${res.checks.count { it.passed }}/${res.checks.size}")
    res.checks.forEach { row ->
        val mark = if (row.passed) "PASS" else "WARN"
        appendLine("[$mark] ${context.getString(row.titleRes)}: ${row.detail}")
    }
}.trim()

private fun buildBatchAuditReport(summary: BatchAuditSummary): String = buildString {
    val g = summary.globalState
    appendLine("HydraSU Batch Sensitive App Stealth Audit")
    appendLine("Matched: ${summary.totalMatched} | Isolated: ${summary.passedCount}")
    appendLine("Unisolated non-root: ${summary.unisolatedApps.size}")
    appendLine("Root-granted warnings: ${summary.rootGrantedApps.size}")
    appendLine(
        "Global: uname=${if (g.unameOn) "on" else "off"} " +
            "pathhide=${if (g.pathhideOn) "on" else "off"} " +
            "susfs=${if (g.susfs.supported) "on" else "off"} " +
            "mounts=${if (g.susfs.hideMounts) "on" else "off"} " +
            "props=${if (g.susfs.syncProps) "on" else "off"} " +
            "selinux=${g.selinux} tmp_traces=${g.tmpTraces.size}"
    )
    if (summary.unisolatedApps.isNotEmpty()) {
        appendLine("Unisolated apps:")
        summary.unisolatedApps.forEach { appendLine("- ${it.label} (${it.pkg})") }
    }
    if (summary.rootGrantedApps.isNotEmpty()) {
        appendLine("Root-granted sensitive apps:")
        summary.rootGrantedApps.forEach { appendLine("- ${it.label} (${it.pkg})") }
    }
}.trim()

@Composable
fun HydraAppAuditCard(
    refreshTick: Int,
    onStateChanged: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var showPicker by remember { mutableStateOf(false) }
    var apps by remember { mutableStateOf<List<AuditAppItem>>(emptyList()) }
    var searchQuery by remember { mutableStateOf("") }
    var selectedApp by remember { mutableStateOf<AuditAppItem?>(null) }
    var auditResult by remember { mutableStateOf<AppAuditResult?>(null) }
    var batchSummary by remember { mutableStateOf<BatchAuditSummary?>(null) }
    var busy by remember { mutableStateOf(false) }

    LaunchedEffect(selectedApp, refreshTick) {
        val target = selectedApp ?: return@LaunchedEffect
        auditResult = withContext(Dispatchers.IO) { runAppStealthAudit(target) }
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
                    imageVector = Icons.Outlined.FactCheck,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurface,
                )
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = stringResource(R.string.hydra_audit_title),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = stringResource(R.string.hydra_audit_desc),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                LiquidTonalButton(
                    modifier = Modifier.weight(1f),
                    enabled = !busy,
                    onClick = {
                        scope.launch {
                            if (apps.isEmpty()) {
                                apps = withContext(Dispatchers.IO) { loadAuditableApps(context) }
                            }
                            showPicker = true
                        }
                    },
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Search,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = selectedApp?.label ?: stringResource(R.string.hydra_audit_pick_btn),
                        style = MaterialTheme.typography.labelLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                LiquidTonalButton(
                    modifier = Modifier.weight(1f),
                    enabled = !busy,
                    onClick = {
                        busy = true
                        scope.launch {
                            val loaded = if (apps.isEmpty()) {
                                withContext(Dispatchers.IO) { loadAuditableApps(context) }.also { apps = it }
                            } else {
                                apps
                            }
                            batchSummary = withContext(Dispatchers.IO) { runBatchSensitiveAudit(loaded) }
                            busy = false
                        }
                    },
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Shield,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = stringResource(
                            if (busy) R.string.hydra_audit_batch_running else R.string.hydra_audit_batch_btn
                        ),
                        style = MaterialTheme.typography.labelLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            val batch = batchSummary
            if (batch != null) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = stringResource(
                                R.string.hydra_audit_batch_summary,
                                batch.totalMatched,
                                batch.passedCount,
                                batch.unisolatedApps.size,
                                batch.rootGrantedApps.size,
                            ),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                        )
                        if (batch.totalMatched == 0) {
                            Text(
                                text = stringResource(R.string.hydra_audit_batch_empty),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        } else {
                            if (batch.unisolatedApps.isNotEmpty()) {
                                Text(
                                    text = batch.unisolatedApps.take(5).joinToString(" · ") { it.label },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            if (batch.globalState.issuesCount > 0) {
                                Text(
                                    text = stringResource(
                                        R.string.hydra_audit_batch_global_warn,
                                        batch.globalState.issuesCount,
                                    ),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontFamily = FontFamily.Monospace,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            if (batch.unisolatedApps.isNotEmpty()) {
                                LiquidButton(
                                    modifier = Modifier.weight(1f),
                                    enabled = !busy,
                                    onClick = {
                                        busy = true
                                        scope.launch {
                                            val fixed = withContext(Dispatchers.IO) {
                                                var count = 0
                                                for (app in batch.unisolatedApps) {
                                                    val ok = runCatching {
                                                        val cur = Natives.getAppProfile(app.pkg, app.uid)
                                                        if (cur.allowSu) {
                                                            false
                                                        } else {
                                                            Natives.setAppProfile(
                                                                cur.copy(
                                                                    nonRootUseDefault = false,
                                                                    umountModules = true,
                                                                )
                                                            )
                                                        }
                                                    }.getOrDefault(false)
                                                    if (ok) count++
                                                }
                                                count
                                            }
                                            batchSummary = withContext(Dispatchers.IO) {
                                                runBatchSensitiveAudit(apps)
                                            }
                                            busy = false
                                            Toast.makeText(
                                                context,
                                                context.getString(R.string.hydra_audit_batch_fix_done, fixed),
                                                Toast.LENGTH_SHORT,
                                            ).show()
                                            onStateChanged()
                                        }
                                    },
                                ) {
                                    Text(
                                        text = stringResource(
                                            R.string.hydra_audit_batch_fix_btn,
                                            batch.unisolatedApps.size,
                                        ),
                                        style = MaterialTheme.typography.labelMedium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }

                            LiquidTonalButton(
                                modifier = Modifier.weight(1f),
                                enabled = !busy,
                                onClick = {
                                    copyHydraText(
                                        context,
                                        "HydraSU Audit Report",
                                        buildBatchAuditReport(batch),
                                    )
                                    Toast.makeText(
                                        context,
                                        context.getString(R.string.hydra_audit_report_copied),
                                        Toast.LENGTH_SHORT,
                                    ).show()
                                },
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.ContentCopy,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = stringResource(R.string.hydra_audit_copy_report),
                                    style = MaterialTheme.typography.labelMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }

            val res = auditResult
            if (res != null) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            val passedCount = res.checks.count { it.passed }
                            Text(
                                text = stringResource(R.string.hydra_audit_score, passedCount, res.checks.size),
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                            )
                            TextButton(
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                onClick = {
                                    copyHydraText(
                                        context,
                                        "HydraSU Audit Report",
                                        buildSingleAuditReport(context, res),
                                    )
                                    Toast.makeText(
                                        context,
                                        context.getString(R.string.hydra_audit_report_copied),
                                        Toast.LENGTH_SHORT,
                                    ).show()
                                },
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.ContentCopy,
                                    contentDescription = null,
                                    modifier = Modifier.size(14.dp),
                                )
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    text = stringResource(R.string.hydra_audit_copy_report),
                                    style = MaterialTheme.typography.labelSmall,
                                )
                            }
                        }
                        res.checks.forEach { row ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Icon(
                                    imageVector = if (row.passed) Icons.Outlined.CheckCircle else Icons.Outlined.Info,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                    tint = if (row.passed) {
                                        MaterialTheme.colorScheme.onSurface
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                )
                                Text(
                                    text = stringResource(row.titleRes),
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.weight(1f),
                                )
                                Text(
                                    text = row.detail,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontFamily = FontFamily.Monospace,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }

                if (!res.allowSu && !res.umountEnabled) {
                    LiquidButton(
                        modifier = Modifier.fillMaxWidth(),
                        enabled = !busy,
                        onClick = {
                            busy = true
                            scope.launch {
                                val ok = withContext(Dispatchers.IO) {
                                    runCatching {
                                        val cur = Natives.getAppProfile(res.app.pkg, res.app.uid)
                                        if (cur.allowSu) {
                                            false
                                        } else {
                                            Natives.setAppProfile(
                                                cur.copy(
                                                    nonRootUseDefault = false,
                                                    umountModules = true,
                                                )
                                            )
                                        }
                                    }.getOrDefault(false)
                                }
                                busy = false
                                Toast.makeText(
                                    context,
                                    context.getString(
                                        if (ok) R.string.hydra_audit_fix_ok else R.string.hydra_audit_fix_fail
                                    ),
                                    Toast.LENGTH_SHORT,
                                ).show()
                                onStateChanged()
                            }
                        },
                    ) {
                        Text(
                            text = stringResource(R.string.hydra_audit_fix_btn),
                            style = MaterialTheme.typography.labelLarge,
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }

    if (showPicker) {
        val filtered = remember(apps, searchQuery) {
            val q = searchQuery.trim().lowercase()
            if (q.isEmpty()) apps
            else apps.filter { it.label.lowercase().contains(q) || it.pkg.lowercase().contains(q) }
        }
        AlertDialog(
            onDismissRequest = { showPicker = false },
            title = { Text(stringResource(R.string.hydra_audit_pick_title)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text(stringResource(R.string.hydra_audit_search_hint)) },
                        singleLine = true,
                        shape = RoundedCornerShape(6.dp),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 320.dp),
                    ) {
                        items(filtered, key = { it.pkg }) { item ->
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        selectedApp = item
                                        showPicker = false
                                    }
                                    .padding(vertical = 8.dp, horizontal = 4.dp),
                            ) {
                                Text(
                                    text = item.label,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = item.pkg,
                                    style = MaterialTheme.typography.bodySmall,
                                    fontFamily = FontFamily.Monospace,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showPicker = false }) {
                    Text(stringResource(android.R.string.cancel))
                }
            },
        )
    }
}
