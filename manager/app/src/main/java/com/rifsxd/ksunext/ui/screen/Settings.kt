package com.rifsxd.ksunext.ui.screen

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.system.OsConstants
import androidx.compose.material.icons.outlined.RadioButtonChecked
import androidx.compose.material.icons.outlined.Memory
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.clickable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.alpha
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Article
import androidx.compose.material.icons.automirrored.outlined.Undo
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import com.rifsxd.ksunext.ui.LocalNavBarEnabled
import com.rifsxd.ksunext.ui.LocalScrollState
import com.rifsxd.ksunext.ui.rememberScrollConnection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.core.content.edit
import androidx.compose.ui.graphics.Color
import androidx.compose.material3.ListItemDefaults
import com.maxkeppeker.sheets.core.models.base.Header
import com.maxkeppeker.sheets.core.models.base.IconSource
import com.maxkeppeker.sheets.core.models.base.rememberUseCaseState
import com.maxkeppeler.sheets.list.ListDialog
import com.maxkeppeler.sheets.list.models.ListOption
import com.maxkeppeler.sheets.list.models.ListSelection
import com.ramcosta.composedestinations.annotation.Destination
import com.ramcosta.composedestinations.annotation.RootGraph
import com.ramcosta.composedestinations.generated.destinations.*
import com.ramcosta.composedestinations.navigation.DestinationsNavigator
import com.ramcosta.composedestinations.navigation.EmptyDestinationsNavigator
import com.rifsxd.ksunext.BuildConfig
import com.rifsxd.ksunext.Natives
import com.rifsxd.ksunext.R
import com.rifsxd.ksunext.ui.component.*
import com.rifsxd.ksunext.ui.liquid.LiquidButton
import com.rifsxd.ksunext.ui.liquid.LiquidGlassCard
import com.rifsxd.ksunext.ui.liquid.LiquidSwitch
import com.rifsxd.ksunext.ui.liquid.LiquidTonalButton
import com.rifsxd.ksunext.ui.liquid.LiquidTopBarContainer
import com.rifsxd.ksunext.ui.liquid.LocalLiquidGlassEnabled
import com.rifsxd.ksunext.ui.liquid.liquidBackdropSource
import com.rifsxd.ksunext.ui.liquid.rememberLiquidBackdrop
import com.rifsxd.ksunext.ui.util.*
import com.rifsxd.ksunext.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.topjohnwu.superuser.Shell
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

