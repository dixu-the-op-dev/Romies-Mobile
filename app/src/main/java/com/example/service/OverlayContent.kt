package com.example.service

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.LayersClear
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.CursorVisualState
import com.example.data.FlingParticle
import com.example.data.RuntimeOverlayBus
import com.example.data.TapRippleIndicator
import com.example.data.local.ReminderEntity
import com.example.data.model.ChartBar
import com.example.data.model.CompanionCharacter
import com.example.data.model.CursorMode
import com.example.data.model.ExplainCardContent
import com.example.data.model.GeometryFigure
import com.example.data.model.OverlayRuntimeState
import com.example.data.model.TimelineEntry
import com.example.data.model.ToolUseAnimation
import com.example.data.model.WalkthroughStep
import com.example.ui.components.GeneratedImagePreview
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.OutfitFontFamily
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val HudBg = Color(0xFF0B0F13)
private val HudGlassSurface = Color(0xEC0A141A)
private val HudCardInner = Color(0xD40F1C22)
private val HudComicShadow = Color(0xFF05080D)
private val HudComicOuterBorder = Color(0xFF0F172A)
private val HudBorder = Color(0xFF1F2933)
private val HudMint = Color(0xFF2DD4BF)
private val HudCursorGreen = Color(0xFF22C55E)
private val HudFrostCyan = Color(0xFF67E8F9)
private val HudEmerald = Color(0xFF10B981)
private val HudSuccess = Color(0xFF22C55E)
private val HudAmber = Color(0xFFF59E0B)
private val HudText = Color(0xFFF8FAFC)
private val HudSubText = Color(0xFF94A3B8)

@Composable
fun FloatingBuddyVisual(
  character: CompanionCharacter,
  sizeDp: Int,
  opacity: Float,
  ledGlowIntensity: Float,
  audioAmplitude: Float,
  runtimeState: OverlayRuntimeState,
  toolAnimation: ToolUseAnimation,
  isSnoozeTargeted: Boolean,
  dizzyUntilMillis: Long = 0L,
  holdProgress: Float,
  wakeBurstTimestamp: Long = 0L,
  tapHopTimestamp: Long = 0L,
) {
  var isDizzy by remember { mutableStateOf(false) }
  LaunchedEffect(dizzyUntilMillis) {
    val remaining = dizzyUntilMillis - System.currentTimeMillis()
    if (remaining > 0L) {
      isDizzy = true
      delay(remaining)
      isDizzy = false
    } else {
      isDizzy = false
    }
  }

  val gyroTiltX by RuntimeOverlayBus.gyroTiltX.collectAsState()
  val gyroTiltY by RuntimeOverlayBus.gyroTiltY.collectAsState()

  // Strictly background-free transparent buddy + soft elliptical shadow below
  Box(modifier = Modifier.alpha(opacity)) {
    com.example.ui.components.CompanionAvatar(
      character = character,
      size = sizeDp.dp,
      audioAmplitude = audioAmplitude,
      runtimeState = runtimeState,
      toolAnimation = toolAnimation,
      isSnoozeTargeted = isSnoozeTargeted,
      isDizzy = isDizzy,
      showDropShadow = true,
      ledGlowIntensity = ledGlowIntensity,
      holdProgress = holdProgress,
      wakeBurstTimestamp = wakeBurstTimestamp,
      tapHopTimestamp = tapHopTimestamp,
      gyroTiltX = gyroTiltX,
      gyroTiltY = gyroTiltY,
    )
  }
}

/**
 * 2.5D Comic-style container with crisp 2dp border, 5dp solid offset drop shadow (#05080D),
 * optional downward comic speech tail, and medium-bouncy spring sizing.
 */
@Composable
fun ComicCardShell(
  modifier: Modifier = Modifier,
  borderColor: Color = HudCursorGreen,
  cornerRadius: Dp = 16.dp,
  showBottomTail: Boolean = false,
  content: @Composable ColumnScope.() -> Unit,
) {
  Column(
    horizontalAlignment = Alignment.CenterHorizontally,
    modifier = modifier.animateContentSize(spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessMediumLow)),
  ) {
    Box(modifier = Modifier.fillMaxWidth().padding(end = 5.dp, bottom = 5.dp)) {
      // Solid 5dp x 5dp 2.5D comic offset shadow
      Box(
        modifier =
          Modifier.matchParentSize()
            .offset(x = 5.dp, y = 5.dp)
            .background(HudComicShadow, RoundedCornerShape(cornerRadius))
      )
      Surface(
        shape = RoundedCornerShape(cornerRadius),
        color = HudGlassSurface,
        border = BorderStroke(2.dp, borderColor),
        modifier =
          Modifier.fillMaxWidth()
            .border(1.dp, HudComicOuterBorder, RoundedCornerShape(cornerRadius)),
      ) {
        Column(content = content)
      }
    }

    if (showBottomTail) {
      Canvas(modifier = Modifier.width(26.dp).height(12.dp).offset(y = (-7).dp)) {
        val shadowPath =
          Path().apply {
            moveTo(4f, 0f)
            lineTo(size.width / 2f + 5f, size.height)
            lineTo(size.width - 1f, 0f)
            close()
          }
        drawPath(shadowPath, HudComicShadow)

        val tailPath =
          Path().apply {
            moveTo(2f, 0f)
            lineTo(size.width / 2f, size.height - 2f)
            lineTo(size.width - 2f, 0f)
            close()
          }
        drawPath(tailPath, HudGlassSurface)
        drawLine(borderColor, Offset(2f, 0f), Offset(size.width / 2f, size.height - 2f), strokeWidth = 2.dp.toPx(), cap = StrokeCap.Round)
        drawLine(borderColor, Offset(size.width - 2f, 0f), Offset(size.width / 2f, size.height - 2f), strokeWidth = 2.dp.toPx(), cap = StrokeCap.Round)
      }
    }
  }
}

@Composable
fun SnoozeDropZone(isHighlighted: Boolean) {
  Box(modifier = Modifier.padding(end = 5.dp, bottom = 5.dp)) {
    Box(
      modifier =
        Modifier.matchParentSize()
          .offset(x = 5.dp, y = 5.dp)
          .background(HudComicShadow, RoundedCornerShape(999.dp))
    )
    Surface(
      shape = RoundedCornerShape(999.dp),
      color = if (isHighlighted) HudAmber else Color(0xEE131920),
      border = BorderStroke(2.dp, if (isHighlighted) Color.White else HudAmber),
    ) {
      Row(
        modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Icon(
          imageVector = Icons.Default.Bedtime,
          contentDescription = "Drop here to snooze for 5 minutes",
          tint = if (isHighlighted) HudBg else HudAmber,
          modifier = Modifier.size(20.dp),
        )
        Text(
          text = if (isHighlighted) "Release to Snooze (5m)" else "Snooze (5 min)",
          color = if (isHighlighted) HudBg else HudText,
          fontFamily = OutfitFontFamily,
          fontSize = 13.sp,
          fontWeight = FontWeight.Bold,
        )
      }
    }
  }
}

