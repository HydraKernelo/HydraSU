package com.rifsxd.ksunext.ui.util

import android.app.Activity
import android.content.Intent
import android.content.ContentResolver
import android.content.Context
import android.database.Cursor
import android.net.Uri
import android.os.Environment
import android.os.Parcelable
import android.os.SystemClock
import android.provider.OpenableColumns
import android.system.Os
import android.util.Log
import com.rifsxd.ksunext.BuildConfig
import com.rifsxd.ksunext.Natives
import com.rifsxd.ksunext.R
import com.rifsxd.ksunext.ksuApp
import com.topjohnwu.superuser.CallbackList
import com.topjohnwu.superuser.Shell
import com.topjohnwu.superuser.ShellUtils
import com.topjohnwu.superuser.io.SuFile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.parcelize.Parcelize
import org.json.JSONArray
import java.io.File
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.*
import java.util.zip.ZipFile

/**
 * @author weishu
 * @date 2023/1/1.
 */
private const val TAG = "KsuCli"
private const val BUSYBOX = "/data/adb/ksu/bin/busybox"

private fun getKsuDaemonPath(): String {
    return ksuApp.applicationInfo.nativeLibraryDir + File.separator + "libksud.so"
}

// Single-quote a value for safe interpolation
private fun String.shellQuote(): String = "'" + replace("'", "'\\''") + "'"

data class FlashResult(val code: Int, val err: String, val showReboot: Boolean) {
    constructor(result: Shell.Result, showReboot: Boolean) : this(result.code, result.err.joinToString("\n"), showReboot)
    constructor(result: Shell.Result) : this(result, result.isSuccess)
}

inline fun <T> withNewRootShell(
    globalMnt: Boolean = false,
    block: Shell.() -> T
): T {
    return createRootShell(globalMnt).use(block)
}

fun Uri.getFileName(context: Context): String? {
    var fileName: String? = null
    val contentResolver: ContentResolver = context.contentResolver
    val cursor: Cursor? = contentResolver.query(this, null, null, null, null)
    cursor?.use {
        if (it.moveToFirst()) {
            fileName = it.getString(it.getColumnIndexOrThrow(OpenableColumns.DISPLAY_NAME))
        }
    }
    return fileName
}

fun createRootShellBuilder(globalMnt: Boolean = false): Shell.Builder {
    return Shell.Builder.create().run {
        val cmd = buildString {
            append("${getKsuDaemonPath()} debug su")
            if (globalMnt) append(" -g")
            append(" || ")
            append("su")
            if (globalMnt) append(" --mount-master")
            append(" || ")
            append("sh")
        }
        setCommands("sh", "-c", cmd)
    }
}

fun createRootShell(globalMnt: Boolean = false): Shell {
    return runCatching {
        createRootShellBuilder(globalMnt).build()
    }.getOrElse { e ->
        Log.w(TAG, "su failed: ", e)
        Shell.Builder.create().apply {
            if (globalMnt) setFlags(Shell.FLAG_MOUNT_MASTER)
        }.build()
    }
}

fun execKsud(args: String, newShell: Boolean = false, globalMnt: Boolean = false): Boolean {
    return if (newShell) {
        withNewRootShell(globalMnt = globalMnt) {
            ShellUtils.fastCmdResult(this, "${getKsuDaemonPath()} $args")
        }
    } else {
        ShellUtils.fastCmdResult("${getKsuDaemonPath()} $args")
    }
}

suspend fun getFeatureStatus(feature: String): String = withContext(Dispatchers.IO) {
    runCatching {
        withNewRootShell(globalMnt = true) {
            newJob()
                .add("${getKsuDaemonPath()} feature check $feature")
                .to(ArrayList<String>(), null)
                .exec()
                .out
                .firstOrNull()
                ?.trim()
                .orEmpty()
        }
    }.getOrDefault("")
}

suspend fun getFeaturePersistValue(feature: String): Long? = readFeatureValue("--config $feature")

// Current value in kernel
suspend fun getFeatureValue(feature: String): Long? = readFeatureValue(feature)

private suspend fun readFeatureValue(args: String): Long? = withContext(Dispatchers.IO) {
    runCatching {
        withNewRootShell(globalMnt = true) {
            val out = newJob()
                .add("${getKsuDaemonPath()} feature get $args")
                .to(ArrayList<String>(), null)
                .exec()
                .out
            val valueLine = out.firstOrNull { it.trim().startsWith("Value:") } ?: return@withNewRootShell null
            valueLine.substringAfter("Value:").trim().toLongOrNull()
        }
    }.getOrNull()
}

fun install() {
    val start = SystemClock.elapsedRealtime()
    val libadbroot = File(ksuApp.applicationInfo.nativeLibraryDir, "libadbroot.so").absolutePath
    val result = execKsud("install --libadbroot $libadbroot", true)
    Log.w(TAG, "install result: $result, cost: ${SystemClock.elapsedRealtime() - start}ms")
}

fun listModules(): String {
    val out =
        Shell.cmd("${getKsuDaemonPath()} module list").to(ArrayList(), null).exec().out
    return out.joinToString("\n").ifBlank { "[]" }
}

fun getModuleCount(): Int {
    return runCatching {
        JSONArray(listModules()).length()
    }.getOrDefault(0)
}

fun getSuperuserCount(): Int {
    return Natives.getSuperuserCount()
}

fun toggleModule(id: String, enable: Boolean): Boolean {
    val cmd = if (enable) {
        "module enable $id"
    } else {
        "module disable $id"
    }
    val result = execKsud(cmd, true)
    Log.i(TAG, "$cmd result: $result")
    return result
}

fun uninstallModule(id: String): Boolean {
    val cmd = "module uninstall $id"
    val result = execKsud(cmd, true)
    Log.i(TAG, "uninstall module $id result: $result")
    return result
}

