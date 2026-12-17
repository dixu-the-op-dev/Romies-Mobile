package com.example.data

import com.example.data.local.ReminderEntity
import com.example.data.model.CursorMode
import com.example.data.model.OverlayRuntimeState
import com.example.data.model.StructuredBuddyResponse
import com.example.data.model.ToolUseAnimation
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class TapRippleIndicator(
  val x: Int,
  val y: Int,
  val label: String,
  val id: Long = System.currentTimeMillis(),
)

data class CursorVisualState(
  val visible: Boolean = false,
  val mode: CursorMode = CursorMode.POINTER,
  val targetX: Int = 500,
  val targetY: Int = 500,
  val label: String = "",
  val scrollDirection: String = "down",
  val tapPulseTimestamp: Long = 0L,
)

data class FlingParticle(
  val id: Long,
  val xPx: Float,
  val yPx: Float,
  val vxPx: Float,
  val vyPx: Float,
  val radiusDp: Float,
  val createdAtMs: Long,
)

object RuntimeOverlayBus {
  private val _overlayState = MutableStateFlow(OverlayRuntimeState.OFF)
  val overlayState: StateFlow<OverlayRuntimeState> = _overlayState.asStateFlow()

  private val _toolAnimation = MutableStateFlow(ToolUseAnimation.NONE)
  val toolAnimation: StateFlow<ToolUseAnimation> = _toolAnimation.asStateFlow()

  private val _snoozeUntilMillis = MutableStateFlow(0L)
  val snoozeUntilMillis: StateFlow<Long> = _snoozeUntilMillis.asStateFlow()

  private val _audioAmplitude = MutableStateFlow(0f)
  val audioAmplitude: StateFlow<Float> = _audioAmplitude.asStateFlow()

  private val _liveTranscript = MutableStateFlow("")
  val liveTranscript: StateFlow<String> = _liveTranscript.asStateFlow()

  private val _listeningHint = MutableStateFlow("Listening...")
  val listeningHint: StateFlow<String> = _listeningHint.asStateFlow()

  private val _latestResponse = MutableStateFlow<StructuredBuddyResponse?>(null)
  val latestResponse: StateFlow<StructuredBuddyResponse?> = _latestResponse.asStateFlow()

  private val _walkthroughStepIndex = MutableStateFlow(0)
  val walkthroughStepIndex: StateFlow<Int> = _walkthroughStepIndex.asStateFlow()

  private val _activeTapRipple = MutableStateFlow<TapRippleIndicator?>(null)
  val activeTapRipple: StateFlow<TapRippleIndicator?> = _activeTapRipple.asStateFlow()

  private val _cursorState = MutableStateFlow(CursorVisualState())
  val cursorState: StateFlow<CursorVisualState> = _cursorState.asStateFlow()

  private val _flingParticles = MutableStateFlow<List<FlingParticle>>(emptyList())
  val flingParticles: StateFlow<List<FlingParticle>> = _flingParticles.asStateFlow()

  private val _dizzyUntilMillis = MutableStateFlow(0L)
  val dizzyUntilMillis: StateFlow<Long> = _dizzyUntilMillis.asStateFlow()

  private val _activeNudge = MutableStateFlow<ReminderEntity?>(null)
  val activeNudge: StateFlow<ReminderEntity?> = _activeNudge.asStateFlow()

  private val _statusBanner = MutableStateFlow<String?>(null)
  val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

  private val _hasScreenVisionGrant = MutableStateFlow(false)
  val hasScreenVisionGrant: StateFlow<Boolean> = _hasScreenVisionGrant.asStateFlow()

  private val _accessibilityConnected = MutableStateFlow(false)
  val accessibilityConnected: StateFlow<Boolean> = _accessibilityConnected.asStateFlow()

  private val _wakeBurstTimestamp = MutableStateFlow(0L)
  val wakeBurstTimestamp: StateFlow<Long> = _wakeBurstTimestamp.asStateFlow()

  private val _tapHopTimestamp = MutableStateFlow(0L)
  val tapHopTimestamp: StateFlow<Long> = _tapHopTimestamp.asStateFlow()

  private val _gyroLevel = MutableStateFlow(0f)
  val gyroLevel: StateFlow<Float> = _gyroLevel.asStateFlow()

  private val _gyroTiltX = MutableStateFlow(0f)
  val gyroTiltX: StateFlow<Float> = _gyroTiltX.asStateFlow()

  private val _gyroTiltY = MutableStateFlow(0f)
  val gyroTiltY: StateFlow<Float> = _gyroTiltY.asStateFlow()

  private val _wakeWordActive = MutableStateFlow(false)
  val wakeWordActive: StateFlow<Boolean> = _wakeWordActive.asStateFlow()

  fun setOverlayState(state: OverlayRuntimeState) {
    _overlayState.value = state
  }

  fun triggerWakeBurst() {
    _wakeBurstTimestamp.value = System.currentTimeMillis()
  }

  fun triggerTapHop() {
    _tapHopTimestamp.value = System.currentTimeMillis()
  }

