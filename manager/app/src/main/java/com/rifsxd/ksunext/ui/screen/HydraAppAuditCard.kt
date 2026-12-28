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
import androidx.compose.material.icons.outlined.FactCheck
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Search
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

private suspend fun runAppStealthAudit(app: AuditAppItem): AppAuditResult {
    val profile = runCatching { Natives.getAppProfile(app.pkg, app.uid) }.getOrNull()
    val allowSu = profile?.allowSu == true
    val umountEnabled = runCatching {
        Natives.uidShouldUmount(app.uid) || profile?.umountModules == true
    }.getOrDefault(false)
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
            passed = unameOn && pathhideOn,
            detail = "uname=${if (unameOn) "on" else "off"} · pathhide=${if (pathhideOn) "on" else "off"}",
        ),
        AuditCheckRow(
            titleRes = R.string.hydra_audit_chk_susfs,
            passed = susfs.supported && susfs.hideMounts && susfs.syncProps,
            detail = "lkm=${if (susfs.supported) "on" else "off"} · mnts=${if (susfs.hideMounts) "on" else "off"} · props=${if (susfs.syncProps) "on" else "off"}",
        ),
        AuditCheckRow(
            titleRes = R.string.hydra_audit_chk_selinux,
            passed = selinux == "Enforcing",
            detail = selinux,
        ),
        AuditCheckRow(
            titleRes = R.string.hydra_audit_chk_tmp,
            passed = tmpTraces.isEmpty(),
            detail = if (tmpTraces.isEmpty()) "clean" else "${tmpTraces.size} items",
        ),
    )
    return AppAuditResult(
        app = app,
        allowSu = allowSu,
        umountEnabled = umountEnabled,
        checks = checks,
    )
}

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

            LiquidTonalButton(
                modifier = Modifier.fillMaxWidth(),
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
                Spacer(Modifier.width(8.dp))
                Text(
                    text = selectedApp?.let { "${it.label} (${it.pkg})" }
                        ?: stringResource(R.string.hydra_audit_pick_btn),
                    style = MaterialTheme.typography.labelLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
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
                        val passedCount = res.checks.count { it.passed }
                        Text(
                            text = stringResource(R.string.hydra_audit_score, passedCount, res.checks.size),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                        )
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
