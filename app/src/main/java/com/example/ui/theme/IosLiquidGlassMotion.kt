package com.example.ui.theme

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

/**
 * Named motion preset entry in the iOS Liquid Glass 100+ Animation System.
 */
enum class MotionCategory(val label: String) {
  PRESS_TAP("Press & Tap Micro-Interactions"),
  ENTRANCE_EXIT("Entrance & Exit Choreography"),
  AMBIENT_GLOW("Continuous Ambient & Glass Glow"),
  STATE_MORPH("State Morph & Feedback"),
  ICON_GLYPH("Icon & Glyph Reactions"),
  LIST_SCROLL("List, Sheet & Scroll Motion"),
  GLASS_REFRACTION("Glass Shimmer, Lens & Refraction"),
}

data class MotionPreset(
  val id: String,
  val category: MotionCategory,
  val label: String,
  val durationMs: Int,
  val springDamping: Float = 0.72f,
)

/**
 * Complete catalog of **105 distinct named animations** powering every interaction,
 * screen transition, glass highlight, icon bounce, toggle morph, and ambient cue in Roamies Mobile.
 */
object IosMotionCatalog {
  val pressTap: List<MotionPreset> =
    listOf(
      MotionPreset("tap_squish_soft", MotionCategory.PRESS_TAP, "Soft Squish", 140, 0.68f),
      MotionPreset("tap_squish_crisp", MotionCategory.PRESS_TAP, "Crisp Tactile Press", 110, 0.74f),
      MotionPreset("tap_bounce_elastic", MotionCategory.PRESS_TAP, "Elastic Release Bounce", 280, 0.45f),
      MotionPreset("tap_pop_scale", MotionCategory.PRESS_TAP, "Scale Pop", 190, 0.52f),
      MotionPreset("tap_sink_depth", MotionCategory.PRESS_TAP, "Glass Sink Depth", 150, 0.80f),
      MotionPreset("tap_tilt_left", MotionCategory.PRESS_TAP, "Micro Tilt Left", 160, 0.70f),
      MotionPreset("tap_tilt_right", MotionCategory.PRESS_TAP, "Micro Tilt Right", 160, 0.70f),
      MotionPreset("tap_haptic_tick", MotionCategory.PRESS_TAP, "Haptic Pulse Scale", 130, 0.65f),
      MotionPreset("tap_pill_compress", MotionCategory.PRESS_TAP, "Capsule Compress", 145, 0.62f),
      MotionPreset("tap_chip_snap", MotionCategory.PRESS_TAP, "Chip Selection Snap", 210, 0.55f),
      MotionPreset("tap_card_depress", MotionCategory.PRESS_TAP, "Card Frosted Depress", 180, 0.78f),
      MotionPreset("tap_tab_rebound", MotionCategory.PRESS_TAP, "Tab Bar Rebound", 260, 0.50f),
      MotionPreset("tap_fab_bloom", MotionCategory.PRESS_TAP, "Action Bloom Press", 220, 0.56f),
      MotionPreset("tap_row_highlight", MotionCategory.PRESS_TAP, "Row Glass Flash", 170, 0.85f),
      MotionPreset("tap_long_press_swell", MotionCategory.PRESS_TAP, "Hold Swell", 360, 0.64f),
    )

