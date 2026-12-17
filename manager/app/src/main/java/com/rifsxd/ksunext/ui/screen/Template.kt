package com.rifsxd.ksunext.ui.screen

import androidx.compose.ui.graphics.Color
import com.rifsxd.ksunext.ui.liquid.LiquidTopBarContainer

import android.content.ClipData
import android.widget.Toast
import androidx.compose.animation.*
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.ExperimentalMaterialApi
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ImportExport
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.*
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import com.rifsxd.ksunext.ui.LocalNavBarEnabled
import com.rifsxd.ksunext.ui.LocalScrollState
import com.rifsxd.ksunext.ui.rememberScrollConnection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.dropUnlessResumed
import androidx.lifecycle.viewmodel.compose.viewModel
import com.dergoogler.mmrl.ui.component.LabelItem
import com.dergoogler.mmrl.ui.component.LabelItemDefaults
import com.ramcosta.composedestinations.annotation.Destination
import com.ramcosta.composedestinations.annotation.RootGraph
import com.ramcosta.composedestinations.generated.destinations.TemplateEditorScreenDestination
import com.ramcosta.composedestinations.navigation.DestinationsNavigator
import com.ramcosta.composedestinations.result.ResultRecipient
import com.ramcosta.composedestinations.result.getOr
import com.rifsxd.ksunext.R
import com.rifsxd.ksunext.ui.liquid.LiquidGlassCard
import com.rifsxd.ksunext.ui.liquid.LiquidTonalButton
import com.rifsxd.ksunext.ui.viewmodel.TemplateViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

private data class HydraBuiltinPreset(
    val id: String,
    val titleRes: Int,
    val json: String,
)

private val HYDRA_BUILTIN_PRESETS = listOf(
    HydraBuiltinPreset(
        id = "hydrasu.minimal_shell",
        titleRes = R.string.hydra_tpl_minimal_name,
        json = """{"id":"hydrasu.minimal_shell","name":"Minimal Shell (UID 2000)","description":"Isolated non-root shell profile with only SHELL and INET supplementary groups","author":"HydraSU","namespace":"INDIVIDUAL","uid":2000,"gid":2000,"groups":["SHELL","INET"],"capabilities":[],"context":"u:r:ksu:s0","flags":["NO_NEW_PRIVS"],"locales":{"zh":{"name":"受限 Shell 预设 (UID 2000)","description":"隔离的桌面非 Root Shell 环境，仅保留 SHELL 与网络组权限"}}}""",
    ),
    HydraBuiltinPreset(
        id = "hydrasu.scoped_debug",
        titleRes = R.string.hydra_tpl_scoped_name,
        json = """{"id":"hydrasu.scoped_debug","name":"Scoped Debug (Individual)","description":"Isolated namespace diagnostic profile with read-search and packet inspection","author":"HydraSU","namespace":"INDIVIDUAL","uid":0,"gid":0,"groups":["INET","LOG","READPROC"],"capabilities":["CAP_DAC_READ_SEARCH","CAP_NET_RAW"],"context":"u:r:ksu:s0","flags":["NO_NEW_PRIVS"],"locales":{"zh":{"name":"定向调试预设 (独立命名空间)","description":"独立命名空间诊断环境，保留只读穿透、日志及抓包能力"}}}""",
    ),
    HydraBuiltinPreset(
        id = "hydrasu.isolated_net",
        titleRes = R.string.hydra_tpl_net_name,
        json = """{"id":"hydrasu.isolated_net","name":"Isolated Net Admin","description":"Isolated namespace network routing and socket binding profile without full root caps","author":"HydraSU","namespace":"INDIVIDUAL","uid":0,"gid":0,"groups":["INET","NET_RAW","NET_ADMIN"],"capabilities":["CAP_NET_ADMIN","CAP_NET_RAW","CAP_NET_BIND_SERVICE"],"context":"u:r:ksu:s0","flags":["NO_NEW_PRIVS"],"locales":{"zh":{"name":"隔离网络管理预设","description":"独立命名空间网络配置模板，仅开放路由与低端口绑定能力"}}}""",
    ),
)

private fun allBuiltinTemplatesJsonArray(): String =
    HYDRA_BUILTIN_PRESETS.joinToString(prefix = "[", postfix = "]", separator = ",") { it.json }

/**
 * @author weishu
 * @date 2023/10/20.
 */

