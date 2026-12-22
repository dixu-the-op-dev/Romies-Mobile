package com.example.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.example.data.model.CompanionCharacter
import com.example.data.model.OverlayRuntimeState
import com.example.data.model.RoamieMood
import com.example.data.model.ToolUseAnimation
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val RoamieGrad0 = Color(0xFFE0FFF9)
private val RoamieGrad1 = Color(0xFF67E8F9)
private val RoamieGrad2 = Color(0xFF2DD4BF)
private val RoamieGrad3 = Color(0xFF10B981)
private val RoamieGrad4 = Color(0xFF065F46)
private val RoamieAmberTint = Color(0xFFFBBF24)
private val RoamieErrorCoral = Color(0xFFFB7185)
private val RoamieBlush = Color(0xFFF472B6)

fun resolveEffectiveRoamieMood(
  explicitMood: RoamieMood?,
  runtimeState: OverlayRuntimeState,
  toolAnimation: ToolUseAnimation,
  isSnoozeTargeted: Boolean,
  isDizzy: Boolean,
  audioAmplitude: Float,
  isGazeTrackingActive: Boolean,
): RoamieMood {
  if (explicitMood != null) return explicitMood
  return when {
    isDizzy -> RoamieMood.DIZZY_FLING
    isSnoozeTargeted || runtimeState == OverlayRuntimeState.SNOOZED -> RoamieMood.SLEEPY_SNOOZE
    toolAnimation == ToolUseAnimation.SCREEN_VISION -> RoamieMood.SCREEN_SCAN
    runtimeState == OverlayRuntimeState.THINKING -> RoamieMood.THINKING_SWIRL
    runtimeState == OverlayRuntimeState.ACTING -> RoamieMood.EXCITED_HOP
    runtimeState == OverlayRuntimeState.LISTENING -> RoamieMood.CURIOUS_TILT
    audioAmplitude > 0.16f -> RoamieMood.TALKING_SYNC
    isGazeTrackingActive -> RoamieMood.CURIOUS_TILT
    else -> RoamieMood.IDLE_HAPPY
  }
}

