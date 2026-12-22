package com.example.service

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChatBubble
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.ScreenShare
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.CompanionCharacter
import com.example.data.model.OverlayRuntimeState
import com.example.data.model.RoamieMood
import com.example.ui.components.CompanionAvatar
import com.example.ui.theme.JetBrainsMonoFontFamily
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.roundToInt

enum class PixelMenuOption(
  val label: String,
  val testTag: String,
  val dxSign: Float,
  val dySign: Float,
  val icon: ImageVector,
) {
  CHAT("Chat", "pixel_menu_chat", -1f, -1f, Icons.Filled.ChatBubble),
  MIC("Mic", "pixel_menu_mic", 1f, -1f, Icons.Filled.Mic),
  VIDEO("Video", "pixel_menu_video", -1f, 1f, Icons.Filled.Videocam),
  SCREEN_SHARE("Screen Share", "pixel_menu_screen_share", 1f, 1f, Icons.Filled.ScreenShare),
}

private val PixelInkBorder = Color(0xFF03060A)
private val PixelMintLight = Color(0xFFE0FFF9)
private val PixelCyan = Color(0xFF67E8F9)
private val PixelTeal = Color(0xFF2DD4BF)
private val PixelEmerald = Color(0xFF10B981)
private val PixelNodeFill = Color(0xEB0A141E)

