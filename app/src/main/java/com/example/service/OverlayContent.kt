package com.example.service

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.BitmapFactory
import android.util.Base64
import android.widget.Toast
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
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.LayersClear
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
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
import androidx.compose.material3.minimumInteractiveComponentSize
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
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.CursorVisualState
import com.example.data.DynamicErrorNotice
import com.example.data.FlingParticle
import com.example.data.RuntimeOverlayBus
import com.example.data.TapRippleIndicator
import com.example.data.local.ReminderEntity
import com.example.data.model.ChartBar
import com.example.data.model.CharacterUiTheme
import com.example.data.model.CompanionCharacter
import com.example.data.model.CursorMode
import com.example.data.model.CursorVisualStyle
import com.example.data.model.ExplainCardContent
import com.example.data.model.GeometryFigure
import com.example.data.model.OverlayRuntimeState
import com.example.data.model.TimelineEntry
import com.example.data.model.ToolUseAnimation
import com.example.data.model.WalkthroughStep
import com.example.data.model.uiTheme
import com.example.ui.components.GeneratedImagePreview
import com.example.ui.components.Solid3DModelCanvas
import com.example.ui.components.buildSkydiveRoundedTrianglePath
import com.example.ui.components.resolveSolid3DModelType
import com.example.ui.components.saveImageBytesToGallery
import com.example.ui.components.shareImageBytes
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.OutfitFontFamily
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val HudBg = Color(0xFF0A0F14)
private val HudGlassSurface = Color(0xF00B141D)
private val HudCardInner = Color(0xEB121E2A)
private val HudComicShadow = Color(0xFF03060A)
private val HudComicOuterBorder = Color(0xFF060A10)
private val HudBorder = Color(0xFF283A4E)
private val HudMint = Color(0xFF2DD4BF)
private val HudCursorGreen = Color(0xFF22C55E)
private val HudFrostCyan = Color(0xFF67E8F9)
private val HudEmerald = Color(0xFF10B981)
private val HudSuccess = Color(0xFF22C55E)
private val HudAmber = Color(0xFFF59E0B)
private val HudText = Color(0xFFF8FAFC)
private val HudSubText = Color(0xFFBAC8D8)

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
  animationsPaused: Boolean = false,
  lowRamMode: Boolean = false,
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
  val gazeTarget by RuntimeOverlayBus.gazeTarget.collectAsState()
  val buddyPos by RuntimeOverlayBus.buddyPosition.collectAsState()
  val moodOverride by RuntimeOverlayBus.moodOverride.collectAsState()

  LaunchedEffect(moodOverride?.untilMs) {
    val overrideState = moodOverride ?: return@LaunchedEffect
    val rem = overrideState.untilMs - System.currentTimeMillis()
    if (rem > 0L) {
      delay(rem)
    }
    RuntimeOverlayBus.clearMoodOverride()
  }

  // Strictly background-free transparent buddy + soft elliptical shadow below
  Box(modifier = Modifier.alpha(opacity)) {
    com.example.ui.components.CompanionAvatar(
      character = character,
      size = sizeDp.dp,
      audioAmplitude = audioAmplitude,
      runtimeState = runtimeState,
      toolAnimation = toolAnimation,
      mood = moodOverride?.mood,
      isSnoozeTargeted = isSnoozeTargeted,
      isDizzy = isDizzy,
      showDropShadow = true,
      ledGlowIntensity = if (lowRamMode) ledGlowIntensity * 0.45f else ledGlowIntensity,
      holdProgress = holdProgress,
      wakeBurstTimestamp = wakeBurstTimestamp,
      tapHopTimestamp = tapHopTimestamp,
      gyroTiltX = gyroTiltX,
      gyroTiltY = gyroTiltY,
      gazeTargetX = gazeTarget.xNorm,
      gazeTargetY = gazeTarget.yNorm,
      gazeUpdatedAtMs = gazeTarget.updatedAtMs,
      buddyPosX = buddyPos.xNorm,
      buddyPosY = buddyPos.yNorm,
      animationsPaused = animationsPaused,
      lowRamMode = lowRamMode,
    )
  }
}

/**
 * Top Overlay Pill & Dynamic Error Bar:
 * - Normal state: ONLY shown when `character == CompanionCharacter.SKYDIVE` and `notchPinned == true`.
 *   Renders the ultra-minimal bluish-purple ChatGPT Skydive pill directly under the cloud buddy:
 *   concise 1-word status text + 1 circular stop button.
 * - Error state: morphs into the coral #FB7185 2-word error pill with expandable Copy/Retry details
 *   for any character, auto-dismissing after 4 seconds.
 */