/**
 * Dedicated full-screen (FLAG_NOT_TOUCHABLE | FLAG_NOT_FOCUSABLE) overlay rendering:
 * 1) Original Roamies Green (#22C55E), Black (#000000), White (#FFFFFF) 5-mode animated cursor
 *    with 350ms cubic-bezier glide (scaled by cursorSpeed) and tap ripple.
 * 2) 60 FPS glowing mint/water-droplet trail particles emitted during buddy flings/bounces.
 */
@Composable
fun RoamiesCursorAndParticlesOverlay(
  cursorState: CursorVisualState,
  cursorSpeed: Float,
  particles: List<FlingParticle>,
) {
  val density = LocalDensity.current
  val animX = remember { Animatable(cursorState.targetX.toFloat()) }
  val animY = remember { Animatable(cursorState.targetY.toFloat()) }

  val glideDurationMs = (350f / cursorSpeed.coerceIn(0.5f, 2.0f)).roundToInt().coerceIn(140, 720)

  LaunchedEffect(cursorState.targetX, cursorState.targetY, glideDurationMs) {
    launch {
      animX.animateTo(
        targetValue = cursorState.targetX.toFloat(),
        animationSpec = tween(durationMillis = glideDurationMs, easing = FastOutSlowInEasing),
      )
    }
    launch {
      animY.animateTo(
        targetValue = cursorState.targetY.toFloat(),
        animationSpec = tween(durationMillis = glideDurationMs, easing = FastOutSlowInEasing),
      )
    }
  }

  val tapRippleProgress = remember { Animatable(1f) }
  LaunchedEffect(cursorState.tapPulseTimestamp) {
    if (cursorState.tapPulseTimestamp > 0L) {
      tapRippleProgress.snapTo(0f)
      tapRippleProgress.animateTo(1f, tween(480, easing = FastOutSlowInEasing))
    }
  }

  var frameTickMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
  LaunchedEffect(particles.isNotEmpty()) {
    while (particles.isNotEmpty()) {
      withFrameMillis {
        frameTickMs = System.currentTimeMillis()
        RuntimeOverlayBus.pruneExpiredFlingParticles()
      }
    }
  }

  val infiniteTransition = rememberInfiniteTransition(label = "cursor_modes")
  val modeSpin by
    infiniteTransition.animateFloat(
      initialValue = 0f,
      targetValue = 360f,
      animationSpec = infiniteRepeatable(tween(1100, easing = LinearEasing), RepeatMode.Restart),
      label = "cursor_spin",
    )
  val modeOscillation by
    infiniteTransition.animateFloat(
      initialValue = -1f,
      targetValue = 1f,
      animationSpec = infiniteRepeatable(tween(520, easing = FastOutSlowInEasing), RepeatMode.Reverse),
      label = "cursor_osc",
    )

  Canvas(modifier = Modifier.fillMaxSize()) {
    // 1. Render glowing mint/water-droplet fling trail particles
    particles.forEach { p ->
      val ageMs = (frameTickMs - p.createdAtMs).coerceAtLeast(0L)
      val t = (ageMs / 650f).coerceIn(0f, 1f)
      if (t < 1f) {
        val sec = ageMs / 1000f
        val px = p.xPx + p.vxPx * sec
        val py = p.yPx + p.vyPx * sec + 380f * sec * sec
        val r = with(density) { p.radiusDp.dp.toPx() } * (1f - t * 0.55f)
        val alpha = (1f - t).coerceIn(0f, 1f)
        drawCircle(
          brush =
            Brush.radialGradient(
              colors = listOf(Color.White.copy(alpha = alpha), HudFrostCyan.copy(alpha = alpha * 0.85f), HudMint.copy(alpha = alpha * 0.35f), Color.Transparent),
              center = Offset(px, py),
              radius = r * 2.2f,
            ),
          radius = r * 2.2f,
          center = Offset(px, py),
        )
        drawCircle(
          color = Color(0xFFE0FFF9).copy(alpha = alpha * 0.95f),
          radius = r * 0.65f,
          center = Offset(px, py),
        )
      }
    }

    // 2. Render Green (#22C55E) / Black (#000000) / White (#FFFFFF) Multi-Mode Cursor
    if (cursorState.visible) {
      val cx = (animX.value.coerceIn(10f, 990f) / 1000f) * size.width
      val cy = (animY.value.coerceIn(10f, 990f) / 1000f) * size.height
      val unit = with(density) { 1.dp.toPx() }

      // Expanding green-white tap ripple on tap execution
      if (tapRippleProgress.value < 1f) {
        val rt = tapRippleProgress.value
        val rippleR = (10f + rt * 32f) * unit
        val rAlpha = (1f - rt).coerceIn(0f, 1f)
        drawCircle(
          color = HudCursorGreen.copy(alpha = rAlpha * 0.85f),
          radius = rippleR,
          center = Offset(cx, cy),
          style = Stroke(width = 3.2f * unit),
        )
        drawCircle(
          color = Color.White.copy(alpha = rAlpha * 0.90f),
          radius = rippleR * 0.65f,
          center = Offset(cx, cy),
          style = Stroke(width = 2.0f * unit),
        )
      }

      when (cursorState.mode) {
        CursorMode.POINTER -> drawGreenBlackWhiteArrowCursor(cx, cy, unit)
        CursorMode.THINKING_SCAN -> {
          drawGreenBlackWhiteArrowCursor(cx, cy, unit)
          // Spinning mini green-white pixel ring beside pointer
          val ringCx = cx + 22f * unit
          val ringCy = cy + 16f * unit
          val ringR = 8.5f * unit
          drawCircle(
            color = Color.Black,
            radius = ringR,
            center = Offset(ringCx + 2f * unit, ringCy + 2f * unit),
            style = Stroke(width = 3.5f * unit),
          )
          drawArc(
            color = HudCursorGreen,
            startAngle = modeSpin,
            sweepAngle = 210f,
            useCenter = false,
            topLeft = Offset(ringCx - ringR, ringCy - ringR),
            size = Size(ringR * 2f, ringR * 2f),
            style = Stroke(width = 3.0f * unit, cap = StrokeCap.Round),
          )
          drawArc(
            color = Color.White,
            startAngle = modeSpin + 225f,
            sweepAngle = 95f,
            useCenter = false,
            topLeft = Offset(ringCx - ringR, ringCy - ringR),
            size = Size(ringR * 2f, ringR * 2f),
            style = Stroke(width = 2.4f * unit, cap = StrokeCap.Round),
          )
        }
        CursorMode.SCROLL_DRAG -> {
          val offsetDir = modeOscillation * 6f * unit
          drawScrollGrabCursor(cx, cy + offsetDir, unit)
        }
        CursorMode.TYPE_TEXT -> {
          drawIBeamCursor(cx, cy, unit, blinkOn = modeOscillation > -0.25f)
        }
        CursorMode.HIGHLIGHT_RING -> {
          val pulseR = (26f + modeOscillation * 4f) * unit
          drawCircle(
            color = Color.Black.copy(alpha = 0.72f),
            radius = pulseR,
            center = Offset(cx + 2f * unit, cy + 2f * unit),
            style = Stroke(width = 5f * unit),
          )
          drawCircle(
            color = HudCursorGreen,
            radius = pulseR,
            center = Offset(cx, cy),
            style = Stroke(width = 3.5f * unit),
          )
          drawCircle(
            color = Color.White,
            radius = pulseR * 0.72f,
            center = Offset(cx, cy),
            style = Stroke(width = 1.8f * unit),
          )
          drawGreenBlackWhiteArrowCursor(cx + 8f * unit, cy + 8f * unit, unit * 0.86f)
        }
      }
    }
  }
}