@OptIn(ExperimentalMaterialApi::class, ExperimentalMaterial3Api::class)
@Destination<RootGraph>
@Composable
fun AppProfileTemplateScreen(
    navigator: DestinationsNavigator,
    resultRecipient: ResultRecipient<TemplateEditorScreenDestination, Boolean>
) {
    val viewModel = viewModel<TemplateViewModel>()
    val scope = rememberCoroutineScope()
    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior(rememberTopAppBarState())
    // Bottom bar scroll tracking
    val bottomBarScrollState = LocalScrollState.current
    val bottomBarScrollConnection = if (bottomBarScrollState != null) {
        rememberScrollConnection(
            isScrollingDown = bottomBarScrollState.isScrollingDown,
            scrollOffset = bottomBarScrollState.scrollOffset,
            previousScrollOffset = bottomBarScrollState.previousScrollOffset,
            threshold = 30f
        )
    } else null

    LaunchedEffect(Unit) {
        if (viewModel.templateList.isEmpty()) {
            viewModel.fetchTemplates()
        }
    }

    // handle result from TemplateEditorScreen, refresh if needed
    resultRecipient.onNavResult { result ->
        if (result.getOr { false }) {
            scope.launch { viewModel.fetchTemplates() }
        }
    }

    val listState = rememberLazyListState()

    val scrollStateOuter = LocalScrollState.current
    val haptic = androidx.compose.ui.platform.LocalHapticFeedback.current

    Scaffold(
        containerColor = Color.Transparent,
        topBar = {
            LiquidTopBarContainer {

            val clipboard = LocalClipboard.current
            val context = LocalContext.current
            val showToast = fun(msg: String) {
                scope.launch(Dispatchers.Main) {
                    Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                }
            }
            val importTemplatePayload = fun(payload: String) {
                scope.launch {
                    viewModel.importTemplates(
                        payload,
                        {
                            showToast(context.getString(R.string.app_profile_template_import_success))
                            viewModel.fetchTemplates(false)
                        },
                        showToast
                    )
                }
            }
                    TopBar(
                        onBack = dropUnlessResumed { navigator.popBackStack() },
                
                        onImport = {
                            scope.launch {
                                clipboard.getClipEntry()?.clipData?.getItemAt(0)?.text?.toString()?.let {
                                    if (it.isEmpty()) {
                                        showToast(context.getString(R.string.app_profile_template_import_empty))
                                        return@let
                                    }
                                    viewModel.importTemplates(
                                        it, {
                                            showToast(context.getString(R.string.app_profile_template_import_success))
                                            viewModel.fetchTemplates(false)
                                        },
                                        showToast
                                    )
                                }
                            }
                        },
                        onExport = {
                            scope.launch {
                                viewModel.exportTemplates(
                                    {
                                        showToast(context.getString(R.string.app_profile_template_export_empty))
                                    },
                                    {
                                        scope.launch { clipboard.setClipEntry(ClipEntry(ClipData.newPlainText("template", it))) }
                                    }
                                )


                            }
                        },
                        onRestorePresets = {
                            importTemplatePayload(allBuiltinTemplatesJsonArray())
                        },
                        onCreate = {
                            navigator.navigate(
                                TemplateEditorScreenDestination(
                                    TemplateViewModel.TemplateInfo(),
                                    false
                                )
                            )
                        },
                        scrollBehavior = scrollBehavior
                    )
            }
        },
        floatingActionButton = {},
        contentWindowInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)
    ) { innerPadding ->
        val presetContext = LocalContext.current
        val importPresetFromBody = fun(payload: String) {
            scope.launch {
                viewModel.importTemplates(
                    payload,
                    {
                        scope.launch(Dispatchers.Main) {
                            Toast.makeText(
                                presetContext,
                                presetContext.getString(R.string.app_profile_template_import_success),
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                        viewModel.fetchTemplates(false)
                    },
                    { err ->
                        scope.launch(Dispatchers.Main) {
                            Toast.makeText(presetContext, err, Toast.LENGTH_SHORT).show()
                        }
                    }
                )
            }
        }

        PullToRefreshBox(
            modifier = Modifier.padding(innerPadding),
            isRefreshing = viewModel.isRefreshing,
            onRefresh = {
                haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.LongPress)
                scope.launch { viewModel.fetchTemplates(true) }
            }
        ) {
            val scrollState = LocalScrollState.current
            val navBarEnabled = LocalNavBarEnabled.current
            val isNavBarHidden = (scrollState?.isScrollingDown?.value ?: false) || (navBarEnabled?.value == false)
            val navBarPadding = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding() + if (isNavBarHidden) 0.dp else 112.dp
            val existingIds = viewModel.templateList.mapTo(HashSet()) { it.id }
            val missingPresets = HYDRA_BUILTIN_PRESETS.filter { it.id !in existingIds }

            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxSize()
                    .let { modifier ->
                        if (bottomBarScrollConnection != null) {
                            modifier
                                .nestedScroll(bottomBarScrollConnection)
                                .nestedScroll(scrollBehavior.nestedScrollConnection)
                        } else {
                            modifier.nestedScroll(scrollBehavior.nestedScrollConnection)
                        }
                    },
                contentPadding = PaddingValues(
                    bottom = 16.dp + navBarPadding
                )
            ) {
                if (missingPresets.isNotEmpty()) {
                    item(key = "hydra_builtin_presets") {
                        HydraPresetTemplatesCard(
                            presets = missingPresets,
                            onImportAll = { importPresetFromBody(allBuiltinTemplatesJsonArray()) },
                            onImportSingle = { preset -> importPresetFromBody(preset.json) },
                        )
                    }
                }
                items(viewModel.templateList, key = { it.id }) { app ->
                    TemplateItem(navigator, app)
                }
            }
        }
    }
}

