package com.rifsxd.ksunext.ui.screen

import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountBalance
import androidx.compose.material.icons.outlined.Balance
import androidx.compose.material.icons.outlined.Restore
import androidx.compose.material.icons.outlined.SportsEsports
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.rifsxd.ksunext.Natives
import com.rifsxd.ksunext.R
import com.rifsxd.ksunext.ui.liquid.LiquidButton
import com.rifsxd.ksunext.ui.liquid.LiquidGlassCard
import com.rifsxd.ksunext.ui.liquid.LiquidTonalButton
import com.rifsxd.ksunext.ui.util.applySusfsStealth
import com.rifsxd.ksunext.ui.util.setSusfsAutoAdapt
import com.rifsxd.ksunext.ui.util.setSusfsAvcSpoof
import com.rifsxd.ksunext.ui.util.setSusfsHideMounts
import com.rifsxd.ksunext.ui.util.setSusfsSyncProps
import com.topjohnwu.superuser.Shell
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

private const val SCENARIO_DIR = "/data/adb/hydra"
private const val SCENARIO_ACTIVE_FILE = "$SCENARIO_DIR/active_scenario"
private const val SCENARIO_STEALTH_BACKUP_FILE = "$SCENARIO_DIR/scenario_stealth_backup.json"
private const val SCENARIO_PROFILE_BACKUP_FILE = "$SCENARIO_DIR/scenario_profile_backup.json"

private val BANKING_PACKAGES = setOf(
    "com.eg.android.AlipayGphone",
    "com.tencent.mm",
    "com.unionpay",
    "com.icbc",
    "com.chinamworld.main",
    "com.android.bankabc",
    "com.chinamworld.bocmbci",
    "cmb.pb",
    "com.yitong.mbank.psbc",
    "com.pingan.paces.ccms",
    "com.bankcomm.Bankcomm",
    "com.citiccard.mobilebank",
    "com.cebbank.mobile.cemb",
    "com.cib.cibmb",
    "com.spdbccc.app",
    "com.google.android.apps.walletnfcrel",
    "com.paypal.android.p2pmobile",
    "com.revolut.revolut",
    "com.wise.android",
    "com.chase.sig.android",
    "com.bankofamerica.cashpromobile",
    "com.squareup.cash",
)

private val GAMING_PREFIXES = listOf(
    "com.tencent.tmgp.",
    "com.tencent.ig",
    "com.pubg.",
    "com.miHoYo.",
    "com.HoYoverse.",
    "com.riotgames.",
    "com.activision.callofduty.",
    "com.garena.game.",
    "com.supercell.",
    "com.kurogame.",
    "com.hypergryph.",
    "com.netease.party",
    "com.netease.dwrg",
    "com.netease.l22",
)

private data class ScenarioTargetApp(
    val pkg: String,
    val uid: Int,
)

private data class HydraScenarioUiState(
    val activeScenario: String = "",
    val hasBackup: Boolean = false,
    val bankingCount: Int = 0,
    val gamingCount: Int = 0,
)

private fun detectScenarioTargets(context: Context, scenarioId: String): List<ScenarioTargetApp> {
    if (scenarioId == "daily") return emptyList()
    val pm = context.packageManager
    val apps = runCatching { pm.getInstalledApplications(0) }.getOrDefault(emptyList())
    return apps.mapNotNull { info ->
        val pkg = info.packageName ?: return@mapNotNull null
        val matched = when (scenarioId) {
            "banking" -> pkg in BANKING_PACKAGES
            "gaming" -> GAMING_PREFIXES.any { pkg.startsWith(it) }
            else -> false
        }
        if (matched) ScenarioTargetApp(pkg, info.uid) else null
    }.distinctBy { "${it.pkg}:${it.uid}" }
}

private fun writeRootFileText(path: String, text: String): Boolean {
    val b64 = android.util.Base64.encodeToString(text.toByteArray(Charsets.UTF_8), android.util.Base64.NO_WRAP)
    return Shell.cmd("mkdir -p $SCENARIO_DIR && printf '%s' '$b64' | base64 -d > '$path' && chmod 600 '$path'").exec().isSuccess
}

