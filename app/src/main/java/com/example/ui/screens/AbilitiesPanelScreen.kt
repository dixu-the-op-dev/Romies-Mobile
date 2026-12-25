package com.example.ui.screens

import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Hub
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.ai.McpCatalog
import com.example.ai.McpConnectorPreset
import com.example.ai.McpEcosystem
import com.example.data.local.McpServerEntity
import com.example.data.local.ReminderEntity
import com.example.data.local.RoamiesPreferences
import com.example.data.local.SkillEntity
import com.example.ui.PermissionStatus
import com.example.ui.theme.SuccessGreen
import com.example.ui.theme.iosStaggeredReveal
import org.json.JSONArray

private enum class AbilitiesSubTab(val id: String, val label: String) {
  CONNECTIONS("connections", "Connections"),
  ROUTINES("routines", "Routines"),
  SKILLS("skills", "Skills"),
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AbilitiesPanelScreen(
  preferences: RoamiesPreferences,
  permissions: PermissionStatus,
  reminders: List<ReminderEntity>,
  skills: List<SkillEntity>,
  mcpServers: List<McpServerEntity>,
  isDiscoveringMcp: Boolean,
  onToggleScreenVision: (Boolean) -> Unit,
  onToggleRemindersMemory: (Boolean) -> Unit,
  onToggleOpenAppsUrls: (Boolean) -> Unit,
  onToggleWebSearch: (Boolean) -> Unit,
  onToggleAccessibilityControl: (Boolean) -> Unit,
  onRequestScreenVision: () -> Unit,
  onAddReminder: (title: String, delayMinutes: Int, isRoutine: Boolean, hour: Int, minute: Int) -> Unit,
  onToggleReminderCompleted: (ReminderEntity) -> Unit,
  onDeleteReminder: (ReminderEntity) -> Unit,
  onAddSkill: (name: String, instruction: String) -> Unit,
  onDeleteSkill: (Long) -> Unit,
  onAddMcpServer: (name: String, url: String, apiKey: String) -> Unit,
  onConnectPresetMcpServer: (McpConnectorPreset, String, String) -> Unit = { _, _, _ -> },
  onRefreshMcpTools: (McpServerEntity) -> Unit,
  onToggleMcpServer: (McpServerEntity) -> Unit,
  onDeleteMcpServer: (Long) -> Unit,
  activeFocusBlock: com.example.focus.FocusBlock? = null,
  onStartFocusBlock: (Int, String) -> Unit = { _, _ -> },
  onStopFocusBlock: () -> Unit = {},
  onSaveFocusDistractions: (String) -> Unit = {},
  onToggleMorningBriefing: (Boolean) -> Unit = {},
  onRunMorningBriefingNow: () -> Unit = {},
  onToggleSafetyGuard: (Boolean) -> Unit = {},
) {
  val context = LocalContext.current
  var activeSubTab by remember { mutableStateOf(AbilitiesSubTab.CONNECTIONS) }

  var remTitle by remember { mutableStateOf("") }
  var isRoutine by remember { mutableStateOf(false) }
  var delayMinutes by remember { mutableIntStateOf(15) }
  var routineHour by remember { mutableIntStateOf(9) }

  var skillName by remember { mutableStateOf("") }
  var skillInstruction by remember { mutableStateOf("") }

  var mcpName by remember { mutableStateOf("") }
  var mcpUrl by remember { mutableStateOf("") }
  var mcpKey by remember { mutableStateOf("") }
  var selectedEcosystem by remember { mutableStateOf(McpEcosystem.ALL) }
  var catalogQuery by remember { mutableStateOf("") }
  var configuringPreset by remember { mutableStateOf<McpConnectorPreset?>(null) }

  configuringPreset?.let { preset ->
    val existing =
      mcpServers.firstOrNull {
        it.url.equals(preset.defaultUrl, ignoreCase = true) ||
          it.name.equals(preset.name, ignoreCase = true)
      }
    var dialogUrl by remember(preset.id) { mutableStateOf(existing?.url ?: preset.defaultUrl) }
    var dialogKey by remember(preset.id) { mutableStateOf(existing?.apiKey ?: "") }

    AlertDialog(
      onDismissRequest = { configuringPreset = null },
      title = { Text(preset.name, fontWeight = FontWeight.Bold) },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Text(preset.description, style = MaterialTheme.typography.bodySmall)
          Text(
            text = preset.authHint,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.primary,
          )
          OutlinedTextField(
            value = dialogUrl,
            onValueChange = { dialogUrl = it },
            label = { Text("MCP HTTP/SSE Endpoint URL") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("mcp_dialog_url_input"),
          )
          OutlinedTextField(
            value = dialogKey,
            onValueChange = { dialogKey = it },
            label = { Text("Bearer / PAT / API Key") },
            visualTransformation = PasswordVisualTransformation(),
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("mcp_dialog_token_input"),
          )
        }
      },
      confirmButton = {
        Button(
          onClick = {
            onConnectPresetMcpServer(preset, dialogUrl, dialogKey)
            configuringPreset = null
          },
          modifier = Modifier.testTag("mcp_dialog_confirm_btn"),
        ) {
          Text("Connect & Discover")
        }
      },
      dismissButton = {
        TextButton(onClick = { configuringPreset = null }) {
          Text("Cancel")
        }
      },
    )
  }