private fun DrawScope.drawGreenBlackWhiteArrowCursor(tipX: Float, tipY: Float, unit: Float) {
  fun buildPointerPath(ox: Float, oy: Float): Path =
    Path().apply {
      moveTo(ox, oy)
      lineTo(ox, oy + 26f * unit)
      lineTo(ox + 6.5f * unit, oy + 20f * unit)
      lineTo(ox + 12f * unit, oy + 31f * unit)
      lineTo(ox + 16.5f * unit, oy + 28.8f * unit)
      lineTo(ox + 11f * unit, oy + 18f * unit)
      lineTo(ox + 20f * unit, oy + 17.5f * unit)
      close()
    }

  // 2.5D Comic solid offset black shadow
  drawPath(buildPointerPath(tipX + 3f * unit, tipY + 3f * unit), Color.Black.copy(alpha = 0.72f))
  val mainPath = buildPointerPath(tipX, tipY)
  // Crisp black outer outline
  drawPath(
    path = mainPath,
    color = Color.Black,
    style = Stroke(width = 4.2f * unit, join = StrokeJoin.Round),
  )
  // Roamies Mint Green (#22C55E) body fill
  drawPath(path = mainPath, color = HudCursorGreen)
  // Crisp White (#FFFFFF) specular highlight edge
  drawLine(
    color = Color.White,
    start = Offset(tipX + 2.2f * unit, tipY + 3.2f * unit),
    end = Offset(tipX + 2.2f * unit, tipY + 21f * unit),
    strokeWidth = 2.0f * unit,
    cap = StrokeCap.Round,
  )
  drawLine(
    color = Color.White,
    start = Offset(tipX + 2.2f * unit, tipY + 3.2f * unit),
    end = Offset(tipX + 16.5f * unit, tipY + 15.8f * unit),
    strokeWidth = 1.8f * unit,
    cap = StrokeCap.Round,
  )
}

private fun DrawScope.drawScrollGrabCursor(cx: Float, cy: Float, unit: Float) {
  val shadowOff = 3f * unit
  val r = 15f * unit
  drawCircle(color = Color.Black.copy(alpha = 0.7f), radius = r, center = Offset(cx + shadowOff, cy + shadowOff))
  drawCircle(color = Color.Black, radius = r, center = Offset(cx, cy), style = Stroke(width = 4f * unit))
  drawCircle(color = HudCursorGreen, radius = r - 1.5f * unit, center = Offset(cx, cy))
  drawCircle(color = Color.White, radius = r - 3.2f * unit, center = Offset(cx, cy), style = Stroke(width = 1.6f * unit))

  // Up & Down scroll chevron arrows inside badge
  val arrowSpan = 6f * unit
  drawLine(Color.Black, Offset(cx, cy - 8f * unit), Offset(cx, cy + 8f * unit), strokeWidth = 3f * unit, cap = StrokeCap.Round)
  drawLine(Color.White, Offset(cx - arrowSpan, cy - 4f * unit), Offset(cx, cy - 9f * unit), strokeWidth = 2.4f * unit, cap = StrokeCap.Round)
  drawLine(Color.White, Offset(cx + arrowSpan, cy - 4f * unit), Offset(cx, cy - 9f * unit), strokeWidth = 2.4f * unit, cap = StrokeCap.Round)
  drawLine(Color.White, Offset(cx - arrowSpan, cy + 4f * unit), Offset(cx, cy + 9f * unit), strokeWidth = 2.4f * unit, cap = StrokeCap.Round)
  drawLine(Color.White, Offset(cx + arrowSpan, cy + 4f * unit), Offset(cx, cy + 9f * unit), strokeWidth = 2.4f * unit, cap = StrokeCap.Round)
}

private fun DrawScope.drawIBeamCursor(cx: Float, cy: Float, unit: Float, blinkOn: Boolean) {
  val halfH = 14f * unit
  val serifs = 5.5f * unit
  val strokeCol = if (blinkOn) Color.White else HudCursorGreen
  // Black shadow + outline
  drawLine(Color.Black, Offset(cx + 2f * unit, cy - halfH + 2f * unit), Offset(cx + 2f * unit, cy + halfH + 2f * unit), strokeWidth = 5f * unit, cap = StrokeCap.Round)
  drawLine(Color.Black, Offset(cx, cy - halfH), Offset(cx, cy + halfH), strokeWidth = 5f * unit, cap = StrokeCap.Round)
  drawLine(Color.Black, Offset(cx - serifs, cy - halfH), Offset(cx + serifs, cy - halfH), strokeWidth = 4.5f * unit, cap = StrokeCap.Round)
  drawLine(Color.Black, Offset(cx - serifs, cy + halfH), Offset(cx + serifs, cy + halfH), strokeWidth = 4.5f * unit, cap = StrokeCap.Round)
  // Green outer + white center core
  drawLine(HudCursorGreen, Offset(cx, cy - halfH), Offset(cx, cy + halfH), strokeWidth = 3.2f * unit, cap = StrokeCap.Round)
  drawLine(strokeCol, Offset(cx - serifs, cy - halfH), Offset(cx + serifs, cy - halfH), strokeWidth = 2.2f * unit, cap = StrokeCap.Round)
  drawLine(strokeCol, Offset(cx - serifs, cy + halfH), Offset(cx + serifs, cy + halfH), strokeWidth = 2.2f * unit, cap = StrokeCap.Round)
  drawLine(strokeCol, Offset(cx, cy - halfH + 2f * unit), Offset(cx, cy + halfH - 2f * unit), strokeWidth = 1.6f * unit, cap = StrokeCap.Round)
}

