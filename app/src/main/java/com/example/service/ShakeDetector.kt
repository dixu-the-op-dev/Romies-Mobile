package com.example.service

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import com.example.data.RuntimeOverlayBus
import com.example.data.model.GyroscopicMode
import kotlin.math.abs
import kotlin.math.sqrt

/**
 * Multi-sensor Gyroscope + Linear Acceleration + Accelerometer shake & tilt detector.
 * - While snoozed (`wakeArmed = true`), senses wrist twists / angular impulses via Gyroscope
 *   and linear acceleration shakes via Accelerometer/LinearAccel, firing `onDoubleShake` cleanly.
 * - Also publishes throttled gyroscopic intensity & 2D tilt telemetry to RuntimeOverlayBus
 *   so the Behavior panel can show live gyroscopic levels and the floating buddy subtly tilts.
 */
class ShakeDetector(
  context: Context,
  private val onDoubleShake: () -> Unit,
  private val onVisibleShake: () -> Unit = {},
) : SensorEventListener {

  private val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as SensorManager
  private val gyroscope: Sensor? = sensorManager.getDefaultSensor(Sensor.TYPE_GYROSCOPE)
  private val linearAccel: Sensor? = sensorManager.getDefaultSensor(Sensor.TYPE_LINEAR_ACCELERATION)
  private val accelerometer: Sensor? = sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)

  private var isRegistered = false
  private var wakeArmed = false
  private var buddyVisible = true
  private var mode: GyroscopicMode = GyroscopicMode.BALANCED

  private val gravity = FloatArray(3)
  private var hasGravitySeed = false
  private var lastPeakTime = 0L
  private var firstPeakInWindowTime = 0L
  private var lastVisibleShakeAtMs = 0L
  private var lastTelemetryPushMs = 0L
  private var smoothedLevel = 0f
  private var latestTiltX = 0f
  private var latestTiltY = 0f

  fun hasGyroscope(): Boolean = gyroscope != null

  fun setMode(newMode: GyroscopicMode) {
    mode = newMode
    if (isRegistered) {
      // Re-apply sensor registration to match OFF vs Gyroscopic modes
      val wasArmed = wakeArmed
      stop()
      if (wasArmed) start() else if (mode != GyroscopicMode.OFF) startParallaxOnly()
    }
  }

  /**
   * Starts active wake listening while snoozed (wakes buddy on gyroscopic flick or shake).
   */
  fun start() {
    wakeArmed = true
    buddyVisible = false
    registerSensors()
  }

  /**
   * Starts lightweight gyroscopic telemetry/tilt monitoring AND visible dizzy-shake detection.
   */
  fun startParallaxOnly() {
    buddyVisible = true
    wakeArmed = false
    if (mode == GyroscopicMode.OFF) {
      stop()
      return
    }
    registerSensors()
  }

  fun setBuddyVisible(visible: Boolean) {
    buddyVisible = visible
    if (visible) {
      wakeArmed = false
      if (mode != GyroscopicMode.OFF) registerSensors()
    } else {
      wakeArmed = true
      registerSensors()
    }
  }

  fun stopWakeListening() {
    wakeArmed = false
    buddyVisible = true
    firstPeakInWindowTime = 0L
    lastPeakTime = 0L
    if (mode == GyroscopicMode.OFF) {
      stop()
    }
  }

  private fun registerSensors() {
    if (isRegistered) return
    hasGravitySeed = false
    lastPeakTime = 0L
    firstPeakInWindowTime = 0L
    val delay = SensorManager.SENSOR_DELAY_GAME
    if (mode != GyroscopicMode.OFF && gyroscope != null) {
      sensorManager.registerListener(this, gyroscope, delay)
    }
    if (linearAccel != null) {
      sensorManager.registerListener(this, linearAccel, delay)
    }
    if (accelerometer != null) {
      sensorManager.registerListener(this, accelerometer, delay)
    }
    isRegistered = gyroscope != null || linearAccel != null || accelerometer != null
  }

  fun stop() {
    wakeArmed = false
    if (!isRegistered) return
    sensorManager.unregisterListener(this)
    isRegistered = false
    smoothedLevel = 0f
    latestTiltX = 0f
    latestTiltY = 0f
    RuntimeOverlayBus.setGyroTelemetry(0f, 0f, 0f)
  }

  override fun onSensorChanged(event: SensorEvent) {
    val x = event.values[0]
    val y = event.values[1]
    val z = event.values[2]
    val now = System.currentTimeMillis()

    when (event.sensor.type) {
      Sensor.TYPE_GYROSCOPE -> {
        if (mode == GyroscopicMode.OFF) return
        val omega = sqrt(x * x + y * y + z * z)
        val norm = (omega / mode.singleFlickRadS.coerceAtLeast(1f)).coerceIn(0f, 1f)
        smoothedLevel = (smoothedLevel * 0.65f + norm * 0.35f).coerceIn(0f, 1f)
        latestTiltX = (latestTiltX * 0.80f + (y / 3.5f).coerceIn(-1f, 1f) * 0.20f)
        latestTiltY = (latestTiltY * 0.80f + (x / 3.5f).coerceIn(-1f, 1f) * 0.20f)
        pushTelemetryThrottled(now)

        if (wakeArmed || buddyVisible) {
          if (omega >= mode.singleFlickRadS && now - lastPeakTime >= SINGLE_FLICK_COOLDOWN_MS) {
            dispatchShake(now)
          } else if (omega >= mode.gyroThresholdRadS) {
            registerPeakAndMaybeShake(now)
          }
        }
      }

      Sensor.TYPE_LINEAR_ACCELERATION -> {
        val mag = sqrt(x * x + y * y + z * z)
        if (gyroscope == null || mode == GyroscopicMode.OFF) {
          val norm = (mag / (mode.accelThresholdMps2 * 1.6f)).coerceIn(0f, 1f)
          smoothedLevel = (smoothedLevel * 0.65f + norm * 0.35f).coerceIn(0f, 1f)
          pushTelemetryThrottled(now)
        }
        if (wakeArmed || buddyVisible) {
          val threshold = if (buddyVisible) mode.accelThresholdMps2 * 1.25f else mode.accelThresholdMps2
          if (mag >= threshold * 1.95f && now - lastPeakTime >= SINGLE_FLICK_COOLDOWN_MS) {
            dispatchShake(now)
          } else if (mag >= threshold) {
            registerPeakAndMaybeShake(now)
          }
        }
      }

      Sensor.TYPE_ACCELEROMETER -> {
        if (!hasGravitySeed) {
          gravity[0] = x
          gravity[1] = y
          gravity[2] = z
          hasGravitySeed = true
          return
        }
        val alpha = 0.88f
        gravity[0] = alpha * gravity[0] + (1f - alpha) * x
        gravity[1] = alpha * gravity[1] + (1f - alpha) * y
        gravity[2] = alpha * gravity[2] + (1f - alpha) * z

        // Subtle gravity tilt when gyroscope is absent or steady
        if (gyroscope == null && mode != GyroscopicMode.OFF) {
          latestTiltX = (-gravity[0] / 9.81f).coerceIn(-1f, 1f)
          latestTiltY = ((gravity[1] - 4.5f) / 9.81f).coerceIn(-1f, 1f)
        }

        val lx = x - gravity[0]
        val ly = y - gravity[1]
        val lz = z - gravity[2]
        val deltaMag = sqrt(lx * lx + ly * ly + lz * lz)

        if (gyroscope == null && linearAccel == null) {
          val norm = (deltaMag / (mode.accelThresholdMps2 * 1.6f)).coerceIn(0f, 1f)
          smoothedLevel = (smoothedLevel * 0.65f + norm * 0.35f).coerceIn(0f, 1f)
          pushTelemetryThrottled(now)
        }

        if ((wakeArmed || buddyVisible) && linearAccel == null) {
          val threshold = if (buddyVisible) mode.accelThresholdMps2 * 1.25f else mode.accelThresholdMps2
          if (deltaMag >= threshold * 1.95f && now - lastPeakTime >= SINGLE_FLICK_COOLDOWN_MS) {
            dispatchShake(now)
          } else if (deltaMag >= threshold) {
            registerPeakAndMaybeShake(now)
          }
        } else if (abs(smoothedLevel) > 0.01f && now - lastTelemetryPushMs > 60L) {
          // Decay level gently when stationary
          smoothedLevel *= 0.90f
          pushTelemetryThrottled(now)
        }
      }
    }
  }

  private fun pushTelemetryThrottled(now: Long) {
    if (now - lastTelemetryPushMs >= 32L) {
      lastTelemetryPushMs = now
      RuntimeOverlayBus.setGyroTelemetry(smoothedLevel, latestTiltX, latestTiltY)
    }
  }

  private fun registerPeakAndMaybeShake(now: Long) {
    if (now - lastPeakTime < PEAK_DEBOUNCE_MS) return
    lastPeakTime = now
    if (firstPeakInWindowTime == 0L || now - firstPeakInWindowTime > DOUBLE_SHAKE_WINDOW_MS) {
      firstPeakInWindowTime = now
    } else {
      dispatchShake(now)
    }
  }

  private fun dispatchShake(now: Long) {
    firstPeakInWindowTime = 0L
    lastPeakTime = now
    if (wakeArmed && !buddyVisible) {
      wakeArmed = false
      buddyVisible = true
      onDoubleShake()
    } else if (buddyVisible && now - lastVisibleShakeAtMs >= VISIBLE_SHAKE_COOLDOWN_MS) {
      lastVisibleShakeAtMs = now
      onVisibleShake()
    }
  }

  override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}

  companion object {
    private const val PEAK_DEBOUNCE_MS = 140L
    private const val SINGLE_FLICK_COOLDOWN_MS = 350L
    private const val DOUBLE_SHAKE_WINDOW_MS = 1650L
    private const val VISIBLE_SHAKE_COOLDOWN_MS = 2600L
  }
}