@Composable
fun CompanionAvatar(
  character: CompanionCharacter,
  size: Dp = 68.dp,
  audioAmplitude: Float = 0f,
  runtimeState: OverlayRuntimeState = OverlayRuntimeState.ACTIVE,
  toolAnimation: ToolUseAnimation = ToolUseAnimation.NONE,
  mood: RoamieMood? = null,
  isSnoozeTargeted: Boolean = false,
  isDizzy: Boolean = false,
  showDropShadow: Boolean = true,
  ledGlowIntensity: Float = 0.72f,
  holdProgress: Float = 0f,
  wakeBurstTimestamp: Long = 0L,
  tapHopTimestamp: Long = 0L,
  gyroTiltX: Float = 0f,
  gyroTiltY: Float = 0f,
  gazeTargetX: Int = 500,
  gazeTargetY: Int = 500,
  gazeUpdatedAtMs: Long = 0L,
  buddyPosX: Int = 500,
  buddyPosY: Int = 500,
  animationsPaused: Boolean = false,
  lowRamMode: Boolean = false,
  modifier: Modifier = Modifier,
) {
  val phase: Float
  val rippleProgress: Float
  val pulse: Float
  val blinkTick: Float
  val scanSweep: Float
  val snoozeFloat: Float

  if (animationsPaused) {
    phase = 0f
    rippleProgress = 0f
    pulse = 0.25f
    blinkTick = 0f
    scanSweep = 0f
    snoozeFloat = 0f
  } else {
    val transition = rememberInfiniteTransition(label = "companion_anim")
    val animSpeedScale = if (lowRamMode) 1.6f else 1.0f

    phase =
      transition.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(tween((2600 * animSpeedScale).toInt(), easing = LinearEasing), RepeatMode.Restart),
        label = "phase",
      ).value

    rippleProgress =
      transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween((800 * animSpeedScale).toInt(), easing = LinearEasing), RepeatMode.Restart),
        label = "ripple_08s",
      ).value

    pulse =
      transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween((1200 * animSpeedScale).toInt(), easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "pulse",
      ).value

    blinkTick =
      transition.animateFloat(
        initialValue = 0f,
        targetValue = 3.4f,
        animationSpec = infiniteRepeatable(tween(3400, easing = LinearEasing), RepeatMode.Restart),
        label = "blink",
      ).value

    scanSweep =
      transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween((1350 * animSpeedScale).toInt(), easing = LinearEasing), RepeatMode.Reverse),
        label = "scan_sweep",
      ).value

    snoozeFloat =
      transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(2200, easing = LinearEasing), RepeatMode.Restart),
        label = "snooze_zzz",
      ).value
  }
  val isBlinking = !animationsPaused && blinkTick > 3.20f

  // Active phone-wide activity eye tracking timer (focus lasts 3.8s per event, then gently relaxes)
  var isGazeTrackingActive by remember { mutableStateOf(false) }
  LaunchedEffect(gazeUpdatedAtMs) {
    if (gazeUpdatedAtMs > 0L) {
      val remaining = 3800L - (System.currentTimeMillis() - gazeUpdatedAtMs)
      if (remaining > 0L) {
        isGazeTrackingActive = true
        delay(remaining)
        isGazeTrackingActive = false
      } else {
        isGazeTrackingActive = false
      }
    } else {
      isGazeTrackingActive = false
    }
  }

  val activeMood =
    resolveEffectiveRoamieMood(
      explicitMood = mood,
      runtimeState = runtimeState,
      toolAnimation = toolAnimation,
      isSnoozeTargeted = isSnoozeTargeted,
      isDizzy = isDizzy,
      audioAmplitude = audioAmplitude,
      isGazeTrackingActive = isGazeTrackingActive,
    )
  val isSnoozing = activeMood == RoamieMood.SLEEPY_SNOOZE
  val isDizzyEffective = isDizzy || activeMood == RoamieMood.DIZZY_FLING
  val rawTargetGazeX =
    when {
      isSnoozing || isDizzyEffective -> 0f
      isGazeTrackingActive -> ((gazeTargetX - buddyPosX).toFloat() / 320f).coerceIn(-1f, 1f)
      activeMood == RoamieMood.THINKING_SWIRL -> sin((phase * 1.4).toDouble()).toFloat() * 0.9f
      activeMood == RoamieMood.CURIOUS_TILT -> 0.55f
      else -> sin((phase * 0.55).toDouble()).toFloat() * 0.45f
    }
  val rawTargetGazeY =
    when {
      isSnoozing || isDizzyEffective -> 0f
      isGazeTrackingActive -> ((gazeTargetY - buddyPosY).toFloat() / 320f).coerceIn(-1f, 1f)
      activeMood == RoamieMood.THINKING_SWIRL -> -0.55f
      activeMood == RoamieMood.CURIOUS_TILT -> -0.2f
      else -> cos((phase * 0.45).toDouble()).toFloat() * 0.25f
    }

  val smoothGazeX by
    animateFloatAsState(
      targetValue = rawTargetGazeX,
      animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMediumLow),
      label = "gaze_x",
    )
  val smoothGazeY by
    animateFloatAsState(
      targetValue = rawTargetGazeY,
      animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMediumLow),
      label = "gaze_y",
    )

  val gazeCellX =
    when {
      smoothGazeX <= -0.30f -> -1
      smoothGazeX >= 0.30f -> 1
      else -> 0
    }
  val gazeCellY =
    when {
      smoothGazeY <= -0.32f -> -1
      smoothGazeY >= 0.32f -> 1
      else -> 0
    }

  // One-shot Tap Hop + Squash-and-Stretch spring
  val tapScaleX = remember { Animatable(1f) }
  val tapScaleY = remember { Animatable(1f) }
  val tapHopY = remember { Animatable(0f) }

  LaunchedEffect(tapHopTimestamp) {
    if (tapHopTimestamp > 0L) {
      launch {
        tapScaleX.animateTo(1.18f, tween(65))
        tapScaleX.animateTo(0.90f, tween(105))
        tapScaleX.animateTo(1f, spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessMedium))
      }
      launch {
        tapScaleY.animateTo(0.82f, tween(65))
        tapScaleY.animateTo(1.14f, tween(105))
        tapScaleY.animateTo(1f, spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessMedium))
      }
      launch {
        tapHopY.animateTo(-18f, tween(120, easing = FastOutSlowInEasing))
        tapHopY.animateTo(0f, spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessMedium))
      }
    }
  }

  // One-shot Shake/Gyro Wake Pop-Up Burst
  val wakeBurstProgress = remember { Animatable(1f) }
  val wakeJumpY = remember { Animatable(0f) }
  val wakePopScale = remember { Animatable(1f) }
  LaunchedEffect(wakeBurstTimestamp) {
    if (wakeBurstTimestamp > 0L) {
      launch {
        wakeBurstProgress.snapTo(0f)
        wakeBurstProgress.animateTo(1f, tween(1050, easing = FastOutSlowInEasing))
      }
      launch {
        wakePopScale.snapTo(0.14f)
        wakePopScale.animateTo(1.25f, tween(175, easing = FastOutSlowInEasing))
        wakePopScale.animateTo(
          1f,
          spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMediumLow),
        )
      }
      launch {
        wakeJumpY.snapTo(18f)
        wakeJumpY.animateTo(-28f, tween(170, easing = FastOutSlowInEasing))
        wakeJumpY.animateTo(0f, spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessMedium))
        wakeJumpY.animateTo(-12f, tween(120, easing = FastOutSlowInEasing))
        wakeJumpY.animateTo(0f, spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessMedium))
      }
    }
  }

  val holdAnticipationScale by
    animateFloatAsState(
      targetValue = if (holdProgress > 0f) (1f - 0.08f * holdProgress) else 1f,
      animationSpec = tween(80),
      label = "hold_anticipation",
    )

  val isSkydive = character == CompanionCharacter.SKYDIVE

  // Living levitation + mood-specific micro-tilt (Skydive stays serene & minimal — no goofy tilt/bob)
  val floatBobPx =
    if (isSkydive) {
      when (activeMood) {
        RoamieMood.SLEEPY_SNOOZE -> 0f
        RoamieMood.EXCITED_HOP, RoamieMood.WINK_SUCCESS -> -abs(sin(phase * 1.4)).toFloat() * 3.0f
        else -> sin((phase * 0.65f).toDouble()).toFloat() * 1.6f
      }
    } else {
      when (activeMood) {
        RoamieMood.SLEEPY_SNOOZE -> sin(phase.toDouble()).toFloat() * 1.6f
        RoamieMood.EXCITED_HOP -> -abs(sin(phase * 2.4)).toFloat() * 11f
        RoamieMood.SPEED_DASH -> -abs(sin(phase * 3.6)).toFloat() * 12f
        RoamieMood.WINK_SUCCESS -> -abs(sin(phase * 1.8)).toFloat() * 7f
        RoamieMood.SURPRISED -> -6.5f + sin(phase * 3.0).toFloat() * 2.5f
        RoamieMood.THINKING_SWIRL -> sin(phase * 1.6).toFloat() * 4.5f
        else -> sin(phase.toDouble()).toFloat() * 5.2f
      }
    }
  val gazeLeanDeg = if (isGazeTrackingActive && !isSnoozing && !isDizzyEffective) smoothGazeX * 3.8f else 0f
  val tiltDeg =
    if (isSkydive) {
      0f
    } else {
      when (activeMood) {
        RoamieMood.SLEEPY_SNOOZE -> -5f
        RoamieMood.SPEED_DASH -> 14f + sin(phase * 4.0).toFloat() * 2.5f
        RoamieMood.CURIOUS_TILT -> 9.5f + gazeLeanDeg
        RoamieMood.OOPS_ERROR -> sin(phase * 5.0).toFloat() * 8.5f
        RoamieMood.THINKING_SWIRL -> sin(phase.toDouble()).toFloat() * 4.5f + gazeLeanDeg
        RoamieMood.WINK_SUCCESS -> -4f
        else -> sin((phase * 0.5f).toDouble()).toFloat() * 2.2f + gazeLeanDeg
      }
    }

  val activeAmp =
    when {
      audioAmplitude > 0.02f -> audioAmplitude
      activeMood == RoamieMood.TALKING_SYNC -> 0.45f + 0.35f * pulse
      runtimeState == OverlayRuntimeState.LISTENING -> 0.36f + 0.34f * pulse
      runtimeState == OverlayRuntimeState.THINKING || runtimeState == OverlayRuntimeState.ACTING ->
        0.26f + 0.24f * pulse
      else -> 0.05f * pulse
    }
  val isTalkingSpriteOpen =
    activeAmp > 0.16f && !isSnoozing && runtimeState != OverlayRuntimeState.LISTENING && activeMood != RoamieMood.SURPRISED

  // High-resolution 24x20 Pixel Sprite with tracked gaze pupils + blink + talking state
  val spriteBitmap =
    remember(character, isBlinking || isSnoozing, gazeCellX, gazeCellY, isTalkingSpriteOpen) {
      if (
        character != CompanionCharacter.ROAMIE_LED &&
          character != CompanionCharacter.JARVIS &&
          character != CompanionCharacter.SKYDIVE
      ) {
        buildHighResPixelSpriteBitmap(
          character = character,
          blink = isBlinking || isSnoozing,
          gazeX = gazeCellX,
          gazeY = gazeCellY,
          isTalking = isTalkingSpriteOpen,
        )
      } else null
    }

  val gyroOffsetX =
    if (isSkydive || isSnoozing || isDizzyEffective) 0f
    else gyroTiltX * 7f + if (activeMood == RoamieMood.OOPS_ERROR) sin(phase * 6.0).toFloat() * 3.5f else 0f
  val gyroOffsetY = if (isSkydive || isSnoozing || isDizzyEffective) 0f else gyroTiltY * 5f
  val totalLiftPx = floatBobPx + tapHopY.value + wakeJumpY.value + gyroOffsetY

  Column(
    horizontalAlignment = Alignment.CenterHorizontally,
    modifier = modifier,
  ) {
    Canvas(
      modifier =
        Modifier.size(size)
          .graphicsLayer {
            translationX = gyroOffsetX
            translationY = totalLiftPx
            val calmScale = if (isSkydive) 1f + (pulse - 0.5f) * 0.025f else 1f
            scaleX = calmScale * tapScaleX.value * holdAnticipationScale * wakePopScale.value
            scaleY = calmScale * tapScaleY.value * holdAnticipationScale * wakePopScale.value
            rotationZ =
              when {
                isSkydive -> 0f
                isDizzyEffective -> sin((phase * 3f).toDouble()).toFloat() * 14f
                else -> tiltDeg + (if (isSnoozing) 0f else gyroTiltX * 5.5f)
              }
          }
    ) {
      val glowBoost = ledGlowIntensity.coerceIn(0.15f, 1f)
      val outerRadius = this.size.minDimension / 2f
      val glowAlpha = ((0.28f + activeAmp * 0.45f) * glowBoost).coerceIn(0.14f, 0.90f)
      val effectiveTool =
        when {
          toolAnimation != ToolUseAnimation.NONE -> toolAnimation
          activeMood == RoamieMood.SCREEN_SCAN -> ToolUseAnimation.SCREEN_VISION
          runtimeState == OverlayRuntimeState.ACTING -> ToolUseAnimation.HANDS_CONTROL
          else -> ToolUseAnimation.NONE
        }

      // 1. Subtle radial ambient aura (skipped for Skydive — its bloom hugs the scalloped cloud itself)
      val primaryGlow =
        when {
          activeMood == RoamieMood.OOPS_ERROR -> RoamieErrorCoral
          isSnoozing -> lerp(character.primaryColor, RoamieAmberTint, 0.72f)
          else -> character.primaryColor
        }
      if (!isSkydive) {
        drawCircle(
          brush =
            Brush.radialGradient(
              colors =
                listOf(
                  primaryGlow.copy(alpha = glowAlpha * 0.72f),
                  if (character == CompanionCharacter.ROAMIE_LED) {
                    Color(0xFF041311).copy(alpha = 0.85f * glowBoost)
                  } else character.secondaryColor.copy(alpha = glowAlpha * 0.30f),
                  Color.Transparent,
                ),
              center = center,
              radius = outerRadius,
            ),
          radius = outerRadius,
          center = center,
        )
      }

      // 2. Concentric outward-expanding ripples when Listening or Speaking (non-Skydive)
      if (!isSkydive && (runtimeState == OverlayRuntimeState.LISTENING || activeMood == RoamieMood.TALKING_SYNC || activeAmp > 0.14f)) {
        val ringCount = if (runtimeState == OverlayRuntimeState.LISTENING) 3 else 2
        for (i in 0 until ringCount) {
          val staggered = (rippleProgress + i.toFloat() / ringCount) % 1f
          val r = outerRadius * (0.68f + staggered * 0.34f)
          val alpha = ((1f - staggered) * (0.58f + activeAmp * 0.25f) * glowBoost).coerceIn(0f, 0.78f)
          drawCircle(
            color = primaryGlow.copy(alpha = alpha),
            radius = r,
            center = center,
            style = Stroke(width = outerRadius * (0.045f * (1f - staggered * 0.45f))),
          )
        }
      }

      // 3. Tool-specific outer HUD animations (themed per character; suppressed for calm Skydive)
      if (!isSkydive) when (effectiveTool) {
        ToolUseAnimation.SCREEN_VISION -> {
          drawViewfinderBrackets(outerRadius * 0.88f, character.secondaryColor.copy(alpha = 0.88f * glowBoost))
        }
        ToolUseAnimation.WEB_MCP -> {
          val orbitR = outerRadius * 0.90f
          drawCircle(
            color = character.secondaryColor.copy(alpha = 0.34f * glowBoost),
            radius = orbitR,
            center = center,
            style = Stroke(width = outerRadius * 0.028f),
          )
          for (sat in 0..1) {
            val a = phase * (if (sat == 0) 2.0f else -1.5f) + sat * PI.toFloat()
            val sx = center.x + cos(a) * orbitR
            val sy = center.y + sin(a) * orbitR
            drawCircle(
              color = if (sat == 0) Color.White else character.primaryColor,
              radius = outerRadius * 0.07f,
              center = Offset(sx, sy),
            )
          }
        }
        ToolUseAnimation.HANDS_CONTROL -> {
          val actR = outerRadius * (0.72f + rippleProgress * 0.28f)
          drawCircle(
            color = character.secondaryColor.copy(alpha = (1f - rippleProgress) * 0.70f),
            radius = actR,
            center = center,
            style = Stroke(width = outerRadius * 0.04f),
          )
        }
        ToolUseAnimation.NONE -> Unit
      }

      // 4. Thinking spinning swirl + 3 orbiting dots (themed per character; Skydive breathes softly inside cloud)
      if (!isSkydive && (runtimeState == OverlayRuntimeState.THINKING || activeMood == RoamieMood.THINKING_SWIRL) &&
        effectiveTool == ToolUseAnimation.NONE
      ) {
        val thinkR = outerRadius * 0.88f
        val deg = (phase / (2f * PI.toFloat())) * 360f
        drawArc(
          color = character.secondaryColor.copy(alpha = 0.84f),
          startAngle = deg,
          sweepAngle = 110f,
          useCenter = false,
          topLeft = Offset(center.x - thinkR, center.y - thinkR),
          size = Size(thinkR * 2f, thinkR * 2f),
          style = Stroke(width = outerRadius * 0.055f, cap = StrokeCap.Round),
        )
        drawArc(
          color = character.primaryColor.copy(alpha = 0.62f),
          startAngle = deg + 180f,
          sweepAngle = 70f,
          useCenter = false,
          topLeft = Offset(center.x - thinkR, center.y - thinkR),
          size = Size(thinkR * 2f, thinkR * 2f),
          style = Stroke(width = outerRadius * 0.045f, cap = StrokeCap.Round),
        )
        for (dot in 0..2) {
          val a = phase * 1.8f + dot * (2f * PI.toFloat() / 3f)
          drawCircle(
            color = Color.White,
            radius = outerRadius * 0.052f,
            center = Offset(center.x + cos(a) * thinkR, center.y + sin(a) * thinkR),
          )
        }
      }

      // 5. Core Mascot Renderer
      when (character) {
        CompanionCharacter.ROAMIE_LED ->
          drawRoamieLedMatrix24(
            phase = phase,
            pulse = pulse,
            rippleProgress = rippleProgress,
            scanSweep = scanSweep,
            amp = activeAmp,
            isBlinking = isBlinking,
            isSnoozing = isSnoozing,
            isDizzy = isDizzyEffective,
            isWakeActive = wakeBurstProgress.value < 0.85f,
            runtimeState = runtimeState,
            toolAnimation = effectiveTool,
            mood = activeMood,
            glowIntensity = glowBoost,
            gazeCellX = gazeCellX,
            gazeCellY = gazeCellY,
            gazeTrackingActive = isGazeTrackingActive,
          )
        CompanionCharacter.SKYDIVE ->
          drawSkydiveCloudBuddy(
            phase = phase,
            pulse = pulse,
            amp = activeAmp,
            scanSweep = scanSweep,
            isSnoozing = isSnoozing,
            isDizzy = isDizzyEffective,
            runtimeState = runtimeState,
            toolAnimation = effectiveTool,
            mood = activeMood,
            glowIntensity = glowBoost,
            gazeNormX = smoothGazeX,
            gazeNormY = smoothGazeY,
          )
        CompanionCharacter.JARVIS ->
          drawJarvisLedSphere(
            phase = phase,
            amp = activeAmp,
            scanSweep = scanSweep,
            isSnoozing = isSnoozing,
            runtimeState = runtimeState,
            toolAnimation = effectiveTool,
            character = character,
            glowIntensity = glowBoost,
            gazeNormX = smoothGazeX,
            gazeNormY = smoothGazeY,
          )
        else -> {
          val r = this.size.minDimension * 0.40f
          // 2.5D Comic ink backing + bright glass rim
          drawCircle(color = Color(0xFF04070B), radius = r + this.size.minDimension * 0.025f, center = center)
          drawCircle(
            brush =
              Brush.radialGradient(
                colors = listOf(Color(0xFF142131), Color(0xFF0B1017)),
                center = center,
                radius = r,
              ),
            radius = r,
            center = center,
          )
          drawCircle(
            color = primaryGlow.copy(alpha = 0.85f * glowBoost),
            radius = r,
            center = center,
            style = Stroke(width = this.size.minDimension * 0.032f),
          )
          if (spriteBitmap != null) {
            val spriteW = (this.size.minDimension * 0.70f).roundToInt().coerceAtLeast(24)
            val spriteH = (spriteW * (20f / 24f)).roundToInt().coerceAtLeast(20)
            val topLeftX = ((this.size.width - spriteW) / 2f).roundToInt()
            val bounceY =
              when {
                isSnoozing -> 2f
                audioAmplitude > 0.1f -> -audioAmplitude * 4f
                !isBlinking -> (pulse - 0.5f) * 2.5f
                else -> 0f
              }
            val topLeftY = ((this.size.height - spriteH) / 2f + bounceY).roundToInt()
            drawImage(
              image = spriteBitmap,
              dstOffset = IntOffset(topLeftX, topLeftY),
              dstSize = IntSize(spriteW, spriteH),
              filterQuality = FilterQuality.None,
            )
          }
          if (effectiveTool == ToolUseAnimation.SCREEN_VISION) {
            val beamY = (center.y - r) + scanSweep * (r * 2f)
            drawLine(
              color = RoamieGrad1.copy(alpha = 0.9f),
              start = Offset(center.x - r * 0.92f, beamY),
              end = Offset(center.x + r * 0.92f, beamY),
              strokeWidth = outerRadius * 0.06f,
            )
          }
        }
      }

      // Playful dizzy X X overlay for non-Roamie-LED characters
      if (isDizzyEffective && character != CompanionCharacter.ROAMIE_LED) {
        val eyeSpan = outerRadius * 0.28f
        val eyeSize = outerRadius * 0.13f
        val eyeY = center.y - outerRadius * 0.10f
        val xColor = Color(0xFFE0FFF9)
        val strokeW = outerRadius * 0.055f
        listOf(center.x - eyeSpan, center.x + eyeSpan).forEach { ex ->
          drawLine(xColor, Offset(ex - eyeSize, eyeY - eyeSize), Offset(ex + eyeSize, eyeY + eyeSize), strokeW, StrokeCap.Round)
          drawLine(xColor, Offset(ex + eyeSize, eyeY - eyeSize), Offset(ex - eyeSize, eyeY + eyeSize), strokeW, StrokeCap.Round)
        }
      }

      // 6. Floating "Z z" particles when Snoozing
      if (isSnoozing) {
        drawSnoozeZParticles(outerRadius, snoozeFloat)
      }

      // 6b. Success checkmark spark (WINK_SUCCESS) or "!" badge (SURPRISED / OOPS_ERROR)
      if (activeMood == RoamieMood.WINK_SUCCESS) {
        val bx = center.x + outerRadius * 0.65f
        val by = center.y - outerRadius * 0.65f
        val r = outerRadius * 0.22f
        drawCircle(Color(0xFF22C55E), radius = r, center = Offset(bx, by))
        drawCircle(Color(0xFF04070B), radius = r, center = Offset(bx, by), style = Stroke(width = outerRadius * 0.045f))
        val check = Path().apply {
          moveTo(bx - r * 0.42f, by + r * 0.05f)
          lineTo(bx - r * 0.08f, by + r * 0.40f)
          lineTo(bx + r * 0.48f, by - r * 0.34f)
        }
        drawPath(check, Color.White, style = Stroke(width = outerRadius * 0.055f, cap = StrokeCap.Round))
      } else if (activeMood == RoamieMood.SURPRISED || activeMood == RoamieMood.OOPS_ERROR) {
        val bx = center.x + outerRadius * 0.64f
        val by = center.y - outerRadius * 0.64f
        val r = outerRadius * 0.21f
        val badgeColor = if (activeMood == RoamieMood.OOPS_ERROR) RoamieErrorCoral else RoamieAmberTint
        drawCircle(badgeColor, radius = r, center = Offset(bx, by))
        drawCircle(Color(0xFF04070B), radius = r, center = Offset(bx, by), style = Stroke(width = outerRadius * 0.04f))
        drawLine(Color(0xFF04070B), Offset(bx, by - r * 0.45f), Offset(bx, by + r * 0.08f), strokeWidth = outerRadius * 0.055f, cap = StrokeCap.Round)
        drawCircle(Color(0xFF04070B), radius = outerRadius * 0.032f, center = Offset(bx, by + r * 0.36f))
      }

      // 7. Shake Wake Energy Burst
      if (wakeBurstProgress.value < 1f) {
        val t = wakeBurstProgress.value
        val burstAlpha = (1f - t).coerceIn(0f, 1f)
        val rays = 8
        for (i in 0 until rays) {
          val angle = (i.toFloat() / rays) * (2f * PI.toFloat()) + 0.25f
          val rInner = outerRadius * (0.62f + t * 0.34f)
          val rOuter = outerRadius * (0.80f + t * 0.22f)
          drawLine(
            color = (if (i % 2 == 0) RoamieGrad0 else RoamieGrad2).copy(alpha = burstAlpha),
            start = Offset(center.x + cos(angle) * rInner, center.y + sin(angle) * rInner),
            end = Offset(center.x + cos(angle) * rOuter, center.y + sin(angle) * rOuter),
            strokeWidth = outerRadius * 0.055f,
            cap = StrokeCap.Round,
          )
          val dotR = outerRadius * (0.76f + t * 0.25f)
          drawCircle(
            color = RoamieGrad1.copy(alpha = burstAlpha * 0.9f),
            radius = outerRadius * 0.042f * (1f - t * 0.5f),
            center = Offset(center.x + cos(angle + 0.2f) * dotR, center.y + sin(angle + 0.2f) * dotR),
          )
        }
      }

      // 8. 3000ms Static Hold 360-degree mint progress ring
      if (holdProgress > 0f) {
        val clamped = holdProgress.coerceIn(0f, 1f)
        val ringRadius = outerRadius * 0.93f
        val strokeW = this.size.minDimension * 0.072f
        val topLeft = Offset(center.x - ringRadius, center.y - ringRadius)
        val arcSize = Size(ringRadius * 2f, ringRadius * 2f)
        drawArc(
          color = Color(0xFF1F2933),
          startAngle = -90f,
          sweepAngle = 360f,
          useCenter = false,
          topLeft = topLeft,
          size = arcSize,
          style = Stroke(width = strokeW, cap = StrokeCap.Round),
        )
        drawArc(
          brush = Brush.sweepGradient(listOf(RoamieGrad2, RoamieGrad1, RoamieGrad0)),
          startAngle = -90f,
          sweepAngle = 360f * clamped,
          useCenter = false,
          topLeft = topLeft,
          size = arcSize,
          style = Stroke(width = strokeW, cap = StrokeCap.Round),
        )
        val tipRad = ((-90f + 360f * clamped) * (PI / 180.0)).toFloat()
        val tipCenter = Offset(center.x + cos(tipRad) * ringRadius, center.y + sin(tipRad) * ringRadius)
        drawCircle(color = RoamieGrad0, radius = strokeW * 0.72f, center = tipCenter)
      }
    }

    if (showDropShadow && !isSkydive) {
      Spacer(Modifier.height(6.dp))
      val liftFactor = (1f - (-totalLiftPx / 28f)).coerceIn(0.68f, 1.06f)
      Canvas(modifier = Modifier.width(size * 0.72f).height(10.dp)) {
        val shadowW = this.size.width * liftFactor
        val shadowH = this.size.height * liftFactor
        val left = (this.size.width - shadowW) / 2f
        val top = (this.size.height - shadowH) / 2f
        drawOval(
          brush =
            Brush.radialGradient(
              colors = listOf(Color.Black.copy(alpha = 0.45f * liftFactor), Color.Transparent),
              center = Offset(this.size.width / 2f, this.size.height / 2f),
              radius = (shadowW / 2f).coerceAtLeast(1f),
            ),
          topLeft = Offset(left, top),
          size = Size(shadowW, shadowH),
        )
      }
    }
  }
}

