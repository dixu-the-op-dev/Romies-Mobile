package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.LocalIosGlassTokens
import com.example.ui.theme.iosBouncePress
import com.example.ui.theme.iosGlassShimmer
import com.example.ui.theme.iosIconPop
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Animated iOS Liquid Glass ambient mesh backdrop with three calm drifting frosted color orbs.
 */
@Composable
fun IosAmbientMeshBackground(
  modifier: Modifier = Modifier,
  content: @Composable BoxScope.() -> Unit,
) {
  val tokens = LocalIosGlassTokens.current
  val inf = rememberInfiniteTransition(label = "ios_mesh_orbs")
  val tA by
    inf.animateFloat(
      initialValue = 0f,
      targetValue = (2f * PI).toFloat(),
      animationSpec = infiniteRepeatable(tween(14000, easing = LinearEasing), RepeatMode.Restart),
      label = "orb_a",
    )
  val tB by
    inf.animateFloat(
      initialValue = 0f,
      targetValue = (2f * PI).toFloat(),
      animationSpec = infiniteRepeatable(tween(18000, easing = LinearEasing), RepeatMode.Restart),
      label = "orb_b",
    )

  Box(
    modifier =
      modifier.fillMaxSize().background(
        Brush.verticalGradient(
          colors = listOf(tokens.backdropBaseTop, tokens.backdropBaseBottom),
        )
      )
  ) {
    Canvas(modifier = Modifier.fillMaxSize()) {
      val w = size.width
      val h = size.height

      val centerA =
        Offset(
          x = w * (0.22f + 0.14f * cos(tA)),
          y = h * (0.14f + 0.08f * sin(tA)),
        )
      drawCircle(
        brush =
          Brush.radialGradient(
            colors = listOf(tokens.ambientOrbA, Color.Transparent),
            center = centerA,
            radius = w * 0.72f,
          ),
        radius = w * 0.72f,
        center = centerA,
      )

      val centerB =
        Offset(
          x = w * (0.82f + 0.12f * sin(tB)),
          y = h * (0.34f + 0.10f * cos(tB)),
        )
      drawCircle(
        brush =
          Brush.radialGradient(
            colors = listOf(tokens.ambientOrbB, Color.Transparent),
            center = centerB,
            radius = w * 0.65f,
          ),
        radius = w * 0.65f,
        center = centerB,
      )

      val centerC =
        Offset(
          x = w * (0.45f + 0.16f * sin(tA * 0.7f)),
          y = h * (0.86f + 0.06f * cos(tB * 0.8f)),
        )
      drawCircle(
        brush =
          Brush.radialGradient(
            colors = listOf(tokens.ambientOrbC, Color.Transparent),
            center = centerC,
            radius = w * 0.68f,
          ),
        radius = w * 0.68f,
        center = centerC,
      )
    }
    content()
  }
}

/**
 * Translucent iOS Liquid Glass card with specular gradient border, subtle top sheen,
 * and smooth spring press reaction.
 */
@Composable
fun IosGlassCard(
  modifier: Modifier = Modifier,
  cornerRadius: Dp = 24.dp,
  shimmerEnabled: Boolean = false,
  padding: Dp = 16.dp,
  content: @Composable ColumnScope.() -> Unit,
) {
  val tokens = LocalIosGlassTokens.current
  val shape = RoundedCornerShape(cornerRadius)
  val borderBrush =
    remember(tokens) {
      Brush.verticalGradient(
        colors = listOf(tokens.glassBorderTop, tokens.glassBorderBottom),
      )
    }
  val fillBrush =
    remember(tokens) {
      Brush.verticalGradient(
        colors = listOf(tokens.glassFillTop, tokens.glassFillBottom),
      )
    }
  val textPrimary = MaterialTheme.colorScheme.onSurface

  Box(
    modifier =
      modifier
        .fillMaxWidth()
        .widthIn(max = 640.dp)
        .shadow(
          elevation = if (tokens.isDark) 10.dp else 8.dp,
          shape = shape,
          ambientColor = tokens.glassShadow,
          spotColor = tokens.glassShadow,
        )
        .clip(shape)
        .background(fillBrush)
        .border(width = 1.dp, brush = borderBrush, shape = shape)
        .iosGlassShimmer(
          enabled = shimmerEnabled,
          tint = tokens.glassHighlightSweep,
          durationMs = 4600,
        )
  ) {
    // Specular inner top edge highlight (liquid glass rim reflection)
    Box(
      modifier =
        Modifier.fillMaxWidth()
          .height(1.dp)
          .align(Alignment.TopCenter)
          .background(
            Brush.horizontalGradient(
              colors =
                listOf(
                  Color.Transparent,
                  tokens.glassBorderTop.copy(alpha = 0.85f),
                  Color.Transparent,
                )
            )
          )
    )
    CompositionLocalProvider(LocalContentColor provides textPrimary) {
      Column(
        modifier = Modifier.fillMaxWidth().padding(padding),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        content = content,
      )
    }
  }
}