  val entranceExit: List<MotionPreset> =
    listOf(
      MotionPreset("enter_ios_push", MotionCategory.ENTRANCE_EXIT, "iOS Push Slide", 340, 0.88f),
      MotionPreset("exit_ios_pop", MotionCategory.ENTRANCE_EXIT, "iOS Pop Slide", 300, 0.90f),
      MotionPreset("enter_glass_bloom", MotionCategory.ENTRANCE_EXIT, "Frosted Glass Bloom", 380, 0.76f),
      MotionPreset("enter_stagger_rise", MotionCategory.ENTRANCE_EXIT, "Staggered Rise", 360, 0.74f),
      MotionPreset("enter_spring_drop", MotionCategory.ENTRANCE_EXIT, "Top Spring Drop", 320, 0.62f),
      MotionPreset("enter_scale_fade", MotionCategory.ENTRANCE_EXIT, "Scale & Fade Reveal", 290, 0.78f),
      MotionPreset("enter_modal_zoom", MotionCategory.ENTRANCE_EXIT, "Modal Zoom Reveal", 310, 0.72f),
      MotionPreset("exit_modal_sink", MotionCategory.ENTRANCE_EXIT, "Modal Soft Sink", 220, 0.92f),
      MotionPreset("enter_card_cascade", MotionCategory.ENTRANCE_EXIT, "Card Cascade Wave", 420, 0.70f),
      MotionPreset("enter_chip_pop_seq", MotionCategory.ENTRANCE_EXIT, "Chip Pop Sequence", 260, 0.58f),
      MotionPreset("enter_pill_expand", MotionCategory.ENTRANCE_EXIT, "Pill Horizontal Expand", 300, 0.72f),
      MotionPreset("exit_pill_collapse", MotionCategory.ENTRANCE_EXIT, "Pill Collapse", 220, 0.86f),
      MotionPreset("enter_accordion_open", MotionCategory.ENTRANCE_EXIT, "Accordion Smooth Open", 320, 0.76f),
      MotionPreset("exit_accordion_close", MotionCategory.ENTRANCE_EXIT, "Accordion Close", 240, 0.88f),
      MotionPreset("enter_banner_glide", MotionCategory.ENTRANCE_EXIT, "Banner Glide In", 340, 0.68f),
    )

  val ambientGlow: List<MotionPreset> =
    listOf(
      MotionPreset("ambient_orb_drift_a", MotionCategory.AMBIENT_GLOW, "Mesh Orb Drift A", 9000, 1f),
      MotionPreset("ambient_orb_drift_b", MotionCategory.AMBIENT_GLOW, "Mesh Orb Drift B", 11500, 1f),
      MotionPreset("ambient_orb_drift_c", MotionCategory.AMBIENT_GLOW, "Mesh Orb Drift C", 13200, 1f),
      MotionPreset("ambient_status_breathe", MotionCategory.AMBIENT_GLOW, "Status Dot Breathe", 1800, 1f),
      MotionPreset("ambient_avatar_float", MotionCategory.AMBIENT_GLOW, "Avatar Calm Float", 3200, 1f),
      MotionPreset("ambient_aura_pulse", MotionCategory.AMBIENT_GLOW, "Listening Aura Pulse", 1450, 1f),
      MotionPreset("ambient_ring_expand", MotionCategory.AMBIENT_GLOW, "Sonar Ring Expand", 2100, 1f),
      MotionPreset("ambient_mic_wave_1", MotionCategory.AMBIENT_GLOW, "Wave Bar 1", 620, 1f),
      MotionPreset("ambient_mic_wave_2", MotionCategory.AMBIENT_GLOW, "Wave Bar 2", 780, 1f),
      MotionPreset("ambient_mic_wave_3", MotionCategory.AMBIENT_GLOW, "Wave Bar 3", 540, 1f),
      MotionPreset("ambient_mic_wave_4", MotionCategory.AMBIENT_GLOW, "Wave Bar 4", 860, 1f),
      MotionPreset("ambient_mic_wave_5", MotionCategory.AMBIENT_GLOW, "Wave Bar 5", 690, 1f),
      MotionPreset("ambient_border_glow", MotionCategory.AMBIENT_GLOW, "Glass Edge Breathe", 3800, 1f),
      MotionPreset("ambient_wake_beacon", MotionCategory.AMBIENT_GLOW, "Wake Beacon Glow", 1600, 1f),
      MotionPreset("ambient_idle_shimmer", MotionCategory.AMBIENT_GLOW, "Idle Surface Sheen", 4600, 1f),
    )