private fun readRootFileText(path: String): String? {
    val r = Shell.cmd("cat '$path' 2>/dev/null").exec()
    if (!r.isSuccess) return null
    return r.out.joinToString("\n").trim().ifBlank { null }
}

private fun loadScenarioUiState(context: Context): HydraScenarioUiState {
    val active = readRootFileText(SCENARIO_ACTIVE_FILE).orEmpty().trim()
    val hasBackup = Shell.cmd("[ -f '$SCENARIO_STEALTH_BACKUP_FILE' ] || [ -f '$SCENARIO_PROFILE_BACKUP_FILE' ]").exec().code == 0
    val bankingCount = detectScenarioTargets(context, "banking").size
    val gamingCount = detectScenarioTargets(context, "gaming").size
    return HydraScenarioUiState(
        activeScenario = active,
        hasBackup = hasBackup,
        bankingCount = bankingCount,
        gamingCount = gamingCount,
    )
}

private fun applyKernelAndSusfsFlags(
    unameHide: Boolean,
    pathHide: Boolean,
    hideMounts: Boolean,
    avcSpoof: Boolean,
    syncProps: Boolean,
    autoAdapt: Boolean,
) {
    Shell.cmd(
        "mkdir -p $SCENARIO_DIR && " +
            "printf '%s\\n' '${if (unameHide) "1" else "0"}' > $SCENARIO_DIR/uname_hide && " +
            "printf '%s\\n' '${if (pathHide) "1" else "0"}' > $SCENARIO_DIR/pathhide_enable"
    ).exec()
    if (runCatching { Natives.isHydraUnameSupported() }.getOrDefault(false)) {
        runCatching { Natives.syncHydraUname(if (unameHide) 1 else 0) }
    }
    if (runCatching { Natives.isHydraPathhideSupported() }.getOrDefault(false)) {
        runCatching { Natives.setHydraPathhideEnabled(pathHide) }
    }
    runCatching { setSusfsHideMounts(hideMounts) }
    runCatching { setSusfsAvcSpoof(avcSpoof) }
    runCatching { setSusfsSyncProps(syncProps) }
    runCatching { setSusfsAutoAdapt(autoAdapt) }
    runCatching { applySusfsStealth() }
}

internal suspend fun applyHydraScenario(context: Context, scenarioId: String): Pair<Boolean, Int> =
    withContext(Dispatchers.IO) {
        val hasStealthSnap = Shell.cmd("[ -f '$SCENARIO_STEALTH_BACKUP_FILE' ]").exec().code == 0
        if (!hasStealthSnap) {
            val snapJson = exportSanitizedStealthJson()
            writeRootFileText(SCENARIO_STEALTH_BACKUP_FILE, snapJson)
            saveStealthBackupSnapshot()
        }

        val targets = detectScenarioTargets(context, scenarioId)
        val existingBackupRaw = readRootFileText(SCENARIO_PROFILE_BACKUP_FILE)
        val backupMap = LinkedHashMap<String, JSONObject>()
        if (existingBackupRaw != null) {
            runCatching {
                val arr = JSONArray(existingBackupRaw)
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val key = "${obj.optString("pkg")}:${obj.optInt("uid")}"
                    backupMap[key] = obj
                }
            }
        }

        var appliedCount = 0
        for (target in targets) {
            runCatching {
                val base = Natives.getAppProfile(target.pkg, target.uid)
                // Never revoke or overwrite an already-granted root app.
                if (base.allowSu) return@runCatching
                val key = "${target.pkg}:${target.uid}"
                if (!backupMap.containsKey(key)) {
                    backupMap[key] = JSONObject().apply {
                        put("pkg", target.pkg)
                        put("uid", target.uid)
                        put("nonRootUseDefault", base.nonRootUseDefault)
                        put("umountModules", base.umountModules)
                    }
                }
                val cleanName = if (base.name.isNotBlank()) base.name else target.pkg
                val updated = base.copy(
                    name = cleanName,
                    currentUid = target.uid,
                    allowSu = false,
                    nonRootUseDefault = false,
                    umountModules = true,
                )
                if (Natives.setAppProfile(updated)) {
                    appliedCount++
                }
            }
        }

        if (backupMap.isNotEmpty()) {
            val arr = JSONArray()
            backupMap.values.forEach { arr.put(it) }
            writeRootFileText(SCENARIO_PROFILE_BACKUP_FILE, arr.toString())
        }

        when (scenarioId) {
            "banking" -> applyKernelAndSusfsFlags(
                unameHide = true,
                pathHide = true,
                hideMounts = true,
                avcSpoof = true,
                syncProps = true,
                autoAdapt = true,
            )
            "gaming" -> applyKernelAndSusfsFlags(
                unameHide = false,
                pathHide = true,
                hideMounts = true,
                avcSpoof = true,
                syncProps = true,
                autoAdapt = true,
            )
            else -> applyKernelAndSusfsFlags(
                unameHide = false,
                pathHide = false,
                hideMounts = true,
                avcSpoof = false,
                syncProps = false,
                autoAdapt = true,
            )
        }

        writeRootFileText(SCENARIO_ACTIVE_FILE, scenarioId)
        true to appliedCount
    }

