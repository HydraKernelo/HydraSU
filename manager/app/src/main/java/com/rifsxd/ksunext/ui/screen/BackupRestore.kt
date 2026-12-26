package com.rifsxd.ksunext.ui.screen

import androidx.compose.ui.graphics.Color
import com.rifsxd.ksunext.ui.liquid.LiquidTopBarContainer

import android.app.Activity.RESULT_OK
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.dropUnlessResumed
import com.ramcosta.composedestinations.annotation.Destination
import com.ramcosta.composedestinations.annotation.RootGraph
import com.ramcosta.composedestinations.navigation.DestinationsNavigator
import com.ramcosta.composedestinations.navigation.EmptyDestinationsNavigator
import com.rifsxd.ksunext.Natives
import com.rifsxd.ksunext.R
import com.rifsxd.ksunext.ksuApp
import com.rifsxd.ksunext.ui.LocalNavBarEnabled
import com.rifsxd.ksunext.ui.LocalScrollState
import com.rifsxd.ksunext.ui.component.SwitchItem
import com.rifsxd.ksunext.ui.component.rememberLoadingDialog
import com.rifsxd.ksunext.ui.rememberScrollConnection
import com.rifsxd.ksunext.ui.util.LocalSnackbarHost
import com.rifsxd.ksunext.ui.util.reboot
import com.topjohnwu.superuser.Shell
import com.topjohnwu.superuser.ShellUtils
import com.topjohnwu.superuser.io.SuFile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.*

private const val BUSYBOX = "/data/adb/ksu/bin/busybox"
private const val HYDRA_CONFIG_BUNDLE_SCHEMA = "hydrasu-config-bundle-v1"

private fun sha256OfSuFile(path: String): String? {
    return runCatching {
        val digest = MessageDigest.getInstance("SHA-256")
        SuFile(path).newInputStream().use { input ->
            val buf = ByteArray(8192)
            while (true) {
                val n = input.read(buf)
                if (n <= 0) break
                digest.update(buf, 0, n)
            }
        }
        digest.digest().joinToString("") { "%02x".format(it) }
    }.getOrNull()
}

private fun backupHydraConfigToUri(uri: Uri, includeToken: Boolean): Pair<Boolean, Int> {
    val ts = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault()).format(Date())
    val stageDir = File(ksuApp.cacheDir, "hydra_cfg_exp_$ts")
    val tmpTar = File(ksuApp.cacheDir, "hydra_config_backup_$ts.tar.gz")
    return try {
        stageDir.deleteRecursively()
        val stageHydra = File(stageDir, "hydra").apply { mkdirs() }
        val stageTemplates = File(stageDir, "templates")

        val tokenSkip = if (includeToken) "" else "! -name 'token'"
        val copyCmd = """
            if [ -d /data/adb/hydra ]; then
              cd /data/adb/hydra && find . -type f \
                ! -name '*.img' ! -name '*.bin' ! -name '*.bak' \
                ! -name 'allow_uids' ! -path './.tmp*' \
                $tokenSkip | while IFS= read -r rel; do
                  [ -n "${'$'}rel" ] || continue
                  dst='${stageHydra.absolutePath}/'"${'$'}rel"
                  mkdir -p "$(dirname "${'$'}dst")"
                  cp -pf "${'$'}rel" "${'$'}dst" 2>/dev/null || true
                done
            fi
            if [ -d /data/adb/ksu/profile/templates ]; then
              mkdir -p '${stageTemplates.absolutePath}'
              cp -pf /data/adb/ksu/profile/templates/* '${stageTemplates.absolutePath}/' 2>/dev/null || true
            fi
        """.trimIndent()
        Shell.cmd(copyCmd).exec()

        val filesObj = JSONObject()
        var fileCount = 0
        stageDir.walkTopDown()
            .filter { it.isFile && it.name != "manifest.json" }
            .sortedBy { it.relativeTo(stageDir).invariantSeparatorsPath }
            .forEach { f ->
                val rel = f.relativeTo(stageDir).invariantSeparatorsPath
                val hash = sha256OfSuFile(f.absolutePath) ?: return@forEach
                filesObj.put(rel, hash)
                fileCount++
            }

        // Also cover any root-only subdirectories (e.g. 0700 files inside /data/adb/hydra)
        if (fileCount == 0) {
            val found = Shell.cmd("cd '${stageDir.absolutePath}' && find . -type f ! -name 'manifest.json'").exec()
            for (line in found.out) {
                val rel = line.trim().removePrefix("./")
                if (rel.isEmpty() || rel.contains("..")) continue
                val hash = sha256OfSuFile("${stageDir.absolutePath}/$rel") ?: continue
                filesObj.put(rel, hash)
                fileCount++
            }
        }

        if (fileCount == 0) {
            return false to 0
        }

        val manifest = JSONObject().apply {
            put("schema", HYDRA_CONFIG_BUNDLE_SCHEMA)
            put("timestamp", ts)
            put("includeToken", includeToken)
            put("files", filesObj)
        }
        File(stageDir, "manifest.json").writeText(manifest.toString(2), Charsets.UTF_8)

        val tarCmd = "$BUSYBOX tar -czpf '${tmpTar.absolutePath}' -C '${stageDir.absolutePath}' ."
        if (!ShellUtils.fastCmdResult(tarCmd)) {
            return false to 0
        }

        SuFile(tmpTar.absolutePath).newInputStream().use { input ->
            ksuApp.contentResolver.openOutputStream(uri)?.use { out ->
                input.copyTo(out)
            } ?: return false to 0
        }
        true to fileCount
    } catch (_: Exception) {
        false to 0
    } finally {
        Shell.cmd("rm -rf '${stageDir.absolutePath}' '${tmpTar.absolutePath}'").exec()
        stageDir.deleteRecursively()
        tmpTar.delete()
    }
}

