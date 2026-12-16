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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.rifsxd.ksunext.BuildConfig
import com.rifsxd.ksunext.Natives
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

internal suspend fun applyStealthPresetJson(rawJson: String): Pair<Boolean, String> = withContext(Dispatchers.IO) {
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
        true to "已保存回滚快照并应用预设配置"
    }.getOrElse { e ->
        false to (e.message ?: "JSON 解析或应用失败")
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

private fun summarizePresetPreview(rawJson: String): Result<String> = runCatching {
    val obj = JSONObject(rawJson)
    val paths = obj.optJSONArray("paths")?.length() ?: 0
    val maps = obj.optJSONArray("maps")?.length() ?: 0
    val cmd = obj.optString("cmdline", "")
    buildString {
        appendLine("Schema: ${obj.optString("schema", "custom")}")
        appendLine("隐藏内核名: ${obj.optBoolean("unameHide")} | 路径隐藏: ${obj.optBoolean("pathHide")}")
        appendLine("隐藏挂载: ${obj.optBoolean("hideMounts")} | AVC 伪装: ${obj.optBoolean("avcSpoof")}")
        appendLine("属性联锁 (resetprop): ${obj.optBoolean("syncProps")} | 自动适配: ${obj.optBoolean("autoAdapt")}")
        appendLine("Cmdline 长度: ${cmd.length} 字节 | 路径规则: $paths | Map 规则: $maps")
    }.trim()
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
                text = "社区配置与脱敏诊断",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                text = "导入或订阅社区隐蔽 JSON（应用前可预览并自动留存回滚快照，导出自动剔除密钥与隐私）",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                LiquidButton(
                    onClick = {
                        scope.launch {
                            val json = exportSanitizedStealthJson()
                            copyToClipboard("hydrasu_preset", json, "已复制脱敏隐蔽配置 JSON")
                        }
                    }
                ) { Text("导出 JSON") }

                LiquidTonalButton(
                    onClick = {
                        val cb = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        val clip = cb.primaryClip?.getItemAt(0)?.text?.toString()?.trim().orEmpty()
                        if (clip.startsWith("{")) importInput = clip
                        showImportDialog = true
                    }
                ) { Text("导入 / 订阅") }

                LiquidTonalButton(
                    onClick = {
                        scope.launch {
                            val snap = loadStealthBackupSnapshot()
                            if (snap == null) {
                                Toast.makeText(context, "暂无历史回滚快照", Toast.LENGTH_SHORT).show()
                            } else {
                                val (ok, msg) = applyStealthPresetJson(snap)
                                Toast.makeText(context, if (ok) "已回滚到上次应用前的配置" else msg, Toast.LENGTH_LONG).show()
                                onStealthStateChanged()
                            }
                        }
                    }
                ) { Text("一键回滚") }
            }

            LiquidTonalButton(
                onClick = {
                    scope.launch {
                        val md = buildSanitizedDiagnosticsReport()
                        copyToClipboard("hydrasu_diag", md, "已复制脱敏 Markdown 体检单，可直接粘贴到 GitHub Issue")
                    }
                }
            ) {
                Icon(Icons.Outlined.BugReport, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("复制脱敏诊断报告")
            }
        }
    }

    if (showImportDialog) {
        AlertDialog(
            onDismissRequest = {
                showImportDialog = false
                previewJson = null
            },
            title = { Text("导入或订阅隐蔽预设") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = subscribeUrl,
                        onValueChange = { subscribeUrl = it },
                        label = { Text("社区 JSON 订阅地址 (https://...)") },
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
                                        summarizePresetPreview(text).onSuccess { sum ->
                                            previewJson = text
                                            previewSummary = sum
                                        }.onFailure {
                                            Toast.makeText(context, "远端内容不是有效 JSON", Toast.LENGTH_SHORT).show()
                                        }
                                    }.onFailure {
                                        Toast.makeText(context, "拉取失败: ${it.message}", Toast.LENGTH_SHORT).show()
                                    }
                                }
                            }
                        }
                    ) { Text(if (fetchingUrl) "拉取中…" else "从 URL 拉取并预览") }

                    OutlinedTextField(
                        value = importInput,
                        onValueChange = {
                            importInput = it
                            previewJson = null
                        },
                        label = { Text("或直接粘贴 JSON 配置") },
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
                            summarizePresetPreview(txt).onSuccess { sum ->
                                previewJson = txt
                                previewSummary = sum
                            }.onFailure {
                                Toast.makeText(context, "JSON 格式无效", Toast.LENGTH_SHORT).show()
                            }
                        }
                    ) { Text("校验预览") }
                } else {
                    TextButton(
                        onClick = {
                            scope.launch {
                                val (ok, msg) = applyStealthPresetJson(targetJson)
                                Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                                if (ok) {
                                    showImportDialog = false
                                    previewJson = null
                                    onStealthStateChanged()
                                }
                            }
                        }
                    ) { Text("确认应用") }
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showImportDialog = false
                        previewJson = null
                    }
                ) { Text("取消") }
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
                } ?: error("无法读取所选文件")
                storeKpmModule(tmpFile.absolutePath)
            }.getOrElse { false to (it.message ?: "导入异常") }
            runCatching { tmpFile.delete() }
            withContext(Dispatchers.Main) {
                Toast.makeText(
                    context,
                    if (result.first) "已校验并托管 KPM (Beta)" else "校验失败: ${result.second}",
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
                        text = "KPM 内核补丁模块 (Beta)",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = if (kpmStatus.runtimeSupported) {
                            "运行时已就绪 (${kpmStatus.runtimeVersion}) · Beta 实验功能"
                        } else {
                            "标准 GKI LKM 未内置 KPM 运行时（Beta：可预先校验并托管 .kpm 文件）"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Spacer(Modifier.width(8.dp))
                LiquidButton(
                    onClick = { kpmPicker.launch(arrayOf("*/*")) }
                ) { Text("导入 .kpm") }
            }

            SwitchItem(
                icon = Icons.Outlined.DeveloperBoard,
                title = "开机自动加载已托管 KPM (Beta)",
                summary = "默认关闭；安全模式下会自动跳过，仅在 KPM 运行时激活时生效",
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
                            if (ok) "KPM 自启开关已保存" else "保存失败",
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
                                                    Toast.makeText(context, msg.ifBlank { if (ok) "已加载" else "加载失败" }, Toast.LENGTH_LONG).show()
                                                }
                                            }
                                        }
                                    ) { Text("加载") }
                                    LiquidTonalButton(
                                        onClick = {
                                            controlTarget = mod.name
                                            controlArgs = ""
                                        }
                                    ) { Text("控制") }
                                    LiquidTonalButton(
                                        onClick = {
                                            scope.launch(Dispatchers.IO) {
                                                val ok = removeKpmModule(mod.fileName)
                                                withContext(Dispatchers.Main) {
                                                    Toast.makeText(context, if (ok) "已移除" else "移除失败", Toast.LENGTH_SHORT).show()
                                                    refreshKpm()
                                                }
                                            }
                                        }
                                    ) { Text("移除") }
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
            title = { Text("KPM 控制 ($activeCtl · Beta)") },
            text = {
                OutlinedTextField(
                    value = controlArgs,
                    onValueChange = { controlArgs = it },
                    label = { Text("输入控制指令参数") },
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
                                Toast.makeText(context, msg.ifBlank { if (ok) "指令已发送" else "执行失败" }, Toast.LENGTH_LONG).show()
                                controlTarget = null
                            }
                        }
                    }
                ) { Text("发送") }
            },
            dismissButton = {
                TextButton(onClick = { controlTarget = null }) { Text("关闭") }
            }
        )
    }
}