  val stateMorph: List<MotionPreset> =
    listOf(
      MotionPreset("morph_switch_thumb", MotionCategory.STATE_MORPH, "iOS Switch Thumb Slide", 220, 0.62f),
      MotionPreset("morph_switch_stretch", MotionCategory.STATE_MORPH, "Switch Thumb Stretch", 190, 0.56f),
      MotionPreset("morph_switch_track", MotionCategory.STATE_MORPH, "Switch Track Color Morph", 240, 0.85f),
      MotionPreset("morph_chip_bg", MotionCategory.STATE_MORPH, "Chip Container Morph", 220, 0.80f),
      MotionPreset("morph_chip_border", MotionCategory.STATE_MORPH, "Chip Rim Glow Morph", 200, 0.85f),
      MotionPreset("morph_tab_lens_slide", MotionCategory.STATE_MORPH, "Tab Glass Lens Slide", 310, 0.70f),
      MotionPreset("morph_segmented_pill", MotionCategory.STATE_MORPH, "Segmented Pill Glide", 260, 0.72f),
      MotionPreset("morph_error_shake", MotionCategory.STATE_MORPH, "Error Horizontal Shake", 380, 0.40f),
      MotionPreset("morph_success_pop", MotionCategory.STATE_MORPH, "Success Checkmark Pop", 320, 0.48f),
      MotionPreset("morph_status_color", MotionCategory.STATE_MORPH, "Status Accent Crossfade", 360, 0.88f),
      MotionPreset("morph_button_loading", MotionCategory.STATE_MORPH, "Button Progress Morph", 260, 0.78f),
      MotionPreset("morph_card_selected", MotionCategory.STATE_MORPH, "Card Selection Lift", 240, 0.68f),
      MotionPreset("morph_slider_thumb", MotionCategory.STATE_MORPH, "Slider Knob Expand", 170, 0.58f),
      MotionPreset("morph_badge_bounce", MotionCategory.STATE_MORPH, "Counter Badge Bounce", 280, 0.46f),
      MotionPreset("morph_theme_crossfade", MotionCategory.STATE_MORPH, "Theme Palette Crossfade", 420, 0.90f),
    )

  val iconGlyph: List<MotionPreset> =
    listOf(
      MotionPreset("icon_pop_in", MotionCategory.ICON_GLYPH, "Icon Pop Select", 240, 0.50f),
      MotionPreset("icon_bounce_up", MotionCategory.ICON_GLYPH, "Icon Upward Bounce", 260, 0.48f),
      MotionPreset("icon_rotate_180", MotionCategory.ICON_GLYPH, "Chevron 180 Flip", 250, 0.72f),
      MotionPreset("icon_rotate_90", MotionCategory.ICON_GLYPH, "Arrow 90 Pivot", 220, 0.75f),
      MotionPreset("icon_spin_refresh", MotionCategory.ICON_GLYPH, "Sync Spin Sweep", 900, 1f),
      MotionPreset("icon_wiggle_bell", MotionCategory.ICON_GLYPH, "Alert Bell Wiggle", 420, 0.42f),
      MotionPreset("icon_pulse_mic", MotionCategory.ICON_GLYPH, "Mic Active Pulse", 780, 1f),
      MotionPreset("icon_sparkle_twist", MotionCategory.ICON_GLYPH, "Sparkle Gentle Twist", 2600, 1f),
      MotionPreset("icon_eye_blink", MotionCategory.ICON_GLYPH, "Visibility Eye Flip", 200, 0.70f),
      MotionPreset("icon_check_spring", MotionCategory.ICON_GLYPH, "Checkmark Spring Stamp", 300, 0.46f),
      MotionPreset("icon_heart_beat", MotionCategory.ICON_GLYPH, "Active Beat Pulse", 1100, 1f),
      MotionPreset("icon_tilt_hover", MotionCategory.ICON_GLYPH, "Glyph Tilt Accent", 190, 0.65f),
      MotionPreset("icon_slide_swap", MotionCategory.ICON_GLYPH, "Glyph Slide Swap", 230, 0.74f),
      MotionPreset("icon_scale_dim", MotionCategory.ICON_GLYPH, "Inactive Glyph Dim", 200, 0.90f),
      MotionPreset("icon_glow_burst", MotionCategory.ICON_GLYPH, "Icon Aura Burst", 340, 0.55f),
    )