private fun restoreHydraConfigFromUri(uri: Uri): Pair<Boolean, Int> {
    val ts = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault()).format(Date())
    val tmpTar = File(ksuApp.cacheDir, "hydra_cfg_imp_$ts.tar.gz")
    val stageDir = File(ksuApp.cacheDir, "hydra_cfg_imp_$ts")
    return try {
        ksuApp.contentResolver.openInputStream(uri)?.use { input ->
            SuFile(tmpTar.absolutePath).newOutputStream().use { out ->
                input.copyTo(out)
            }
        } ?: return false to 0

        val listRes = Shell.cmd("$BUSYBOX tar -tzf '${tmpTar.absolutePath}' 2>/dev/null").exec()
        if (!listRes.isSuccess || listRes.out.isEmpty()) {
            return false to 0
        }
        for (entry in listRes.out) {
            val clean = entry.trim()
            if (clean.startsWith("/") || clean.contains("..") || clean.contains("'")) {
                return false to 0
            }
        }

        stageDir.deleteRecursively()
        stageDir.mkdirs()
        if (!ShellUtils.fastCmdResult("$BUSYBOX tar -xzpf '${tmpTar.absolutePath}' -C '${stageDir.absolutePath}'")) {
            return false to 0
        }

        val manifestFile = File(stageDir, "manifest.json")
        val manifestText = runCatching {
            SuFile(manifestFile.absolutePath).newInputStream().use { it.readBytes().toString(Charsets.UTF_8) }
        }.getOrNull() ?: return false to 0
        val manifest = JSONObject(manifestText)
        if (manifest.optString("schema") != HYDRA_CONFIG_BUNDLE_SCHEMA) {
            return false to 0
        }
        val filesObj = manifest.optJSONObject("files") ?: return false to 0
        val keys = filesObj.keys()
        val verifiedEntries = mutableListOf<String>()
        while (keys.hasNext()) {
            val rel = keys.next()
            if (rel.startsWith("/") || rel.contains("..") || rel.contains("'")) {
                return false to 0
            }
            val expectedHash = filesObj.optString(rel).lowercase(Locale.US)
            val targetPath = "${stageDir.absolutePath}/$rel"
            if (!SuFile(targetPath).isFile) {
                return false to 0
            }
            val actualHash = sha256OfSuFile(targetPath)?.lowercase(Locale.US) ?: return false to 0
            if (actualHash != expectedHash) {
                return false to 0
            }
            verifiedEntries.add(rel)
        }

        var restoredCount = 0
        for (rel in verifiedEntries) {
            val src = File(stageDir, rel).absolutePath
            val dst = when {
                rel.startsWith("hydra/") -> "/data/adb/hydra/" + rel.removePrefix("hydra/")
                rel.startsWith("templates/") -> "/data/adb/ksu/profile/templates/" + rel.removePrefix("templates/")
                else -> continue
            }
            val cmd = "mkdir -p \"$(dirname '$dst')\" && cp -pf '$src' '$dst'"
            if (Shell.cmd(cmd).exec().isSuccess) {
                if (dst == "/data/adb/hydra/token") {
                    Shell.cmd("chmod 600 '$dst'").exec()
                }
                restoredCount++
            }
        }

        // Live-reload kernel stealth and SUSFS rules after restoring config.
        val unameHide = Shell.cmd("cat /data/adb/hydra/uname_hide 2>/dev/null").exec().out.joinToString("").trim() == "1"
        val pathHide = Shell.cmd("cat /data/adb/hydra/pathhide_enable 2>/dev/null").exec().out.joinToString("").trim() == "1"
        if (runCatching { Natives.isHydraUnameSupported() }.getOrDefault(false)) {
            runCatching { Natives.syncHydraUname(if (unameHide) 1 else 0) }
        }
        if (runCatching { Natives.isHydraPathhideSupported() }.getOrDefault(false)) {
            runCatching { Natives.setHydraPathhideEnabled(pathHide) }
        }
        Shell.cmd("/data/adb/ksu/bin/ksud susfs apply 2>/dev/null || true").exec()

        (restoredCount > 0) to restoredCount
    } catch (_: Exception) {
        false to 0
    } finally {
        Shell.cmd("rm -rf '${stageDir.absolutePath}' '${tmpTar.absolutePath}'").exec()
        stageDir.deleteRecursively()
        tmpTar.delete()
    }
}