@Composable
fun PixelRadialMenuOverlay(
  character: CompanionCharacter,
  ledGlowIntensity: Float,
  opacity: Float,
  onSelectOption: (PixelMenuOption) -> Unit,
  onDismiss: () -> Unit,
) {
  val branchGrow = remember { Animatable(0f) }
  LaunchedEffect(Unit) {
    branchGrow.animateTo(
      targetValue = 1f,
      animationSpec = tween(durationMillis = 380, easing = FastOutSlowInEasing),
    )
  }

  val infinite = rememberInfiniteTransition(label = "pixel_branch_pulse")
  val pulseProgress by
    infinite.animateFloat(
      initialValue = 0f,
      targetValue = 1f,
      animationSpec =
        infiniteRepeatable(
          animation = tween(durationMillis = 1500, easing = LinearEasing),
          repeatMode = RepeatMode.Restart,
        ),
      label = "pulse",
    )

  // Completely background-free transparent overlay — only buddy, spreading LED pixels & 4 nodes
  BoxWithConstraints(
    modifier =
      Modifier.fillMaxSize()
        .background(Color.Transparent)
        .onPreviewKeyEvent { ev ->
          if (ev.key == Key.Back) {
            onDismiss()
            true
          } else false
        }
        .pointerInput(Unit) {
          detectTapGestures { onDismiss() }
        }
        .alpha(opacity.coerceIn(0.65f, 1f))
        .testTag("pixel_radial_menu_overlay")
  ) {
    val density = LocalDensity.current
    val maxReachX = with(density) { (min(maxWidth.toPx(), 420.dp.toPx()) * 0.30f).coerceIn(92.dp.toPx(), 132.dp.toPx()) }
    val maxReachY = with(density) { (min(maxHeight.toPx(), 540.dp.toPx()) * 0.23f).coerceIn(90.dp.toPx(), 126.dp.toPx()) }
    val centerX = with(density) { maxWidth.toPx() / 2f }
    val centerY = with(density) { maxHeight.toPx() / 2f }
    val grow = branchGrow.value

    // Spreading stair-stepped LED pixel circuit branches radiating from Roamies buddy
    Canvas(modifier = Modifier.fillMaxSize()) {
      val stepPx = 7.dp.toPx()
      val outlinePad = 1.6.dp.toPx()

      PixelMenuOption.entries.forEachIndexed { branchIdx, opt ->
        val endX = centerX + opt.dxSign * maxReachX * grow
        val endY = centerY + opt.dySign * maxReachY * grow

        // Stair-stepped L / Z pixel path from center edge outward to each branch node
        val startX = centerX + opt.dxSign * 26.dp.toPx()
        val startY = centerY + opt.dySign * 14.dp.toPx()
        val midX = startX + (endX - startX) * 0.56f

        val rawPoints = mutableListOf<Offset>()
        // Segment 1: diagonal stepped run toward elbow
        val seg1Steps = 10
        for (i in 0..seg1Steps) {
          val t = i / seg1Steps.toFloat()
          val px = startX + (midX - startX) * t
          val py = startY + ((endY - startY) * 0.48f) * t
          rawPoints.add(snapToPixelGrid(px, py, stepPx))
        }
        // Segment 2: horizontal pixel bus
        val elbowY = startY + (endY - startY) * 0.48f
        val busX = startX + (endX - startX) * 0.78f
        val seg2Steps = 5
        for (i in 1..seg2Steps) {
          val t = i / seg2Steps.toFloat()
          val px = midX + (busX - midX) * t
          rawPoints.add(snapToPixelGrid(px, elbowY, stepPx))
        }
        // Segment 3: vertical + diagonal pixel drop into option terminal
        val seg3Steps = 8
        for (i in 1..seg3Steps) {
          val t = i / seg3Steps.toFloat()
          val px = busX + (endX - busX) * t
          val py = elbowY + (endY - elbowY) * t
          rawPoints.add(snapToPixelGrid(px, py, stepPx))
        }

        val uniquePixels = rawPoints.distinct()
        val visibleCount = (uniquePixels.size * grow).roundToInt().coerceAtMost(uniquePixels.size)
        val travelIdx = ((pulseProgress + branchIdx * 0.25f) % 1f * uniquePixels.size).roundToInt()

        for (i in 0 until visibleCount) {
          val pt = uniquePixels[i]
          val distToPulse = abs(i - travelIdx)
          val isHot = distToPulse <= 1
          val color =
            when {
              isHot -> PixelMintLight
              i % 3 == 0 -> PixelCyan
              i % 2 == 0 -> PixelTeal
              else -> PixelEmerald
            }.copy(alpha = (0.78f + ledGlowIntensity * 0.22f).coerceIn(0f, 1f))

          val dotSize = if (isHot) stepPx * 1.15f else stepPx * 0.9f
          // Dark pixel ink halo so neon mint pixels pop over light OR dark apps
          drawRect(
            color = PixelInkBorder.copy(alpha = 0.85f),
            topLeft = Offset(pt.x - dotSize / 2f - outlinePad, pt.y - dotSize / 2f - outlinePad),
            size = Size(dotSize + outlinePad * 2f, dotSize + outlinePad * 2f),
          )
          drawRect(
            color = color,
            topLeft = Offset(pt.x - dotSize / 2f, pt.y - dotSize / 2f),
            size = Size(dotSize, dotSize),
          )
        }

        // Tiny decorative 2-pixel circuit twigs sprouting from the elbow for organic pixel feel
        if (grow > 0.55f && uniquePixels.size > 10) {
          val twigBase = uniquePixels[uniquePixels.size / 2]
          val twigOffsets =
            listOf(
              Offset(0f, -opt.dySign * stepPx * 2f),
              Offset(opt.dxSign * stepPx, -opt.dySign * stepPx * 3f),
            )
          twigOffsets.forEachIndexed { idx, off ->
            val p = snapToPixelGrid(twigBase.x + off.x, twigBase.y + off.y, stepPx)
            val s = stepPx * 0.72f
            drawRect(
              color = PixelInkBorder.copy(alpha = 0.8f),
              topLeft = Offset(p.x - s / 2f - outlinePad, p.y - s / 2f - outlinePad),
              size = Size(s + outlinePad * 2f, s + outlinePad * 2f),
            )
            drawRect(
              color = (if (idx == 0) PixelTeal else PixelCyan).copy(alpha = 0.88f),
              topLeft = Offset(p.x - s / 2f, p.y - s / 2f),
              size = Size(s, s),
            )
          }
        }
      }
    }

    // Center Roamie Buddy (tap center buddy to dismiss menu)
    Box(
      modifier =
        Modifier.align(Alignment.Center)
          .scale(0.85f + 0.15f * grow)
          .clickable(
            interactionSource = remember { MutableInteractionSource() },
            indication = null,
          ) {
            onDismiss()
          }
          .testTag("pixel_menu_center_buddy"),
      contentAlignment = Alignment.Center,
    ) {
      CompanionAvatar(
        character = character,
        size = 86.dp,
        runtimeState = OverlayRuntimeState.ACTIVE,
        mood = RoamieMood.EXCITED_HOP,
        showDropShadow = true,
        ledGlowIntensity = ledGlowIntensity,
      )
    }

    // 4 Connected Pixel Branch Options (Chat, Mic, Video, Screen Share)
    PixelMenuOption.entries.forEach { option ->
      val offsetXPx = (option.dxSign * maxReachX * grow).roundToInt()
      val offsetYPx = (option.dySign * maxReachY * grow).roundToInt()
      PixelBranchOptionNode(
        option = option,
        scale = grow,
        onClick = { onSelectOption(option) },
        modifier =
          Modifier.align(Alignment.Center)
            .offset { IntOffset(offsetXPx, offsetYPx) },
      )
    }
  }
}