@Composable
fun GuidanceAndFeedbackOverlay(
  steps: List<WalkthroughStep>,
  currentIndex: Int,
  tapRipple: TapRippleIndicator?,
) {
  val step = steps.getOrNull(currentIndex)
  val transition = rememberInfiniteTransition(label = "guidance_ring")
  val scale by
    transition.animateFloat(
      initialValue = 0.96f,
      targetValue = 1.14f,
      animationSpec = infiniteRepeatable(tween(900, easing = FastOutSlowInEasing), RepeatMode.Reverse),
      label = "ring_scale",
    )
  val rotateAngle by
    transition.animateFloat(
      initialValue = 0f,
      targetValue = 360f,
      animationSpec = infiniteRepeatable(tween(4200, easing = LinearEasing), RepeatMode.Restart),
      label = "ring_rotate",
    )
  val sonarWave by
    transition.animateFloat(
      initialValue = 0f,
      targetValue = 1f,
      animationSpec = infiniteRepeatable(tween(800, easing = LinearEasing), RepeatMode.Restart),
      label = "tap_sonar",
    )
  val density = LocalDensity.current

  Box(modifier = Modifier.fillMaxSize()) {
    Canvas(modifier = Modifier.fillMaxSize()) {
      if (step != null) {
        val cx = (step.x.coerceIn(20, 980) / 1000f) * size.width
        val cy = (step.y.coerceIn(20, 980) / 1000f) * size.height
        val baseRadius = with(density) { 30.dp.toPx() }
        val radius = baseRadius * scale

        val waveRadius = baseRadius * (1.0f + sonarWave * 0.85f)
        drawCircle(
          color = HudCursorGreen.copy(alpha = (1f - sonarWave) * 0.48f),
          radius = waveRadius,
          center = Offset(cx, cy),
          style = Stroke(width = with(density) { 2.5.dp.toPx() }),
        )

        val topAnchorY = with(density) { 120.dp.toPx() }
        if (cy > topAnchorY + baseRadius * 1.4f) {
          drawLine(
            brush = Brush.verticalGradient(listOf(HudFrostCyan.copy(alpha = 0.85f), HudCursorGreen.copy(alpha = 0.25f))),
            start = Offset(size.width / 2f, topAnchorY),
            end = Offset(cx, cy - radius * 0.95f),
            strokeWidth = with(density) { 2.5.dp.toPx() },
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(14f, 10f), -rotateAngle * 0.4f),
          )
        }

        drawCircle(
          brush =
            Brush.radialGradient(
              colors = listOf(HudCursorGreen.copy(alpha = 0.28f), HudFrostCyan.copy(alpha = 0.10f), Color.Transparent),
              center = Offset(cx, cy),
              radius = radius * 1.55f,
            ),
          radius = radius * 1.55f,
          center = Offset(cx, cy),
        )

        val outerR = radius * 1.24f
        drawArc(
          color = HudFrostCyan.copy(alpha = 0.85f),
          startAngle = rotateAngle,
          sweepAngle = 72f,
          useCenter = false,
          topLeft = Offset(cx - outerR, cy - outerR),
          size = Size(outerR * 2f, outerR * 2f),
          style = Stroke(width = with(density) { 2.5.dp.toPx() }, cap = StrokeCap.Round),
        )
        drawArc(
          color = HudFrostCyan.copy(alpha = 0.85f),
          startAngle = rotateAngle + 180f,
          sweepAngle = 72f,
          useCenter = false,
          topLeft = Offset(cx - outerR, cy - outerR),
          size = Size(outerR * 2f, outerR * 2f),
          style = Stroke(width = with(density) { 2.5.dp.toPx() }, cap = StrokeCap.Round),
        )

        drawCircle(
          color = HudCursorGreen,
          radius = radius,
          center = Offset(cx, cy),
          style = Stroke(width = with(density) { 3.5.dp.toPx() }),
        )
        drawCircle(
          color = Color.White,
          radius = radius * 0.68f,
          center = Offset(cx, cy),
          style = Stroke(width = with(density) { 1.6.dp.toPx() }),
        )
        drawCircle(
          color = Color.White,
          radius = with(density) { 5.dp.toPx() },
          center = Offset(cx, cy),
        )
      }

      if (tapRipple != null) {
        val rx = (tapRipple.x.coerceIn(10, 990) / 1000f) * size.width
        val ry = (tapRipple.y.coerceIn(10, 990) / 1000f) * size.height
        val baseTapR = with(density) { 26.dp.toPx() }
        val r1 = baseTapR * (0.45f + sonarWave * 1.1f)
        val r2 = baseTapR * (0.45f + ((sonarWave + 0.5f) % 1f) * 1.1f)
        drawCircle(
          color = HudCursorGreen.copy(alpha = (1f - sonarWave) * 0.55f),
          radius = r1,
          center = Offset(rx, ry),
          style = Stroke(width = with(density) { 3.dp.toPx() }),
        )
        drawCircle(
          color = Color.White.copy(alpha = (1f - ((sonarWave + 0.5f) % 1f)) * 0.55f),
          radius = r2,
          center = Offset(rx, ry),
          style = Stroke(width = with(density) { 2.dp.toPx() }),
        )
        drawCircle(
          color = Color.White,
          radius = with(density) { 6.dp.toPx() },
          center = Offset(rx, ry),
        )
      }
    }

    AnimatedVisibility(
      visible = step != null,
      enter =
        fadeIn(tween(220)) +
          scaleIn(initialScale = 0.88f, animationSpec = spring(Spring.DampingRatioMediumBouncy)) +
          expandVertically(),
      exit = fadeOut(tween(150)) + shrinkVertically(),
      modifier =
        Modifier.align(Alignment.TopCenter)
          .padding(top = 44.dp, start = 20.dp, end = 20.dp),
    ) {
      if (step != null) {
        ComicCardShell(
          borderColor = HudCursorGreen,
          cornerRadius = 16.dp,
          showBottomTail = true,
          modifier = Modifier.widthIn(max = 320.dp),
        ) {
          Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
            Text(
              text = "Step ${currentIndex + 1} of ${steps.size} • ${step.title}",
              fontFamily = OutfitFontFamily,
              color = HudFrostCyan,
              fontSize = 13.sp,
              fontWeight = FontWeight.Bold,
            )
            if (step.instruction.isNotBlank()) {
              Spacer(Modifier.height(2.dp))
              Text(text = step.instruction, color = HudText, fontSize = 13.sp)
            }
          }
        }
      }
    }

    if (tapRipple != null && tapRipple.label.isNotBlank()) {
      Box(modifier = Modifier.align(Alignment.TopCenter).padding(top = 44.dp, end = 4.dp, bottom = 4.dp)) {
        Box(
          modifier =
            Modifier.matchParentSize()
              .offset(x = 4.dp, y = 4.dp)
              .background(HudComicShadow, RoundedCornerShape(999.dp))
        )
        Surface(
          shape = RoundedCornerShape(999.dp),
          color = HudGlassSurface,
          border = BorderStroke(2.dp, HudCursorGreen),
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(HudCursorGreen))
            Text(
              text = "Tapping ${tapRipple.label}",
              fontFamily = OutfitFontFamily,
              color = HudText,
              fontSize = 12.sp,
              fontWeight = FontWeight.Bold,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
        }
      }
    }
  }
}