/**
 * Backs up /data/adb/modules as a tar into [destUri].
 * Tar is written to cacheDir, streamed to the user-chosen URI, then deleted.
 */
private suspend fun backupModulesToUri(uri: Uri): Boolean = withContext(Dispatchers.IO) {
    val modulesDir = SuFile("/data/adb/modules")
    if (modulesDir.listFiles()?.isEmpty() != false) return@withContext false

    val timestamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault()).format(Date())
    val tmpPath   = "${ksuApp.cacheDir}/modules_backup_$timestamp.tar"

    val tarCmd = "$BUSYBOX tar -cpf '$tmpPath' -C /data/adb/modules \$(ls /data/adb/modules)"
    if (!ShellUtils.fastCmdResult(tarCmd)) return@withContext false

    return@withContext try {
        SuFile(tmpPath).newInputStream().use { input ->
            ksuApp.contentResolver.openOutputStream(uri)?.use { out ->
                input.copyTo(out)
            }
        }
        true
    } catch (e: Exception) {
        e.printStackTrace()
        false
    } finally {
        SuFile(tmpPath).delete()
    }
}

/**
 * Backs up /data/adb/ksu/.allowlist as a tar into [destUri].
 * Tar is written to cacheDir, streamed to the user-chosen URI, then deleted.
 */
private suspend fun backupAllowlistToUri(uri: Uri): Boolean = withContext(Dispatchers.IO) {
    if (!SuFile("/data/adb/ksu/.allowlist").exists()) return@withContext false

    val timestamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault()).format(Date())
    val tmpPath   = "${ksuApp.cacheDir}/allowlist_backup_$timestamp.tar"

    val tarCmd = "$BUSYBOX tar -cpf '$tmpPath' -C /data/adb/ksu .allowlist"
    if (!ShellUtils.fastCmdResult(tarCmd)) return@withContext false

    return@withContext try {
        SuFile(tmpPath).newInputStream().use { input ->
            ksuApp.contentResolver.openOutputStream(uri)?.use { out ->
                input.copyTo(out)
            }
        }
        true
    } catch (e: Exception) {
        e.printStackTrace()
        false
    } finally {
        SuFile(tmpPath).delete()
    }
}

/**
 * Restores modules from a tar at [srcUri].
 * URI is streamed into cacheDir, extracted, then the tmp file is deleted.
 */
private suspend fun restoreModulesFromUri(uri: Uri): Boolean = withContext(Dispatchers.IO) {
    val timestamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault()).format(Date())
    val tmpPath   = "${ksuApp.cacheDir}/modules_restore_$timestamp.tar"

    try {
        ksuApp.contentResolver.openInputStream(uri)?.use { input ->
            SuFile(tmpPath).newOutputStream().use { out ->
                input.copyTo(out)
            }
        }
    } catch (e: Exception) {
        e.printStackTrace()
        return@withContext false
    }

    val extractCmd = "mkdir -p '/data/adb/modules_update' && $BUSYBOX tar -xpf '$tmpPath' -C /data/adb/modules_update"
    val result = ShellUtils.fastCmdResult(extractCmd)

    SuFile(tmpPath).delete()
    return@withContext result
}