private fun DrawScope.drawViewfinderBrackets(radius: Float, color: Color) {
  val stroke = radius * 0.075f
  val len = radius * 0.36f
  val corners = listOf(-1f to -1f, 1f to -1f, -1f to 1f, 1f to 1f)
  corners.forEach { (sx, sy) ->
    val cx = center.x + sx * radius * 0.88f
    val cy = center.y + sy * radius * 0.88f
    drawLine(color, Offset(cx, cy), Offset(cx - sx * len, cy), strokeWidth = stroke, cap = StrokeCap.Round)
    drawLine(color, Offset(cx, cy), Offset(cx, cy - sy * len), strokeWidth = stroke, cap = StrokeCap.Round)
  }
}

private fun DrawScope.drawSnoozeZParticles(outerRadius: Float, t: Float) {
  val alpha1 = if (t < 0.7f) 1f - (t / 0.7f) else 0f
  val t2 = (t + 0.5f) % 1f
  val alpha2 = if (t2 < 0.7f) 1f - (t2 / 0.7f) else 0f

  fun drawMiniZ(x: Float, y: Float, sizePx: Float, alpha: Float) {
    if (alpha <= 0.05f) return
    val p =
      Path().apply {
        moveTo(x, y)
        lineTo(x + sizePx, y)
        lineTo(x, y + sizePx)
        lineTo(x + sizePx, y + sizePx)
      }
    drawPath(
      path = p,
      color = RoamieAmberTint.copy(alpha = alpha),
      style = Stroke(width = sizePx * 0.24f, cap = StrokeCap.Round),
    )
  }

  val baseX = center.x + outerRadius * 0.45f
  val baseY = center.y - outerRadius * 0.45f
  drawMiniZ(baseX + t * outerRadius * 0.18f, baseY - t * outerRadius * 0.42f, outerRadius * 0.19f, alpha1)
  drawMiniZ(baseX + t2 * outerRadius * 0.24f, baseY - t2 * outerRadius * 0.38f, outerRadius * 0.14f, alpha2)
}

