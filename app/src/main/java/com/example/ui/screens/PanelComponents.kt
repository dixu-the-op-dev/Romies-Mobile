package com.example.ui.screens

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccessibilityNew
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.LayersClear
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Cast
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.local.RoamiesPreferences
import com.example.data.model.OverlayRuntimeState
import com.example.ui.PermissionStatus
import com.example.ui.components.CompanionAvatar
import com.example.ui.theme.SuccessGreen
import com.example.ui.theme.WarningAmber

@Composable
fun PanelCard(
  modifier: Modifier = Modifier,
  content: @Composable ColumnScope.() -> Unit,
) {
  val isDark = MaterialTheme.colorScheme.background.luminance() < 0.2f
  val glassContainer =
    if (isDark) Color(0xCC111920)
    else MaterialTheme.colorScheme.surface.copy(alpha = 0.92f)
  val glassBorder =
    if (isDark) MaterialTheme.colorScheme.primary.copy(alpha = 0.24f)
    else MaterialTheme.colorScheme.outline

  Card(
    modifier = modifier.fillMaxWidth().widthIn(max = 640.dp),
    shape = RoundedCornerShape(18.dp),
    colors = CardDefaults.cardColors(containerColor = glassContainer),
    border = BorderStroke(1.dp, glassBorder),
  ) {
    Box(modifier = Modifier.fillMaxWidth()) {
      Box(
        modifier =
          Modifier.fillMaxWidth()
            .height(2.dp)
            .background(
              Brush.horizontalGradient(
                listOf(
                  Color.Transparent,
                  if (isDark) Color.White.copy(alpha = 0.24f) else Color.White.copy(alpha = 0.65f),
                  Color.Transparent,
                )
              )
            )
      )
      Column(
        modifier = Modifier.padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        content = content,
      )
    }
  }
}

@Composable
fun StatusChip(granted: Boolean, positiveLabel: String = "Granted", negativeLabel: String = "Required") {
  val accent = if (granted) SuccessGreen else WarningAmber
  Surface(
    shape = RoundedCornerShape(999.dp),
    color = accent.copy(alpha = 0.14f),
    border = BorderStroke(1.dp, accent.copy(alpha = 0.5f)),
  ) {
    Text(
      text = if (granted) positiveLabel else negativeLabel,
      style = MaterialTheme.typography.labelMedium,
      color = accent,
      modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
    )
  }
}

@Composable
fun BuddyHeroControlCard(
  preferences: RoamiesPreferences,
  overlayState: OverlayRuntimeState,
  audioAmplitude: Float,
  onSummonOrToggle: () -> Unit,
  onSnooze5Min: () -> Unit,
  onClearDrawings: () -> Unit,
) {
  PanelCard(modifier = Modifier.testTag("buddy_hero_card")) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
      CompanionAvatar(
        character = preferences.character,
        size = 76.dp,
        audioAmplitude = audioAmplitude,
        runtimeState = overlayState,
        ledGlowIntensity = preferences.ledGlowIntensity,
      )
      Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
          text = preferences.character.displayName,
          style = MaterialTheme.typography.titleLarge,
          fontWeight = FontWeight.Bold,
        )
        Text(
          text = "${preferences.character.subtitle} • ${preferences.buddySize.label}",
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
          text = "Brain: ${preferences.llmProvider.displayName} • Voice: ${preferences.geminiTtsVoice.voiceName}",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.primary,
        )
      }
    }

    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      val buttonLabel =
        when (overlayState) {
          OverlayRuntimeState.OFF -> "Summon Buddy"
          OverlayRuntimeState.SNOOZED -> "Wake Buddy"
          else -> "Dismiss Buddy"
        }
      val buttonIcon =
        when (overlayState) {
          OverlayRuntimeState.OFF,
          OverlayRuntimeState.SNOOZED -> Icons.Default.PlayArrow
          else -> Icons.Default.Stop
        }
      Button(
        onClick = onSummonOrToggle,
        colors =
          ButtonDefaults.buttonColors(
            containerColor =
              if (overlayState == OverlayRuntimeState.OFF || overlayState == OverlayRuntimeState.SNOOZED)
                MaterialTheme.colorScheme.primary
              else MaterialTheme.colorScheme.error
          ),
        modifier = Modifier.weight(1f).testTag("summon_buddy_button"),
      ) {
        Icon(buttonIcon, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(Modifier.size(6.dp))
        Text(buttonLabel, fontWeight = FontWeight.SemiBold)
      }

      if (overlayState != OverlayRuntimeState.OFF && overlayState != OverlayRuntimeState.SNOOZED) {
        OutlinedButton(
          onClick = onSnooze5Min,
          border = BorderStroke(1.dp, WarningAmber.copy(alpha = 0.7f)),
          modifier = Modifier.testTag("snooze_buddy_button"),
        ) {
          Icon(Icons.Default.Bedtime, contentDescription = null, tint = WarningAmber, modifier = Modifier.size(16.dp))
          Spacer(Modifier.size(4.dp))
          Text("Snooze 5m", color = WarningAmber)
        }
      }

      OutlinedButton(
        onClick = onClearDrawings,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier.testTag("clear_drawings_button"),
      ) {
        Icon(Icons.Default.LayersClear, contentDescription = "Clear screen drawings", modifier = Modifier.size(16.dp))
      }
    }

    Surface(
      shape = RoundedCornerShape(10.dp),
      color = MaterialTheme.colorScheme.background,
      border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
    ) {
      Column(
        modifier = Modifier.fillMaxWidth().padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
      ) {
        Text(
          text = "Desktop-Faithful Gestures (Zero Action Bars)",
          style = MaterialTheme.typography.labelLarge,
          color = MaterialTheme.colorScheme.primary,
        )
        Text(
          text = "1x Tap: Talk  •  2x Tap: Ask Screen  •  Hold 3s: Type",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
          text = "Drag to bottom: Snooze 5m  •  Shake phone 2x: Wake",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    }
  }
}