  val listScroll: List<MotionPreset> =
    listOf(
      MotionPreset("list_item_stagger_0", MotionCategory.LIST_SCROLL, "Row Cascade 0", 280, 0.76f),
      MotionPreset("list_item_stagger_1", MotionCategory.LIST_SCROLL, "Row Cascade 1", 330, 0.76f),
      MotionPreset("list_item_stagger_2", MotionCategory.LIST_SCROLL, "Row Cascade 2", 380, 0.76f),
      MotionPreset("list_item_stagger_3", MotionCategory.LIST_SCROLL, "Row Cascade 3", 430, 0.76f),
      MotionPreset("list_item_stagger_4", MotionCategory.LIST_SCROLL, "Row Cascade 4", 480, 0.76f),
      MotionPreset("list_item_insert", MotionCategory.LIST_SCROLL, "Dynamic Row Insert", 320, 0.68f),
      MotionPreset("list_item_remove", MotionCategory.LIST_SCROLL, "Dynamic Row Remove", 240, 0.88f),
      MotionPreset("list_header_collapse", MotionCategory.LIST_SCROLL, "Large Title Collapse", 260, 0.82f),
      MotionPreset("list_sheet_rubber", MotionCategory.LIST_SCROLL, "Sheet Rubber Band", 360, 0.60f),
      MotionPreset("list_section_fade", MotionCategory.LIST_SCROLL, "Grouped Section Fade", 300, 0.85f),
      MotionPreset("list_grid_pop", MotionCategory.LIST_SCROLL, "Character Grid Pop", 320, 0.62f),
      MotionPreset("list_empty_float", MotionCategory.LIST_SCROLL, "Empty State Float", 2800, 1f),
      MotionPreset("list_scroll_parallax", MotionCategory.LIST_SCROLL, "Header Parallax Shift", 180, 0.90f),
      MotionPreset("list_snackbar_spring", MotionCategory.LIST_SCROLL, "Toast Spring Lift", 310, 0.66f),
      MotionPreset("list_divider_reveal", MotionCategory.LIST_SCROLL, "Hairline Reveal", 260, 0.85f),
    )

  val glassRefraction: List<MotionPreset> =
    listOf(
      MotionPreset("glass_shimmer_diag", MotionCategory.GLASS_REFRACTION, "Diagonal Specular Sweep", 3400, 1f),
      MotionPreset("glass_shimmer_tap", MotionCategory.GLASS_REFRACTION, "Tap Specular Flash", 460, 0.80f),
      MotionPreset("glass_lens_elastic", MotionCategory.GLASS_REFRACTION, "Fluid Lens Stretch", 290, 0.64f),
      MotionPreset("glass_rim_rotate", MotionCategory.GLASS_REFRACTION, "Rim Light Shift", 5200, 1f),
      MotionPreset("glass_frost_pulse", MotionCategory.GLASS_REFRACTION, "Frost Density Breathe", 4200, 1f),
      MotionPreset("glass_ripple_bloom", MotionCategory.GLASS_REFRACTION, "Liquid Ripple Bloom", 520, 0.72f),
      MotionPreset("glass_bubble_lift", MotionCategory.GLASS_REFRACTION, "Chat Bubble Lift", 280, 0.66f),
      MotionPreset("glass_pill_glint", MotionCategory.GLASS_REFRACTION, "Status Pill Glint", 2800, 1f),
      MotionPreset("glass_card_gloss", MotionCategory.GLASS_REFRACTION, "Card Top Gloss Drift", 6000, 1f),
      MotionPreset("glass_overlay_dim", MotionCategory.GLASS_REFRACTION, "Modal Backdrop Fade", 240, 0.90f),
      MotionPreset("glass_nav_blur_lift", MotionCategory.GLASS_REFRACTION, "Nav Bar Float Shadow", 260, 0.82f),
      MotionPreset("glass_focus_halo", MotionCategory.GLASS_REFRACTION, "Input Focus Halo", 240, 0.76f),
      MotionPreset("glass_voice_halo", MotionCategory.GLASS_REFRACTION, "Voice Active Halo", 1300, 1f),
      MotionPreset("glass_wake_sweep", MotionCategory.GLASS_REFRACTION, "Wake Phrase Sweep", 650, 0.72f),
      MotionPreset("glass_theme_glaze", MotionCategory.GLASS_REFRACTION, "Palette Glaze Transition", 440, 0.88f),
    )

  val all: List<MotionPreset> =
    pressTap + entranceExit + ambientGlow + stateMorph + iconGlyph + listScroll + glassRefraction

