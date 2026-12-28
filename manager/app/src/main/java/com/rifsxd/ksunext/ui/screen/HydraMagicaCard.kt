package com.rifsxd.ksunext.ui.screen

import android.content.ClipData
import android.content.ClipboardManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AdminPanelSettings
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.edit
import com.rifsxd.ksunext.Natives
import com.rifsxd.ksunext.R
import com.rifsxd.ksunext.getKernelVersion
import com.rifsxd.ksunext.magica.BootCompletedReceiver
import com.rifsxd.ksunext.magica.MagicaService
import com.rifsxd.ksunext.ui.component.SwitchItem
import com.rifsxd.ksunext.ui.component.rememberConfirmDialog
import com.rifsxd.ksunext.ui.liquid.LiquidButton
import com.rifsxd.ksunext.ui.liquid.LiquidGlassCard
import com.rifsxd.ksunext.ui.liquid.LiquidTonalButton
import com.rifsxd.ksunext.ui.util.getSELinuxStatusRaw
import com.topjohnwu.superuser.Shell
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val MAGICA_PREF_KEY = "auto_jailbreak"
private const val MAGICA_MANUAL_CMD = "ksud late-load --package-name io.hydra.kernel"
private const val MAGICA_TIMEOUT_MS = 30_000L

internal fun isAutoJailbreakEnabled(context: Context): Boolean {
    return context.getSharedPreferences("settings", Context.MODE_PRIVATE)
        .getBoolean(MAGICA_PREF_KEY, false)
}

internal fun setAutoJailbreakEnabled(context: Context, enabled: Boolean) {
    runCatching {
        context.packageManager.setComponentEnabledSetting(
            ComponentName(context, BootCompletedReceiver::class.java),
            if (enabled) {
                PackageManager.COMPONENT_ENABLED_STATE_ENABLED
            } else {
                PackageManager.COMPONENT_ENABLED_STATE_DISABLED
            },
            PackageManager.DONT_KILL_APP,
        )
    }
    context.getSharedPreferences("settings", Context.MODE_PRIVATE).edit {
        putBoolean(MAGICA_PREF_KEY, enabled)
    }
}

internal fun triggerMagicaElevation(
    context: Context,
    scope: CoroutineScope,
    onBusyChange: (Boolean) -> Unit,
) {
    onBusyChange(true)
    val started = runCatching {
        context.startService(Intent(context, MagicaService::class.java))
    }.isSuccess
    if (!started) {
        onBusyChange(false)
        Toast.makeText(context, R.string.jailbreak_timeout, Toast.LENGTH_LONG).show()
        return
    }
    // Manager is force-stopped and restarted by ksud late-load on success.
    scope.launch {
        delay(MAGICA_TIMEOUT_MS)
        onBusyChange(false)
        Toast.makeText(context, R.string.jailbreak_timeout, Toast.LENGTH_LONG).show()
    }
}