internal suspend fun rollbackHydraScenario(): Pair<Boolean, Int> = withContext(Dispatchers.IO) {
    val stealthBackupRaw = readRootFileText(SCENARIO_STEALTH_BACKUP_FILE)
    if (stealthBackupRaw != null) {
        runCatching {
            val obj = JSONObject(stealthBackupRaw)
            applyKernelAndSusfsFlags(
                unameHide = obj.optBoolean("unameHide", false),
                pathHide = obj.optBoolean("pathHide", false),
                hideMounts = obj.optBoolean("hideMounts", false),
                avcSpoof = obj.optBoolean("avcSpoof", false),
                syncProps = obj.optBoolean("syncProps", false),
                autoAdapt = obj.optBoolean("autoAdapt", false),
            )
            val savedName = obj.optString("unameName", "").trim().replace("'", "")
            Shell.cmd("mkdir -p $SCENARIO_DIR && printf '%s\\n' '$savedName' > $SCENARIO_DIR/uname_name").exec()
        }
    }

    var restoredCount = 0
    val profileBackupRaw = readRootFileText(SCENARIO_PROFILE_BACKUP_FILE)
    if (profileBackupRaw != null) {
        runCatching {
            val arr = JSONArray(profileBackupRaw)
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val pkg = obj.optString("pkg")
                val uid = obj.optInt("uid", -1)
                if (pkg.isBlank() || uid < 0) continue
                runCatching {
                    val base = Natives.getAppProfile(pkg, uid)
                    if (base.allowSu) return@runCatching
                    val cleanName = if (base.name.isNotBlank()) base.name else pkg
                    val restored = base.copy(
                        name = cleanName,
                        currentUid = uid,
                        nonRootUseDefault = obj.optBoolean("nonRootUseDefault", true),
                        umountModules = obj.optBoolean("umountModules", true),
                    )
                    if (Natives.setAppProfile(restored)) {
                        restoredCount++
                    }
                }
            }
        }
    }

    Shell.cmd("rm -f '$SCENARIO_ACTIVE_FILE' '$SCENARIO_STEALTH_BACKUP_FILE' '$SCENARIO_PROFILE_BACKUP_FILE'").exec()
    true to restoredCount
}