@Composable
fun TopDynamicErrorBar(
  notice: DynamicErrorNotice?,
  onDismiss: () -> Unit,
  onRetry: ((String, Boolean) -> Unit)? = null,
  character: CompanionCharacter = CompanionCharacter.ROAMIE_LED,
  runtimeState: OverlayRuntimeState = OverlayRuntimeState.ACTIVE,
  notchPinned: Boolean = true,
  isBusyOrListening: Boolean = false,
  audioAmplitude: Float = 0f,
  actionSpeedShortLabel: String = "Bal",
  isTypeOpen: Boolean = false,
  isGeminiLiveActive: Boolean = false,
  onTapPill: (() -> Unit)? = null,
  onToggleVoiceOrType: (() -> Unit)? = null,
  onCycleSpeed: (() -> Unit)? = null,
  onStopAction: (() -> Unit)? = null,
) {
  val showSkydivePill = character == CompanionCharacter.SKYDIVE && notchPinned
  if (notice == null && !showSkydivePill) return

  val context = LocalContext.current
  var expanded by remember(notice?.createdAtMs) { mutableStateOf(false) }

  LaunchedEffect(notice?.createdAtMs, expanded) {
    if (notice != null && !expanded) {
      delay(4000L)
      onDismiss()
    }
  }

  Column(
    horizontalAlignment = Alignment.CenterHorizontally,
    modifier =
      Modifier.widthIn(min = 156.dp, max = 316.dp)
        .pointerInput(notice?.createdAtMs) {
          detectVerticalDragGestures { _, dragAmount ->
            if (dragAmount < -14f && notice != null) {
              if (expanded) expanded = false else onDismiss()
            }
          }
        }
        .animateContentSize(spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessMedium)),
  ) {
    if (notice != null) {
      Box(
        contentAlignment = Alignment.Center,
        modifier =
          Modifier.minimumInteractiveComponentSize()
            .testTag("top_dynamic_error_pill")
            .clickable { expanded = !expanded },
      ) {
        Box(
          modifier =
            Modifier.padding(end = 3.dp, bottom = 3.dp)
              .width(156.dp)
              .height(36.dp)
              .offset(x = 3.dp, y = 3.dp)
              .background(HudComicShadow, RoundedCornerShape(999.dp))
        )
        Surface(
          shape = RoundedCornerShape(999.dp),
          color = Color(0xF5111824),
          contentColor = HudText,
          border = BorderStroke(1.5.dp, Color(0xFFFB7185)),
          modifier = Modifier.padding(end = 3.dp, bottom = 3.dp).height(36.dp),
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(7.dp),
          ) {
            Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(Color(0xFFFB7185)))
            Text(
              text = notice.shortTitle,
              fontFamily = OutfitFontFamily,
              color = HudText,
              fontSize = 12.sp,
              fontWeight = FontWeight.Bold,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
            Icon(
              imageVector = if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
              contentDescription = if (expanded) "Collapse error details" else "Inspect error details",
              tint = HudSubText,
              modifier = Modifier.size(15.dp),
            )
          }
        }
      }

      AnimatedVisibility(
        visible = expanded,
        enter = fadeIn(tween(150)) + expandVertically(),
        exit = fadeOut(tween(120)) + shrinkVertically(),
      ) {
        ComicCardShell(
          borderColor = Color(0xFFFB7185),
          cornerRadius = 16.dp,
          modifier = Modifier.padding(top = 4.dp).fillMaxWidth().testTag("top_dynamic_error_dropdown"),
        ) {
          Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              Icon(
                imageVector = Icons.Default.ErrorOutline,
                contentDescription = null,
                tint = Color(0xFFFB7185),
                modifier = Modifier.size(16.dp),
              )
              Text(
                text = notice.shortTitle,
                fontFamily = OutfitFontFamily,
                color = HudText,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f),
              )
              IconButton(
                onClick = onDismiss,
                modifier = Modifier.minimumInteractiveComponentSize(),
              ) {
                Icon(
                  imageVector = Icons.Default.Close,
                  contentDescription = "Dismiss error",
                  tint = HudSubText,
                  modifier = Modifier.size(16.dp),
                )
              }
            }

            Text(
              text = notice.details,
              fontFamily = JetBrainsMonoFontFamily,
              color = HudSubText,
              fontSize = 11.sp,
              lineHeight = 15.sp,
              maxLines = 5,
              overflow = TextOverflow.Ellipsis,
            )

            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              OutlinedButton(
                onClick = {
                  val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                  cm?.setPrimaryClip(ClipData.newPlainText("Roamies Error", notice.details))
                  Toast.makeText(context, "Copied details", Toast.LENGTH_SHORT).show()
                },
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                border = BorderStroke(1.5.dp, HudBorder),
                modifier = Modifier.weight(1f).heightIn(min = 48.dp),
              ) {
                Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(14.dp), tint = HudFrostCyan)
                Spacer(Modifier.size(4.dp))
                Text("Copy", fontSize = 11.sp, color = HudText)
              }

              if (!notice.retryPrompt.isNullOrBlank() && onRetry != null) {
                Button(
                  onClick = {
                    val prompt = notice.retryPrompt
                    val withScreen = notice.includeScreenOnRetry
                    onDismiss()
                    onRetry(prompt, withScreen)
                  },
                  contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                  colors = ButtonDefaults.buttonColors(containerColor = HudMint, contentColor = HudBg),
                  modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                ) {
                  Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(14.dp))
                  Spacer(Modifier.size(4.dp))
                  Text("Retry", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
              }
            }
          }
        }
      }
    } else if (showSkydivePill) {
      // Ultra-minimal ChatGPT Skydive pill: clean status text + single circular stop button
      val statusLabel =
        when (runtimeState) {
          OverlayRuntimeState.LISTENING -> "Listening"
          OverlayRuntimeState.THINKING -> "Thinking"
          OverlayRuntimeState.ACTING -> "Working"
          OverlayRuntimeState.GUIDING -> "Guiding"
          else -> if (audioAmplitude > 0.14f) "Speaking" else if (isGeminiLiveActive) "Live" else "Listening"
        }
      val pillBrush =
        Brush.horizontalGradient(
          colors = listOf(Color(0xEB10162E), Color(0xEB191E44), Color(0xEB221948))
        )
      val borderBrush =
        Brush.horizontalGradient(
          colors =
            if (isBusyOrListening || isGeminiLiveActive) {
              listOf(Color(0xFF93C5FD), Color(0xFF818CF8), Color(0xFFC084FC))
            } else {
              listOf(Color(0xFF93C5FD).copy(alpha = 0.72f), Color(0xFFA5B4FC).copy(alpha = 0.78f), Color(0xFFC4B5FD).copy(alpha = 0.68f))
            }
        )

      Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier =
          Modifier.testTag("skydive_top_pin_notch")
            .clip(RoundedCornerShape(999.dp))
            .background(pillBrush)
            .border(1.2.dp, borderBrush, RoundedCornerShape(999.dp))
            .padding(start = 14.dp, end = 2.dp),
      ) {
        Box(
          contentAlignment = Alignment.Center,
          modifier =
            Modifier.minimumInteractiveComponentSize()
              .clip(RoundedCornerShape(999.dp))
              .clickable { onTapPill?.invoke() ?: onToggleVoiceOrType?.invoke() }
              .padding(end = 6.dp)
              .testTag("skydive_pill_status"),
        ) {
          Text(
            text = statusLabel,
            fontFamily = OutfitFontFamily,
            color = Color(0xFFF8FAFC),
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
          )
        }

        // Single circular Stop button (matches ChatGPT Skydive reference pill)
        Box(
          contentAlignment = Alignment.Center,
          modifier =
            Modifier.minimumInteractiveComponentSize()
              .clip(CircleShape)
              .clickable { onStopAction?.invoke() }
              .testTag("notch_stop_button"),
        ) {
          Box(
            contentAlignment = Alignment.Center,
            modifier =
              Modifier.size(20.dp)
                .clip(CircleShape)
                .background(
                  if (isBusyOrListening || audioAmplitude > 0.14f) Color(0xFFFFFFFF)
                  else Color(0xFFE0E7FF)
                ),
          ) {
            Box(
              modifier =
                Modifier.size(6.5.dp)
                  .clip(RoundedCornerShape(1.5.dp))
                  .background(Color(0xFF0F172A))
            )
          }
        }
      }
    }
  }
}