@Composable
fun HydraMagicaBetaCard(
    onStateChanged: () -> Unit = {},
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val kernelVersion = remember { getKernelVersion() }
    val isGki = kernelVersion.isGKI()
    val ksuVersion = if (Natives.isManager) Natives.version else null
    val isLateLoad = ksuVersion != null && Natives.isLateLoadMode

    var selinuxRaw by remember { mutableStateOf("Unknown") }
    var busy by remember { mutableStateOf(false) }
    var refreshKey by remember { mutableIntStateOf(0) }
    var showLogDialog by remember { mutableStateOf(false) }
    var lateLoadLogText by remember { mutableStateOf("") }
    var autoJailbreak by rememberSaveable {
        mutableStateOf(isAutoJailbreakEnabled(context))
    }

    LaunchedEffect(refreshKey) {
        selinuxRaw = withContext(Dispatchers.IO) { getSELinuxStatusRaw() }
    }

    val eligible = ksuVersion == null && selinuxRaw == "Permissive" && isGki
    val confirmDialog = rememberConfirmDialog(
        onConfirm = {
            triggerMagicaElevation(
                context = context,
                scope = scope,
                onBusyChange = { busy = it },
            )
        },
        onDismiss = null,
    )
    val confirmTitle = stringResource(R.string.hydra_magica_confirm_title)
    val confirmMsg = stringResource(R.string.hydra_magica_confirm_msg)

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
                    imageVector = Icons.Outlined.AdminPanelSettings,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurface,
                )
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = stringResource(R.string.hydra_magica_title),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = stringResource(R.string.hydra_magica_desc),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                IconButton(
                    enabled = !busy,
                    onClick = {
                        refreshKey++
                        onStateChanged()
                    },
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Refresh,
                        contentDescription = null,
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                MagicaStatusChip(label = "SELinux: $selinuxRaw")
                MagicaStatusChip(
                    label = when {
                        isLateLoad -> stringResource(R.string.jailbreak_mode)
                        ksuVersion != null -> stringResource(R.string.installed)
                        else -> stringResource(R.string.home_not_installed)
                    }
                )
                MagicaStatusChip(label = if (isGki) "GKI" else "Non-GKI")
            }

            LiquidButton(
                modifier = Modifier.fillMaxWidth(),
                enabled = eligible && !busy,
                onClick = {
                    confirmDialog.showConfirm(
                        title = confirmTitle,
                        content = confirmMsg,
                    )
                },
            ) {
                Text(
                    text = stringResource(
                        if (busy) R.string.hydra_magica_running else R.string.hydra_magica_btn
                    ),
                    style = MaterialTheme.typography.labelLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            val hintText = when {
                ksuVersion != null -> stringResource(R.string.hydra_magica_already_active)
                !isGki -> stringResource(R.string.hydra_magica_non_gki)
                selinuxRaw != "Permissive" -> stringResource(R.string.hydra_magica_need_permissive)
                else -> null
            }
            if (hintText != null) {
                Text(
                    text = hintText,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            SwitchItem(
                title = stringResource(R.string.settings_auto_jailbreak),
                summary = stringResource(R.string.settings_auto_jailbreak_summary),
                checked = autoJailbreak,
                colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                onCheckedChange = { enabled ->
                    setAutoJailbreakEnabled(context, enabled)
                    autoJailbreak = enabled
                },
            )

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
                    Text(
                        text = MAGICA_MANUAL_CMD,
                        style = MaterialTheme.typography.bodySmall,
                        fontFamily = FontFamily.Monospace,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    LiquidTonalButton(
                        modifier = Modifier.fillMaxWidth(),
                        onClick = {
                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            cm.setPrimaryClip(ClipData.newPlainText("late-load", MAGICA_MANUAL_CMD))
                            Toast.makeText(context, R.string.hydra_magica_cli_copied, Toast.LENGTH_SHORT).show()
                        },
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.ContentCopy,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.hydra_magica_cli_copy),
                            style = MaterialTheme.typography.labelMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    LiquidTonalButton(
                        modifier = Modifier.fillMaxWidth(),
                        onClick = {
                            scope.launch {
                                val out = withContext(Dispatchers.IO) {
                                    runCatching {
                                        Shell.cmd("tail -n 120 /data/adb/hydra/late_load.log 2>/dev/null")
                                            .exec()
                                            .out
                                            .joinToString("\n")
                                            .trim()
                                    }.getOrDefault("")
                                }
                                lateLoadLogText = out.ifBlank {
                                    context.getString(R.string.hydra_magica_log_empty)
                                }
                                showLogDialog = true
                            }
                        },
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Description,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.hydra_magica_log_btn),
                            style = MaterialTheme.typography.labelMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }

    if (showLogDialog) {
        AlertDialog(
            onDismissRequest = { showLogDialog = false },
            title = { Text(stringResource(R.string.hydra_magica_log_title)) },
            text = {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 320.dp)
                        .verticalScroll(rememberScrollState())
                ) {
                    Text(
                        text = lateLoadLogText,
                        style = MaterialTheme.typography.bodySmall,
                        fontFamily = FontFamily.Monospace,
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        cm.setPrimaryClip(ClipData.newPlainText("late_load_log", lateLoadLogText))
                        Toast.makeText(context, R.string.hydra_magica_log_copied, Toast.LENGTH_SHORT).show()
                    }
                ) {
                    Text(stringResource(R.string.hydra_magica_log_copy))
                }
            },
            dismissButton = {
                TextButton(onClick = { showLogDialog = false }) {
                    Text(stringResource(android.R.string.cancel))
                }
            },
        )
    }
}

@Composable
private fun MagicaStatusChip(label: String) {
    Surface(
        shape = RoundedCornerShape(6.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
        )
    }
}
