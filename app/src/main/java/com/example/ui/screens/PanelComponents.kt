package com.example.ui.screens

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccessibilityNew
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.Cast
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.LayersClear
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SelectableChipColors
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.data.local.RoamiesPreferences
import com.example.data.model.CompanionCharacter
import com.example.data.model.OverlayRuntimeState
import com.example.ui.PermissionStatus
import com.example.ui.components.CompanionAvatar
import com.example.ui.components.IosGlassCard
import com.example.ui.theme.LocalIosGlassTokens
import com.example.ui.theme.LocalMinimalSkydiveStyle
import com.example.ui.theme.MintTealLipDark
import com.example.ui.theme.SuccessGreen
import com.example.ui.theme.WarningAmber
import com.example.ui.theme.iosAccordionEnter
import com.example.ui.theme.iosAccordionExit
import com.example.ui.theme.iosBouncePress
import com.example.ui.theme.rememberIosBreathAlpha

/**
 * Unified iOS Liquid Glass card surface used across all app panels.
 * Automatically shifts between translucent Mint-Teal Glass (Roamies) and calm
 * Blue-Violet Minimal Frosted Glass (ChatGPT Skydive).
 */
@Composable
fun PanelCard(
  modifier: Modifier = Modifier,
  accentColor: Color = MaterialTheme.colorScheme.primary,
  cornerRadius: Dp = 24.dp,
  shimmerEnabled: Boolean = false,
  content: @Composable ColumnScope.() -> Unit,
) {
  IosGlassCard(
    modifier = modifier,
    cornerRadius = if (LocalMinimalSkydiveStyle.current) 22.dp else cornerRadius,
    shimmerEnabled = shimmerEnabled,
    padding = 16.dp,
    content = content,
  )
}

/**
 * Tactile iOS capsule action button with elastic spring press-bounce and subtle frosted polish.
 */
@Composable
fun TactileComicButton(
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  enabled: Boolean = true,
  containerColor: Color = MaterialTheme.colorScheme.primary,
  lipColor: Color = MintTealLipDark,
  contentColor: Color = MaterialTheme.colorScheme.onPrimary,
  contentPadding: PaddingValues = PaddingValues(horizontal = 18.dp, vertical = 12.dp),
  content: @Composable RowScope.() -> Unit,
) {
  val interactionSource = remember { MutableInteractionSource() }
  val pressed by interactionSource.collectIsPressedAsState()
  val scale by
    animateFloatAsState(
      targetValue = if (pressed && enabled) 0.96f else 1f,
      animationSpec = spring(dampingRatio = 0.52f, stiffness = Spring.StiffnessMedium),
      label = "ios_btn_scale",
    )
  val animatedBg by
    animateColorAsState(
      targetValue = if (enabled) containerColor else containerColor.copy(alpha = 0.42f),
      animationSpec = tween(220),
      label = "ios_btn_bg",
    )
  val elevation by
    animateDpAsState(
      targetValue = if (pressed || !enabled) 0.dp else 4.dp,
      animationSpec = spring(stiffness = Spring.StiffnessMedium),
      label = "ios_btn_elev",
    )

  Button(
    onClick = onClick,
    enabled = enabled,
    interactionSource = interactionSource,
    shape = CircleShape,
    elevation =
      ButtonDefaults.buttonElevation(
        defaultElevation = elevation,
        pressedElevation = 0.dp,
      ),
    contentPadding = contentPadding,
    colors =
      ButtonDefaults.buttonColors(
        containerColor = animatedBg,
        contentColor = contentColor,
        disabledContainerColor = containerColor.copy(alpha = 0.36f),
        disabledContentColor = contentColor.copy(alpha = 0.65f),
      ),
    modifier =
      modifier
        .defaultMinSize(minHeight = 48.dp)
        .graphicsLayer {
          scaleX = scale
          scaleY = scale
        },
    content = content,
  )
}

@Composable
fun roamiesChipColors(): SelectableChipColors {
  val tokens = LocalIosGlassTokens.current
  return FilterChipDefaults.filterChipColors(
    containerColor = tokens.glassFillTop,
    labelColor = MaterialTheme.colorScheme.onSurface,
    iconColor = MaterialTheme.colorScheme.primary,
    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.90f),
    selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
    selectedLeadingIconColor = MaterialTheme.colorScheme.primary,
  )
}