private enum class LedPixelRole {
  BODY,
  DARK_INK,
  PUPIL_GLOW,
  BLUSH_SPARK,
  SPECULAR_RIM,
}

/**
 * High-resolution 24x24 circularly-masked 2D LED/pixel-matrix Roamie mascot
 * with glossy 2.5D comic ink rim, diagonal #E0FFF9 -> #67E8F9 -> #2DD4BF -> #10B981 -> #065F46
 * shader, tracked 2D eye pupils (follows live phone activity!), cheek blush, and animated equalizer mouth.
 */
private fun DrawScope.drawRoamieLedMatrix24(
  phase: Float,
  pulse: Float,
  rippleProgress: Float,
  scanSweep: Float,
  amp: Float,
  isBlinking: Boolean,
  isSnoozing: Boolean,
  isDizzy: Boolean,
  isWakeActive: Boolean,
  runtimeState: OverlayRuntimeState,
  toolAnimation: ToolUseAnimation,
  mood: RoamieMood,
  glowIntensity: Float,
  gazeCellX: Int,
  gazeCellY: Int,
  gazeTrackingActive: Boolean,
) {
  val sphereDiameter = size.minDimension * 0.84f
  val sphereRadius = sphereDiameter / 2f
  val left = center.x - sphereRadius
  val top = center.y - sphereRadius

  // Comic dark ink outer ring + deep LED chassis
  drawCircle(
    color = Color(0xFF03070C),
    radius = sphereRadius + size.minDimension * 0.032f,
    center = center,
  )
  drawCircle(
    brush =
      Brush.radialGradient(
        colors = listOf(Color(0xFF0A2420), Color(0xFF03100E)),
        center = center,
        radius = sphereRadius,
      ),
    radius = sphereRadius,
    center = center,
  )
  drawCircle(
    color =
      (when {
        mood == RoamieMood.OOPS_ERROR -> RoamieErrorCoral
        isSnoozing -> RoamieAmberTint
        else -> RoamieGrad2
      }).copy(alpha = 0.62f * glowIntensity),
    radius = sphereRadius,
    center = center,
    style = Stroke(width = size.minDimension * 0.025f),
  )

  val gridSize = 24
  val gap = 0.75.dp.toPx().coerceAtMost(sphereDiameter / (gridSize * 3.4f))
  val cellPitch = sphereDiameter / gridSize
  val pixelSize = (cellPitch - gap).coerceAtLeast(1.0f)
  val maskRadiusCells = (gridSize / 2f) - 0.35f
  val centerCell = (gridSize - 1) / 2f

  val scanRow = scanSweep * (gridSize - 1)
  val rippleDist = rippleProgress * (gridSize * 0.68f)
  val orbitAngle = phase * 1.5f
  val talkPhase = ((phase * 3.5f).roundToInt() % 2 == 0)
  val isTalkingMouthOpen = amp > 0.16f && !isSnoozing && runtimeState != OverlayRuntimeState.LISTENING

  for (row in 0 until gridSize) {
    for (col in 0 until gridSize) {
      val dx = col - centerCell
      val dy = row - centerCell
      val distCells = hypot(dx.toDouble(), dy.toDouble()).toFloat()
      if (distCells > maskRadiusCells) continue

      val role =
        classifyRoamie24Pixel(
          row = row,
          col = col,
          isBlinking = isBlinking,
          isSnoozing = isSnoozing,
          isDizzy = isDizzy,
          mood = mood,
          isListening = runtimeState == OverlayRuntimeState.LISTENING,
          isThinking = runtimeState == OverlayRuntimeState.THINKING || mood == RoamieMood.THINKING_SWIRL,
          isActing = runtimeState == OverlayRuntimeState.ACTING || mood == RoamieMood.EXCITED_HOP || isWakeActive,
          isTalkingOpen = isTalkingMouthOpen,
          talkAltFrame = talkPhase,
          gazeX = gazeCellX,
          gazeY = gazeCellY,
          gazeActive = gazeTrackingActive,
          distCells = distCells,
          maskRadiusCells = maskRadiusCells,
        )

      val tDiag = ((row + col) / ((gridSize - 1) * 2f)).coerceIn(0f, 1f)
      val baseColor =
        when {
          mood == RoamieMood.OOPS_ERROR -> lerp(sampleRoamieDiagonalGradient(tDiag), RoamieErrorCoral, 0.42f)
          isSnoozing -> lerp(sampleRoamieDiagonalGradient(tDiag), RoamieAmberTint, 0.38f)
          else -> sampleRoamieDiagonalGradient(tDiag)
        }

      var brightness = (0.80f + 0.15f * pulse) * (0.68f + 0.32f * glowIntensity)

      if (runtimeState == OverlayRuntimeState.LISTENING || mood == RoamieMood.TALKING_SYNC || amp > 0.14f) {
        val wave = 1f - (abs(distCells - rippleDist) / 3.2f).coerceIn(0f, 1f)
        brightness += wave * (0.28f + amp * 0.48f)
      }

      var tintColor = baseColor
      when (toolAnimation) {
        ToolUseAnimation.SCREEN_VISION -> {
          val scanGlow = 1f - (abs(row - scanRow) / 1.8f).coerceIn(0f, 1f)
          if (scanGlow > 0.12f) {
            tintColor = lerp(baseColor, RoamieGrad0, scanGlow * 0.95f)
            brightness += scanGlow * 0.55f
          }
        }
        ToolUseAnimation.WEB_MCP -> {
          val cellAngle = atan2(dy.toDouble(), dx.toDouble()).toFloat()
          val angleDiff = abs(((cellAngle - orbitAngle + PI * 3) % (2 * PI)) - PI).toFloat()
          if (distCells in (maskRadiusCells - 2.6f)..maskRadiusCells && angleDiff < 0.72f) {
            tintColor = RoamieGrad0
            brightness = 1.25f
          }
        }
        ToolUseAnimation.HANDS_CONTROL -> {
          val radialPulse = 1f - (abs(distCells - (pulse * maskRadiusCells)) / 2.6f).coerceIn(0f, 1f)
          brightness += radialPulse * 0.45f
        }
        ToolUseAnimation.NONE -> {
          if (runtimeState == OverlayRuntimeState.THINKING || mood == RoamieMood.THINKING_SWIRL) {
            val thinkWave = 1f - (abs(((row + col) / 2f) - (scanSweep * (gridSize - 1))) / 2.8f).coerceIn(0f, 1f)
            tintColor = lerp(baseColor, RoamieGrad0, thinkWave * 0.45f)
            brightness += thinkWave * 0.25f
          }
        }
      }

      val finalColor =
        when (role) {
          LedPixelRole.DARK_INK -> Color(0xFF041311).copy(alpha = 0.96f)
          LedPixelRole.PUPIL_GLOW -> RoamieGrad0
          LedPixelRole.BLUSH_SPARK -> lerp(tintColor, RoamieBlush, 0.52f).copy(alpha = 0.95f)
          LedPixelRole.SPECULAR_RIM -> lerp(tintColor, Color.White, 0.62f).copy(alpha = 0.96f)
          LedPixelRole.BODY -> tintColor.copy(alpha = brightness.coerceIn(0.32f, 1.0f))
        }

      val px = left + col * cellPitch + gap * 0.5f
      val py = top + row * cellPitch + gap * 0.5f
      drawRoundRect(
        color = finalColor,
        topLeft = Offset(px, py),
        size = Size(pixelSize, pixelSize),
        cornerRadius = CornerRadius(pixelSize * 0.24f, pixelSize * 0.24f),
      )
    }
  }

  if (toolAnimation == ToolUseAnimation.SCREEN_VISION) {
    val lineY = top + scanSweep * sphereDiameter
    val dyFromCenter = abs(lineY - center.y)
    if (dyFromCenter < sphereRadius) {
      val halfChord = kotlin.math.sqrt((sphereRadius * sphereRadius - dyFromCenter * dyFromCenter).coerceAtLeast(0f))
      drawLine(
        brush = Brush.horizontalGradient(listOf(Color.Transparent, RoamieGrad0, Color.Transparent)),
        start = Offset(center.x - halfChord, lineY),
        end = Offset(center.x + halfChord, lineY),
        strokeWidth = size.minDimension * 0.032f,
      )
    }
  }
}

