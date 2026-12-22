package com.example.data

import com.example.data.local.ReminderEntity
import com.example.data.model.CreditSaverStats
import com.example.data.model.CursorMode
import com.example.data.model.OverlayRuntimeState
import com.example.data.model.RoamieMood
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

data class GazeTarget(
  val xNorm: Int = 500,
  val yNorm: Int = 500,
  val activityLabel: String = "",
  val updatedAtMs: Long = 0L,
)

data class BuddyPositionNorm(
  val xNorm: Int = 880,
  val yNorm: Int = 360,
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

data class DynamicErrorNotice(
  val shortTitle: String,
  val details: String,
  val retryPrompt: String? = null,
  val includeScreenOnRetry: Boolean = false,
  val createdAtMs: Long = System.currentTimeMillis(),
)

data class MoodOverrideState(
  val mood: RoamieMood,
  val untilMs: Long,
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

  private val _gazeTarget = MutableStateFlow(GazeTarget())
  val gazeTarget: StateFlow<GazeTarget> = _gazeTarget.asStateFlow()

  private val _buddyPosition = MutableStateFlow(BuddyPositionNorm())
  val buddyPosition: StateFlow<BuddyPositionNorm> = _buddyPosition.asStateFlow()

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

  private val _wakeStatusText = MutableStateFlow("Paused")
  val wakeStatusText: StateFlow<String> = _wakeStatusText.asStateFlow()

  private val _wakeLastHeard = MutableStateFlow("")
  val wakeLastHeard: StateFlow<String> = _wakeLastHeard.asStateFlow()

  private val _wakeRmsLevel = MutableStateFlow(0f)
  val wakeRmsLevel: StateFlow<Float> = _wakeRmsLevel.asStateFlow()

  private val _dynamicError = MutableStateFlow<DynamicErrorNotice?>(null)
  val dynamicError: StateFlow<DynamicErrorNotice?> = _dynamicError.asStateFlow()

  private val _moodOverride = MutableStateFlow<MoodOverrideState?>(null)
  val moodOverride: StateFlow<MoodOverrideState?> = _moodOverride.asStateFlow()

  private val _creditSaverStats = MutableStateFlow(CreditSaverStats())
  val creditSaverStats: StateFlow<CreditSaverStats> = _creditSaverStats.asStateFlow()

  private val _stopRequestedTimestamp = MutableStateFlow(0L)
  val stopRequestedTimestamp: StateFlow<Long> = _stopRequestedTimestamp.asStateFlow()

  private val _streamingPartialText = MutableStateFlow("")
  val streamingPartialText: StateFlow<String> = _streamingPartialText.asStateFlow()

  private val _activeVoiceModeLabel = MutableStateFlow("Android TTS")
  val activeVoiceModeLabel: StateFlow<String> = _activeVoiceModeLabel.asStateFlow()

  private val _isGeminiLiveConnected = MutableStateFlow(false)
  val isGeminiLiveConnected: StateFlow<Boolean> = _isGeminiLiveConnected.asStateFlow()

  private val _dizzyDriftTriggerTimestamp = MutableStateFlow(0L)
  val dizzyDriftTriggerTimestamp: StateFlow<Long> = _dizzyDriftTriggerTimestamp.asStateFlow()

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

  fun reportActivityFocus(normX: Int, normY: Int, label: String = "") {
    _gazeTarget.value =
      GazeTarget(
        xNorm = normX.coerceIn(0, 1000),
        yNorm = normY.coerceIn(0, 1000),
        activityLabel = label.take(40),
        updatedAtMs = System.currentTimeMillis(),
      )
  }

  fun updateBuddyPosition(
    winX: Int,
    winY: Int,
    buddySizePx: Int,
    screenWidth: Int,
    screenHeight: Int,
  ) {
    val safeW = screenWidth.coerceAtLeast(1)
    val safeH = screenHeight.coerceAtLeast(1)
    val cx = (((winX + buddySizePx / 2f) / safeW) * 1000f).toInt().coerceIn(0, 1000)
    val cy = (((winY + buddySizePx / 2f) / safeH) * 1000f).toInt().coerceIn(0, 1000)
    _buddyPosition.value = BuddyPositionNorm(cx, cy)
  }

  fun setWakeWordActive(active: Boolean) {
    _wakeWordActive.value = active
  }

  fun setWakeStatusText(status: String) {
    _wakeStatusText.value = status
  }

  fun setWakeLastHeard(text: String) {
    _wakeLastHeard.value = text.take(80)
  }

  fun setWakeRmsLevel(level: Float) {
    _wakeRmsLevel.value = level.coerceIn(0f, 1f)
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
    val safeX = targetX.coerceIn(10, 990)
    val safeY = targetY.coerceIn(10, 990)
    _cursorState.value =
      CursorVisualState(
        visible = true,
        mode = mode,
        targetX = safeX,
        targetY = safeY,
        label = label,
        scrollDirection = scrollDirection,
        tapPulseTimestamp = if (pulseTap) System.currentTimeMillis() else _cursorState.value.tapPulseTimestamp,
      )
    reportActivityFocus(safeX, safeY, label)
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

  fun reportDynamicError(
    shortTitle: String,
    details: String,
    retryPrompt: String? = null,
    includeScreenOnRetry: Boolean = false,
  ) {
    val cleanTitle = toTwoWordErrorTitle(shortTitle)
    _dynamicError.value =
      DynamicErrorNotice(
        shortTitle = cleanTitle,
        details = details.trim().ifBlank { cleanTitle },
        retryPrompt = retryPrompt,
        includeScreenOnRetry = includeScreenOnRetry,
        createdAtMs = System.currentTimeMillis(),
      )
    _statusBanner.value = null
    triggerMood(RoamieMood.OOPS_ERROR, durationMs = 2400L)
  }

  fun clearDynamicError() {
    _dynamicError.value = null
  }

  fun triggerMood(mood: RoamieMood, durationMs: Long = 1800L) {
    _moodOverride.value = MoodOverrideState(mood = mood, untilMs = System.currentTimeMillis() + durationMs)
  }

  fun clearMoodOverride() {
    _moodOverride.value = null
  }

  fun classifyShortErrorTitle(rawMessage: String?, fallback: String = "API Error"): String {
    val msg = rawMessage.orEmpty().lowercase()
    return when {
      msg.contains("image") && (msg.contains("fail") || msg.contains("returned text") || msg.contains("empty")) -> "Image Failed"
      msg.contains("401") || msg.contains("403") || msg.contains("api key") || msg.contains("invalid") && msg.contains("key") -> "Key Invalid"
      msg.contains("429") || msg.contains("quota") || msg.contains("rate") -> "Quota Hit"
      msg.contains("offline") || msg.contains("unable to resolve host") || msg.contains("timeout") || msg.contains("network") -> "Net Offline"
      msg.contains("screen") || msg.contains("projection") -> "No Screen"
      msg.contains("accessibility") || msg.contains("tap") -> "Tap Failed"
      else -> toTwoWordErrorTitle(fallback)
    }
  }

  private fun toTwoWordErrorTitle(raw: String): String {
    val words = raw.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
    return when {
      words.isEmpty() -> "API Error"
      words.size == 1 -> words[0].take(16)
      else -> "${words[0]} ${words[1]}".take(20)
    }
  }

  fun setHasScreenVisionGrant(granted: Boolean) {
    _hasScreenVisionGrant.value = granted
  }

  fun setAccessibilityConnected(connected: Boolean) {
    _accessibilityConnected.value = connected
  }

  fun recordLocalFastHit(estimatedTokensSaved: Long = 850L) {
    val cur = _creditSaverStats.value
    _creditSaverStats.value = cur.copy(
      localFastHits = cur.localFastHits + 1,
      estimatedTokensSaved = cur.estimatedTokensSaved + estimatedTokensSaved,
      activeRouterLabel = "Local Fast",
    )
  }

  fun recordVisionSkip(estimatedTokensSaved: Long = 1200L) {
    val cur = _creditSaverStats.value
    _creditSaverStats.value = cur.copy(
      visionSkips = cur.visionSkips + 1,
      estimatedTokensSaved = cur.estimatedTokensSaved + estimatedTokensSaved,
    )
  }

  fun recordTokensSaved(tokens: Long) {
    if (tokens <= 0L) return
    val cur = _creditSaverStats.value
    _creditSaverStats.value = cur.copy(estimatedTokensSaved = cur.estimatedTokensSaved + tokens)
  }

  fun setActiveRouterTelemetry(label: String, keyIndex: Int = 0, didFailover: Boolean = false) {
    val cur = _creditSaverStats.value
    _creditSaverStats.value = cur.copy(
      activeRouterLabel = label.take(28),
      activeKeyIndex = keyIndex,
      failoverCount = if (didFailover) cur.failoverCount + 1 else cur.failoverCount,
    )
  }

  fun resetCreditSaverStats() {
    _creditSaverStats.value = CreditSaverStats()
  }

  fun requestStop() {
    _stopRequestedTimestamp.value = System.currentTimeMillis()
  }

  fun clearStop() {
    _stopRequestedTimestamp.value = 0L
  }

  fun isStopRequestedSince(startedAtMs: Long): Boolean =
    _stopRequestedTimestamp.value >= startedAtMs && _stopRequestedTimestamp.value > 0L

  fun setStreamingPartialText(text: String) {
    _streamingPartialText.value = text
  }

  fun setActiveVoiceModeLabel(label: String) {
    _activeVoiceModeLabel.value = label
  }

  fun setGeminiLiveConnected(connected: Boolean) {
    _isGeminiLiveConnected.value = connected
  }

  fun triggerDizzyDrift(durationMs: Long = 3000L) {
    val now = System.currentTimeMillis()
    _dizzyDriftTriggerTimestamp.value = now
    _dizzyUntilMillis.value = now + durationMs
    triggerMood(RoamieMood.DIZZY_FLING, durationMs = durationMs)
  }
}