/**
 * 2.5D Comic-style container with crisp 2dp border, 5dp solid offset drop shadow (#03060A),
 * subtle iOS liquid glass top specular sheen, optional downward comic speech tail, and
 * guaranteed high-contrast HudText contentColor.
 */
@Composable
fun ComicCardShell(
  modifier: Modifier = Modifier,
  borderColor: Color = HudCursorGreen,
  surfaceColor: Color = HudGlassSurface,
  cornerRadius: Dp = 18.dp,
  showBottomTail: Boolean = false,
  content: @Composable ColumnScope.() -> Unit,
) {
  val isMinimal = com.example.ui.theme.LocalMinimalSkydiveStyle.current
  Column(
    horizontalAlignment = Alignment.CenterHorizontally,
    modifier = modifier.animateContentSize(spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessMediumLow)),
  ) {
    Box(
      modifier =
        Modifier.fillMaxWidth()
          .then(if (isMinimal) Modifier else Modifier.padding(end = 3.dp, bottom = 3.dp))
    ) {
      if (!isMinimal) {
        Box(
          modifier =
            Modifier.matchParentSize()
              .offset(x = 3.dp, y = 3.dp)
              .background(HudComicShadow, RoundedCornerShape(cornerRadius))
        )
      }
      Surface(
        shape = RoundedCornerShape(cornerRadius),
        color = surfaceColor,
        contentColor = HudText,
        border = BorderStroke(if (isMinimal) 1.dp else 1.5.dp, borderColor.copy(alpha = if (isMinimal) 0.55f else 1f)),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(content = content)
      }
    }

    if (showBottomTail && !isMinimal) {
      Canvas(modifier = Modifier.width(24.dp).height(11.dp).offset(y = (-5).dp)) {
        val shadowPath =
          Path().apply {
            moveTo(4f, 0f)
            lineTo(size.width / 2f + 3f, size.height)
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
        drawPath(tailPath, surfaceColor)
        drawLine(borderColor, Offset(2f, 0f), Offset(size.width / 2f, size.height - 2f), strokeWidth = 1.5.dp.toPx(), cap = StrokeCap.Round)
        drawLine(borderColor, Offset(size.width - 2f, 0f), Offset(size.width / 2f, size.height - 2f), strokeWidth = 1.5.dp.toPx(), cap = StrokeCap.Round)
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
      contentColor = if (isHighlighted) HudBg else HudText,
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
  character: CompanionCharacter = CompanionCharacter.ROAMIE_LED,
) {
  val theme = character.uiTheme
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
    // 1. Render glowing character-themed fling trail particles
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
              colors =
                listOf(
                  Color.White.copy(alpha = alpha),
                  theme.accentSecondary.copy(alpha = alpha * 0.85f),
                  theme.cursorAura.copy(alpha = alpha * 0.35f),
                  Color.Transparent,
                ),
              center = Offset(px, py),
              radius = r * 2.2f,
            ),
          radius = r * 2.2f,
          center = Offset(px, py),
        )
        drawCircle(
          color = theme.cursorHighlight.copy(alpha = alpha * 0.95f),
          radius = r * 0.65f,
          center = Offset(px, py),
        )
      }
    }

    // 2. Render Character-Themed Multi-Mode Cursor
    if (cursorState.visible) {
      val cx = (animX.value.coerceIn(10f, 990f) / 1000f) * size.width
      val cy = (animY.value.coerceIn(10f, 990f) / 1000f) * size.height
      val unit = with(density) { 1.dp.toPx() }

      // Expanding character-themed tap ripple on tap execution
      if (tapRippleProgress.value < 1f) {
        val rt = tapRippleProgress.value
        val rippleR = (10f + rt * 32f) * unit
        val rAlpha = (1f - rt).coerceIn(0f, 1f)
        drawCircle(
          color = theme.cursorAura.copy(alpha = rAlpha * 0.85f),
          radius = rippleR,
          center = Offset(cx, cy),
          style = Stroke(width = 3.2f * unit),
        )
        drawCircle(
          color = theme.cursorHighlight.copy(alpha = rAlpha * 0.92f),
          radius = rippleR * 0.65f,
          center = Offset(cx, cy),
          style = Stroke(width = 2.0f * unit),
        )
      }

      when (cursorState.mode) {
        CursorMode.POINTER -> drawThemedPointerCursor(cx, cy, unit, theme)
        CursorMode.THINKING_SCAN -> {
          drawThemedPointerCursor(cx, cy, unit, theme)
          val ringCx = cx + 22f * unit
          val ringCy = cy + 16f * unit
          val ringR = 8.5f * unit
          drawCircle(
            color = theme.cursorOutline.copy(alpha = 0.85f),
            radius = ringR,
            center = Offset(ringCx + 1.5f * unit, ringCy + 1.5f * unit),
            style = Stroke(width = 3.5f * unit),
          )
          drawArc(
            color = theme.cursorAura,
            startAngle = modeSpin,
            sweepAngle = 210f,
            useCenter = false,
            topLeft = Offset(ringCx - ringR, ringCy - ringR),
            size = Size(ringR * 2f, ringR * 2f),
            style = Stroke(width = 3.0f * unit, cap = StrokeCap.Round),
          )
          drawArc(
            color = theme.cursorHighlight,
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
          drawScrollGrabCursor(cx, cy + offsetDir, unit, theme)
        }
        CursorMode.TYPE_TEXT -> {
          drawIBeamCursor(cx, cy, unit, blinkOn = modeOscillation > -0.25f, theme = theme)
        }
        CursorMode.HIGHLIGHT_RING -> {
          val pulseR = (26f + modeOscillation * 4f) * unit
          drawCircle(
            color = theme.cursorOutline.copy(alpha = 0.65f),
            radius = pulseR,
            center = Offset(cx + 2f * unit, cy + 2f * unit),
            style = Stroke(width = 5f * unit),
          )
          drawCircle(
            color = theme.cursorAura,
            radius = pulseR,
            center = Offset(cx, cy),
            style = Stroke(width = 3.5f * unit),
          )
          drawCircle(
            color = theme.cursorHighlight,
            radius = pulseR * 0.72f,
            center = Offset(cx, cy),
            style = Stroke(width = 1.8f * unit),
          )
          drawThemedPointerCursor(cx + 8f * unit, cy + 8f * unit, unit * 0.86f, theme)
        }
      }
    }
  }
}