fun restoreModule(id: String): Boolean {
    val cmd = "module restore $id"
    val result = execKsud(cmd, true)
    Log.i(TAG, "restore module $id result: $result")
    return result
}

fun getSelinuxEnforce(): Boolean? {
    return runCatching {
        val out = ShellUtils.fastCmd("getenforce").trim()
        when {
            out.equals("Enforcing", ignoreCase = true) -> true
            out.equals("Permissive", ignoreCase = true) -> false
            else -> null
        }
    }.getOrNull()
}

fun setSelinuxEnforce(enforce: Boolean): Boolean {
    return runCatching {
        val valStr = if (enforce) "1" else "0"
        ShellUtils.fastCmdResult("setenforce $valStr")
    }.getOrDefault(false)
}

private fun processUiPrintLine(s: String?): Pair<Int, String?> {
    if (s == null) {
        return Pair(1,null)
    }

    val check1 = s.startsWith("ui_print")
    val trimmed = s.trim()
    val check2 = trimmed.startsWith("ui_print")
    if (!check1 && check2) return Pair(1,null)

    return if(check1) {
        Pair(1,trimmed.drop(8).dropWhile { it.isWhitespace() })
    }
    else {
        Pair(2, trimmed)
    }
}

private fun flashWithIO_ak3(
    cmd: String,
    onStdout: (String) -> Unit,
    onStderr: (String) -> Unit
): Shell.Result {

    val stdoutCallback: CallbackList<String?> = object : CallbackList<String?>() {
        override fun onAddElement(s: String?) {
            val (type, text) = processUiPrintLine(s)
            if(type == 1) {
                text?.let(onStdout)
            } else {
                text?.let(onStderr)
            }
        }
    }

    val stderrCallback: CallbackList<String?> = object : CallbackList<String?>() {
        override fun onAddElement(s: String?) {
            onStderr(s ?: "")
        }
    }

    return withNewRootShell {
        newJob().add(cmd).to(stdoutCallback, stderrCallback).exec()
    }
}

private fun flashWithIO(
    cmd: String,
    onStdout: (String) -> Unit,
    onStderr: (String) -> Unit
): Shell.Result {

    val stdoutCallback: CallbackList<String?> = object : CallbackList<String?>() {
        override fun onAddElement(s: String?) {
            onStdout(s ?: "")
        }
    }

    val stderrCallback: CallbackList<String?> = object : CallbackList<String?>() {
        override fun onAddElement(s: String?) {
            onStderr(s ?: "")
        }
    }

    return withNewRootShell {
        newJob().add(cmd).to(stdoutCallback, stderrCallback).exec()
    }
}

fun flashModule(
    uri: Uri,
    onStdout: (String) -> Unit,
    onStderr: (String) -> Unit
): FlashResult {
    val resolver = ksuApp.contentResolver
    with(resolver.openInputStream(uri)) {
        val file = File(ksuApp.cacheDir, "module.zip")
        file.outputStream().use { output ->
            this?.copyTo(output)
        }
        val cmd = "module install ${file.absolutePath}"
        val result = flashWithIO("${getKsuDaemonPath()} $cmd", onStdout, onStderr)
        Log.i("KernelSU", "install module $uri result: $result")

        val showReboot = result.isSuccess && moduleNeedsReboot(file)
        file.delete()

        return FlashResult(result, showReboot)
    }
}

private val MODULE_ID_REGEX = Regex("^[a-zA-Z][a-zA-Z0-9._-]+$")

// A hot installed module goes live without leaving the "update" flag behind
private fun moduleNeedsReboot(zip: File): Boolean {
    val id = runCatching {
        ZipFile(zip).use { archive ->
            val entry = archive.getEntry("module.prop") ?: return@use null
            archive.getInputStream(entry).bufferedReader().useLines { lines ->
                lines.map { it.trim() }.firstOrNull { it.startsWith("id=") }?.substringAfter('=')?.trim()
            }
        }
    }.getOrNull()
    if (id == null || !MODULE_ID_REGEX.matches(id)) return true
    val dir = "/data/adb/modules/$id"
    // Any failure to check counts as needing a reboot
    return !ShellUtils.fastCmdResult("[ -d $dir ] && [ ! -e $dir/update ]")
}

fun runModuleAction(
    moduleId: String, onStdout: (String) -> Unit, onStderr: (String) -> Unit
): Boolean {
    if (!MODULE_ID_REGEX.matches(moduleId)) {
        Log.e(TAG, "runModuleAction: rejecting invalid module id: $moduleId")
        return false
    }
    val shell = createRootShell(true)

    val stdoutCallback: CallbackList<String?> = object : CallbackList<String?>() {
        override fun onAddElement(s: String?) {
            onStdout(s ?: "")
        }
    }

    val stderrCallback: CallbackList<String?> = object : CallbackList<String?>() {
        override fun onAddElement(s: String?) {
            onStderr(s ?: "")
        }
    }

    val result = shell.newJob().add("${getKsuDaemonPath()} module action '$moduleId'")
        .to(stdoutCallback, stderrCallback).exec()
    Log.i("KernelSU", "Module runAction result: $result")

    return result.isSuccess
}

fun restoreBoot(
    onStdout: (String) -> Unit, onStderr: (String) -> Unit
): FlashResult {
    val result = flashWithIO("${getKsuDaemonPath()} boot-restore -f", onStdout, onStderr)
    return FlashResult(result)
}

fun uninstallPermanently(
    onStdout: (String) -> Unit, onStderr: (String) -> Unit
): FlashResult {
    val result = flashWithIO("${getKsuDaemonPath()} uninstall --package-name ${BuildConfig.APPLICATION_ID}", onStdout, onStderr)
    return FlashResult(result)
}