@Composable
fun StatusChip(
  granted: Boolean,
  positiveLabel: String = "Granted",
  negativeLabel: String = "Required",
) {
  val isDark = MaterialTheme.colorScheme.background.luminance() < 0.25f
  val accent by
    animateColorAsState(
      targetValue = if (granted) SuccessGreen else WarningAmber,
      animationSpec = tween(260),
      label = "status_chip_accent",
    )
  val labelColor =
    if (isDark) accent
    else if (granted) Color(0xFF15803D) else Color(0xFFB45309)
  val breathAlpha = rememberIosBreathAlpha(min = 0.45f, max = 1f, durationMs = 1900)

  Surface(
    shape = CircleShape,
    color = accent.copy(alpha = 0.14f),
    contentColor = labelColor,
    border = BorderStroke(1.dp, accent.copy(alpha = 0.42f)),
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
      Box(
        modifier =
          Modifier.size(6.dp)
            .clip(CircleShape)
            .background(accent.copy(alpha = if (granted) 1f else breathAlpha))
      )
      Text(
        text = if (granted) positiveLabel else negativeLabel,
        style = MaterialTheme.typography.labelMedium,
        fontWeight = FontWeight.SemiBold,
        color = labelColor,
      )
    }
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
  val tokens = LocalIosGlassTokens.current
  val isSkydive = preferences.character == CompanionCharacter.SKYDIVE
  val isInactive = overlayState == OverlayRuntimeState.OFF || overlayState == OverlayRuntimeState.SNOOZED
  val floatOffset by
    animateFloatAsState(
      targetValue = if (!isInactive) -2f else 0f,
      animationSpec = spring(dampingRatio = 0.6f, stiffness = Spring.StiffnessLow),
      label = "hero_float",
    )

  PanelCard(
    modifier = Modifier.testTag("buddy_hero_card"),
    accentColor = preferences.character.primaryColor,
    shimmerEnabled = !isInactive,
  ) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      Box(
        modifier = Modifier.graphicsLayer { translationY = floatOffset },
        contentAlignment = Alignment.Center,
      ) {
        CompanionAvatar(
          character = preferences.character,
          size = 74.dp,
          audioAmplitude = audioAmplitude,
          runtimeState = overlayState,
          ledGlowIntensity = preferences.ledGlowIntensity,
        )
      }
      Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Text(
          text = preferences.character.displayName,
          style = MaterialTheme.typography.titleLarge,
          fontWeight = FontWeight.Bold,
          color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
          text = "${preferences.llmProvider.displayName} • ${preferences.geminiTtsVoice.voiceName}",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    }

    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(8.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      val buttonLabel =
        when (overlayState) {
          OverlayRuntimeState.OFF -> if (isSkydive) "Start Skydive" else "Summon Buddy"
          OverlayRuntimeState.SNOOZED -> "Wake"
          else -> if (isSkydive) "Stop" else "Dismiss"
        }
      val buttonIcon = if (isInactive) Icons.Default.PlayArrow else Icons.Default.Stop
      val primaryBtnBg =
        if (!isInactive) MaterialTheme.colorScheme.error
        else MaterialTheme.colorScheme.primary
      val primaryBtnFg =
        if (!isInactive) Color.White
        else MaterialTheme.colorScheme.onPrimary

      TactileComicButton(
        onClick = onSummonOrToggle,
        containerColor = primaryBtnBg,
        contentColor = primaryBtnFg,
        modifier = Modifier.weight(1f).testTag("summon_buddy_button"),
      ) {
        Icon(buttonIcon, contentDescription = null, modifier = Modifier.size(19.dp))
        Spacer(Modifier.size(6.dp))
        Text(buttonLabel, fontWeight = FontWeight.SemiBold)
      }

      if (!isInactive) {
        OutlinedButton(
          onClick = onSnooze5Min,
          shape = CircleShape,
          border = BorderStroke(1.dp, tokens.glassBorderTop.copy(alpha = 0.5f)),
          modifier =
            Modifier.defaultMinSize(minHeight = 48.dp)
              .iosBouncePress(pressedScale = 0.92f)
              .testTag("snooze_buddy_button"),
        ) {
          Icon(
            Icons.Default.Bedtime,
            contentDescription = "Snooze 5 minutes",
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(18.dp),
          )
        }
      }

      OutlinedButton(
        onClick = onClearDrawings,
        shape = CircleShape,
        border = BorderStroke(1.dp, tokens.glassBorderTop.copy(alpha = 0.5f)),
        modifier =
          Modifier.defaultMinSize(minHeight = 48.dp)
            .iosBouncePress(pressedScale = 0.92f)
            .testTag("clear_drawings_button"),
      ) {
        Icon(
          Icons.Default.LayersClear,
          contentDescription = "Clear screen drawings",
          tint = MaterialTheme.colorScheme.onSurfaceVariant,
          modifier = Modifier.size(18.dp),
        )
      }
    }

    Text(
      text = "Tap: Talk  •  Double-tap: Screen  •  Hold 3s: Menu  •  Drag down: Snooze",
      style = MaterialTheme.typography.labelSmall,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
  }
}