private fun DrawScope.drawThemedPointerCursor(
  tipX: Float,
  tipY: Float,
  unit: Float,
  theme: CharacterUiTheme,
) {
  when (theme.cursorStyle) {
    CursorVisualStyle.CLASSIC_ARROW -> drawGreenBlackWhiteArrowCursor(tipX, tipY, unit)
    CursorVisualStyle.SKYDIVE_ROUNDED_TRIANGLE -> drawSkydivePointerCursor(tipX, tipY, unit, theme)
    CursorVisualStyle.TECH_SHARP_ARROW -> drawStyledArrowCursor(tipX, tipY, unit, theme, sharp = true)
    CursorVisualStyle.APERTURE_ARROW -> {
      drawStyledArrowCursor(tipX, tipY, unit, theme, sharp = false)
      drawCircle(
        color = theme.cursorHighlight,
        radius = 2.6f * unit,
        center = Offset(tipX + 7.5f * unit, tipY + 11.5f * unit),
      )
    }
    CursorVisualStyle.SOFT_ROUNDED_ARROW -> drawStyledArrowCursor(tipX, tipY, unit, theme, sharp = false)
  }
}

/**
 * Exact 1:1 ChatGPT Skydive cursor matching the chunky rounded triangular pointer
 * sitting inside the Skydive cloud badge (deep navy -> royal indigo gradient + icy-white rim + purple aura).
 */
private fun DrawScope.drawSkydivePointerCursor(
  tipX: Float,
  tipY: Float,
  unit: Float,
  theme: CharacterUiTheme,
) {
  val sizePx = 30f * unit
  val path = buildSkydiveRoundedTrianglePath(tip = Offset(tipX, tipY), sizePx = sizePx, anchorAtCenter = false)
  // Soft purple-blue outer aura glow
  drawPath(
    path = path,
    color = theme.cursorAura.copy(alpha = 0.45f),
    style = Stroke(width = 7.5f * unit, join = StrokeJoin.Round, cap = StrokeCap.Round),
  )
  // Crisp icy-white/sky-blue rim (visible on both dark and light screens, matches Image 2 cursor)
  drawPath(
    path = path,
    color = theme.cursorOutline,
    style = Stroke(width = 3.8f * unit, join = StrokeJoin.Round, cap = StrokeCap.Round),
  )
  // Deep navy -> indigo-violet gradient fill (matches Image 1 inner glyph)
  drawPath(
    path = path,
    brush =
      Brush.linearGradient(
        colors = listOf(theme.cursorFill, theme.cursorFillEnd, theme.cursorAura),
        start = Offset(tipX, tipY),
        end = Offset(tipX + sizePx * 0.85f, tipY + sizePx * 0.85f),
      ),
  )
  // Subtle specular sky-blue glint near tip
  drawPath(
    path = path,
    brush =
      Brush.linearGradient(
        colors = listOf(theme.cursorHighlight.copy(alpha = 0.85f), Color.Transparent),
        start = Offset(tipX, tipY),
        end = Offset(tipX + sizePx * 0.55f, tipY + sizePx * 0.55f),
      ),
    style = Stroke(width = 1.4f * unit, join = StrokeJoin.Round),
  )
}