/**
 * iOS-style grouped section header label positioned above an inset glass card.
 */
@Composable
fun IosSectionHeader(text: String, modifier: Modifier = Modifier) {
  Text(
    text = text.uppercase(),
    style = MaterialTheme.typography.labelSmall,
    fontWeight = FontWeight.SemiBold,
    letterSpacing = 0.8.sp,
    color = MaterialTheme.colorScheme.onSurfaceVariant,
    modifier = modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 2.dp),
  )
}

/**
 * Animated iOS floating frosted capsule tab bar with a fluid sliding glass lens indicator.
 */
data class IosTabItem(
  val route: String,
  val label: String,
  val shortLabel: String,
  val icon: ImageVector,
)

@Composable
fun IosFloatingGlassTabBar(
  items: List<IosTabItem>,
  currentRoute: String,
  onSelect: (IosTabItem) -> Unit,
  modifier: Modifier = Modifier,
) {
  val tokens = LocalIosGlassTokens.current
  val haptics = LocalHapticFeedback.current
  val selectedIndex = items.indexOfFirst { it.route == currentRoute }.coerceAtLeast(0)
  val pillShape = RoundedCornerShape(30.dp)
  val borderBrush =
    remember(tokens) {
      Brush.verticalGradient(
        colors = listOf(tokens.glassBorderTop, tokens.glassBorderBottom),
      )
    }

  Box(
    modifier = modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
    contentAlignment = Alignment.Center,
  ) {
    Box(
      modifier =
        Modifier.fillMaxWidth()
          .widthIn(max = 520.dp)
          .height(64.dp)
          .shadow(
            elevation = if (tokens.isDark) 18.dp else 12.dp,
            shape = pillShape,
            ambientColor = tokens.glassShadow,
            spotColor = tokens.glassShadow,
          )
          .clip(pillShape)
          .background(tokens.glassBarFill)
          .border(1.dp, borderBrush, pillShape)
          .testTag("panel_mobile_bottom_bar")
    ) {
      // Top liquid rim reflection
      Box(
        modifier =
          Modifier.fillMaxWidth()
            .height(1.dp)
            .align(Alignment.TopCenter)
            .background(
              Brush.horizontalGradient(
                colors = listOf(Color.Transparent, tokens.glassBorderTop, Color.Transparent),
              )
            )
      )

      BoxWithConstraints(modifier = Modifier.fillMaxSize().padding(5.dp)) {
        val count = items.size.coerceAtLeast(1)
        val slotWidth = maxWidth / count
        val lensX by
          animateDpAsState(
            targetValue = slotWidth * selectedIndex,
            animationSpec = spring(dampingRatio = 0.68f, stiffness = Spring.StiffnessMediumLow),
            label = "ios_tab_lens_x",
          )

        // Sliding liquid glass capsule lens
        Box(
          modifier =
            Modifier.offset(x = lensX)
              .width(slotWidth)
              .fillMaxHeight()
              .clip(RoundedCornerShape(24.dp))
              .background(
                Brush.verticalGradient(
                  colors =
                    listOf(
                      tokens.lensFill.copy(alpha = (tokens.lensFill.alpha * 1.35f).coerceAtMost(0.55f)),
                      tokens.lensFill,
                    )
                )
              )
              .border(1.dp, tokens.lensBorder, RoundedCornerShape(24.dp))
        )

        Row(modifier = Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
          items.forEachIndexed { idx, item ->
            val selected = idx == selectedIndex
            val tint by
              animateColorAsState(
                targetValue =
                  if (selected) tokens.activeTint else MaterialTheme.colorScheme.onSurfaceVariant,
                animationSpec = tween(220),
                label = "ios_tab_tint",
              )
            val labelAlpha by
              animateFloatAsState(
                targetValue = if (selected) 1f else 0.78f,
                animationSpec = tween(200),
                label = "ios_tab_label_alpha",
              )
            Column(
              modifier =
                Modifier.weight(1f)
                  .fillMaxHeight()
                  .clip(RoundedCornerShape(24.dp))
                  .iosBouncePress(pressedScale = 0.90f, enableHaptic = false)
                  .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                  ) {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onSelect(item)
                  }
                  .testTag("nav_${item.route}"),
              horizontalAlignment = Alignment.CenterHorizontally,
              verticalArrangement = Arrangement.Center,
            ) {
              Icon(
                imageVector = item.icon,
                contentDescription = item.label,
                tint = tint,
                modifier = Modifier.size(21.dp).iosIconPop(selected),
              )
              Spacer(Modifier.height(2.dp))
              Text(
                text = item.shortLabel,
                color = tint,
                fontSize = 10.sp,
                lineHeight = 12.sp,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.graphicsLayer { alpha = labelAlpha },
              )
            }
          }
        }
      }
    }
  }
}

