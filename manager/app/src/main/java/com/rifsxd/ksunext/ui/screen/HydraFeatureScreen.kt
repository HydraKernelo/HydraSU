package com.rifsxd.ksunext.ui.screen

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ramcosta.composedestinations.annotation.Destination
import com.ramcosta.composedestinations.annotation.RootGraph
import com.ramcosta.composedestinations.generated.destinations.BackupRestoreScreenDestination
import com.ramcosta.composedestinations.navigation.DestinationsNavigator
import com.rifsxd.ksunext.Natives
import com.rifsxd.ksunext.ParasiteService
import com.rifsxd.ksunext.R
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

private enum class HydraCategory(
    val labelRes: Int,
    val icon: androidx.compose.ui.graphics.vector.ImageVector,
) {
    STEALTH(R.string.hydra_cat_stealth, Icons.Outlined.Shield),
    CONTROL(R.string.hydra_cat_control, Icons.Outlined.Tune),
    RESCUE(R.string.hydra_cat_rescue, Icons.Outlined.HealthAndSafety),
    EXT(R.string.hydra_cat_ext, Icons.Outlined.Extension),
}

@OptIn(ExperimentalMaterial3Api::class)
@Destination<RootGraph>
@Composable
fun HydraFeatureScreen(navigator: DestinationsNavigator) {
    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior(rememberTopAppBarState())
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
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
    var selectedCategory by rememberSaveable { mutableStateOf(HydraCategory.STEALTH) }

    Scaffold(
        containerColor = Color.Transparent,
        topBar = {
            LiquidTopBarContainer(bodyBackdrop = bodyBackdrop) {
                TopAppBar(
                    title = {
                        Text(
                            text = stringResource(R.string.hydra_feat_title),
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
                // Neutral monochrome category switcher
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    HydraCategory.entries.forEach { cat ->
                        val selected = selectedCategory == cat
                        Surface(
                            modifier = Modifier.clickable {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                selectedCategory = cat
                            },
                            shape = RoundedCornerShape(10.dp),
                            color = if (selected) {
                                MaterialTheme.colorScheme.onSurface
                            } else {
                                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                            },
                            border = BorderStroke(
                                width = 1.dp,
                                color = if (selected) {
                                    MaterialTheme.colorScheme.onSurface
                                } else {
                                    MaterialTheme.colorScheme.outlineVariant
                                },
                            ),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                val fg = if (selected) {
                                    MaterialTheme.colorScheme.surface
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                }
                                Icon(
                                    imageVector = cat.icon,
                                    contentDescription = null,
                                    tint = fg,
                                    modifier = Modifier.size(16.dp),
                                )
                                Text(
                                    text = stringResource(cat.labelRes),
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                    color = fg,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }

                when (selectedCategory) {
                    HydraCategory.STEALTH -> {
                        if (ksuVersion != null) {
                            HydraStealthHealthCard(
                                refreshTick = stealthRefreshTick,
                                onRefresh = { stealthRefreshTick++ },
                                onOpenDiagnostics = { showStealthDiagnostics = true },
                                onOpenWizard = { showUltWizard = true },
                                onOpenQuietMode = { showQuietDialog = true },
                                onOpenAudit = { showAuditDialog = true }
                            )

                            HydraScenarioStealthCard(
                                refreshTick = stealthRefreshTick,
                                onStateChanged = { stealthRefreshTick++ },
                            )

                            HydraAppAuditCard(
                                refreshTick = stealthRefreshTick,
                                onStateChanged = { stealthRefreshTick++ },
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
                        } else {
                            HydraNoLkmNoticeCard()
                        }
                    }

                    HydraCategory.CONTROL -> {
                        if (ksuVersion != null) {
                            HydraConsoleModeCard(
                                stealthRefreshTick = stealthRefreshTick,
                                onStealthStateChanged = { stealthRefreshTick++ },
                                onOpenUltWizard = { showUltWizard = true },
                            )
                        } else {
                            HydraNoLkmNoticeCard()
                        }

                        HydraAppearanceCard(
                            stealthRefreshTick = stealthRefreshTick,
                            onStealthStateChanged = { stealthRefreshTick++ },
                            onOpenDisguisePicker = { showDisguiseDialog = true },
                        )
                    }

                    HydraCategory.RESCUE -> {
                        if (ksuVersion != null) {
                            HydraRescueShieldCard(
                                refreshTick = stealthRefreshTick,
                                onStateChanged = { stealthRefreshTick++ },
                            )
                        } else {
                            HydraNoLkmNoticeCard()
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
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Backup,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurface,
                                    )
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(4.dp),
                                    ) {
                                        Text(
                                            text = stringResource(R.string.hydra_rescue_backup_link_title),
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.SemiBold,
                                        )
                                        Text(
                                            text = stringResource(R.string.hydra_rescue_backup_link_desc),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                                LiquidTonalButton(
                                    onClick = { navigator.navigate(BackupRestoreScreenDestination) },
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Text(stringResource(R.string.hydra_rescue_backup_link_btn))
                                }
                            }
                        }
                    }

                    HydraCategory.EXT -> {
                        if (ksuVersion != null) {
                            HydraCommunityPresetsCard(
                                onStealthStateChanged = { stealthRefreshTick++ },
                            )
                            HydraModuleExtensionsCard(
                                refreshTick = stealthRefreshTick,
                            )
                        }

                        HydraMagicaBetaCard(
                            onStateChanged = { stealthRefreshTick++ },
                        )

                        HydraKpmBetaCard(
                            stealthRefreshTick = stealthRefreshTick,
                            onStateChanged = { stealthRefreshTick++ },
                        )
                    }
                }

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
private fun HydraNoLkmNoticeCard() {
    LiquidGlassCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = stringResource(R.string.hydra_feat_no_lkm_title),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                text = stringResource(R.string.hydra_feat_no_lkm_desc),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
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
                title = stringResource(R.string.hydra_feat_uname_title),
                summary = if (hydraKernelReady) {
                    stringResource(R.string.hydra_feat_uname_summary_ready, liveUnameRelease)
                } else {
                    stringResource(R.string.hydra_feat_uname_summary_legacy)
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
                            !okw -> stealthCtx.getString(R.string.hydra_feat_cfg_write_err)
                            kReady && synced -> if (it) {
                                stealthCtx.getString(R.string.hydra_feat_uname_switched, nowRel)
                            } else {
                                stealthCtx.getString(R.string.hydra_feat_uname_restored, nowRel)
                            }
                            kReady -> stealthCtx.getString(R.string.hydra_feat_uname_sync_err)
                            else -> stealthCtx.getString(R.string.hydra_feat_uname_legacy_toast)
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
                title = stringResource(R.string.hydra_feat_pathhide_title),
                summary = if (hydraPathhideReady) {
                    stringResource(R.string.hydra_feat_pathhide_summary_ready)
                } else {
                    stringResource(R.string.hydra_feat_pathhide_summary_legacy)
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
                            !okw -> stealthCtx.getString(R.string.hydra_feat_cfg_write_err)
                            phReady && synced -> if (it) {
                                stealthCtx.getString(R.string.hydra_feat_pathhide_enabled)
                            } else {
                                stealthCtx.getString(R.string.hydra_feat_pathhide_disabled)
                            }
                            phReady -> stealthCtx.getString(R.string.hydra_feat_pathhide_sync_err)
                            else -> stealthCtx.getString(R.string.hydra_feat_uname_legacy_toast)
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
                    label = { Text(stringResource(R.string.hydra_feat_uname_label)) },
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
                                    !okw -> stealthCtx.getString(R.string.hydra_feat_save_fail)
                                    kReady && unameHide && synced -> stealthCtx.getString(R.string.hydra_feat_uname_applied, nowRel)
                                    kReady && unameHide -> stealthCtx.getString(R.string.hydra_feat_uname_apply_err)
                                    kReady -> stealthCtx.getString(R.string.hydra_feat_uname_saved_enable_tip)
                                    else -> stealthCtx.getString(R.string.hydra_feat_uname_saved_legacy)
                                }
                                Toast.makeText(stealthCtx, msg, Toast.LENGTH_LONG).show()
                                onStealthStateChanged()
                            }
                        }
                    },
                ) { Text(stringResource(R.string.hydra_feat_save_uname_btn)) }

                if (!unameLoaded) {
                    Text(
                        text = stringResource(R.string.hydra_feat_loading_cfg),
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
    val haptic = LocalHapticFeedback.current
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
                        text = stringResource(R.string.hydra_susfs_title),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = if (status.supported) {
                            stringResource(R.string.hydra_susfs_status_active, status.version.ifBlank { "GKI-LKM" })
                        } else {
                            stringResource(R.string.hydra_susfs_status_inactive)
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
                                    context.getString(
                                        if (ok) R.string.hydra_susfs_reapply_ok else R.string.hydra_susfs_reapply_fail
                                    ),
                                    Toast.LENGTH_SHORT
                                ).show()
                                onStealthStateChanged()
                            }
                        }
                    }
                ) { Text(stringResource(R.string.hydra_susfs_reapply_btn)) }
            }

            SwitchItem(
                icon = Icons.Outlined.Layers,
                title = stringResource(R.string.hydra_susfs_hide_mounts_title),
                summary = stringResource(R.string.hydra_susfs_hide_mounts_summary),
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
                            context.getString(
                                if (ok) R.string.hydra_susfs_hide_mounts_saved else R.string.hydra_susfs_hide_mounts_err
                            ),
                            Toast.LENGTH_SHORT
                        ).show()
                        onStealthStateChanged()
                    }
                }
            }

            SwitchItem(
                icon = Icons.Outlined.LocalPolice,
                title = stringResource(R.string.hydra_susfs_avc_title),
                summary = stringResource(R.string.hydra_susfs_avc_summary),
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
                            context.getString(
                                if (ok) R.string.hydra_susfs_avc_saved else R.string.hydra_susfs_avc_err
                            ),
                            Toast.LENGTH_SHORT
                        ).show()
                        onStealthStateChanged()
                    }
                }
            }

            SwitchItem(
                icon = Icons.Outlined.BugReport,
                title = stringResource(R.string.hydra_susfs_log_title),
                summary = stringResource(R.string.hydra_susfs_log_summary),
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
                            context.getString(
                                if (ok) R.string.hydra_susfs_log_saved else R.string.hydra_susfs_log_err
                            ),
                            Toast.LENGTH_SHORT
                        ).show()
                        onStealthStateChanged()
                    }
                }
            }

            SwitchItem(
                icon = Icons.Outlined.VerifiedUser,
                title = stringResource(R.string.hydra_susfs_sync_props_title),
                summary = stringResource(R.string.hydra_susfs_sync_props_summary),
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
                            context.getString(
                                if (ok) R.string.hydra_susfs_sync_props_saved else R.string.hydra_susfs_sync_props_err
                            ),
                            Toast.LENGTH_SHORT
                        ).show()
                        onStealthStateChanged()
                    }
                }
            }

            SwitchItem(
                icon = Icons.Outlined.AutoAwesome,
                title = stringResource(R.string.hydra_susfs_auto_adapt_title),
                summary = stringResource(R.string.hydra_susfs_auto_adapt_summary, status.autoPaths.size, status.autoMaps.size),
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
                            context.getString(
                                if (ok) R.string.hydra_susfs_auto_adapt_saved else R.string.hydra_susfs_auto_adapt_err
                            ),
                            Toast.LENGTH_SHORT
                        ).show()
                        onStealthStateChanged()
                    }
                }
            }

            if (status.conflicts.isNotEmpty()) {
                Text(
                    text = stringResource(R.string.hydra_susfs_conflicts_notice, status.conflicts.joinToString("; ")),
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
                                    if (ok) {
                                        context.getString(
                                            R.string.hydra_susfs_scan_ok,
                                            refreshed.autoPaths.size,
                                            refreshed.autoMaps.size
                                        )
                                    } else {
                                        context.getString(R.string.hydra_susfs_scan_err)
                                    },
                                    Toast.LENGTH_SHORT
                                ).show()
                                onStealthStateChanged()
                            }
                        }
                    }
                ) { Text(stringResource(R.string.hydra_susfs_scan_btn)) }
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
                    label = { Text(stringResource(R.string.hydra_susfs_cmdline_label)) },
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
                                        context.getString(
                                            if (ok) R.string.hydra_susfs_cmdline_saved else R.string.hydra_susfs_cmdline_err
                                        ),
                                        Toast.LENGTH_SHORT
                                    ).show()
                                    onStealthStateChanged()
                                }
                            }
                        }
                    ) { Text(stringResource(R.string.hydra_susfs_cmdline_apply_btn)) }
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
                                        context.getString(
                                            if (generated.isNotEmpty()) R.string.hydra_susfs_cmdline_autogen_ok else R.string.hydra_susfs_cmdline_autogen_err
                                        ),
                                        Toast.LENGTH_SHORT
                                    ).show()
                                    onStealthStateChanged()
                                }
                            }
                        }
                    ) { Text(stringResource(R.string.hydra_susfs_cmdline_autogen_btn)) }
                    LiquidTonalButton(
                        onClick = { cmdlineInput = VERIFIED_BOOT_GREEN_CMDLINE }
                    ) { Text(stringResource(R.string.hydra_susfs_cmdline_preset_btn)) }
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
                                        context.getString(
                                            if (ok) R.string.hydra_susfs_cmdline_cleared else R.string.hydra_susfs_clear_err
                                        ),
                                        Toast.LENGTH_SHORT
                                    ).show()
                                    onStealthStateChanged()
                                }
                            }
                        }
                    ) { Text(stringResource(R.string.hydra_susfs_clear_btn)) }
                }

                Spacer(Modifier.height(4.dp))

                OutlinedTextField(
                    value = pathInput,
                    onValueChange = { pathInput = it },
                    label = { Text(stringResource(R.string.hydra_susfs_path_label)) },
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
                                        context.getString(
                                            if (ok) R.string.hydra_susfs_path_added else R.string.hydra_susfs_path_add_err
                                        ),
                                        Toast.LENGTH_SHORT
                                    ).show()
                                    onStealthStateChanged()
                                }
                            }
                        }
                    ) { Text(stringResource(R.string.hydra_susfs_path_add_btn)) }
                    FilterChip(
                        selected = pathLoopMode,
                        onClick = { pathLoopMode = !pathLoopMode },
                        label = { Text(stringResource(R.string.hydra_susfs_loop_mode)) }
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
                                            context.getString(
                                                if (ok) R.string.hydra_susfs_removed_persist else R.string.hydra_susfs_remove_err
                                            ),
                                            Toast.LENGTH_SHORT
                                        ).show()
                                        onStealthStateChanged()
                                    }
                                }
                            }
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Delete,
                                contentDescription = stringResource(R.string.hydra_susfs_remove_path_cd),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                Spacer(Modifier.height(4.dp))

                OutlinedTextField(
                    value = mapInput,
                    onValueChange = { mapInput = it },
                    label = { Text(stringResource(R.string.hydra_susfs_map_label)) },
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
                                    context.getString(
                                        if (ok) R.string.hydra_susfs_map_added else R.string.hydra_susfs_map_add_err
                                    ),
                                    Toast.LENGTH_SHORT
                                ).show()
                                onStealthStateChanged()
                            }
                        }
                    }
                ) { Text(stringResource(R.string.hydra_susfs_map_add_btn)) }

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
                                            context.getString(
                                                if (ok) R.string.hydra_susfs_removed_persist else R.string.hydra_susfs_remove_err
                                            ),
                                            Toast.LENGTH_SHORT
                                        ).show()
                                        onStealthStateChanged()
                                    }
                                }
                            }
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Delete,
                                contentDescription = stringResource(R.string.hydra_susfs_remove_map_cd),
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
            parasiteCtx.getSharedPreferences("parasite", Context.MODE_PRIVATE).getBoolean("enabled", false)
        )
    }
    var ultOn by rememberSaveable { mutableStateOf(ultPrefs.getBoolean("enabled", false)) }
    var hydraToken by rememberSaveable { mutableStateOf("") }

    LaunchedEffect(stealthRefreshTick) {
        parasiteEnabled = parasiteCtx.getSharedPreferences("parasite", Context.MODE_PRIVATE).getBoolean("enabled", false)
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
                title = stringResource(R.string.hydra_console_parasite_title),
                summary = stringResource(R.string.hydra_console_parasite_summary),
                checked = parasiteEnabled,
                modifier = Modifier.fillMaxWidth(),
                colors = ListItemDefaults.colors(containerColor = Color.Transparent)
            ) {
                if (it && ultPrefs.getBoolean("enabled", false)) {
                    Toast.makeText(parasiteCtx, parasiteCtx.getString(R.string.hydra_console_ult_conflict), Toast.LENGTH_LONG).show()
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
                    Toast.makeText(parasiteCtx, parasiteCtx.getString(R.string.hydra_console_started), Toast.LENGTH_SHORT).show()
                } else {
                    parasiteCtx.stopService(Intent(parasiteCtx, ParasiteService::class.java))
                    Toast.makeText(parasiteCtx, parasiteCtx.getString(R.string.hydra_console_stopped), Toast.LENGTH_SHORT).show()
                }
                onStealthStateChanged()
            }

            SwitchItem(
                icon = Icons.Outlined.Security,
                title = stringResource(R.string.hydra_console_ult_title),
                summary = stringResource(R.string.hydra_console_ult_summary),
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
                    Toast.makeText(parasiteCtx, parasiteCtx.getString(R.string.hydra_console_ult_disabled), Toast.LENGTH_LONG).show()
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
                    label = { Text(stringResource(R.string.hydra_console_token_label)) },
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
                            scope.launch {
                                val tk = hydraToken.ifBlank {
                                    withContext(Dispatchers.IO) { ensureHydraToken() }
                                }
                                hydraToken = tk
                                val full = "http://127.0.0.1:38214/$tk/"
                                val cb = parasiteCtx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                cb.setPrimaryClip(ClipData.newPlainText("hydra_url", full))
                                Toast.makeText(parasiteCtx, parasiteCtx.getString(R.string.hydra_console_url_copied), Toast.LENGTH_LONG).show()
                            }
                        },
                    ) { Text(stringResource(R.string.hydra_console_copy_btn)) }
                    LiquidTonalButton(
                        onClick = {
                            scope.launch {
                                val tk = hydraToken.ifBlank {
                                    withContext(Dispatchers.IO) { ensureHydraToken() }
                                }
                                hydraToken = tk
                                try {
                                    val full = "http://127.0.0.1:38214/$tk/"
                                    parasiteCtx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(full)))
                                } catch (_: Exception) {
                                    Toast.makeText(parasiteCtx, parasiteCtx.getString(R.string.hydra_console_no_browser), Toast.LENGTH_SHORT).show()
                                }
                            }
                        },
                    ) { Text(stringResource(R.string.hydra_console_open_btn)) }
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

    val disguiseLabel = HYDRA_DISGUISE_OPTIONS.firstOrNull { it.mode == disguiseMode }?.label
        ?: stringResource(R.string.hydra_disguise_default)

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
                        text = stringResource(R.string.hydra_disguise_card_title),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                },
                supportingContent = {
                    Text(stringResource(R.string.hydra_disguise_card_summary, disguiseLabel))
                },
            )

            SwitchItem(
                icon = Icons.Outlined.VisibilityOff,
                title = stringResource(R.string.hydra_disguise_noicon_title),
                summary = stringResource(R.string.hydra_disguise_noicon_summary),
                checked = iconHidden,
                modifier = Modifier.fillMaxWidth(),
                colors = ListItemDefaults.colors(containerColor = Color.Transparent)
            ) {
                iconHidden = it
                applyLauncherAppearance(stealthCtx, disguiseMode, it)
                Toast.makeText(
                    stealthCtx,
                    stealthCtx.getString(
                        if (it) R.string.hydra_disguise_icon_hidden else R.string.hydra_disguise_icon_restored
                    ),
                    Toast.LENGTH_SHORT
                ).show()
                onStealthStateChanged()
            }
        }
    }
}
