package com.example.ai

import android.graphics.Bitmap
import kotlin.math.abs

/**
 * Layer 2 Credit Saver: computes a lightweight 16x16 grayscale signature to detect
 * whether the screen changed meaningfully between agent steps.
 */
object FrameDiffHelper {
  const val GRID_SIZE = 16
  private const val TOTAL_CELLS = GRID_SIZE * GRID_SIZE

  fun signatureFromBitmap(bitmap: Bitmap): IntArray {
    val scaled = Bitmap.createScaledBitmap(bitmap, GRID_SIZE, GRID_SIZE, true)
    val sig = IntArray(TOTAL_CELLS)
    var idx = 0
    for (y in 0 until GRID_SIZE) {
      for (x in 0 until GRID_SIZE) {
        val px = scaled.getPixel(x, y)
        val r = (px shr 16) and 0xFF
        val g = (px shr 8) and 0xFF
        val b = px and 0xFF
        sig[idx++] = (r * 299 + g * 587 + b * 114) / 1000
      }
    }
    if (scaled !== bitmap) scaled.recycle()
    return sig
  }

  /**
   * Returns mean normalized difference in [0f, 1f].
   * Higher values mean larger visual change.
   */
  fun diffRatio(previous: IntArray?, current: IntArray?): Float {
    if (previous == null || current == null) return 1f
    if (previous.size != current.size || previous.isEmpty()) return 1f
    var sum = 0L
    for (i in previous.indices) {
      sum += abs(previous[i] - current[i])
    }
    return (sum.toFloat() / (previous.size * 255f)).coerceIn(0f, 1f)
  }

  fun hasMeaningfulChange(
    previous: IntArray?,
    current: IntArray?,
    threshold: Float = 0.025f,
  ): Boolean = diffRatio(previous, current) >= threshold
}
