package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.RuntimeOverlayBus
import com.example.data.local.RoamiesPreferences
import com.example.data.model.BuddySize
import com.example.data.model.CompanionCharacter
import com.example.data.model.GyroscopicMode
import com.example.data.model.OverlayRuntimeState
import com.example.service.ShakeDetector
import com.example.ui.components.CompanionAvatar
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BehaviorPanelScreen(
  preferences: RoamiesPreferences,
  overlayState: OverlayRuntimeState,
  audioAmplitude: Float,
  gyroLevel: Float,
  onSelectCharacter: (CompanionCharacter) -> Unit,
  onSelectSize: (BuddySize) -> Unit,
  onChangeLedGlow: (Float) -> Unit,
  onChangeCursorSpeed: (Float) -> Unit,
  onSelectGyroscopicMode: (GyroscopicMode) -> Unit,
  onToggleStartOnBoot: (Boolean) -> Unit,
  onToggleBuddyTouchThrough: (Boolean) -> Unit,
  onSummonOrToggle: () -> Unit,
  onSnooze5Min: () -> Unit,
) {
  val context = LocalContext.current
  val wakeBurstTs by RuntimeOverlayBus.wakeBurstTimestamp.collectAsState()
  val tapHopTs by RuntimeOverlayBus.tapHopTimestamp.collectAsState()
  val gyroTiltX by RuntimeOverlayBus.gyroTiltX.collectAsState()
  val gyroTiltY by RuntimeOverlayBus.gyroTiltY.collectAsState()

  val previewDetector = remember(context) { ShakeDetector(context) {} }
  val hasHardwareGyro = remember(previewDetector) { previewDetector.hasGyroscope() }

  DisposableEffect(previewDetector, preferences.gyroscopicMode, overlayState) {
    previewDetector.setMode(preferences.gyroscopicMode)
    if (overlayState == OverlayRuntimeState.OFF && preferences.gyroscopicMode != GyroscopicMode.OFF) {
      previewDetector.startParallaxOnly()
    } else {
      previewDetector.stop()
    }
    onDispose {
      previewDetector.stop()
    }
  }

  LazyColumn(
    modifier = Modifier.fillMaxSize().testTag("panel_behavior"),
    contentPadding = PaddingValues(16.dp),
    verticalArrangement = Arrangement.spacedBy(14.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    item {
      PanelCard(modifier = Modifier.testTag("character_roster_card")) {
        Text(
          text = "Buddy & Size",
          style = MaterialTheme.typography.titleMedium,
          fontWeight = FontWeight.Bold,
        )
        Text(
          text = "Roamie LED renders an 18×18 mint-teal matrix with blinking & sleepy snooze eyes; JARVIS uses a 60 FPS cyan dot-sphere, plus 6 pixel-art buddies.",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        FlowRow(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(10.dp),
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          CompanionCharacter.entries.forEach { ch ->
            val selected = preferences.character == ch
            Surface(
              shape = RoundedCornerShape(12.dp),
              color =
                if (selected) ch.primaryColor.copy(alpha = 0.14f)
                else MaterialTheme.colorScheme.background,
              border =
                BorderStroke(
                  width = if (selected) 2.dp else 1.dp,
                  color = if (selected) ch.primaryColor else MaterialTheme.colorScheme.outline,
                ),
              modifier =
                Modifier.widthIn(min = 148.dp)
                  .clickable {
                    RuntimeOverlayBus.triggerTapHop()
                    onSelectCharacter(ch)
                  }
                  .testTag("character_card_${ch.id}"),
            ) {
              Column(
                modifier = Modifier.padding(12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp),
              ) {
                CompanionAvatar(
                  character = ch,
                  size = 56.dp,
                  audioAmplitude = if (selected) audioAmplitude else 0f,
                  runtimeState = if (selected) overlayState else OverlayRuntimeState.ACTIVE,
                  ledGlowIntensity = preferences.ledGlowIntensity,
                  wakeBurstTimestamp = if (selected) wakeBurstTs else 0L,
                  tapHopTimestamp = if (selected) tapHopTs else 0L,
                  gyroTiltX = if (selected && preferences.gyroscopicMode != GyroscopicMode.OFF) gyroTiltX else 0f,
                  gyroTiltY = if (selected && preferences.gyroscopicMode != GyroscopicMode.OFF) gyroTiltY else 0f,
                )
                Text(
                  text = ch.displayName,
                  style = MaterialTheme.typography.labelLarge,
                  fontWeight = FontWeight.Bold,
                  color = if (selected) ch.primaryColor else MaterialTheme.colorScheme.onSurface,
                )
                Text(
                  text = ch.subtitle,
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
          }
        }
      }
    }

    item {
      PanelCard(modifier = Modifier.testTag("gyroscopic_mode_card")) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.weight(1f),
          ) {
            Icon(
              imageVector = Icons.Default.Explore,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.primary,
            )
            Column {
              Text(
                text = "Gyroscopic Mode & Shake Levels",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
              )
              Text(
                text =
                  if (hasHardwareGyro) "Hardware Gyroscope + Linear Acceleration active"
                  else "Accelerometer tilt & shake fallback active",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
        }

        FlowRow(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          GyroscopicMode.entries.forEach { mode ->
            FilterChip(
              selected = preferences.gyroscopicMode == mode,
              onClick = { onSelectGyroscopicMode(mode) },
              label = { Text(mode.label) },
              modifier = Modifier.testTag("gyro_mode_${mode.id}"),
            )
          }
        }

        Text(
          text = preferences.gyroscopicMode.subtitle,
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.primary,
        )

        val levelPct = (gyroLevel.coerceIn(0f, 1f) * 100).roundToInt()
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(
            text = "Live Gyroscopic Level",
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium,
          )
          Surface(
            shape = RoundedCornerShape(999.dp),
            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
          ) {
            Text(
              text = "$levelPct%",
              style = MaterialTheme.typography.labelMedium,
              color = MaterialTheme.colorScheme.primary,
              modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp),
            )
          }
        }
        LinearProgressIndicator(
          progress = { gyroLevel.coerceIn(0f, 1f) },
          color = MaterialTheme.colorScheme.primary,
          trackColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f),
          modifier =
            Modifier.fillMaxWidth()
              .height(8.dp)
              .clip(RoundedCornerShape(999.dp))
              .testTag("gyro_level_meter"),
        )
      }
    }

    item {
      PanelCard(modifier = Modifier.testTag("buddy_size_card")) {
        Text(
          text = "Floating Buddy Size & LED Glow",
          style = MaterialTheme.typography.titleMedium,
          fontWeight = FontWeight.Bold,
        )
        FlowRow(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          BuddySize.entries.forEach { size ->
            FilterChip(
              selected = preferences.buddySize == size,
              onClick = { onSelectSize(size) },
              label = { Text(size.label) },
              modifier = Modifier.testTag("buddy_size_${size.id}"),
            )
          }
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outline)

        val glowPct = (preferences.ledGlowIntensity * 100).roundToInt()
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(
            text = "LED Glow Intensity",
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium,
          )
          Surface(
            shape = RoundedCornerShape(999.dp),
            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
          ) {
            Text(
              text = "$glowPct%",
              style = MaterialTheme.typography.labelMedium,
              color = MaterialTheme.colorScheme.primary,
              modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp),
            )
          }
        }
        Slider(
          value = preferences.ledGlowIntensity,
          onValueChange = onChangeLedGlow,
          valueRange = 0.15f..1.0f,
          colors =
            SliderDefaults.colors(
              thumbColor = MaterialTheme.colorScheme.secondary,
              activeTrackColor = MaterialTheme.colorScheme.primary,
              inactiveTrackColor = MaterialTheme.colorScheme.outline,
            ),
          modifier = Modifier.testTag("led_glow_slider"),
        )

        val speedLabel = String.format(java.util.Locale.US, "%.1fx", preferences.cursorSpeed)
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(
            text = "Cursor Speed",
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium,
          )
          Surface(
            shape = RoundedCornerShape(999.dp),
            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
          ) {
            Text(
              text = speedLabel,
              style = MaterialTheme.typography.labelMedium,
              color = MaterialTheme.colorScheme.primary,
              modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp),
            )
          }
        }
        Slider(
          value = preferences.cursorSpeed,
          onValueChange = onChangeCursorSpeed,
          valueRange = 0.5f..2.0f,
          colors =
            SliderDefaults.colors(
              thumbColor = MaterialTheme.colorScheme.secondary,
              activeTrackColor = MaterialTheme.colorScheme.primary,
              inactiveTrackColor = MaterialTheme.colorScheme.outline,
            ),
          modifier = Modifier.testTag("cursor_speed_slider"),
        )

        HorizontalDivider(color = MaterialTheme.colorScheme.outline)

        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text(
              "Start Floating Buddy on Boot",
              style = MaterialTheme.typography.bodyLarge,
              fontWeight = FontWeight.Medium,
            )
            Text(
              "Automatically restore overlay companion after phone restart",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          Switch(
            checked = preferences.startOnBoot,
            onCheckedChange = onToggleStartOnBoot,
            modifier = Modifier.testTag("behavior_toggle_start_on_boot"),
          )
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outline)

        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text(
              "Touch-Through Ghost Mode (Wake-Word Only)",
              style = MaterialTheme.typography.bodyLarge,
              fontWeight = FontWeight.Medium,
            )
            Text(
              "Buddy lets all taps pass through to apps behind it; summon anytime with 'Hey Romie / Jarvis / Ultron'",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          Switch(
            checked = preferences.buddyTouchThrough,
            onCheckedChange = onToggleBuddyTouchThrough,
            modifier = Modifier.testTag("behavior_toggle_touch_through"),
          )
        }

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          val isRunning = overlayState != OverlayRuntimeState.OFF
          Button(
            onClick = onSummonOrToggle,
            colors =
              if (isRunning && overlayState != OverlayRuntimeState.SNOOZED) {
                ButtonDefaults.buttonColors(
                  containerColor = MaterialTheme.colorScheme.surfaceVariant,
                  contentColor = MaterialTheme.colorScheme.onSurface,
                )
              } else ButtonDefaults.buttonColors(),
            modifier = Modifier.weight(1f).testTag("behavior_summon_button"),
          ) {
            Icon(
              imageVector =
                when (overlayState) {
                  OverlayRuntimeState.OFF,
                  OverlayRuntimeState.SNOOZED -> Icons.Default.PlayArrow
                  else -> Icons.Default.Stop
                },
              contentDescription = null,
              modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.size(6.dp))
            Text(
              when (overlayState) {
                OverlayRuntimeState.OFF -> "Summon Buddy"
                OverlayRuntimeState.SNOOZED -> "Wake Now"
                else -> "Hide Buddy"
              }
            )
          }
          OutlinedButton(
            onClick = onSnooze5Min,
            enabled = isRunning && overlayState != OverlayRuntimeState.SNOOZED,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            modifier = Modifier.weight(1f).testTag("behavior_snooze_button"),
          ) {
            Icon(Icons.Default.Bedtime, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.size(6.dp))
            Text("Snooze 5m")
          }
        }
      }
    }

    item {
      PanelCard(modifier = Modifier.testTag("gesture_reference_card")) {
        Text(
          text = "5-Gesture Overlay Controls (Zero Action Bars)",
          style = MaterialTheme.typography.titleMedium,
          fontWeight = FontWeight.Bold,
        )
        GestureRow("1x Tap (< 250ms)", "Starts Voice Talk with center-outward LED ripples")
        HorizontalDivider(color = MaterialTheme.colorScheme.outline)
        GestureRow("2x Tap (within 280ms)", "Ask Screen: scan-line sweep + screen capture")
        HorizontalDivider(color = MaterialTheme.colorScheme.outline)
        GestureRow("3.0s Static Hold", "Fills 360° mint progress ring & opens Ask Roamies pill")
        HorizontalDivider(color = MaterialTheme.colorScheme.outline)
        GestureRow("Hold & Drop on Bottom Pill", "Slow drop onto Snooze (5m) pill puts buddy to sleep")
        HorizontalDivider(color = MaterialTheme.colorScheme.outline)
        GestureRow("Fling Across Screen", "Bounces off edges with mint droplets & dizzy X X eyes")
        HorizontalDivider(color = MaterialTheme.colorScheme.outline)
        GestureRow("Gyro Shake / Wrist Flick", "Pops buddy back from Snooze with elastic jump burst")
        HorizontalDivider(color = MaterialTheme.colorScheme.outline)
        GestureRow("Wake Word ('Hey Romie / Jarvis / Glay / Ultren')", "Wakes from Snooze & listens on any companion or AI model name")
      }
    }
  }
}

@Composable
private fun GestureRow(gesture: String, effect: String) {
  Row(
    modifier = Modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.spacedBy(10.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Text(
      text = gesture,
      style = MaterialTheme.typography.labelLarge,
      color = MaterialTheme.colorScheme.primary,
      modifier = Modifier.weight(0.45f),
    )
    Text(
      text = effect,
      style = MaterialTheme.typography.bodySmall,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
      modifier = Modifier.weight(0.55f),
    )
  }
}