@Composable
private fun HydraPresetTemplatesCard(
    presets: List<HydraBuiltinPreset>,
    onImportAll: () -> Unit,
    onImportSingle: (HydraBuiltinPreset) -> Unit,
) {
    LiquidGlassCard(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        shape = RoundedCornerShape(16.dp),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = stringResource(R.string.hydra_tpl_card_title),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                text = stringResource(R.string.hydra_tpl_card_desc),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            presets.forEach { preset ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(preset.titleRes),
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.weight(1f),
                    )
                    Spacer(Modifier.width(8.dp))
                    LiquidTonalButton(onClick = { onImportSingle(preset) }) {
                        Text(stringResource(R.string.hydra_tpl_import_one))
                    }
                }
            }
            if (presets.size > 1) {
                LiquidTonalButton(
                    onClick = onImportAll,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(stringResource(R.string.hydra_tpl_import_all))
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TemplateItem(
    navigator: DestinationsNavigator,
    template: TemplateViewModel.TemplateInfo
) {
    ListItem(
        modifier = Modifier
            .clickable {
                navigator.navigate(TemplateEditorScreenDestination(template, !template.local))
            },
        headlineContent = { Text(
            text = template.name,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
        ) },
        supportingContent = {
            Column {
                Text(
                    text = "${template.id}${if (template.author.isEmpty()) "" else "@${template.author}"}",
                    style = MaterialTheme.typography.bodySmall,
                    fontSize = MaterialTheme.typography.bodySmall.fontSize,
                )
                Text(template.description)

                Spacer(modifier = Modifier.height(4.dp))

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    LabelItem(
                        text = "UID: ${template.uid}"
                    )
                    LabelItem(
                        text = "GID: ${template.gid}",
                        style = LabelItemDefaults.style.copy(
                            containerColor = MaterialTheme.colorScheme.secondaryContainer,
                            contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                    )
                    LabelItem(
                        text = template.context,
                        style = LabelItemDefaults.style.copy(
                            containerColor = MaterialTheme.colorScheme.secondaryContainer,
                            contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                    )
                    if (template.local) {
                        LabelItem(
                            text = "local",
                            style = LabelItemDefaults.style.copy(
                                containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                contentColor = MaterialTheme.colorScheme.onSecondaryContainer 
                            )
                        )
                    } else {
                        LabelItem(
                            text = "remote",
                            style = LabelItemDefaults.style.copy(
                                containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                                contentColor = MaterialTheme.colorScheme.onTertiaryContainer
                            )
                        )
                    }
                }
            }
        },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TopBar(
    onBack: () -> Unit,
    onImport: () -> Unit = {},
    onExport: () -> Unit = {},
    onRestorePresets: () -> Unit = {},
    onCreate: () -> Unit = {},
    scrollBehavior: TopAppBarScrollBehavior? = null
) {
    TopAppBar(
        colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent, scrolledContainerColor = Color.Transparent),
        title = {
            Text(
                text = stringResource(R.string.settings_profile_template),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Black,
            )
        },
        navigationIcon = {
            IconButton(
                onClick = onBack
            ) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null) }
        },
        actions = {
            IconButton(onClick = onCreate) {
                Icon(
                    Icons.Filled.Add,
                    contentDescription = stringResource(id = R.string.app_profile_template_create)
                )
            }

            var showDropdown by remember { mutableStateOf(false) }
            IconButton(onClick = {
                showDropdown = true
            }) {
                Icon(
                    imageVector = Icons.Filled.ImportExport,
                    contentDescription = stringResource(id = R.string.app_profile_import_export)
                )

                DropdownMenu(expanded = showDropdown, onDismissRequest = {
                    showDropdown = false
                }) {
                    DropdownMenuItem(text = {
                        Text(stringResource(id = R.string.app_profile_import_from_clipboard))
                    }, onClick = {
                        onImport()
                        showDropdown = false
                    })
                    DropdownMenuItem(text = {
                        Text(stringResource(id = R.string.app_profile_export_to_clipboard))
                    }, onClick = {
                        onExport()
                        showDropdown = false
                    })
                    DropdownMenuItem(text = {
                        Text(stringResource(id = R.string.hydra_tpl_restore_menu))
                    }, onClick = {
                        onRestorePresets()
                        showDropdown = false
                    })
                }
            }
        },
        windowInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal),
        scrollBehavior = scrollBehavior
    )
}