@Composable
fun PermissionsSetupCard(
  permissions: PermissionStatus,
  onRequestScreenVision: () -> Unit,
  onRefreshPermissions: () -> Unit,
) {
  val context = LocalContext.current

  val micLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
      onRefreshPermissions()
    }
  val notifLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
      onRefreshPermissions()
    }

  PanelCard(modifier = Modifier.testTag("permissions_checklist_card")) {
    Text(
      text = "Permissions & System Setup",
      style = MaterialTheme.typography.titleMedium,
      fontWeight = FontWeight.Bold,
    )
    Text(
      text = "Grant each permission so your floating buddy can appear, listen, see your screen, and act.",
      style = MaterialTheme.typography.bodySmall,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )

    PermissionStepRow(
      icon = Icons.Default.Layers,
      title = "1. Display Over Other Apps",
      subtitle = "Lets the buddy float across every app",
      granted = permissions.overlayGranted,
      actionLabel = "Grant",
      testTag = "perm_overlay_button",
      onClick = {
        val intent =
          Intent(
            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
            Uri.parse("package:${context.packageName}"),
          )
        context.startActivity(intent)
      },
    )

    PermissionStepRow(
      icon = Icons.Default.Mic,
      title = "2. Microphone",
      subtitle = "Needed for Single-Tap voice listening",
      granted = permissions.micGranted,
      actionLabel = "Allow",
      testTag = "perm_mic_button",
      onClick = { micLauncher.launch(Manifest.permission.RECORD_AUDIO) },
    )

    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
      PermissionStepRow(
        icon = Icons.Default.Notifications,
        title = "3. Notifications",
        subtitle = "For active status & scheduled routine nudges",
        granted = permissions.notificationsGranted,
        actionLabel = "Allow",
        testTag = "perm_notif_button",
        onClick = { notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) },
      )
    }

    PermissionStepRow(
      icon = Icons.Default.Cast,
      title = "4. Screen Vision (MediaProjection)",
      subtitle = "Single-frame screenshot capture on Double-Tap",
      granted = permissions.screenVisionActive,
      positiveLabel = "Active",
      negativeLabel = "Enable",
      actionLabel = "Grant",
      testTag = "perm_vision_button",
      onClick = onRequestScreenVision,
    )

    PermissionStepRow(
      icon = Icons.Default.AccessibilityNew,
      title = "5. Accessibility Hands",
      subtitle =
        if (permissions.accessibilityMalfunctioning) {
          "Android paused Accessibility — toggle Roamies Mobile off & on in Settings"
        } else {
          "Autonomous tap, scroll, type, back & home control"
        },
      granted = permissions.accessibilityConnected,
      positiveLabel = "Connected",
      negativeLabel = if (permissions.accessibilityMalfunctioning) "Reset Needed" else "Optional",
      actionLabel = if (permissions.accessibilityMalfunctioning) "Fix" else "Settings",
      testTag = "perm_a11y_button",
      onClick = {
        context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
      },
    )
  }
}

@Composable
private fun PermissionStepRow(
  icon: ImageVector,
  title: String,
  subtitle: String,
  granted: Boolean,
  positiveLabel: String = "Granted",
  negativeLabel: String = "Required",
  actionLabel: String,
  testTag: String,
  onClick: () -> Unit,
) {
  Row(
    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    Icon(
      imageVector = if (granted) Icons.Default.CheckCircle else icon,
      contentDescription = null,
      tint = if (granted) SuccessGreen else MaterialTheme.colorScheme.primary,
      modifier = Modifier.size(22.dp),
    )
    Column(modifier = Modifier.weight(1f)) {
      Text(title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
      Text(
        subtitle,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
    if (granted) {
      StatusChip(granted = true, positiveLabel = positiveLabel, negativeLabel = negativeLabel)
    } else {
      OutlinedButton(
        onClick = onClick,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary),
        modifier = Modifier.height(40.dp).testTag(testTag),
      ) {
        Text(actionLabel, style = MaterialTheme.typography.labelLarge)
      }
    }
  }
}
