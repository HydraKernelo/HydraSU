package com.rifsxd.ksunext.ui.screen

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.ramcosta.composedestinations.annotation.Destination
import com.ramcosta.composedestinations.annotation.RootGraph
import com.ramcosta.composedestinations.navigation.DestinationsNavigator
import com.rifsxd.ksunext.Natives
import com.rifsxd.ksunext.ParasiteService
import com.rifsxd.ksunext.ui.LocalNavBarEnabled
import com.rifsxd.ksunext.ui.LocalScrollState
import com.rifsxd.ksunext.ui.component.SwitchItem
import com.rifsxd.ksunext.ui.liquid.LiquidButton
import com.rifsxd.ksunext.ui.liquid.LiquidGlassCard
import com.rifsxd.ksunext.ui.liquid.LiquidTonalButton
import com.rifsxd.ksunext.ui.liquid.LiquidTopBarContainer
import com.rifsxd.ksunext.ui.liquid.liquidBackdropSource
import com.rifsxd.ksunext.ui.liquid.rememberLiquidBackdrop
import com.rifsxd.ksunext.ui.rememberScrollConnection
import com.rifsxd.ksunext.ui.util.HydraSusfsStatus
import com.rifsxd.ksunext.ui.util.addSusfsMap
import com.rifsxd.ksunext.ui.util.addSusfsPath
import com.rifsxd.ksunext.ui.util.applySusfsAutoAdapt
import com.rifsxd.ksunext.ui.util.applySusfsStealth
import com.rifsxd.ksunext.ui.util.clearSusfsCmdline
import com.rifsxd.ksunext.ui.util.generateAutoSusfsCmdline
import com.rifsxd.ksunext.ui.util.getHydraSusfsStatus
import com.rifsxd.ksunext.ui.util.removeSusfsMap
import com.rifsxd.ksunext.ui.util.removeSusfsPath
import com.rifsxd.ksunext.ui.util.setSusfsAutoAdapt
import com.rifsxd.ksunext.ui.util.setSusfsAvcSpoof
import com.rifsxd.ksunext.ui.util.setSusfsCmdline
import com.rifsxd.ksunext.ui.util.setSusfsHideMounts
import com.rifsxd.ksunext.ui.util.setSusfsLogEnabled
import com.rifsxd.ksunext.ui.util.setSusfsSyncProps
import com.topjohnwu.superuser.Shell
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class)
@Destination<RootGraph>
@Composable
fun HydraFeatureScreen(navigator: DestinationsNavigator) {
    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior(rememberTopAppBarState())
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val ksuVersion = if (Natives.isManager) Natives.version else null

    val scrollState = LocalScrollState.current
    val navBarEnabled = LocalNavBarEnabled.current
    val isNavBarHidden = (scrollState?.isScrollingDown?.value ?: false) || (navBarEnabled?.value == false)
    val navBarPadding =
        WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding() + if (isNavBarHidden) 0.dp else 96.dp

    val bottomBarScrollConnection = if (scrollState != null) {
        rememberScrollConnection(
            isScrollingDown = scrollState.isScrollingDown,
            scrollOffset = scrollState.scrollOffset,
            previousScrollOffset = scrollState.previousScrollOffset,
            threshold = 30f
        )
    } else null

    val bodyBackdrop = rememberLiquidBackdrop()
    var stealthRefreshTick by remember { mutableIntStateOf(0) }
    var showStealthDiagnostics by remember { mutableStateOf(false) }
    var showUltWizard by remember { mutableStateOf(false) }
    var showSelinuxPrompt by remember { mutableStateOf(false) }
    var showQuietDialog by remember { mutableStateOf(false) }
    var showAuditDialog by remember { mutableStateOf(false) }
    var showDisguiseDialog by remember { mutableStateOf(false) }

    Scaffold(
        containerColor = Color.Transparent,
        topBar = {
            LiquidTopBarContainer(bodyBackdrop = bodyBackdrop) {
                TopAppBar(
                    title = {
                        Text(
                            text = "Hydra 特色功能",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Black,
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
        },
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

                    HydraKernelStealthCard(
                        stealthRefreshTick = stealthRefreshTick,
                        onStealthStateChanged = { stealthRefreshTick++ },
                        onPromptSelinuxFix = { showSelinuxPrompt = true },
                    )

                    HydraSusfsStealthCard(
                        stealthRefreshTick = stealthRefreshTick,
                        onStealthStateChanged = { stealthRefreshTick++ },
                    )

                    HydraConsoleModeCard(
                        stealthRefreshTick = stealthRefreshTick,
                        onStealthStateChanged = { stealthRefreshTick++ },
                        onOpenUltWizard = { showUltWizard = true },
                    )
                } else {
                    LiquidGlassCard(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(22.dp),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(20.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "未检测到活跃 LKM 内核驱动",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                text = "请先在主页安装并重启激活 HydraSU 内核模块，随后可使用 0 秒内核隐匿、路径隐藏与双模式浏览器控制台；桌面伪装仍可独立配置。",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }

                HydraAppearanceCard(
                    stealthRefreshTick = stealthRefreshTick,
                    onStealthStateChanged = { stealthRefreshTick++ },
                    onOpenDisguisePicker = { showDisguiseDialog = true },
                )

                if (ksuVersion != null) {
                    HydraCommunityPresetsCard(
                        onStealthStateChanged = { stealthRefreshTick++ },
                    )
                }

                HydraKpmBetaCard(
                    stealthRefreshTick = stealthRefreshTick,
                    onStateChanged = { stealthRefreshTick++ },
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
private fun HydraKernelStealthCard(
    stealthRefreshTick: Int,
    onStealthStateChanged: () -> Unit,
    onPromptSelinuxFix: () -> Unit,
) {
    val stealthCtx = LocalContext.current
    val scope = rememberCoroutineScope()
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

    LiquidGlassCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
    ) {
        Column(
            modifier = Modifier.padding(vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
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

                if (!unameLoaded) {
                    Text(
                        text = "配置读取中…",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

private const val VERIFIED_BOOT_GREEN_CMDLINE =
    "androidboot.verifiedbootstate=green androidboot.vbmeta.device_state=locked androidboot.flash.locked=1 androidboot.warranty_bit=0"

@Composable
private fun HydraSusfsStealthCard(
    stealthRefreshTick: Int,
    onStealthStateChanged: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var status by remember { mutableStateOf(HydraSusfsStatus()) }
    var loaded by rememberSaveable { mutableStateOf(false) }
    var hideMounts by rememberSaveable { mutableStateOf(false) }
    var avcSpoof by rememberSaveable { mutableStateOf(false) }
    var susfsLog by rememberSaveable { mutableStateOf(false) }
    var syncProps by rememberSaveable { mutableStateOf(false) }
    var autoAdapt by rememberSaveable { mutableStateOf(false) }
    var cmdlineInput by rememberSaveable { mutableStateOf("") }
    var pathInput by rememberSaveable { mutableStateOf("") }
    var pathLoopMode by rememberSaveable { mutableStateOf(false) }
    var mapInput by rememberSaveable { mutableStateOf("") }

    LaunchedEffect(Unit, stealthRefreshTick) {
        val snap = runCatching { getHydraSusfsStatus() }.getOrDefault(HydraSusfsStatus())
        status = snap
        hideMounts = snap.hideMounts
        avcSpoof = snap.avcSpoof
        susfsLog = snap.logEnabled
        syncProps = snap.syncProps
        autoAdapt = snap.autoAdapt
        if (!loaded || snap.cmdline.isNotEmpty()) {
            cmdlineInput = snap.cmdline
        }
        loaded = true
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
                        text = "SUSFS 内核隐蔽引擎",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = if (status.supported) {
                            "状态: 已激活 (${status.version.ifBlank { "GKI-LKM" }}) · 启动自动重放配置"
                        } else {
                            "状态: 未检测到 SUSFS 模块（规则可预先保存，加载后自动下发）"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Spacer(Modifier.width(8.dp))
                LiquidTonalButton(
                    onClick = {
                        scope.launch(Dispatchers.IO) {
                            val ok = applySusfsStealth()
                            val refreshed = runCatching { getHydraSusfsStatus() }.getOrDefault(status)
                            withContext(Dispatchers.Main) {
                                status = refreshed
                                Toast.makeText(
                                    context,
                                    if (ok) "已向内核重新下发 SUSFS 隐蔽规则" else "当前内核未激活 SUSFS，无法立即下发",
                                    Toast.LENGTH_SHORT
                                ).show()
                                onStealthStateChanged()
                            }
                        }
                    }
                ) { Text("重应用") }
            }

            SwitchItem(
                icon = Icons.Outlined.Layers,
                title = "非 SU 进程隐藏可疑挂载",
                summary = "对应 SUSFS HIDE_SUS_MNTS_FOR_NON_SU_PROCS · 对普通应用隐藏模块挂载点",
                checked = hideMounts,
                modifier = Modifier.fillMaxWidth(),
                colors = ListItemDefaults.colors(containerColor = Color.Transparent)
            ) { checked ->
                scope.launch(Dispatchers.IO) {
                    val ok = setSusfsHideMounts(checked)
                    val refreshed = runCatching { getHydraSusfsStatus() }.getOrDefault(status)
                    withContext(Dispatchers.Main) {
                        status = refreshed
                        if (ok) hideMounts = checked
                        Toast.makeText(
                            context,
                            if (ok) "挂载隐藏已保存" else "更新挂载隐藏失败",
                            Toast.LENGTH_SHORT
                        ).show()
                        onStealthStateChanged()
                    }
                }
            }

            SwitchItem(
                icon = Icons.Outlined.LocalPolice,
                title = "SUSFS AVC 日志伪装",
                summary = "配合 SELinux 隐匿，屏蔽非授权环境扫描的 AVC 审计记录",
                checked = avcSpoof,
                modifier = Modifier.fillMaxWidth(),
                colors = ListItemDefaults.colors(containerColor = Color.Transparent)
            ) { checked ->
                scope.launch(Dispatchers.IO) {
                    val ok = setSusfsAvcSpoof(checked)
                    val refreshed = runCatching { getHydraSusfsStatus() }.getOrDefault(status)
                    withContext(Dispatchers.Main) {
                        status = refreshed
                        if (ok) avcSpoof = checked
                        Toast.makeText(
                            context,
                            if (ok) "AVC 日志伪装已保存" else "更新 AVC 日志伪装失败",
                            Toast.LENGTH_SHORT
                        ).show()
                        onStealthStateChanged()
                    }
                }
            }

            SwitchItem(
                icon = Icons.Outlined.BugReport,
                title = "SUSFS 内核调试日志",
                summary = "日常隐蔽建议保持关闭，排查规则生效情况时再开启",
                checked = susfsLog,
                modifier = Modifier.fillMaxWidth(),
                colors = ListItemDefaults.colors(containerColor = Color.Transparent)
            ) { checked ->
                scope.launch(Dispatchers.IO) {
                    val ok = setSusfsLogEnabled(checked)
                    val refreshed = runCatching { getHydraSusfsStatus() }.getOrDefault(status)
                    withContext(Dispatchers.Main) {
                        status = refreshed
                        if (ok) susfsLog = checked
                        Toast.makeText(
                            context,
                            if (ok) "SUSFS 日志开关已更新" else "更新 SUSFS 日志开关失败",
                            Toast.LENGTH_SHORT
                        ).show()
                        onStealthStateChanged()
                    }
                }
            }

            SwitchItem(
                icon = Icons.Outlined.VerifiedUser,
                title = "属性与内核一致性联锁",
                summary = "联动 resetprop 自动修正 ro.boot.* Verified Boot 属性，防止前后端不一致",
                checked = syncProps,
                modifier = Modifier.fillMaxWidth(),
                colors = ListItemDefaults.colors(containerColor = Color.Transparent)
            ) { checked ->
                scope.launch(Dispatchers.IO) {
                    val ok = setSusfsSyncProps(checked)
                    val refreshed = runCatching { getHydraSusfsStatus() }.getOrDefault(status)
                    withContext(Dispatchers.Main) {
                        status = refreshed
                        if (ok) syncProps = checked
                        Toast.makeText(
                            context,
                            if (ok) "属性联锁配置已保存并同步" else "更新属性联锁失败",
                            Toast.LENGTH_SHORT
                        ).show()
                        onStealthStateChanged()
                    }
                }
            }

            SwitchItem(
                icon = Icons.Outlined.AutoAwesome,
                title = "模块隐蔽自动适配",
                summary = "扫描已启用模块的 zygisk/*.so 与 hydra_stealth.conf，禁用或卸载自动清理（托管: ${status.autoPaths.size} 路径 / ${status.autoMaps.size} Map）",
                checked = autoAdapt,
                modifier = Modifier.fillMaxWidth(),
                colors = ListItemDefaults.colors(containerColor = Color.Transparent)
            ) { checked ->
                scope.launch(Dispatchers.IO) {
                    val ok = setSusfsAutoAdapt(checked)
                    val refreshed = runCatching { getHydraSusfsStatus() }.getOrDefault(status)
                    withContext(Dispatchers.Main) {
                        status = refreshed
                        if (ok) autoAdapt = checked
                        Toast.makeText(
                            context,
                            if (ok) "模块自动适配已更新" else "更新模块自动适配失败",
                            Toast.LENGTH_SHORT
                        ).show()
                        onStealthStateChanged()
                    }
                }
            }

            if (status.conflicts.isNotEmpty()) {
                Text(
                    text = "模块冲突提示: ${status.conflicts.joinToString("; ")}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                LiquidTonalButton(
                    onClick = {
                        scope.launch(Dispatchers.IO) {
                            val ok = applySusfsAutoAdapt()
                            val refreshed = runCatching { getHydraSusfsStatus() }.getOrDefault(status)
                            withContext(Dispatchers.Main) {
                                status = refreshed
                                Toast.makeText(
                                    context,
                                    if (ok) "已扫描并更新托管隐蔽规则 (${refreshed.autoPaths.size} 路径 / ${refreshed.autoMaps.size} Map)" else "模块扫描失败",
                                    Toast.LENGTH_SHORT
                                ).show()
                                onStealthStateChanged()
                            }
                        }
                    }
                ) { Text("立即扫描模块") }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = cmdlineInput,
                    onValueChange = { cmdlineInput = it },
                    label = { Text("Bootconfig / Cmdline 伪装参数") },
                    singleLine = false,
                    maxLines = 3,
                    shape = RoundedCornerShape(6.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    LiquidButton(
                        onClick = {
                            scope.launch(Dispatchers.IO) {
                                val text = cmdlineInput.trim()
                                val ok = if (text.isNotEmpty()) setSusfsCmdline(text) else clearSusfsCmdline()
                                val refreshed = runCatching { getHydraSusfsStatus() }.getOrDefault(status)
                                withContext(Dispatchers.Main) {
                                    status = refreshed
                                    Toast.makeText(
                                        context,
                                        if (ok) "Cmdline 伪装配置已保存并同步" else "Cmdline 配置写入失败",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                    onStealthStateChanged()
                                }
                            }
                        }
                    ) { Text("应用伪装") }
                    LiquidTonalButton(
                        onClick = {
                            scope.launch(Dispatchers.IO) {
                                val generated = generateAutoSusfsCmdline(apply = true)
                                val refreshed = runCatching { getHydraSusfsStatus() }.getOrDefault(status)
                                withContext(Dispatchers.Main) {
                                    status = refreshed
                                    if (generated.isNotEmpty()) cmdlineInput = generated
                                    Toast.makeText(
                                        context,
                                        if (generated.isNotEmpty()) "已基于本机参数生成并同步绿色启动伪装" else "读取本机 /proc/cmdline 失败",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                    onStealthStateChanged()
                                }
                            }
                        }
                    ) { Text("自动生成") }
                    LiquidTonalButton(
                        onClick = { cmdlineInput = VERIFIED_BOOT_GREEN_CMDLINE }
                    ) { Text("预设") }
                    LiquidTonalButton(
                        onClick = {
                            scope.launch(Dispatchers.IO) {
                                val ok = clearSusfsCmdline()
                                val refreshed = runCatching { getHydraSusfsStatus() }.getOrDefault(status)
                                withContext(Dispatchers.Main) {
                                    status = refreshed
                                    if (ok) cmdlineInput = ""
                                    Toast.makeText(
                                        context,
                                        if (ok) "已清除 Cmdline 伪装" else "清除失败",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                    onStealthStateChanged()
                                }
                            }
                        }
                    ) { Text("清除") }
                }

                Spacer(Modifier.height(4.dp))

                OutlinedTextField(
                    value = pathInput,
                    onValueChange = { pathInput = it },
                    label = { Text("自定义隐藏路径（sus_path，如 /data/adb/modules/xxx）") },
                    singleLine = true,
                    shape = RoundedCornerShape(6.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    LiquidButton(
                        onClick = {
                            val target = pathInput.trim()
                            if (target.isEmpty()) return@LiquidButton
                            scope.launch(Dispatchers.IO) {
                                val ok = addSusfsPath(target, pathLoopMode)
                                val refreshed = runCatching { getHydraSusfsStatus() }.getOrDefault(status)
                                withContext(Dispatchers.Main) {
                                    status = refreshed
                                    if (ok) pathInput = ""
                                    Toast.makeText(
                                        context,
                                        if (ok) "隐藏路径已加入并同步" else "添加隐藏路径失败",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                    onStealthStateChanged()
                                }
                            }
                        }
                    ) { Text("加入路径") }
                    FilterChip(
                        selected = pathLoopMode,
                        onClick = { pathLoopMode = !pathLoopMode },
                        label = { Text("循环模式 (loop)") }
                    )
                }

                status.paths.forEach { entry ->
                    val rawPath = entry.removePrefix("loop:")
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = if (entry.startsWith("loop:")) "$rawPath [loop]" else rawPath,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(
                            onClick = {
                                scope.launch(Dispatchers.IO) {
                                    val ok = removeSusfsPath(rawPath)
                                    val refreshed = runCatching { getHydraSusfsStatus() }.getOrDefault(status)
                                    withContext(Dispatchers.Main) {
                                        status = refreshed
                                        Toast.makeText(
                                            context,
                                            if (ok) "已从持久化列表移除（重启生效）" else "移除失败",
                                            Toast.LENGTH_SHORT
                                        ).show()
                                        onStealthStateChanged()
                                    }
                                }
                            }
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Delete,
                                contentDescription = "移除路径",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                Spacer(Modifier.height(4.dp))

                OutlinedTextField(
                    value = mapInput,
                    onValueChange = { mapInput = it },
                    label = { Text("自定义隐藏内存映射（sus_map，如 /data/local/tmp/libxxx.so）") },
                    singleLine = true,
                    shape = RoundedCornerShape(6.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                LiquidTonalButton(
                    onClick = {
                        val target = mapInput.trim()
                        if (target.isEmpty()) return@LiquidTonalButton
                        scope.launch(Dispatchers.IO) {
                            val ok = addSusfsMap(target)
                            val refreshed = runCatching { getHydraSusfsStatus() }.getOrDefault(status)
                            withContext(Dispatchers.Main) {
                                status = refreshed
                                if (ok) mapInput = ""
                                Toast.makeText(
                                    context,
                                    if (ok) "内存映射隐藏已加入并同步" else "添加内存映射隐藏失败",
                                    Toast.LENGTH_SHORT
                                ).show()
                                onStealthStateChanged()
                            }
                        }
                    }
                ) { Text("加入 Map 隐藏") }

                status.maps.forEach { entry ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = entry,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(
                            onClick = {
                                scope.launch(Dispatchers.IO) {
                                    val ok = removeSusfsMap(entry)
                                    val refreshed = runCatching { getHydraSusfsStatus() }.getOrDefault(status)
                                    withContext(Dispatchers.Main) {
                                        status = refreshed
                                        Toast.makeText(
                                            context,
                                            if (ok) "已从持久化列表移除（重启生效）" else "移除失败",
                                            Toast.LENGTH_SHORT
                                        ).show()
                                        onStealthStateChanged()
                                    }
                                }
                            }
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Delete,
                                contentDescription = "移除 Map",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HydraConsoleModeCard(
    stealthRefreshTick: Int,
    onStealthStateChanged: () -> Unit,
    onOpenUltWizard: () -> Unit,
) {
    val parasiteCtx = LocalContext.current
    val scope = rememberCoroutineScope()
    val ultPrefs = remember { parasiteCtx.getSharedPreferences("ultstealth", Context.MODE_PRIVATE) }

    var parasiteEnabled by rememberSaveable {
        mutableStateOf(
            parasiteCtx.getSharedPreferences("parasite", Context.MODE_PRIVATE).getBoolean("enabled", true)
        )
    }
    var ultOn by rememberSaveable { mutableStateOf(ultPrefs.getBoolean("enabled", false)) }
    var hydraToken by rememberSaveable { mutableStateOf("") }

    LaunchedEffect(stealthRefreshTick) {
        parasiteEnabled = parasiteCtx.getSharedPreferences("parasite", Context.MODE_PRIVATE).getBoolean("enabled", true)
        ultOn = ultPrefs.getBoolean("enabled", false)
        withContext(Dispatchers.IO) {
            hydraToken = Shell.cmd("cat /data/adb/hydra/token 2>/dev/null").exec().out.joinToString("").trim()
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
            SwitchItem(
                icon = Icons.Outlined.Language,
                title = "寄生工作台 (PWA 控制台)",
                summary = "浏览器访问 http://127.0.0.1:38214 · 关闭将停止本地服务",
                checked = parasiteEnabled,
                modifier = Modifier.fillMaxWidth(),
                colors = ListItemDefaults.colors(containerColor = Color.Transparent)
            ) {
                if (it && ultPrefs.getBoolean("enabled", false)) {
                    Toast.makeText(parasiteCtx, "「极致隐藏」开启中，二者不可同时使用；请先关闭极致隐藏", Toast.LENGTH_LONG).show()
                    return@SwitchItem
                }
                parasiteCtx.getSharedPreferences("parasite", Context.MODE_PRIVATE).edit().putBoolean("enabled", it).apply()
                parasiteEnabled = it
                if (it) {
                    scope.launch(Dispatchers.IO) { writeHydraUltMode(false) }
                    val si = Intent(parasiteCtx, ParasiteService::class.java)
                    if (android.os.Build.VERSION.SDK_INT >= 26) {
                        parasiteCtx.startForegroundService(si)
                    } else {
                        parasiteCtx.startService(si)
                    }
                    Toast.makeText(parasiteCtx, "寄生工作台已启动", Toast.LENGTH_SHORT).show()
                } else {
                    parasiteCtx.stopService(Intent(parasiteCtx, ParasiteService::class.java))
                    Toast.makeText(parasiteCtx, "寄生工作台已停止", Toast.LENGTH_SHORT).show()
                }
                onStealthStateChanged()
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

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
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
                            val cb = parasiteCtx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            cb.setPrimaryClip(ClipData.newPlainText("hydra_url", full))
                            Toast.makeText(parasiteCtx, "完整地址已复制，粘贴到浏览器打开", Toast.LENGTH_LONG).show()
                        },
                    ) { Text("复制完整地址") }
                    LiquidTonalButton(
                        onClick = {
                            try {
                                val full = "http://127.0.0.1:38214/" + hydraToken + "/"
                                parasiteCtx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(full)))
                            } catch (_: Exception) {
                                Toast.makeText(parasiteCtx, "没有可用浏览器", Toast.LENGTH_SHORT).show()
                            }
                        },
                    ) { Text("在浏览器打开控制台") }
                }
            }
        }
    }
}

@Composable
private fun HydraAppearanceCard(
    stealthRefreshTick: Int,
    onStealthStateChanged: () -> Unit,
    onOpenDisguisePicker: () -> Unit,
) {
    val stealthCtx = LocalContext.current
    val stealthPrefs = remember { stealthCtx.getSharedPreferences("stealth", Context.MODE_PRIVATE) }
    var disguiseMode by rememberSaveable { mutableIntStateOf(getDisguiseMode(stealthCtx)) }
    var iconHidden by rememberSaveable { mutableStateOf(stealthPrefs.getBoolean("noicon", false)) }

    LaunchedEffect(stealthRefreshTick) {
        disguiseMode = getDisguiseMode(stealthCtx)
        iconHidden = stealthPrefs.getBoolean("noicon", false)
    }

    val disguiseLabel = HYDRA_DISGUISE_OPTIONS.firstOrNull { it.mode == disguiseMode }?.label ?: "HydraSU 原版"

    LiquidGlassCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
    ) {
        Column(
            modifier = Modifier.padding(vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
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
        }
    }
}