@Composable
fun HydraScenarioStealthCard(
    refreshTick: Int,
    onStateChanged: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var uiState by remember { mutableStateOf(HydraScenarioUiState()) }
    var busy by remember { mutableStateOf(false) }

    LaunchedEffect(refreshTick) {
        uiState = withContext(Dispatchers.IO) { loadScenarioUiState(context) }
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
                    imageVector = Icons.Outlined.Tune,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurface,
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.hydra_scenario_title),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = stringResource(R.string.hydra_scenario_desc),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                val badgeText = when (uiState.activeScenario) {
                    "banking" -> stringResource(R.string.hydra_scenario_badge_banking)
                    "gaming" -> stringResource(R.string.hydra_scenario_badge_gaming)
                    "daily" -> stringResource(R.string.hydra_scenario_badge_daily)
                    else -> stringResource(R.string.hydra_scenario_badge_none)
                }
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                ) {
                    Text(
                        text = badgeText,
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    )
                }
            }

            ScenarioPresetRow(
                icon = Icons.Outlined.AccountBalance,
                title = stringResource(R.string.hydra_scenario_banking_title),
                desc = stringResource(R.string.hydra_scenario_banking_desc),
                countLabel = stringResource(R.string.hydra_scenario_detected_count, uiState.bankingCount),
                active = uiState.activeScenario == "banking",
                enabled = !busy,
                onApply = {
                    busy = true
                    scope.launch {
                        val (ok, count) = applyHydraScenario(context, "banking")
                        busy = false
                        val msg = if (ok) {
                            context.getString(R.string.hydra_scenario_applied_apps, count)
                        } else {
                            context.getString(R.string.hydra_scenario_apply_fail)
                        }
                        Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                        uiState = withContext(Dispatchers.IO) { loadScenarioUiState(context) }
                        onStateChanged()
                    }
                },
            )

            ScenarioPresetRow(
                icon = Icons.Outlined.SportsEsports,
                title = stringResource(R.string.hydra_scenario_gaming_title),
                desc = stringResource(R.string.hydra_scenario_gaming_desc),
                countLabel = stringResource(R.string.hydra_scenario_detected_count, uiState.gamingCount),
                active = uiState.activeScenario == "gaming",
                enabled = !busy,
                onApply = {
                    busy = true
                    scope.launch {
                        val (ok, count) = applyHydraScenario(context, "gaming")
                        busy = false
                        val msg = if (ok) {
                            context.getString(R.string.hydra_scenario_applied_apps, count)
                        } else {
                            context.getString(R.string.hydra_scenario_apply_fail)
                        }
                        Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                        uiState = withContext(Dispatchers.IO) { loadScenarioUiState(context) }
                        onStateChanged()
                    }
                },
            )

            ScenarioPresetRow(
                icon = Icons.Outlined.Balance,
                title = stringResource(R.string.hydra_scenario_daily_title),
                desc = stringResource(R.string.hydra_scenario_daily_desc),
                countLabel = null,
                active = uiState.activeScenario == "daily",
                enabled = !busy,
                onApply = {
                    busy = true
                    scope.launch {
                        val (ok, _) = applyHydraScenario(context, "daily")
                        busy = false
                        val msg = if (ok) {
                            context.getString(R.string.hydra_scenario_applied_daily)
                        } else {
                            context.getString(R.string.hydra_scenario_apply_fail)
                        }
                        Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                        uiState = withContext(Dispatchers.IO) { loadScenarioUiState(context) }
                        onStateChanged()
                    }
                },
            )

            if (uiState.hasBackup) {
                LiquidTonalButton(
                    onClick = {
                        busy = true
                        scope.launch {
                            val (_, restored) = rollbackHydraScenario()
                            busy = false
                            Toast.makeText(
                                context,
                                context.getString(R.string.hydra_scenario_rollback_ok, restored),
                                Toast.LENGTH_SHORT,
                            ).show()
                            uiState = withContext(Dispatchers.IO) { loadScenarioUiState(context) }
                            onStateChanged()
                        }
                    },
                    enabled = !busy,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Restore,
                        contentDescription = null,
                        modifier = Modifier
                            .padding(end = 8.dp)
                            .size(18.dp),
                    )
                    Text(stringResource(R.string.hydra_scenario_rollback_btn))
                }
            }
        }
    }
}

@Composable
private fun ScenarioPresetRow(
    icon: ImageVector,
    title: String,
    desc: String,
    countLabel: String?,
    active: Boolean,
    enabled: Boolean,
    onApply: () -> Unit,
) {
    val borderColor = if (active) {
        MaterialTheme.colorScheme.onSurface
    } else {
        MaterialTheme.colorScheme.outlineVariant
    }
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = if (active) 0.7f else 0.35f),
        border = BorderStroke(1.dp, borderColor),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.size(20.dp),
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = desc,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (countLabel != null) {
                    Text(
                        text = countLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            if (active) {
                LiquidTonalButton(
                    onClick = onApply,
                    enabled = enabled,
                ) {
                    Text(stringResource(R.string.hydra_scenario_reapply))
                }
            } else {
                LiquidButton(
                    onClick = onApply,
                    enabled = enabled,
                ) {
                    Text(stringResource(R.string.hydra_scenario_apply))
                }
            }
        }
    }
}