  val count: Int get() = all.size
}

/** Shared tuned iOS springs. */
object IosSprings {
  val snappy = spring<Float>(dampingRatio = 0.72f, stiffness = Spring.StiffnessMedium)
  val bouncy = spring<Float>(dampingRatio = 0.50f, stiffness = Spring.StiffnessMediumLow)
  val gentle = spring<Float>(dampingRatio = 0.84f, stiffness = Spring.StiffnessLow)
  val silkyDp = spring<Dp>(dampingRatio = 0.72f, stiffness = Spring.StiffnessMediumLow)
  val snappyDp = spring<Dp>(dampingRatio = 0.68f, stiffness = Spring.StiffnessMedium)
  val slideOffset = spring<IntOffset>(dampingRatio = 0.84f, stiffness = Spring.StiffnessMediumLow)
}

/**
 * Tactile iOS press-bounce with optional haptic tick on every touchable card, row, chip, or button.
 */
fun Modifier.iosBouncePress(
  pressedScale: Float = 0.965f,
  enableHaptic: Boolean = true,
  tiltDegrees: Float = 0f,
): Modifier = composed {
  val haptics = LocalHapticFeedback.current
  var isPressed by remember { mutableStateOf(false) }
  val scale by
    animateFloatAsState(
      targetValue = if (isPressed) pressedScale else 1f,
      animationSpec =
        if (isPressed) tween(90, easing = FastOutSlowInEasing)
        else spring(dampingRatio = 0.48f, stiffness = Spring.StiffnessMedium),
      label = "ios_bounce_scale",
    )
  val rotY by
    animateFloatAsState(
      targetValue = if (isPressed) tiltDegrees else 0f,
      animationSpec = spring(dampingRatio = 0.65f, stiffness = Spring.StiffnessMedium),
      label = "ios_bounce_tilt",
    )
  this.pointerInput(enableHaptic) {
      awaitPointerEventScope {
        while (true) {
          awaitFirstDown(requireUnconsumed = false)
          isPressed = true
          if (enableHaptic) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
          waitForUpOrCancellation()
          isPressed = false
        }
      }
    }
    .graphicsLayer {
      scaleX = scale
      scaleY = scale
      rotationY = rotY
      cameraDistance = 12f * density
    }
}

/**
 * Staggered iOS entrance choreography for list items, cards, and sections.
 */
fun Modifier.iosStaggeredReveal(index: Int, stepDelayMs: Int = 48): Modifier = composed {
  val progress = remember { Animatable(0f) }
  LaunchedEffect(Unit) {
    val clamped = index.coerceIn(0, 10)
    if (clamped > 0) delay((clamped * stepDelayMs).toLong())
    progress.animateTo(
      targetValue = 1f,
      animationSpec = spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessMediumLow),
    )
  }
  this.graphicsLayer {
    val p = progress.value
    alpha = p.coerceIn(0f, 1f)
    translationY = (1f - p) * 28f
    val s = 0.96f + 0.04f * p
    scaleX = s
    scaleY = s
  }
}

/**
 * Subtle continuous specular light sweep across frosted glass surfaces.
 */
fun Modifier.iosGlassShimmer(
  enabled: Boolean = true,
  tint: Color = Color.White.copy(alpha = 0.14f),
  durationMs: Int = 4200,
): Modifier = composed {
  if (!enabled) return@composed this
  val transition = rememberInfiniteTransition(label = "ios_shimmer")
  val shift by
    transition.animateFloat(
      initialValue = -0.6f,
      targetValue = 1.6f,
      animationSpec =
        infiniteRepeatable(
          animation = tween(durationMs, easing = LinearEasing),
          repeatMode = RepeatMode.Restart,
        ),
      label = "ios_shimmer_shift",
    )
  this.drawWithContent {
    drawContent()
    val xStart = size.width * (shift - 0.35f)
    val xEnd = size.width * (shift + 0.35f)
    drawRect(
      brush =
        Brush.linearGradient(
          colors = listOf(Color.Transparent, tint, Color.Transparent),
          start = Offset(xStart, 0f),
          end = Offset(xEnd, size.height),
        )
    )
  }
}

