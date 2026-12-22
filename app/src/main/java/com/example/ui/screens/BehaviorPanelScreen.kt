package com.example.ui.screens

import com.example.ui.theme.iosStaggeredReveal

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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.RuntimeOverlayBus
import com.example.data.local.RoamiesPreferences
import com.example.data.model.ActionSpeedMode
import com.example.data.model.BuddySize
import com.example.data.model.CompanionCharacter
import com.example.data.model.GyroscopicMode
import com.example.data.model.OverlayRuntimeState
import com.example.service.BatteryOptimizationHelper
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
  onSelectActionSpeedMode: (ActionSpeedMode) -> Unit = {},
  onToggleTopNotchPinned: (Boolean) -> Unit = {},
  onToggleLowRamMode: (Boolean) -> Unit = {},
) {
  val context = LocalContext.current
  val wakeBurstTs by RuntimeOverlayBus.wakeBurstTimestamp.collectAsState()
  val tapHopTs by RuntimeOverlayBus.tapHopTimestamp.collectAsState()
  val gyroTiltX by RuntimeOverlayBus.gyroTiltX.collectAsState()
  val gyroTiltY by RuntimeOverlayBus.gyroTiltY.collectAsState()
  var isBatteryExempt by remember(context, overlayState) {
    mutableStateOf(BatteryOptimizationHelper.isIgnoringBatteryOptimizations(context))
  }

  val previewDetector = remember(context) { ShakeDetector(context = context, onDoubleShake = {}) }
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
      PanelCard(modifier = Modifier.iosStaggeredReveal(0).testTag("character_roster_card")) {
        Text(
          text = "Companion",
          style = MaterialTheme.typography.titleMedium,
          fontWeight = FontWeight.SemiBold,
        )
        Text(
          text = "Pick your floating buddy. Choosing ChatGPT Skydive switches the app to a minimal layout.",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
          CompanionCharacter.entries.chunked(2).forEach { rowItems ->
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              rowItems.forEach { ch ->
                val selected = preferences.character == ch
                Surface(
                  shape = RoundedCornerShape(14.dp),
                  color =
                    if (selected) ch.primaryColor.copy(alpha = 0.14f)
                    else MaterialTheme.colorScheme.surfaceVariant,
                  contentColor = MaterialTheme.colorScheme.onSurface,
                  border =
                    BorderStroke(
                      width = if (selected) 1.75.dp else 1.dp,
                      color = if (selected) ch.primaryColor else MaterialTheme.colorScheme.outline,
                    ),
                  modifier =
                    Modifier.weight(1f)
                      .clickable {
                        RuntimeOverlayBus.triggerTapHop()
                        onSelectCharacter(ch)
                      }
                      .testTag("character_card_${ch.id}"),
                ) {
                  Column(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp, horizontal = 8.dp),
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
                      fontWeight = FontWeight.SemiBold,
                      maxLines = 1,
                      color = if (selected) ch.primaryColor else MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                      text = ch.subtitle,
                      style = MaterialTheme.typography.labelSmall,
                      maxLines = 1,
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                  }
                }
              }
              if (rowItems.size == 1) {
                Spacer(Modifier.weight(1f))
              }
            }
          }
        }
      }
    }

    item {
      PanelCard(modifier = Modifier.iosStaggeredReveal(1).testTag("gyroscopic_mode_card")) {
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
              colors = roamiesChipColors(),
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
            border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)),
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
      PanelCard(modifier = Modifier.iosStaggeredReveal(2).testTag("buddy_size_card")) {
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
              colors = roamiesChipColors(),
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
      PanelCard(modifier = Modifier.iosStaggeredReveal(3).testTag("skydive_speed_power_card")) {
        Text(
          text = "Skydive Speed & Power",
          style = MaterialTheme.typography.titleMedium,
          fontWeight = FontWeight.Bold,
        )
        Text(
          text = "Control cursor action pace, Top-Pin Notch visibility, low-RAM animation scaling, and background wake-word protection.",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        FlowRow(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          ActionSpeedMode.entries.forEach { mode ->
            FilterChip(
              selected = preferences.actionSpeedMode == mode,
              onClick = { onSelectActionSpeedMode(mode) },
              colors = roamiesChipColors(),
              label = { Text(mode.label) },
              modifier = Modifier.testTag("action_speed_chip_${mode.id}"),
            )
          }
        }
        Text(
          text = preferences.actionSpeedMode.description,
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.primary,
        )

        HorizontalDivider(color = MaterialTheme.colorScheme.outline)

        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text(
              "Show Skydive Top Pill",
              style = MaterialTheme.typography.bodyLarge,
              fontWeight = FontWeight.Medium,
            )
            Text(
              "Shows the minimal blue-purple pill beneath the cloud buddy only when ChatGPT Skydive is selected",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          Switch(
            checked = preferences.topNotchPinned,
            onCheckedChange = onToggleTopNotchPinned,
            modifier = Modifier.testTag("behavior_toggle_top_notch"),
          )
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outline)

        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text(
              "Low-RAM Animation Mode",
              style = MaterialTheme.typography.bodyLarge,
              fontWeight = FontWeight.Medium,
            )
            Text(
              "Reduces LED halo glow and pauses decorative loops to save battery & RAM",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          Switch(
            checked = preferences.lowRamModeEnabled,
            onCheckedChange = onToggleLowRamMode,
            modifier = Modifier.testTag("behavior_toggle_low_ram"),
          )
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outline)

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
            Text(
              text = "Battery Optimization Exemption",
              style = MaterialTheme.typography.bodyLarge,
              fontWeight = FontWeight.Medium,
            )
            Text(
              text =
                if (isBatteryExempt) "Unrestricted — keeps offline wake word alive in background."
                else "Recommended so Android doesn't kill the offline wake-word service.",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          OutlinedButton(
            onClick = {
              runCatching {
                context.startActivity(BatteryOptimizationHelper.createRequestExemptionIntent(context))
              }
              isBatteryExempt = BatteryOptimizationHelper.isIgnoringBatteryOptimizations(context)
            },
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            modifier = Modifier.testTag("battery_exempt_button"),
          ) {
            Text(if (isBatteryExempt) "Exempted" else "Exempt App")
          }
        }
      }
    }

    item {
      PanelCard(modifier = Modifier.iosStaggeredReveal(4).testTag("gesture_reference_card")) {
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