private fun classifyRoamie24Pixel(
  row: Int,
  col: Int,
  isBlinking: Boolean,
  isSnoozing: Boolean,
  isDizzy: Boolean,
  mood: RoamieMood,
  isListening: Boolean,
  isThinking: Boolean,
  isActing: Boolean,
  isTalkingOpen: Boolean,
  talkAltFrame: Boolean,
  gazeX: Int,
  gazeY: Int,
  gazeActive: Boolean,
  distCells: Float,
  maskRadiusCells: Float,
): LedPixelRole {
  // Subtle iOS glass specular pixels near upper-left edge
  if (distCells > maskRadiusCells - 1.3f && row in 2..6 && col in 5..10) {
    return LedPixelRole.SPECULAR_RIM
  }

  val eyeShiftCol = if (isSnoozing || isDizzy) 0 else gazeX.coerceIn(-1, 1)
  val eyeShiftRow = if (isSnoozing || isDizzy) 0 else gazeY.coerceIn(-1, 1)

  fun classifyEye(centerCol: Int, centerRow: Int, isRightEye: Boolean): LedPixelRole? {
    return when {
      isDizzy -> {
        val dr = row - centerRow
        val dc = col - centerCol
        if (abs(dr) <= 1 && abs(dc) <= 1 && abs(dr) == abs(dc)) LedPixelRole.DARK_INK else null
      }
      mood == RoamieMood.OOPS_ERROR -> {
        // Slanted > < worried eyes
        val dr = row - centerRow
        val dc = col - centerCol
        val match =
          if (!isRightEye) (dc == 0 && dr == 0) || (dc == -1 && abs(dr) == 1)
          else (dc == 0 && dr == 0) || (dc == 1 && abs(dr) == 1)
        if (match) LedPixelRole.DARK_INK else null
      }
      mood == RoamieMood.WINK_SUCCESS && isRightEye -> {
        // Happy arched wink on right eye
        val dr = row - centerRow
        val dc = col - centerCol
        if ((dr == -1 && dc == 0) || (dr == 0 && abs(dc) == 1)) LedPixelRole.DARK_INK else null
      }
      mood == RoamieMood.WINK_SUCCESS && !isRightEye -> {
        // Bright open sparkle left eye during wink
        val inSocket = row in (centerRow - 1)..(centerRow + 1) && col in (centerCol - 1)..(centerCol + 1)
        if (!inSocket) null else if (row == centerRow && col == centerCol) LedPixelRole.PUPIL_GLOW else LedPixelRole.DARK_INK
      }
      mood == RoamieMood.SURPRISED -> {
        val inSocket = row in (centerRow - 1)..(centerRow + 2) && col in (centerCol - 1)..(centerCol + 1)
        if (!inSocket) null else if (row == centerRow && col == centerCol) LedPixelRole.PUPIL_GLOW else LedPixelRole.DARK_INK
      }
      isSnoozing || isBlinking -> {
        if (row == centerRow + 1 && col in (centerCol - 1)..(centerCol + 1)) LedPixelRole.DARK_INK
        else null
      }
      isActing && !gazeActive -> {
        // Sparkle star eye
        val dr = row - centerRow
        val dc = col - centerCol
        if ((dr == 0 && abs(dc) <= 1) || (dc == 0 && abs(dr) <= 1)) {
          if (dr == 0 && dc == 0) LedPixelRole.PUPIL_GLOW else LedPixelRole.DARK_INK
        } else null
      }
      isListening -> {
        // Wide attentive O eye with bright tracked pupil
        val inSocket = row in (centerRow - 1)..(centerRow + 2) && col in (centerCol - 1)..(centerCol + 1)
        if (!inSocket) null
        else if (row == centerRow + eyeShiftRow.coerceIn(0, 1) && col == centerCol + eyeShiftCol) LedPixelRole.PUPIL_GLOW
        else LedPixelRole.DARK_INK
      }
      gazeActive || isThinking || mood == RoamieMood.CURIOUS_TILT || eyeShiftCol != 0 || eyeShiftRow != 0 -> {
        // Expressive tracked sclera + bright 1x1 pupil glint showing exact focus direction
        val inSocket = row in (centerRow - 1)..(centerRow + 1) && col in (centerCol - 1)..(centerCol + 1)
        if (!inSocket) null
        else {
          val pupilR = (centerRow + eyeShiftRow).coerceIn(centerRow - 1, centerRow + 1)
          val pupilC = (centerCol + eyeShiftCol).coerceIn(centerCol - 1, centerCol + 1)
          if (row == pupilR && col == pupilC) LedPixelRole.PUPIL_GLOW else LedPixelRole.DARK_INK
        }
      }
      else -> {
        // Crisp happy ^ eye arch
        val dr = row - centerRow
        val dc = col - centerCol
        if ((dr == -1 && dc == 0) || (dr == 0 && abs(dc) == 1)) LedPixelRole.DARK_INK else null
      }
    }
  }

  classifyEye(centerCol = 7, centerRow = 9, isRightEye = false)?.let { return it }
  classifyEye(centerCol = 16, centerRow = 9, isRightEye = true)?.let { return it }

  // Mouth centered at row 15..16, col 10..13
  val isMouth =
    when {
      isDizzy || mood == RoamieMood.OOPS_ERROR ->
        (row == 15 && col in 10..11) || (row == 16 && (col == 9 || col == 12)) || (row == 15 && col == 13)
      isSnoozing -> row == 15 && col in 11..12
      mood == RoamieMood.SURPRISED ->
        (row in 14..16 && col in 11..12)
      isListening -> (row in 14..16 && col in 11..12)
      isTalkingOpen ->
        if (talkAltFrame) {
          (row == 14 && col in 10..13) || (row == 15 && col in 9..14) || (row == 16 && col in 10..13)
        } else {
          (row == 14 && col in 10..13) || (row == 15 && (col == 10 || col == 13)) || (row == 16 && col in 11..12)
        }
      else -> (row == 14 && (col == 9 || col == 14)) || (row == 15 && col in 10..13)
    }
  if (isMouth) return LedPixelRole.DARK_INK

  // Subtle cute pixel cheek blush
  if (!isSnoozing && !isDizzy && mood != RoamieMood.OOPS_ERROR && row == 13 && (col in 4..5 || col in 18..19)) {
    return LedPixelRole.BLUSH_SPARK
  }

  return LedPixelRole.BODY
}