@Parcelize
sealed class LkmSelection : Parcelable {
    data class LkmUri(val uri: Uri) : LkmSelection()
    data class KmiString(val value: String) : LkmSelection()
    data object KmiNone : LkmSelection()
}

fun installBoot(
    bootUri: Uri?,
    lkm: LkmSelection,
    ota: Boolean,
    allowShell: Boolean,
    enableAdb: Boolean,
    onStdout: (String) -> Unit,
    onStderr: (String) -> Unit,
): FlashResult {
    val resolver = ksuApp.contentResolver

    val bootFile = bootUri?.let { uri ->
        with(resolver.openInputStream(uri)) {
            val bootFile = File(ksuApp.cacheDir, "boot.img")
            bootFile.outputStream().use { output ->
                this?.copyTo(output)
            }

            bootFile
        }
    }

    var cmd = "boot-patch"

    cmd += if (bootFile == null) {
        // no boot.img, use -f to force install
        " -f"
    } else {
        " -b ${bootFile.absolutePath}"
    }

    if (allowShell) {
        cmd += " --allow-shell"
    }

    if (enableAdb) {
        cmd += " --enable-adbd"
    }

    if (ota) {
        cmd += " -u"
    }

    var lkmFile: File? = null
    when (lkm) {
        is LkmSelection.LkmUri -> {
            lkmFile = with(resolver.openInputStream(lkm.uri)) {
                val file = File(ksuApp.cacheDir, "kernelsu-tmp-lkm.ko")
                file.outputStream().use { output ->
                    this?.copyTo(output)
                }

                file
            }
            cmd += " -m ${lkmFile.absolutePath}"
        }

        is LkmSelection.KmiString -> {
            // HydraSU v1.1: prefer bundled assets/lkm/<*kmi*>.ko
            val bundled = ksuApp.assets.list("lkm")?.firstOrNull { it.contains(lkm.value) }
            if (bundled != null) {
                lkmFile = File(ksuApp.cacheDir, "kernelsu-bundled-lkm.ko")
                ksuApp.assets.open("lkm/$bundled").use { input ->
                    lkmFile.outputStream().use { output -> input.copyTo(output) }
                }
                cmd += " -m ${lkmFile.absolutePath}"
            } else {
                cmd += " --kmi ${lkm.value}"
            }
        }

        LkmSelection.KmiNone -> {
            // do nothing
        }
    }

    // output dir
    val downloadsDir =
        Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
    cmd += " -o $downloadsDir"

    val result = flashWithIO("${getKsuDaemonPath()} $cmd", onStdout, onStderr)
    Log.i("KernelSU", "install boot result: ${result.isSuccess}")

    if (bootFile != null && result.isSuccess) {
        val displayName = runCatching { bootUri.getFileName(ksuApp) }
            .getOrNull()
            .orEmpty()
            .ifBlank { "boot.img" }
        archiveLocalPatchBackup(bootFile, displayName, onStdout)
    }

    bootFile?.delete()
    lkmFile?.delete()

    // if boot uri is empty, it is direct install, when success, we should show reboot button
    return FlashResult(result, bootUri == null && result.isSuccess)
}

fun reboot(reason: String = "") {
    if (reason == "soft-reboot") {
        // Detach soft-reboot so root shell returns immediately before `stop` kills Android
        val bundled = getKsuDaemonPath()
        val cmd = """
            KSUD=/data/adb/ksud
            [ -x "${'$'}KSUD" ] || KSUD=${bundled.shellQuote()}
            nohup "${'$'}KSUD" soft-reboot >/dev/null 2>&1 </dev/null &
        """.trimIndent()
        runCatching {
            withNewRootShell(globalMnt = true) {
                newJob().add(cmd).exec()
            }
        }
        return
    }

    if (reason == "recovery") {
        // KEYCODE_POWER = 26, hide incorrect "Factory data reset" message
        ShellUtils.fastCmdResult("/system/bin/input keyevent 26")
    }
    ShellUtils.fastCmdResult("/system/bin/svc power reboot $reason || /system/bin/reboot $reason")
}

fun flashAnyKernelZip(
    uri: Uri,
    onStdout: (String) -> Unit,
    onStderr: (String) -> Unit
): FlashResult {
    val resolver = ksuApp.contentResolver

    val timestamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault()).format(Date())
    val tmpFile = File(ksuApp.cacheDir, "anykernel_${timestamp}.zip")
    resolver.openInputStream(uri).use { input ->
        tmpFile.outputStream().use { out ->
            input?.copyTo(out)
        }
    }

    val destZip = tmpFile.absolutePath
    val destZipName = File(destZip).name
    val destDirFile = File(ksuApp.cacheDir, "anykernel3_${timestamp}")
    val destDir = destDirFile.absolutePath

    // Validate that the zip contains the required META-INF installer script
    val hasInstaller = runCatching {
        java.util.zip.ZipFile(tmpFile).use { zip ->
            zip.getEntry("META-INF/com/google/android/update-binary") != null
        }
    }.getOrDefault(false)

    if (!hasInstaller) {
        tmpFile.delete()
        val errMsg = "Invalid AnyKernel3 zip: META-INF/com/google/android/update-binary not found!"
        onStderr(errMsg)
        return FlashResult(1, "", false)
    }

    val cmd = """
                mkdir -p '$destDir' && \
                $BUSYBOX unzip -p -o '$destZip' "META-INF/com/google/android/update-binary" > '$destDir/update-binary' 2>/dev/null && \
                cp '$destZip' '$destDir/$destZipName' 2>/dev/null || true && \
                $BUSYBOX chmod 755 '$destDir/update-binary' && \
                $BUSYBOX chown root:root '$destDir/update-binary' && \
                (cd '$destDir' && \
                    if [ -f './update-binary' ]; then \
                        AKHOME='$destDir/tmp' $BUSYBOX ash '$destDir/update-binary' 3 1 '$destDir/$destZipName'; \
                    else \
                        echo 'No installer script found' >&2; exit 1; \
                    fi)
            """.trimIndent().replace(Regex("\\s+\\\\\\s*"), " ")

    val result = flashWithIO_ak3(cmd, onStdout, onStderr)
    try {
        return FlashResult(result, result.isSuccess)
    } finally {
        try {
            runCatching {
                createRootShell(true).use { sh ->
                    sh.newJob().add("rm -rf '$destDir' '$destZip'").exec()
                }
            }
        } catch (_: Throwable) {
        }
    }
}