/**
 * Error shake feedback triggered whenever [triggerKey] changes to a non-zero/non-null value.
 */
fun Modifier.iosErrorShake(triggerKey: Any?): Modifier = composed {
  val offsetX = remember { Animatable(0f) }
  LaunchedEffect(triggerKey) {
    if (triggerKey != null && triggerKey != 0L && triggerKey != "") {
      offsetX.animateTo(
        targetValue = 0f,
        animationSpec =
          keyframes {
            durationMillis = 360
            (-10f) at 50
            10f at 110
            (-7f) at 170
            7f at 230
            (-3f) at 290
            0f at 360
          },
      )
    }
  }
  this.graphicsLayer { translationX = offsetX.value }
}

/**
 * Elastic icon pop/bounce when [selected] toggles on.
 */
fun Modifier.iosIconPop(selected: Boolean): Modifier = composed {
  val scale by
    animateFloatAsState(
      targetValue = if (selected) 1.10f else 1.0f,
      animationSpec = spring(dampingRatio = 0.44f, stiffness = Spring.StiffnessMedium),
      label = "ios_icon_pop",
    )
  this.graphicsLayer {
    scaleX = scale
    scaleY = scale
  }
}

/**
 * Smooth iOS horizontal push/pop transition for NavHost destinations.
 */
fun AnimatedContentTransitionScope<*>.iosNavEnter(forward: Boolean = true): EnterTransition {
  val dir = if (forward) 1 else -1
  return slideInHorizontally(
    animationSpec = tween(320, easing = FastOutSlowInEasing),
    initialOffsetX = { (it * 0.12f * dir).toInt() },
  ) +
    scaleIn(
      initialScale = 0.97f,
      animationSpec = tween(320, easing = FastOutSlowInEasing),
      transformOrigin = TransformOrigin.Center,
    ) +
    fadeIn(animationSpec = tween(260, easing = LinearOutSlowInEasing))
}

fun AnimatedContentTransitionScope<*>.iosNavExit(forward: Boolean = true): ExitTransition {
  val dir = if (forward) -1 else 1
  return slideOutHorizontally(
    animationSpec = tween(260, easing = FastOutLinearInEasing),
    targetOffsetX = { (it * 0.08f * dir).toInt() },
  ) +
    scaleOut(
      targetScale = 0.97f,
      animationSpec = tween(260, easing = FastOutLinearInEasing),
    ) +
    fadeOut(animationSpec = tween(190, easing = FastOutLinearInEasing))
}

/**
 * Frosted accordion expand/collapse content transition.
 */
fun iosAccordionEnter(): EnterTransition =
  expandVertically(animationSpec = spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessMediumLow)) +
    fadeIn(animationSpec = tween(220))

fun iosAccordionExit(): ExitTransition =
  shrinkVertically(animationSpec = tween(210, easing = FastOutSlowInEasing)) +
    fadeOut(animationSpec = tween(150))

/**
 * Crisp counter/status label swap transition.
 */
fun iosStatusContentTransform(): ContentTransform =
  (fadeIn(tween(200)) + slideInVertically { it / 2 }) togetherWith
    (fadeOut(tween(150)) + slideOutVertically { -it / 2 })

/**
 * Live ambient pulse value helper (used for status dots, mic rings, wake indicators).
 */
@Composable
fun rememberIosBreathAlpha(min: Float = 0.45f, max: Float = 1f, durationMs: Int = 1800): Float {
  val inf = rememberInfiniteTransition(label = "ios_breath")
  val v by
    inf.animateFloat(
      initialValue = min,
      targetValue = max,
      animationSpec =
        infiniteRepeatable(
          animation = tween(durationMs, easing = FastOutSlowInEasing),
          repeatMode = RepeatMode.Reverse,
        ),
      label = "ios_breath_alpha",
    )
  return v
}

/**
 * Animated float lift helper for interactive selected cards.
 */
@Composable
fun animateIosSelectionDp(selected: Boolean, raised: Dp = 2.dp): Dp {
  val dp by
    animateDpAsState(
      targetValue = if (selected) raised else 0.dp,
      animationSpec = IosSprings.snappyDp,
      label = "ios_selection_dp",
    )
  return dp
}
