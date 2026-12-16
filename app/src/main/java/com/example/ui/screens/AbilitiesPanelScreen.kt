package com.example.ui.screens

import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Refresh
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
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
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
import com.example.data.local.McpServerEntity
import com.example.data.local.ReminderEntity
import com.example.data.local.RoamiesPreferences
import com.example.data.local.SkillEntity
import com.example.ui.PermissionStatus
import org.json.JSONArray

private enum class AbilitiesSubTab(val id: String, val label: String) {
  CONNECTIONS("connections", "Connections"),
  ROUTINES("routines", "Routines"),
  SKILLS("skills", "Skills"),
}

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
  onRefreshMcpTools: (McpServerEntity) -> Unit,
  onToggleMcpServer: (McpServerEntity) -> Unit,
  onDeleteMcpServer: (Long) -> Unit,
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
            label = { Text(tab.label) },
            modifier = Modifier.weight(1f).testTag("abilities_subtab_${tab.id}"),
          )
        }
      }
    }

    when (activeSubTab) {
      AbilitiesSubTab.CONNECTIONS -> {
        item {
          PanelCard(modifier = Modifier.testTag("abilities_connections_card")) {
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
          PanelCard(modifier = Modifier.testTag("mcp_servers_card")) {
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
          PanelCard(modifier = Modifier.testTag("routines_scheduler_card")) {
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
      }

      AbilitiesSubTab.SKILLS -> {
        item {
          PanelCard(modifier = Modifier.testTag("skills_manager_card")) {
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
