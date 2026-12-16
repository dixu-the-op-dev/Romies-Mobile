package com.example.service

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import kotlin.math.sqrt

/**
 * Low-power accelerometer listener active only while the buddy is snoozed.
 * Detects 2 distinct shake peaks (>= 12.5 m/s^2 high-pass filtered delta, 250ms debounce)
 * within 1.5 seconds to wake the floating buddy immediately.
 */
class ShakeDetector(
  context: Context,
  private val onDoubleShake: () -> Unit,
) : SensorEventListener {

  private val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as SensorManager
  private val accelerometer: Sensor? = sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)

  private var isRegistered = false
  private val gravity = FloatArray(3)
  private var hasGravitySeed = false
  private var lastPeakTime = 0L
  private var firstPeakInWindowTime = 0L

  fun start() {
    if (isRegistered || accelerometer == null) return
    hasGravitySeed = false
    lastPeakTime = 0L
    firstPeakInWindowTime = 0L
    sensorManager.registerListener(this, accelerometer, SensorManager.SENSOR_DELAY_GAME)
    isRegistered = true
  }

  fun stop() {
    if (!isRegistered) return
    sensorManager.unregisterListener(this)
    isRegistered = false
  }

  override fun onSensorChanged(event: SensorEvent) {
    val x = event.values[0]
    val y = event.values[1]
    val z = event.values[2]

    if (!hasGravitySeed) {
      gravity[0] = x
      gravity[1] = y
      gravity[2] = z
      hasGravitySeed = true
      return
    }

    val alpha = 0.8f
    gravity[0] = alpha * gravity[0] + (1f - alpha) * x
    gravity[1] = alpha * gravity[1] + (1f - alpha) * y
    gravity[2] = alpha * gravity[2] + (1f - alpha) * z

    val lx = x - gravity[0]
    val ly = y - gravity[1]
    val lz = z - gravity[2]
    val deltaMag = sqrt(lx * lx + ly * ly + lz * lz)

    if (deltaMag >= SHAKE_THRESHOLD_MPS2) {
      val now = System.currentTimeMillis()
      if (now - lastPeakTime >= PEAK_DEBOUNCE_MS) {
        lastPeakTime = now
        if (firstPeakInWindowTime == 0L || now - firstPeakInWindowTime > DOUBLE_SHAKE_WINDOW_MS) {
          firstPeakInWindowTime = now
        } else {
          // 2nd distinct shake peak within 1.5s
          firstPeakInWindowTime = 0L
          onDoubleShake()
        }
      }
    }
  }

  override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}

  companion object {
    private const val SHAKE_THRESHOLD_MPS2 = 12.5f
    private const val PEAK_DEBOUNCE_MS = 250L
    private const val DOUBLE_SHAKE_WINDOW_MS = 1500L
  }
}