fun rootAvailable() = Shell.isAppGrantedRoot() == true

fun isInitBoot(): Boolean {
    return !Os.uname().release.contains("android12-")
}

suspend fun getCurrentKmi(): String = withContext(Dispatchers.IO) {
    val cmd = "boot-info current-kmi"
    ShellUtils.fastCmd("${getKsuDaemonPath()} $cmd")
}

suspend fun getSupportedKmis(): List<String> = withContext(Dispatchers.IO) {
    val cmd = "boot-info supported-kmis"
    val out = Shell.cmd("${getKsuDaemonPath()} $cmd").to(ArrayList(), null).exec().out
    out.filter { it.isNotBlank() }.map { it.trim() }
}

fun loadSusfsGuardLkmWithDetail(kmi: String? = null): Pair<Boolean, String> {
    val args = buildString {
        append("susfs load")
        if (kmi != null) {
            require(kmi.matches(Regex("[A-Za-z0-9._-]+"))) { "Invalid KMI: $kmi" }
            append(" --kmi ")
            append(kmi)
        }
    }
    val ksud = getKsuDaemonPath().shellQuote()
    val cmd = "if command -v timeout >/dev/null 2>&1; then timeout 25 $ksud $args 2>&1; else $ksud $args 2>&1; fi"
    return runCatching {
        withNewRootShell(globalMnt = true) {
            val res = newJob().add(cmd).to(ArrayList<String>(), null).exec()
            val detail = (res.out + res.err).joinToString("\n").trim()
            res.isSuccess to detail
        }
    }.getOrElse { e ->
        false to (e.message ?: "exception")
    }
}

fun loadSusfsGuardLkm(kmi: String? = null): Boolean = loadSusfsGuardLkmWithDetail(kmi).first

fun unloadSusfsGuardLkm(): Boolean {
    val ksud = getKsuDaemonPath().shellQuote()
    val cmd = "if command -v timeout >/dev/null 2>&1; then timeout 25 $ksud susfs unload 2>&1; else $ksud susfs unload 2>&1; fi"
    return runCatching {
        withNewRootShell(globalMnt = true) {
            newJob().add(cmd).exec().isSuccess
        }
    }.getOrDefault(false)
}

suspend fun isSusfsGuardLkmLoaded(): Boolean = withContext(Dispatchers.IO) {
    runCatching {
        withNewRootShell(globalMnt = true) {
            newJob()
                .add("test -d /sys/module/susfs_guard_lkm")
                .exec()
                .isSuccess
        }
    }.getOrDefault(false)
}

suspend fun getSusfsAutoLoadEnabled(): Boolean = withContext(Dispatchers.IO) {
    runCatching {
        withNewRootShell(globalMnt = true) {
            val result = newJob()
                .add("${getKsuDaemonPath()} susfs autoload status")
                .to(ArrayList<String>(), null)
                .exec()
            result.isSuccess && result.out.any { it.trim() == "enabled" }
        }
    }.getOrDefault(false)
}

fun setSusfsAutoLoadEnabled(enabled: Boolean, fallbackKmi: String? = null): Boolean {
    val args = if (enabled) {
        require(fallbackKmi != null && fallbackKmi.matches(Regex("[A-Za-z0-9._-]+"))) {
            "A valid KMI is required to enable SUSFS auto-load"
        }
        "susfs autoload enable --kmi $fallbackKmi"
    } else {
        "susfs autoload disable"
    }
    return execKsud(args, newShell = true, globalMnt = true)
}

suspend fun isAbDevice(): Boolean = withContext(Dispatchers.IO) {
    val cmd = "boot-info is-ab-device"
    ShellUtils.fastCmd("${getKsuDaemonPath()} $cmd").trim().toBoolean()
}

suspend fun getDefaultPartition(): String = withContext(Dispatchers.IO) {
    if (rootAvailable()) {
        val cmd = "boot-info default-partition"
        ShellUtils.fastCmd("${getKsuDaemonPath()} $cmd").trim()
    } else {
        if (!Os.uname().release.contains("android12-")) "init_boot" else "boot"
    }
}

suspend fun getSlotSuffix(ota: Boolean): String = withContext(Dispatchers.IO) {
    val cmd = if (ota) {
        "boot-info slot-suffix --ota"
    } else {
        "boot-info slot-suffix"
    }
    ShellUtils.fastCmd("${getKsuDaemonPath()} $cmd").trim()
}

suspend fun getAvailablePartitions(): List<String> = withContext(Dispatchers.IO) {
    val shell = createRootShell(true)
    val cmd = "boot-info available-partitions"
    val out = shell.newJob().add("${getKsuDaemonPath()} $cmd").to(ArrayList(), null).exec().out
    out.filter { it.isNotBlank() }.map { it.trim() }
}

fun hasMagisk(): Boolean {
    val result = ShellUtils.fastCmdResult("which magisk")
    Log.i(TAG, "has magisk: $result")
    return result
}

fun isSepolicyValid(rules: String?): Boolean {
    if (rules == null) {
        return true
    }
    val result =
        Shell.cmd("${getKsuDaemonPath()} sepolicy check ${rules.shellQuote()}").to(ArrayList(), null)
            .exec()
    return result.isSuccess
}