private fun DrawScope.drawStyledArrowCursor(
  tipX: Float,
  tipY: Float,
  unit: Float,
  theme: CharacterUiTheme,
  sharp: Boolean,
) {
  fun buildPath(ox: Float, oy: Float): Path =
    Path().apply {
      moveTo(ox, oy)
      if (sharp) {
        lineTo(ox + 2f * unit, oy + 26f * unit)
        lineTo(ox + 8.5f * unit, oy + 19f * unit)
        lineTo(ox + 15f * unit, oy + 29f * unit)
        lineTo(ox + 18.5f * unit, oy + 27f * unit)
        lineTo(ox + 12f * unit, oy + 17f * unit)
        lineTo(ox + 21f * unit, oy + 15.5f * unit)
      } else {
        lineTo(ox, oy + 25f * unit)
        lineTo(ox + 6.5f * unit, oy + 19.5f * unit)
        lineTo(ox + 12f * unit, oy + 30f * unit)
        lineTo(ox + 16.5f * unit, oy + 28f * unit)
        lineTo(ox + 11f * unit, oy + 17.5f * unit)
        lineTo(ox + 20f * unit, oy + 16.8f * unit)
      }
      close()
    }
  val path = buildPath(tipX, tipY)
  drawPath(buildPath(tipX + 3f * unit, tipY + 3f * unit), Color.Black.copy(alpha = 0.65f))
  drawPath(path = path, color = theme.cursorAura.copy(alpha = 0.36f), style = Stroke(width = 6.5f * unit, join = StrokeJoin.Round))
  drawPath(path = path, color = theme.cursorOutline, style = Stroke(width = 3.8f * unit, join = StrokeJoin.Round))
  drawPath(
    path = path,
    brush =
      Brush.linearGradient(
        colors = listOf(theme.cursorFill, theme.cursorFillEnd),
        start = Offset(tipX, tipY),
        end = Offset(tipX + 20f * unit, tipY + 26f * unit),
      ),
  )
  drawLine(
    color = theme.cursorHighlight,
    start = Offset(tipX + 2.2f * unit, tipY + 3.2f * unit),
    end = Offset(tipX + 2.2f * unit, tipY + 20f * unit),
    strokeWidth = 1.9f * unit,
    cap = StrokeCap.Round,
  )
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

private fun DrawScope.drawScrollGrabCursor(cx: Float, cy: Float, unit: Float, theme: CharacterUiTheme) {
  val shadowOff = 3f * unit
  val r = 15f * unit
  drawCircle(color = Color.Black.copy(alpha = 0.65f), radius = r, center = Offset(cx + shadowOff, cy + shadowOff))
  drawCircle(color = theme.cursorOutline, radius = r, center = Offset(cx, cy), style = Stroke(width = 4f * unit))
  drawCircle(
    brush = Brush.linearGradient(listOf(theme.cursorFill, theme.cursorFillEnd)),
    radius = r - 1.5f * unit,
    center = Offset(cx, cy),
  )
  drawCircle(color = theme.cursorHighlight, radius = r - 3.2f * unit, center = Offset(cx, cy), style = Stroke(width = 1.6f * unit))

  val arrowSpan = 6f * unit
  drawLine(theme.cursorOutline.copy(alpha = 0.7f), Offset(cx, cy - 8f * unit), Offset(cx, cy + 8f * unit), strokeWidth = 3f * unit, cap = StrokeCap.Round)
  drawLine(Color.White, Offset(cx - arrowSpan, cy - 4f * unit), Offset(cx, cy - 9f * unit), strokeWidth = 2.4f * unit, cap = StrokeCap.Round)
  drawLine(Color.White, Offset(cx + arrowSpan, cy - 4f * unit), Offset(cx, cy - 9f * unit), strokeWidth = 2.4f * unit, cap = StrokeCap.Round)
  drawLine(Color.White, Offset(cx - arrowSpan, cy + 4f * unit), Offset(cx, cy + 9f * unit), strokeWidth = 2.4f * unit, cap = StrokeCap.Round)
  drawLine(Color.White, Offset(cx + arrowSpan, cy + 4f * unit), Offset(cx, cy + 9f * unit), strokeWidth = 2.4f * unit, cap = StrokeCap.Round)
}

private fun DrawScope.drawIBeamCursor(
  cx: Float,
  cy: Float,
  unit: Float,
  blinkOn: Boolean,
  theme: CharacterUiTheme,
) {
  val halfH = 14f * unit
  val serifs = 5.5f * unit
  val strokeCol = if (blinkOn) Color.White else theme.accentSecondary
  drawLine(Color.Black.copy(alpha = 0.7f), Offset(cx + 2f * unit, cy - halfH + 2f * unit), Offset(cx + 2f * unit, cy + halfH + 2f * unit), strokeWidth = 5f * unit, cap = StrokeCap.Round)
  drawLine(theme.cursorOutline, Offset(cx, cy - halfH), Offset(cx, cy + halfH), strokeWidth = 5f * unit, cap = StrokeCap.Round)
  drawLine(theme.cursorOutline, Offset(cx - serifs, cy - halfH), Offset(cx + serifs, cy - halfH), strokeWidth = 4.5f * unit, cap = StrokeCap.Round)
  drawLine(theme.cursorOutline, Offset(cx - serifs, cy + halfH), Offset(cx + serifs, cy + halfH), strokeWidth = 4.5f * unit, cap = StrokeCap.Round)
  drawLine(theme.cursorAura, Offset(cx, cy - halfH), Offset(cx, cy + halfH), strokeWidth = 3.2f * unit, cap = StrokeCap.Round)
  drawLine(strokeCol, Offset(cx - serifs, cy - halfH), Offset(cx + serifs, cy - halfH), strokeWidth = 2.2f * unit, cap = StrokeCap.Round)
  drawLine(strokeCol, Offset(cx - serifs, cy + halfH), Offset(cx + serifs, cy + halfH), strokeWidth = 2.2f * unit, cap = StrokeCap.Round)
  drawLine(strokeCol, Offset(cx, cy - halfH + 2f * unit), Offset(cx, cy + halfH - 2f * unit), strokeWidth = 1.6f * unit, cap = StrokeCap.Round)
}

@Composable
fun GuidanceAndFeedbackOverlay(
  steps: List<WalkthroughStep>,
  currentIndex: Int,
  tapRipple: TapRippleIndicator?,
  character: CompanionCharacter = CompanionCharacter.ROAMIE_LED,
) {
  val theme = character.uiTheme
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
          color = theme.accentBorder.copy(alpha = (1f - sonarWave) * 0.48f),
          radius = waveRadius,
          center = Offset(cx, cy),
          style = Stroke(width = with(density) { 2.5.dp.toPx() }),
        )

        val topAnchorY = with(density) { 120.dp.toPx() }
        if (cy > topAnchorY + baseRadius * 1.4f) {
          drawLine(
            brush = Brush.verticalGradient(listOf(theme.accentSecondary.copy(alpha = 0.85f), theme.accentBorder.copy(alpha = 0.25f))),
            start = Offset(size.width / 2f, topAnchorY),
            end = Offset(cx, cy - radius * 0.95f),
            strokeWidth = with(density) { 2.5.dp.toPx() },
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(14f, 10f), -rotateAngle * 0.4f),
          )
        }

        drawCircle(
          brush =
            Brush.radialGradient(
              colors = listOf(theme.accentBorder.copy(alpha = 0.28f), theme.accentSecondary.copy(alpha = 0.10f), Color.Transparent),
              center = Offset(cx, cy),
              radius = radius * 1.55f,
            ),
          radius = radius * 1.55f,
          center = Offset(cx, cy),
        )

        val outerR = radius * 1.24f
        drawArc(
          color = theme.accentSecondary.copy(alpha = 0.85f),
          startAngle = rotateAngle,
          sweepAngle = 72f,
          useCenter = false,
          topLeft = Offset(cx - outerR, cy - outerR),
          size = Size(outerR * 2f, outerR * 2f),
          style = Stroke(width = with(density) { 2.5.dp.toPx() }, cap = StrokeCap.Round),
        )
        drawArc(
          color = theme.accentSecondary.copy(alpha = 0.85f),
          startAngle = rotateAngle + 180f,
          sweepAngle = 72f,
          useCenter = false,
          topLeft = Offset(cx - outerR, cy - outerR),
          size = Size(outerR * 2f, outerR * 2f),
          style = Stroke(width = with(density) { 2.5.dp.toPx() }, cap = StrokeCap.Round),
        )

        drawCircle(
          color = theme.accentBorder,
          radius = radius,
          center = Offset(cx, cy),
          style = Stroke(width = with(density) { 3.5.dp.toPx() }),
        )
        drawCircle(
          color = theme.cursorHighlight,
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
          color = theme.accentBorder.copy(alpha = (1f - sonarWave) * 0.55f),
          radius = r1,
          center = Offset(rx, ry),
          style = Stroke(width = with(density) { 3.dp.toPx() }),
        )
        drawCircle(
          color = theme.cursorHighlight.copy(alpha = (1f - ((sonarWave + 0.5f) % 1f)) * 0.55f),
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
          borderColor = theme.accentBorder,
          surfaceColor = theme.cardSurface,
          cornerRadius = 16.dp,
          showBottomTail = true,
          modifier = Modifier.widthIn(max = 320.dp),
        ) {
          Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
            Text(
              text = "Step ${currentIndex + 1} of ${steps.size} • ${step.title}",
              fontFamily = OutfitFontFamily,
              color = theme.accentSecondary,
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
          color = theme.pillSurface,
          contentColor = HudText,
          border = BorderStroke(2.dp, theme.accentBorder),
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(theme.accentBorder))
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
  opacity: Float,
  character: CompanionCharacter = CompanionCharacter.ROAMIE_LED,
  onCommitVoice: () -> Unit,
  onCancelVoice: () -> Unit,
  onSendText: (String) -> Unit,
  onSwitchToVoice: () -> Unit,
  onCloseTextInput: () -> Unit,
  onNextStep: () -> Unit,
  onClearAllDrawings: () -> Unit,
  onDismissNudge: () -> Unit,
  onDragCardDelta: (Float, Float) -> Unit,
  onAskAboutImage: (() -> Unit)? = null,
  onOpenUrl: ((String) -> Unit)? = null,
) {
  val theme = character.uiTheme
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
        theme = theme,
        onCancel = onCancelVoice,
        onCommit = onCommitVoice,
      )
    }

    if (activeNudge != null) {
      ComicCardShell(
        borderColor = theme.accentBorder,
        surfaceColor = theme.cardSurface,
        cornerRadius = 16.dp,
        showBottomTail = true,
      ) {
        Row(
          modifier = Modifier.padding(12.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = if (character == CompanionCharacter.SKYDIVE) "SKYDIVE NUDGE" else "ROAMIES NUDGE",
              fontFamily = OutfitFontFamily,
              color = theme.accentSecondary,
              fontSize = 11.sp,
              fontWeight = FontWeight.Bold,
            )
            Text(text = activeNudge.title, color = HudText, fontSize = 13.sp)
          }
          OutlinedButton(
            onClick = onDismissNudge,
            border = BorderStroke(1.5.dp, theme.accentBorder),
          ) {
            Text("Got it", color = HudText, fontSize = 12.sp)
          }
        }
      }
    }

    // Minimal frosted Liquid Glass Type pill (opened via 3.0s Static Hold or menu)
    if (showTextInput) {
      ComicCardShell(
        borderColor = theme.accentBorder,
        surfaceColor = theme.cardSurface,
        cornerRadius = 999.dp,
      ) {
        Row(
          modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          OutlinedTextField(
            value = typedQuery,
            onValueChange = { typedQuery = it },
            placeholder = { Text(theme.askPlaceholder, color = HudSubText, fontSize = 13.sp) },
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
            Icon(Icons.Default.Mic, contentDescription = "Switch to voice", tint = theme.accentSecondary)
          }
          IconButton(
            onClick = {
              if (typedQuery.isNotBlank()) {
                onSendText(typedQuery.trim())
                typedQuery = ""
              }
            }
          ) {
            Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Send", tint = theme.accentBorder)
          }
          IconButton(onClick = onCloseTextInput) {
            Icon(Icons.Default.Close, contentDescription = "Close Type bar", tint = HudSubText)
          }
        }
      }
    }

    if (walkthroughSteps.isNotEmpty()) {
      ComicCardShell(
        borderColor = theme.accentBorder,
        surfaceColor = theme.cardSurface,
        cornerRadius = 16.dp,
      ) {
        Row(
          modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(
            text = "Step ${walkthroughIndex + 1} of ${walkthroughSteps.size}",
            fontFamily = JetBrainsMonoFontFamily,
            color = theme.accentSecondary,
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
              colors = ButtonDefaults.buttonColors(containerColor = theme.accentBorder),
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
          character = character,
          onClear = onClearAllDrawings,
          onDragDelta = onDragCardDelta,
          onAskAboutImage = onAskAboutImage,
          onOpenUrl = onOpenUrl,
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
  theme: CharacterUiTheme = CompanionCharacter.ROAMIE_LED.uiTheme,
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
    borderColor = theme.accentBorder,
    surfaceColor = theme.cardSurface,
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
            brush = Brush.verticalGradient(listOf(theme.accentSecondary, theme.accentBorder)),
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
          color = theme.accentSecondary,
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
        modifier = Modifier.testTag("whisper_flow_cancel_button"),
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
        color = theme.accentBorder,
        contentColor = HudBg,
        modifier = Modifier.size(48.dp).testTag("whisper_flow_commit_button"),
      ) {
        Box(contentAlignment = Alignment.Center) {
          Icon(
            imageVector = Icons.Default.ArrowUpward,
            contentDescription = "Send voice input now",
            tint = HudBg,
            modifier = Modifier.size(20.dp),
          )
        }
      }
    }
  }
}

