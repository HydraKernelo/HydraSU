package com.rifsxd.ksunext.ui.screen

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.Info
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

private const val HYDRA_CARD_MAX_BYTES = 16384

private const val HYDRA_CARD_SAMPLE_JSON = """{
  "schema": "hydrasu-card-v1",
  "title": "Demo Card",
  "subtitle": "Preview declarative module card.",
  "statusCmd": "echo active",
  "actions": [
    { "label": "Check", "cmd": "echo ok" },
    { "label": "Time", "cmd": "date +%H:%M:%S" }
  ]
}"""

internal data class HydraExtAction(
    val label: String,
    val cmd: String,
)

internal data class HydraExtCardModel(
    val moduleId: String,
    val schema: String,
    val title: String,
    val subtitle: String,
    val statusCmd: String,
    val statusText: String,
    val actions: List<HydraExtAction>,
)

internal fun parseHydraCardJson(raw: String, fallbackId: String): Result<HydraExtCardModel> = runCatching {
    val trimmed = raw.trim()
    require(trimmed.isNotEmpty()) { "JSON is empty" }
    require(trimmed.toByteArray(Charsets.UTF_8).size <= HYDRA_CARD_MAX_BYTES) { "Card JSON exceeds 16 KB limit" }
    val obj = JSONObject(trimmed)
    val schema = obj.optString("schema", "hydrasu-card-v1").trim()
    require(schema.isEmpty() || schema == "hydrasu-card-v1") { "Unsupported schema: $schema" }
    val title = obj.optString("title", "").trim()
    require(title.isNotEmpty()) { "Missing required field: title" }
    val subtitle = obj.optString("subtitle", "").trim()
    val statusCmd = obj.optString("statusCmd", "").trim()
    val actions = ArrayList<HydraExtAction>()
    val arr = obj.optJSONArray("actions")
    if (arr != null) {
        require(arr.length() <= 3) { "actions supports at most 3 entries (got ${arr.length()})" }
        for (i in 0 until arr.length()) {
            val act = arr.optJSONObject(i) ?: throw IllegalArgumentException("actions[$i] must be an object")
            val label = act.optString("label", "").trim()
            val cmd = act.optString("cmd", "").trim()
            require(label.isNotEmpty()) { "actions[$i] missing label" }
            require(cmd.isNotEmpty()) { "actions[$i] missing cmd" }
            actions.add(HydraExtAction(label = label, cmd = cmd))
        }
    }
    HydraExtCardModel(
        moduleId = fallbackId,
        schema = schema.ifEmpty { "hydrasu-card-v1" },
        title = title,
        subtitle = subtitle,
        statusCmd = statusCmd,
        statusText = "",
        actions = actions,
    )
}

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
        val parsed = parseHydraCardJson(raw, modId).getOrNull() ?: continue
        val statusText = if (parsed.statusCmd.isNotEmpty()) {
            val safeCmd = parsed.statusCmd.replace("'", "'\\''")
            runCatching {
                Shell.cmd("cd '$dir' && KSU_MODULE='$modId' timeout 4 sh -c '$safeCmd' 2>/dev/null")
                    .exec()
                    .out
                    .joinToString(" ")
                    .trim()
                    .take(120)
            }.getOrDefault("")
        } else {
            ""
        }
        cards.add(parsed.copy(statusText = statusText))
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
    var showValidator by remember { mutableStateOf(false) }

    LaunchedEffect(refreshTick) {
        cards = withContext(Dispatchers.IO) { loadModuleExtensionCards() }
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

            if (cards.isEmpty()) {
                Text(
                    text = stringResource(R.string.hydra_ext_cards_empty),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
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

            LiquidTonalButton(
                modifier = Modifier.fillMaxWidth(),
                onClick = { showValidator = true },
            ) {
                Icon(
                    imageVector = Icons.Outlined.Code,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.hydra_ext_validate_btn),
                    style = MaterialTheme.typography.labelLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }

    if (showValidator) {
        var jsonInput by remember { mutableStateOf(HYDRA_CARD_SAMPLE_JSON) }
        val validation = remember(jsonInput) { parseHydraCardJson(jsonInput, "preview_mod") }
        AlertDialog(
            onDismissRequest = { showValidator = false },
            title = { Text(stringResource(R.string.hydra_ext_validate_title)) },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    OutlinedTextField(
                        value = jsonInput,
                        onValueChange = { jsonInput = it },
                        minLines = 6,
                        maxLines = 12,
                        textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                        shape = RoundedCornerShape(6.dp),
                        modifier = Modifier.fillMaxWidth(),
                    )

                    val parsed = validation.getOrNull()
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Icon(
                                    imageVector = if (parsed != null) Icons.Outlined.CheckCircle else Icons.Outlined.Info,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                    tint = if (parsed != null) {
                                        MaterialTheme.colorScheme.onSurface
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                )
                                Text(
                                    text = stringResource(
                                        if (parsed != null) R.string.hydra_ext_validate_pass else R.string.hydra_ext_validate_fail
                                    ),
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                            if (parsed != null) {
                                Text(
                                    text = parsed.title,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                if (parsed.subtitle.isNotEmpty()) {
                                    Text(
                                        text = parsed.subtitle,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                if (parsed.actions.isNotEmpty()) {
                                    Text(
                                        text = parsed.actions.joinToString(" · ") { it.label },
                                        style = MaterialTheme.typography.labelSmall,
                                        fontFamily = FontFamily.Monospace,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            } else {
                                Text(
                                    text = validation.exceptionOrNull()?.message ?: "Invalid JSON",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontFamily = FontFamily.Monospace,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            },
            dismissButton = {
                TextButton(onClick = { jsonInput = HYDRA_CARD_SAMPLE_JSON }) {
                    Text(stringResource(R.string.hydra_ext_validate_sample))
                }
            },
            confirmButton = {
                TextButton(onClick = { showValidator = false }) {
                    Text(stringResource(android.R.string.ok))
                }
            },
        )
    }
}
