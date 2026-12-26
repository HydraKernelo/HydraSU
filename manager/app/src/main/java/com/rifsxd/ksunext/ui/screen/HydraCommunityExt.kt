package com.rifsxd.ksunext.ui.screen

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.net.Uri
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.rifsxd.ksunext.BuildConfig
import com.rifsxd.ksunext.Natives
import com.rifsxd.ksunext.R
import com.rifsxd.ksunext.ui.component.SwitchItem
import com.rifsxd.ksunext.ui.liquid.LiquidButton
import com.rifsxd.ksunext.ui.liquid.LiquidGlassCard
import com.rifsxd.ksunext.ui.liquid.LiquidTonalButton
import com.rifsxd.ksunext.ui.util.*
import com.topjohnwu.superuser.Shell
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

private const val HYDRA_CFG_DIR = "/data/adb/hydra"
private const val BACKUP_PRESET_FILE = "$HYDRA_CFG_DIR/stealth_backup_last.json"

internal suspend fun exportSanitizedStealthJson(): String = withContext(Dispatchers.IO) {
    val susfs = runCatching { getHydraSusfsStatus() }.getOrDefault(HydraSusfsStatus())
    val unameHide = Shell.cmd("cat $HYDRA_CFG_DIR/uname_hide 2>/dev/null").exec().out.joinToString("").trim() == "1"
    val unameName = Shell.cmd("cat $HYDRA_CFG_DIR/uname_name 2>/dev/null").exec().out.joinToString("").trim()
    val pathHide = Shell.cmd("cat $HYDRA_CFG_DIR/pathhide_enable 2>/dev/null").exec().out.joinToString("").trim() == "1"

    JSONObject().apply {
        put("schema", "hydrasu-stealth-v1")
        put("versionCode", BuildConfig.VERSION_CODE)
        put("unameHide", unameHide)
        put("unameName", unameName)
        put("pathHide", pathHide)
        put("hideMounts", susfs.hideMounts)
        put("avcSpoof", susfs.avcSpoof)
        put("susfsLog", susfs.logEnabled)
        put("syncProps", susfs.syncProps)
        put("autoAdapt", susfs.autoAdapt)
        put("cmdline", susfs.cmdline)
        put("paths", JSONArray(susfs.paths))
        put("maps", JSONArray(susfs.maps))
    }.toString(2)
}

internal suspend fun saveStealthBackupSnapshot(): Boolean = withContext(Dispatchers.IO) {
    val json = exportSanitizedStealthJson()
    val b64 = android.util.Base64.encodeToString(json.toByteArray(Charsets.UTF_8), android.util.Base64.NO_WRAP)
    Shell.cmd("mkdir -p $HYDRA_CFG_DIR && printf '%s' '$b64' | base64 -d > $BACKUP_PRESET_FILE").exec().isSuccess
}

internal suspend fun loadStealthBackupSnapshot(): String? = withContext(Dispatchers.IO) {
    val r = Shell.cmd("cat $BACKUP_PRESET_FILE 2>/dev/null").exec()
    if (!r.isSuccess) return@withContext null
    val txt = r.out.joinToString("\n").trim()
    txt.ifBlank { null }
}