private fun sampleRoamieDiagonalGradient(t: Float): Color {
  return when {
    t < 0.25f -> lerp(RoamieGrad0, RoamieGrad1, t / 0.25f)
    t < 0.50f -> lerp(RoamieGrad1, RoamieGrad2, (t - 0.25f) / 0.25f)
    t < 0.75f -> lerp(RoamieGrad2, RoamieGrad3, (t - 0.50f) / 0.25f)
    else -> lerp(RoamieGrad3, RoamieGrad4, (t - 0.75f) / 0.25f)
  }
}

private fun DrawScope.drawJarvisLedSphere(
  phase: Float,
  amp: Float,
  scanSweep: Float,
  isSnoozing: Boolean,
  runtimeState: OverlayRuntimeState,
  toolAnimation: ToolUseAnimation,
  character: CompanionCharacter,
  glowIntensity: Float,
  gazeNormX: Float,
  gazeNormY: Float,
) {
  val r = size.minDimension * 0.40f
  val tint = if (isSnoozing) lerp(character.primaryColor, RoamieAmberTint, 0.65f) else character.primaryColor
  drawCircle(color = Color(0xFF03070C), radius = r * 1.09f, center = center)
  drawCircle(
    brush =
      Brush.radialGradient(
        colors = listOf(Color(0xFF152538), Color(0xFF0A0E14)),
        center = center,
        radius = r * 1.05f,
      ),
    radius = r * 1.04f,
    center = center,
  )
  drawCircle(
    color = tint.copy(alpha = 0.72f * glowIntensity),
    radius = r * 1.04f,
    center = center,
    style = Stroke(width = size.minDimension * 0.028f),
  )

  val speedMult = if (runtimeState == OverlayRuntimeState.THINKING) 1.75f else 1f
  val latRings = 7
  val lonDots = 16
  for (i in 1..latRings) {
    val phi = (i.toFloat() / (latRings + 1)) * PI.toFloat()
    val ringR = sin(phi) * r * (0.90f + amp * 0.14f)
    val yOff = -cos(phi) * r * 0.88f
    for (j in 0 until lonDots) {
      val theta = phase * speedMult + (j.toFloat() / lonDots) * (2f * PI.toFloat())
      val z = cos(theta)
      val xOff = sin(theta) * ringR
      if (z > -0.25f) {
        val depth = ((z + 0.25f) / 1.25f).coerceIn(0.15f, 1f)
        val dotRadius = size.minDimension * (0.012f + 0.014f * depth + amp * 0.009f)
        val dotColor = if (depth > 0.68f && !isSnoozing) Color(0xFFE0F2FE) else tint
        drawCircle(
          color = dotColor.copy(alpha = (0.35f + 0.65f * depth).coerceIn(0f, 1f)),
          radius = dotRadius,
          center = Offset(center.x + xOff, center.y + yOff),
        )
      }
    }
  }

  // Gaze-tracked central holographic optic core
  val irisOffset = Offset(gazeNormX * r * 0.28f, gazeNormY * r * 0.24f)
  val irisCenter = center + irisOffset
  drawCircle(
    color = tint.copy(alpha = (0.34f + amp * 0.45f).coerceIn(0f, 0.90f)),
    radius = r * (0.30f + amp * 0.15f),
    center = irisCenter,
  )
  drawCircle(
    color = Color(0xFFE0F2FE).copy(alpha = if (isSnoozing) 0.3f else 0.92f),
    radius = r * 0.11f,
    center = irisCenter,
  )

  if (toolAnimation == ToolUseAnimation.SCREEN_VISION) {
    val lineY = (center.y - r) + scanSweep * (r * 2f)
    drawLine(
      brush = Brush.horizontalGradient(listOf(Color.Transparent, Color(0xFFE0F2FE), Color.Transparent)),
      start = Offset(center.x - r * 0.9f, lineY),
      end = Offset(center.x + r * 0.9f, lineY),
      strokeWidth = size.minDimension * 0.032f,
    )
  }
}

/**
 * High-resolution 24x20 pixel art character renderer with crisp outlines,
 * highlights, shading, and live 2D eye-tracking pupils (gazeX/gazeY = -1..1).
 */
