package com.rifsxd.ksunext.ui.screen

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Widgets
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.rifsxd.ksunext.R
import com.rifsxd.ksunext.ui.liquid.LiquidGlassCard
import com.rifsxd.ksunext.ui.liquid.LiquidTonalButton
import com.topjohnwu.superuser.Shell
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject

private data class HydraExtAction(
    val label: String,
    val cmd: String,
)

private data class HydraExtCardModel(
    val moduleId: String,
    val title: String,
    val subtitle: String,
    val statusText: String,
    val actions: List<HydraExtAction>,
)

private fun loadModuleExtensionCards(): List<HydraExtCardModel> {
    val listOut = runCatching {
        Shell.cmd("for f in /data/adb/modules/*/hydra_card.json; do [ -f \"\$f\" ] || continue; d=\$(dirname \"\$f\"); [ -f \"\$d/disable\" ] && continue; echo \"\$d\"; done 2>/dev/null")
            .exec()
            .out
            .map { it.trim() }
            .filter { it.isNotEmpty() }
    }.getOrDefault(emptyList())

    val cards = ArrayList<HydraExtCardModel>()
    for (dir in listOut) {
        val modId = dir.substringAfterLast('/')
        if (modId.isBlank() || modId.contains("'") || modId.contains("..")) continue
        val raw = runCatching {
            Shell.cmd("cat '$dir/hydra_card.json' 2>/dev/null").exec().out.joinToString("\n").trim()
        }.getOrDefault("")
        if (raw.isEmpty() || raw.length > 16384) continue
        runCatching {
            val obj = JSONObject(raw)
            val title = obj.optString("title", modId).trim().ifEmpty { modId }
            val subtitle = obj.optString("subtitle", "").trim()
            val statusCmd = obj.optString("statusCmd", "").trim()
            val statusText = if (statusCmd.isNotEmpty()) {
                val safeCmd = statusCmd.replace("'", "'\\''")
                Shell.cmd("cd '$dir' && KSU_MODULE='$modId' timeout 4 sh -c '$safeCmd' 2>/dev/null")
                    .exec()
                    .out
                    .joinToString(" ")
                    .trim()
                    .take(120)
            } else {
                ""
            }
            val actions = ArrayList<HydraExtAction>()
            val arr = obj.optJSONArray("actions")
            if (arr != null) {
                val limit = minOf(arr.length(), 3)
                for (i in 0 until limit) {
                    val act = arr.optJSONObject(i) ?: continue
                    val label = act.optString("label", "").trim()
                    val cmd = act.optString("cmd", "").trim()
                    if (label.isNotEmpty() && cmd.isNotEmpty()) {
                        actions.add(HydraExtAction(label = label, cmd = cmd))
                    }
                }
            }
            cards.add(
                HydraExtCardModel(
                    moduleId = modId,
                    title = title,
                    subtitle = subtitle,
                    statusText = statusText,
                    actions = actions,
                )
            )
        }
    }
    return cards
}

@Composable
fun HydraModuleExtensionsCard(
    refreshTick: Int,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var cards by remember { mutableStateOf<List<HydraExtCardModel>>(emptyList()) }
    var busyModule by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(refreshTick) {
        cards = withContext(Dispatchers.IO) { loadModuleExtensionCards() }
    }

    if (cards.isEmpty()) return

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
                    imageVector = Icons.Outlined.Widgets,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurface,
                )
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = stringResource(R.string.hydra_ext_cards_title),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = stringResource(R.string.hydra_ext_cards_desc),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            cards.forEach { card ->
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
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = card.title,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            Text(
                                text = card.moduleId,
                                style = MaterialTheme.typography.labelSmall,
                                fontFamily = FontFamily.Monospace,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        if (card.subtitle.isNotEmpty()) {
                            Text(
                                text = card.subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        if (card.statusText.isNotEmpty()) {
                            Text(
                                text = card.statusText,
                                style = MaterialTheme.typography.labelSmall,
                                fontFamily = FontFamily.Monospace,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                        if (card.actions.isNotEmpty()) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                card.actions.forEach { act ->
                                    LiquidTonalButton(
                                        modifier = Modifier.weight(1f),
                                        enabled = busyModule == null,
                                        onClick = {
                                            busyModule = card.moduleId
                                            scope.launch {
                                                val (ok, msg) = withContext(Dispatchers.IO) {
                                                    val safeCmd = act.cmd.replace("'", "'\\''")
                                                    val r = Shell.cmd(
                                                        "cd '/data/adb/modules/${card.moduleId}' && KSU_MODULE='${card.moduleId}' timeout 8 sh -c '$safeCmd' 2>&1"
                                                    ).exec()
                                                    r.isSuccess to r.out.joinToString(" ").trim().take(120)
                                                }
                                                cards = withContext(Dispatchers.IO) { loadModuleExtensionCards() }
                                                busyModule = null
                                                val fallback = context.getString(
                                                    if (ok) R.string.hydra_ext_action_ok else R.string.hydra_ext_action_fail
                                                )
                                                Toast.makeText(
                                                    context,
                                                    msg.ifEmpty { fallback },
                                                    Toast.LENGTH_SHORT,
                                                ).show()
                                            }
                                        },
                                    ) {
                                        Text(
                                            text = act.label,
                                            style = MaterialTheme.typography.labelMedium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
