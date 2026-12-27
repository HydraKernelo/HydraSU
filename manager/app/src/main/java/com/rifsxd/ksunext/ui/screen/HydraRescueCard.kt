package com.rifsxd.ksunext.ui.screen

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.HealthAndSafety
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.rifsxd.ksunext.Natives
import com.rifsxd.ksunext.R
import com.rifsxd.ksunext.ui.component.SwitchItem
import com.rifsxd.ksunext.ui.liquid.LiquidButton
import com.rifsxd.ksunext.ui.liquid.LiquidGlassCard
import com.rifsxd.ksunext.ui.liquid.LiquidTonalButton
import com.rifsxd.ksunext.ui.util.HydraRescueStatus
import com.rifsxd.ksunext.ui.util.backupHydraRescueSlots
import com.rifsxd.ksunext.ui.util.exportHydraRescueBundle
import com.rifsxd.ksunext.ui.util.getHydraRescueStatus
import com.rifsxd.ksunext.ui.util.setHydraRescueConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

@Composable
fun HydraRescueShieldCard(
    refreshTick: Int,
    onStateChanged: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var status by remember { mutableStateOf(HydraRescueStatus()) }
    var busy by remember { mutableStateOf(false) }

    LaunchedEffect(refreshTick) {
        status = withContext(Dispatchers.IO) { getHydraRescueStatus() }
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
                    imageVector = Icons.Outlined.HealthAndSafety,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurface,
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.hydra_rescue_title),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = stringResource(R.string.hydra_rescue_desc),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                val slotLabel = when (status.activeSlot) {
                    "_a" -> stringResource(R.string.hydra_rescue_slot_a)
                    "_b" -> stringResource(R.string.hydra_rescue_slot_b)
                    else -> stringResource(R.string.hydra_rescue_slot_non_ab)
                }
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                ) {
                    Text(
                        text = slotLabel,
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    )
                }
            }

            if (Natives.isLateLoadMode) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                ) {
                    Text(
                        text = stringResource(R.string.hydra_rescue_lateload_notice),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(12.dp),
                    )
                }
            }

            if (status.partitions.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    status.partitions.forEach { part ->
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(
                                        text = part.partition,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontFamily = FontFamily.Monospace,
                                        fontWeight = FontWeight.Medium,
                                    )
                                    val meta = if (part.exists) {
                                        val sizeMb = String.format(
                                            Locale.US,
                                            "%.1f MB",
                                            part.sizeBytes / (1024.0 * 1024.0)
                                        )
                                        if (part.sha256Short.isNotEmpty()) {
                                            "$sizeMb · ${part.sha256Short}"
                                        } else {
                                            sizeMb
                                        }
                                    } else {
                                        stringResource(R.string.hydra_rescue_part_missing)
                                    }
                                    Text(
                                        text = meta,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontFamily = FontFamily.Monospace,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                val stateText = when {
                                    part.exists && part.isCleanStock -> stringResource(R.string.hydra_rescue_part_clean)
                                    part.exists -> stringResource(R.string.hydra_rescue_part_patched)
                                    else -> stringResource(R.string.hydra_rescue_part_none)
                                }
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = if (part.exists && part.isCleanStock) {
                                        MaterialTheme.colorScheme.onSurface
                                    } else {
                                        MaterialTheme.colorScheme.surface
                                    },
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                ) {
                                    Text(
                                        text = stateText,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (part.exists && part.isCleanStock) {
                                            MaterialTheme.colorScheme.surface
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        },
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                LiquidButton(
                    modifier = Modifier.weight(1f),
                    enabled = !busy,
                    onClick = {
                        busy = true
                        scope.launch {
                            val (ok, msg) = withContext(Dispatchers.IO) {
                                backupHydraRescueSlots(exportSdcard = true, force = false)
                            }
                            busy = false
                            val toastText = if (ok) {
                                context.getString(R.string.hydra_rescue_backup_ok)
                            } else {
                                context.getString(R.string.hydra_rescue_backup_fail, msg.take(80))
                            }
                            Toast.makeText(context, toastText, Toast.LENGTH_SHORT).show()
                            onStateChanged()
                        }
                    },
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Save,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.hydra_rescue_btn_backup),
                        style = MaterialTheme.typography.labelMedium,
                    )
                }

                LiquidTonalButton(
                    modifier = Modifier.weight(1f),
                    enabled = !busy,
                    onClick = {
                        busy = true
                        scope.launch {
                            val (ok, msg) = withContext(Dispatchers.IO) {
                                exportHydraRescueBundle()
                            }
                            busy = false
                            val toastText = if (ok) {
                                context.getString(R.string.hydra_rescue_export_ok)
                            } else {
                                context.getString(R.string.hydra_rescue_export_fail, msg.take(80))
                            }
                            Toast.makeText(context, toastText, Toast.LENGTH_SHORT).show()
                            onStateChanged()
                        }
                    },
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Download,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.hydra_rescue_btn_export),
                        style = MaterialTheme.typography.labelMedium,
                    )
                }

                IconButton(
                    enabled = !busy,
                    onClick = { onStateChanged() },
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Refresh,
                        contentDescription = stringResource(R.string.hydra_rescue_refresh),
                    )
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            Text(
                text = stringResource(R.string.hydra_rescue_trigger_title),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Medium,
            )
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                val options = listOf(
                    Triple(
                        "voldown_6x",
                        R.string.hydra_rescue_mode_voldown_6x,
                        R.string.hydra_rescue_mode_voldown_6x_desc
                    ),
                    Triple(
                        "alt_vol_4x",
                        R.string.hydra_rescue_mode_alt_4x,
                        R.string.hydra_rescue_mode_alt_4x_desc
                    ),
                    Triple(
                        "disabled",
                        R.string.hydra_rescue_mode_disabled,
                        R.string.hydra_rescue_mode_disabled_desc
                    ),
                )
                options.forEach { (key, titleRes, descRes) ->
                    val selected = status.triggerMode == key
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(enabled = !busy) {
                                busy = true
                                scope.launch {
                                    withContext(Dispatchers.IO) {
                                        setHydraRescueConfig(triggerMode = key)
                                    }
                                    busy = false
                                    onStateChanged()
                                }
                            },
                        shape = RoundedCornerShape(10.dp),
                        color = if (selected) {
                            MaterialTheme.colorScheme.surfaceVariant
                        } else {
                            MaterialTheme.colorScheme.surface.copy(alpha = 0.2f)
                        },
                        border = BorderStroke(
                            width = 1.dp,
                            color = if (selected) {
                                MaterialTheme.colorScheme.onSurface
                            } else {
                                MaterialTheme.colorScheme.outlineVariant
                            }
                        ),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            RadioButton(
                                selected = selected,
                                onClick = null,
                            )
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    text = stringResource(titleRes),
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                )
                                Text(
                                    text = stringResource(descRes),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }

            SwitchItem(
                title = stringResource(R.string.hydra_rescue_disable_modules_title),
                summary = stringResource(R.string.hydra_rescue_disable_modules_desc),
                checked = status.disableModulesOnRescue,
                enabled = !busy,
                colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                onCheckedChange = { checked ->
                    val prev = status
                    status = status.copy(disableModulesOnRescue = checked)
                    busy = true
                    scope.launch {
                        val ok = withContext(Dispatchers.IO) {
                            setHydraRescueConfig(disableModules = checked)
                        }
                        if (!ok) status = prev
                        busy = false
                        onStateChanged()
                    }
                },
            )

            SwitchItem(
                title = stringResource(R.string.hydra_rescue_bootloop_title),
                summary = stringResource(R.string.hydra_rescue_bootloop_desc, status.bootloopThreshold),
                checked = status.bootloopGuard,
                enabled = !busy,
                colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                onCheckedChange = { checked ->
                    val prev = status
                    status = status.copy(bootloopGuard = checked)
                    busy = true
                    scope.launch {
                        val ok = withContext(Dispatchers.IO) {
                            setHydraRescueConfig(bootloopGuard = checked)
                        }
                        if (!ok) status = prev
                        busy = false
                        onStateChanged()
                    }
                },
            )

            if (status.lastExportDir.isNotEmpty() || status.lastRescue.isNotEmpty()) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        if (status.lastExportDir.isNotEmpty()) {
                            Text(
                                text = stringResource(R.string.hydra_rescue_last_export, status.lastExportDir),
                                style = MaterialTheme.typography.labelSmall,
                                fontFamily = FontFamily.Monospace,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        if (status.lastRescue.isNotEmpty()) {
                            Text(
                                text = stringResource(R.string.hydra_rescue_last_event, status.lastRescue),
                                style = MaterialTheme.typography.labelSmall,
                                fontFamily = FontFamily.Monospace,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }
    }
}