@Composable
fun FloatingTypeBarAndCards(
  isListening: Boolean,
  liveTranscript: String,
  listeningHint: String,
  audioAmplitude: Float,
  showTextInput: Boolean,
  explainCard: ExplainCardContent?,
  walkthroughSteps: List<WalkthroughStep>,
  walkthroughIndex: Int,
  activeNudge: ReminderEntity?,
  statusBanner: String?,
  opacity: Float,
  onCommitVoice: () -> Unit,
  onCancelVoice: () -> Unit,
  onSendText: (String) -> Unit,
  onSwitchToVoice: () -> Unit,
  onCloseTextInput: () -> Unit,
  onNextStep: () -> Unit,
  onClearAllDrawings: () -> Unit,
  onDismissNudge: () -> Unit,
  onDismissBanner: () -> Unit,
  onDragCardDelta: (Float, Float) -> Unit,
) {
  var typedQuery by remember { mutableStateOf("") }

  Column(
    modifier =
      Modifier.widthIn(max = 332.dp)
        .alpha(opacity.coerceAtLeast(0.86f))
        .padding(4.dp),
    verticalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    AnimatedVisibility(
      visible = isListening,
      enter =
        fadeIn(tween(180)) +
          scaleIn(initialScale = 0.90f, animationSpec = spring(Spring.DampingRatioMediumBouncy)) +
          expandVertically(),
      exit = fadeOut(tween(140)) + shrinkVertically(),
    ) {
      WhisperFlowVoicePill(
        liveTranscript = liveTranscript,
        listeningHint = listeningHint,
        audioAmplitude = audioAmplitude,
        onCancel = onCancelVoice,
        onCommit = onCommitVoice,
      )
    }

    if (statusBanner != null) {
      ComicCardShell(borderColor = HudAmber, cornerRadius = 14.dp) {
        Row(
          modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(
            text = statusBanner,
            color = HudText,
            fontSize = 12.sp,
            modifier = Modifier.weight(1f),
          )
          IconButton(onClick = onDismissBanner, modifier = Modifier.size(32.dp)) {
            Icon(Icons.Default.Close, contentDescription = "Dismiss notice", tint = HudSubText)
          }
        }
      }
    }

    if (activeNudge != null) {
      ComicCardShell(borderColor = HudCursorGreen, cornerRadius = 16.dp, showBottomTail = true) {
        Row(
          modifier = Modifier.padding(12.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = "ROAMIES NUDGE",
              fontFamily = OutfitFontFamily,
              color = HudFrostCyan,
              fontSize = 11.sp,
              fontWeight = FontWeight.Bold,
            )
            Text(text = activeNudge.title, color = HudText, fontSize = 13.sp)
          }
          OutlinedButton(
            onClick = onDismissNudge,
            border = BorderStroke(1.5.dp, HudCursorGreen),
          ) {
            Text("Got it", color = HudText, fontSize = 12.sp)
          }
        }
      }
    }

    // Minimal frosted Liquid Glass Type pill (opened via 3.0s Static Hold)
    if (showTextInput) {
      ComicCardShell(borderColor = HudMint, cornerRadius = 999.dp) {
        Row(
          modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          OutlinedTextField(
            value = typedQuery,
            onValueChange = { typedQuery = it },
            placeholder = { Text("Ask Roamies...", color = HudSubText, fontSize = 13.sp) },
            singleLine = true,
            colors =
              OutlinedTextFieldDefaults.colors(
                focusedTextColor = HudText,
                unfocusedTextColor = HudText,
                focusedBorderColor = Color.Transparent,
                unfocusedBorderColor = Color.Transparent,
              ),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
            keyboardActions =
              KeyboardActions(
                onSend = {
                  if (typedQuery.isNotBlank()) {
                    onSendText(typedQuery.trim())
                    typedQuery = ""
                  }
                }
              ),
            modifier =
              Modifier.weight(1f).onPreviewKeyEvent { evt ->
                if (evt.key == Key.Escape) {
                  onCloseTextInput()
                  true
                } else false
              },
          )
          IconButton(onClick = onSwitchToVoice) {
            Icon(Icons.Default.Mic, contentDescription = "Switch to voice", tint = HudFrostCyan)
          }
          IconButton(
            onClick = {
              if (typedQuery.isNotBlank()) {
                onSendText(typedQuery.trim())
                typedQuery = ""
              }
            }
          ) {
            Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Send", tint = HudMint)
          }
          IconButton(onClick = onCloseTextInput) {
            Icon(Icons.Default.Close, contentDescription = "Close Type bar", tint = HudSubText)
          }
        }
      }
    }

    if (walkthroughSteps.isNotEmpty()) {
      ComicCardShell(borderColor = HudCursorGreen, cornerRadius = 16.dp) {
        Row(
          modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(
            text = "Step ${walkthroughIndex + 1} of ${walkthroughSteps.size}",
            fontFamily = JetBrainsMonoFontFamily,
            color = HudFrostCyan,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
          )
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(
              onClick = onClearAllDrawings,
              border = BorderStroke(1.5.dp, HudBorder),
            ) {
              Text("Clear", color = HudSubText, fontSize = 12.sp)
            }
            Button(
              onClick = onNextStep,
              colors = ButtonDefaults.buttonColors(containerColor = HudCursorGreen),
            ) {
              Text(
                if (walkthroughIndex + 1 < walkthroughSteps.size) "Next" else "Done",
                color = HudBg,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
              )
            }
          }
        }
      }
    }

    AnimatedVisibility(
      visible = explainCard != null,
      enter =
        fadeIn(tween(240)) +
          scaleIn(initialScale = 0.90f, animationSpec = spring(Spring.DampingRatioMediumBouncy)) +
          expandVertically(),
      exit = fadeOut(tween(150)) + shrinkVertically(),
    ) {
      if (explainCard != null) {
        ExplainFloatingCard(
          card = explainCard,
          onClear = onClearAllDrawings,
          onDragDelta = onDragCardDelta,
        )
      }
    }
  }
}

