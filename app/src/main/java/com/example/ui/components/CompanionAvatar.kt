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
import androidx.compose.runtime.remember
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
import com.example.data.model.ToolUseAnimation
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlinx.coroutines.launch

private val RoamieGrad0 = Color(0xFFE0FFF9)
private val RoamieGrad1 = Color(0xFF67E8F9)
private val RoamieGrad2 = Color(0xFF2DD4BF)
private val RoamieGrad3 = Color(0xFF10B981)
private val RoamieGrad4 = Color(0xFF065F46)
private val RoamieAmberTint = Color(0xFFF59E0B)

@Composable
fun CompanionAvatar(
  character: CompanionCharacter,
  size: Dp = 68.dp,
  audioAmplitude: Float = 0f,
  runtimeState: OverlayRuntimeState = OverlayRuntimeState.ACTIVE,
  toolAnimation: ToolUseAnimation = ToolUseAnimation.NONE,
  isSnoozeTargeted: Boolean = false,
  isDizzy: Boolean = false,
  showDropShadow: Boolean = true,
  ledGlowIntensity: Float = 0.72f,
  holdProgress: Float = 0f,
  wakeBurstTimestamp: Long = 0L,
  tapHopTimestamp: Long = 0L,
  gyroTiltX: Float = 0f,
  gyroTiltY: Float = 0f,
  modifier: Modifier = Modifier,
) {
  val transition = rememberInfiniteTransition(label = "companion_anim")

  // Continuous 0..2pi orbit/levitation clock (2.6s cycle)
  val phase by
    transition.animateFloat(
      initialValue = 0f,
      targetValue = (2f * PI).toFloat(),
      animationSpec = infiniteRepeatable(tween(2600, easing = LinearEasing), RepeatMode.Restart),
      label = "phase",
    )

  // Fast 0.8s outward ripple clock (matches desktop 0.8s concentric decay)
  val rippleProgress by
    transition.animateFloat(
      initialValue = 0f,
      targetValue = 1f,
      animationSpec = infiniteRepeatable(tween(800, easing = LinearEasing), RepeatMode.Restart),
      label = "ripple_08s",
    )

  // Gentle breathing pulse (1.2s reverse)
  val pulse by
    transition.animateFloat(
      initialValue = 0f,
      targetValue = 1f,
      animationSpec = infiniteRepeatable(tween(1200, easing = FastOutSlowInEasing), RepeatMode.Reverse),
      label = "pulse",
    )

  // Natural 3.5s blink cadence
  val blinkTick by
    transition.animateFloat(
      initialValue = 0f,
      targetValue = 3.5f,
      animationSpec = infiniteRepeatable(tween(3500, easing = LinearEasing), RepeatMode.Restart),
      label = "blink",
    )
  val isBlinking = blinkTick > 3.29f

  // Screen-vision vertical scan sweep (top -> bottom -> top)
  val scanSweep by
    transition.animateFloat(
      initialValue = 0f,
      targetValue = 1f,
      animationSpec = infiniteRepeatable(tween(1350, easing = LinearEasing), RepeatMode.Reverse),
      label = "scan_sweep",
    )

  // Floating Zzz snooze progress
  val snoozeFloat by
    transition.animateFloat(
      initialValue = 0f,
      targetValue = 1f,
      animationSpec = infiniteRepeatable(tween(2200, easing = LinearEasing), RepeatMode.Restart),
      label = "snooze_zzz",
    )

  // One-shot Tap Hop + Squash-and-Stretch spring (triggered on 1x/2x Tap)
  val tapScaleX = remember { Animatable(1f) }
  val tapScaleY = remember { Animatable(1f) }
  val tapHopY = remember { Animatable(0f) }

  LaunchedEffect(tapHopTimestamp) {
    if (tapHopTimestamp > 0L) {
      launch {
        tapScaleX.animateTo(1.16f, tween(70))
        tapScaleX.animateTo(0.92f, tween(110))
        tapScaleX.animateTo(1f, spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessMedium))
      }
      launch {
        tapScaleY.animateTo(0.84f, tween(70))
        tapScaleY.animateTo(1.12f, tween(110))
        tapScaleY.animateTo(1f, spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessMedium))
      }
      launch {
        tapHopY.animateTo(-16f, tween(120, easing = FastOutSlowInEasing))
        tapHopY.animateTo(0f, spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessMedium))
      }
    }
  }

  // One-shot Shake/Gyro Wake Pop-Up Burst (elastic scale 0.14 -> 1.24 -> 1.0 + double hop)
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
        wakePopScale.animateTo(1.24f, tween(175, easing = FastOutSlowInEasing))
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

  val isSnoozing = isSnoozeTargeted || runtimeState == OverlayRuntimeState.SNOOZED
  val holdAnticipationScale by
    animateFloatAsState(
      targetValue = if (holdProgress > 0f) (1f - 0.08f * holdProgress) else 1f,
      animationSpec = tween(80),
      label = "hold_anticipation",
    )

  // Living desktop levitation + micro-tilt + acting bounce
  val floatBobPx =
    when {
      isSnoozing -> sin(phase.toDouble()).toFloat() * 1.6f
      runtimeState == OverlayRuntimeState.ACTING -> -abs(sin(phase * 2.0)).toFloat() * 10f
      runtimeState == OverlayRuntimeState.THINKING -> sin(phase * 1.6).toFloat() * 4.5f
      else -> sin(phase.toDouble()).toFloat() * 5.2f
    }
  val tiltDeg =
    when {
      isSnoozing -> -5f
      runtimeState == OverlayRuntimeState.THINKING -> sin(phase.toDouble()).toFloat() * 4.5f
      runtimeState == OverlayRuntimeState.LISTENING -> sin(phase * 1.5).toFloat() * 2.5f
      else -> sin((phase * 0.5f).toDouble()).toFloat() * 2.2f
    }

  val spriteNormal =
    remember(character) {
      if (character != CompanionCharacter.ROAMIE_LED && character != CompanionCharacter.JARVIS) {
        buildPixelSpriteBitmap(character, blink = false)
      } else null
    }
  val spriteBlink =
    remember(character) {
      if (character != CompanionCharacter.ROAMIE_LED && character != CompanionCharacter.JARVIS) {
        buildPixelSpriteBitmap(character, blink = true)
      } else null
    }

  val gyroOffsetX = if (isSnoozing || isDizzy) 0f else gyroTiltX * 7f
  val gyroOffsetY = if (isSnoozing || isDizzy) 0f else gyroTiltY * 5f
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
            scaleX = tapScaleX.value * holdAnticipationScale * wakePopScale.value
            scaleY = tapScaleY.value * holdAnticipationScale * wakePopScale.value
            rotationZ =
              if (isDizzy) sin((phase * 3f).toDouble()).toFloat() * 14f
              else tiltDeg + (if (isSnoozing) 0f else gyroTiltX * 5.5f)
          }
    ) {
    val activeAmp =
      when {
        audioAmplitude > 0.02f -> audioAmplitude
        runtimeState == OverlayRuntimeState.LISTENING -> 0.36f + 0.34f * pulse
        runtimeState == OverlayRuntimeState.THINKING || runtimeState == OverlayRuntimeState.ACTING ->
          0.26f + 0.24f * pulse
        else -> 0.05f * pulse
      }

    val glowBoost = ledGlowIntensity.coerceIn(0.15f, 1f)
    val outerRadius = this.size.minDimension / 2f
    val glowAlpha = ((0.26f + activeAmp * 0.45f) * glowBoost).coerceIn(0.12f, 0.88f)
    val effectiveTool =
      when {
        toolAnimation != ToolUseAnimation.NONE -> toolAnimation
        runtimeState == OverlayRuntimeState.ACTING -> ToolUseAnimation.HANDS_CONTROL
        else -> ToolUseAnimation.NONE
      }

    // 1. Subtle radial ambient aura (amber-mint blend during Snooze target)
    val primaryGlow =
      if (isSnoozing) lerp(character.primaryColor, RoamieAmberTint, 0.72f)
      else character.primaryColor
    drawCircle(
      brush =
        Brush.radialGradient(
          colors =
            listOf(
              primaryGlow.copy(alpha = glowAlpha * 0.70f),
              if (character == CompanionCharacter.ROAMIE_LED) {
                Color(0xFF041311).copy(alpha = 0.85f * glowBoost)
              } else character.secondaryColor.copy(alpha = glowAlpha * 0.28f),
              Color.Transparent,
            ),
          center = center,
          radius = outerRadius,
        ),
      radius = outerRadius,
      center = center,
    )

    // 2. 0.8s Concentric outward-expanding ripples when Listening (1x Tap Talk) or Speaking
    if (runtimeState == OverlayRuntimeState.LISTENING || activeAmp > 0.14f) {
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

    // 3. Tool-specific outer HUD animations (Web/MCP counter-orbit, Screen Vision corners, Hands shockwave)
    when (effectiveTool) {
      ToolUseAnimation.SCREEN_VISION -> {
        drawViewfinderBrackets(outerRadius * 0.88f, RoamieGrad1.copy(alpha = 0.85f * glowBoost))
      }
      ToolUseAnimation.WEB_MCP -> {
        val orbitR = outerRadius * 0.90f
        drawCircle(
          color = RoamieGrad1.copy(alpha = 0.30f * glowBoost),
          radius = orbitR,
          center = center,
          style = Stroke(width = outerRadius * 0.028f),
        )
        for (sat in 0..1) {
          val a = phase * (if (sat == 0) 2.0f else -1.5f) + sat * PI.toFloat()
          val sx = center.x + cos(a) * orbitR
          val sy = center.y + sin(a) * orbitR
          drawCircle(
            color = if (sat == 0) RoamieGrad0 else RoamieGrad2,
            radius = outerRadius * 0.07f,
            center = Offset(sx, sy),
          )
        }
      }
      ToolUseAnimation.HANDS_CONTROL -> {
        val actR = outerRadius * (0.72f + rippleProgress * 0.28f)
        drawCircle(
          color = RoamieGrad0.copy(alpha = (1f - rippleProgress) * 0.65f),
          radius = actR,
          center = center,
          style = Stroke(width = outerRadius * 0.04f),
        )
      }
      ToolUseAnimation.NONE -> Unit
    }

    // 4. Thinking subtle spinning arc around mascot
    if (runtimeState == OverlayRuntimeState.THINKING && effectiveTool == ToolUseAnimation.NONE) {
      val thinkR = outerRadius * 0.88f
      val deg = (phase / (2f * PI.toFloat())) * 360f
      drawArc(
        color = RoamieGrad1.copy(alpha = 0.82f),
        startAngle = deg,
        sweepAngle = 110f,
        useCenter = false,
        topLeft = Offset(center.x - thinkR, center.y - thinkR),
        size = Size(thinkR * 2f, thinkR * 2f),
        style = Stroke(width = outerRadius * 0.055f, cap = StrokeCap.Round),
      )
      drawArc(
        color = RoamieGrad2.copy(alpha = 0.52f),
        startAngle = deg + 180f,
        sweepAngle = 70f,
        useCenter = false,
        topLeft = Offset(center.x - thinkR, center.y - thinkR),
        size = Size(thinkR * 2f, thinkR * 2f),
        style = Stroke(width = outerRadius * 0.045f, cap = StrokeCap.Round),
      )
    }

    // 5. Core Mascot Renderer
    when (character) {
      CompanionCharacter.ROAMIE_LED ->
        drawRoamieLedMatrix(
          phase = phase,
          pulse = pulse,
          rippleProgress = rippleProgress,
          scanSweep = scanSweep,
          amp = activeAmp,
          isBlinking = isBlinking,
          isSnoozing = isSnoozing,
          isDizzy = isDizzy,
          isWakeActive = wakeBurstProgress.value < 0.85f,
          runtimeState = runtimeState,
          toolAnimation = effectiveTool,
          glowIntensity = glowBoost,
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
        )
      else -> {
        val r = this.size.minDimension * 0.39f
        drawCircle(color = Color(0xFF0B0F13), radius = r, center = center)
        drawCircle(
          color = primaryGlow.copy(alpha = 0.78f * glowBoost),
          radius = r,
          center = center,
          style = Stroke(width = this.size.minDimension * 0.028f),
        )
        val bmp = if (isBlinking || isSnoozing) spriteBlink else spriteNormal
        if (bmp != null) {
          val spriteSide = (this.size.minDimension * 0.64f).roundToInt().coerceAtLeast(16)
          val topLeftX = ((this.size.width - spriteSide) / 2f).roundToInt()
          val bounceY =
            when {
              isSnoozing -> 2f
              audioAmplitude > 0.1f -> -audioAmplitude * 4f
              !isBlinking -> (pulse - 0.5f) * 2.5f
              else -> 0f
            }
          val topLeftY = ((this.size.height - spriteSide) / 2f + bounceY).roundToInt()
          drawImage(
            image = bmp,
            dstOffset = IntOffset(topLeftX, topLeftY),
            dstSize = IntSize(spriteSide, spriteSide),
            filterQuality = FilterQuality.None,
          )
        }
        // Cyan scan beam across pixel sprite during Screen Vision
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
    if (isDizzy && character != CompanionCharacter.ROAMIE_LED) {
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

    // 7. 2x Shake Wake Energy Burst (radiating mint stars & sparkles)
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
        // Small trailing diamond/dot
        val dotR = outerRadius * (0.76f + t * 0.25f)
        drawCircle(
          color = RoamieGrad1.copy(alpha = burstAlpha * 0.9f),
          radius = outerRadius * 0.042f * (1f - t * 0.5f),
          center = Offset(center.x + cos(angle + 0.2f) * dotR, center.y + sin(angle + 0.2f) * dotR),
        )
      }
    }

    // 8. 3000ms Static Hold 360-degree mint progress ring + glowing leading spark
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
      // Glowing spark at arc head
      val tipRad = ((-90f + 360f * clamped) * (PI / 180.0)).toFloat()
      val tipCenter = Offset(center.x + cos(tipRad) * ringRadius, center.y + sin(tipRad) * ringRadius)
      drawCircle(color = RoamieGrad0, radius = strokeW * 0.72f, center = tipCenter)
    }
    }

    if (showDropShadow) {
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
              colors = listOf(Color.Black.copy(alpha = 0.42f * liftFactor), Color.Transparent),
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
  val corners =
    listOf(
      Pair(-1f, -1f),
      Pair(1f, -1f),
      Pair(-1f, 1f),
      Pair(1f, 1f),
    )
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

/**
 * Exact 18x18 circularly-masked 2D LED-dot / pixel-matrix Roamie mascot
 * with diagonal #E0FFF9 -> #67E8F9 -> #2DD4BF -> #10B981 -> #065F46 gradient,
 * state-driven expressions (^ ^ idle, - - blink/snooze, o o listening, voice-reactive mouth,
 * thinking wave eyes, ★ ★ acting, and laser scan beam for Screen Vision).
 */
private fun DrawScope.drawRoamieLedMatrix(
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
  glowIntensity: Float,
) {
  val sphereDiameter = size.minDimension * 0.80f
  val sphereRadius = sphereDiameter / 2f
  val left = center.x - sphereRadius
  val top = center.y - sphereRadius

  drawCircle(
    brush =
      Brush.radialGradient(
        colors = listOf(Color(0xFF0A2420), Color(0xFF041311)),
        center = center,
        radius = sphereRadius,
      ),
    radius = sphereRadius,
    center = center,
  )
  drawCircle(
    color =
      (if (isSnoozing) RoamieAmberTint else RoamieGrad2).copy(alpha = 0.45f * glowIntensity),
    radius = sphereRadius,
    center = center,
    style = Stroke(width = size.minDimension * 0.024f),
  )

  val gridSize = 18
  val gap = 1.dp.toPx().coerceAtMost(sphereDiameter / (gridSize * 3.2f))
  val cellPitch = sphereDiameter / gridSize
  val pixelSize = (cellPitch - gap).coerceAtLeast(1.2f)
  val maskRadiusCells = (gridSize / 2f) - 0.35f
  val centerCell = (gridSize - 1) / 2f

  val scanRow = scanSweep * (gridSize - 1)
  val rippleDist = rippleProgress * (gridSize * 0.65f)
  val orbitAngle = phase * 1.5f
  val eyeShift = if (runtimeState == OverlayRuntimeState.THINKING) sin(phase.toDouble()).roundToInt() else 0
  val isTalkingMouthOpen = amp > 0.16f && !isSnoozing && runtimeState != OverlayRuntimeState.LISTENING

  for (row in 0 until gridSize) {
    for (col in 0 until gridSize) {
      val dx = col - centerCell
      val dy = row - centerCell
      val distCells = hypot(dx.toDouble(), dy.toDouble()).toFloat()
      if (distCells > maskRadiusCells) continue

      val isFeaturePixel =
        isRoamieFaceFeaturePixel(
          row = row,
          col = col,
          isBlinking = isBlinking,
          isSnoozing = isSnoozing,
          isDizzy = isDizzy,
          isListening = runtimeState == OverlayRuntimeState.LISTENING,
          isThinking = runtimeState == OverlayRuntimeState.THINKING,
          isActing = runtimeState == OverlayRuntimeState.ACTING || isWakeActive,
          isTalkingOpen = isTalkingMouthOpen,
          eyeShiftX = eyeShift,
        )

      val tDiag = ((row + col) / ((gridSize - 1) * 2f)).coerceIn(0f, 1f)
      val baseColor =
        if (isSnoozing) lerp(sampleRoamieDiagonalGradient(tDiag), RoamieAmberTint, 0.38f)
        else sampleRoamieDiagonalGradient(tDiag)

      var brightness = (0.78f + 0.16f * pulse) * (0.65f + 0.35f * glowIntensity)

      // Center-outward ripple through LED matrix on Listen/Speak
      if (runtimeState == OverlayRuntimeState.LISTENING || amp > 0.14f) {
        val wave = 1f - (abs(distCells - rippleDist) / 2.6f).coerceIn(0f, 1f)
        brightness += wave * (0.28f + amp * 0.48f)
      }

      var tintColor = baseColor
      when (toolAnimation) {
        ToolUseAnimation.SCREEN_VISION -> {
          val scanGlow = 1f - (abs(row - scanRow) / 1.5f).coerceIn(0f, 1f)
          if (scanGlow > 0.12f) {
            tintColor = lerp(baseColor, RoamieGrad0, scanGlow * 0.95f)
            brightness += scanGlow * 0.55f
          }
        }
        ToolUseAnimation.WEB_MCP -> {
          val cellAngle = atan2(dy.toDouble(), dx.toDouble()).toFloat()
          val angleDiff = abs(((cellAngle - orbitAngle + PI * 3) % (2 * PI)) - PI).toFloat()
          if (distCells in (maskRadiusCells - 2.3f)..maskRadiusCells && angleDiff < 0.72f) {
            tintColor = RoamieGrad0
            brightness = 1.25f
          }
        }
        ToolUseAnimation.HANDS_CONTROL -> {
          val radialPulse = 1f - (abs(distCells - (pulse * maskRadiusCells)) / 2.2f).coerceIn(0f, 1f)
          brightness += radialPulse * 0.45f
        }
        ToolUseAnimation.NONE -> {
          if (runtimeState == OverlayRuntimeState.THINKING) {
            val thinkWave = 1f - (abs(((row + col) / 2f) - (scanSweep * (gridSize - 1))) / 2.2f).coerceIn(0f, 1f)
            tintColor = lerp(baseColor, RoamieGrad0, thinkWave * 0.45f)
            brightness += thinkWave * 0.25f
          }
        }
      }

      val finalColor =
        if (isFeaturePixel) {
          Color(0xFF041311).copy(alpha = 0.94f)
        } else {
          tintColor.copy(alpha = brightness.coerceIn(0.28f, 1.0f))
        }

      val px = left + col * cellPitch + gap * 0.5f
      val py = top + row * cellPitch + gap * 0.5f
      drawRoundRect(
        color = finalColor,
        topLeft = Offset(px, py),
        size = Size(pixelSize, pixelSize),
        cornerRadius = CornerRadius(pixelSize * 0.22f, pixelSize * 0.22f),
      )
    }
  }

  // Crisp glowing cyan scan bar line overlaid on top of the LED sphere during Screen Vision
  if (toolAnimation == ToolUseAnimation.SCREEN_VISION) {
    val lineY = top + scanSweep * sphereDiameter
    val dyFromCenter = abs(lineY - center.y)
    if (dyFromCenter < sphereRadius) {
      val halfChord = kotlin.math.sqrt((sphereRadius * sphereRadius - dyFromCenter * dyFromCenter).coerceAtLeast(0f))
      drawLine(
        brush = Brush.horizontalGradient(listOf(Color.Transparent, RoamieGrad0, Color.Transparent)),
        start = Offset(center.x - halfChord, lineY),
        end = Offset(center.x + halfChord, lineY),
        strokeWidth = size.minDimension * 0.035f,
      )
    }
  }
}

private fun isRoamieFaceFeaturePixel(
  row: Int,
  col: Int,
  isBlinking: Boolean,
  isSnoozing: Boolean,
  isDizzy: Boolean,
  isListening: Boolean,
  isThinking: Boolean,
  isActing: Boolean,
  isTalkingOpen: Boolean,
  eyeShiftX: Int,
): Boolean {
  val leftEyeColCenter = (5 + eyeShiftX).coerceIn(4, 6)
  val rightEyeColCenter = (12 + eyeShiftX).coerceIn(11, 13)

  val isLeftEye =
    when {
      isDizzy ->
        (row == 5 && (col == 4 || col == 6)) ||
          (row == 6 && col == 5) ||
          (row == 7 && (col == 4 || col == 6))
      isSnoozing || isBlinking -> row == 7 && col in 4..6
      isListening -> (row in 6..7 && col in 4..5) // Wide alert o eye
      isThinking -> (row == 6 && col == leftEyeColCenter) || (row == 7 && col in (leftEyeColCenter - 1)..leftEyeColCenter)
      isActing -> (row == 5 && col == 5) || (row == 6 && col in 4..6) || (row == 7 && col == 5) // Sparkle eye
      else -> (row == 6 && col == 5) || (row == 7 && (col == 4 || col == 6)) // Happy ^
    }

  val isRightEye =
    when {
      isDizzy ->
        (row == 5 && (col == 11 || col == 13)) ||
          (row == 6 && col == 12) ||
          (row == 7 && (col == 11 || col == 13))
      isSnoozing || isBlinking -> row == 7 && col in 11..13
      isListening -> (row in 6..7 && col in 12..13) // Wide alert o eye
      isThinking -> (row == 6 && col == rightEyeColCenter) || (row == 7 && col in (rightEyeColCenter - 1)..rightEyeColCenter)
      isActing -> (row == 5 && col == 12) || (row == 6 && col in 11..13) || (row == 7 && col == 12) // Sparkle eye
      else -> (row == 6 && col == 12) || (row == 7 && (col == 11 || col == 13)) // Happy ^
    }

  val isSmile =
    when {
      isDizzy ->
        (row == 10 && col in 8..9) ||
          (row == 11 && (col == 7 || col == 10)) ||
          (row == 12 && col in 8..9)
      isSnoozing -> row == 11 && col in 8..9
      isListening -> (row == 11 && col in 8..9) // Small attentive 'o' mouth
      isTalkingOpen ->
        (row == 10 && col in 7..10) || (row == 11 && (col == 7 || col == 10)) || (row == 12 && col in 8..9) // Animated speaking mouth
      else -> (row == 10 && (col == 7 || col == 10)) || (row == 11 && col in 8..9)
    }

  return isLeftEye || isRightEye || isSmile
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
) {
  val r = size.minDimension * 0.38f
  val tint = if (isSnoozing) lerp(character.primaryColor, RoamieAmberTint, 0.65f) else character.primaryColor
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
    color = tint.copy(alpha = 0.65f * glowIntensity),
    radius = r * 1.04f,
    center = center,
    style = Stroke(width = size.minDimension * 0.025f),
  )

  val speedMult = if (runtimeState == OverlayRuntimeState.THINKING) 1.75f else 1f
  val latRings = 5
  val lonDots = 12
  for (i in 1..latRings) {
    val phi = (i.toFloat() / (latRings + 1)) * PI.toFloat()
    val ringR = sin(phi) * r * (0.90f + amp * 0.15f)
    val yOff = -cos(phi) * r * 0.88f
    for (j in 0 until lonDots) {
      val theta = phase * speedMult + (j.toFloat() / lonDots) * (2f * PI.toFloat())
      val z = cos(theta)
      val xOff = sin(theta) * ringR
      if (z > -0.25f) {
        val depth = ((z + 0.25f) / 1.25f).coerceIn(0.15f, 1f)
        val dotRadius = size.minDimension * (0.015f + 0.016f * depth + amp * 0.011f)
        val dotColor = if (depth > 0.68f && !isSnoozing) Color(0xFFE0F2FE) else tint
        drawCircle(
          color = dotColor.copy(alpha = (0.35f + 0.65f * depth).coerceIn(0f, 1f)),
          radius = dotRadius,
          center = Offset(center.x + xOff, center.y + yOff),
        )
      }
    }
  }

  drawCircle(
    color = tint.copy(alpha = (0.28f + amp * 0.48f).coerceIn(0f, 0.85f)),
    radius = r * (0.28f + amp * 0.16f),
    center = center,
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

private fun buildPixelSpriteBitmap(character: CompanionCharacter, blink: Boolean): ImageBitmap {
  val palette: Map<Char, Color> =
    when (character) {
      CompanionCharacter.GLAYOS ->
        mapOf(
          'A' to Color(0xFF2DD4BF),
          'B' to Color(0xFF334155),
          'D' to Color(0xFF1E293B),
          'V' to Color(0xFF0B0F13),
          'E' to Color(0xFF22C55E),
          'C' to Color(0xFFDCFCE7),
        )
      CompanionCharacter.ULTREN ->
        mapOf(
          'A' to Color(0xFF67E8F9),
          'B' to Color(0xFFCBD5E1),
          'D' to Color(0xFF64748B),
          'V' to Color(0xFF0F172A),
          'E' to Color(0xFF2DD4BF),
        )
      CompanionCharacter.ANIME_GIRL ->
        mapOf(
          'H' to Color(0xFFF472B6),
          'S' to Color(0xFFFDE6D8),
          'B' to Color(0xFF2DD4BF),
          'E' to Color(0xFF1E293B),
          'C' to Color(0xFFEC4899),
        )
      CompanionCharacter.SARAH ->
        mapOf(
          'H' to Color(0xFF92400E),
          'S' to Color(0xFFFCD9BD),
          'B' to Color(0xFF34D399),
          'E' to Color(0xFF111318),
          'A' to Color(0xFF2DD4BF),
        )
      CompanionCharacter.ADRIAN ->
        mapOf(
          'H' to Color(0xFF1E293B),
          'S' to Color(0xFFF3C6A5),
          'B' to Color(0xFF3B82F6),
          'D' to Color(0xFF1D4ED8),
          'E' to Color(0xFF111318),
          'A' to Color(0xFFF59E0B),
        )
      CompanionCharacter.RITA_X ->
        mapOf(
          'H' to Color(0xFF7C3AED),
          'S' to Color(0xFFFDE2CE),
          'G' to Color(0xFFF59E0B),
          'V' to Color(0xFF111318),
          'B' to Color(0xFF2DD4BF),
          'E' to Color(0xFFEC4899),
        )
      CompanionCharacter.ROAMIE_LED,
      CompanionCharacter.JARVIS -> emptyMap()
    }

  val grid: List<String> =
    when (character) {
      CompanionCharacter.GLAYOS ->
        listOf(
          "......AAAA......",
          "..BBBBBBBBBBBB..",
          ".BDDDDDDDDDDDDB.",
          ".BDVVVVVVVVVVDB.",
          if (blink) ".BDVVVVVVVVVVDB." else ".BDVVVCEECVVVDB.",
          if (blink) ".BDVVVCEECVVVDB." else ".BDVVVEEEEVVVDB.",
          ".BDVVVVVVVVVVDB.",
          ".BDDDDAAAADDDDB.",
          "..DDDDDDDDDDDD..",
          "...BBB....BBB...",
          "...DDD....DDD...",
          "................",
        )
      CompanionCharacter.ULTREN ->
        listOf(
          ".....AAAAAA.....",
          "...BBBBBBBBBB...",
          "..BBBBBBBBBBBB..",
          "..BBVVVVVVVVBB..",
          if (blink) "..BBVVVVVVVVBB.." else "..BBVEEVVEEVBB..",
          "..BBVVVVVVVVBB..",
          "..DDDDDDDDDDDD..",
          "...BBBBAAABBB...",
          "...BBBBBBBBBB...",
          "...DDDDDDDDDD...",
          "...DDD....DDD...",
          "................",
        )
      CompanionCharacter.ANIME_GIRL ->
        listOf(
          "....HHHHHHHH....",
          "..HHHHHHHHHHHH..",
          ".HHHHHHHHHHHHHH.",
          ".HHHSSSSSSSSHHH.",
          if (blink) ".HHHSSEEEESSSHH." else ".HHHSEESSSEESHH.",
          if (blink) ".HHHSSSSSSSSHHH." else ".HHHSEESSSEESHH.",
          ".HHHSCSSSSCSHHH.",
          "..HHSSSSSSSSHH..",
          "...BBBBBBBBBB...",
          "..BBBBBBBBBBBB..",
          "...BBB....BBB...",
          "................",
        )
      CompanionCharacter.SARAH ->
        listOf(
          "....HHHHHHHH....",
          "...HHHHHHHHHH...",
          "..HHSSSSSSSSHH..",
          "..HHSSSSSSSSHH..",
          if (blink) "..HHSSEEEESSHH.." else "..HHSEESSSEESHH.",
          "..HHSSSSSSSSHH..",
          "...HSSSSSSSSHH..",
          "....BBBBBBBB....",
          "...BBBBABBBBB...",
          "...BBBBBBBBBB...",
          "....DD....DD....",
          "................",
        )
      CompanionCharacter.ADRIAN ->
        listOf(
          "....HHHHHHHH....",
          "...HHHHHHHHHH...",
          "..AHSSSSSSSSHA..",
          "..AHSSSSSSSSHA..",
          if (blink) "..AHSSEEEESSHA.." else "..AHSEESSSEESHA.",
          "..HHSSSSSSSSHH..",
          "...DDDDDDDDDD...",
          "..BBBBBBBBBBBB..",
          "..BBBBAAAABBBB..",
          "...BBBBBBBBBB...",
          "...DDD....DDD...",
          "................",
        )
      CompanionCharacter.RITA_X ->
        listOf(
          "....HHHHHHHH....",
          "..HHHHHHHHHHHH..",
          "..HHSSSSSSSSHH..",
          ".GHHGVVGGVVGHHG.",
          if (blink) ".GGHGVVGGVVGHGG." else "..HHGVVGGVVGHH..",
          "..HHSSSSSSSSHH..",
          "...HSSSEESSSH...",
          "....BBBBBBBB....",
          "...VVVVBBVVVV...",
          "...VVVVVVVVVV...",
          "................",
          "................",
        )
      CompanionCharacter.ROAMIE_LED,
      CompanionCharacter.JARVIS -> emptyList()
    }

  val w = 16
  val h = 12
  val androidBitmap = android.graphics.Bitmap.createBitmap(w, h, android.graphics.Bitmap.Config.ARGB_8888)
  for (y in 0 until h) {
    val row = grid.getOrNull(y).orEmpty()
    for (x in 0 until w) {
      val ch = row.getOrNull(x) ?: '.'
      val color = palette[ch]
      if (color != null) {
        androidBitmap.setPixel(x, y, color.toArgb())
      }
    }
  }
  return androidBitmap.asImageBitmap()
}