/**
 * @author weishu
 * @date 2023/1/1.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Destination<RootGraph>
@Composable
fun SettingScreen(navigator: DestinationsNavigator) {
    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior(rememberTopAppBarState())
    val snackBarHost = LocalSnackbarHost.current

    val isManager = Natives.isManager
    val ksuVersion = if (isManager) Natives.version else null

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val prefs = context.getSharedPreferences("settings", Context.MODE_PRIVATE)

    val scrollState = LocalScrollState.current
    val navBarEnabled = LocalNavBarEnabled.current
    val isNavBarHidden = (scrollState?.isScrollingDown?.value ?: false) || (navBarEnabled?.value == false)
    val navBarPadding =
        WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding() + if (isNavBarHidden) 0.dp else 96.dp

    val bottomBarScrollState = LocalScrollState.current
    val bottomBarScrollConnection = if (bottomBarScrollState != null) {
        rememberScrollConnection(
            isScrollingDown = bottomBarScrollState.isScrollingDown,
            scrollOffset = bottomBarScrollState.scrollOffset,
            previousScrollOffset = bottomBarScrollState.previousScrollOffset,
            threshold = 30f
        )
    } else null

    val aboutDialog = rememberCustomDialog {
        AboutDialog(it)
    }
    val loadingDialog = rememberLoadingDialog()

    var isUnrooted by remember { mutableStateOf(!rootAvailable()) }
    val bodyBackdrop = rememberLiquidBackdrop()
    var stealthRefreshTick by remember { mutableIntStateOf(0) }
    var showStealthDiagnostics by remember { mutableStateOf(false) }
    var showUltWizard by remember { mutableStateOf(false) }
    var showSelinuxPrompt by remember { mutableStateOf(false) }
    var showQuietDialog by remember { mutableStateOf(false) }
    var showAuditDialog by remember { mutableStateOf(false) }
    var showDisguiseDialog by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        isUnrooted = !rootAvailable()
    }

    val exportBugreportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/gzip")
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch(Dispatchers.IO) {
            loadingDialog.show()
            context.contentResolver.openOutputStream(uri)?.use { output ->
                val bugReport = if (isUnrooted) getBugreportFileUnrooted(context) else getBugreportFile(context)
                    bugReport.inputStream().use {
                    it.copyTo(output)
                }
            }
            loadingDialog.hide()
            snackBarHost.showSnackbar(context.getString(R.string.log_saved))
        }
    }

    var suCompatStatus by rememberSaveable { mutableStateOf("") }
    var kernelUmountStatus by rememberSaveable { mutableStateOf("") }
    var adbRootStatus by rememberSaveable { mutableStateOf("") }
    var shellSuAdbOnlyStatus by rememberSaveable { mutableStateOf("") }
    var isShellSuAdbOnlyEnabled by rememberSaveable { mutableStateOf(false) }
    var selinuxHideStatus by rememberSaveable { mutableStateOf("") }
    var sulogStatus by rememberSaveable { mutableStateOf("") }
    var isSulogEnabled by rememberSaveable { mutableStateOf(false) }
    var avcSpoofStatus by rememberSaveable { mutableStateOf("") }

    LaunchedEffect(Unit) {
        suCompatStatus = getFeatureStatus("su_compat")
        kernelUmountStatus = getFeatureStatus("kernel_umount")
        sulogStatus = getFeatureStatus("sulog")
        isSulogEnabled = if (sulogStatus == "forced") {
            getFeatureValue("sulog") == 1L
        } else {
            getFeaturePersistValue("sulog") == 1L
        }
        adbRootStatus = getFeatureStatus("adb_root")
        shellSuAdbOnlyStatus = getFeatureStatus("shell_su_adb_only")
        isShellSuAdbOnlyEnabled = if (shellSuAdbOnlyStatus == "forced") {
            getFeatureValue("shell_su_adb_only") == 1L
        } else {
            getFeaturePersistValue("shell_su_adb_only") == 1L
        }

        selinuxHideStatus = getFeatureStatus("selinux_hide")
        avcSpoofStatus = getFeatureStatus("avc_spoof")
    }

    Scaffold(
        containerColor = Color.Transparent,
        topBar = {
            LiquidTopBarContainer(bodyBackdrop = bodyBackdrop) {
                TopBar(scrollBehavior = scrollBehavior)
            }
        },
        snackbarHost = { SnackbarHost(snackBarHost, modifier = Modifier.padding(bottom = navBarPadding)) },
        contentWindowInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .liquidBackdropSource(bodyBackdrop)
        ) {
        Column(
            modifier = Modifier
                .let { modifier ->
                    if (bottomBarScrollConnection != null) {
                        modifier
                            .nestedScroll(bottomBarScrollConnection)
                            .nestedScroll(scrollBehavior.nestedScrollConnection)
                    } else {
                        modifier.nestedScroll(scrollBehavior.nestedScrollConnection)
                    }
                }
                .verticalScroll(rememberScrollState())
                .padding(top = innerPadding.calculateTopPadding() + 16.dp)
                .padding(bottom = navBarPadding)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            if (ksuVersion != null) {
                HydraStealthHealthCard(
                    refreshTick = stealthRefreshTick,
                    onRefresh = { stealthRefreshTick++ },
                    onOpenDiagnostics = { showStealthDiagnostics = true },
                    onOpenWizard = { showUltWizard = true },
                    onOpenQuietMode = { showQuietDialog = true },
                    onOpenAudit = { showAuditDialog = true }
                )
                KernelFeaturesCard(
                    suCompatStatus = suCompatStatus,
                    kernelUmountStatus = kernelUmountStatus,
                    sulogStatusParam = sulogStatus,
                    isSulogEnabled = isSulogEnabled,
                    onSulogEnabledChange = { isSulogEnabled = it },
                    adbRootStatus = adbRootStatus,
                    shellSuAdbOnlyStatusParam = shellSuAdbOnlyStatus,
                    isShellSuAdbOnlyEnabled = isShellSuAdbOnlyEnabled,
                    onShellSuAdbOnlyEnabledChange = { isShellSuAdbOnlyEnabled = it },
                    selinuxHideStatus = selinuxHideStatus,
                    avcSpoofStatus = avcSpoofStatus,
                    stealthRefreshTick = stealthRefreshTick,
                    onStealthStateChanged = { stealthRefreshTick++ },
                    onOpenUltWizard = { showUltWizard = true },
                    onPromptSelinuxFix = { showSelinuxPrompt = true },
                    onOpenDisguisePicker = { showDisguiseDialog = true },
                    scope = scope
                )
                SecurityCard(
                    navigator = navigator,
                    loadingDialog = loadingDialog
                )
            }

            AppSettingsCard(
                navigator = navigator,
                prefs = prefs,
                aboutDialog = aboutDialog,
                exportBugreportLauncher = exportBugreportLauncher,
                loadingDialog = loadingDialog,
                scope = scope,
                context = context,
                isUnrooted = isUnrooted
            )

            Spacer(Modifier)
        }
        }
    }

    if (showStealthDiagnostics) {
        HydraStealthDiagnosticsDialog(
            refreshTick = stealthRefreshTick,
            onRefresh = { stealthRefreshTick++ },
            onDismiss = { showStealthDiagnostics = false }
        )
    }

    if (showUltWizard) {
        HydraUltimateStealthWizardDialog(
            refreshTick = stealthRefreshTick,
            onStateChanged = { stealthRefreshTick++ },
            onDismiss = { showUltWizard = false }
        )
    }

    if (showSelinuxPrompt) {
        HydraSelinuxFixPromptDialog(
            onInstalled = { stealthRefreshTick++ },
            onDismiss = { showSelinuxPrompt = false }
        )
    }

    if (showQuietDialog) {
        HydraQuietModeDialog(
            refreshTick = stealthRefreshTick,
            onStateChanged = { stealthRefreshTick++ },
            onDismiss = { showQuietDialog = false }
        )
    }

    if (showAuditDialog) {
        HydraAuditLogDialog(
            onStateChanged = { stealthRefreshTick++ },
            onDismiss = { showAuditDialog = false }
        )
    }

    if (showDisguiseDialog) {
        val currentDisguiseMode = remember(stealthRefreshTick) { getDisguiseMode(context) }
        val currentIconHidden = remember(stealthRefreshTick) {
            context.getSharedPreferences("stealth", Context.MODE_PRIVATE).getBoolean("noicon", false)
        }
        HydraDisguisePickerDialog(
            currentMode = currentDisguiseMode,
            iconHidden = currentIconHidden,
            onApplied = { stealthRefreshTick++ },
            onDismiss = { showDisguiseDialog = false }
        )
    }
}

@Composable
private fun KernelFeaturesCard(
    suCompatStatus: String,
    kernelUmountStatus: String,
    sulogStatusParam: String,
    isSulogEnabled: Boolean,
    onSulogEnabledChange: (Boolean) -> Unit,
    adbRootStatus: String,
    shellSuAdbOnlyStatusParam: String,
    isShellSuAdbOnlyEnabled: Boolean,
    onShellSuAdbOnlyEnabledChange: (Boolean) -> Unit,
    selinuxHideStatus: String,
    avcSpoofStatus: String,
    stealthRefreshTick: Int,
    onStealthStateChanged: () -> Unit,
    onOpenUltWizard: () -> Unit,
    onPromptSelinuxFix: () -> Unit,
    onOpenDisguisePicker: () -> Unit,
    scope: kotlinx.coroutines.CoroutineScope
) {
    val context = LocalContext.current
    val suCompatSupported = suCompatStatus == "supported"
    val kernelUmountSupported = kernelUmountStatus == "supported"
    val sulogSupported = sulogStatusParam == "supported"
    val adbRootSupported = adbRootStatus == "supported"
    val shellSuAdbOnlySupported = shellSuAdbOnlyStatusParam == "supported"
    val selinuxHideSupported = selinuxHideStatus == "supported"
    val avcSpoofSupported = avcSpoofStatus == "supported"

    LiquidGlassCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
    ) {
        Column(
            modifier = Modifier.padding(vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            val parasiteCtx = androidx.compose.ui.platform.LocalContext.current
            var parasiteEnabled by rememberSaveable {
                mutableStateOf(
                    parasiteCtx.getSharedPreferences("parasite", Context.MODE_PRIVATE)
                        .getBoolean("enabled", true)
                )
            }
            SwitchItem(
                icon = Icons.Outlined.Language,
                title = "寄生工作台 (PWA 控制台)",
                summary = "浏览器访问 http://127.0.0.1:38214 · 关闭将停止本地服务",
                checked = parasiteEnabled,
                modifier = Modifier.fillMaxWidth(),
                colors = ListItemDefaults.colors(containerColor = Color.Transparent)
            ) {
                // 与极致隐藏互斥：开启寄生前检查
                if (it && parasiteCtx.getSharedPreferences("ultstealth", Context.MODE_PRIVATE).getBoolean("enabled", false)) {
                    Toast.makeText(parasiteCtx, "「极致隐藏」开启中，二者不可同时使用；请先关闭极致隐藏", Toast.LENGTH_LONG).show()
                    return@SwitchItem
                }
                parasiteCtx.getSharedPreferences("parasite", Context.MODE_PRIVATE)
                    .edit().putBoolean("enabled", it).apply()
                parasiteEnabled = it
                if (it) {
                    scope.launch(Dispatchers.IO) { writeHydraUltMode(false) }
                    val si = Intent(parasiteCtx, com.rifsxd.ksunext.ParasiteService::class.java)
                    if (android.os.Build.VERSION.SDK_INT >= 26) {
                        parasiteCtx.startForegroundService(si)
                    } else {
                        parasiteCtx.startService(si)
                    }
                    Toast.makeText(parasiteCtx, "寄生工作台已启动", Toast.LENGTH_SHORT).show()
                } else {
                    parasiteCtx.stopService(Intent(parasiteCtx, com.rifsxd.ksunext.ParasiteService::class.java))
                    Toast.makeText(parasiteCtx, "寄生工作台已停止", Toast.LENGTH_SHORT).show()
                }
                onStealthStateChanged()
            }

            // ---- 极致隐藏（无管理器模式）----
            val ultPrefs = remember { parasiteCtx.getSharedPreferences("ultstealth", Context.MODE_PRIVATE) }
            var ultOn by rememberSaveable { mutableStateOf(ultPrefs.getBoolean("enabled", false)) }
            LaunchedEffect(stealthRefreshTick) {
                parasiteEnabled = parasiteCtx.getSharedPreferences("parasite", Context.MODE_PRIVATE)
                    .getBoolean("enabled", true)
                ultOn = ultPrefs.getBoolean("enabled", false)
            }
            SwitchItem(
                icon = Icons.Outlined.Security,
                title = "极致隐藏 · 无管理器模式",
                summary = "向导式停用寄生并刷入双模块 · 删除管理器后浏览器管理 root",
                checked = ultOn,
                modifier = Modifier.fillMaxWidth(),
                colors = ListItemDefaults.colors(containerColor = Color.Transparent)
            ) {
                if (it) {
                    onOpenUltWizard()
                } else {
                    ultPrefs.edit().putBoolean("enabled", false).apply()
                    ultOn = false
                    scope.launch(Dispatchers.IO) { writeHydraUltMode(false) }
                    Toast.makeText(parasiteCtx, "极致隐藏已关闭（已刷入的模块可在模块页手动卸载）", Toast.LENGTH_LONG).show()
                    onStealthStateChanged()
                }
            }

            // ---- 隐匿模式 ----
            val stealthCtx = androidx.compose.ui.platform.LocalContext.current
            val stealthPrefs = remember { stealthCtx.getSharedPreferences("stealth", Context.MODE_PRIVATE) }
            var disguiseMode by rememberSaveable { mutableIntStateOf(getDisguiseMode(stealthCtx)) }
            var iconHidden by rememberSaveable { mutableStateOf(stealthPrefs.getBoolean("noicon", false)) }

            LaunchedEffect(stealthRefreshTick) {
                disguiseMode = getDisguiseMode(stealthCtx)
                iconHidden = stealthPrefs.getBoolean("noicon", false)
                onSulogEnabledChange(getFeaturePersistValue("sulog") == 1L)
            }

            val disguiseLabel = HYDRA_DISGUISE_OPTIONS.firstOrNull { it.mode == disguiseMode }?.label ?: "HydraSU 原版"
            ListItem(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onOpenDisguisePicker() },
                colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                leadingContent = {
                    Icon(
                        imageVector = Icons.Outlined.Build,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                },
                headlineContent = {
                    Text(
                        text = "隐匿伪装 · 多套系统外观",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                },
                supportingContent = {
                    Text("当前: $disguiseLabel · 点击切换系统更新/系统服务/设备维护等外观")
                },
            )

            SwitchItem(
                icon = Icons.Outlined.VisibilityOff,
                title = "隐藏桌面图标",
                summary = "桌面无入口 · 通过浏览器寄生控制台管理",
                checked = iconHidden,
                modifier = Modifier.fillMaxWidth(),
                colors = ListItemDefaults.colors(containerColor = Color.Transparent)
            ) {
                iconHidden = it
                applyLauncherAppearance(stealthCtx, disguiseMode, it)
                Toast.makeText(stealthCtx, if (it) "桌面图标已隐藏" else "桌面图标已恢复", Toast.LENGTH_SHORT).show()
                onStealthStateChanged()
            }

            // ---- 隐藏内核名字 & 路径隐藏 ----
            val cfgDir = "/data/adb/hydra"
            fun readCfg(name: String): String =
                Shell.cmd("cat $cfgDir/$name 2>/dev/null").exec().out.joinToString("").trim()

            fun writeCfg(name: String, value: String): Boolean {
                val safe = value.trim().replace("'", "")
                Shell.cmd("mkdir -p $cfgDir").exec()
                Shell.cmd("printf '%s\\n' '$safe' > $cfgDir/$name").exec()
                val back = Shell.cmd("cat $cfgDir/$name 2>/dev/null").exec().out.joinToString("").trim()
                return back == safe
            }

            var unameHide by rememberSaveable { mutableStateOf(false) }
            var unameName by rememberSaveable { mutableStateOf("") }
            var unameLoaded by rememberSaveable { mutableStateOf(false) }
            var pathHideEnabled by rememberSaveable { mutableStateOf(false) }
            var hydraKernelReady by rememberSaveable { mutableStateOf(false) }
            var hydraPathhideReady by rememberSaveable { mutableStateOf(false) }
            var liveUnameRelease by rememberSaveable { mutableStateOf("") }
            LaunchedEffect(Unit, stealthRefreshTick) {
                withContext(Dispatchers.IO) {
                    val h = readCfg("uname_hide")
                    val n = readCfg("uname_name")
                    val ph = readCfg("pathhide_enable")
                    val kReady = runCatching { Natives.isHydraUnameSupported() }.getOrDefault(false)
                    val phReady = runCatching { Natives.isHydraPathhideSupported() }.getOrDefault(false)
                    val kUnameLive = if (kReady) runCatching { Natives.isHydraUnameEnabled() }.getOrDefault(false) else false
                    val kPhLive = if (phReady) runCatching { Natives.isHydraPathhideEnabled() }.getOrDefault(false) else false
                    val rel = runCatching { android.system.Os.uname().release }.getOrDefault("")

                    hydraKernelReady = kReady
                    hydraPathhideReady = phReady
                    liveUnameRelease = rel
                    unameHide = if (h.isNotEmpty()) h == "1" else kUnameLive
                    unameName = n
                    pathHideEnabled = if (ph.isNotEmpty()) ph == "1" else kPhLive
                    unameLoaded = true
                }
            }
            SwitchItem(
                icon = Icons.Outlined.Memory,
                title = "隐藏内核名字",
                summary = if (hydraKernelReady) {
                    "实时内核名: $liveUnameRelease · 开关即刻生效（免重启 / 免 SELinux Fix）"
                } else {
                    "当前运行的仍是旧版 LKM 驱动 · 请先到主页「安装 → 直接安装」刷入新版并重启"
                },
                checked = unameHide,
                modifier = Modifier.fillMaxWidth(),
                colors = ListItemDefaults.colors(containerColor = Color.Transparent)
            ) {
                scope.launch(Dispatchers.IO) {
                    val okw = writeCfg("uname_hide", if (it) "1" else "0")
                    val kReady = runCatching { Natives.isHydraUnameSupported() }.getOrDefault(false)
                    val synced = if (kReady) runCatching { Natives.syncHydraUname(if (it) 1 else 0) }.getOrDefault(false) else false
                    val nowRel = runCatching { android.system.Os.uname().release }.getOrDefault("")
                    val needSelfix = okw && it && !kReady && !isSelinuxFixPresent()
                    withContext(Dispatchers.Main) {
                        hydraKernelReady = kReady
                        liveUnameRelease = nowRel
                        if (okw) unameHide = it
                        val msg = when {
                            !okw -> "写入 /data/adb/hydra 失败（root shell 异常）"
                            kReady && synced -> if (it) "内核名已立即切换: $nowRel" else "内核名已立即恢复: $nowRel"
                            kReady -> "已写入配置，但内核同步返回失败（请检查管理器授权）"
                            else -> "配置已保存，但当前运行的仍是旧版 LKM 驱动，请先到主页「安装 → 直接安装」刷入新版 LKM 并重启"
                        }
                        Toast.makeText(stealthCtx, msg, Toast.LENGTH_LONG).show()
                        if (needSelfix) {
                            onPromptSelinuxFix()
                        }
                        onStealthStateChanged()
                    }
                }
            }

            SwitchItem(
                icon = Icons.Outlined.Policy,
                title = "内核路径隐藏",
                summary = if (hydraPathhideReady) {
                    "向非授权普通应用隐藏 /data/adb 与 /data/adb/hydra · 即时动态生效（默认关闭）"
                } else {
                    "需先到主页「安装 → 直接安装」刷入 v2.07+ LKM 驱动并重启后生效"
                },
                checked = pathHideEnabled,
                modifier = Modifier.fillMaxWidth(),
                colors = ListItemDefaults.colors(containerColor = Color.Transparent)
            ) {
                scope.launch(Dispatchers.IO) {
                    val okw = writeCfg("pathhide_enable", if (it) "1" else "0")
                    val phReady = runCatching { Natives.isHydraPathhideSupported() }.getOrDefault(false)
                    val synced = if (phReady) runCatching { Natives.setHydraPathhideEnabled(it) }.getOrDefault(false) else false
                    withContext(Dispatchers.Main) {
                        hydraPathhideReady = phReady
                        if (okw) pathHideEnabled = it
                        val msg = when {
                            !okw -> "写入 /data/adb/hydra 失败（root shell 异常）"
                            phReady && synced -> if (it) "路径隐藏已立即开启" else "路径隐藏已立即关闭"
                            phReady -> "已写入配置，但内核路径隐藏同步失败"
                            else -> "配置已保存，但当前运行的仍是旧版 LKM 驱动，请先到主页「安装 → 直接安装」刷入新版 LKM 并重启"
                        }
                        Toast.makeText(stealthCtx, msg, Toast.LENGTH_LONG).show()
                        onStealthStateChanged()
                    }
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = unameName,
                    onValueChange = { unameName = it },
                    label = { Text("自定义内核名（留空 = 自动生成）") },
                    singleLine = true,
                    shape = RoundedCornerShape(6.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                LiquidButton(
                    onClick = {
                        scope.launch(Dispatchers.IO) {
                            val okw = writeCfg("uname_name", unameName)
                            val kReady = runCatching { Natives.isHydraUnameSupported() }.getOrDefault(false)
                            val synced = if (okw && kReady && unameHide) {
                                runCatching { Natives.syncHydraUname(2) }.getOrDefault(false)
                            } else {
                                false
                            }
                            val nowRel = runCatching { android.system.Os.uname().release }.getOrDefault("")
                            withContext(Dispatchers.Main) {
                                hydraKernelReady = kReady
                                liveUnameRelease = nowRel
                                val msg = when {
                                    !okw -> "写入失败（root shell 异常）"
                                    kReady && unameHide && synced -> "内核名已立即生效: $nowRel"
                                    kReady && unameHide -> "已保存配置，但内核即时应用失败"
                                    kReady -> "已保存自定义内核名，开启上方「隐藏内核名字」即可立即生效"
                                    else -> "已保存配置，但当前运行的是旧版 LKM 驱动，请先到主页「安装」刷入新版 LKM 并重启"
                                }
                                Toast.makeText(stealthCtx, msg, Toast.LENGTH_LONG).show()
                                onStealthStateChanged()
                            }
                        }
                    },
                ) { Text("保存内核名") }

                Spacer(modifier = Modifier.height(4.dp))

                // ---- 寄生控制台 Token ----
                var hydraToken by rememberSaveable { mutableStateOf("") }
                LaunchedEffect(stealthRefreshTick) {
                    withContext(Dispatchers.IO) {
                        hydraToken = Shell.cmd("cat /data/adb/hydra/token 2>/dev/null")
                            .exec().out.joinToString("").trim()
                    }
                }
                OutlinedTextField(
                    value = hydraToken,
                    onValueChange = { },
                    label = { Text("寄生控制台访问密钥") },
                    singleLine = true,
                    readOnly = true,
                    shape = RoundedCornerShape(6.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    LiquidButton(
                        onClick = {
                            val full = "http://127.0.0.1:38214/" + hydraToken + "/"
                            val cb = stealthCtx.getSystemService(Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                            cb.setPrimaryClip(android.content.ClipData.newPlainText("hydra_url", full))
                            Toast.makeText(stealthCtx, "完整地址已复制，粘贴到浏览器打开", Toast.LENGTH_LONG).show()
                        },
                    ) { Text("复制完整地址") }
                    LiquidTonalButton(
                        onClick = {
                            try {
                                val full = "http://127.0.0.1:38214/" + hydraToken + "/"
                                stealthCtx.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW,
                                    android.net.Uri.parse(full)))
                            } catch (e: Exception) {
                                Toast.makeText(stealthCtx, "没有可用浏览器", Toast.LENGTH_SHORT).show()
                            }
                        },
                    ) { Text("在浏览器打开控制台") }
                }

                if (!unameLoaded) {
                    Text(
                        text = "配置读取中…",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }
            }

            var umountChecked by rememberSaveable {
                mutableStateOf(Natives.isDefaultUmountModules())
            }

            SwitchItem(
                icon = Icons.Outlined.FolderDelete,
                title = stringResource(R.string.settings_umount_modules_default),
                summary = stringResource(R.string.settings_umount_modules_default_summary),
                checked = umountChecked,
                modifier = Modifier.fillMaxWidth(),
                colors = ListItemDefaults.colors(containerColor = Color.Transparent)
            ) {
                if (Natives.setDefaultUmountModules(it)) {
                    umountChecked = it
                }
            }

            var isSuEnabled by rememberSaveable {
                mutableStateOf(Natives.isSuEnabled())
            }
            LaunchedEffect(stealthRefreshTick) {
                isSuEnabled = Natives.isSuEnabled()
            }

            val suCompatSummary = when (suCompatStatus) {
                "unsupported" -> stringResource(id = R.string.feature_status_unsupported_summary)
                "managed" -> stringResource(id = R.string.feature_status_managed_summary)
                "forced" -> stringResource(id = R.string.feature_status_forced_summary)
                else -> stringResource(R.string.settings_enable_su_summary)
            }
            SwitchItem(
                icon = Icons.Outlined.RemoveModerator,
                title = stringResource(R.string.settings_enable_su),
                summary = suCompatSummary,
                checked = isSuEnabled,
                enabled = suCompatSupported,
                modifier = Modifier.fillMaxWidth(),
                colors = ListItemDefaults.colors(containerColor = Color.Transparent)
            ) { checked ->
                val prefsLocal = context.getSharedPreferences("settings", Context.MODE_PRIVATE)
                if (Natives.setSuEnabled(checked)) {
                    execKsud("feature save", true)
                    prefsLocal.edit { putInt("su_compat_mode", if (checked) 0 else 2) }
                    isSuEnabled = checked
                }
            }

            var isKernelUmountEnabled by rememberSaveable {
                mutableStateOf(Natives.isKernelUmountEnabled())
            }
            val kernelUmountSummary = when (kernelUmountStatus) {
                "unsupported" -> stringResource(id = R.string.feature_status_unsupported_summary)
                "managed" -> stringResource(id = R.string.feature_status_managed_summary)
                "forced" -> stringResource(id = R.string.feature_status_forced_summary)
                else -> stringResource(id = R.string.settings_enable_kernel_umount_summary)
            }
            SwitchItem(
                icon = Icons.Outlined.RemoveCircle,
                title = stringResource(id = R.string.settings_enable_kernel_umount),
                summary = kernelUmountSummary,
                checked = isKernelUmountEnabled,
                enabled = kernelUmountSupported,
                modifier = Modifier.fillMaxWidth(),
                colors = ListItemDefaults.colors(containerColor = Color.Transparent)
            ) { checked ->
                val prefsLocal = context.getSharedPreferences("settings", Context.MODE_PRIVATE)
                if (Natives.setKernelUmountEnabled(checked)) {
                    execKsud("feature save", true)
                    prefsLocal.edit { putInt("kernel_umount_mode", if (checked) 0 else 2) }
                    isKernelUmountEnabled = checked
                }
            }

            val sulogSummary = when (sulogStatusParam) {
                "unsupported" -> stringResource(id = R.string.feature_status_unsupported_summary)
                "managed" -> stringResource(id = R.string.feature_status_managed_summary)
                "forced" -> stringResource(id = R.string.feature_status_forced_summary)
                else -> stringResource(id = R.string.settings_sulog_summary)
            }
            SwitchItem(
                icon = Icons.AutoMirrored.Outlined.Article,
                title = stringResource(id = R.string.settings_sulog),
                summary = sulogSummary,
                checked = isSulogEnabled,
                enabled = sulogSupported,
                modifier = Modifier.fillMaxWidth(),
                colors = ListItemDefaults.colors(containerColor = Color.Transparent)
            ) { checked ->
                if (execKsud("feature set sulog ${if (checked) 1 else 0}", true)) {
                    execKsud("feature save", true)
                    onSulogEnabledChange(checked)
                }
            }

            var isAdbRootEnabled by rememberSaveable {
                mutableStateOf(Natives.isAdbRootEnabled())
            }
            val adbRootSummary = when (adbRootStatus) {
                "unsupported" -> stringResource(id = R.string.feature_status_unsupported_summary)
                "managed" -> stringResource(id = R.string.feature_status_managed_summary)
                "forced" -> stringResource(id = R.string.feature_status_forced_summary)
                else -> stringResource(id = R.string.settings_adb_root_summary)
            }
            SwitchItem(
                icon = Icons.Outlined.Usb,
                title = stringResource(id = R.string.settings_adb_root),
                summary = adbRootSummary,
                checked = isAdbRootEnabled,
                enabled = adbRootSupported,
                modifier = Modifier.fillMaxWidth(),
                colors = ListItemDefaults.colors(containerColor = Color.Transparent)
            ) { checked ->
                val prefsLocal = context.getSharedPreferences("settings", Context.MODE_PRIVATE)
                if (Natives.setAdbRootEnabled(checked)) {
                    execKsud("feature save", true)
                    prefsLocal.edit { putInt("adb_root_mode", if (checked) 0 else 2) }
                    com.topjohnwu.superuser.ShellUtils.fastCmd("setprop ctl.restart adbd")
                    isAdbRootEnabled = checked
                }
            }

            val shellSuAdbOnlySummary = when (shellSuAdbOnlyStatusParam) {
                "unsupported" -> stringResource(id = R.string.feature_status_unsupported_summary)
                "managed" -> stringResource(id = R.string.feature_status_managed_summary)
                "forced" -> stringResource(id = R.string.feature_status_forced_summary)
                else -> stringResource(id = R.string.settings_shell_su_adb_only_summary)
            }
            SwitchItem(
                icon = Icons.Outlined.VerifiedUser,
                title = stringResource(id = R.string.settings_shell_su_adb_only),
                summary = shellSuAdbOnlySummary,
                checked = isShellSuAdbOnlyEnabled,
                enabled = shellSuAdbOnlySupported,
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)),
                colors = ListItemDefaults.colors(containerColor = Color.Transparent)
            ) { checked ->
                if (execKsud("feature set shell_su_adb_only ${if (checked) 1 else 0}", true)) {
                    execKsud("feature save", true)
                    onShellSuAdbOnlyEnabledChange(checked)
                }
            }

            var isSelinuxHideEnabled by rememberSaveable {
                mutableStateOf(Natives.isSelinuxHideEnabled())
            }
            val selinuxHideSummary = when (selinuxHideStatus) {
                "unsupported" -> stringResource(id = R.string.feature_status_unsupported_summary)
                "managed" -> stringResource(id = R.string.feature_status_managed_summary)
                "forced" -> stringResource(id = R.string.feature_status_forced_summary)
                else -> stringResource(id = R.string.settings_selinux_hide_summary)
            }
            SwitchItem(
                icon = Icons.Outlined.Policy,
                title = stringResource(id = R.string.settings_selinux_hide),
                summary = selinuxHideSummary,
                checked = isSelinuxHideEnabled,
                enabled = selinuxHideSupported,
                modifier = Modifier.fillMaxWidth(),
                colors = ListItemDefaults.colors(containerColor = Color.Transparent)
            ) { checked ->
                scope.launch(Dispatchers.IO) {
                    val prefsLocal = context.getSharedPreferences("settings", Context.MODE_PRIVATE)
                    val status = Natives.setSelinuxHideEnabled(checked)
                    execKsud("feature save", true)
                    prefsLocal.edit { putInt("selinux_hide_mode", if (checked) 0 else 2) }
                    isSelinuxHideEnabled = checked
                    when (status) {
                        0 -> {}
                        -OsConstants.EAGAIN -> {
                            withContext(Dispatchers.Main) {
                                Toast.makeText(
                                    context, R.string.settings_selinux_hide_reboot_required,
                                    Toast.LENGTH_LONG
                                ).show()
                            }
                        }

                        else -> {
                            withContext(Dispatchers.Main) {
                                Toast.makeText(
                                    context, context.getString(R.string.settings_selinux_hide_failed, status),
                                    Toast.LENGTH_LONG
                                ).show()
                            }
                        }
                    }
                }
            }

            var isAvcSpoofEnabled by rememberSaveable {
                mutableStateOf(Natives.isAvcSpoofEnabled())
            }
            val avcSpoofSummary = when (avcSpoofStatus) {
                "unsupported" -> stringResource(id = R.string.feature_status_unsupported_summary)
                "managed" -> stringResource(id = R.string.feature_status_managed_summary)
                "forced" -> stringResource(id = R.string.feature_status_forced_summary)
                else -> stringResource(id = R.string.settings_enable_avc_spoof_summary)
            }
            SwitchItem(
                icon = Icons.Outlined.Shield,
                title = stringResource(id = R.string.settings_enable_avc_spoof),
                summary = avcSpoofSummary,
                checked = isAvcSpoofEnabled,
                enabled = avcSpoofSupported,
                modifier = Modifier.fillMaxWidth(),
                colors = ListItemDefaults.colors(containerColor = Color.Transparent)
            ) { checked ->
                val prefsLocal = context.getSharedPreferences("settings", Context.MODE_PRIVATE)
                if (Natives.setAvcSpoofEnabled(checked)) {
                    execKsud("feature save", true)
                    prefsLocal.edit { putInt("avc_spoof_mode", if (checked) 0 else 2) }
                    isAvcSpoofEnabled = checked
                }
            }
        }
    }
}

@Composable
private fun SecurityCard(
    navigator: DestinationsNavigator,
    loadingDialog: LoadingDialogHandle
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val isGkiKernel = remember { getKernelVersion().isGKI() }
    var susfsAlreadySupported by remember { mutableStateOf(false) }
    var susfsGuardLkmLoaded by remember { mutableStateOf(false) }
    var susfsLoadInProgress by remember { mutableStateOf(false) }
    var showSusfsLoadSheet by remember { mutableStateOf(false) }
    var autoLoadSusfs by rememberSaveable { mutableStateOf(false) }
    var autoLoadStateLoaded by remember { mutableStateOf(false) }
    var autoLoadUpdating by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        autoLoadSusfs = runCatching { getSusfsAutoLoadEnabled() }.getOrDefault(false)
        autoLoadStateLoaded = true
    }
    LaunchedEffect(isGkiKernel) {
        if (isGkiKernel) {
            val state = withContext(Dispatchers.IO) {
                val supported = runCatching { getSuSFS().trim() == "Supported" }.getOrDefault(false)
                val lkmLoaded = runCatching { isSusfsGuardLkmLoaded() }.getOrDefault(false)
                supported to lkmLoaded
            }
            susfsAlreadySupported = state.first
            susfsGuardLkmLoaded = state.second
        }
    }

    val persistAutoLoad: (Boolean, String?) -> Unit = { enabled, kmi ->
        if (!autoLoadUpdating) {
            autoLoadUpdating = true
            scope.launch {
                val updated = withContext(Dispatchers.IO) {
                    runCatching { setSusfsAutoLoadEnabled(enabled, kmi) }.getOrDefault(false)
                }
                autoLoadUpdating = false
                if (updated) {
                    autoLoadSusfs = enabled
                    Toast.makeText(
                        context,
                        if (enabled) R.string.susfs_auto_load_enabled
                        else R.string.susfs_auto_load_disabled,
                        Toast.LENGTH_SHORT
                    ).show()
                } else {
                    Toast.makeText(context, R.string.susfs_auto_load_failed, Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    val selectAutoLoadKmiDialog = rememberSelectKmiDialog { selectedKmi ->
        if (selectedKmi != null) {
            persistAutoLoad(true, selectedKmi)
        }
    }
    val onAutoLoadChanged: (Boolean) -> Unit = { enabled ->
        if (enabled) {
            autoLoadUpdating = true
            scope.launch {
                val detectedKmi = withContext(Dispatchers.IO) {
                    runCatching { getCurrentKmi().trim() }
                        .getOrNull()
                        ?.takeIf { it.matches(Regex("[A-Za-z0-9._-]+")) }
                }
                autoLoadUpdating = false
                if (detectedKmi == null) {
                    showSusfsLoadSheet = false
                    selectAutoLoadKmiDialog.show()
                } else {
                    persistAutoLoad(true, detectedKmi)
                }
            }
        } else {
            persistAutoLoad(false, null)
        }
    }

    val startSusfsLoad: (String?) -> Unit = { selectedKmi ->
        susfsLoadInProgress = true
        scope.launch {
            val loaded = withContext(Dispatchers.IO) {
                runCatching { loadSusfsGuardLkm(selectedKmi) }.getOrDefault(false)
            }
            susfsLoadInProgress = false
            if (loaded) {
                susfsAlreadySupported = true
                susfsGuardLkmLoaded = true
            }
            showSusfsLoadSheet = false
            Toast.makeText(
                context,
                if (loaded) R.string.susfs_load_success else R.string.susfs_load_failed,
                Toast.LENGTH_LONG
            ).show()
        }
    }
    val selectSusfsKmiDialog = rememberSelectKmiDialog { selectedKmi ->
        selectedKmi?.let(startSusfsLoad)
    }
    val unloadSusfs: () -> Unit = {
        if (!susfsLoadInProgress) {
            susfsLoadInProgress = true
            scope.launch {
                val unloaded = withContext(Dispatchers.IO) {
                    runCatching { unloadSusfsGuardLkm() }.getOrDefault(false)
                }
                susfsLoadInProgress = false
                if (unloaded) {
                    susfsGuardLkmLoaded = false
                    susfsAlreadySupported = withContext(Dispatchers.IO) {
                        runCatching { getSuSFS().trim() == "Supported" }.getOrDefault(false)
                    }
                }
                showSusfsLoadSheet = false
                Toast.makeText(
                    context,
                    if (unloaded) R.string.susfs_unload_success else R.string.susfs_unload_failed,
                    Toast.LENGTH_LONG
                ).show()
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
            var isSelinuxPermissive by rememberSaveable {
                mutableStateOf(getSelinuxEnforce() == false)
            }

            SwitchItem(
                icon = Icons.Outlined.Security,
                title = stringResource(R.string.set_selinux),
                summary = stringResource(R.string.set_selinux_summary),
                checked = isSelinuxPermissive,
                modifier = Modifier.fillMaxWidth(),
                colors = ListItemDefaults.colors(containerColor = Color.Transparent)
            ) { checked ->
                val shouldEnforce = !checked
                if (setSelinuxEnforce(shouldEnforce)) {
                    isSelinuxPermissive = !shouldEnforce
                }
            }

            if (isGkiKernel) {
                ListItem(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(enabled = !susfsLoadInProgress) { showSusfsLoadSheet = true },
                    colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                    leadingContent = { Icon(Icons.Outlined.Memory, null) },
                    headlineContent = {
                        Text(
                            text = stringResource(R.string.susfs_load_action),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                    },
                    supportingContent = {
                        Text(stringResource(R.string.susfs_load_summary))
                    }
                )
            }

            ListItem(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { navigator.navigate(AppProfileTemplateScreenDestination) },
                colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                leadingContent = { Icon(Icons.Outlined.Fence, null) },
                headlineContent = {
                    Text(
                        text = stringResource(R.string.settings_profile_template),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                },
                supportingContent = {
                    Text(stringResource(R.string.settings_profile_template_summary))
                }
            )

            ListItem(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { navigator.navigate(BackupRestoreScreenDestination) },
                colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                leadingContent = { Icon(Icons.Outlined.Backup, null) },
                headlineContent = {
                    Text(
                        text = stringResource(R.string.backup_restore),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            )

            ListItem(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { navigator.navigate(DeveloperScreenDestination) },
                colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                leadingContent = { Icon(Icons.Outlined.DeveloperBoard, null) },
                headlineContent = {
                    Text(
                        text = stringResource(R.string.developer),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            )

            if (Natives.isLkmMode && !Natives.isLateLoadMode) {
                UninstallItem(
                    navigator = navigator,
                    withLoading = { loadingDialog.withLoading(it) },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }

    if (showSusfsLoadSheet) {
        SusfsLoadBottomSheet(
            loading = susfsLoadInProgress,
            susfsAlreadySupported = susfsAlreadySupported,
            autoLoadEnabled = autoLoadSusfs,
            autoLoadUpdating = autoLoadUpdating || !autoLoadStateLoaded,
            onAutoLoadChanged = onAutoLoadChanged,
            onDismiss = { showSusfsLoadSheet = false },
            onLoad = {
                if (susfsLoadInProgress) return@SusfsLoadBottomSheet
                susfsLoadInProgress = true
                scope.launch {
                    val kmi = runCatching { getCurrentKmi().trim() }.getOrDefault("")
                    if (kmi.isBlank()) {
                        susfsLoadInProgress = false
                        selectSusfsKmiDialog.show()
                    } else {
                        startSusfsLoad(null)
                    }
                }
            },
            onUnload = unloadSusfs,
            susfsGuardLkmLoaded = susfsGuardLkmLoaded
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SusfsLoadBottomSheet(
    loading: Boolean,
    susfsAlreadySupported: Boolean,
    autoLoadEnabled: Boolean,
    autoLoadUpdating: Boolean,
    onAutoLoadChanged: (Boolean) -> Unit,
    onDismiss: () -> Unit,
    onLoad: () -> Unit,
    onUnload: () -> Unit,
    susfsGuardLkmLoaded: Boolean
) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = stringResource(R.string.susfs_load_action),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = stringResource(R.string.susfs_load_summary),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            ListItem(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .toggleable(
                        value = autoLoadEnabled,
                        enabled = !autoLoadUpdating,
                        role = Role.Switch,
                        onValueChange = onAutoLoadChanged
                    ),
                colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                headlineContent = { Text(stringResource(R.string.susfs_auto_load)) },
                supportingContent = { Text(stringResource(R.string.susfs_auto_load_summary)) },
                trailingContent = {
                    Switch(
                        checked = autoLoadEnabled,
                        enabled = !autoLoadUpdating,
                        onCheckedChange = onAutoLoadChanged
                    )
                }
            )
            Button(
                modifier = Modifier
                    .fillMaxWidth()
                    .alpha(if (susfsAlreadySupported && !susfsGuardLkmLoaded) 0.55f else 1f),
                enabled = !loading && (susfsGuardLkmLoaded || !susfsAlreadySupported),
                onClick = if (susfsGuardLkmLoaded) onUnload else onLoad
            ) {
                Text(
                    stringResource(
                        when {
                            loading && susfsGuardLkmLoaded -> R.string.susfs_unload_in_progress
                            loading -> R.string.susfs_load_in_progress
                            susfsGuardLkmLoaded -> R.string.susfs_unload_button
                            susfsAlreadySupported -> R.string.susfs_builtin_loaded
                            else -> R.string.susfs_load_button
                        }
                    )
                )
            }
        }
    }
}

@Composable
private fun AppSettingsCard(
    navigator: DestinationsNavigator,
    prefs: android.content.SharedPreferences,
    aboutDialog: DialogHandle,
    exportBugreportLauncher: androidx.activity.result.ActivityResultLauncher<String>,
    loadingDialog: LoadingDialogHandle,
    scope: kotlinx.coroutines.CoroutineScope,
    context: Context,
    isUnrooted: Boolean
) {
    LiquidGlassCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
    ) {
        Column(
            modifier = Modifier.padding(vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            var checkUpdate by rememberSaveable {
                mutableStateOf(prefs.getBoolean("check_update", true))
            }

            SwitchItem(
                icon = Icons.Outlined.Update,
                title = stringResource(R.string.settings_check_update),
                summary = stringResource(R.string.settings_check_update_summary),
                checked = checkUpdate,
                modifier = Modifier.fillMaxWidth(),
                colors = ListItemDefaults.colors(containerColor = Color.Transparent)
            ) {
                prefs.edit { putBoolean("check_update", it) }
                checkUpdate = it
            }

            var requireBiometric by rememberSaveable {
                mutableStateOf(prefs.getBoolean("enable_biometric_lock", false))
            }
            var appLockTimeout by rememberSaveable {
                mutableStateOf(prefs.getLong("app_lock_timeout", 60000L))
            }
            var showTimeoutMenu by remember { mutableStateOf(false) }

            val timeoutOptions = remember {
                listOf(
                    0L to R.string.settings_app_lock_timeout_immediate,
                    60000L to R.string.settings_app_lock_timeout_1m,
                    300000L to R.string.settings_app_lock_timeout_5m
                )
            }

            val timeoutLabelRes = timeoutOptions.find { it.first == appLockTimeout }?.second
                ?: R.string.settings_app_lock_timeout_1m
            val timeoutLabel = stringResource(timeoutLabelRes)
            val onRequireBiometricChange: (Boolean) -> Unit = { newValue ->
                if (newValue && !(context.getSystemService(Context.KEYGUARD_SERVICE) as android.app.KeyguardManager).isDeviceSecure) {
                    Toast.makeText(context, context.getString(R.string.settings_app_lock_no_credential), Toast.LENGTH_SHORT).show()
                } else {
                    requireBiometric = newValue
                    prefs.edit { putBoolean("enable_biometric_lock", newValue) }
                }
            }

            ListItem(
                modifier = Modifier
                    .fillMaxWidth()
                    .toggleable(
                        value = requireBiometric,
                        role = Role.Switch,
                        onValueChange = onRequireBiometricChange
                    ),
                    colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                    leadingContent = {
                        Icon(
                            Icons.Outlined.Lock,
                            null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    },
                    headlineContent = {
                        Text(
                            text = stringResource(R.string.settings_app_lock),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                    },
                    supportingContent = {
                        Column(modifier = Modifier.animateContentSize()) {
                            Text(
                                text = stringResource(R.string.settings_app_lock_summary),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (requireBiometric) {
                                Box {
                                    Text(
                                        text = "${stringResource(R.string.settings_app_lock_timeout)}: $timeoutLabel",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.secondary,
                                        modifier = Modifier
                                            .padding(top = 4.dp)
                                            .clickable { showTimeoutMenu = true }
                                            .padding(vertical = 4.dp)
                                    )
                                    DropdownMenu(
                                        expanded = showTimeoutMenu,
                                        onDismissRequest = { showTimeoutMenu = false }
                                    ) {
                                        timeoutOptions.forEach { (time, stringRes) ->
                                            DropdownMenuItem(
                                                text = { Text(stringResource(stringRes)) },
                                                trailingIcon = {
                                                    Icon(
                                                        imageVector = if (appLockTimeout == time) Icons.Outlined.RadioButtonChecked else Icons.Outlined.RadioButtonUnchecked,
                                                        contentDescription = null,
                                                        tint = if (appLockTimeout == time) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                },
                                                onClick = {
                                                    appLockTimeout = time
                                                    prefs.edit { putLong("app_lock_timeout", time) }
                                                    showTimeoutMenu = false
                                                }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    },
                    trailingContent = {
                        LiquidSwitch(
                            checked = requireBiometric,
                            onCheckedChange = onRequireBiometricChange
                        )
                    }
                )


            ListItem(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { navigator.navigate(CustomizationScreenDestination) },
                colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                leadingContent = { Icon(Icons.Outlined.Palette, null) },
                headlineContent = {
                    Text(
                        text = stringResource(R.string.customization),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            )

            var showBottomsheet by remember { mutableStateOf(false) }

            ListItem(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { showBottomsheet = true },
                colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                leadingContent = { Icon(Icons.Outlined.BugReport, null) },
                headlineContent = {
                        Text(
                            text = stringResource(
                                if (isUnrooted) R.string.export_log_unrooted else R.string.export_log
                            ),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                }
            )

            if (showBottomsheet) {
                ExportLogBottomSheet(
                    onDismiss = { showBottomsheet = false },
                    onSave = {
                        val formatter = DateTimeFormatter.ofPattern("yyyy-MM-dd_HH_mm")
                        val current = LocalDateTime.now().format(formatter)
                        exportBugreportLauncher.launch("KernelSU_Next_bugreport_${current}.tar.gz")
                        showBottomsheet = false
                    },
                    onShare = {
                        scope.launch {
                            val bugreport = loadingDialog.withLoading {
                                withContext(Dispatchers.IO) {
                                    if (isUnrooted) {
                                        getBugreportFileUnrooted(context)
                                    } else {
                                        getBugreportFile(context)
                                    }
                                }
                            }
                            val uri: Uri = FileProvider.getUriForFile(
                                context,
                                "${BuildConfig.APPLICATION_ID}.fileprovider",
                                bugreport
                            )
                            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                putExtra(Intent.EXTRA_STREAM, uri)
                                setDataAndType(uri, "application/gzip")
                                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                            }
                            context.startActivity(
                                Intent.createChooser(shareIntent, context.getString(R.string.send_log))
                            )
                        }
                        showBottomsheet = false
                    }
                )
            }

            ListItem(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { aboutDialog.show() },
                colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                leadingContent = { Icon(Icons.Outlined.ContactPage, null) },
                headlineContent = {
                    Text(
                        text = stringResource(R.string.about),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ExportLogBottomSheet(
    onDismiss: () -> Unit,
    onSave: () -> Unit,
    onShare: () -> Unit
) {
    val glassEnabled = LocalLiquidGlassEnabled.current
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = if (glassEnabled) {
            MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.90f)
        } else {
            BottomSheetDefaults.ContainerColor
        },
        content = {
            Row(
                modifier = Modifier
                    .padding(16.dp)
                    .align(Alignment.CenterHorizontally)
            ) {
                Box {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        IconButton(
                            onClick = onSave,
                            modifier = Modifier.size(56.dp).clip(RoundedCornerShape(10.dp))
                        ) {
                            Icon(Icons.Outlined.Save, contentDescription = null)
                        }
                        Text(
                            text = stringResource(id = R.string.save_log),
                            modifier = Modifier.padding(top = 16.dp),
                            textAlign = TextAlign.Center.also {
                                LineHeightStyle(
                                    alignment = LineHeightStyle.Alignment.Center,
                                    trim = LineHeightStyle.Trim.None
                                )
                            }
                        )
                    }
                }
                Box {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        IconButton(
                            onClick = onShare,
                            modifier = Modifier.size(56.dp).clip(RoundedCornerShape(10.dp))
                        ) {
                            Icon(Icons.Outlined.Share, contentDescription = null)
                        }
                        Text(
                            text = stringResource(id = R.string.send_log),
                            modifier = Modifier.padding(top = 16.dp),
                            textAlign = TextAlign.Center.also {
                                LineHeightStyle(
                                    alignment = LineHeightStyle.Alignment.Center,
                                    trim = LineHeightStyle.Trim.None
                                )
                            }
                        )
                    }
                }
            }
        }
    )
}

@Composable
fun UninstallItem(
    navigator: DestinationsNavigator,
    withLoading: suspend (suspend () -> Unit) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val uninstallConfirmDialog = rememberConfirmDialog()
    val showTodo = {
        Toast.makeText(context, context.getString(R.string.feature_not_implemented), Toast.LENGTH_SHORT).show()
    }
    val uninstallDialog = rememberUninstallDialog { uninstallType ->
        scope.launch {
            val result = uninstallConfirmDialog.awaitConfirm(
                title = context.getString(uninstallType.title),
                content = context.getString(uninstallType.message)
            )
            if (result == ConfirmResult.Confirmed) {
                withLoading {
                    when (uninstallType) {
                        UninstallType.TEMPORARY -> showTodo()
                        UninstallType.PERMANENT -> navigator.navigate(
                            FlashScreenDestination(FlashIt.FlashUninstall)
                        )

                        UninstallType.RESTORE_STOCK_IMAGE -> navigator.navigate(
                            FlashScreenDestination(FlashIt.FlashRestore)
                        )

                        UninstallType.NONE -> Unit
                    }
                }
            }
        }
    }
    val uninstall = stringResource(id = R.string.settings_uninstall)
    ListItem(
        modifier = modifier.clickable { uninstallDialog.show() },
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        leadingContent = { Icon(Icons.Outlined.Delete, uninstall) },
        headlineContent = {
            Text(
                text = uninstall,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
        }
    )
}

enum class UninstallType(val title: Int, val message: Int, val icon: ImageVector) {
    TEMPORARY(
        R.string.settings_uninstall_temporary,
        R.string.settings_uninstall_temporary_message,
        Icons.Outlined.Delete
    ),
    PERMANENT(
        R.string.settings_uninstall_permanent,
        R.string.settings_uninstall_permanent_message,
        Icons.Outlined.DeleteForever
    ),
    RESTORE_STOCK_IMAGE(
        R.string.settings_restore_stock_image,
        R.string.settings_restore_stock_image_message,
        Icons.AutoMirrored.Outlined.Undo
    ),
    NONE(0, 0, Icons.Outlined.Delete)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun rememberUninstallDialog(onSelected: (UninstallType) -> Unit): DialogHandle {
    return rememberCustomDialog { dismiss ->
        val options = listOf(
            // UninstallType.TEMPORARY,
            UninstallType.PERMANENT,
            UninstallType.RESTORE_STOCK_IMAGE
        )
        val listOptions = options.map {
            ListOption(
                titleText = stringResource(it.title),
                subtitleText = if (it.message != 0) stringResource(it.message) else null,
                icon = IconSource(it.icon)
            )
        }

        var selection = UninstallType.NONE
        ListDialog(
            state = rememberUseCaseState(visible = true, onFinishedRequest = {
                if (selection != UninstallType.NONE) {
                    onSelected(selection)
                }
            }, onCloseRequest = {
                dismiss()
            }),
            header = Header.Default(title = stringResource(R.string.settings_uninstall)),
            selection = ListSelection.Single(
                showRadioButtons = false,
                options = listOptions,
            ) { index, _ ->
                selection = options[index]
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TopBar(
    scrollBehavior: TopAppBarScrollBehavior? = null,
) {
    TopAppBar(
        title = {
            Text(
                text = stringResource(R.string.settings),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
            )
        },
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = Color.Transparent,
            scrolledContainerColor = Color.Transparent
        ),
        windowInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal),
        scrollBehavior = scrollBehavior
    )
}

@Preview
@Composable
private fun SettingsPreview() {
    SettingScreen(EmptyDestinationsNavigator)
}
