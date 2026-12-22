package com.example.ui.screens

import com.example.ui.theme.iosStaggeredReveal
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.local.ChatMessageEntity
import com.example.data.local.MemoryEntity
import com.example.data.local.RoamiesPreferences
import com.example.data.model.OverlayRuntimeState
import com.example.data.model.StructuredBuddyResponse
import com.example.ui.PermissionStatus
import com.example.ui.components.GeneratedImagePreview

@Composable
fun ActivityMemoryScreen(
  preferences: RoamiesPreferences,
  permissions: PermissionStatus,
  overlayState: OverlayRuntimeState,
  audioAmplitude: Float,
  latestResponse: StructuredBuddyResponse?,
  isAskingInApp: Boolean,
  memories: List<MemoryEntity>,
  recentChats: List<ChatMessageEntity>,
  onSummonOrToggle: () -> Unit,
  onSnooze5Min: () -> Unit,
  onClearDrawings: () -> Unit,
  onRequestScreenVision: () -> Unit,
  onRefreshPermissions: () -> Unit,
  onAskInApp: (String) -> Unit,
  onAddMemory: (String, String) -> Unit,
  onUpdateMemory: (MemoryEntity, String) -> Unit,
  onDeleteMemory: (Long) -> Unit,
) {
  var quickPrompt by remember { mutableStateOf("") }
  var memoryInput by remember { mutableStateOf("") }
  var editingMemory by remember { mutableStateOf<MemoryEntity?>(null) }
  var editingText by remember { mutableStateOf("") }

  LazyColumn(
    modifier = Modifier.fillMaxSize().testTag("panel_activity_memory"),
    contentPadding = PaddingValues(16.dp),
    verticalArrangement = Arrangement.spacedBy(14.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    item {
      BuddyHeroControlCard(
        preferences = preferences,
        overlayState = overlayState,
        audioAmplitude = audioAmplitude,
        onSummonOrToggle = onSummonOrToggle,
        onSnooze5Min = onSnooze5Min,
        onClearDrawings = onClearDrawings,
      )
    }

    item {
      PanelCard(modifier = Modifier.iosStaggeredReveal(0).testTag("ask_panel_card")) {
        Text(
          text = "Ask ${preferences.character.displayName}",
          style = MaterialTheme.typography.titleMedium,
          fontWeight = FontWeight.SemiBold,
        )
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          OutlinedTextField(
            value = quickPrompt,
            onValueChange = { quickPrompt = it },
            placeholder = { Text("Message ${preferences.character.displayName}...") },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.weight(1f).testTag("in_app_prompt_input"),
          )
          Button(
            onClick = {
              if (quickPrompt.isNotBlank()) {
                onAskInApp(quickPrompt)
                quickPrompt = ""
              }
            },
            enabled = !isAskingInApp,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.testTag("in_app_send_button"),
          ) {
            if (isAskingInApp) {
              CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
            } else {
              Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Send prompt")
            }
          }
        }
        if (latestResponse != null) {
          val card = latestResponse.explainCard
          val resolved3d = com.example.ui.components.resolveSolid3DModelType(card?.model3dShape)
          Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surfaceVariant,
            contentColor = MaterialTheme.colorScheme.onSurface,
            border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)),
          ) {
            Column(
              modifier = Modifier.fillMaxWidth().padding(12.dp),
              verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              Text(
                text = card?.title ?: preferences.character.displayName,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
              )
              if (resolved3d != null && card != null) {
                com.example.ui.components.Solid3DModelCanvas(
                  modelType = resolved3d,
                  rawShapeHint = card.model3dShape,
                  barsData = card.chartBars,
                  sourceDomain = card.webSourceDomain,
                )
              }
              Text(
                text = latestResponse.spokenSummary,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
              )
              card?.bullets?.take(4)?.forEach { b ->
                Text(
                  text = "• $b",
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
              val imgB64 = card?.generatedImageBase64 ?: card?.savedScreenshotBase64
              if (!imgB64.isNullOrBlank()) {
                GeneratedImagePreview(
                  base64Image = imgB64,
                  mimeType = card?.generatedImageMimeType ?: "image/jpeg",
                  badgeLabel =
                    if (!card?.savedScreenshotBase64.isNullOrBlank()) {
                      "Saved to ${card.savedScreenshotLabel ?: "Pictures/Roamies"}"
                    } else {
                      "Generated by Gemini"
                    },
                  onClear = onClearDrawings,
                )
              }
            }
          }
        }
      }
    }

    item {
      PermissionsSetupCard(
        permissions = permissions,
        onRequestScreenVision = onRequestScreenVision,
        onRefreshPermissions = onRefreshPermissions,
      )
    }

    item {
      PanelCard(modifier = Modifier.iosStaggeredReveal(1).testTag("memory_manager_card")) {
        Text(
          text = "Saved Memories (${memories.size})",
          style = MaterialTheme.typography.titleMedium,
          fontWeight = FontWeight.Bold,
        )
        Text(
          text = "View, edit, or delete facts, preferences, and commitments your buddy recalls.",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          OutlinedTextField(
            value = memoryInput,
            onValueChange = { memoryInput = it },
            placeholder = { Text("Add a memory (e.g., My sprint standup is 10 AM)") },
            singleLine = true,
            modifier = Modifier.weight(1f).testTag("memory_input_field"),
          )
          Button(
            onClick = {
              if (memoryInput.isNotBlank()) {
                onAddMemory(memoryInput, "fact")
                memoryInput = ""
              }
            },
            modifier = Modifier.testTag("add_memory_button"),
          ) {
            Icon(Icons.Default.Add, contentDescription = "Save memory")
          }
        }

        if (memories.isEmpty()) {
          Text(
            text = "No saved memories yet.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        } else {
          memories.forEach { mem ->
            HorizontalDivider(color = MaterialTheme.colorScheme.outline)
            Row(
              modifier = Modifier.fillMaxWidth(),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Column(modifier = Modifier.weight(1f)) {
                Text(mem.content, style = MaterialTheme.typography.bodyMedium)
                Text(
                  mem.category.uppercase(),
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.primary,
                )
              }
              IconButton(
                onClick = {
                  editingMemory = mem
                  editingText = mem.content
                },
                modifier = Modifier.testTag("edit_memory_${mem.id}"),
              ) {
                Icon(
                  Icons.Default.Edit,
                  contentDescription = "Edit memory",
                  tint = MaterialTheme.colorScheme.primary,
                )
              }
              IconButton(
                onClick = { onDeleteMemory(mem.id) },
                modifier = Modifier.testTag("delete_memory_${mem.id}"),
              ) {
                Icon(
                  Icons.Default.DeleteOutline,
                  contentDescription = "Delete memory",
                  tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
          }
        }
      }
    }

    item {
      PanelCard(modifier = Modifier.iosStaggeredReveal(2).testTag("recent_activity_card")) {
        Text(
          text = "Recent Activity (${recentChats.size})",
          style = MaterialTheme.typography.titleMedium,
          fontWeight = FontWeight.Bold,
        )
        if (recentChats.isEmpty()) {
          Text(
            text = "Conversations with your buddy will appear here.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }
    }

    items(recentChats.take(15), key = { it.id }) { msg ->
      PanelCard {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(
            text = if (msg.role == "user") "You" else preferences.character.displayName,
            style = MaterialTheme.typography.labelLarge,
            color =
              if (msg.role == "user") MaterialTheme.colorScheme.secondary
              else MaterialTheme.colorScheme.primary,
          )
          if (msg.hadScreenshot) {
            StatusChip(granted = true, positiveLabel = "Screen Vision")
          }
        }
        Spacer(Modifier.size(2.dp))
        Text(text = msg.text, style = MaterialTheme.typography.bodyMedium)
      }
    }
  }

  editingMemory?.let { target ->
    AlertDialog(
      onDismissRequest = { editingMemory = null },
      title = { Text("Edit Memory") },
      text = {
        OutlinedTextField(
          value = editingText,
          onValueChange = { editingText = it },
          label = { Text("Memory") },
          modifier = Modifier.fillMaxWidth(),
        )
      },
      confirmButton = {
        TextButton(
          onClick = {
            if (editingText.isNotBlank()) {
              onUpdateMemory(target, editingText)
            }
            editingMemory = null
          }
        ) {
          Text("Save")
        }
      },
      dismissButton = {
        TextButton(onClick = { editingMemory = null }) { Text("Cancel") }
      },
    )
  }
}
