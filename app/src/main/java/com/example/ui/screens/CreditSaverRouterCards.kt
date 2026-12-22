package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Savings
import androidx.compose.material.icons.filled.TravelExplore
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.RoamiesPreferences
import com.example.data.model.CreditSaverStats
import com.example.data.model.RouterEndpointEntry
import com.example.data.model.RouterPreset
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.SuccessGreen
import com.example.ui.theme.WarningAmber
import java.util.UUID
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CreditSaverControlCard(
  preferences: RoamiesPreferences,
  stats: CreditSaverStats,
  onToggleCreditSaver: (Boolean) -> Unit,
  onToggleGrokCreditSaver: (Boolean) -> Unit,
  onToggleUiTreeFirst: (Boolean) -> Unit,
  onToggleFrameDiff: (Boolean) -> Unit,
  onToggleGeminiLive: (Boolean) -> Unit,
  onChangeMaxAgentSteps: (Int) -> Unit,
  onResetStats: () -> Unit,
) {
  PanelCard(modifier = Modifier.testTag("credit_saver_card")) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.weight(1f),
      ) {
        Icon(
          imageVector = Icons.Default.Savings,
          contentDescription = "Credit Saver",
          tint = MaterialTheme.colorScheme.primary,
        )
        Column {
          Text(
            text = "4-Layer Credit Saver & Speed Engine",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
          )
          Text(
            text = "Zero-credit local intents, UI-tree-first taps, frame-diff skips & tiered routing.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }
      IconButton(
        onClick = onResetStats,
        modifier = Modifier.testTag("credit_saver_reset_stats_button"),
      ) {
        Icon(
          imageVector = Icons.Default.Refresh,
          contentDescription = "Reset credit saver stats",
        )
      }
    }

    FlowRow(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(8.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      MetricPill(label = "Local Hits", value = stats.localFastHits.toString(), tag = "stat_local_hits")
      MetricPill(label = "Vision Skips", value = stats.visionSkips.toString(), tag = "stat_vision_skips")
      MetricPill(
        label = "Est. Saved",
        value = formatCompactTokens(stats.estimatedTokensSaved),
        tag = "stat_tokens_saved",
      )
      MetricPill(
        label = "Failovers",
        value = stats.failoverCount.toString(),
        tag = "stat_failovers",
      )
    }

    Surface(
      shape = RoundedCornerShape(10.dp),
      color = MaterialTheme.colorScheme.primary.copy(alpha = 0.10f),
      border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
      modifier = Modifier.fillMaxWidth().testTag("active_router_telemetry_banner"),
    ) {
      Text(
        text = "Active Route: ${stats.activeRouterLabel} (Key #${stats.activeKeyIndex + 1})",
        style = MaterialTheme.typography.labelMedium,
        fontFamily = JetBrainsMonoFontFamily,
        color = MaterialTheme.colorScheme.primary,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
      )
    }

    HorizontalDivider(color = MaterialTheme.colorScheme.outline)

    SettingSwitchRow(
      title = "Credit Saver (4-Layer)",
      subtitle = "Enables local fast path, prompt trimming & fast-tier routing",
      checked = preferences.creditSaverEnabled,
      onCheckedChange = onToggleCreditSaver,
      testTag = "toggle_credit_saver",
    )
    SettingSwitchRow(
      title = "Grok Credit Saver",
      subtitle = "Uses grok-3-mini for text/simple tasks and grok-2-vision-1212 only for vision",
      checked = preferences.grokCreditSaverEnabled,
      onCheckedChange = onToggleGrokCreditSaver,
      testTag = "toggle_grok_credit_saver",
    )
    SettingSwitchRow(
      title = "UI-Tree-First Vision",
      subtitle = "Reads accessibility nodes before sending screenshots on tap/scroll goals",
      checked = preferences.uiTreeFirstEnabled,
      onCheckedChange = onToggleUiTreeFirst,
      testTag = "toggle_ui_tree_first",
    )
    SettingSwitchRow(
      title = "Frame-Diff Skip",
      subtitle = "Skips redundant screenshot uploads when the screen barely changed",
      checked = preferences.frameDiffEnabled,
      onCheckedChange = onToggleFrameDiff,
      testTag = "toggle_frame_diff",
    )
    SettingSwitchRow(
      title = "Gemini Live WebSocket Mode",
      subtitle = "Optional streaming session using your Gemini API key (hybrid default is off)",
      checked = preferences.geminiLiveModeEnabled,
      onCheckedChange = onToggleGeminiLive,
      testTag = "toggle_gemini_live_mode",
    )

    HorizontalDivider(color = MaterialTheme.colorScheme.outline)

    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Text(
        text = "Max Agent Steps per Task",
        style = MaterialTheme.typography.bodyMedium,
        fontWeight = FontWeight.Medium,
      )
      Surface(
        shape = RoundedCornerShape(999.dp),
        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
      ) {
        Text(
          text = "${preferences.maxAgentSteps} steps",
          style = MaterialTheme.typography.labelMedium,
          color = MaterialTheme.colorScheme.primary,
          modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp),
        )
      }
    }
    Slider(
      value = preferences.maxAgentSteps.toFloat(),
      onValueChange = { onChangeMaxAgentSteps(it.roundToInt().coerceIn(2, 10)) },
      valueRange = 2f..10f,
      steps = 7,
      colors =
        SliderDefaults.colors(
          thumbColor = MaterialTheme.colorScheme.secondary,
          activeTrackColor = MaterialTheme.colorScheme.primary,
          inactiveTrackColor = MaterialTheme.colorScheme.outline,
        ),
      modifier = Modifier.testTag("max_agent_steps_slider"),
    )
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RouterPoolCard(
  routers: List<RouterEndpointEntry>,
  isDiscoveringOpenRouter: Boolean,
  openRouterFreeModels: List<String>,
  openRouterApiKeyHint: String,
  onUpsertRouter: (RouterEndpointEntry) -> Unit,
  onToggleRouter: (String, Boolean) -> Unit,
  onDeleteRouter: (String) -> Unit,
  onClearCooldown: (String) -> Unit,
  onDiscoverOpenRouterFree: (String) -> Unit,
) {
  var nameInput by remember { mutableStateOf("") }
  var baseUrlInput by remember { mutableStateOf(RouterPreset.OPENROUTER_FREE.baseUrl) }
  var keysInput by remember { mutableStateOf("") }
  var defaultModelInput by remember { mutableStateOf(RouterPreset.OPENROUTER_FREE.defaultModel) }
  var fastModelInput by remember { mutableStateOf(RouterPreset.OPENROUTER_FREE.fastModel) }
  var visionModelInput by remember { mutableStateOf(RouterPreset.OPENROUTER_FREE.visionModel) }
  var formError by remember { mutableStateOf<String?>(null) }

  PanelCard(modifier = Modifier.testTag("router_pool_card")) {
    Text(
      text = "Unlimited Free-Router & Multi-Key Pool",
      style = MaterialTheme.typography.titleMedium,
      fontWeight = FontWeight.Bold,
    )
    Text(
      text = "Add unlimited OpenAI-compatible routers (OpenRouter :free, OmniRoute/OmniRouter, Cerebras, Mistral, SambaNova, GitHub Models, NVIDIA NIM, HF Router, or custom) and multiple keys separated by commas or newlines. Provider free-tier limits vary over time; pooling reduces interruptions via automatic 429 failover.",
      style = MaterialTheme.typography.bodySmall,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )

    Text(
      text = "Quick-Fill Presets",
      style = MaterialTheme.typography.labelLarge,
      color = MaterialTheme.colorScheme.primary,
    )
    FlowRow(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(8.dp),
      verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      RouterPreset.entries.forEach { preset ->
        FilterChip(
          selected = baseUrlInput.equals(preset.baseUrl, ignoreCase = true),
          onClick = {
            nameInput = preset.displayName
            baseUrlInput = preset.baseUrl
            defaultModelInput = preset.defaultModel
            fastModelInput = preset.fastModel
            visionModelInput = preset.visionModel
            formError = null
          },
          colors = roamiesChipColors(),
          label = { Text(preset.displayName) },
          modifier = Modifier.testTag("router_preset_${preset.id}"),
        )
      }
    }

    OutlinedButton(
      onClick = {
        val candidateKey =
          keysInput
            .split(',', ';', '\n', '\r')
            .map { it.trim() }
            .firstOrNull { it.isNotEmpty() }
            ?: openRouterApiKeyHint
        onDiscoverOpenRouterFree(candidateKey)
      },
      enabled = !isDiscoveringOpenRouter,
      border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.6f)),
      modifier = Modifier.fillMaxWidth().testTag("discover_openrouter_free_button"),
    ) {
      if (isDiscoveringOpenRouter) {
        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
        Spacer(Modifier.size(8.dp))
        Text("Loading OpenRouter :free Catalog...")
      } else {
        Icon(
          imageVector = Icons.Default.TravelExplore,
          contentDescription = null,
          modifier = Modifier.size(18.dp),
        )
        Spacer(Modifier.size(8.dp))
        Text("Discover OpenRouter :free Models")
      }
    }

    if (openRouterFreeModels.isNotEmpty()) {
      Text(
        text = "Tap a discovered :free model to assign it:",
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
      FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        openRouterFreeModels.take(12).forEach { modelId ->
          FilterChip(
            selected = defaultModelInput == modelId,
            onClick = {
              defaultModelInput = modelId
              fastModelInput = modelId
              if (
                modelId.contains("vision", ignoreCase = true) ||
                  modelId.contains("vl", ignoreCase = true) ||
                  modelId.contains("scout", ignoreCase = true)
              ) {
                visionModelInput = modelId
              }
            },
            colors = roamiesChipColors(),
            label = { Text(modelId, maxLines = 1, overflow = TextOverflow.Ellipsis) },
            modifier = Modifier.testTag("discovered_free_model_chip"),
          )
        }
      }
    }

    HorizontalDivider(color = MaterialTheme.colorScheme.outline)

    OutlinedTextField(
      value = nameInput,
      onValueChange = {
        nameInput = it
        formError = null
      },
      label = { Text("Router Name (e.g., OpenRouter Backup)") },
      singleLine = true,
      modifier = Modifier.fillMaxWidth().testTag("router_name_input"),
    )
    OutlinedTextField(
      value = baseUrlInput,
      onValueChange = {
        baseUrlInput = it
        formError = null
      },
      label = { Text("Base URL (http:// or https://)") },
      singleLine = true,
      modifier = Modifier.fillMaxWidth().testTag("router_base_url_input"),
    )
    OutlinedTextField(
      value = keysInput,
      onValueChange = { keysInput = it },
      label = { Text("API Keys (comma or newline separated, optional for local)") },
      minLines = 1,
      maxLines = 3,
      modifier = Modifier.fillMaxWidth().testTag("router_keys_input"),
    )
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      OutlinedTextField(
        value = defaultModelInput,
        onValueChange = { defaultModelInput = it },
        label = { Text("Default Model") },
        singleLine = true,
        modifier = Modifier.weight(1f).testTag("router_default_model_input"),
      )
      OutlinedTextField(
        value = fastModelInput,
        onValueChange = { fastModelInput = it },
        label = { Text("Fast Model") },
        singleLine = true,
        modifier = Modifier.weight(1f).testTag("router_fast_model_input"),
      )
    }
    OutlinedTextField(
      value = visionModelInput,
      onValueChange = { visionModelInput = it },
      label = { Text("Vision Model") },
      singleLine = true,
      modifier = Modifier.fillMaxWidth().testTag("router_vision_model_input"),
    )

    if (!formError.isNullOrBlank()) {
      Text(
        text = formError.orEmpty(),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.error,
        modifier = Modifier.testTag("router_form_error"),
      )
    }

    Button(
      onClick = {
        val cleanUrl = baseUrlInput.trim().trimEnd('/')
        if (!(cleanUrl.startsWith("http://") || cleanUrl.startsWith("https://"))) {
          formError = "Base URL must start with http:// or https://"
          return@Button
        }
        val parsedKeys =
          keysInput
            .split(',', ';', '\n', '\r')
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
        val defModel = defaultModelInput.trim().ifBlank { "openrouter/free" }
        val cleanName = nameInput.trim().ifBlank { "Custom Router (${cleanUrl.substringAfter("://").substringBefore('/')})" }
        onUpsertRouter(
          RouterEndpointEntry(
            id = "router_${UUID.randomUUID().toString().take(8)}",
            name = cleanName,
            baseUrl = cleanUrl,
            apiKeys = parsedKeys,
            defaultModel = defModel,
            fastModel = fastModelInput.trim().ifBlank { defModel },
            visionModel = visionModelInput.trim().ifBlank { defModel },
            isFreeRouter = true,
            enabled = true,
          )
        )
        nameInput = ""
        keysInput = ""
        formError = null
      },
      modifier = Modifier.fillMaxWidth().testTag("add_router_endpoint_button"),
    ) {
      Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
      Spacer(Modifier.size(6.dp))
      Text("Add Router to Failover Pool")
    }

    if (routers.isEmpty()) {
      Text(
        text = "No extra routers added yet. Add OpenRouter Free Pool, OmniRoute, or any compatible endpoint above for automatic quota failover.",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(top = 4.dp),
      )
    } else {
      HorizontalDivider(color = MaterialTheme.colorScheme.outline)
      val nowMs = System.currentTimeMillis()
      routers.forEach { router ->
        val coolingDown = router.cooldownUntilMs > nowMs
        val cooldownSec = if (coolingDown) ((router.cooldownUntilMs - nowMs) / 1000L).coerceAtLeast(1L) else 0L
        Surface(
          shape = RoundedCornerShape(14.dp),
          color = MaterialTheme.colorScheme.surfaceVariant,
          border =
            BorderStroke(
              1.dp,
              when {
                coolingDown -> WarningAmber.copy(alpha = 0.7f)
                router.enabled -> MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)
                else -> MaterialTheme.colorScheme.outline
              },
            ),
          modifier = Modifier.fillMaxWidth().testTag("router_item_${router.id}"),
        ) {
          Column(
            modifier = Modifier.fillMaxWidth().padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = router.name,
                  style = MaterialTheme.typography.bodyLarge,
                  fontWeight = FontWeight.SemiBold,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
                Text(
                  text = router.baseUrl,
                  style = MaterialTheme.typography.labelSmall,
                  fontFamily = JetBrainsMonoFontFamily,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
              }
              Switch(
                checked = router.enabled,
                onCheckedChange = { onToggleRouter(router.id, it) },
                modifier = Modifier.testTag("router_toggle_${router.id}"),
              )
            }

            Text(
              text = "Model: ${router.defaultModel} • Keys: ${router.apiKeys.size} • Reqs: ${router.totalRequests} • 429s: ${router.failed429Count}",
              style = MaterialTheme.typography.bodySmall,
              color = if (coolingDown) WarningAmber else SuccessGreen,
            )

            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              if (coolingDown) {
                OutlinedButton(
                  onClick = { onClearCooldown(router.id) },
                  border = BorderStroke(1.dp, WarningAmber.copy(alpha = 0.7f)),
                  modifier = Modifier.testTag("router_reset_cooldown_${router.id}"),
                ) {
                  Text("Cooldown ${cooldownSec}s • Reset")
                }
              } else {
                Spacer(Modifier.size(0.dp))
              }
              IconButton(
                onClick = { onDeleteRouter(router.id) },
                modifier = Modifier.testTag("router_delete_${router.id}"),
              ) {
                Icon(
                  imageVector = Icons.Default.DeleteOutline,
                  contentDescription = "Delete ${router.name}",
                  tint = MaterialTheme.colorScheme.error,
                )
              }
            }
          }
        }
      }
    }
  }
}