  fun triggerDizzy(durationMs: Long = 1350L) {
    _dizzyUntilMillis.value = System.currentTimeMillis() + durationMs
  }

  fun clearDizzy() {
    _dizzyUntilMillis.value = 0L
  }

  fun setGyroTelemetry(level: Float, tiltX: Float, tiltY: Float) {
    _gyroLevel.value = level.coerceIn(0f, 1f)
    _gyroTiltX.value = tiltX.coerceIn(-1f, 1f)
    _gyroTiltY.value = tiltY.coerceIn(-1f, 1f)
  }

  fun setWakeWordActive(active: Boolean) {
    _wakeWordActive.value = active
  }

  fun setToolAnimation(animation: ToolUseAnimation) {
    _toolAnimation.value = animation
  }

  fun setSnoozeUntil(millis: Long) {
    _snoozeUntilMillis.value = millis
  }

  fun setAudioAmplitude(amp: Float) {
    _audioAmplitude.value = amp.coerceIn(0f, 1f)
  }

  fun setLiveTranscript(text: String) {
    _liveTranscript.value = text
  }

  fun setListeningHint(hint: String) {
    _listeningHint.value = hint
  }

  fun setCursorState(
    mode: CursorMode,
    targetX: Int = _cursorState.value.targetX,
    targetY: Int = _cursorState.value.targetY,
    label: String = "",
    scrollDirection: String = "down",
    pulseTap: Boolean = false,
  ) {
    _cursorState.value =
      CursorVisualState(
        visible = true,
        mode = mode,
        targetX = targetX.coerceIn(10, 990),
        targetY = targetY.coerceIn(10, 990),
        label = label,
        scrollDirection = scrollDirection,
        tapPulseTimestamp = if (pulseTap) System.currentTimeMillis() else _cursorState.value.tapPulseTimestamp,
      )
  }

  fun clearCursor() {
    _cursorState.value = _cursorState.value.copy(visible = false)
  }

  fun emitFlingParticles(newParticles: List<FlingParticle>) {
    val now = System.currentTimeMillis()
    val kept = _flingParticles.value.filter { now - it.createdAtMs < 650L }
    _flingParticles.value = (kept + newParticles).takeLast(48)
  }

  fun pruneExpiredFlingParticles() {
    val now = System.currentTimeMillis()
    val kept = _flingParticles.value.filter { now - it.createdAtMs < 650L }
    if (kept.size != _flingParticles.value.size) {
      _flingParticles.value = kept
    }
  }

  fun clearFlingParticles() {
    _flingParticles.value = emptyList()
  }

  fun publishResponse(response: StructuredBuddyResponse?) {
    if (response?.clearScreen == true) {
      _latestResponse.value = response.copy(walkthroughSteps = emptyList(), explainCard = null)
      _walkthroughStepIndex.value = 0
      clearCursor()
      return
    }
    _latestResponse.value = response
    _walkthroughStepIndex.value = 0
    val firstStep = response?.walkthroughSteps?.firstOrNull()
    if (firstStep != null) {
      setCursorState(CursorMode.HIGHLIGHT_RING, firstStep.x, firstStep.y, firstStep.title)
    }
  }

  fun advanceWalkthroughStep() {
    val steps = _latestResponse.value?.walkthroughSteps.orEmpty()
    if (steps.isEmpty()) return
    val next = _walkthroughStepIndex.value + 1
    if (next < steps.size) {
      _walkthroughStepIndex.value = next
      val s = steps[next]
      setCursorState(CursorMode.HIGHLIGHT_RING, s.x, s.y, s.title)
    } else {
      clearWalkthroughOnly()
    }
  }

  fun clearWalkthroughOnly() {
    val current = _latestResponse.value
    if (current != null) {
      _latestResponse.value = current.copy(walkthroughSteps = emptyList())
    }
    _walkthroughStepIndex.value = 0
    clearCursor()
    if (_overlayState.value == OverlayRuntimeState.GUIDING) {
      _overlayState.value = OverlayRuntimeState.ACTIVE
    }
  }

  fun clearAllDrawings() {
    _latestResponse.value = null
    _walkthroughStepIndex.value = 0
    _activeTapRipple.value = null
    clearCursor()
    if (_overlayState.value == OverlayRuntimeState.GUIDING) {
      _overlayState.value = OverlayRuntimeState.ACTIVE
    }
  }

  fun showTapRipple(x: Int, y: Int, label: String) {
    _activeTapRipple.value = TapRippleIndicator(x, y, label)
    setCursorState(CursorMode.POINTER, x, y, label, pulseTap = true)
  }

  fun clearTapRipple() {
    _activeTapRipple.value = null
  }

  fun setActiveNudge(reminder: ReminderEntity?) {
    _activeNudge.value = reminder
  }

  fun setStatusBanner(message: String?) {
    _statusBanner.value = message
  }

  fun setHasScreenVisionGrant(granted: Boolean) {
    _hasScreenVisionGrant.value = granted
  }

  fun setAccessibilityConnected(connected: Boolean) {
    _accessibilityConnected.value = connected
  }
}