private fun buildHighResPixelSpriteBitmap(
  character: CompanionCharacter,
  blink: Boolean,
  gazeX: Int,
  gazeY: Int,
  isTalking: Boolean,
): ImageBitmap {
  val w = 24
  val h = 20

  val palette: Map<Char, Color> =
    when (character) {
      CompanionCharacter.GLAYOS ->
        mapOf(
          'O' to Color(0xFF04070B),
          'A' to Color(0xFF2DD4BF),
          'L' to Color(0xFF67E8F9),
          'B' to Color(0xFF475569),
          'D' to Color(0xFF1E293B),
          'V' to Color(0xFF090F17),
          'E' to Color(0xFF22C55E),
          'P' to Color(0xFFE0FFF9),
        )
      CompanionCharacter.ULTREN ->
        mapOf(
          'O' to Color(0xFF04070B),
          'A' to Color(0xFF38BDF8),
          'L' to Color(0xFFE2E8F0),
          'B' to Color(0xFFCBD5E1),
          'D' to Color(0xFF64748B),
          'V' to Color(0xFF0F172A),
          'E' to Color(0xFF2DD4BF),
          'P' to Color(0xFFFFFFFF),
        )
      CompanionCharacter.ANIME_GIRL ->
        mapOf(
          'O' to Color(0xFF1F1224),
          'H' to Color(0xFFF472B6),
          'L' to Color(0xFFFBCFE8),
          'S' to Color(0xFFFDE6D8),
          'B' to Color(0xFF2DD4BF),
          'W' to Color(0xFFFFFFFF),
          'E' to Color(0xFF1E293B),
          'P' to Color(0xFFEC4899),
          'C' to Color(0xFFFB7185),
        )
      CompanionCharacter.SARAH ->
        mapOf(
          'O' to Color(0xFF111827),
          'H' to Color(0xFF92400E),
          'L' to Color(0xFFD97706),
          'S' to Color(0xFFFCD9BD),
          'B' to Color(0xFF34D399),
          'W' to Color(0xFFFFFFFF),
          'E' to Color(0xFF0F172A),
          'P' to Color(0xFF10B981),
          'A' to Color(0xFF2DD4BF),
        )
      CompanionCharacter.ADRIAN ->
        mapOf(
          'O' to Color(0xFF0B1120),
          'H' to Color(0xFF1E293B),
          'L' to Color(0xFF475569),
          'S' to Color(0xFFF3C6A5),
          'B' to Color(0xFF3B82F6),
          'D' to Color(0xFF1D4ED8),
          'W' to Color(0xFFFFFFFF),
          'E' to Color(0xFF0F172A),
          'P' to Color(0xFF38BDF8),
          'A' to Color(0xFFFBBF24),
        )
      CompanionCharacter.RITA_X ->
        mapOf(
          'O' to Color(0xFF0B0A16),
          'H' to Color(0xFF7C3AED),
          'L' to Color(0xFFA78BFA),
          'S' to Color(0xFFFDE2CE),
          'G' to Color(0xFFFBBF24),
          'V' to Color(0xFF111827),
          'B' to Color(0xFF2DD4BF),
          'P' to Color(0xFFEC4899),
        )
      CompanionCharacter.ROAMIE_LED,
      CompanionCharacter.JARVIS,
      CompanionCharacter.SKYDIVE -> emptyMap()
    }

  val baseGrid: List<String> =
    when (character) {
      CompanionCharacter.GLAYOS ->
        listOf(
          "..........OOOO..........",
          ".........OAAAAO.........",
          ".....OOOOOOOOOOOOOO.....",
          "...OOBLLLLLLLLLLLLBOO...",
          "..OBBBBBBBBBBBBBBBBBBO..",
          ".OBDDVVVVVVVVVVVVVVDDDO.",
          ".OBDVVVVVVVVVVVVVVVVDBO.",
          ".OBDVVVVVVVVVVVVVVVVDBO.",
          ".OBDVVVVVVVVVVVVVVVVDBO.",
          ".OBDVVVVVVVVVVVVVVVVDBO.",
          ".OBDDVVVVVVVVVVVVVVDDDO.",
          "..ODDDDDAAAALAAAAADDDO..",
          "...OODDDDDDDDDDDDDDOO...",
          "....OBBBDAAAAAAADBBBO...",
          "...OBBBBDDDDDDDDDBBBBO..",
          "...OBBBBBBBBBBBBBBBBBO..",
          "....ODDDD......DDDDO....",
          "....ODDDD......DDDDO....",
          ".....OOOO......OOOO.....",
          "........................",
        )
      CompanionCharacter.ULTREN ->
        listOf(
          "........OOOOOOOO........",
          "......OOAAAAAAAOO.......",
          "....OOBLLLLLLLLBBOO.....",
          "...OBBBBBBBBBBBBBBBO....",
          "..OBBBDDDDDDDDDDBBBBO...",
          "..OBBOVVVVVVVVVVOBBBO...",
          "..OBOVVVVVVVVVVVVOBBO...",
          "..OBOVVVVVVVVVVVVOBBO...",
          "..OBOVVVVVVVVVVVVOBBO...",
          "..OBBOVVVVVVVVVVOBBBO...",
          "...ODDDDDDDDDDDDDDDO....",
          "....OBBBDAAALAAABBBO....",
          "...OBBBBBBBBBBBBBBBBO...",
          "...OBBDDDDDDDDDDDDBBO...",
          "....ODDDDDDDDDDDDDDO....",
          "....OBBBB......BBBBO....",
          "....ODDDD......DDDDO....",
          ".....OOOO......OOOO.....",
          "........................",
          "........................",
        )
      CompanionCharacter.ANIME_GIRL ->
        listOf(
          "......OOOOOOOOOOOO......",
          "....OOHHLLLLLLLLHHHO....",
          "...OHHHHHHHHHHHHHHHHO...",
          "..OHHHLLHHHHHHHHLLHHHO..",
          "..OHHHSSSSSSSSSSSSHHHO..",
          ".OHHHSSSSSSSSSSSSSSHHHO.",
          ".OHHHSSSSSSSSSSSSSSHHHO.",
          ".OHHHSSSSSSSSSSSSSSHHHO.",
          ".OHHHSSSSSSSSSSSSSSHHHO.",
          "..OHCSSSSSSSSSSSSSCHO...",
          "..OHHSSSSSSSSSSSSSSHO...",
          "...OOHSSSSSSSSSSSSHOO...",
          "....OOBBBBBBBBBBBOO.....",
          "...OBBBBBBBBBBBBBBBBO...",
          "...OBBBBBOOOOOOBBBBBO...",
          "....OOBBBOOOOOOBBBOO....",
          ".....OBBBO....OBBBO.....",
          ".....OOOOO....OOOOO.....",
          "........................",
          "........................",
        )
      CompanionCharacter.SARAH ->
        listOf(
          "......OOOOOOOOOOOO......",
          "....OOHHLLLLLLLLHHHO....",
          "...OHHHHHHHHHHHHHHHHO...",
          "..OHHHSSSSSSSSSSSSHHHO..",
          "..OHHSSSSSSSSSSSSSSHHHO.",
          "..OHHSSSSSSSSSSSSSSHHHO.",
          "..OHHSSSSSSSSSSSSSSHHHO.",
          "..OHHSSSSSSSSSSSSSSHHHO.",
          "..OHHSSSSSSSSSSSSSSHHHO.",
          "...OHSSSSSSSSSSSSSSHO...",
          "....OSSSSSSSSSSSSSSO....",
          ".....OOSSSSSSSSSSOO.....",
          "....OOBBBBAAAABBBBOO....",
          "...OBBBBBAAAAAABBBBBO...",
          "...OBBBBBBBBBBBBBBBBO...",
          "....OOBBBBOOOOBBBBOO....",
          ".....OBBBO....OBBBO.....",
          ".....OOOOO....OOOOO.....",
          "........................",
          "........................",
        )
      CompanionCharacter.ADRIAN ->
        listOf(
          "......OOOOOOOOOOOO......",
          "....OOHHLLLLLLLLHHHO....",
          "...OHHHHHHHHHHHHHHHHO...",
          "..OAHHSSSSSSSSSSSSHHAO..",
          "..OAHSSSSSSSSSSSSSSHAO..",
          "..OAHSSSSSSSSSSSSSSHAO..",
          "..OHHSSSSSSSSSSSSSSHHO..",
          "..OHHSSSSSSSSSSSSSSHHO..",
          "...OHSSSSSSSSSSSSSSHO...",
          "...OOHSSSSSSSSSSSSHOO...",
          "....OODDDDDDDDDDDDOO....",
          "...OOBBBBBBBBBBBBBBOO...",
          "..OBBBBBAAAAAAAAABBBBO..",
          "..OBBBBBDDDDDDDDDBBBBO..",
          "...OBBBBBBBBBBBBBBBBO...",
          "....ODDDD......DDDDO....",
          "....ODDDD......DDDDO....",
          ".....OOOO......OOOO.....",
          "........................",
          "........................",
        )
      CompanionCharacter.RITA_X ->
        listOf(
          "......OOOOOOOOOOOO......",
          "....OOHHLLLLLLLLHHHO....",
          "...OHHHHHHHHHHHHHHHHO...",
          "..OHHHSSSSSSSSSSSSHHHO..",
          ".OGGGGGVVVVSSVVVVGGGGGO.",
          ".OGGGVVVVVVSSVVVVVVGGGO.",
          ".OGGGVVVVVVSSVVVVVVGGGO.",
          "..OGGGGVVVVSSVVVVGGGGO..",
          "..OHHSSSSSSSSSSSSSSHHO..",
          "...OHSSSSSSSSSSSSSSHO...",
          "....OSSSSSSSSSSSSSSO....",
          ".....OOBBBBBBBBBBOO.....",
          "....OVVVVVBBBBVVVVVO....",
          "...OVVVVVVBBBBVVVVVVO...",
          "...OVVVVVVVVVVVVVVVVO...",
          "....OOVVVO....OVVVOO....",
          ".....OVVVO....OVVVO.....",
          ".....OOOOO....OOOOO.....",
          "........................",
          "........................",
        )
      CompanionCharacter.ROAMIE_LED,
      CompanionCharacter.JARVIS,
      CompanionCharacter.SKYDIVE -> emptyList()
    }

  val androidBitmap = android.graphics.Bitmap.createBitmap(w, h, android.graphics.Bitmap.Config.ARGB_8888)
  for (y in 0 until h) {
    val row = baseGrid.getOrNull(y).orEmpty()
    for (x in 0 until w) {
      val ch = row.getOrNull(x) ?: '.'
      val color = palette[ch]
      if (color != null) {
        androidBitmap.setPixel(x, y, color.toArgb())
      }
    }
  }

  // Paint dynamic gaze-tracked eyes & talking mouth onto the 24x20 pixel art!
  fun setPx(x: Int, y: Int, col: Color?) {
    if (col != null && x in 0 until w && y in 0 until h) {
      androidBitmap.setPixel(x, y, col.toArgb())
    }
  }

  val gx = gazeX.coerceIn(-1, 1)
  val gy = gazeY.coerceIn(-1, 1)

  when (character) {
    CompanionCharacter.GLAYOS,
    CompanionCharacter.ULTREN -> {
      val eyeColor = palette['E']
      val pupilColor = palette['P']
      val eyeY = if (blink) 8 else (7 + gy).coerceIn(6, 9)
      val lx = (8 + gx).coerceIn(6, 9)
      val rx = (15 + gx).coerceIn(13, 16)
      if (blink) {
        for (dx in -1..1) {
          setPx(lx + dx, 8, eyeColor)
          setPx(rx + dx, 8, eyeColor)
        }
      } else {
        // 3x2 bright LED optic bars with tracking gleam
        for (dx in -1..1) {
          setPx(lx + dx, eyeY, eyeColor)
          setPx(lx + dx, eyeY + 1, eyeColor)
          setPx(rx + dx, eyeY, eyeColor)
          setPx(rx + dx, eyeY + 1, eyeColor)
        }
        setPx(lx + gx.coerceIn(-1, 1), eyeY, pupilColor)
        setPx(rx + gx.coerceIn(-1, 1), eyeY, pupilColor)
      }
    }
    CompanionCharacter.ANIME_GIRL,
    CompanionCharacter.SARAH,
    CompanionCharacter.ADRIAN -> {
      val sclera = palette['W'] ?: Color.White
      val iris = palette['E'] ?: Color.Black
      val shine = palette['P'] ?: Color.Cyan
      val eyeCenterY = 6
      val leftCenterX = 8
      val rightCenterX = 15
      if (blink) {
        for (dx in -1..1) {
          setPx(leftCenterX + dx, 7, iris)
          setPx(rightCenterX + dx, 7, iris)
        }
      } else {
        // 3x3 expressive sclera + tracked 2x2 iris + specular highlight
        listOf(leftCenterX, rightCenterX).forEach { ecx ->
          for (dy in -1..1) {
            for (dx in -1..1) {
              setPx(ecx + dx, eyeCenterY + dy, sclera)
            }
          }
          val px = ecx + gx.coerceIn(-1, 1)
          val py = eyeCenterY + gy.coerceIn(-1, 1)
          setPx(px, py, iris)
          setPx(px, (py + 1).coerceAtMost(eyeCenterY + 1), iris)
          setPx(px.coerceAtLeast(ecx - 1), (py - 1).coerceAtLeast(eyeCenterY - 1), shine)
        }
      }
      // Smile / speaking mouth
      val mouthY = 9
      if (isTalking) {
        setPx(11, mouthY, iris)
        setPx(12, mouthY, iris)
        setPx(11, mouthY + 1, Color(0xFFEF4444))
        setPx(12, mouthY + 1, Color(0xFFEF4444))
      } else {
        setPx(11, mouthY, iris)
        setPx(12, mouthY, iris)
      }
    }
    CompanionCharacter.RITA_X -> {
      val visorGlow = palette['P']
      val visorCore = Color.White
      val mouthDark = palette['V']
      val gxShift = gx.coerceIn(-1, 1)
      if (blink) {
        for (x in 6..9) setPx(x, 6, visorGlow)
        for (x in 14..17) setPx(x, 6, visorGlow)
      } else {
        setPx(7 + gxShift, 5 + gy.coerceAtLeast(0), visorGlow)
        setPx(8 + gxShift, 5 + gy.coerceAtLeast(0), visorCore)
        setPx(15 + gxShift, 5 + gy.coerceAtLeast(0), visorGlow)
        setPx(16 + gxShift, 5 + gy.coerceAtLeast(0), visorCore)
      }
      setPx(11, 9, mouthDark)
      setPx(12, 9, mouthDark)
      if (isTalking) {
        setPx(11, 10, Color(0xFFEC4899))
        setPx(12, 10, Color(0xFFEC4899))
      }
    }
    CompanionCharacter.ROAMIE_LED,
    CompanionCharacter.JARVIS,
    CompanionCharacter.SKYDIVE -> Unit
  }

  return androidBitmap.asImageBitmap()
}