@Composable
fun ExplainFloatingCard(
  card: ExplainCardContent,
  character: CompanionCharacter = CompanionCharacter.ROAMIE_LED,
  onClear: () -> Unit,
  onDragDelta: (Float, Float) -> Unit,
  onAskAboutImage: (() -> Unit)? = null,
  onOpenUrl: ((String) -> Unit)? = null,
) {
  val theme = character.uiTheme
  val checklistStates = remember(card.title) { mutableStateMapOf<Int, Boolean>() }
  var selectedQuizIdx by remember(card.title) { mutableStateOf<Int?>(null) }
  var showFullDetails by remember(card.title, card.summary) { mutableStateOf(false) }

  val resolved3d = remember(card.model3dShape) { resolveSolid3DModelType(card.model3dShape) }
  val headerBadge =
    remember(card, resolved3d, character) {
      card.statusBadge?.takeIf { it.isNotBlank() }
        ?: when {
          !card.savedScreenshotBase64.isNullOrBlank() -> "Saved"
          !card.generatedImageBase64.isNullOrBlank() -> "Image"
          resolved3d != null -> resolved3d.label
          !card.webSourceUrl.isNullOrBlank() -> "Web"
          card.mathSteps.isNotEmpty() -> "Math"
          !card.quizQuestion.isNullOrBlank() -> "Quiz"
          card.chartBars.isNotEmpty() -> "Chart"
          card.diagramNodes.isNotEmpty() -> "Flow"
          card.tableRows.isNotEmpty() -> "Table"
          else -> character.displayName
        }
    }

  ComicCardShell(
    borderColor = theme.accentBorder,
    surfaceColor = theme.cardSurface,
    cornerRadius = 18.dp,
    showBottomTail = true,
    modifier =
      Modifier.widthIn(max = 330.dp)
        .heightIn(max = 420.dp)
        .pointerInput(Unit) {
          detectDragGestures { change, dragAmount ->
            change.consume()
            onDragDelta(dragAmount.x, dragAmount.y)
          }
        },
  ) {
    Column(modifier = Modifier.padding(12.dp)) {
      // Zone 1: Unified Header + Status Badge + Clear Control
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
          Text(
            text = card.title,
            fontFamily = OutfitFontFamily,
            color = theme.accentSecondary,
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
          )
          Surface(
            shape = RoundedCornerShape(999.dp),
            color = theme.cardInner,
            border = BorderStroke(1.dp, theme.accentBorder.copy(alpha = 0.45f)),
          ) {
            Text(
              text = headerBadge,
              fontFamily = JetBrainsMonoFontFamily,
              color = theme.accentBorder,
              fontSize = 10.sp,
              fontWeight = FontWeight.Bold,
              modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
            )
          }
        }
        Surface(
          onClick = onClear,
          shape = RoundedCornerShape(999.dp),
          color = theme.cardInner,
          border = BorderStroke(1.5.dp, theme.accentBorder.copy(alpha = 0.7f)),
          modifier = Modifier.minimumInteractiveComponentSize(),
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
          ) {
            Icon(
              Icons.Default.LayersClear,
              contentDescription = "Clear card",
              tint = theme.accentSecondary,
              modifier = Modifier.size(14.dp),
            )
            Text("Clear", color = HudText, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
          }
        }
      }

      HorizontalDivider(color = theme.accentBorder.copy(alpha = 0.25f), modifier = Modifier.padding(vertical = 6.dp))

      // Zone 2 & Zone 3: Scrollable Visual Slot + Concise In-Card Output Text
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

        if (!card.savedScreenshotBase64.isNullOrBlank()) {
          ScreenshotCardPreview(
            base64Thumbnail = card.savedScreenshotBase64,
            savedLocationLabel = card.savedScreenshotLabel ?: "Pictures/Roamies",
            onAskAboutImage = onAskAboutImage,
            onClear = onClear,
          )
        }

        if (!card.webSourceUrl.isNullOrBlank()) {
          WebSourceCardBlock(
            url = card.webSourceUrl,
            domain = card.webSourceDomain ?: card.webSourceUrl,
            snapshotBase64 = card.webSourceSnapshotBase64,
            onOpenUrl = onOpenUrl,
          )
        }

        if (resolved3d != null) {
          Solid3DModelCanvas(
            modelType = resolved3d,
            rawShapeHint = card.model3dShape,
            barsData = card.chartBars,
            sourceDomain = card.webSourceDomain,
            onSourceClick =
              if (!card.webSourceUrl.isNullOrBlank() && onOpenUrl != null) {
                { onOpenUrl(card.webSourceUrl) }
              } else null,
          )
        }

        if (card.diagramNodes.isNotEmpty()) {
          FlowDiagramCanvas(nodes = card.diagramNodes)
        }

        if (card.chartBars.isNotEmpty() && resolved3d == null) {
          BarChartCanvas(bars = card.chartBars)
        }

        if (card.geometry != null) {
          GeometryFigureCanvas(figure = card.geometry)
        }

        if (card.timelineItems.isNotEmpty()) {
          TimelineRenderer(items = card.timelineItems)
        }

        if (card.mathSteps.isNotEmpty()) {
          Column(
            modifier =
              Modifier.fillMaxWidth()
                .background(theme.cardInner, RoundedCornerShape(10.dp))
                .border(1.5.dp, theme.accentBorder.copy(alpha = 0.45f), RoundedCornerShape(10.dp))
                .padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            Text(
              text = "Worked Steps",
              fontFamily = OutfitFontFamily,
              color = theme.accentSecondary,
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

        if (card.tableHeaders.isNotEmpty() || card.tableRows.isNotEmpty()) {
          Column(
            modifier =
              Modifier.fillMaxWidth()
                .background(theme.cardInner, RoundedCornerShape(8.dp))
                .border(1.5.dp, theme.accentBorder.copy(alpha = 0.35f), RoundedCornerShape(8.dp))
                .padding(6.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
          ) {
            if (card.tableHeaders.isNotEmpty()) {
              Row(modifier = Modifier.fillMaxWidth()) {
                card.tableHeaders.forEach { h ->
                  Text(
                    text = h,
                    fontFamily = OutfitFontFamily,
                    color = theme.accentSecondary,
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
                    .heightIn(min = 48.dp)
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

        if (!card.quizQuestion.isNullOrBlank() && card.quizOptions.isNotEmpty()) {
          Column(
            modifier =
              Modifier.fillMaxWidth()
                .background(theme.cardInner, RoundedCornerShape(10.dp))
                .border(1.5.dp, theme.accentBorder.copy(alpha = 0.4f), RoundedCornerShape(10.dp))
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
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable { selectedQuizIdx = idx },
              ) {
                Text(
                  text = opt,
                  color = HudText,
                  fontSize = 12.sp,
                  modifier = Modifier.padding(horizontal = 10.dp, vertical = 12.dp),
                )
              }
            }
            if (selectedQuizIdx != null && !card.quizExplanation.isNullOrBlank()) {
              Text(text = card.quizExplanation, color = theme.accentSecondary, fontSize = 11.sp)
            }
          }
        }

        // Zone 3: Concise In-Card Output Text + Expandable More Chip
        if (card.summary.isNotBlank()) {
          Text(text = card.summary, color = HudText, fontSize = 13.sp, lineHeight = 18.sp)
        }

        val visibleBullets = if (showFullDetails) card.bullets else card.bullets.take(4)
        if (visibleBullets.isNotEmpty()) {
          visibleBullets.forEach { bullet ->
            Text(text = "• $bullet", color = HudSubText, fontSize = 12.sp, lineHeight = 17.sp)
          }
        }

        val hasExtraDetails = !card.fullDetails.isNullOrBlank() || card.bullets.size > 4
        if (hasExtraDetails) {
          AnimatedVisibility(visible = showFullDetails && !card.fullDetails.isNullOrBlank()) {
            Text(
              text = card.fullDetails.orEmpty(),
              color = HudSubText,
              fontSize = 11.5.sp,
              lineHeight = 16.sp,
              modifier =
                Modifier.fillMaxWidth()
                  .background(theme.cardInner, RoundedCornerShape(10.dp))
                  .border(1.dp, HudBorder, RoundedCornerShape(10.dp))
                  .padding(8.dp),
            )
          }
          Surface(
            onClick = { showFullDetails = !showFullDetails },
            shape = RoundedCornerShape(999.dp),
            color = theme.cardInner,
            border = BorderStroke(1.dp, HudBorder),
            modifier = Modifier.minimumInteractiveComponentSize(),
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
              Text(
                text = if (showFullDetails) "Less" else "More",
                color = theme.accentSecondary,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
              )
              Icon(
                imageVector = if (showFullDetails) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                contentDescription = if (showFullDetails) "Show less" else "Show more details",
                tint = theme.accentSecondary,
                modifier = Modifier.size(14.dp),
              )
            }
          }
        }
      }
    }
  }
}

@Composable
private fun WebSourceCardBlock(
  url: String,
  domain: String,
  snapshotBase64: String?,
  onOpenUrl: ((String) -> Unit)?,
) {
  val bitmap =
    remember(snapshotBase64) {
      snapshotBase64?.takeIf { it.isNotBlank() }?.let { b64 ->
        try {
          val bytes = Base64.decode(b64, Base64.DEFAULT)
          BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
        } catch (_: Exception) {
          null
        }
      }
    }

  Column(
    modifier =
      Modifier.fillMaxWidth()
        .background(HudCardInner, RoundedCornerShape(12.dp))
        .border(1.5.dp, HudFrostCyan.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
        .padding(8.dp)
        .testTag("web_source_card_block"),
    verticalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    if (bitmap != null) {
      Image(
        bitmap = bitmap,
        contentDescription = "Snapshot of $domain",
        contentScale = ContentScale.Crop,
        modifier =
          Modifier.fillMaxWidth()
            .height(128.dp)
            .clip(RoundedCornerShape(9.dp))
            .border(1.dp, HudBorder, RoundedCornerShape(9.dp)),
      )
    }

    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Icon(
        imageVector = Icons.Default.Public,
        contentDescription = null,
        tint = HudFrostCyan,
        modifier = Modifier.size(18.dp),
      )
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = domain,
          fontFamily = OutfitFontFamily,
          color = HudText,
          fontSize = 12.sp,
          fontWeight = FontWeight.Bold,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        Text(
          text = url,
          fontFamily = JetBrainsMonoFontFamily,
          color = HudSubText,
          fontSize = 10.sp,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
      if (onOpenUrl != null) {
        OutlinedButton(
          onClick = { onOpenUrl(url) },
          contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
          border = BorderStroke(1.5.dp, HudFrostCyan),
          modifier = Modifier.heightIn(min = 48.dp).testTag("web_source_open_button"),
        ) {
          Icon(
            imageVector = Icons.AutoMirrored.Filled.OpenInNew,
            contentDescription = "Open source link",
            tint = HudFrostCyan,
            modifier = Modifier.size(14.dp),
          )
          Spacer(Modifier.size(4.dp))
          Text("Open", color = HudText, fontSize = 11.sp)
        }
      }
    }
  }
}

@Composable
private fun ScreenshotCardPreview(
  base64Thumbnail: String,
  savedLocationLabel: String,
  onAskAboutImage: (() -> Unit)?,
  onClear: () -> Unit,
) {
  val context = LocalContext.current
  val decodedBytes =
    remember(base64Thumbnail) {
      try {
        Base64.decode(base64Thumbnail, Base64.DEFAULT)
      } catch (_: Exception) {
        null
      }
    }
  val imageBitmap =
    remember(decodedBytes) {
      decodedBytes?.let { bytes ->
        try {
          BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
        } catch (_: Exception) {
          null
        }
      }
    }

  if (imageBitmap != null && decodedBytes != null) {
    Column(
      modifier =
        Modifier.fillMaxWidth()
          .background(HudCardInner, RoundedCornerShape(12.dp))
          .border(1.5.dp, HudCursorGreen.copy(alpha = 0.6f), RoundedCornerShape(12.dp))
          .padding(8.dp)
          .testTag("screenshot_preview_card"),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Image(
        bitmap = imageBitmap,
        contentDescription = "Captured screen preview",
        contentScale = ContentScale.Fit,
        modifier =
          Modifier.fillMaxWidth()
            .heightIn(min = 110.dp, max = 180.dp)
            .clip(RoundedCornerShape(9.dp))
            .border(1.dp, HudBorder, RoundedCornerShape(9.dp)),
      )
      Text(
        text = "Saved to Gallery • $savedLocationLabel",
        fontFamily = JetBrainsMonoFontFamily,
        color = HudFrostCyan,
        fontSize = 10.sp,
        fontWeight = FontWeight.Bold,
      )
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        OutlinedButton(
          onClick = {
            val ok = saveImageBytesToGallery(context, decodedBytes, "image/jpeg")
            Toast.makeText(context, if (ok) "Copy saved" else "Save failed", Toast.LENGTH_SHORT).show()
          },
          contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
          border = BorderStroke(1.2.dp, HudCursorGreen),
          modifier = Modifier.heightIn(min = 48.dp),
        ) {
          Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(14.dp), tint = HudCursorGreen)
          Spacer(Modifier.size(3.dp))
          Text("Save", fontSize = 11.sp, color = HudText)
        }
        OutlinedButton(
          onClick = { shareImageBytes(context, decodedBytes, "image/jpeg") },
          contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
          border = BorderStroke(1.2.dp, HudMint),
          modifier = Modifier.heightIn(min = 48.dp).testTag("screenshot_share_button"),
        ) {
          Icon(Icons.Default.Share, contentDescription = "Share screenshot", modifier = Modifier.size(14.dp), tint = HudMint)
          Spacer(Modifier.size(3.dp))
          Text("Share", fontSize = 11.sp, color = HudText)
        }
        if (onAskAboutImage != null) {
          Button(
            onClick = onAskAboutImage,
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
            colors = ButtonDefaults.buttonColors(containerColor = HudFrostCyan, contentColor = HudBg),
            modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("screenshot_ask_ai_button"),
          ) {
            Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(14.dp))
            Spacer(Modifier.size(3.dp))
            Text("Ask AI", fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1)
          }
        } else {
          OutlinedButton(
            onClick = onClear,
            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
            border = BorderStroke(1.2.dp, HudBorder),
            modifier = Modifier.heightIn(min = 48.dp),
          ) {
            Text("Close", fontSize = 11.sp, color = HudSubText)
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