fun getSepolicy(pkg: String): String {
    val result =
        Shell.cmd("${getKsuDaemonPath()} profile get-sepolicy ${pkg.shellQuote()}").to(ArrayList(), null)
            .exec()
    Log.i(TAG, "code: ${result.code}, out: ${result.out}, err: ${result.err}")
    return result.out.joinToString("\n")
}

fun setSepolicy(pkg: String, rules: String): Boolean {
    val result = Shell.cmd("${getKsuDaemonPath()} profile set-sepolicy ${pkg.shellQuote()} ${rules.shellQuote()}")
        .to(ArrayList(), null).exec()
    Log.i(TAG, "set sepolicy result: ${result.code}")
    return result.isSuccess
}

fun listAppProfileTemplates(): List<String> {
    return Shell.cmd("${getKsuDaemonPath()} profile list-templates").to(ArrayList(), null)
        .exec().out
}

fun getAppProfileTemplate(id: String): String {
    return Shell.cmd("${getKsuDaemonPath()} profile get-template ${id.shellQuote()}")
        .to(ArrayList(), null).exec().out.joinToString("\n")
}

fun getFileName(context: Context, uri: Uri): String {
    var name = context.getString(R.string.module_unknown)
    if (uri.scheme == ContentResolver.SCHEME_CONTENT) {
        val cursor: Cursor? = context.contentResolver.query(uri, null, null, null, null)
        cursor?.use {
            if (it.moveToFirst()) {
                name = it.getString(it.getColumnIndexOrThrow(OpenableColumns.DISPLAY_NAME))
            }
        }
    } else if (uri.scheme == "file") {
        name = uri.lastPathSegment ?: context.getString(R.string.module_unknown)
    }
    return name
}

fun currentMountSystem(): String {
    val result = ShellUtils.fastCmd("${getKsuDaemonPath()} module mount").trim()
    return result.substringAfter(":").substringAfter(" ").trim()
}

fun getModuleSize(dir: File): Long {
    val result = ShellUtils.fastCmd("$BUSYBOX du -sb '${dir.absolutePath}' | awk '{print $1}'").trim()
    return result.toLongOrNull() ?: 0L
}

fun isSuCompatDisabled(): Boolean {
    return !Natives.isSuEnabled()
}

fun zygiskRequired(dir: File): Boolean {
    return (SuFile(dir, "zygisk").listFiles()?.size ?: 0) > 0
}

fun isZygiskImpl(dir: File): Boolean {
    return SuFile(dir, "bin/zygiskd").exists() || SuFile(dir, "bin/zygiskd64").exists()
}

fun refreshActivity(context: Context) {
    if (context is Activity) {
        context.recreate()
    }
}

fun restartActivity(context: Context) {
    val packageManager = context.packageManager
    val intent = packageManager.getLaunchIntentForPackage(context.packageName)
    intent?.addFlags(
        Intent.FLAG_ACTIVITY_NEW_TASK or
        Intent.FLAG_ACTIVITY_CLEAR_TASK or
        Intent.FLAG_ACTIVITY_CLEAR_TOP
    )
    context.startActivity(intent)
    if (context is Activity) {
        context.finish()
    }
}

fun getSuSFS(): String {
    return ShellUtils.fastCmd("${getKsuDaemonPath()} susfs support")
}

fun getSuSFSVersion(): String {
    return ShellUtils.fastCmd("${getKsuDaemonPath()} susfs version")
}

fun getSuSFSVariant(): String {
    return ShellUtils.fastCmd("${getKsuDaemonPath()} susfs variant")
}

fun getSuSFSFeatures(): String {
    return ShellUtils.fastCmd("${getKsuDaemonPath()} susfs features")
}

data class HydraSusfsStatus(
    val supported: Boolean = false,
    val version: String = "",
    val hideMounts: Boolean = false,
    val logEnabled: Boolean = false,
    val avcSpoof: Boolean = false,
    val syncProps: Boolean = false,
    val autoAdapt: Boolean = false,
    val cmdline: String = "",
    val unameRelease: String = "",
    val unameVersion: String = "",
    val paths: List<String> = emptyList(),
    val maps: List<String> = emptyList(),
    val autoPaths: List<String> = emptyList(),
    val autoMaps: List<String> = emptyList(),
    val conflicts: List<String> = emptyList(),
)

suspend fun getHydraSusfsStatus(): HydraSusfsStatus = withContext(Dispatchers.IO) {
    val lines = createRootShell(true).newJob()
        .add("${getKsuDaemonPath()} susfs status")
        .to(ArrayList<String>(), null)
        .exec()
        .out
    val map = mutableMapOf<String, String>()
    lines.forEach { line ->
        val idx = line.indexOf('=')
        if (idx > 0) {
            map[line.substring(0, idx).trim()] = line.substring(idx + 1).trim()
        }
    }
    HydraSusfsStatus(
        supported = map["supported"] == "true",
        version = map["version"].orEmpty(),
        hideMounts = map["hide_mounts"] == "true",
        logEnabled = map["log"] == "true",
        avcSpoof = map["avc_spoof"] == "true",
        syncProps = map["sync_props"] == "true",
        autoAdapt = map["auto_adapt"] == "true",
        cmdline = map["cmdline"].orEmpty(),
        unameRelease = map["uname_release"].orEmpty(),
        unameVersion = map["uname_version"].orEmpty(),
        paths = map["paths"]?.split(';')?.filter { it.isNotBlank() } ?: emptyList(),
        maps = map["maps"]?.split(';')?.filter { it.isNotBlank() } ?: emptyList(),
        autoPaths = map["auto_paths"]?.split(';')?.filter { it.isNotBlank() } ?: emptyList(),
        autoMaps = map["auto_maps"]?.split(';')?.filter { it.isNotBlank() } ?: emptyList(),
        conflicts = map["conflicts"]?.split(';')?.filter { it.isNotBlank() } ?: emptyList(),
    )
}

