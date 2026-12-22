package com.example.ui.components

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin

/**
 * Shared geometric builders for the ChatGPT Skydive buddy and its matching cursor,
 * ensuring the inner pointer glyph and on-screen cursor stay 1:1 identical.
 */
fun buildSkydiveCloudPath(
  center: Offset,
  baseRadius: Float,
  lobes: Int = 8,
  lobeDepth: Float = 0.14f,
  rotationRad: Float = -0.22f,
): Path {
  // High-resolution static contour using a plump pillowed wave curve (pow < 1 widens the lobes
  // and keeps the creases cleanly rounded, matching OpenAI's symmetrical Skydive cloud seal).
  val steps = 160
  val path = Path()
  for (i in 0..steps) {
    val t = (i.toFloat() / steps) * (2f * PI.toFloat())
    val wave = 0.5f + 0.5f * cos(((t - rotationRad) * lobes).toDouble()).toFloat()
    val pillowed = wave.coerceIn(0f, 1f).toDouble().pow(0.56).toFloat()
    val r = baseRadius * (1f - lobeDepth * 0.45f + lobeDepth * pillowed)
    val px = center.x + cos(t.toDouble()).toFloat() * r
    val py = center.y + sin(t.toDouble()).toFloat() * r
    if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
  }
  path.close()
  return path
}

/**
 * Builds the chunky, ultra-rounded triangular arrow pointer matching the exact glyph
 * inside OpenAI's ChatGPT Skydive cloud badge.
 * `tip` is either the top-left tip anchor or the glyph center when `anchorAtCenter = true`.
 */
fun buildSkydiveRoundedTrianglePath(
  tip: Offset,
  sizePx: Float,
  tiltRad: Float = 0f,
  anchorAtCenter: Boolean = false,
): Path {
  // Proportions match the reference Skydive glyph: wide plump rounded corners pointing up-left.
  val rawPts =
    listOf(
      Offset(-0.42f, -0.44f), // Top-left tip
      Offset(0.50f, -0.09f),  // Right lobe
      Offset(-0.10f, 0.48f),  // Bottom lobe
    )
  val cosA = cos(tiltRad.toDouble()).toFloat()
  val sinA = sin(tiltRad.toDouble()).toFloat()
  val shiftX = if (anchorAtCenter) 0f else 0.42f * sizePx
  val shiftY = if (anchorAtCenter) 0f else 0.44f * sizePx

  val pts =
    rawPts.map { p ->
      val rx = p.x * cosA - p.y * sinA
      val ry = p.x * sinA + p.y * cosA
      Offset(tip.x + shiftX + rx * sizePx, tip.y + shiftY + ry * sizePx)
    }

  val cornerBlend = 0.31f
  val path = Path()
  val count = pts.size
  for (i in 0 until count) {
    val prev = pts[(i + count - 1) % count]
    val curr = pts[i]
    val next = pts[(i + 1) % count]
    val startCorner = Offset(curr.x + (prev.x - curr.x) * cornerBlend, curr.y + (prev.y - curr.y) * cornerBlend)
    val endCorner = Offset(curr.x + (next.x - curr.x) * cornerBlend, curr.y + (next.y - curr.y) * cornerBlend)
    if (i == 0) path.moveTo(startCorner.x, startCorner.y) else path.lineTo(startCorner.x, startCorner.y)
    path.quadraticTo(curr.x, curr.y, endCorner.x, endCorner.y)
  }
  path.close()
  return path
}

/**
 * Computes a gentle non-negative breathing pulse in [0, 1] for calm cloud-glow animations.
 */
fun skydiveCalmBreath(phaseRad: Float): Float =
  (0.5f + 0.5f * sin(phaseRad.toDouble()).toFloat()).coerceIn(0f, 1f)