private fun snapToPixelGrid(x: Float, y: Float, stepPx: Float): Offset {
  val gx = (x / stepPx).roundToInt() * stepPx
  val gy = (y / stepPx).roundToInt() * stepPx
  return Offset(gx, gy)
}

@Composable
private fun PixelBranchOptionNode(
  option: PixelMenuOption,
  scale: Float,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Column(
    modifier = modifier.scale(scale.coerceIn(0.35f, 1f)),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.Center,
  ) {
    // 56.dp pixel-stepped icon badge (>= 48.dp touch target)
    Box(
      modifier =
        Modifier.size(56.dp)
          .clickable { onClick() }
          .testTag(option.testTag),
      contentAlignment = Alignment.Center,
    ) {
      Canvas(modifier = Modifier.fillMaxSize()) {
        val unit = size.width / 8f
        // Crisp 2px pixel-cornered octagon silhouette with comic ink outline + mint LED rim
        drawRect(
          color = PixelInkBorder,
          topLeft = Offset(unit, 0f),
          size = Size(size.width - 2f * unit, size.height),
        )
        drawRect(
          color = PixelInkBorder,
          topLeft = Offset(0f, unit),
          size = Size(size.width, size.height - 2f * unit),
        )

        val inset = unit * 0.48f
        drawRect(
          color = PixelCyan,
          topLeft = Offset(unit + inset * 0.3f, inset),
          size = Size(size.width - 2f * unit - inset * 0.6f, size.height - 2f * inset),
        )
        drawRect(
          color = PixelTeal,
          topLeft = Offset(inset, unit + inset * 0.3f),
          size = Size(size.width - 2f * inset, size.height - 2f * unit - inset * 0.6f),
        )

        val inner = unit * 0.95f
        drawRect(
          color = PixelNodeFill,
          topLeft = Offset(unit + inner * 0.1f, inner),
          size = Size(size.width - 2f * unit - inner * 0.2f, size.height - 2f * inner),
        )
        drawRect(
          color = PixelNodeFill,
          topLeft = Offset(inner, unit + inner * 0.1f),
          size = Size(size.width - 2f * inner, size.height - 2f * unit - inner * 0.2f),
        )
      }

      Icon(
        imageVector = option.icon,
        contentDescription = option.label,
        tint = PixelMintLight,
        modifier = Modifier.size(24.dp),
      )
    }

    Spacer(Modifier.height(4.dp))

    // High-contrast pixel tag underneath so text is legible over any app
    Surface(
      shape = RoundedCornerShape(6.dp),
      color = PixelInkBorder.copy(alpha = 0.92f),
      border = androidx.compose.foundation.BorderStroke(1.2.dp, PixelTeal),
    ) {
      Text(
        text = option.label,
        color = Color(0xFFF8FAFC),
        fontFamily = JetBrainsMonoFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 11.sp,
        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
      )
    }
  }
}