/**
 * Restores allowlist from a tar at [srcUri].
 * URI is streamed into cacheDir, extracted, then the tmp file is deleted.
 */
private suspend fun restoreAllowlistFromUri(uri: Uri): Boolean = withContext(Dispatchers.IO) {
    val timestamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault()).format(Date())
    val tmpPath   = "${ksuApp.cacheDir}/allowlist_restore_$timestamp.tar"

    try {
        ksuApp.contentResolver.openInputStream(uri)?.use { input ->
            SuFile(tmpPath).newOutputStream().use { out ->
                input.copyTo(out)
            }
        }
    } catch (e: Exception) {
        e.printStackTrace()
        return@withContext false
    }

    val extractCmd = "$BUSYBOX tar -xpf '$tmpPath' -C /data/adb/ksu"
    val result = ShellUtils.fastCmdResult(extractCmd)

    SuFile(tmpPath).delete()
    return@withContext result
}

// ─────────────────────────────────────────────────────────────────────────────

@OptIn(ExperimentalMaterial3Api::class)
@Destination<RootGraph>
@Composable
fun BackupRestoreScreen(navigator: DestinationsNavigator) {
    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior(rememberTopAppBarState())
    val snackBarHost = LocalSnackbarHost.current

    val scrollState = LocalScrollState.current
    val navBarEnabled = LocalNavBarEnabled.current
    val isNavBarHidden = (scrollState?.isScrollingDown?.value ?: false) || (navBarEnabled?.value == false)
    val navBarPadding = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding() + if (isNavBarHidden) 0.dp else 112.dp

    Scaffold(
        containerColor = Color.Transparent,
        topBar = {
            LiquidTopBarContainer {

            TopBar(
                onBack = dropUnlessResumed { navigator.popBackStack() },
                scrollBehavior = scrollBehavior
            )
            }
        },
        snackbarHost = {
            SnackbarHost(
                hostState = snackBarHost,
                modifier = Modifier.padding(
                    bottom = navBarPadding
                )
            )
        },
        contentWindowInsets = WindowInsets.safeDrawing.only(
            WindowInsetsSides.Top + WindowInsetsSides.Horizontal
        )
    ) { paddingValues ->
        val loadingDialog = rememberLoadingDialog()
        val context: Context = LocalContext.current
        val scope         = rememberCoroutineScope()
        val prefs = context.getSharedPreferences("settings", Context.MODE_PRIVATE)
        val softRebootAfterModuleFlash = prefs.getBoolean("soft_reboot_after_module_flash", false)
        
        // Track which backup/restore type was last requested so the single
        // launcher knows what to do when the file-picker returns.
        val lastBackupType  = rememberSaveable { mutableStateOf("module") }
        val lastRestoreType = rememberSaveable { mutableStateOf("module") }
        val lastBackupName  = rememberSaveable { mutableStateOf("") }
        var includeToken by rememberSaveable { mutableStateOf(false) }

        val backupSuccess   = stringResource(R.string.backup_success)
        val backupFailed    = stringResource(R.string.backup_failed)
        val restoreSuccess  = stringResource(R.string.restore_success)
        val restoreFailed   = stringResource(R.string.restore_failed)
        val reboot          = stringResource(R.string.reboot)

        // ── CREATE DOCUMENT launcher (backup) ────────────────────────────────
        val createBackupLauncher = rememberLauncherForActivityResult(
            contract = ActivityResultContracts.StartActivityForResult()
        ) { result ->
            if (result.resultCode != RESULT_OK) return@rememberLauncherForActivityResult
            val uri = result.data?.data ?: return@rememberLauncherForActivityResult
            scope.launch {
                val (ok, count) = loadingDialog.withLoading {
                    when (lastBackupType.value) {
                        "hydra_config" -> withContext(Dispatchers.IO) {
                            backupHydraConfigToUri(uri, includeToken)
                        }
                        "allowlist" -> backupAllowlistToUri(uri) to 0
                        else -> backupModulesToUri(uri) to 0
                    }
                }
                val msg = if (lastBackupType.value == "hydra_config") {
                    if (ok) context.getString(R.string.hydra_backup_export_ok, count)
                    else context.getString(R.string.hydra_backup_export_fail)
                } else {
                    if (ok) backupSuccess else backupFailed
                }
                snackBarHost.showSnackbar(
                    message = msg,
                    duration = SnackbarDuration.Short
                )
            }
        }

        // ── GET CONTENT launcher (restore) ───────────────────────────────────
        val openRestoreLauncher = rememberLauncherForActivityResult(
            contract = ActivityResultContracts.StartActivityForResult()
        ) { result ->
            if (result.resultCode != RESULT_OK) return@rememberLauncherForActivityResult
            val uri = result.data?.data ?: return@rememberLauncherForActivityResult
            scope.launch {
                val (ok, count) = loadingDialog.withLoading {
                    when (lastRestoreType.value) {
                        "hydra_config" -> withContext(Dispatchers.IO) {
                            restoreHydraConfigFromUri(uri)
                        }
                        "allowlist" -> restoreAllowlistFromUri(uri) to 0
                        else -> restoreModulesFromUri(uri) to 0
                    }
                }
                if (ok && lastRestoreType.value == "module") {
                    val snackRes = snackBarHost.showSnackbar(
                        message = restoreSuccess,
                        actionLabel = reboot,
                        duration = SnackbarDuration.Long
                    )
                    if (snackRes == SnackbarResult.ActionPerformed) {
                        withContext(Dispatchers.IO) {
                            reboot(if (softRebootAfterModuleFlash) "soft-reboot" else "")
                        }
                    }
                } else {
                    val msg = if (lastRestoreType.value == "hydra_config") {
                        if (ok) context.getString(R.string.hydra_backup_restore_ok, count)
                        else context.getString(R.string.hydra_backup_restore_fail)
                    } else {
                        if (ok) restoreSuccess else restoreFailed
                    }
                    snackBarHost.showSnackbar(
                        message = msg,
                        duration = SnackbarDuration.Short
                    )
                }
            }
        }

        // ── Content ───────────────────────────────────────────────────────────
        Column(
            modifier = Modifier
                .padding(paddingValues)
                .let { modifier ->
                    val bottomBarScrollState = LocalScrollState.current
                    val bottomBarScrollConnection = bottomBarScrollState?.let {
                        rememberScrollConnection(
                            isScrollingDown = it.isScrollingDown,
                            scrollOffset = it.scrollOffset,
                            previousScrollOffset = it.previousScrollOffset,
                            threshold = 30f
                        )
                    }
                    if (bottomBarScrollConnection != null) {
                        modifier
                            .nestedScroll(bottomBarScrollConnection)
                            .nestedScroll(scrollBehavior.nestedScrollConnection)
                    } else {
                        modifier.nestedScroll(scrollBehavior.nestedScrollConnection)
                    }
                }
                .verticalScroll(rememberScrollState())
        ) {
            // ── HydraSU complete config backup / restore ──────────────────────
            SwitchItem(
                icon = Icons.Outlined.Key,
                title = stringResource(R.string.hydra_backup_include_token_title),
                summary = stringResource(R.string.hydra_backup_include_token_desc),
                checked = includeToken,
                colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                onCheckedChange = { includeToken = it }
            )

            val hydraCfgExport = stringResource(R.string.hydra_backup_export_title)
            ListItem(
                leadingContent = { Icon(Icons.Filled.Backup, hydraCfgExport) },
                headlineContent = {
                    Text(
                        text = hydraCfgExport,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                },
                supportingContent = {
                    Text(
                        text = stringResource(R.string.hydra_backup_export_desc),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                },
                modifier = Modifier.clickable {
                    val ts = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault()).format(Date())
                    val suggested = "hydra_config_backup_$ts.tar.gz"
                    lastBackupName.value = suggested
                    lastBackupType.value = "hydra_config"
                    createBackupLauncher.launch(
                        Intent(Intent.ACTION_CREATE_DOCUMENT).apply {
                            addCategory(Intent.CATEGORY_OPENABLE)
                            type = "application/gzip"
                            putExtra(Intent.EXTRA_TITLE, suggested)
                        }
                    )
                }
            )

            val hydraCfgRestore = stringResource(R.string.hydra_backup_restore_title)
            ListItem(
                leadingContent = { Icon(Icons.Filled.Restore, hydraCfgRestore) },
                headlineContent = {
                    Text(
                        text = hydraCfgRestore,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                },
                supportingContent = {
                    Text(
                        text = stringResource(R.string.hydra_backup_restore_desc),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                },
                modifier = Modifier.clickable {
                    lastRestoreType.value = "hydra_config"
                    openRestoreLauncher.launch(
                        Intent(Intent.ACTION_GET_CONTENT).apply {
                            addCategory(Intent.CATEGORY_OPENABLE)
                            type = "*/*"
                        }
                    )
                }
            )

            HorizontalDivider(thickness = Dp.Hairline)

            // ── Module backup ─────────────────────────────────────────────────
            val moduleBackup = stringResource(R.string.module_backup)
            ListItem(
                leadingContent = { Icon(Icons.Filled.Backup, moduleBackup) },
                headlineContent = {
                    Text(
                        text = moduleBackup,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                },
                modifier = Modifier.clickable {
                    val ts        = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault()).format(Date())
                    val suggested = "modules_backup_$ts.tar"
                    lastBackupName.value  = suggested
                    lastBackupType.value  = "module"
                    createBackupLauncher.launch(
                        Intent(Intent.ACTION_CREATE_DOCUMENT).apply {
                            addCategory(Intent.CATEGORY_OPENABLE)
                            type = "application/x-tar"
                            putExtra(Intent.EXTRA_TITLE, suggested)
                        }
                    )
                }
            )

            // ── Module restore ────────────────────────────────────────────────
            val moduleRestore = stringResource(R.string.module_restore)
            ListItem(
                leadingContent = {
                    Icon(
                        Icons.Filled.Restore,
                        moduleRestore,
                        tint = MaterialTheme.colorScheme.onSurface
                    )
                },
                headlineContent = {
                    Text(
                        text = moduleRestore,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                },
                modifier = Modifier.clickable {
                    lastRestoreType.value = "module"
                    openRestoreLauncher.launch(
                        Intent(Intent.ACTION_GET_CONTENT).apply {
                            addCategory(Intent.CATEGORY_OPENABLE)
                            type = "application/x-tar"
                        }
                    )
                }
            )

            HorizontalDivider(thickness = Dp.Hairline)

            // ── Allowlist backup ──────────────────────────────────────────────
            val allowlistBackup = stringResource(R.string.allowlist_backup)
            ListItem(
                leadingContent = { Icon(Icons.Filled.Backup, allowlistBackup) },
                headlineContent = {
                    Text(
                        text = allowlistBackup,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                },
                modifier = Modifier.clickable {
                    val ts        = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault()).format(Date())
                    val suggested = "allowlist_backup_$ts.tar"
                    lastBackupName.value  = suggested
                    lastBackupType.value  = "allowlist"
                    createBackupLauncher.launch(
                        Intent(Intent.ACTION_CREATE_DOCUMENT).apply {
                            addCategory(Intent.CATEGORY_OPENABLE)
                            type = "application/x-tar"
                            putExtra(Intent.EXTRA_TITLE, suggested)
                        }
                    )
                }
            )

            // ── Allowlist restore ─────────────────────────────────────────────
            val allowlistRestore = stringResource(R.string.allowlist_restore)
            ListItem(
                leadingContent = { Icon(Icons.Filled.Restore, allowlistRestore) },
                headlineContent = {
                    Text(
                        text = allowlistRestore,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                },
                modifier = Modifier.clickable {
                    lastRestoreType.value = "allowlist"
                    openRestoreLauncher.launch(
                        Intent(Intent.ACTION_GET_CONTENT).apply {
                            addCategory(Intent.CATEGORY_OPENABLE)
                            type = "application/x-tar"
                        }
                    )
                }
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TopBar(
    onBack: () -> Unit = {},
    scrollBehavior: TopAppBarScrollBehavior? = null
) {
    TopAppBar(
        colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent, scrolledContainerColor = Color.Transparent),
        title = {
            Text(
                text = stringResource(R.string.backup_restore),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Black
            )
        },
        navigationIcon = {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null)
            }
        },
        windowInsets = WindowInsets.safeDrawing.only(
            WindowInsetsSides.Top + WindowInsetsSides.Horizontal
        ),
        scrollBehavior = scrollBehavior
    )
}

@Preview
@Composable
private fun BackupPreview() {
    BackupRestoreScreen(EmptyDestinationsNavigator)
}