/**
 * Live animated 5-bar audio / wake-word activity equalizer in crisp iOS capsule style.
 */
@Composable
fun IosAudioWaveBars(
  active: Boolean,
  level: Float,
  accentColor: Color = MaterialTheme.colorScheme.primary,
  modifier: Modifier = Modifier,
) {
  val inf = rememberInfiniteTransition(label = "ios_audio_wave")
  val phases =
    List(5) { idx ->
      val v by
        inf.animateFloat(
          initialValue = 0f,
          targetValue = 1f,
          animationSpec =
            infiniteRepeatable(
              animation = tween(520 + idx * 110, easing = FastOutSlowInEasing),
              repeatMode = RepeatMode.Reverse,
            ),
          label = "wave_$idx",
        )
      v
    }

  Canvas(modifier = modifier.height(22.dp).width(34.dp)) {
    val barCount = 5
    val spacing = size.width / (barCount * 2f - 1f)
    val strokeW = spacing.coerceAtLeast(3f)
    for (i in 0 until barCount) {
      val x = i * spacing * 2f + strokeW / 2f
      val energy =
        if (active) {
          (0.24f + 0.56f * phases[i] * (0.45f + level.coerceIn(0f, 1f) * 1.4f)).coerceIn(0.20f, 1f)
        } else {
          0.18f
        }
      val barH = size.height * energy
      val yTop = (size.height - barH) / 2f
      drawLine(
        color = if (active) accentColor else accentColor.copy(alpha = 0.35f),
        start = Offset(x, yTop),
        end = Offset(x, yTop + barH),
        strokeWidth = strokeW,
        cap = StrokeCap.Round,
      )
    }
  }
}

/**
 * Sleek iOS capsule glass pill badge for live statuses, counts, and wake phrases.
 */
@Composable
fun IosGlassPill(
  text: String,
  accentColor: Color = MaterialTheme.colorScheme.primary,
  dotVisible: Boolean = false,
  modifier: Modifier = Modifier,
) {
  Surface(
    shape = CircleShape,
    color = accentColor.copy(alpha = 0.14f),
    border = BorderStroke(1.dp, accentColor.copy(alpha = 0.38f)),
    modifier = modifier,
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 11.dp, vertical = 5.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      if (dotVisible) {
        Box(modifier = Modifier.size(6.5.dp).clip(CircleShape).background(accentColor))
      }
      Text(
        text = text,
        style = MaterialTheme.typography.labelMedium,
        fontWeight = FontWeight.SemiBold,
        color = accentColor,
      )
    }
  }
}