fun setSusfsHideMounts(enabled: Boolean): Boolean =
    execKsud("susfs hide-mounts ${if (enabled) "on" else "off"}", newShell = true, globalMnt = true)

fun setSusfsLogEnabled(enabled: Boolean): Boolean =
    execKsud("susfs log ${if (enabled) "on" else "off"}", newShell = true, globalMnt = true)

fun setSusfsAvcSpoof(enabled: Boolean): Boolean =
    execKsud("susfs avc-spoof ${if (enabled) "on" else "off"}", newShell = true, globalMnt = true)

fun setSusfsCmdline(value: String): Boolean =
    execKsud("susfs spoof-cmdline ${value.shellQuote()}", newShell = true, globalMnt = true)

fun clearSusfsCmdline(): Boolean =
    execKsud("susfs spoof-cmdline --clear", newShell = true, globalMnt = true)

fun generateAutoSusfsCmdline(apply: Boolean): String {
    val cmd = if (apply) "${getKsuDaemonPath()} susfs auto-cmdline --apply" else "${getKsuDaemonPath()} susfs auto-cmdline"
    return createRootShell(true).newJob().add(cmd).to(ArrayList<String>(), null).exec().out.lastOrNull()?.trim().orEmpty()
}

fun setSusfsSyncProps(enabled: Boolean): Boolean =
    execKsud("susfs sync-props ${if (enabled) "on" else "off"}", newShell = true, globalMnt = true)

fun syncSusfsPropsNow(): Boolean =
    execKsud("susfs sync-props now", newShell = true, globalMnt = true)

fun setSusfsAutoAdapt(enabled: Boolean): Boolean =
    execKsud("susfs auto-adapt ${if (enabled) "on" else "off"}", newShell = true, globalMnt = true)

fun applySusfsAutoAdapt(): Boolean =
    execKsud("susfs auto-adapt apply", newShell = true, globalMnt = true)

fun setSusfsUname(release: String, version: String = ""): Boolean =
    execKsud(
        "susfs set-uname ${release.shellQuote()} ${version.shellQuote()}",
        newShell = true,
        globalMnt = true
    )

fun clearSusfsUname(): Boolean =
    execKsud("susfs set-uname --clear", newShell = true, globalMnt = true)

fun addSusfsPath(path: String, loop: Boolean = false): Boolean =
    execKsud(
        if (loop) "susfs add-path --loop ${path.shellQuote()}" else "susfs add-path ${path.shellQuote()}",
        newShell = true,
        globalMnt = true
    )

fun removeSusfsPath(path: String): Boolean =
    execKsud("susfs remove-path ${path.shellQuote()}", newShell = true, globalMnt = true)

fun addSusfsMap(path: String): Boolean =
    execKsud("susfs add-map ${path.shellQuote()}", newShell = true, globalMnt = true)

fun removeSusfsMap(path: String): Boolean =
    execKsud("susfs remove-map ${path.shellQuote()}", newShell = true, globalMnt = true)

fun applySusfsStealth(): Boolean =
    execKsud("susfs apply", newShell = true, globalMnt = true)

data class HydraKpmStagedModule(
    val fileName: String,
    val name: String = "",
    val version: String = "",
    val author: String = "",
    val description: String = "",
)

data class HydraKpmStatus(
    val beta: Boolean = true,
    val runtimeSupported: Boolean = false,
    val runtimeVersion: String = "",
    val autoload: Boolean = false,
    val staged: List<HydraKpmStagedModule> = emptyList(),
)

suspend fun getHydraKpmStatus(): HydraKpmStatus = withContext(Dispatchers.IO) {
    val lines = createRootShell(true).newJob()
        .add("${getKsuDaemonPath()} kpm status")
        .to(ArrayList<String>(), null)
        .exec()
        .out
    val map = mutableMapOf<String, String>()
    val staged = mutableListOf<HydraKpmStagedModule>()
    lines.forEach { line ->
        if (line.startsWith("staged=")) {
            val parts = line.split('|')
            val kv = mutableMapOf<String, String>()
            parts.forEach { part ->
                val idx = part.indexOf('=')
                if (idx > 0) kv[part.substring(0, idx).trim()] = part.substring(idx + 1).trim()
            }
            val fname = kv["staged"].orEmpty()
            if (fname.isNotEmpty()) {
                staged += HydraKpmStagedModule(
                    fileName = fname,
                    name = kv["name"].orEmpty().ifBlank { fname },
                    version = kv["version"].orEmpty(),
                    author = kv["author"].orEmpty(),
                    description = kv["description"].orEmpty(),
                )
            }
        } else {
            val idx = line.indexOf('=')
            if (idx > 0) map[line.substring(0, idx).trim()] = line.substring(idx + 1).trim()
        }
    }
    HydraKpmStatus(
        beta = true,
        runtimeSupported = map["runtime_supported"] == "true",
        runtimeVersion = map["runtime_version"].orEmpty(),
        autoload = map["autoload"] == "true",
        staged = staged,
    )
}

fun storeKpmModule(path: String): Pair<Boolean, String> {
    val err = ArrayList<String>()
    val res = createRootShell(true).newJob()
        .add("${getKsuDaemonPath()} kpm store ${path.shellQuote()}")
        .to(ArrayList<String>(), err)
        .exec()
    return res.isSuccess to (res.out + err).joinToString("\n").trim()
}

fun removeKpmModule(name: String): Boolean =
    execKsud("kpm remove ${name.shellQuote()}", newShell = true, globalMnt = true)