@Composable
fun PermissionsSetupCard(
  permissions: PermissionStatus,
  onRequestScreenVision: () -> Unit,
  onRefreshPermissions: () -> Unit,
) {
  val context = LocalContext.current
  val tokens = LocalIosGlassTokens.current
  val coreReady =
    permissions.overlayGranted && permissions.micGranted && permissions.accessibilityConnected
  var expanded by remember(coreReady) { mutableStateOf(!coreReady) }
  val chevronRot by
    animateFloatAsState(
      targetValue = if (expanded) 180f else 0f,
      animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMedium),
      label = "perm_chevron_rot",
    )

  val micLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
      onRefreshPermissions()
    }
  val notifLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
      onRefreshPermissions()
    }

  PanelCard(modifier = Modifier.testTag("permissions_checklist_card")) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = "Setup & Permissions",
          style = MaterialTheme.typography.titleMedium,
          fontWeight = FontWeight.SemiBold,
          color = MaterialTheme.colorScheme.onSurface,
        )
        if (!expanded) {
          Text(
            text = if (coreReady) "All core permissions are ready" else "Tap to finish setup",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }
      OutlinedButton(
        onClick = { expanded = !expanded },
        shape = CircleShape,
        border = BorderStroke(1.dp, tokens.glassBorderTop.copy(alpha = 0.45f)),
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
        modifier = Modifier.defaultMinSize(minHeight = 48.dp).iosBouncePress(pressedScale = 0.94f),
      ) {
        Text(
          text = if (expanded) "Hide" else if (coreReady) "Review" else "Open",
          style = MaterialTheme.typography.labelMedium,
          color = MaterialTheme.colorScheme.primary,
        )
        Icon(
          imageVector = Icons.Default.ExpandMore,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.primary,
          modifier = Modifier.size(16.dp).graphicsLayer { rotationZ = chevronRot },
        )
      }
    }

    AnimatedVisibility(
      visible = expanded,
      enter = iosAccordionEnter(),
      exit = iosAccordionExit(),
    ) {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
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
          subtitle = "Needed for Single-Tap voice & wake words",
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
              "Live eye-tracking, smart tap, scroll, type, back & home"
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
  val iconScale by
    animateFloatAsState(
      targetValue = if (granted) 1.08f else 1.0f,
      animationSpec = spring(dampingRatio = 0.45f, stiffness = Spring.StiffnessMedium),
      label = "perm_icon_stamp",
    )
  Row(
    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    Icon(
      imageVector = if (granted) Icons.Default.CheckCircle else icon,
      contentDescription = null,
      tint = if (granted) SuccessGreen else MaterialTheme.colorScheme.primary,
      modifier =
        Modifier.size(22.dp).graphicsLayer {
          scaleX = iconScale
          scaleY = iconScale
        },
    )
    Column(modifier = Modifier.weight(1f)) {
      Text(
        title,
        style = MaterialTheme.typography.bodyLarge,
        fontWeight = FontWeight.Medium,
        color = MaterialTheme.colorScheme.onSurface,
      )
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
        shape = CircleShape,
        border = BorderStroke(1.25.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.65f)),
        modifier =
          Modifier.defaultMinSize(minHeight = 48.dp)
            .iosBouncePress(pressedScale = 0.93f)
            .testTag(testTag),
      ) {
        Text(
          actionLabel,
          style = MaterialTheme.typography.labelLarge,
          color = MaterialTheme.colorScheme.primary,
        )
      }
    }
  }
}