internal suspend fun applyStealthPresetJson(context: Context, rawJson: String): Pair<Boolean, String> = withContext(Dispatchers.IO) {
    runCatching {
        val obj = JSONObject(rawJson)
        saveStealthBackupSnapshot()

        val unameHide = obj.optBoolean("unameHide", false)
        val unameName = obj.optString("unameName", "").trim().replace("'", "")
        val pathHide = obj.optBoolean("pathHide", false)
        val hideMounts = obj.optBoolean("hideMounts", false)
        val avcSpoof = obj.optBoolean("avcSpoof", false)
        val susfsLog = obj.optBoolean("susfsLog", false)
        val syncProps = obj.optBoolean("syncProps", false)
        val autoAdapt = obj.optBoolean("autoAdapt", false)
        val cmdline = obj.optString("cmdline", "").trim()

        Shell.cmd(
            "mkdir -p $HYDRA_CFG_DIR && " +
                "printf '%s\\n' '${if (unameHide) "1" else "0"}' > $HYDRA_CFG_DIR/uname_hide && " +
                "printf '%s\\n' '$unameName' > $HYDRA_CFG_DIR/uname_name && " +
                "printf '%s\\n' '${if (pathHide) "1" else "0"}' > $HYDRA_CFG_DIR/pathhide_enable"
        ).exec()

        if (Natives.isHydraUnameSupported()) {
            Natives.syncHydraUname(if (unameHide) 1 else 0)
        }
        if (Natives.isHydraPathhideSupported()) {
            Natives.setHydraPathhideEnabled(pathHide)
        }

        setSusfsHideMounts(hideMounts)
        setSusfsAvcSpoof(avcSpoof)
        setSusfsLogEnabled(susfsLog)
        setSusfsSyncProps(syncProps)
        setSusfsAutoAdapt(autoAdapt)
        if (cmdline.isNotEmpty()) setSusfsCmdline(cmdline) else clearSusfsCmdline()

        val pArr = obj.optJSONArray("paths")
        if (pArr != null) {
            for (i in 0 until pArr.length()) {
                val entry = pArr.optString(i).trim()
                if (entry.isNotEmpty()) {
                    val loop = entry.startsWith("loop:")
                    val p = entry.removePrefix("loop:").trim()
                    if (p.isNotEmpty()) addSusfsPath(p, loop)
                }
            }
        }
        val mArr = obj.optJSONArray("maps")
        if (mArr != null) {
            for (i in 0 until mArr.length()) {
                val entry = mArr.optString(i).trim()
                if (entry.isNotEmpty()) addSusfsMap(entry)
            }
        }
        true to context.getString(R.string.hydra_comm_preset_applied)
    }.getOrElse { e ->
        false to (e.message ?: context.getString(R.string.hydra_comm_json_err))
    }
}

internal suspend fun buildSanitizedDiagnosticsReport(): String = withContext(Dispatchers.IO) {
    val susfs = runCatching { getHydraSusfsStatus() }.getOrDefault(HydraSusfsStatus())
    val kpm = runCatching { getHydraKpmStatus() }.getOrDefault(HydraKpmStatus())
    val hookMode = runCatching { Natives.getHookMode() }.getOrNull() ?: "unknown"
    val ksuVer = if (Natives.isManager) Natives.version else -1
    val enabledMods = Shell.cmd(
        "for d in /data/adb/modules/*/; do [ -d \"\$d\" ] || continue; b=\$(basename \"\$d\"); " +
            "[ -f \"\$d/disable\" ] && st=disabled || st=enabled; " +
            "printf '%s (%s)\\n' \"\$b\" \"\$st\"; done 2>/dev/null"
    ).exec().out.filter { it.isNotBlank() }

    buildString {
        appendLine("### HydraSU Sanitized Diagnostics")
        appendLine("- Manager: ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})")
        appendLine("- Device: ${Build.BRAND} ${Build.MODEL} (${Build.DEVICE})")
        appendLine("- Android: ${Build.VERSION.RELEASE} (SDK ${Build.VERSION.SDK_INT})")
        appendLine("- Kernel: ${runCatching { android.system.Os.uname().release }.getOrDefault("")}")
        appendLine("- KSU Core: $ksuVer | Hook: $hookMode | SafeMode: ${runCatching { Natives.isSafeMode }.getOrDefault(false)}")
        appendLine("- Hydra Kernel Uname: supported=${runCatching { Natives.isHydraUnameSupported() }.getOrDefault(false)}, active=${runCatching { Natives.isHydraUnameEnabled() }.getOrDefault(false)}")
        appendLine("- Hydra Pathhide: supported=${runCatching { Natives.isHydraPathhideSupported() }.getOrDefault(false)}, active=${runCatching { Natives.isHydraPathhideEnabled() }.getOrDefault(false)}")
        appendLine("- SUSFS: supported=${susfs.supported} (${susfs.version}), hideMounts=${susfs.hideMounts}, avcSpoof=${susfs.avcSpoof}, syncProps=${susfs.syncProps}, autoAdapt=${susfs.autoAdapt}")
        appendLine("- Rules: manualPaths=${susfs.paths.size}, manualMaps=${susfs.maps.size}, autoPaths=${susfs.autoPaths.size}, autoMaps=${susfs.autoMaps.size}")
        appendLine("- KPM (Beta): runtimeSupported=${kpm.runtimeSupported}, stagedCount=${kpm.staged.size}")
        appendLine("- Conflicts: ${if (susfs.conflicts.isEmpty()) "None" else susfs.conflicts.joinToString("; ")}")
        appendLine("- Modules (${enabledMods.size}): ${if (enabledMods.isEmpty()) "None" else enabledMods.joinToString(", ")}")
    }.trim()
}