fun loadKpmModule(path: String, args: String = ""): Pair<Boolean, String> {
    val cmd = if (args.isBlank()) {
        "${getKsuDaemonPath()} kpm load ${path.shellQuote()}"
    } else {
        "${getKsuDaemonPath()} kpm load ${path.shellQuote()} ${args.shellQuote()}"
    }
    val err = ArrayList<String>()
    val res = createRootShell(true).newJob().add(cmd).to(ArrayList<String>(), err).exec()
    return res.isSuccess to (res.out + err).joinToString("\n").trim()
}

fun unloadKpmModule(name: String): Pair<Boolean, String> {
    val err = ArrayList<String>()
    val res = createRootShell(true).newJob()
        .add("${getKsuDaemonPath()} kpm unload ${name.shellQuote()}")
        .to(ArrayList<String>(), err)
        .exec()
    return res.isSuccess to (res.out + err).joinToString("\n").trim()
}

fun controlKpmModule(name: String, args: String): Pair<Boolean, String> {
    val err = ArrayList<String>()
    val res = createRootShell(true).newJob()
        .add("${getKsuDaemonPath()} kpm control ${name.shellQuote()} ${args.shellQuote()}")
        .to(ArrayList<String>(), err)
        .exec()
    return res.isSuccess to (res.out + err).joinToString("\n").trim()
}

fun setKpmAutoload(enabled: Boolean): Boolean =
    execKsud("kpm auto-load ${if (enabled) "on" else "off"}", newShell = true, globalMnt = true)

data class HydraRescuePartition(
    val partition: String,
    val slot: String,
    val sizeBytes: Long,
    val sha256Short: String,
    val isCleanStock: Boolean,
    val exists: Boolean,
    val updatedAt: String,
)

data class HydraRescueStatus(
    val activeSlot: String = "",
    val isAb: Boolean = false,
    val triggerMode: String = "voldown_6x",
    val bootloopGuard: Boolean = false,
    val bootloopThreshold: Int = 3,
    val disableModulesOnRescue: Boolean = true,
    val bootAttempts: Int = 0,
    val kernelSupported: Boolean = false,
    val inputHookActive: Boolean = false,
    val lastRescue: String = "",
    val lastExportDir: String = "",
    val partitions: List<HydraRescuePartition> = emptyList(),
)

suspend fun getHydraRescueStatus(): HydraRescueStatus = withContext(Dispatchers.IO) {
    val lines = createRootShell(true).newJob()
        .add("${getKsuDaemonPath()} rescue status")
        .to(ArrayList<String>(), null)
        .exec()
        .out
    val map = mutableMapOf<String, String>()
    val parts = mutableListOf<HydraRescuePartition>()
    lines.forEach { line ->
        if (line.startsWith("part=")) {
            val kv = mutableMapOf<String, String>()
            line.split('|').forEach { seg ->
                val idx = seg.indexOf('=')
                if (idx > 0) kv[seg.substring(0, idx).trim()] = seg.substring(idx + 1).trim()
            }
            val pName = kv["part"].orEmpty()
            if (pName.isNotEmpty()) {
                parts += HydraRescuePartition(
                    partition = pName,
                    slot = kv["slot"].orEmpty(),
                    sizeBytes = kv["size"]?.toLongOrNull() ?: 0L,
                    sha256Short = kv["sha256"].orEmpty(),
                    isCleanStock = kv["clean"] == "true",
                    exists = kv["exists"] == "true",
                    updatedAt = kv["updated"].orEmpty(),
                )
            }
        } else {
            val idx = line.indexOf('=')
            if (idx > 0) map[line.substring(0, idx).trim()] = line.substring(idx + 1).trim()
        }
    }
    HydraRescueStatus(
        activeSlot = map["active_slot"].orEmpty(),
        isAb = map["is_ab"] == "true",
        triggerMode = map["trigger_mode"].orEmpty().ifBlank { "voldown_6x" },
        bootloopGuard = map["bootloop_guard"] == "true",
        bootloopThreshold = map["bootloop_threshold"]?.toIntOrNull() ?: 3,
        disableModulesOnRescue = map["disable_modules_on_rescue"] != "false",
        bootAttempts = map["boot_attempts"]?.toIntOrNull() ?: 0,
        kernelSupported = map["kernel_supported"] == "true",
        inputHookActive = map["input_hook_active"] == "true",
        lastRescue = map["last_rescue"].orEmpty(),
        lastExportDir = map["last_export_dir"].orEmpty(),
        partitions = parts,
    )
}

fun backupHydraRescueSlots(exportSdcard: Boolean = true, force: Boolean = false): Pair<Boolean, String> {
    val flags = buildList {
        if (!exportSdcard) add("--no-export")
        if (force) add("--force")
    }.joinToString(" ")
    val err = ArrayList<String>()
    val res = createRootShell(true).newJob()
        .add("${getKsuDaemonPath()} rescue backup-slots $flags".trim())
        .to(ArrayList<String>(), err)
        .exec()
    return res.isSuccess to (res.out + err).joinToString("\n").trim()
}

fun exportHydraRescueBundle(): Pair<Boolean, String> {
    val err = ArrayList<String>()
    val res = createRootShell(true).newJob()
        .add("${getKsuDaemonPath()} rescue export")
        .to(ArrayList<String>(), err)
        .exec()
    return res.isSuccess to (res.out + err).joinToString("\n").trim()
}

fun setHydraRescueConfig(
    triggerMode: String? = null,
    bootloopGuard: Boolean? = null,
    threshold: Int? = null,
    disableModules: Boolean? = null,
): Boolean {
    val args = buildList {
        if (triggerMode != null) add("--trigger ${triggerMode.shellQuote()}")
        if (bootloopGuard != null) add("--bootloop-guard ${if (bootloopGuard) "on" else "off"}")
        if (threshold != null) add("--threshold $threshold")
        if (disableModules != null) add("--disable-modules ${if (disableModules) "on" else "off"}")
    }.joinToString(" ")
    if (args.isBlank()) return false
    return execKsud("rescue config $args", newShell = true, globalMnt = true)
}