@Composable
private fun MetricPill(label: String, value: String, tag: String) {
  Surface(
    shape = RoundedCornerShape(12.dp),
    color = MaterialTheme.colorScheme.surfaceVariant,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
    modifier = Modifier.testTag(tag),
  ) {
    Column(
      modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      Text(
        text = value,
        style = MaterialTheme.typography.titleSmall,
        fontFamily = JetBrainsMonoFontFamily,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.primary,
      )
      Text(
        text = label,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
  }
}

@Composable
private fun SettingSwitchRow(
  title: String,
  subtitle: String,
  checked: Boolean,
  onCheckedChange: (Boolean) -> Unit,
  testTag: String,
) {
  Row(
    modifier = Modifier.fillMaxWidth(),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
      Text(
        text = title,
        style = MaterialTheme.typography.bodyMedium,
        fontWeight = FontWeight.SemiBold,
      )
      Text(
        text = subtitle,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
    Switch(
      checked = checked,
      onCheckedChange = onCheckedChange,
      modifier = Modifier.testTag(testTag),
    )
  }
}

private fun formatCompactTokens(tokens: Long): String =
  when {
    tokens >= 1_000_000L -> String.format(java.util.Locale.US, "%.1fM", tokens / 1_000_000f)
    tokens >= 1_000L -> String.format(java.util.Locale.US, "%.1fk", tokens / 1_000f)
    else -> tokens.toString()
  }