private fun summarizePresetPreview(context: Context, rawJson: String): Result<String> = runCatching {
    val obj = JSONObject(rawJson)
    val paths = obj.optJSONArray("paths")?.length() ?: 0
    val maps = obj.optJSONArray("maps")?.length() ?: 0
    val cmd = obj.optString("cmdline", "")
    context.getString(
        R.string.hydra_comm_preview_summary,
        obj.optString("schema", "custom"),
        obj.optBoolean("unameHide").toString(),
        obj.optBoolean("pathHide").toString(),
        obj.optBoolean("hideMounts").toString(),
        obj.optBoolean("avcSpoof").toString(),
        obj.optBoolean("syncProps").toString(),
        obj.optBoolean("autoAdapt").toString(),
        cmd.length,
        paths,
        maps
    ).trim()
}

@Composable
internal fun HydraCommunityPresetsCard(
    onStealthStateChanged: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var showImportDialog by rememberSaveable { mutableStateOf(false) }
    var importInput by rememberSaveable { mutableStateOf("") }
    var subscribeUrl by rememberSaveable { mutableStateOf("") }
    var previewJson by rememberSaveable { mutableStateOf<String?>(null) }
    var previewSummary by rememberSaveable { mutableStateOf("") }
    var fetchingUrl by rememberSaveable { mutableStateOf(false) }

    fun copyToClipboard(label: String, text: String, toastMsg: String) {
        val cb = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cb.setPrimaryClip(ClipData.newPlainText(label, text))
        Toast.makeText(context, toastMsg, Toast.LENGTH_LONG).show()
    }

    LiquidGlassCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = stringResource(R.string.hydra_comm_title),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                text = stringResource(R.string.hydra_comm_summary),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                LiquidButton(
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
                    onClick = {
                        scope.launch {
                            val json = exportSanitizedStealthJson()
                            copyToClipboard("hydrasu_preset", json, context.getString(R.string.hydra_comm_exported_toast))
                        }
                    }
                ) {
                    Text(
                        text = stringResource(R.string.hydra_comm_export_btn),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                LiquidTonalButton(
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
                    onClick = {
                        val cb = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        val clip = cb.primaryClip?.getItemAt(0)?.text?.toString()?.trim().orEmpty()
                        if (clip.startsWith("{")) importInput = clip
                        showImportDialog = true
                    }
                ) {
                    Text(
                        text = stringResource(R.string.hydra_comm_import_btn),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                LiquidTonalButton(
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
                    onClick = {
                        scope.launch {
                            val snap = loadStealthBackupSnapshot()
                            if (snap == null) {
                                Toast.makeText(context, context.getString(R.string.hydra_comm_no_backup), Toast.LENGTH_SHORT).show()
                            } else {
                                val (ok, msg) = applyStealthPresetJson(context, snap)
                                Toast.makeText(
                                    context,
                                    if (ok) context.getString(R.string.hydra_comm_rolled_back) else msg,
                                    Toast.LENGTH_LONG
                                ).show()
                                onStealthStateChanged()
                            }
                        }
                    }
                ) {
                    Text(
                        text = stringResource(R.string.hydra_comm_rollback_btn),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            LiquidTonalButton(
                onClick = {
                    scope.launch {
                        val md = buildSanitizedDiagnosticsReport()
                        copyToClipboard("hydrasu_diag", md, context.getString(R.string.hydra_comm_diag_copied))
                    }
                }
            ) {
                Icon(Icons.Outlined.BugReport, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(stringResource(R.string.hydra_comm_diag_btn))
            }
        }
    }

    if (showImportDialog) {
        AlertDialog(
            onDismissRequest = {
                showImportDialog = false
                previewJson = null
            },
            title = { Text(stringResource(R.string.hydra_comm_dialog_title)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = subscribeUrl,
                        onValueChange = { subscribeUrl = it },
                        label = { Text(stringResource(R.string.hydra_comm_url_label)) },
                        singleLine = true,
                        shape = RoundedCornerShape(6.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    LiquidTonalButton(
                        enabled = !fetchingUrl && subscribeUrl.trim().startsWith("http"),
                        onClick = {
                            fetchingUrl = true
                            scope.launch(Dispatchers.IO) {
                                val fetched = runCatching {
                                    val conn = URL(subscribeUrl.trim()).openConnection() as HttpURLConnection
                                    conn.connectTimeout = 10_000
                                    conn.readTimeout = 10_000
                                    conn.inputStream.bufferedReader().use { it.readText() }
                                }
                                withContext(Dispatchers.Main) {
                                    fetchingUrl = false
                                    fetched.onSuccess { text ->
                                        importInput = text
                                        summarizePresetPreview(context, text).onSuccess { sum ->
                                            previewJson = text
                                            previewSummary = sum
                                        }.onFailure {
                                            Toast.makeText(context, context.getString(R.string.hydra_comm_invalid_remote_json), Toast.LENGTH_SHORT).show()
                                        }
                                    }.onFailure {
                                        Toast.makeText(
                                            context,
                                            context.getString(R.string.hydra_comm_fetch_err, it.message ?: ""),
                                            Toast.LENGTH_SHORT
                                        ).show()
                                    }
                                }
                            }
                        }
                    ) { Text(stringResource(if (fetchingUrl) R.string.hydra_comm_fetching else R.string.hydra_comm_fetch_btn)) }

                    OutlinedTextField(
                        value = importInput,
                        onValueChange = {
                            importInput = it
                            previewJson = null
                        },
                        label = { Text(stringResource(R.string.hydra_comm_paste_label)) },
                        minLines = 3,
                        maxLines = 6,
                        shape = RoundedCornerShape(6.dp),
                        modifier = Modifier.fillMaxWidth()
                    )

                    if (previewJson != null) {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = previewSummary,
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }
                }
            },
            confirmButton = {
                val targetJson = previewJson
                if (targetJson == null) {
                    TextButton(
                        onClick = {
                            val txt = importInput.trim()
                            summarizePresetPreview(context, txt).onSuccess { sum ->
                                previewJson = txt
                                previewSummary = sum
                            }.onFailure {
                                Toast.makeText(context, context.getString(R.string.hydra_comm_invalid_json), Toast.LENGTH_SHORT).show()
                            }
                        }
                    ) { Text(stringResource(R.string.hydra_comm_preview_btn)) }
                } else {
                    TextButton(
                        onClick = {
                            scope.launch {
                                val (ok, msg) = applyStealthPresetJson(context, targetJson)
                                Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                                if (ok) {
                                    showImportDialog = false
                                    previewJson = null
                                    onStealthStateChanged()
                                }
                            }
                        }
                    ) { Text(stringResource(R.string.hydra_comm_apply_btn)) }
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showImportDialog = false
                        previewJson = null
                    }
                ) { Text(stringResource(android.R.string.cancel)) }
            }
        )
    }
}

@Composable
internal fun HydraKpmBetaCard(
    stealthRefreshTick: Int,
    onStateChanged: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var kpmStatus by remember { mutableStateOf(HydraKpmStatus()) }
    var autoload by rememberSaveable { mutableStateOf(false) }
    var controlTarget by rememberSaveable { mutableStateOf<String?>(null) }
    var controlArgs by rememberSaveable { mutableStateOf("") }

    fun refreshKpm() {
        scope.launch {
            val st = runCatching { getHydraKpmStatus() }.getOrDefault(HydraKpmStatus())
            kpmStatus = st
            autoload = st.autoload
        }
    }

    LaunchedEffect(Unit, stealthRefreshTick) {
        refreshKpm()
    }

    val kpmPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch(Dispatchers.IO) {
            val tmpFile = File(context.cacheDir, "import_mod.kpm")
            val result = runCatching {
                context.contentResolver.openInputStream(uri)?.use { input ->
                    tmpFile.outputStream().use { output -> input.copyTo(output) }
                } ?: error(context.getString(R.string.hydra_kpm_read_err))
                storeKpmModule(tmpFile.absolutePath)
            }.getOrElse { false to (it.message ?: context.getString(R.string.hydra_kpm_import_err)) }
            runCatching { tmpFile.delete() }
            withContext(Dispatchers.Main) {
                Toast.makeText(
                    context,
                    if (result.first) {
                        context.getString(R.string.hydra_kpm_staged_ok)
                    } else {
                        context.getString(R.string.hydra_kpm_staged_fail, result.second)
                    },
                    Toast.LENGTH_LONG
                ).show()
                refreshKpm()
                onStateChanged()
            }
        }
    }

    LiquidGlassCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
    ) {
        Column(
            modifier = Modifier.padding(vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = stringResource(R.string.hydra_kpm_title),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = if (kpmStatus.runtimeSupported) {
                            stringResource(R.string.hydra_kpm_runtime_ready, kpmStatus.runtimeVersion)
                        } else {
                            stringResource(R.string.hydra_kpm_runtime_absent)
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Spacer(Modifier.width(8.dp))
                LiquidButton(
                    onClick = { kpmPicker.launch(arrayOf("*/*")) }
                ) { Text(stringResource(R.string.hydra_kpm_import_btn)) }
            }

            SwitchItem(
                icon = Icons.Outlined.DeveloperBoard,
                title = stringResource(R.string.hydra_kpm_autoload_title),
                summary = stringResource(R.string.hydra_kpm_autoload_summary),
                checked = autoload,
                modifier = Modifier.fillMaxWidth(),
                colors = ListItemDefaults.colors(containerColor = Color.Transparent)
            ) { checked ->
                scope.launch(Dispatchers.IO) {
                    val ok = setKpmAutoload(checked)
                    withContext(Dispatchers.Main) {
                        if (ok) autoload = checked
                        Toast.makeText(
                            context,
                            context.getString(
                                if (ok) R.string.hydra_kpm_autoload_saved else R.string.hydra_kpm_save_fail
                            ),
                            Toast.LENGTH_SHORT
                        ).show()
                        refreshKpm()
                    }
                }
            }

            if (kpmStatus.staged.isNotEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    kpmStatus.staged.forEach { mod ->
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = "${mod.name} ${mod.version.ifBlank { "" }}".trim(),
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                if (mod.author.isNotBlank() || mod.description.isNotBlank()) {
                                    Text(
                                        text = listOf(mod.author, mod.description).filter { it.isNotBlank() }.joinToString(" · "),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    LiquidTonalButton(
                                        onClick = {
                                            scope.launch(Dispatchers.IO) {
                                                val (ok, msg) = loadKpmModule("$HYDRA_CFG_DIR/kpm/${mod.fileName}")
                                                withContext(Dispatchers.Main) {
                                                    Toast.makeText(
                                                        context,
                                                        msg.ifBlank {
                                                            context.getString(if (ok) R.string.hydra_kpm_loaded else R.string.hydra_kpm_load_fail)
                                                        },
                                                        Toast.LENGTH_LONG
                                                    ).show()
                                                }
                                            }
                                        }
                                    ) { Text(stringResource(R.string.hydra_kpm_load_btn)) }
                                    LiquidTonalButton(
                                        onClick = {
                                            controlTarget = mod.name
                                            controlArgs = ""
                                        }
                                    ) { Text(stringResource(R.string.hydra_kpm_control_btn)) }
                                    LiquidTonalButton(
                                        onClick = {
                                            scope.launch(Dispatchers.IO) {
                                                val ok = removeKpmModule(mod.fileName)
                                                withContext(Dispatchers.Main) {
                                                    Toast.makeText(
                                                        context,
                                                        context.getString(if (ok) R.string.hydra_kpm_removed else R.string.hydra_kpm_remove_fail),
                                                        Toast.LENGTH_SHORT
                                                    ).show()
                                                    refreshKpm()
                                                }
                                            }
                                        }
                                    ) { Text(stringResource(R.string.hydra_kpm_remove_btn)) }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    val activeCtl = controlTarget
    if (activeCtl != null) {
        AlertDialog(
            onDismissRequest = { controlTarget = null },
            title = { Text(stringResource(R.string.hydra_kpm_ctl_title, activeCtl)) },
            text = {
                OutlinedTextField(
                    value = controlArgs,
                    onValueChange = { controlArgs = it },
                    label = { Text(stringResource(R.string.hydra_kpm_ctl_label)) },
                    singleLine = true,
                    shape = RoundedCornerShape(6.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val name = activeCtl
                        val arg = controlArgs.trim()
                        scope.launch(Dispatchers.IO) {
                            val (ok, msg) = controlKpmModule(name, arg)
                            withContext(Dispatchers.Main) {
                                Toast.makeText(
                                    context,
                                    msg.ifBlank {
                                        context.getString(if (ok) R.string.hydra_kpm_ctl_sent else R.string.hydra_kpm_ctl_fail)
                                    },
                                    Toast.LENGTH_LONG
                                ).show()
                                controlTarget = null
                            }
                        }
                    }
                ) { Text(stringResource(R.string.hydra_kpm_send_btn)) }
            },
            dismissButton = {
                TextButton(onClick = { controlTarget = null }) { Text(stringResource(R.string.hydra_kpm_close_btn)) }
            }
        )
    }
}