@Composable
private fun WhisperFlowVoicePill(
  liveTranscript: String,
  listeningHint: String,
  audioAmplitude: Float,
  onCancel: () -> Unit,
  onCommit: () -> Unit,
) {
  val transition = rememberInfiniteTransition(label = "whisper_flow_wave")
  val phase by
    transition.animateFloat(
      initialValue = 0f,
      targetValue = (2f * PI.toFloat()),
      animationSpec = infiniteRepeatable(tween(900, easing = LinearEasing), RepeatMode.Restart),
      label = "wave_phase",
    )

  ComicCardShell(
    borderColor = HudCursorGreen,
    cornerRadius = 22.dp,
    modifier = Modifier.fillMaxWidth().testTag("whisper_flow_voice_pill"),
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Canvas(modifier = Modifier.size(width = 40.dp, height = 24.dp)) {
        val bars = 9
        val slot = size.width / bars
        val barW = (slot * 0.54f).coerceAtLeast(2f)
        val amp = audioAmplitude.coerceIn(0.08f, 1f)
        for (i in 0 until bars) {
          val wave = (0.35f + 0.65f * kotlin.math.abs(sin(phase + i * 0.65f))) * amp
          val barH = (size.height * wave.coerceIn(0.16f, 0.95f))
          val x = i * slot + (slot - barW) / 2f
          val y = (size.height - barH) / 2f
          drawRoundRect(
            brush = Brush.verticalGradient(listOf(HudFrostCyan, HudCursorGreen)),
            topLeft = Offset(x, y),
            size = Size(barW, barH),
            cornerRadius = CornerRadius(4f, 4f),
          )
        }
      }

      Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
          text = if (liveTranscript.isNotBlank()) "LIVE VOICE FLOW" else "WHISPER FLOW",
          fontFamily = OutfitFontFamily,
          color = HudFrostCyan,
          fontSize = 10.sp,
          fontWeight = FontWeight.Bold,
        )
        Text(
          text = liveTranscript.ifBlank { listeningHint },
          color = if (liveTranscript.isNotBlank()) HudText else HudSubText,
          fontSize = 13.sp,
          maxLines = 3,
          overflow = TextOverflow.Ellipsis,
        )
      }

      IconButton(
        onClick = onCancel,
        modifier = Modifier.size(36.dp).testTag("whisper_flow_cancel_button"),
      ) {
        Icon(
          imageVector = Icons.Default.Close,
          contentDescription = "Cancel voice input",
          tint = HudSubText,
          modifier = Modifier.size(18.dp),
        )
      }

      Surface(
        onClick = onCommit,
        shape = CircleShape,
        color = HudCursorGreen,
        modifier = Modifier.size(36.dp).testTag("whisper_flow_commit_button"),
      ) {
        Box(contentAlignment = Alignment.Center) {
          Icon(
            imageVector = Icons.Default.ArrowUpward,
            contentDescription = "Send voice input now",
            tint = HudBg,
            modifier = Modifier.size(19.dp),
          )
        }
      }
    }
  }
}

@Composable
fun ExplainFloatingCard(
  card: ExplainCardContent,
  onClear: () -> Unit,
  onDragDelta: (Float, Float) -> Unit,
) {
  val checklistStates = remember(card.title) { mutableStateMapOf<Int, Boolean>() }
  var selectedQuizIdx by remember(card.title) { mutableStateOf<Int?>(null) }

  ComicCardShell(
    borderColor = HudMint,
    cornerRadius = 18.dp,
    showBottomTail = true,
    modifier =
      Modifier.widthIn(max = 328.dp)
        .heightIn(max = 396.dp)
        .pointerInput(Unit) {
          detectDragGestures { change, dragAmount ->
            change.consume()
            onDragDelta(dragAmount.x, dragAmount.y)
          }
        },
  ) {
    Column(modifier = Modifier.padding(12.dp)) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        Text(
          text = card.title,
          fontFamily = OutfitFontFamily,
          color = HudFrostCyan,
          fontSize = 15.sp,
          fontWeight = FontWeight.Bold,
          modifier = Modifier.weight(1f),
          maxLines = 2,
          overflow = TextOverflow.Ellipsis,
        )
        Surface(
          onClick = onClear,
          shape = RoundedCornerShape(999.dp),
          color = HudCardInner,
          border = BorderStroke(1.5.dp, HudCursorGreen.copy(alpha = 0.7f)),
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
          ) {
            Icon(
              Icons.Default.LayersClear,
              contentDescription = "Clear drawings",
              tint = HudFrostCyan,
              modifier = Modifier.size(13.dp),
            )
            Text("Clear", color = HudText, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
          }
        }
      }

      HorizontalDivider(color = HudMint.copy(alpha = 0.25f), modifier = Modifier.padding(vertical = 6.dp))

      Column(
        modifier = Modifier.verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        if (!card.generatedImageBase64.isNullOrBlank()) {
          GeneratedImagePreview(
            base64Image = card.generatedImageBase64,
            mimeType = card.generatedImageMimeType,
            onClear = onClear,
          )
        }

        if (card.summary.isNotBlank()) {
          Text(text = card.summary, color = HudText, fontSize = 13.sp, lineHeight = 18.sp)
        }

        if (card.bullets.isNotEmpty()) {
          card.bullets.forEach { bullet ->
            Text(text = "• $bullet", color = HudSubText, fontSize = 12.sp, lineHeight = 17.sp)
          }
        }

        if (card.mathSteps.isNotEmpty()) {
          Column(
            modifier =
              Modifier.fillMaxWidth()
                .background(HudCardInner, RoundedCornerShape(10.dp))
                .border(1.5.dp, HudMint.copy(alpha = 0.45f), RoundedCornerShape(10.dp))
                .padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            Text(
              text = "Worked Steps",
              fontFamily = OutfitFontFamily,
              color = HudFrostCyan,
              fontSize = 11.sp,
              fontWeight = FontWeight.Bold,
            )
            card.mathSteps.forEach { eq ->
              Text(
                text = eq,
                color = HudText,
                fontSize = 12.sp,
                fontFamily = JetBrainsMonoFontFamily,
              )
            }
          }
        }

        if (card.timelineItems.isNotEmpty()) {
          TimelineRenderer(items = card.timelineItems)
        }

        if (card.tableHeaders.isNotEmpty() || card.tableRows.isNotEmpty()) {
          Column(
            modifier =
              Modifier.fillMaxWidth()
                .background(HudCardInner, RoundedCornerShape(8.dp))
                .border(1.5.dp, HudMint.copy(alpha = 0.35f), RoundedCornerShape(8.dp))
                .padding(6.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
          ) {
            if (card.tableHeaders.isNotEmpty()) {
              Row(modifier = Modifier.fillMaxWidth()) {
                card.tableHeaders.forEach { h ->
                  Text(
                    text = h,
                    fontFamily = OutfitFontFamily,
                    color = HudFrostCyan,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f).padding(2.dp),
                  )
                }
              }
              HorizontalDivider(color = HudBorder)
            }
            card.tableRows.forEach { row ->
              Row(modifier = Modifier.fillMaxWidth()) {
                row.forEach { cell ->
                  Text(
                    text = cell,
                    color = HudText,
                    fontSize = 11.sp,
                    modifier = Modifier.weight(1f).padding(2.dp),
                  )
                }
              }
            }
          }
        }

        if (card.checklistItems.isNotEmpty()) {
          Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            card.checklistItems.forEachIndexed { idx, item ->
              val checked = checklistStates[idx] ?: false
              Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier =
                  Modifier.fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .clickable { checklistStates[idx] = !checked }
                    .padding(vertical = 2.dp),
              ) {
                Checkbox(
                  checked = checked,
                  onCheckedChange = { checklistStates[idx] = it },
                )
                Text(text = item, color = HudText, fontSize = 12.sp)
              }
            }
          }
        }

        if (card.diagramNodes.isNotEmpty()) {
          FlowDiagramCanvas(nodes = card.diagramNodes)
        }

        if (card.chartBars.isNotEmpty()) {
          BarChartCanvas(bars = card.chartBars)
        }

        if (card.geometry != null) {
          GeometryFigureCanvas(figure = card.geometry)
        }

        if (!card.model3dShape.isNullOrBlank()) {
          Interactive3DWireframeCanvas(shape = card.model3dShape)
        }

        if (!card.quizQuestion.isNullOrBlank() && card.quizOptions.isNotEmpty()) {
          Column(
            modifier =
              Modifier.fillMaxWidth()
                .background(HudCardInner, RoundedCornerShape(10.dp))
                .border(1.5.dp, HudMint.copy(alpha = 0.4f), RoundedCornerShape(10.dp))
                .padding(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            Text(
              text = card.quizQuestion,
              color = HudText,
              fontSize = 12.sp,
              fontWeight = FontWeight.SemiBold,
            )
            card.quizOptions.forEachIndexed { idx, opt ->
              val isSelected = selectedQuizIdx == idx
              val isCorrect = idx == card.quizCorrectIndex
              val borderColor =
                when {
                  selectedQuizIdx == null -> HudBorder
                  isCorrect -> HudSuccess
                  isSelected -> Color(0xFFEF4444)
                  else -> HudBorder
                }
              Surface(
                shape = RoundedCornerShape(8.dp),
                color = HudBg,
                border = BorderStroke(1.5.dp, borderColor),
                modifier = Modifier.fillMaxWidth().clickable { selectedQuizIdx = idx },
              ) {
                Text(
                  text = opt,
                  color = HudText,
                  fontSize = 12.sp,
                  modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                )
              }
            }
            if (selectedQuizIdx != null && !card.quizExplanation.isNullOrBlank()) {
              Text(text = card.quizExplanation, color = HudFrostCyan, fontSize = 11.sp)
            }
          }
        }
      }
    }
  }
}