  LazyColumn(
    modifier = Modifier.fillMaxSize().testTag("panel_abilities"),
    contentPadding = PaddingValues(16.dp),
    verticalArrangement = Arrangement.spacedBy(14.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    // Sub-tab switcher: Connections | Routines | Skills
    item {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        AbilitiesSubTab.entries.forEach { tab ->
          FilterChip(
            selected = activeSubTab == tab,
            onClick = { activeSubTab = tab },
            colors = roamiesChipColors(),
            label = { Text(tab.label, fontWeight = FontWeight.SemiBold) },
            modifier = Modifier.weight(1f).testTag("abilities_subtab_${tab.id}"),
          )
        }
      }
    }

    when (activeSubTab) {
      AbilitiesSubTab.CONNECTIONS -> {
        item {
          PanelCard(modifier = Modifier.iosStaggeredReveal(0).testTag("abilities_connections_card")) {
            Text(
              text = "Connections & Autonomous Hands",
              style = MaterialTheme.typography.titleMedium,
              fontWeight = FontWeight.Bold,
            )
            Text(
              text = "Control Screen Vision, live Web Search, and zero-confirmation Accessibility Hands.",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            AbilityToggleRow(
              title = "Autonomous Hands (Accessibility)",
              subtitle = "Execute tap, long press, 4-way scroll, type, back & home automatically",
              checked = preferences.accessibilityControlEnabled,
              testTag = "toggle_accessibility_hands",
              onCheckedChange = onToggleAccessibilityControl,
            )
            Row(
              modifier = Modifier.fillMaxWidth(),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween,
            ) {
              StatusChip(
                granted = permissions.accessibilityConnected,
                positiveLabel = "Service Connected",
                negativeLabel =
                  if (permissions.accessibilityMalfunctioning) "Restart in Settings"
                  else "Service Disabled",
              )
              OutlinedButton(
                onClick = { context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) },
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier.testTag("open_accessibility_settings_btn"),
              ) {
                Text("Accessibility Settings")
              }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outline)

            AbilityToggleRow(
              title = "Safety Guardrails (HANDS_OFF)",
              subtitle = "Block autonomous taps & typing in password vaults, authenticators, and payment apps",
              checked = preferences.safetyGuardEnabled,
              testTag = "toggle_safety_guard",
              onCheckedChange = onToggleSafetyGuard,
            )

            HorizontalDivider(color = MaterialTheme.colorScheme.outline)

            AbilityToggleRow(
              title = "Web Search & Webpage Reader",
              subtitle = "Live web search and clean webpage text extraction",
              checked = preferences.webSearchEnabled,
              testTag = "toggle_web_search",
              onCheckedChange = onToggleWebSearch,
            )

            HorizontalDivider(color = MaterialTheme.colorScheme.outline)

            AbilityToggleRow(
              title = "Screen Vision",
              subtitle = "Single-frame capture on Double-Tap (Ask Screen)",
              checked = preferences.screenVisionEnabled,
              testTag = "toggle_screen_vision",
              onCheckedChange = onToggleScreenVision,
            )
            if (preferences.screenVisionEnabled && !permissions.screenVisionActive) {
              OutlinedButton(
                onClick = onRequestScreenVision,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary),
                modifier = Modifier.testTag("grant_screen_vision_inline"),
              ) {
                Text("Grant Screen Capture Now")
              }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outline)

            AbilityToggleRow(
              title = "Open Apps & URLs",
              subtitle = "Launch installed apps and links by voice or text",
              checked = preferences.openAppsUrlsEnabled,
              testTag = "toggle_open_apps_urls",
              onCheckedChange = onToggleOpenAppsUrls,
            )

            HorizontalDivider(color = MaterialTheme.colorScheme.outline)

            AbilityToggleRow(
              title = "Reminders, Routines & Auto-Memory",
              subtitle = "Schedule nudges and store personal facts in Room",
              checked = preferences.remindersMemoryEnabled,
              testTag = "toggle_reminders_memory",
              onCheckedChange = onToggleRemindersMemory,
            )
          }
        }

        item {
          val filteredPresets =
            remember(selectedEcosystem, catalogQuery) {
              val q = catalogQuery.trim().lowercase()
              McpCatalog.filterByEcosystem(selectedEcosystem).filter { preset ->
                q.isEmpty() ||
                  preset.name.lowercase().contains(q) ||
                  preset.description.lowercase().contains(q) ||
                  preset.sampleTools.any { it.lowercase().contains(q) }
              }
            }

          PanelCard(modifier = Modifier.iosStaggeredReveal(1).testTag("mcp_catalog_card")) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                Icon(
                  imageVector = Icons.Default.Hub,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.primary,
                )
                Text(
                  text = "All AI Connectors & MCPs",
                  style = MaterialTheme.typography.titleMedium,
                  fontWeight = FontWeight.Bold,
                )
              }
              StatusChip(
                granted = true,
                positiveLabel = "${McpCatalog.presets.size} Integrations",
                negativeLabel = "",
              )
            }
            Text(
              text = "Built-in ChatGPT, Gemini, Claude & Holmes AI integrations. Instant servers work natively on-device; remote servers connect via HTTP/SSE MCP.",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            OutlinedTextField(
              value = catalogQuery,
              onValueChange = { catalogQuery = it },
              label = { Text("Search connectors (GitHub, Datadog, K8s, Notion...)") },
              leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
              singleLine = true,
              modifier = Modifier.fillMaxWidth().testTag("mcp_catalog_search"),
            )

            FlowRow(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(6.dp),
              verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              McpEcosystem.entries.forEach { eco ->
                FilterChip(
                  selected = selectedEcosystem == eco,
                  onClick = { selectedEcosystem = eco },
                  label = { Text(eco.label) },
                  modifier = Modifier.testTag("mcp_filter_${eco.id}"),
                )
              }
            }

            filteredPresets.forEach { preset ->
              val existingServer =
                mcpServers.firstOrNull {
                  it.url.equals(preset.defaultUrl, ignoreCase = true) ||
                    it.name.equals(preset.name, ignoreCase = true)
                }
              val isConnected = existingServer?.isEnabled == true

              HorizontalDivider(color = MaterialTheme.colorScheme.outline)
              Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(6.dp),
              ) {
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.SpaceBetween,
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Column(modifier = Modifier.weight(1f)) {
                    Text(
                      text = preset.name,
                      style = MaterialTheme.typography.bodyLarge,
                      fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                      text = preset.ecosystemBadges,
                      style = MaterialTheme.typography.labelSmall,
                      color = MaterialTheme.colorScheme.primary,
                    )
                  }
                  if (isConnected) {
                    Surface(
                      shape = RoundedCornerShape(999.dp),
                      color = SuccessGreen.copy(alpha = 0.14f),
                    ) {
                      Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                      ) {
                        Icon(
                          imageVector = Icons.Default.CheckCircle,
                          contentDescription = null,
                          tint = SuccessGreen,
                          modifier = Modifier.size(14.dp),
                        )
                        Text(
                          text = "Active",
                          style = MaterialTheme.typography.labelSmall,
                          color = SuccessGreen,
                        )
                      }
                    }
                  }
                }
                Text(
                  text = preset.description,
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                  text = "Tools: ${preset.sampleTools.joinToString(", ")}",
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.End,
                ) {
                  if (isConnected && preset.isBuiltInLocal) {
                    OutlinedButton(
                      onClick = { existingServer?.let(onToggleMcpServer) },
                      border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                      modifier = Modifier.testTag("mcp_preset_btn_${preset.id}"),
                    ) {
                      Text("Enabled (Tap to Pause)")
                    }
                  } else if (!preset.requiresAuth && !isConnected) {
                    Button(
                      onClick = { onConnectPresetMcpServer(preset, preset.defaultUrl, "") },
                      enabled = !isDiscoveringMcp,
                      modifier = Modifier.testTag("mcp_preset_btn_${preset.id}"),
                    ) {
                      Text("Enable Now")
                    }
                  } else {
                    OutlinedButton(
                      onClick = { configuringPreset = preset },
                      border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary),
                      modifier = Modifier.testTag("mcp_preset_btn_${preset.id}"),
                    ) {
                      Text(if (isConnected) "Reconfigure" else "Configure")
                    }
                  }
                }
              }
            }
          }
        }

        item {
          PanelCard(modifier = Modifier.iosStaggeredReveal(2).testTag("mcp_servers_card")) {
            Text(
              text = "MCP Servers (${mcpServers.size})",
              style = MaterialTheme.typography.titleMedium,
              fontWeight = FontWeight.Bold,
            )
            Text(
              text = "Connect remote SSE/HTTP MCP servers to discover external tools automatically.",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            OutlinedTextField(
              value = mcpName,
              onValueChange = { mcpName = it },
              label = { Text("Server name (e.g., Notion / GitHub)") },
              singleLine = true,
              modifier = Modifier.fillMaxWidth().testTag("mcp_name_input"),
            )
            OutlinedTextField(
              value = mcpUrl,
              onValueChange = { mcpUrl = it },
              label = { Text("MCP HTTP/SSE URL") },
              singleLine = true,
              modifier = Modifier.fillMaxWidth().testTag("mcp_url_input"),
            )
            OutlinedTextField(
              value = mcpKey,
              onValueChange = { mcpKey = it },
              label = { Text("Bearer / API Key (Optional)") },
              visualTransformation = PasswordVisualTransformation(),
              singleLine = true,
              modifier = Modifier.fillMaxWidth().testTag("mcp_key_input"),
            )
            Button(
              onClick = {
                onAddMcpServer(mcpName, mcpUrl, mcpKey)
                mcpName = ""
                mcpUrl = ""
                mcpKey = ""
              },
              enabled = !isDiscoveringMcp,
              modifier = Modifier.fillMaxWidth().testTag("add_mcp_server_button"),
            ) {
              if (isDiscoveringMcp) {
                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
              } else {
                Text("Connect & Discover Tools")
              }
            }

            mcpServers.forEach { srv ->
              val toolCount =
                runCatching { JSONArray(srv.discoveredToolsJson).length() }.getOrDefault(0)
              HorizontalDivider(color = MaterialTheme.colorScheme.outline)
              Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                Column(modifier = Modifier.weight(1f)) {
                  Text(srv.name, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
                  Text(
                    "${srv.url} • $toolCount tool(s)",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
                IconButton(onClick = { onRefreshMcpTools(srv) }) {
                  Icon(Icons.Default.Refresh, contentDescription = "Rediscover MCP tools")
                }
                Switch(checked = srv.isEnabled, onCheckedChange = { onToggleMcpServer(srv) })
                IconButton(onClick = { onDeleteMcpServer(srv.id) }) {
                  Icon(Icons.Default.DeleteOutline, contentDescription = "Delete MCP server")
                }
              }
            }
          }
        }
      }

      AbilitiesSubTab.ROUTINES -> {
        item {
          PanelCard(modifier = Modifier.iosStaggeredReveal(3).testTag("routines_scheduler_card")) {
            Text(
              text = "Routines & Exact Reminders (${reminders.size})",
              style = MaterialTheme.typography.titleMedium,
              fontWeight = FontWeight.Bold,
            )
            OutlinedTextField(
              value = remTitle,
              onValueChange = { remTitle = it },
              label = { Text("Routine or reminder title") },
              singleLine = true,
              modifier = Modifier.fillMaxWidth().testTag("routine_title_input"),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              FilterChip(
                selected = !isRoutine,
                onClick = { isRoutine = false },
                label = { Text("One-time Nudge") },
                modifier = Modifier.testTag("chip_one_time_nudge"),
              )
              FilterChip(
                selected = isRoutine,
                onClick = { isRoutine = true },
                label = { Text("Daily Routine") },
                modifier = Modifier.testTag("chip_daily_routine"),
              )
            }
            if (!isRoutine) {
              Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(5, 15, 30, 60).forEach { mins ->
                  FilterChip(
                    selected = delayMinutes == mins,
                    onClick = { delayMinutes = mins },
                    label = { Text("In ${mins}m") },
                  )
                }
              }
            } else {
              Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(8, 12, 18, 21).forEach { hr ->
                  FilterChip(
                    selected = routineHour == hr,
                    onClick = { routineHour = hr },
                    label = { Text("%02d:00".format(hr)) },
                  )
                }
              }
            }
            Button(
              onClick = {
                if (remTitle.isNotBlank()) {
                  onAddReminder(remTitle, delayMinutes, isRoutine, routineHour, 0)
                  remTitle = ""
                }
              },
              modifier = Modifier.fillMaxWidth().testTag("schedule_routine_button"),
            ) {
              Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(Modifier.size(6.dp))
              Text("Schedule Nudge")
            }

            reminders.forEach { rem ->
              HorizontalDivider(color = MaterialTheme.colorScheme.outline)
              Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Checkbox(
                  checked = rem.isCompleted,
                  onCheckedChange = { onToggleReminderCompleted(rem) },
                )
                Column(modifier = Modifier.weight(1f)) {
                  Text(rem.title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                  if (rem.isRoutine && rem.routineLabel.isNotBlank()) {
                    Text(
                      rem.routineLabel,
                      style = MaterialTheme.typography.labelSmall,
                      color = MaterialTheme.colorScheme.primary,
                    )
                  }
                }
                IconButton(onClick = { onDeleteReminder(rem) }) {
                  Icon(Icons.Default.DeleteOutline, contentDescription = "Delete reminder")
                }
              }
            }
          }
        }

        item {
          var focusMinutes by remember { mutableIntStateOf(25) }
          var focusTask by remember { mutableStateOf("") }
          var distractionsInput by remember(preferences.focusDistractions) {
            mutableStateOf(preferences.focusDistractions)
          }

          PanelCard(modifier = Modifier.iosStaggeredReveal(1).testTag("focus_mode_card")) {
            Text(
              text = "Focus Mode",
              style = MaterialTheme.typography.titleMedium,
              fontWeight = FontWeight.Bold,
            )
            Text(
              text = "Timed work block that watches foreground apps via Accessibility and nudges playfully if you drift.",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (activeFocusBlock != null) {
              Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth(),
              ) {
                Row(
                  modifier = Modifier.fillMaxWidth().padding(12.dp),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                  Column(modifier = Modifier.weight(1f)) {
                    Text(
                      text = "Active • ${activeFocusBlock.formattedRemaining()} left",
                      style = MaterialTheme.typography.bodyMedium,
                      fontWeight = FontWeight.Bold,
                      color = MaterialTheme.colorScheme.primary,
                    )
                    if (activeFocusBlock.task.isNotBlank()) {
                      Text(
                        text = activeFocusBlock.task,
                        style = MaterialTheme.typography.bodySmall,
                      )
                    }
                    if (activeFocusBlock.drifts > 0) {
                      Text(
                        text = "Drifts caught: ${activeFocusBlock.drifts}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                      )
                    }
                  }
                  OutlinedButton(
                    onClick = onStopFocusBlock,
                    modifier = Modifier.testTag("focus_stop_button"),
                  ) {
                    Text("End")
                  }
                }
              }
            } else {
              OutlinedTextField(
                value = focusTask,
                onValueChange = { focusTask = it },
                label = { Text("What are you focusing on? (optional)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("focus_task_input"),
              )
              Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(15, 25, 45, 60).forEach { mins ->
                  FilterChip(
                    selected = focusMinutes == mins,
                    onClick = { focusMinutes = mins },
                    colors = roamiesChipColors(),
                    label = { Text("${mins}m") },
                  )
                }
              }
              Button(
                onClick = {
                  onStartFocusBlock(focusMinutes, focusTask)
                  focusTask = ""
                },
                modifier = Modifier.fillMaxWidth().testTag("focus_start_button"),
              ) {
                Text("Start ${focusMinutes}m Focus Block")
              }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outline)
            OutlinedTextField(
              value = distractionsInput,
              onValueChange = { distractionsInput = it },
              label = { Text("Custom distractions (comma-separated)") },
              placeholder = { Text("youtube.com, Reddit, Instagram, TikTok") },
              singleLine = true,
              modifier = Modifier.fillMaxWidth().testTag("focus_distractions_input"),
            )
            OutlinedButton(
              onClick = { onSaveFocusDistractions(distractionsInput) },
              modifier = Modifier.fillMaxWidth().testTag("focus_save_distractions_button"),
            ) {
              Text("Save Distraction List")
            }
          }
        }

        item {
          PanelCard(modifier = Modifier.iosStaggeredReveal(2).testTag("morning_briefing_card")) {
            AbilityToggleRow(
              title = "Morning Briefing",
              subtitle = "In-character daily summary of due & overdue reminders (4 AM day rollover)",
              checked = preferences.morningBriefingEnabled,
              testTag = "toggle_morning_briefing",
              onCheckedChange = onToggleMorningBriefing,
            )
            OutlinedButton(
              onClick = onRunMorningBriefingNow,
              border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary),
              modifier = Modifier.fillMaxWidth().testTag("run_morning_briefing_button"),
            ) {
              Text("Brief Me Now", color = MaterialTheme.colorScheme.primary)
            }
          }
        }
      }

      AbilitiesSubTab.SKILLS -> {
        item {
          PanelCard(modifier = Modifier.iosStaggeredReveal(4).testTag("skills_manager_card")) {
            Text(
              text = "Learned Skills (${skills.size})",
              style = MaterialTheme.typography.titleMedium,
              fontWeight = FontWeight.Bold,
            )
            Text(
              text = "Say \"remember how to do this\", let Learn Skills auto-capture multi-step tasks, or add a reusable skill below.",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            OutlinedTextField(
              value = skillName,
              onValueChange = { skillName = it },
              label = { Text("Skill name (e.g., Morning Tech Summary)") },
              singleLine = true,
              modifier = Modifier.fillMaxWidth().testTag("skill_name_input"),
            )
            OutlinedTextField(
              value = skillInstruction,
              onValueChange = { skillInstruction = it },
              label = { Text("Steps / instruction") },
              modifier = Modifier.fillMaxWidth().testTag("skill_instruction_input"),
            )
            Button(
              onClick = {
                if (skillName.isNotBlank() && skillInstruction.isNotBlank()) {
                  onAddSkill(skillName, skillInstruction)
                  skillName = ""
                  skillInstruction = ""
                }
              },
              modifier = Modifier.fillMaxWidth().testTag("add_skill_button"),
            ) {
              Text("Save Skill")
            }

            skills.forEach { skill ->
              HorizontalDivider(color = MaterialTheme.colorScheme.outline)
              Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Column(modifier = Modifier.weight(1f)) {
                  Text(skill.name, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                  Text(
                    skill.instruction,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
                IconButton(onClick = { onDeleteSkill(skill.id) }) {
                  Icon(Icons.Default.DeleteOutline, contentDescription = "Delete skill")
                }
              }
            }
          }
        }
      }
    }
  }
}

@Composable
private fun AbilityToggleRow(
  title: String,
  subtitle: String,
  checked: Boolean,
  testTag: String,
  onCheckedChange: (Boolean) -> Unit,
) {
  Row(
    modifier = Modifier.fillMaxWidth(),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    Column(modifier = Modifier.weight(1f)) {
      Text(title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
      Text(
        subtitle,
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
