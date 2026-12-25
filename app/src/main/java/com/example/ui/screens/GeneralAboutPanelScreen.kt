package com.example.ui.screens

import com.example.ui.theme.iosStaggeredReveal

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Download
import androidx.compose.material3.AlertDialog
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.local.RoamiesPreferences
import com.example.data.model.ThemeMode
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

@Composable
fun GeneralAboutPanelScreen(
  preferences: RoamiesPreferences,
  onSelectTheme: (ThemeMode) -> Unit,
  onChangeOpacity: (Float) -> Unit,
  onToggleLearnSkills: (Boolean) -> Unit,
  onToggleStartOnBoot: (Boolean) -> Unit,
  onOpenSetupWizard: () -> Unit,
  onBuildExportJson: suspend () -> String,
  onClearMemory: () -> Unit,
  onBuildDiagnosticsReport: suspend () -> String = { "" },
) {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  var showClearConfirm by remember { mutableStateOf(false) }

  val exportLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
      if (uri != null) {
        scope.launch {
          val json = onBuildExportJson()
          context.contentResolver.openOutputStream(uri)?.use { out ->
            out.write(json.toByteArray(Charsets.UTF_8))
          }
        }
      }
    }

  val diagnosticsLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/plain")) { uri ->
      if (uri != null) {
        scope.launch {
          val report = onBuildDiagnosticsReport()
          context.contentResolver.openOutputStream(uri)?.use { out ->
            out.write(report.toByteArray(Charsets.UTF_8))
          }
        }
      }
    }

  LazyColumn(
    modifier = Modifier.fillMaxSize().testTag("panel_general"),
    contentPadding = PaddingValues(16.dp),
    verticalArrangement = Arrangement.spacedBy(14.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    item {
      PanelCard(modifier = Modifier.iosStaggeredReveal(0).testTag("appearance_general_card")) {
        Text(
          text = "Appearance & Behavior",
          style = MaterialTheme.typography.titleMedium,
          fontWeight = FontWeight.Bold,
        )
        Text(
          text = "Panel Theme",
          style = MaterialTheme.typography.labelLarge,
          color = MaterialTheme.colorScheme.primary,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          ThemeMode.entries.forEach { mode ->
            FilterChip(
              selected = preferences.themeMode == mode,
              onClick = { onSelectTheme(mode) },
              colors = roamiesChipColors(),
              label = { Text(mode.label) },
              modifier = Modifier.testTag("theme_${mode.id}"),
            )
          }
        }

        val pct = (preferences.overlayOpacity * 100).roundToInt()
        Text(
          text = "Floating Overlay Opacity ($pct%)",
          style = MaterialTheme.typography.bodyMedium,
          fontWeight = FontWeight.Medium,
        )
        Slider(
          value = preferences.overlayOpacity,
          onValueChange = onChangeOpacity,
          valueRange = 0.45f..1.0f,
          modifier = Modifier.testTag("overlay_opacity_slider"),
        )

        HorizontalDivider(color = MaterialTheme.colorScheme.outline)

        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text(
              "Learn Skills Automatically",
              style = MaterialTheme.typography.bodyLarge,
              fontWeight = FontWeight.Medium,
            )
            Text(
              "Save repeatable workflows when you say \"remember how to do this\"",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          Switch(
            checked = preferences.learnSkillsEnabled,
            onCheckedChange = onToggleLearnSkills,
            modifier = Modifier.testTag("toggle_learn_skills"),
          )
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outline)

        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text(
              "Launch Buddy on Boot",
              style = MaterialTheme.typography.bodyLarge,
              fontWeight = FontWeight.Medium,
            )
            Text(
              "Automatically restore floating companion after device reboot",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          Switch(
            checked = preferences.startOnBoot,
            onCheckedChange = onToggleStartOnBoot,
            modifier = Modifier.testTag("toggle_start_on_boot"),
          )
        }
      }
    }

    item {
      PanelCard(modifier = Modifier.iosStaggeredReveal(1).testTag("backup_data_card")) {
        Text(
          text = "Memory Backup & Reset",
          style = MaterialTheme.typography.titleMedium,
          fontWeight = FontWeight.Bold,
        )
        Text(
          text = "Export memories, learned skills, routines, and conversation history to JSON.",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          OutlinedButton(
            onClick = { exportLauncher.launch("roamies-backup.json") },
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            modifier = Modifier.weight(1f).testTag("export_json_button"),
          ) {
            Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.size(6.dp))
            Text("Export JSON")
          }
          Button(
            onClick = { showClearConfirm = true },
            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
            modifier = Modifier.weight(1f).testTag("clear_all_data_button"),
          ) {
            Icon(Icons.Default.DeleteForever, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.size(6.dp))
            Text("Clear All")
          }
        }
      }
    }

    item {
      PanelCard(modifier = Modifier.iosStaggeredReveal(2).testTag("about_roamies_card")) {
        Text(
          text = "About Roamies Mobile",
          style = MaterialTheme.typography.titleMedium,
          fontWeight = FontWeight.Bold,
        )
        Text(
          text = "Version ${com.example.data.model.WhatsNewCatalog.CURRENT_VERSION} • Native Kotlin + Jetpack Compose",
          style = MaterialTheme.typography.bodyMedium,
        )
        Text(
          text = "Privacy (Zero Analytics): No telemetry or analytics SDKs. API keys are encrypted locally via Android Keystore (EncryptedSharedPreferences). Screen Vision captures a single frame only when you Double-Tap for Ask Screen and discards it right after inference.",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        OutlinedButton(
          onClick = {
            diagnosticsLauncher.launch(com.example.ai.DiagnosticsReporter.reportFileName())
          },
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
          modifier =
            Modifier.fillMaxWidth()
              .defaultMinSize(minHeight = 44.dp)
              .testTag("export_diagnostics_button"),
        ) {
          Icon(
            Icons.Default.Download,
            contentDescription = null,
            modifier = Modifier.size(18.dp),
          )
          Spacer(Modifier.size(8.dp))
          Text("Export Scrubbed Diagnostics (.log)")
        }
        OutlinedButton(
          onClick = onOpenSetupWizard,
          border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary),
          modifier =
            Modifier.fillMaxWidth()
              .defaultMinSize(minHeight = 48.dp)
              .testTag("rerun_setup_wizard_button"),
        ) {
          Icon(
            Icons.Default.AutoFixHigh,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(18.dp),
          )
          Spacer(Modifier.size(8.dp))
          Text(
            "Run Setup & Permissions Wizard",
            color = MaterialTheme.colorScheme.primary,
            fontWeight = FontWeight.SemiBold,
          )
        }
      }
    }

    item {
      val latest = com.example.data.model.WhatsNewCatalog.releases.first()
      PanelCard(modifier = Modifier.iosStaggeredReveal(3).testTag("whats_new_card")) {
        Text(
          text = "What's New (${latest.version})",
          style = MaterialTheme.typography.titleMedium,
          fontWeight = FontWeight.Bold,
        )
        Text(
          text = latest.date,
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.primary,
        )
        latest.items.forEach { entry ->
          HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))
          Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
              text = "${entry.kind.uppercase()} • ${entry.title}",
              style = MaterialTheme.typography.labelLarge,
              fontWeight = FontWeight.SemiBold,
            )
            Text(
              text = entry.text,
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      }
    }
  }

  if (showClearConfirm) {
    AlertDialog(
      onDismissRequest = { showClearConfirm = false },
      title = { Text("Clear all Roamies data?") },
      text = { Text("This deletes all saved memories, learned skills, routines, and chat history on this device.") },
      confirmButton = {
        TextButton(
          onClick = {
            showClearConfirm = false
            onClearMemory()
          }
        ) {
          Text("Clear All", color = MaterialTheme.colorScheme.error)
        }
      },
      dismissButton = {
        TextButton(onClick = { showClearConfirm = false }) { Text("Cancel") }
      },
    )
  }
}