private fun fileSha256Hex(file: File): String {
    val digest = MessageDigest.getInstance("SHA-256")
    file.inputStream().use { input ->
        val buf = ByteArray(64 * 1024)
        while (true) {
            val n = input.read(buf)
            if (n <= 0) break
            digest.update(buf, 0, n)
        }
    }
    return digest.digest().joinToString("") { "%02x".format(it) }
}

private fun archiveLocalPatchBackup(
    originalFile: File,
    displayName: String,
    onStdout: (String) -> Unit,
): String? {
    return runCatching {
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val partGuess = if (displayName.contains("init_boot", ignoreCase = true)) "init_boot" else "boot"
        val publicRoot = File(
            Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS),
            "HydraSU_Backups/local_$stamp"
        )
        val fallbackRoot = File(
            ksuApp.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: ksuApp.filesDir,
            "HydraSU_Backups/local_$stamp"
        )
        val targetDir = if (publicRoot.mkdirs() || publicRoot.isDirectory) {
            publicRoot
        } else {
            fallbackRoot.mkdirs()
            fallbackRoot
        }
        val savedImg = File(targetDir, "stock_original.img")
        originalFile.copyTo(savedImg, overwrite = true)
        val sha256 = fileSha256Hex(savedImg)
        val safeName = displayName.replace("\"", "'")
        val manifest = """
            {
              "schema_version": 1,
              "source_mode": "local_patch",
              "original_name": "$safeName",
              "partition_guess": "$partGuess",
              "file_name": "stock_original.img",
              "size_bytes": ${savedImg.length()},
              "sha256": "$sha256",
              "created_at": "$stamp"
            }
        """.trimIndent() + "\n"
        File(targetDir, "manifest.json").writeText(manifest)
        val bat = listOf(
            "@echo off",
            "setlocal",
            "cd /d \"%~dp0\"",
            "echo HydraSU Rescue Shield - Local Patch Restore ($partGuess)",
            "fastboot devices",
            "echo Press any key to flash stock_original.img to $partGuess, or Ctrl+C to cancel.",
            "pause >nul",
            "fastboot flash $partGuess stock_original.img",
            "fastboot reboot",
            "pause",
            ""
        ).joinToString("\r\n")
        File(targetDir, "rescue_fastboot_win.bat").writeText(bat)
        val dollar = "$"
        val sh = listOf(
            "#!/usr/bin/env sh",
            "set -eu",
            "SCRIPT_DIR=\"${dollar}(CDPATH= cd -- \"${dollar}(dirname -- \"${dollar}0\")\" && pwd)\"",
            "cd \"${dollar}SCRIPT_DIR\"",
            "echo \"HydraSU Rescue Shield - Local Patch Restore ($partGuess)\"",
            "fastboot devices",
            "fastboot flash $partGuess stock_original.img",
            "fastboot reboot",
            ""
        ).joinToString("\n")
        val shFile = File(targetDir, "rescue_fastboot.sh")
        shFile.writeText(sh)
        shFile.setExecutable(true, false)
        val path = targetDir.absolutePath
        onStdout("[Hydra Rescue] Archived original image & Fastboot rescue scripts: $path")
        onStdout("[Hydra Rescue] Fastboot command: fastboot flash $partGuess stock_original.img")
        path
    }.onFailure {
        Log.w(TAG, "archiveLocalPatchBackup failed: ${it.message}")
    }.getOrNull()
}

fun getMetaModule(): String {
    return ShellUtils.fastCmd("${getKsuDaemonPath()} module metamodule")
}

fun setAppProfileTemplate(id: String, template: String): Boolean {
    val cmd = """${getKsuDaemonPath()} profile set-template ${id.shellQuote()} ${template.shellQuote()}"""
    return Shell.cmd(cmd)
        .to(ArrayList(), null).exec().isSuccess
}

fun deleteAppProfileTemplate(id: String): Boolean {
    return Shell.cmd("${getKsuDaemonPath()} profile delete-template ${id.shellQuote()}")
        .to(ArrayList(), null).exec().isSuccess
}

fun forceStopApp(packageName: String) {
    val result = Shell.cmd("am force-stop $packageName").exec()
    Log.i(TAG, "force stop $packageName result: $result")
}

fun launchApp(packageName: String) {
    val result =
        Shell.cmd("cmd package resolve-activity --brief $packageName | tail -n 1 | xargs cmd activity start-activity -n")
            .exec()
    Log.i(TAG, "launch $packageName result: $result")
}

fun restartApp(packageName: String) {
    forceStopApp(packageName)
    launchApp(packageName)
}

fun getRiskStatus(): Boolean? {
    return runCatching {
        val out = ShellUtils
            .fastCmd("${getKsuDaemonPath()} module risk status")
            .trim()

        when {
            out.equals("Enabled", ignoreCase = true) -> true
            out.equals("Disabled", ignoreCase = true) -> false
            else -> null
        }
    }.getOrNull()
}

fun setRisk(enabled: Boolean): Boolean {
    return runCatching {
        val command = if (enabled) "enable" else "disable"

        ShellUtils.fastCmdResult(
            "${getKsuDaemonPath()} module risk $command"
        )
    }.getOrDefault(false)
}

fun nonRootShell(command: String): Boolean {
    val process = ProcessBuilder("sh", "-c", command)
        .redirectErrorStream(true)
        .start()
    process.inputStream.bufferedReader().readText()
    return process.waitFor() == 0
}