/**
 * Draws the OpenAI ChatGPT Skydive fluffy 8-lobe scalloped cloud badge with layered soft white
 * frosting, luminous azure-blue & deep indigo-violet internal mist, and the exact rounded
 * triangular arrow pointer inside (1:1 twin of the Skydive screen cursor).
 * Motion stays serene and refined: static cloud contour, gentle inner color breathing,
 * and subtle pointer gaze tracking — zero wobbling ripples or spinning lobes.
 */
private fun DrawScope.drawSkydiveCloudBuddy(
  phase: Float,
  pulse: Float,
  amp: Float,
  scanSweep: Float,
  isSnoozing: Boolean,
  isDizzy: Boolean,
  runtimeState: OverlayRuntimeState,
  toolAnimation: ToolUseAnimation,
  mood: RoamieMood,
  glowIntensity: Float,
  gazeNormX: Float,
  gazeNormY: Float,
) {
  val minDim = size.minDimension
  val baseR = minDim * 0.39f
  val calmBreath = skydiveCalmBreath(phase)
  val isActiveVoice =
    runtimeState == OverlayRuntimeState.LISTENING ||
      runtimeState == OverlayRuntimeState.THINKING ||
      runtimeState == OverlayRuntimeState.ACTING ||
      amp > 0.16f

  // Static symmetrical 8-lobe plump cloud silhouette (matches ChatGPT Skydive reference exactly)
  val cloudPath =
    buildSkydiveCloudPath(
      center = center,
      baseRadius = baseR,
      lobes = 8,
      lobeDepth = 0.155f,
      rotationRad = -0.22f,
    )

  // 1. Soft atmospheric cloud-shaped outer halo (never a hard circular ring!)
  val haloTint =
    when {
      mood == RoamieMood.OOPS_ERROR -> RoamieErrorCoral
      isSnoozing -> Color(0xFF4F46E5)
      else -> Color(0xFF60A5FA)
    }
  val activeBloom = if (isActiveVoice) 0.14f + amp * 0.22f else 0.05f * calmBreath
  drawPath(
    path = cloudPath,
    color = haloTint.copy(alpha = (0.14f + activeBloom * 0.45f) * glowIntensity),
    style = Stroke(width = minDim * 0.11f, cap = StrokeCap.Round),
  )
  drawPath(
    path = cloudPath,
    color = Color(0xFF6366F1).copy(alpha = (0.22f + activeBloom * 0.50f) * glowIntensity),
    style = Stroke(width = minDim * 0.055f, cap = StrokeCap.Round),
  )

  // 2. Plump frosted pure-white base cloud body
  drawPath(
    path = cloudPath,
    brush =
      Brush.radialGradient(
        colors =
          listOf(
            Color(0xFFFFFFFF),
            Color(0xFFF3F9FF),
            Color(0xFFDCEEFF),
            Color(0xFFB5D8FF),
          ),
        center = Offset(center.x - baseR * 0.18f, center.y - baseR * 0.24f),
        radius = baseR * 1.45f,
      ),
  )

  // 3. Soft inner cloud mist layer (inset slightly so outer white puffy border stays crisp!)
  val innerCloud =
    buildSkydiveCloudPath(
      center = center,
      baseRadius = baseR * 0.87f,
      lobes = 8,
      lobeDepth = 0.135f,
      rotationRad = -0.22f,
    )
  val driftX = sin((phase * 0.45f).toDouble()).toFloat() * baseR * 0.09f
  val driftY = cos((phase * 0.35f).toDouble()).toFloat() * baseR * 0.07f

  // Upper-left bright icy-white cloud puff
  drawPath(
    path = innerCloud,
    brush =
      Brush.radialGradient(
        colors =
          listOf(
            Color(0xFFFFFFFF),
            Color(0xFFE0F2FE).copy(alpha = 0.92f),
            Color(0xFF93C5FD).copy(alpha = 0.72f),
            Color(0xFF60A5FA).copy(alpha = 0.35f),
          ),
        center = Offset(center.x - baseR * 0.24f - driftX * 0.4f, center.y - baseR * 0.22f),
        radius = baseR * 1.18f,
      ),
  )

  // Vibrant electric sky-blue right mist (matches right side of original Skydive icon)
  drawPath(
    path = innerCloud,
    brush =
      Brush.radialGradient(
        colors =
          listOf(
            Color(0xFF38BDF8).copy(alpha = if (isSnoozing) 0.48f else 0.90f),
            Color(0xFF3B82F6).copy(alpha = if (isSnoozing) 0.32f else 0.62f),
            Color.Transparent,
          ),
        center = Offset(center.x + baseR * 0.28f + driftX * 0.6f, center.y + baseR * 0.04f + driftY * 0.4f),
        radius = baseR * 0.92f,
      ),
  )

  // Deep royal indigo-violet glow pooled beneath the pointer (signature Skydive lower aura)
  drawPath(
    path = innerCloud,
    brush =
      Brush.radialGradient(
        colors =
          listOf(
            Color(0xFF5B4FF0).copy(alpha = if (isSnoozing) 0.38f else 0.85f),
            Color(0xFF3B5BFD).copy(alpha = 0.48f),
            Color.Transparent,
          ),
        center = Offset(center.x - baseR * 0.02f - driftX * 0.3f, center.y + baseR * 0.36f + driftY * 0.5f),
        radius = baseR * 0.82f,
      ),
  )

  // 4. Crisp luminous white cotton-rim edge highlight wrapping the outer scalloped lobes
  drawPath(
    path = cloudPath,
    brush =
      Brush.linearGradient(
        colors =
          listOf(
            Color.White.copy(alpha = 0.98f),
            Color(0xFFE0F2FE).copy(alpha = 0.94f),
            Color(0xFFC7D2FE).copy(alpha = 0.90f),
            Color.White.copy(alpha = 0.95f),
          ),
        start = Offset(center.x - baseR, center.y - baseR),
        end = Offset(center.x + baseR, center.y + baseR),
      ),
    style = Stroke(width = minDim * 0.036f, cap = StrokeCap.Round),
  )

  // 5. Center chunky rounded triangular arrow pointer (exact 1:1 twin of Skydive screen cursor)
  if (!isDizzy) {
    val gazeShiftX = gazeNormX.coerceIn(-1f, 1f) * baseR * 0.075f
    val gazeShiftY = gazeNormY.coerceIn(-1f, 1f) * baseR * 0.075f
    val pointerTilt =
      when {
        runtimeState == OverlayRuntimeState.THINKING -> sin((phase * 0.85f).toDouble()).toFloat() * 0.07f
        else -> gazeNormX.coerceIn(-1f, 1f) * 0.06f
      }
    val pointerScale = 1f + (if (isActiveVoice) (0.04f + amp * 0.05f) else 0.015f * calmBreath)
    val pointerSize = baseR * 0.86f * pointerScale
    val pCenter = Offset(center.x + gazeShiftX, center.y + gazeShiftY + baseR * 0.02f)
    val pointerPath =
      buildSkydiveRoundedTrianglePath(
        tip = pCenter,
        sizePx = pointerSize,
        tiltRad = pointerTilt,
        anchorAtCenter = true,
      )

    // Soft diffused indigo-blue halo tucked snugly around the pointer
    drawPath(
      path = pointerPath,
      color = Color(0xFF4338CA).copy(alpha = 0.34f),
      style = Stroke(width = minDim * 0.036f, cap = StrokeCap.Round),
    )

    // Deep glossy midnight-navy -> cobalt-indigo gradient fill
    drawPath(
      path = pointerPath,
      brush =
        Brush.linearGradient(
          colors =
            listOf(
              Color(0xFF0A1024),
              Color(0xFF152256),
              Color(0xFF283A9E),
            ),
          start = Offset(pCenter.x - pointerSize * 0.35f, pCenter.y - pointerSize * 0.42f),
          end = Offset(pCenter.x + pointerSize * 0.40f, pCenter.y + pointerSize * 0.46f),
        ),
    )

    // Subtle crisp icy sheen along upper-left edge
    drawPath(
      path = pointerPath,
      brush =
        Brush.linearGradient(
          colors = listOf(Color(0xFFBAE6FD).copy(alpha = 0.42f), Color.Transparent),
          start = Offset(pCenter.x - pointerSize * 0.42f, pCenter.y - pointerSize * 0.42f),
          end = Offset(pCenter.x + pointerSize * 0.16f, pCenter.y + pointerSize * 0.18f),
        ),
      style = Stroke(width = minDim * 0.013f, cap = StrokeCap.Round),
    )
  }

  // Optional delicate screen-scan line when inspecting screen
  if (toolAnimation == ToolUseAnimation.SCREEN_VISION) {
    val beamY = (center.y - baseR * 0.7f) + scanSweep * (baseR * 1.4f)
    drawLine(
      brush = Brush.horizontalGradient(listOf(Color.Transparent, Color(0xFFBAE6FD), Color.Transparent)),
      start = Offset(center.x - baseR * 0.65f, beamY),
      end = Offset(center.x + baseR * 0.65f, beamY),
      strokeWidth = minDim * 0.022f,
      cap = StrokeCap.Round,
    )
  }
}