@Composable
private fun TimelineRenderer(items: List<TimelineEntry>) {
  Column(
    modifier =
      Modifier.fillMaxWidth()
        .background(HudCardInner, RoundedCornerShape(10.dp))
        .border(1.5.dp, HudMint.copy(alpha = 0.35f), RoundedCornerShape(10.dp))
        .padding(10.dp),
    verticalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    items.forEach { entry ->
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Box(modifier = Modifier.size(9.dp).clip(CircleShape).background(HudCursorGreen))
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = entry.timeLabel,
            fontFamily = JetBrainsMonoFontFamily,
            color = HudFrostCyan,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
          )
          Text(text = entry.eventLabel, color = HudText, fontSize = 12.sp)
        }
      }
    }
  }
}

@Composable
private fun FlowDiagramCanvas(nodes: List<com.example.data.model.DiagramNode>) {
  val totalHeight = (54.dp * nodes.size).coerceAtMost(220.dp)
  Box(
    modifier =
      Modifier.fillMaxWidth()
        .height(totalHeight)
        .background(HudCardInner, RoundedCornerShape(10.dp))
        .border(1.5.dp, HudMint.copy(alpha = 0.35f), RoundedCornerShape(10.dp))
        .padding(8.dp)
  ) {
    Canvas(modifier = Modifier.fillMaxSize()) {
      val stepY = size.height / nodes.size.coerceAtLeast(1)
      val boxW = size.width * 0.80f
      val boxH = (stepY * 0.62f).coerceAtLeast(26f)
      val leftX = (size.width - boxW) / 2f

      nodes.forEachIndexed { idx, _ ->
        val topY = idx * stepY + (stepY - boxH) * 0.3f
        if (idx < nodes.size - 1) {
          val lineStartY = topY + boxH
          val nextTopY = (idx + 1) * stepY + (stepY - boxH) * 0.3f
          drawLine(
            color = HudFrostCyan,
            start = Offset(size.width / 2f, lineStartY),
            end = Offset(size.width / 2f, nextTopY),
            strokeWidth = 3f,
          )
        }
        drawRoundRect(
          color = HudBg,
          topLeft = Offset(leftX, topY),
          size = Size(boxW, boxH),
          cornerRadius = CornerRadius(12f, 12f),
        )
        drawRoundRect(
          color = HudCursorGreen,
          topLeft = Offset(leftX, topY),
          size = Size(boxW, boxH),
          cornerRadius = CornerRadius(12f, 12f),
          style = Stroke(width = 2.5f),
        )
      }
    }
    Column(
      modifier = Modifier.fillMaxSize(),
      verticalArrangement = Arrangement.SpaceEvenly,
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      nodes.forEach { node ->
        Text(
          text = node.label,
          color = HudText,
          fontSize = 11.sp,
          fontWeight = FontWeight.Medium,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
    }
  }
}

@Composable
private fun BarChartCanvas(bars: List<ChartBar>) {
  val maxVal = bars.maxOfOrNull { it.value }?.coerceAtLeast(1f) ?: 1f
  Column(
    modifier =
      Modifier.fillMaxWidth()
        .background(HudCardInner, RoundedCornerShape(10.dp))
        .border(1.5.dp, HudMint.copy(alpha = 0.35f), RoundedCornerShape(10.dp))
        .padding(10.dp),
    verticalArrangement = Arrangement.spacedBy(6.dp),
  ) {
    Canvas(modifier = Modifier.fillMaxWidth().height(110.dp)) {
      val count = bars.size.coerceAtLeast(1)
      val slotW = size.width / count
      val barW = slotW * 0.56f
      bars.forEachIndexed { idx, bar ->
        val ratio = (bar.value / maxVal).coerceIn(0.05f, 1f)
        val barH = size.height * ratio
        val x = idx * slotW + (slotW - barW) / 2f
        val y = size.height - barH
        drawRoundRect(
          brush = Brush.verticalGradient(listOf(HudFrostCyan, HudCursorGreen, HudEmerald)),
          topLeft = Offset(x, y),
          size = Size(barW, barH),
          cornerRadius = CornerRadius(8f, 8f),
        )
      }
    }
    Row(modifier = Modifier.fillMaxWidth()) {
      bars.forEach { bar ->
        Text(
          text = "${bar.label} (${bar.value.toInt()})",
          fontFamily = JetBrainsMonoFontFamily,
          color = HudSubText,
          fontSize = 10.sp,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
          modifier = Modifier.weight(1f),
        )
      }
    }
  }
}

@Composable
private fun GeometryFigureCanvas(figure: GeometryFigure) {
  Column(
    modifier =
      Modifier.fillMaxWidth()
        .background(HudCardInner, RoundedCornerShape(10.dp))
        .border(1.5.dp, HudMint.copy(alpha = 0.35f), RoundedCornerShape(10.dp))
        .padding(10.dp),
    verticalArrangement = Arrangement.spacedBy(6.dp),
  ) {
    Canvas(modifier = Modifier.fillMaxWidth().height(130.dp)) {
      val cx = size.width / 2f
      val cy = size.height / 2f
      when (figure.shape.lowercase()) {
        "circle" -> {
          val r = size.minDimension * 0.38f
          drawCircle(HudCursorGreen, radius = r, center = Offset(cx, cy), style = Stroke(3.5f))
          drawLine(HudAmber, Offset(cx, cy), Offset(cx + r, cy), strokeWidth = 3f)
          drawCircle(HudFrostCyan, radius = 4f, center = Offset(cx, cy))
        }
        "vector_grid" -> {
          drawLine(HudBorder, Offset(20f, cy), Offset(size.width - 20f, cy), strokeWidth = 2f)
          drawLine(HudBorder, Offset(cx, 12f), Offset(cx, size.height - 12f), strokeWidth = 2f)
          drawLine(HudCursorGreen, Offset(cx, cy), Offset(cx + 80f, cy - 45f), strokeWidth = 4f)
          drawLine(HudFrostCyan, Offset(cx, cy), Offset(cx - 50f, cy - 55f), strokeWidth = 4f)
        }
        else -> {
          val path =
            Path().apply {
              moveTo(cx, size.height * 0.14f)
              lineTo(cx - size.width * 0.28f, size.height * 0.84f)
              lineTo(cx + size.width * 0.28f, size.height * 0.84f)
              close()
            }
          drawPath(path, HudCursorGreen, style = Stroke(width = 3.5f))
        }
      }
    }
    if (figure.caption.isNotBlank()) {
      Text(text = figure.caption, color = HudSubText, fontSize = 11.sp)
    }
  }
}

@Composable
private fun Interactive3DWireframeCanvas(shape: String) {
  var yaw by remember { mutableFloatStateOf(0.55f) }
  var pitch by remember { mutableFloatStateOf(0.35f) }

  Column(
    modifier =
      Modifier.fillMaxWidth()
        .background(HudCardInner, RoundedCornerShape(10.dp))
        .border(1.5.dp, HudMint.copy(alpha = 0.35f), RoundedCornerShape(10.dp))
        .padding(8.dp),
    verticalArrangement = Arrangement.spacedBy(4.dp),
  ) {
    Canvas(
      modifier =
        Modifier.fillMaxWidth()
          .height(140.dp)
          .pointerInput(Unit) {
            detectDragGestures { change, drag ->
              change.consume()
              yaw += drag.x * 0.012f
              pitch += drag.y * 0.012f
            }
          }
    ) {
      val scale = size.minDimension * 0.29f
      val cx = size.width / 2f
      val cy = size.height / 2f

      if (shape.equals("sphere", ignoreCase = true)) {
        val r = size.minDimension * 0.37f
        drawCircle(HudCursorGreen.copy(alpha = 0.6f), radius = r, center = Offset(cx, cy), style = Stroke(2.2f))
        for (ring in 1..3) {
          val phi = (ring / 4f) * PI.toFloat()
          val rx = sin(phi) * r
          drawOval(
            color = HudFrostCyan.copy(alpha = 0.45f),
            topLeft = Offset(cx - rx, cy - r * 0.35f),
            size = Size(rx * 2f, r * 0.7f),
            style = Stroke(1.8f),
          )
        }
        val vx = cx + cos(yaw) * r * 0.85f
        val vy = cy + sin(pitch) * r * 0.65f
        drawLine(HudFrostCyan, Offset(cx, cy), Offset(vx, vy), strokeWidth = 3f)
        drawCircle(Color.White, radius = 5f, center = Offset(vx, vy))
        return@Canvas
      }

      val vertices =
        if (shape.equals("pyramid", ignoreCase = true)) {
          listOf(
            floatArrayOf(0f, -1f, 0f),
            floatArrayOf(-1f, 1f, -1f),
            floatArrayOf(1f, 1f, -1f),
            floatArrayOf(1f, 1f, 1f),
            floatArrayOf(-1f, 1f, 1f),
          )
        } else {
          listOf(
            floatArrayOf(-1f, -1f, -1f),
            floatArrayOf(1f, -1f, -1f),
            floatArrayOf(1f, 1f, -1f),
            floatArrayOf(-1f, 1f, -1f),
            floatArrayOf(-1f, -1f, 1f),
            floatArrayOf(1f, -1f, 1f),
            floatArrayOf(1f, 1f, 1f),
            floatArrayOf(-1f, 1f, 1f),
          )
        }

      val edges =
        if (shape.equals("pyramid", ignoreCase = true)) {
          listOf(0 to 1, 0 to 2, 0 to 3, 0 to 4, 1 to 2, 2 to 3, 3 to 4, 4 to 1)
        } else {
          listOf(
            0 to 1, 1 to 2, 2 to 3, 3 to 0,
            4 to 5, 5 to 6, 6 to 7, 7 to 4,
            0 to 4, 1 to 5, 2 to 6, 3 to 7,
          )
        }

      val projected =
        vertices.map { v ->
          val x1 = v[0] * cos(yaw) - v[2] * sin(yaw)
          val z1 = v[0] * sin(yaw) + v[2] * cos(yaw)
          val y2 = v[1] * cos(pitch) - z1 * sin(pitch)
          val z2 = v[1] * sin(pitch) + z1 * cos(pitch)
          val perspective = 3.2f / (3.2f - z2)
          Offset(cx + x1 * scale * perspective, cy + y2 * scale * perspective)
        }

      edges.forEach { (a, b) ->
        drawLine(
          color = HudCursorGreen,
          start = projected[a],
          end = projected[b],
          strokeWidth = 3f,
        )
      }
      projected.forEach { pt -> drawCircle(HudFrostCyan, radius = 4.5f, center = pt) }
    }
    Text(
      text = "Drag to rotate 3D ${shape.lowercase()} model",
      color = HudSubText,
      fontSize = 10.sp,
    )
  }
}
