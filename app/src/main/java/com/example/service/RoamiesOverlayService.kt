package com.example.service

import android.annotation.SuppressLint
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.content.res.Configuration
import android.graphics.PixelFormat
import android.net.Uri
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import android.util.Base64
import android.util.DisplayMetrics
import android.view.Gravity
import android.view.MotionEvent
import android.view.VelocityTracker
import android.view.View
import android.view.ViewConfiguration
import android.view.WindowManager
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.ComposeView
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.example.MainActivity
import com.example.R
import com.example.RoamiesApplication
import com.example.data.FlingParticle
import com.example.data.RuntimeOverlayBus
import com.example.data.local.McpServerEntity
import com.example.data.local.ReminderEntity
import com.example.data.local.RoamiesPreferences
import com.example.data.model.CursorMode
import com.example.data.model.DeviceAction
import com.example.data.model.ExplainCardContent
import com.example.data.model.GyroscopicMode
import com.example.data.model.LlmProvider
import com.example.data.model.OverlayRuntimeState
import com.example.data.model.StructuredBuddyResponse
import com.example.data.model.ToolUseAnimation
import com.example.reminders.ReminderScheduler
import com.example.ui.theme.RoamiesMobileTheme
import com.example.voice.WakeWordMatch
import java.util.Calendar
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.random.Random
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class OverlayLifecycleOwner :
  LifecycleOwner, SavedStateRegistryOwner, ViewModelStoreOwner {
  private val lifecycleRegistry = LifecycleRegistry(this)
  private val savedStateRegistryController = SavedStateRegistryController.create(this)
  override val viewModelStore = ViewModelStore()

  override val lifecycle: Lifecycle
    get() = lifecycleRegistry

  override val savedStateRegistry: SavedStateRegistry
    get() = savedStateRegistryController.savedStateRegistry

  fun onCreate() {
    savedStateRegistryController.performRestore(null)
    lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_CREATE)
    lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_START)
    lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_RESUME)
  }

  fun onDestroy() {
    lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_PAUSE)
    lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_STOP)
    lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_DESTROY)
    viewModelStore.clear()
  }
}

class RoamiesOverlayService : Service() {

  private lateinit var app: RoamiesApplication
  private lateinit var windowManager: WindowManager
  private lateinit var screenCapturer: ScreenVisionCapturer
  private lateinit var shakeDetector: ShakeDetector
  private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

  private var buddyView: ComposeView? = null
  private var buddyParams: WindowManager.LayoutParams? = null
  private var buddyLifecycle: OverlayLifecycleOwner? = null

  private var dockView: ComposeView? = null
  private var dockParams: WindowManager.LayoutParams? = null
  private var dockLifecycle: OverlayLifecycleOwner? = null

  private var guidanceView: ComposeView? = null
  private var guidanceLifecycle: OverlayLifecycleOwner? = null

  private var cursorView: ComposeView? = null
  private var cursorLifecycle: OverlayLifecycleOwner? = null

  private var snoozeView: ComposeView? = null
  private var snoozeLifecycle: OverlayLifecycleOwner? = null

  private var isDragging by mutableStateOf(false)
  private var isInSnoozeZone by mutableStateOf(false)
  private var showTextInput by mutableStateOf(false)
  private var holdProgress by mutableFloatStateOf(0f)

  private var holdJob: Job? = null
  private var singleTapJob: Job? = null
  private var snoozeJob: Job? = null
  private var snapJob: Job? = null
  private var flingJob: Job? = null

  private var screenWidthPx = 1080
  private var screenHeightPx = 2400
  private var densityDpi = 420
  private var buddySizePx = 180
  private var touchSlopPx = 24f
  private var latestPrefs = RoamiesPreferences()
  private var cursorPassthroughActive = false

  override fun onBind(intent: Intent?): IBinder? = null

  override fun onCreate() {
    super.onCreate()
    app = applicationContext as RoamiesApplication
    windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager
    screenCapturer = ScreenVisionCapturer(this)
    touchSlopPx = ViewConfiguration.get(this).scaledTouchSlop.toFloat().coerceAtLeast(16f)
    shakeDetector = ShakeDetector(this) { serviceScope.launch { wakeFromSnooze() } }
    refreshScreenMetrics()

    promoteForeground(includeMediaProjection = false, isSnoozed = false)

    if (!Settings.canDrawOverlays(this)) {
      RuntimeOverlayBus.setStatusBanner("Grant Display over other apps to summon your buddy.")
      stopSelf()
      return
    }

    setupOverlayWindows()
    RuntimeOverlayBus.setSnoozeUntil(0L)
    RuntimeOverlayBus.setToolAnimation(ToolUseAnimation.NONE)
    RuntimeOverlayBus.setOverlayState(OverlayRuntimeState.ACTIVE)
    RuntimeOverlayBus.triggerWakeBurst()

    serviceScope.launch {
      app.repository.preferencesFlow.collect { prefs ->
        latestPrefs = prefs
        buddySizePx = (prefs.buddySize.dpValue * resources.displayMetrics.density).roundToInt()
        clampBuddyInsideScreen()
        applyOverlayTouchability()
        shakeDetector.setMode(prefs.gyroscopicMode)
        if (RuntimeOverlayBus.overlayState.value != OverlayRuntimeState.SNOOZED) {
          if (prefs.gyroscopicMode != GyroscopicMode.OFF) {
            shakeDetector.startParallaxOnly()
          } else {
            shakeDetector.stop()
          }
        }
        promoteForeground(
          includeMediaProjection = screenCapturer.hasActiveProjection,
          isSnoozed = RuntimeOverlayBus.overlayState.value == OverlayRuntimeState.SNOOZED,
          includeMicrophone = prefs.wakeWordEnabled && app.voiceController.hasMicPermission(),
        )
        syncWakeWordListener()
      }
    }

    serviceScope.launch {
      RuntimeOverlayBus.latestResponse.collect { resp ->
        val showLayer =
          resp?.walkthroughSteps?.isNotEmpty() == true ||
            RuntimeOverlayBus.activeTapRipple.value != null
        updateGuidanceOverlayVisibility(showLayer)
        updateDockVisibilityAndFocus()
      }
    }

    serviceScope.launch {
      RuntimeOverlayBus.activeTapRipple.collect { ripple ->
        val showLayer =
          ripple != null ||
            RuntimeOverlayBus.latestResponse.value?.walkthroughSteps?.isNotEmpty() == true
        updateGuidanceOverlayVisibility(showLayer)
      }
    }

    serviceScope.launch {
      RuntimeOverlayBus.activeNudge.collect { updateDockVisibilityAndFocus() }
    }

    serviceScope.launch {
      RuntimeOverlayBus.statusBanner.collect { updateDockVisibilityAndFocus() }
    }

    serviceScope.launch {
      RuntimeOverlayBus.overlayState.collect {
        updateDockVisibilityAndFocus()
        syncWakeWordListener()
      }
    }

    serviceScope.launch {
      RuntimeOverlayBus.cursorState.collect { st ->
        updateCursorOverlayVisibility(st.visible || RuntimeOverlayBus.flingParticles.value.isNotEmpty())
      }
    }

    serviceScope.launch {
      RuntimeOverlayBus.flingParticles.collect { list ->
        updateCursorOverlayVisibility(list.isNotEmpty() || RuntimeOverlayBus.cursorState.value.visible)
      }
    }
  }

  override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
    when (intent?.action) {
      ACTION_STOP_OVERLAY -> {
        stopSelf()
        return START_NOT_STICKY
      }
      ACTION_SNOOZE_BUDDY -> snoozeForFiveMinutes()
      ACTION_WAKE_BUDDY,
      ACTION_SUMMON_BUDDY -> wakeFromSnooze()
      ACTION_START_TALK_VOICE -> {
        wakeFromSnooze()
        promoteForeground(
          includeMediaProjection = screenCapturer.hasActiveProjection,
          includeMicrophone = app.voiceController.hasMicPermission(),
          isSnoozed = false,
        )
        handleTalkGesture()
      }
      ACTION_START_ASK_SCREEN_VOICE -> {
        wakeFromSnooze()
        promoteForeground(
          includeMediaProjection = screenCapturer.hasActiveProjection,
          includeMicrophone = app.voiceController.hasMicPermission(),
          isSnoozed = false,
        )
        handleAskScreenGesture()
      }
      ACTION_CLEAR_SCREEN -> {
        RuntimeOverlayBus.clearAllDrawings()
        showTextInput = false
        updateDockVisibilityAndFocus()
      }
      ACTION_SET_MEDIA_PROJECTION -> {
        val code = intent.getIntExtra(EXTRA_RESULT_CODE, Int.MIN_VALUE)
        val data: Intent? =
          if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent.getParcelableExtra(EXTRA_RESULT_DATA, Intent::class.java)
          } else {
            @Suppress("DEPRECATION") intent.getParcelableExtra(EXTRA_RESULT_DATA)
          }
        if (data != null) {
          promoteForeground(
            includeMediaProjection = true,
            isSnoozed = RuntimeOverlayBus.overlayState.value == OverlayRuntimeState.SNOOZED,
          )
          screenCapturer.setProjectionResult(code, data)
          val followup = intent.getStringExtra(EXTRA_FOLLOWUP_PROMPT)
          val triggerVoiceAsk = intent.getBooleanExtra(EXTRA_TRIGGER_VOICE_AFTER_GRANT, false)
          when {
            !followup.isNullOrBlank() -> submitPrompt(followup, includeScreen = true)
            triggerVoiceAsk -> startVoiceListeningForAskScreen()
            else ->
              submitPrompt(
                "Look at my screen right now and explain or guide me concisely.",
                includeScreen = true,
              )
          }
        }
      }
      ACTION_TRIGGER_NUDGE -> {
        val title = intent.getStringExtra(ReminderScheduler.EXTRA_REMINDER_TITLE) ?: "Reminder"
        if (RuntimeOverlayBus.overlayState.value == OverlayRuntimeState.SNOOZED) {
          wakeFromSnooze()
        }
        updateDockVisibilityAndFocus()
        serviceScope.launch {
          val prefs = app.repository.preferencesFlow.first()
          app.voiceController.speak(
            text = "Hey! Nudge from Roamies: $title",
            mode = prefs.voiceOutputMode,
            character = prefs.character,
            geminiApiKey = app.secureKeyStore.getGeminiApiKey(),
            geminiTtsVoice = prefs.geminiTtsVoice,
            fishApiKey = app.secureKeyStore.getFishAudioApiKey(),
            fishReferenceId = app.secureKeyStore.getFishAudioReferenceId(),
          )
        }
      }
      ACTION_SEND_PROMPT -> {
        val prompt = intent.getStringExtra(EXTRA_FOLLOWUP_PROMPT).orEmpty()
        val withScreen = intent.getBooleanExtra(EXTRA_WITH_SCREEN, false)
        if (prompt.isNotBlank()) {
          if (RuntimeOverlayBus.overlayState.value == OverlayRuntimeState.SNOOZED) {
            wakeFromSnooze()
          }
          submitPrompt(prompt, includeScreen = withScreen)
        }
      }
    }
    return START_STICKY
  }

  override fun onTaskRemoved(rootIntent: Intent?) {
    // Keep floating companion alive when user swipes MainActivity from Recents
    super.onTaskRemoved(rootIntent)
  }

  override fun onConfigurationChanged(newConfig: Configuration) {
    super.onConfigurationChanged(newConfig)
    refreshScreenMetrics()
    clampBuddyInsideScreen()
    clampDockInsideScreen()
  }

  private fun refreshScreenMetrics() {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
      val bounds = windowManager.currentWindowMetrics.bounds
      screenWidthPx = bounds.width().coerceAtLeast(320)
      screenHeightPx = bounds.height().coerceAtLeast(480)
      densityDpi = resources.configuration.densityDpi
    } else {
      val dm = DisplayMetrics()
      @Suppress("DEPRECATION") windowManager.defaultDisplay.getMetrics(dm)
      screenWidthPx = dm.widthPixels.coerceAtLeast(320)
      screenHeightPx = dm.heightPixels.coerceAtLeast(480)
      densityDpi = dm.densityDpi
    }
  }

  private fun promoteForeground(
    includeMediaProjection: Boolean,
    isSnoozed: Boolean,
    includeMicrophone: Boolean = false,
  ) {
    val openIntent =
      Intent(this, MainActivity::class.java).apply {
        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
      }
    val pendingOpen =
      PendingIntent.getActivity(
        this,
        42,
        openIntent,
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
      )

    val wakeOrStopIntent =
      Intent(this, RoamiesOverlayService::class.java).apply {
        action = if (isSnoozed) ACTION_WAKE_BUDDY else ACTION_STOP_OVERLAY
      }
    val pendingAction =
      PendingIntent.getService(
        this,
        43,
        wakeOrStopIntent,
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
      )

    val notification =
      NotificationCompat.Builder(this, RoamiesApplication.CHANNEL_OVERLAY)
        .setSmallIcon(R.mipmap.ic_launcher)
        .setContentTitle(if (isSnoozed) "Roamies Snoozed (5m)" else "Roamies Mobile Active")
        .setContentText(
          if (isSnoozed) "Shake or flick wrist (gyroscopic wake) or tap Wake Now"
          else "1x Tap: Talk • 2x Tap: Ask Screen • 3s Hold: Type • Drag down: Snooze"
        )
        .setOngoing(true)
        .setContentIntent(pendingOpen)
        .addAction(0, if (isSnoozed) "Wake Now" else "Stop", pendingAction)
        .build()

    val fgsType =
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
        var types = ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
        if (includeMediaProjection) {
          types = types or ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION
        }
        if (includeMicrophone && app.voiceController.hasMicPermission()) {
          types = types or ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
        }
        types
      } else 0

    runCatching {
      ServiceCompat.startForeground(this, NOTIFICATION_ID, notification, fgsType)
    }.onFailure {
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
        runCatching {
          ServiceCompat.startForeground(
            this,
            NOTIFICATION_ID,
            notification,
            ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE,
          )
        }
      }
    }
  }

  @SuppressLint("ClickableViewAccessibility")
  private fun setupOverlayWindows() {
    val bLifecycle = OverlayLifecycleOwner().also { it.onCreate() }
    buddyLifecycle = bLifecycle
    val marginPx = (14 * resources.displayMetrics.density).roundToInt()
    val baseBuddyFlags =
      WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS
    val bParams =
      WindowManager.LayoutParams(
        WindowManager.LayoutParams.WRAP_CONTENT,
        WindowManager.LayoutParams.WRAP_CONTENT,
        WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
        if (latestPrefs.buddyTouchThrough || cursorPassthroughActive) {
          baseBuddyFlags or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
        } else {
          baseBuddyFlags
        },
        PixelFormat.TRANSLUCENT,
      ).apply {
        gravity = Gravity.TOP or Gravity.START
        x = screenWidthPx - buddySizePx - marginPx
        y = (screenHeightPx * 0.34f).roundToInt()
      }
    buddyParams = bParams

    val bView =
      ComposeView(this).apply {
        setViewTreeLifecycleOwner(bLifecycle)
        setViewTreeSavedStateRegistryOwner(bLifecycle)
        setViewTreeViewModelStoreOwner(bLifecycle)
        setContent {
          val prefs by app.repository.preferencesFlow.collectAsState(
            initial = RoamiesPreferences()
          )
          val runtimeState by RuntimeOverlayBus.overlayState.collectAsState()
          val toolAnim by RuntimeOverlayBus.toolAnimation.collectAsState()
          val amp by RuntimeOverlayBus.audioAmplitude.collectAsState()
          val wakeBurstTs by RuntimeOverlayBus.wakeBurstTimestamp.collectAsState()
          val tapHopTs by RuntimeOverlayBus.tapHopTimestamp.collectAsState()
          val dizzyUntil by RuntimeOverlayBus.dizzyUntilMillis.collectAsState()

          RoamiesMobileTheme(themeMode = prefs.themeMode) {
            FloatingBuddyVisual(
              character = prefs.character,
              sizeDp = prefs.buddySize.dpValue,
              opacity = prefs.overlayOpacity,
              ledGlowIntensity = prefs.ledGlowIntensity,
              audioAmplitude = amp,
              runtimeState = runtimeState,
              toolAnimation = toolAnim,
              isSnoozeTargeted = isInSnoozeZone,
              dizzyUntilMillis = dizzyUntil,
              holdProgress = holdProgress,
              wakeBurstTimestamp = wakeBurstTs,
              tapHopTimestamp = tapHopTs,
            )
          }
        }
      }

    // Exact 5-Gesture State Machine + VelocityTracker Fling Physics
    var downRawX = 0f
    var downRawY = 0f
    var startWinX = 0
    var startWinY = 0
    var downTimeMs = 0L
    var movedBeyondSlop = false
    var holdTriggered = false
    var lastTapUpTimeMs = 0L
    var velocityTracker: VelocityTracker? = null

    bView.setOnTouchListener { view, event ->
      val p = buddyParams ?: return@setOnTouchListener false
      when (event.actionMasked) {
        MotionEvent.ACTION_DOWN -> {
          snapJob?.cancel()
          flingJob?.cancel()
          velocityTracker?.recycle()
          velocityTracker = VelocityTracker.obtain()
          val rawEv = MotionEvent.obtain(event)
          rawEv.setLocation(event.rawX, event.rawY)
          velocityTracker?.addMovement(rawEv)
          rawEv.recycle()

          downRawX = event.rawX
          downRawY = event.rawY
          startWinX = p.x
          startWinY = p.y
          downTimeMs = System.currentTimeMillis()
          movedBeyondSlop = false
          holdTriggered = false
          isInSnoozeZone = false
          holdProgress = 0f

          holdJob?.cancel()
          holdJob =
            serviceScope.launch {
              delay(400L)
              val startHold = System.currentTimeMillis()
              val durationMs = 2600L // 400ms + 2600ms = 3000ms static hold
              while (!movedBeyondSlop) {
                val elapsed = System.currentTimeMillis() - startHold
                val frac = (elapsed.toFloat() / durationMs).coerceIn(0f, 1f)
                holdProgress = frac
                if (frac >= 1f) {
                  holdTriggered = true
                  holdProgress = 0f
                  singleTapJob?.cancel()
                  openTypeInputBar()
                  break
                }
                delay(16L)
              }
            }
          true
        }
        MotionEvent.ACTION_MOVE -> {
          val rawEv = MotionEvent.obtain(event)
          rawEv.setLocation(event.rawX, event.rawY)
          velocityTracker?.addMovement(rawEv)
          rawEv.recycle()

          val dx = event.rawX - downRawX
          val dy = event.rawY - downRawY
          if (!movedBeyondSlop && hypot(dx.toDouble(), dy.toDouble()) > touchSlopPx) {
            movedBeyondSlop = true
            holdJob?.cancel()
            holdProgress = 0f
            singleTapJob?.cancel()
            isDragging = true
            showSnoozeZone(true)
          }
          if (movedBeyondSlop && !holdTriggered) {
            p.x = (startWinX + dx.roundToInt()).coerceIn(0, (screenWidthPx - buddySizePx).coerceAtLeast(0))
            p.y = (startWinY + dy.roundToInt()).coerceIn(0, (screenHeightPx - buddySizePx).coerceAtLeast(0))
            try {
              windowManager.updateViewLayout(view, p)
            } catch (_: Exception) {}

            // Tight hitbox directly matching the bottom Snooze pill; requires intentional drag (>= 160ms)
            val dragElapsedMs = System.currentTimeMillis() - downTimeMs
            val density = resources.displayMetrics.density
            val centerX = p.x + buddySizePx / 2f
            val centerY = p.y + buddySizePx / 2f
            val targetX = screenWidthPx / 2f
            val targetY = screenHeightPx - (64f * density)
            val halfW = 68f * density
            val halfH = 36f * density
            isInSnoozeZone =
              dragElapsedMs >= 160L &&
                abs(centerX - targetX) <= halfW &&
                abs(centerY - targetY) <= halfH
          }
          true
        }
        MotionEvent.ACTION_UP,
        MotionEvent.ACTION_CANCEL -> {
          holdJob?.cancel()
          holdProgress = 0f
          velocityTracker?.computeCurrentVelocity(1000)
          val vx = velocityTracker?.xVelocity ?: 0f
          val vy = velocityTracker?.yVelocity ?: 0f
          velocityTracker?.recycle()
          velocityTracker = null

          if (movedBeyondSlop) {
            isDragging = false
            showSnoozeZone(false)
            val speed = hypot(vx.toDouble(), vy.toDouble()).toFloat()
            val dragElapsedMs = System.currentTimeMillis() - downTimeMs
            val shouldSnooze =
              event.actionMasked == MotionEvent.ACTION_UP &&
                isInSnoozeZone &&
                speed < 520f &&
                dragElapsedMs >= 160L
            isInSnoozeZone = false
            when {
              event.actionMasked == MotionEvent.ACTION_UP && speed >= 520f -> {
                flingBuddyWithBounce(vx, vy)
              }
              shouldSnooze -> {
                snoozeForFiveMinutes()
              }
              else -> {
                snapBuddyToEdge()
              }
            }
            return@setOnTouchListener true
          }
          isInSnoozeZone = false

          if (holdTriggered || event.actionMasked == MotionEvent.ACTION_CANCEL) {
            return@setOnTouchListener true
          }

          val tapDuration = System.currentTimeMillis() - downTimeMs
          if (tapDuration < 250L) {
            val now = System.currentTimeMillis()
            if (now - lastTapUpTimeMs <= 280L) {
              lastTapUpTimeMs = 0L
              singleTapJob?.cancel()
              handleAskScreenGesture()
            } else {
              lastTapUpTimeMs = now
              singleTapJob?.cancel()
              singleTapJob =
                serviceScope.launch {
                  delay(280L)
                  handleTalkGesture()
                }
            }
          }
          true
        }
        else -> false
      }
    }

    buddyView = bView
    windowManager.addView(bView, bParams)

    val dLifecycle = OverlayLifecycleOwner().also { it.onCreate() }
    dockLifecycle = dLifecycle
    val dParams =
      WindowManager.LayoutParams(
        WindowManager.LayoutParams.WRAP_CONTENT,
        WindowManager.LayoutParams.WRAP_CONTENT,
        WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
        PixelFormat.TRANSLUCENT,
      ).apply {
        gravity = Gravity.TOP or Gravity.START
        x = marginPx
        y = (screenHeightPx * 0.14f).roundToInt()
        @Suppress("DEPRECATION")
        softInputMode = WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE
      }
    dockParams = dParams

    val dView =
      ComposeView(this).apply {
        setViewTreeLifecycleOwner(dLifecycle)
        setViewTreeSavedStateRegistryOwner(dLifecycle)
        setViewTreeViewModelStoreOwner(dLifecycle)
        setContent {
          val prefs by app.repository.preferencesFlow.collectAsState(
            initial = RoamiesPreferences()
          )
          val overlayState by RuntimeOverlayBus.overlayState.collectAsState()
          val liveTranscript by RuntimeOverlayBus.liveTranscript.collectAsState()
          val listeningHint by RuntimeOverlayBus.listeningHint.collectAsState()
          val audioAmp by RuntimeOverlayBus.audioAmplitude.collectAsState()
          val resp by RuntimeOverlayBus.latestResponse.collectAsState()
          val stepIdx by RuntimeOverlayBus.walkthroughStepIndex.collectAsState()
          val activeNudge by RuntimeOverlayBus.activeNudge.collectAsState()
          val banner by RuntimeOverlayBus.statusBanner.collectAsState()

          RoamiesMobileTheme(themeMode = prefs.themeMode) {
            FloatingTypeBarAndCards(
              isListening = overlayState == OverlayRuntimeState.LISTENING,
              liveTranscript = liveTranscript,
              listeningHint = listeningHint,
              audioAmplitude = audioAmp,
              showTextInput = showTextInput,
              explainCard = resp?.explainCard,
              walkthroughSteps = resp?.walkthroughSteps.orEmpty(),
              walkthroughIndex = stepIdx,
              activeNudge = activeNudge,
              statusBanner = banner,
              opacity = prefs.overlayOpacity,
              onCommitVoice = { app.voiceController.finishListeningAndCommit() },
              onCancelVoice = {
                app.voiceController.stopListening()
                RuntimeOverlayBus.setOverlayState(OverlayRuntimeState.ACTIVE)
              },
              onSendText = { prompt ->
                showTextInput = false
                updateDockVisibilityAndFocus()
                if (isClearScreenCommand(prompt)) {
                  RuntimeOverlayBus.clearAllDrawings()
                  updateDockVisibilityAndFocus()
                } else {
                  val looksLikeScreenQuery = containsScreenOrActionCue(prompt)
                  if (looksLikeScreenQuery && prefs.screenVisionEnabled && screenCapturer.hasActiveProjection) {
                    submitPrompt(prompt, includeScreen = true)
                  } else {
                    submitPrompt(prompt, includeScreen = false)
                  }
                }
              },
              onSwitchToVoice = {
                showTextInput = false
                updateDockVisibilityAndFocus()
                handleTalkGesture()
              },
              onCloseTextInput = {
                showTextInput = false
                updateDockVisibilityAndFocus()
              },
              onNextStep = { RuntimeOverlayBus.advanceWalkthroughStep() },
              onClearAllDrawings = {
                RuntimeOverlayBus.clearAllDrawings()
                updateDockVisibilityAndFocus()
              },
              onDismissNudge = {
                RuntimeOverlayBus.setActiveNudge(null)
                updateDockVisibilityAndFocus()
              },
              onDismissBanner = {
                RuntimeOverlayBus.setStatusBanner(null)
                updateDockVisibilityAndFocus()
              },
              onDragCardDelta = { dx, dy ->
                val p = dockParams ?: return@FloatingTypeBarAndCards
                p.x = (p.x + dx.roundToInt()).coerceIn(0, (screenWidthPx - 200).coerceAtLeast(0))
                p.y = (p.y + dy.roundToInt()).coerceIn(0, (screenHeightPx - 200).coerceAtLeast(0))
                try {
                  windowManager.updateViewLayout(this, p)
                } catch (_: Exception) {}
              },
            )
          }
        }
      }
    dockView = dView
    windowManager.addView(dView, dParams)
    updateDockVisibilityAndFocus()
  }

  private fun openTypeInputBar() {
    showTextInput = true
    updateDockVisibilityAndFocus()
  }

  private fun snoozeForFiveMinutes() {
    app.voiceController.stopListening()
    app.voiceController.stopSpeaking()
    showTextInput = false
    showSnoozeZone(false)
    buddyView?.visibility = View.GONE
    dockView?.visibility = View.GONE
    updateGuidanceOverlayVisibility(false)
    RuntimeOverlayBus.clearCursor()
    RuntimeOverlayBus.clearFlingParticles()

    val until = System.currentTimeMillis() + SNOOZE_DURATION_MS
    RuntimeOverlayBus.setSnoozeUntil(until)
    RuntimeOverlayBus.setToolAnimation(ToolUseAnimation.NONE)
    RuntimeOverlayBus.setOverlayState(OverlayRuntimeState.SNOOZED)
    promoteForeground(
      includeMediaProjection = screenCapturer.hasActiveProjection,
      isSnoozed = true,
      includeMicrophone = latestPrefs.wakeWordEnabled && app.voiceController.hasMicPermission(),
    )

    shakeDetector.start()
    syncWakeWordListener()
    snoozeJob?.cancel()
    snoozeJob =
      serviceScope.launch {
        delay(SNOOZE_DURATION_MS)
        wakeFromSnooze()
      }
  }

  private fun syncWakeWordListener() {
    val state = RuntimeOverlayBus.overlayState.value
    val shouldListen =
      latestPrefs.wakeWordEnabled &&
        app.voiceController.hasMicPermission() &&
        (state == OverlayRuntimeState.ACTIVE ||
          state == OverlayRuntimeState.SNOOZED ||
          state == OverlayRuntimeState.GUIDING)
    if (shouldListen) {
      val groqKey = app.secureKeyStore.getKeyForProvider(LlmProvider.GROQ)
      app.voiceController.startWakeWordDetection(
        mode = latestPrefs.speechInputMode,
        groqApiKey = groqKey,
      ) { match ->
        handleWakeWordDetected(match)
      }
    } else {
      app.voiceController.stopWakeWordDetection()
    }
  }

  private fun handleWakeWordDetected(match: WakeWordMatch) {
    wakeFromSnooze(bannerMessage = "Woke up: \"${match.matchedAlias}\"")
    val command = match.trailingCommand.trim()
    if (command.isNotEmpty()) {
      if (isClearScreenCommand(command)) {
        RuntimeOverlayBus.clearAllDrawings()
        updateDockVisibilityAndFocus()
      } else {
        val asksScreen = containsScreenOrActionCue(command) || latestPrefs.accessibilityControlEnabled
        submitPrompt(command, includeScreen = asksScreen && screenCapturer.hasActiveProjection)
      }
    } else {
      serviceScope.launch {
        delay(280L)
        handleTalkGesture()
      }
    }
  }

  private fun wakeFromSnooze(bannerMessage: String = "Roamies popped back up!") {
    snoozeJob?.cancel()
    snoozeJob = null
    isInSnoozeZone = false
    shakeDetector.stopWakeListening()
    RuntimeOverlayBus.setSnoozeUntil(0L)
    if (RuntimeOverlayBus.overlayState.value == OverlayRuntimeState.SNOOZED ||
      buddyView?.visibility != View.VISIBLE
    ) {
      buddyView?.visibility = View.VISIBLE
      clampBuddyInsideScreen()
      updateDockVisibilityAndFocus()
      RuntimeOverlayBus.setOverlayState(OverlayRuntimeState.ACTIVE)
      RuntimeOverlayBus.triggerWakeBurst()
      emitPopUpWakeParticles()
      RuntimeOverlayBus.setStatusBanner(bannerMessage)
      serviceScope.launch {
        delay(2000L)
        if (RuntimeOverlayBus.statusBanner.value == bannerMessage) {
          RuntimeOverlayBus.setStatusBanner(null)
        }
      }
      promoteForeground(
        includeMediaProjection = screenCapturer.hasActiveProjection,
        isSnoozed = false,
        includeMicrophone = latestPrefs.wakeWordEnabled && app.voiceController.hasMicPermission(),
      )
    } else {
      RuntimeOverlayBus.triggerWakeBurst()
      emitPopUpWakeParticles()
    }
  }

  private fun emitPopUpWakeParticles() {
    val p = buddyParams ?: return
    val cx = p.x + buddySizePx / 2f
    val cy = p.y + buddySizePx / 2f
    val now = System.currentTimeMillis()
    val burst =
      List(14) { idx ->
        val angle = (idx / 14.0) * Math.PI * 2.0
        val speed = 260f + Random.nextFloat() * 240f
        FlingParticle(
          id = now + idx,
          xPx = cx,
          yPx = cy,
          vxPx = (kotlin.math.cos(angle) * speed).toFloat(),
          vyPx = (kotlin.math.sin(angle) * speed - 120f).toFloat(),
          radiusDp = 4f + Random.nextFloat() * 4f,
          createdAtMs = now,
        )
      }
    RuntimeOverlayBus.emitFlingParticles(burst)
  }

  private fun flingBuddyWithBounce(initialVx: Float, initialVy: Float) {
    val p = buddyParams ?: return
    val view = buddyView ?: return
    isInSnoozeZone = false
    showSnoozeZone(false)
    flingJob?.cancel()
    snapJob?.cancel()

    RuntimeOverlayBus.triggerDizzy(1350L)
    flingJob =
      serviceScope.launch {
        var x = p.x.toFloat()
        var y = p.y.toFloat()
        var vx = initialVx.coerceIn(-4800f, 4800f)
        var vy = initialVy.coerceIn(-4800f, 4800f)
        val maxX = (screenWidthPx - buddySizePx).coerceAtLeast(0).toFloat()
        val maxY = (screenHeightPx - buddySizePx).coerceAtLeast(0).toFloat()
        var frameCount = 0

        while (hypot(vx.toDouble(), vy.toDouble()) > 160.0 && frameCount < 90) {
          val dt = 0.016f
          x += vx * dt
          y += vy * dt

          var bounced = false
          if (x <= 0f) {
            x = 0f
            vx = abs(vx) * 0.74f
            bounced = true
          } else if (x >= maxX) {
            x = maxX
            vx = -abs(vx) * 0.74f
            bounced = true
          }
          if (y <= 0f) {
            y = 0f
            vy = abs(vy) * 0.74f
            bounced = true
          } else if (y >= maxY) {
            y = maxY
            vy = -abs(vy) * 0.74f
            bounced = true
          }

          if (bounced) {
            RuntimeOverlayBus.triggerDizzy(1250L)
            RuntimeOverlayBus.triggerTapHop()
          }

          p.x = x.roundToInt()
          p.y = y.roundToInt()
          try {
            windowManager.updateViewLayout(view, p)
          } catch (_: Exception) {}

          if (frameCount % 2 == 0) {
            val now = System.currentTimeMillis()
            val cx = x + buddySizePx / 2f
            val cy = y + buddySizePx / 2f
            val burstCount = if (bounced) 5 else 2
            val droplets =
              List(burstCount) { idx ->
                FlingParticle(
                  id = now + frameCount * 10L + idx,
                  xPx = cx + (Random.nextFloat() - 0.5f) * buddySizePx * 0.35f,
                  yPx = cy + (Random.nextFloat() - 0.5f) * buddySizePx * 0.35f,
                  vxPx = -vx * 0.16f + (Random.nextFloat() - 0.5f) * 260f,
                  vyPx = -vy * 0.16f + (Random.nextFloat() - 0.5f) * 260f,
                  radiusDp = 3.5f + Random.nextFloat() * 4.5f,
                  createdAtMs = now,
                )
              }
            RuntimeOverlayBus.emitFlingParticles(droplets)
          }

          vx *= 0.955f
          vy *= 0.955f
          frameCount++
          delay(16L)
        }
        snapBuddyToEdge()
      }
  }

  private fun snapBuddyToEdge() {
    val p = buddyParams ?: return
    val view = buddyView ?: return
    val marginPx = (14 * resources.displayMetrics.density).roundToInt()
    val startX = p.x.toFloat()
    val targetX =
      if (startX + buddySizePx / 2f < screenWidthPx / 2f) {
        marginPx.toFloat()
      } else {
        (screenWidthPx - buddySizePx - marginPx).coerceAtLeast(marginPx).toFloat()
      }

    snapJob?.cancel()
    snapJob =
      serviceScope.launch {
        val anim = Animatable(startX)
        anim.animateTo(
          targetValue = targetX,
          animationSpec =
            spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
        ) {
          p.x = value.roundToInt()
          try {
            windowManager.updateViewLayout(view, p)
          } catch (_: Exception) {}
        }
      }
  }

  private fun clampBuddyInsideScreen() {
    val p = buddyParams ?: return
    val view = buddyView ?: return
    p.x = p.x.coerceIn(0, (screenWidthPx - buddySizePx).coerceAtLeast(0))
    p.y = p.y.coerceIn(0, (screenHeightPx - buddySizePx).coerceAtLeast(0))
    try {
      windowManager.updateViewLayout(view, p)
    } catch (_: Exception) {}
  }

  private fun clampDockInsideScreen() {
    val p = dockParams ?: return
    val view = dockView ?: return
    p.x = p.x.coerceIn(0, (screenWidthPx - 280).coerceAtLeast(0))
    p.y = p.y.coerceIn(0, (screenHeightPx - 280).coerceAtLeast(0))
    try {
      windowManager.updateViewLayout(view, p)
    } catch (_: Exception) {}
  }

  private fun showSnoozeZone(show: Boolean) {
    if (show && snoozeView == null) {
      val lc = OverlayLifecycleOwner().also { it.onCreate() }
      snoozeLifecycle = lc
      val params =
        WindowManager.LayoutParams(
          WindowManager.LayoutParams.WRAP_CONTENT,
          WindowManager.LayoutParams.WRAP_CONTENT,
          WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
          WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE,
          PixelFormat.TRANSLUCENT,
        ).apply {
          gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
          y = (42 * resources.displayMetrics.density).roundToInt()
        }
      val view =
        ComposeView(this).apply {
          setViewTreeLifecycleOwner(lc)
          setViewTreeSavedStateRegistryOwner(lc)
          setViewTreeViewModelStoreOwner(lc)
          setContent { SnoozeDropZone(isHighlighted = isInSnoozeZone) }
        }
      snoozeView = view
      windowManager.addView(view, params)
    } else if (!show && snoozeView != null) {
      try {
        windowManager.removeView(snoozeView)
      } catch (_: Exception) {}
      snoozeLifecycle?.onDestroy()
      snoozeLifecycle = null
      snoozeView = null
    }
  }

  private fun updateGuidanceOverlayVisibility(show: Boolean) {
    if (show && guidanceView == null) {
      val lc = OverlayLifecycleOwner().also { it.onCreate() }
      guidanceLifecycle = lc
      val params =
        WindowManager.LayoutParams(
          WindowManager.LayoutParams.MATCH_PARENT,
          WindowManager.LayoutParams.MATCH_PARENT,
          WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
          WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
            WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
          PixelFormat.TRANSLUCENT,
        )
      val view =
        ComposeView(this).apply {
          setViewTreeLifecycleOwner(lc)
          setViewTreeSavedStateRegistryOwner(lc)
          setViewTreeViewModelStoreOwner(lc)
          setContent {
            val resp by RuntimeOverlayBus.latestResponse.collectAsState()
            val idx by RuntimeOverlayBus.walkthroughStepIndex.collectAsState()
            val ripple by RuntimeOverlayBus.activeTapRipple.collectAsState()
            GuidanceAndFeedbackOverlay(
              steps = resp?.walkthroughSteps.orEmpty(),
              currentIndex = idx,
              tapRipple = ripple,
            )
          }
        }
      guidanceView = view
      windowManager.addView(view, params)
    } else if (!show && guidanceView != null) {
      try {
        windowManager.removeView(guidanceView)
      } catch (_: Exception) {}
      guidanceLifecycle?.onDestroy()
      guidanceLifecycle = null
      guidanceView = null
    }
  }

  private fun updateCursorOverlayVisibility(show: Boolean) {
    if (show && cursorView == null) {
      val lc = OverlayLifecycleOwner().also { it.onCreate() }
      cursorLifecycle = lc
      val params =
        WindowManager.LayoutParams(
          WindowManager.LayoutParams.MATCH_PARENT,
          WindowManager.LayoutParams.MATCH_PARENT,
          WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
          WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
            WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
          PixelFormat.TRANSLUCENT,
        )
      val view =
        ComposeView(this).apply {
          setViewTreeLifecycleOwner(lc)
          setViewTreeSavedStateRegistryOwner(lc)
          setViewTreeViewModelStoreOwner(lc)
          setContent {
            val prefs by app.repository.preferencesFlow.collectAsState(initial = RoamiesPreferences())
            val cursorState by RuntimeOverlayBus.cursorState.collectAsState()
            val particles by RuntimeOverlayBus.flingParticles.collectAsState()
            RoamiesCursorAndParticlesOverlay(
              cursorState = cursorState,
              cursorSpeed = prefs.cursorSpeed,
              particles = particles,
            )
          }
        }
      cursorView = view
      windowManager.addView(view, params)
    } else if (!show && cursorView != null) {
      try {
        windowManager.removeView(cursorView)
      } catch (_: Exception) {}
      cursorLifecycle?.onDestroy()
      cursorLifecycle = null
      cursorView = null
    }
  }

  private fun applyOverlayTouchability() {
    val bView = buddyView
    val bParams = buddyParams
    if (bView != null && bParams != null) {
      val baseFlags =
        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS
      val makeClickThrough = cursorPassthroughActive || latestPrefs.buddyTouchThrough
      val desiredFlags =
        if (makeClickThrough) baseFlags or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE else baseFlags
      bView.alpha = if (cursorPassthroughActive) 0.35f else 1f
      if (bParams.flags != desiredFlags) {
        bParams.flags = desiredFlags
        try {
          windowManager.updateViewLayout(bView, bParams)
        } catch (_: Exception) {}
      }
    }
    updateDockVisibilityAndFocus()
  }

  private fun updateDockVisibilityAndFocus() {
    val view = dockView ?: return
    val p = dockParams ?: return
    val currentState = RuntimeOverlayBus.overlayState.value
    val isSnoozed = currentState == OverlayRuntimeState.SNOOZED
    val isListening = currentState == OverlayRuntimeState.LISTENING
    val hasContent =
      !isSnoozed &&
        (isListening ||
          showTextInput ||
          RuntimeOverlayBus.latestResponse.value?.explainCard != null ||
          RuntimeOverlayBus.latestResponse.value?.walkthroughSteps?.isNotEmpty() == true ||
          RuntimeOverlayBus.activeNudge.value != null ||
          RuntimeOverlayBus.statusBanner.value != null)

    view.visibility = if (hasContent) View.VISIBLE else View.GONE

    if (showTextInput) {
      val targetY = (screenHeightPx * 0.12f).roundToInt()
      if (p.y > targetY) {
        p.y = targetY
      }
    }

    val baseFlags =
      if (showTextInput) {
        WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL
      } else {
        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL
      }
    val desiredFlags =
      if (cursorPassthroughActive) baseFlags or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
      else baseFlags
    if (p.flags != desiredFlags) {
      p.flags = desiredFlags
    }
    try {
      windowManager.updateViewLayout(view, p)
    } catch (_: Exception) {}
  }

  private fun handleTalkGesture() {
    RuntimeOverlayBus.triggerTapHop()
    if (RuntimeOverlayBus.overlayState.value == OverlayRuntimeState.LISTENING) {
      app.voiceController.finishListeningAndCommit()
      return
    }
    if (!app.voiceController.hasMicPermission()) {
      startActivity(
        Intent(this, MicPermissionPromptActivity::class.java).apply {
          addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
          putExtra(MicPermissionPromptActivity.EXTRA_ASK_SCREEN, false)
        }
      )
      return
    }

    promoteForeground(
      includeMediaProjection = screenCapturer.hasActiveProjection,
      includeMicrophone = true,
      isSnoozed = false,
    )
    serviceScope.launch {
      val prefs = app.repository.preferencesFlow.first()
      val groqKey = app.secureKeyStore.getKeyForProvider(LlmProvider.GROQ)
      RuntimeOverlayBus.setStatusBanner(null)
      RuntimeOverlayBus.setOverlayState(OverlayRuntimeState.LISTENING)
      app.voiceController.startListening(
        mode = prefs.speechInputMode,
        groqApiKey = groqKey,
        hint = "Speak naturally — tap Send or pause",
        onResult = { spoken ->
          RuntimeOverlayBus.setOverlayState(OverlayRuntimeState.ACTIVE)
          if (isClearScreenCommand(spoken)) {
            RuntimeOverlayBus.clearAllDrawings()
            updateDockVisibilityAndFocus()
            return@startListening
          }
          val asksScreen = containsScreenOrActionCue(spoken) || prefs.accessibilityControlEnabled
          submitPrompt(spoken, includeScreen = asksScreen && screenCapturer.hasActiveProjection)
        },
        onError = { err ->
          RuntimeOverlayBus.setOverlayState(OverlayRuntimeState.ACTIVE)
          RuntimeOverlayBus.setStatusBanner(err)
        },
      )
    }
  }

  private fun handleAskScreenGesture() {
    RuntimeOverlayBus.triggerTapHop()
    if (RuntimeOverlayBus.overlayState.value == OverlayRuntimeState.LISTENING) {
      app.voiceController.finishListeningAndCommit()
      return
    }
    serviceScope.launch {
      val prefs = app.repository.preferencesFlow.first()
      if (!prefs.screenVisionEnabled) {
        RuntimeOverlayBus.setStatusBanner("Screen Vision is toggled OFF in Abilities.")
        return@launch
      }
      if (!app.voiceController.hasMicPermission()) {
        startActivity(
          Intent(this@RoamiesOverlayService, MicPermissionPromptActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            putExtra(MicPermissionPromptActivity.EXTRA_ASK_SCREEN, true)
          }
        )
        return@launch
      }
      if (!screenCapturer.hasActiveProjection) {
        val intent =
          Intent(this@RoamiesOverlayService, MediaProjectionPromptActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            putExtra(MediaProjectionPromptActivity.EXTRA_TRIGGER_VOICE_AFTER_GRANT, true)
          }
        startActivity(intent)
      } else {
        startVoiceListeningForAskScreen()
      }
    }
  }

  private fun startVoiceListeningForAskScreen() {
    if (!app.voiceController.hasMicPermission()) {
      startActivity(
        Intent(this, MicPermissionPromptActivity::class.java).apply {
          addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
          putExtra(MicPermissionPromptActivity.EXTRA_ASK_SCREEN, true)
        }
      )
      return
    }
    promoteForeground(
      includeMediaProjection = screenCapturer.hasActiveProjection,
      includeMicrophone = true,
      isSnoozed = false,
    )
    serviceScope.launch {
      val prefs = app.repository.preferencesFlow.first()
      val groqKey = app.secureKeyStore.getKeyForProvider(LlmProvider.GROQ)
      RuntimeOverlayBus.setStatusBanner(null)
      RuntimeOverlayBus.setOverlayState(OverlayRuntimeState.LISTENING)
      app.voiceController.startListening(
        mode = prefs.speechInputMode,
        groqApiKey = groqKey,
        hint = "Ask about your screen — tap Send when ready",
        onResult = { spoken ->
          RuntimeOverlayBus.setOverlayState(OverlayRuntimeState.ACTIVE)
          if (isClearScreenCommand(spoken)) {
            RuntimeOverlayBus.clearAllDrawings()
            updateDockVisibilityAndFocus()
          } else {
            submitPrompt(spoken, includeScreen = true)
          }
        },
        onError = { _ ->
          RuntimeOverlayBus.setOverlayState(OverlayRuntimeState.ACTIVE)
          submitPrompt(
            "Look at my screen right now and explain or guide me concisely.",
            includeScreen = true,
          )
        },
      )
    }
  }

  private fun containsScreenOrActionCue(text: String): Boolean {
    val lower = text.lowercase()
    val cues =
      listOf(
        "screen",
        "this",
        "explain",
        "how do i",
        "where",
        "tap",
        "click",
        "press",
        "open",
        "play",
        "video",
        "scroll",
        "search",
        "type",
        "खोल",
        "चला",
        "वीडियो",
        "टैप",
        "दबा",
        "दिखा",
        "स्क्रीन",
      )
    return cues.any { lower.contains(it) }
  }

  private fun isClearScreenCommand(text: String): Boolean {
    val clean = text.trim().lowercase()
    return clean == "clear screen" ||
      clean == "clear drawings" ||
      clean == "clear" ||
      clean.contains("clear the screen")
  }

  private fun submitPrompt(prompt: String, includeScreen: Boolean) {
    serviceScope.launch {
      val prefs = app.repository.preferencesFlow.first()
      val providerKey = app.secureKeyStore.getKeyForProvider(prefs.llmProvider)
      if (providerKey.isBlank() && prefs.llmProvider != LlmProvider.CUSTOM && prefs.llmProvider != LlmProvider.GEMMA_ON_DEVICE) {
        RuntimeOverlayBus.setStatusBanner(
          "Add your ${prefs.llmProvider.displayName} API key in the Model section."
        )
        return@launch
      }

      RuntimeOverlayBus.setOverlayState(OverlayRuntimeState.THINKING)
      val bp = buddyParams
      val buddyNormX =
        if (bp != null) (((bp.x + buddySizePx / 2f) / screenWidthPx.coerceAtLeast(1)) * 1000f).roundToInt()
        else 500
      val buddyNormY =
        if (bp != null) (((bp.y + buddySizePx / 2f) / screenHeightPx.coerceAtLeast(1)) * 1000f).roundToInt()
        else 500
      RuntimeOverlayBus.setCursorState(CursorMode.THINKING_SCAN, buddyNormX, buddyNormY, "Thinking")
      if (includeScreen) {
        RuntimeOverlayBus.setToolAnimation(ToolUseAnimation.SCREEN_VISION)
      }

      val memories = app.repository.getMemoriesSnapshot()
      val skills = if (prefs.learnSkillsEnabled) app.repository.getSkillsSnapshot() else emptyList()
      val mcpServers = app.repository.getEnabledMcpServersSnapshot()
      val history = app.repository.recentChatFlow.first().reversed()

      refreshScreenMetrics()
      val initialScreenshot = captureScreenIfAllowed(includeScreen, prefs)
      app.repository.addChatMessage(
        role = "user",
        text = prompt,
        hadScreenshot = initialScreenshot != null,
      )

      val executedLog = mutableListOf<String>()
      val maxSteps = 8
      var currentStep = 0
      var currentPrompt = prompt
      var currentScreenshot = initialScreenshot
      var currentA11yTree =
        if (prefs.accessibilityControlEnabled) {
          RoamiesA11yBridge.captureVisibleNodesSummary(this@RoamiesOverlayService, screenWidthPx, screenHeightPx)
        } else null

      while (currentStep < maxSteps) {
        currentStep++
        refreshScreenMetrics()
        val firstResult =
          app.llmApiClient.askRoamies(
            apiKey = providerKey,
            userPrompt = currentPrompt,
            preferences = prefs,
            memories = memories,
            skills = skills,
            mcpServers = mcpServers,
            recentMessages = history,
            screenshotJpegBytes = currentScreenshot,
            accessibilityTreeSummary = currentA11yTree,
            screenWidth = screenWidthPx,
            screenHeight = screenHeightPx,
          )

        var stepSucceeded = false
        var shouldContinue = false

        firstResult.fold(
          onSuccess = { firstResp ->
            stepSucceeded = true
            val toolObservation = executeWebOrMcpToolIfRequested(firstResp, prefs, mcpServers)
            val rawFinal =
              if (toolObservation != null) {
                app.llmApiClient.askRoamies(
                  apiKey = providerKey,
                  userPrompt = currentPrompt,
                  preferences = prefs,
                  memories = memories,
                  skills = skills,
                  mcpServers = mcpServers,
                  recentMessages = history,
                  screenshotJpegBytes = currentScreenshot,
                  accessibilityTreeSummary = currentA11yTree,
                  toolObservation = toolObservation,
                  screenWidth = screenWidthPx,
                  screenHeight = screenHeightPx,
                ).getOrDefault(firstResp)
              } else {
                firstResp
              }
            val enriched = enrichResponseWithGeminiImage(rawFinal, currentScreenshot)
            val runnableCount = countRunnableActions(enriched, prefs)
            val willContinueLoop =
              currentStep < maxSteps &&
                enriched.continueObserving &&
                runnableCount > 0 &&
                prefs.accessibilityControlEnabled

            val outcome =
              applyStructuredResponse(
                userPrompt = prompt,
                resp = enriched,
                prefs = prefs,
                speakAloud = !willContinueLoop,
                recordChat = !willContinueLoop,
                isIntermediateStep = willContinueLoop,
              )

            enriched.deviceActions.forEach { act ->
              executedLog.add("${act.actionType}(${act.targetLabel.ifBlank { act.value }})")
            }

            if (willContinueLoop && outcome.executedCount > 0) {
              shouldContinue = true
              RuntimeOverlayBus.setOverlayState(OverlayRuntimeState.THINKING)
              RuntimeOverlayBus.setCursorState(CursorMode.THINKING_SCAN, 500, 500, "Observing")

              if (outcome.launchedExternalApp) {
                // Wait cleanly for target app splash/content to render before capturing live UI tree
                delay(750L)
                var settledSummary = ""
                for (attempt in 0 until 7) {
                  refreshScreenMetrics()
                  settledSummary =
                    RoamiesA11yBridge.captureVisibleNodesSummary(
                      this@RoamiesOverlayService,
                      screenWidthPx,
                      screenHeightPx,
                    )
                  val pkg = com.example.ai.AppUiCommonSense.extractActivePackage(settledSummary)
                  val nodeLines = settledSummary.lines().count { it.startsWith("- ") }
                  if (pkg.isNotEmpty() && pkg != packageName && !pkg.contains("launcher") && nodeLines >= 3) {
                    delay(350L)
                    break
                  }
                  delay(400L)
                }
                refreshScreenMetrics()
                currentA11yTree =
                  RoamiesA11yBridge.captureVisibleNodesSummary(
                    this@RoamiesOverlayService,
                    screenWidthPx,
                    screenHeightPx,
                  ).ifBlank { settledSummary }
              } else {
                // Wait for transitions / screen rotations (e.g. YouTube portrait -> landscape fullscreen)
                delay(950L)
                refreshScreenMetrics()
                currentA11yTree =
                  RoamiesA11yBridge.captureVisibleNodesSummary(
                    this@RoamiesOverlayService,
                    screenWidthPx,
                    screenHeightPx,
                  )
              }

              currentScreenshot =
                captureScreenIfAllowed(
                  includeScreen || screenCapturer.hasActiveProjection,
                  prefs,
                )
              currentPrompt =
                buildString {
                  append("Original user goal: $prompt\n")
                  append("Actions already executed: ${executedLog.joinToString(" -> ")}\n")
                  append(
                    "Inspect the UPDATED live screen/accessibility hierarchy above (notice current Screen Orientation & live coordinates) and execute the next required action(s) to finish the goal, or set continueObserving=false once completed."
                  )
                }
            } else if (
              prefs.learnSkillsEnabled &&
                enriched.skillToSave == null &&
                executedLog.size >= 2
            ) {
              app.repository.addSkill(
                name = prompt.take(48),
                instruction = executedLog.joinToString(" -> "),
              )
            }
          },
          onFailure = { err ->
            RuntimeOverlayBus.setToolAnimation(ToolUseAnimation.NONE)
            RuntimeOverlayBus.clearCursor()
            RuntimeOverlayBus.setOverlayState(OverlayRuntimeState.ACTIVE)
            RuntimeOverlayBus.setStatusBanner(
              err.message ?: "${prefs.llmProvider.displayName} request failed."
            )
          },
        )

        if (!stepSucceeded || !shouldContinue) break
      }
    }
  }

  private suspend fun captureScreenIfAllowed(
    includeScreen: Boolean,
    prefs: RoamiesPreferences,
  ): ByteArray? {
    if (!includeScreen || !prefs.screenVisionEnabled || !screenCapturer.hasActiveProjection) {
      return null
    }
    buddyView?.visibility = View.INVISIBLE
    dockView?.visibility = View.INVISIBLE
    delay(90)
    val bytes = screenCapturer.captureSingleFrameJpeg(screenWidthPx, screenHeightPx, densityDpi)
    buddyView?.visibility = View.VISIBLE
    updateDockVisibilityAndFocus()
    return bytes
  }

  private fun countRunnableActions(resp: StructuredBuddyResponse, prefs: RoamiesPreferences): Int {
    val a11yReady = prefs.accessibilityControlEnabled && RoamiesA11yBridge.isConnected(this)
    return resp.deviceActions.count { act ->
      when (act.actionType.lowercase()) {
        "open_url", "open_app" -> prefs.openAppsUrlsEnabled
        "tap", "long_press", "scroll", "set_text", "ime_enter", "enter", "submit", "back", "home" -> a11yReady
        else -> false
      }
    }
  }

  private suspend fun executeWebOrMcpToolIfRequested(
    resp: StructuredBuddyResponse,
    prefs: RoamiesPreferences,
    mcpServers: List<McpServerEntity>,
  ): String? {
    val obsParts = mutableListOf<String>()

    if (prefs.webSearchEnabled && !resp.webSearchQuery.isNullOrBlank()) {
      RuntimeOverlayBus.setToolAnimation(ToolUseAnimation.WEB_MCP)
      app.mcpAndWebEngine.searchWeb(resp.webSearchQuery).onSuccess { text ->
        obsParts.add("Web Search (${resp.webSearchQuery}):\n$text")
      }
    }

    if (prefs.webSearchEnabled && !resp.fetchPageUrl.isNullOrBlank()) {
      RuntimeOverlayBus.setToolAnimation(ToolUseAnimation.WEB_MCP)
      app.mcpAndWebEngine.fetchWebPageText(resp.fetchPageUrl).onSuccess { text ->
        obsParts.add("Webpage Content (${resp.fetchPageUrl}):\n$text")
      }
    }

    val mcpCall = resp.mcpToolCall
    if (mcpCall != null && mcpServers.isNotEmpty()) {
      val server =
        mcpServers.firstOrNull {
          it.name.equals(mcpCall.serverName, ignoreCase = true) ||
            it.discoveredToolsJson.contains(mcpCall.toolName, ignoreCase = true)
        } ?: mcpServers.first()
      RuntimeOverlayBus.setToolAnimation(ToolUseAnimation.WEB_MCP)
      app.mcpAndWebEngine
        .callMcpTool(
          serverUrl = server.url,
          apiKey = server.apiKey,
          toolName = mcpCall.toolName,
          argumentsJson = mcpCall.argumentsJson,
          context = this@RoamiesOverlayService,
          repository = app.repository,
        )
        .onSuccess { out -> obsParts.add("MCP ${server.name}.${mcpCall.toolName}:\n$out") }
        .onFailure { err -> obsParts.add("MCP error: ${err.message}") }
    }

    return if (obsParts.isEmpty()) null else obsParts.joinToString("\n\n")
  }

  private suspend fun enrichResponseWithGeminiImage(
    resp: StructuredBuddyResponse,
    screenshotBytes: ByteArray?,
  ): StructuredBuddyResponse {
    val imgPrompt = resp.imagePrompt?.trim().orEmpty()
    if (imgPrompt.isBlank()) return resp

    RuntimeOverlayBus.setToolAnimation(ToolUseAnimation.WEB_MCP)
    val geminiKey = app.secureKeyStore.getGeminiApiKey()
    val imgResult =
      app.geminiApiClient.generateImage(
        apiKey = geminiKey,
        prompt = imgPrompt,
        referenceImageJpeg = screenshotBytes,
      )
    return imgResult.fold(
      onSuccess = { generated ->
        val b64 = Base64.encodeToString(generated.imageBytes, Base64.NO_WRAP)
        val baseCard =
          resp.explainCard
            ?: ExplainCardContent(
              cardType = "generated_image",
              title = "Generated Image",
              summary = resp.spokenSummary,
            )
        resp.copy(
          explainCard =
            baseCard.copy(
              cardType = "generated_image",
              generatedImageBase64 = b64,
              generatedImageMimeType = generated.mimeType,
            )
        )
      },
      onFailure = { err ->
        RuntimeOverlayBus.setStatusBanner(err.message ?: "Gemini image generation failed.")
        resp
      },
    )
  }

  private data class ActionExecutionOutcome(
    val executedCount: Int,
    val launchedExternalApp: Boolean,
  )

  private suspend fun applyStructuredResponse(
    userPrompt: String,
    resp: StructuredBuddyResponse,
    prefs: RoamiesPreferences,
    speakAloud: Boolean = true,
    recordChat: Boolean = true,
    isIntermediateStep: Boolean = false,
  ): ActionExecutionOutcome {
    if (recordChat) {
      app.repository.addChatMessage(
        role = "assistant",
        text = resp.spokenSummary,
        hadScreenshot = false,
        responseMode = resp.mode,
      )
    }

    if (prefs.remindersMemoryEnabled) {
      resp.memoryToSave?.let { mem ->
        app.repository.addMemory(mem.content, mem.category)
      }
      resp.reminderToSchedule?.let { rem ->
        val triggerAt = System.currentTimeMillis() + rem.delayMinutes * 60_000L
        val cal = Calendar.getInstance().apply { timeInMillis = triggerAt }
        val entity =
          ReminderEntity(
            title = rem.title,
            triggerAtMillis = triggerAt,
            isRoutine = rem.isRoutine,
            routineLabel = rem.routineLabel,
            hourOfDay = cal.get(Calendar.HOUR_OF_DAY),
            minuteOfDay = cal.get(Calendar.MINUTE),
          )
        val id = app.repository.addReminder(entity)
        app.reminderScheduler.scheduleReminder(entity.copy(id = id))
      }
    }

    if (prefs.learnSkillsEnabled) {
      resp.skillToSave?.let { sk ->
        app.repository.addSkill(sk.name, sk.instruction)
      }
    }

    RuntimeOverlayBus.publishResponse(resp)

    val needsA11y =
      resp.deviceActions.any {
        it.actionType.lowercase() in
          setOf("tap", "long_press", "scroll", "set_text", "ime_enter", "enter", "submit", "back", "home")
      }
    val a11yHealth = RoamiesA11yBridge.checkHealth(this)
    if (needsA11y && (!prefs.accessibilityControlEnabled || !a11yHealth.connected)) {
      RuntimeOverlayBus.setStatusBanner(
        if (a11yHealth.isMalfunctioning) {
          "Accessibility needs a quick off/on reset in Android Settings."
        } else {
          "Enable Accessibility Hands in Abilities for screen taps & typing."
        }
      )
    }

    val runnableActions =
      resp.deviceActions.filter { act ->
        when (act.actionType.lowercase()) {
          "open_url", "open_app" -> prefs.openAppsUrlsEnabled
          "tap", "long_press", "scroll", "set_text", "ime_enter", "enter", "submit", "back", "home" ->
            prefs.accessibilityControlEnabled && a11yHealth.connected
          else -> false
        }
      }

    if (speakAloud) {
      app.voiceController.speak(
        text = resp.spokenSummary,
        mode = prefs.voiceOutputMode,
        character = prefs.character,
        geminiApiKey = app.secureKeyStore.getGeminiApiKey(),
        geminiTtsVoice = prefs.geminiTtsVoice,
        fishApiKey = app.secureKeyStore.getFishAudioApiKey(),
        fishReferenceId = app.secureKeyStore.getFishAudioReferenceId(),
        onFallbackNotice = { notice -> RuntimeOverlayBus.setStatusBanner(notice) },
      )
    }

    val outcome =
      if (runnableActions.isNotEmpty()) {
        RuntimeOverlayBus.setToolAnimation(ToolUseAnimation.HANDS_CONTROL)
        RuntimeOverlayBus.setOverlayState(OverlayRuntimeState.ACTING)
        executeDeviceActions(runnableActions, prefs.cursorSpeed)
      } else {
        ActionExecutionOutcome(0, false)
      }

    RuntimeOverlayBus.setToolAnimation(ToolUseAnimation.NONE)
    if (!isIntermediateStep) {
      if (resp.walkthroughSteps.isEmpty()) {
        RuntimeOverlayBus.clearCursor()
      } else {
        val s = resp.walkthroughSteps.first()
        RuntimeOverlayBus.setCursorState(CursorMode.HIGHLIGHT_RING, s.x, s.y, s.title)
      }
      RuntimeOverlayBus.setOverlayState(
        when {
          resp.walkthroughSteps.isNotEmpty() -> OverlayRuntimeState.GUIDING
          else -> OverlayRuntimeState.ACTIVE
        }
      )
    }
    return outcome
  }

  private suspend fun executeDeviceActions(
    actions: List<DeviceAction>,
    cursorSpeed: Float,
  ): ActionExecutionOutcome {
    val glideWaitMs = (350f / cursorSpeed.coerceIn(0.5f, 2.0f)).roundToInt().toLong().coerceIn(150L, 720L)
    var count = 0
    var launchedApp = false
    for (act in actions) {
      refreshScreenMetrics()
      when (act.actionType.lowercase()) {
        "open_url" -> {
          val rawUrl = act.value.ifBlank { act.targetLabel }
          val safeUrl = if (rawUrl.startsWith("http")) rawUrl else "https://$rawUrl"
          try {
            startActivity(
              Intent(Intent.ACTION_VIEW, Uri.parse(safeUrl)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
              }
            )
            count++
            launchedApp = true
          } catch (_: Exception) {
            RuntimeOverlayBus.setStatusBanner("Could not open link: $safeUrl")
          }
        }
        "open_app" -> {
          val ok =
            RoamiesAccessibilityService.launchAppByNameOrPackage(
              this,
              act.value.ifBlank { act.targetLabel },
            )
          if (ok) {
            count++
            launchedApp = true
          } else {
            RuntimeOverlayBus.setStatusBanner("App not found: ${act.value.ifBlank { act.targetLabel }}")
          }
        }
        "tap" -> {
          cursorPassthroughActive = true
          applyOverlayTouchability()
          delay(65L)
          try {
            RuntimeOverlayBus.setCursorState(CursorMode.POINTER, act.x, act.y, act.targetLabel)
            delay(glideWaitMs)
            RuntimeOverlayBus.showTapRipple(act.x, act.y, act.targetLabel)
            val ok =
              RoamiesA11yBridge.performSmartTap(
                context = this,
                normX = act.x,
                normY = act.y,
                targetLabel = act.targetLabel,
                screenWidth = screenWidthPx,
                screenHeight = screenHeightPx,
              )
            if (ok) count++ else RuntimeOverlayBus.setStatusBanner("Enable Accessibility Hands to tap.")
            delay(320L)
            RuntimeOverlayBus.clearTapRipple()
          } finally {
            delay(90L)
            cursorPassthroughActive = false
            applyOverlayTouchability()
          }
        }
        "long_press" -> {
          cursorPassthroughActive = true
          applyOverlayTouchability()
          delay(65L)
          try {
            RuntimeOverlayBus.setCursorState(CursorMode.POINTER, act.x, act.y, act.targetLabel)
            delay(glideWaitMs)
            RuntimeOverlayBus.showTapRipple(act.x, act.y, act.targetLabel)
            val ok =
              RoamiesA11yBridge.performLongPressNormalized(
                context = this,
                normX = act.x,
                normY = act.y,
                screenWidth = screenWidthPx,
                screenHeight = screenHeightPx,
              )
            if (ok) count++ else RuntimeOverlayBus.setStatusBanner("Enable Accessibility Hands to long press.")
            delay(700L)
            RuntimeOverlayBus.clearTapRipple()
          } finally {
            delay(90L)
            cursorPassthroughActive = false
            applyOverlayTouchability()
          }
        }
        "scroll" -> {
          cursorPassthroughActive = true
          applyOverlayTouchability()
          delay(65L)
          try {
            val dir = act.value.ifBlank { "down" }
            RuntimeOverlayBus.setCursorState(CursorMode.SCROLL_DRAG, 500, 500, dir, scrollDirection = dir)
            delay(240L)
            val ok = RoamiesA11yBridge.performSwipeDirection(this, dir, screenWidthPx, screenHeightPx)
            if (ok) count++ else RuntimeOverlayBus.setStatusBanner("Enable Accessibility Hands to scroll.")
            delay(340L)
          } finally {
            delay(80L)
            cursorPassthroughActive = false
            applyOverlayTouchability()
          }
        }
        "set_text" -> {
          cursorPassthroughActive = true
          applyOverlayTouchability()
          delay(65L)
          try {
            RuntimeOverlayBus.setCursorState(CursorMode.TYPE_TEXT, act.x, act.y, act.targetLabel)
            delay(260L)
            val ok =
              RoamiesA11yBridge.performSetText(
                context = this,
                text = act.value,
                targetLabel = act.targetLabel,
                normX = act.x,
                normY = act.y,
                screenWidth = screenWidthPx,
                screenHeight = screenHeightPx,
              )
            if (ok) count++ else RuntimeOverlayBus.setStatusBanner("Focus an editable input field first.")
            delay(200L)
          } finally {
            delay(80L)
            cursorPassthroughActive = false
            applyOverlayTouchability()
          }
        }
        "ime_enter", "enter", "submit" -> {
          RuntimeOverlayBus.setCursorState(CursorMode.TYPE_TEXT, act.x, act.y, act.targetLabel.ifBlank { "Submit" })
          delay(140L)
          if (RoamiesA11yBridge.performImeEnter(this)) count++
        }
        "back" -> {
          if (RoamiesA11yBridge.performSystemBack(this)) count++
        }
        "home" -> {
          if (RoamiesA11yBridge.performSystemHome(this)) count++
        }
      }
      delay(420L)
    }
    return ActionExecutionOutcome(count, launchedApp)
  }

  override fun onDestroy() {
    super.onDestroy()
    holdJob?.cancel()
    singleTapJob?.cancel()
    snoozeJob?.cancel()
    snapJob?.cancel()
    flingJob?.cancel()
    shakeDetector.stop()
    app.voiceController.stopWakeWordDetection()
    app.voiceController.stopListening()
    app.voiceController.stopSpeaking()
    screenCapturer.releaseProjection()
    showSnoozeZone(false)
    updateGuidanceOverlayVisibility(false)
    updateCursorOverlayVisibility(false)
    RuntimeOverlayBus.clearCursor()
    RuntimeOverlayBus.clearFlingParticles()

    buddyView?.let {
      try {
        windowManager.removeView(it)
      } catch (_: Exception) {}
    }
    dockView?.let {
      try {
        windowManager.removeView(it)
      } catch (_: Exception) {}
    }

    buddyLifecycle?.onDestroy()
    dockLifecycle?.onDestroy()
    RuntimeOverlayBus.setSnoozeUntil(0L)
    RuntimeOverlayBus.setToolAnimation(ToolUseAnimation.NONE)
    RuntimeOverlayBus.setOverlayState(OverlayRuntimeState.OFF)
    serviceScope.cancel()
  }

  companion object {
    private const val NOTIFICATION_ID = 7001
    private const val SNOOZE_DURATION_MS = 5 * 60 * 1000L

    const val ACTION_STOP_OVERLAY = "com.example.action.STOP_OVERLAY"
    const val ACTION_SUMMON_BUDDY = "com.example.action.SUMMON_BUDDY"
    const val ACTION_SNOOZE_BUDDY = "com.example.action.SNOOZE_BUDDY"
    const val ACTION_WAKE_BUDDY = "com.example.action.WAKE_BUDDY"
    const val ACTION_CLEAR_SCREEN = "com.example.action.CLEAR_SCREEN"
    const val ACTION_SET_MEDIA_PROJECTION = "com.example.action.SET_MEDIA_PROJECTION"
    const val ACTION_TRIGGER_NUDGE = "com.example.action.TRIGGER_NUDGE"
    const val ACTION_SEND_PROMPT = "com.example.action.SEND_PROMPT"
    const val ACTION_START_TALK_VOICE = "com.example.action.START_TALK_VOICE"
    const val ACTION_START_ASK_SCREEN_VOICE = "com.example.action.START_ASK_SCREEN_VOICE"

    const val EXTRA_RESULT_CODE = "extra_result_code"
    const val EXTRA_RESULT_DATA = "extra_result_data"
    const val EXTRA_FOLLOWUP_PROMPT = "extra_followup_prompt"
    const val EXTRA_WITH_SCREEN = "extra_with_screen"
    const val EXTRA_TRIGGER_VOICE_AFTER_GRANT = "extra_trigger_voice_after_grant"
  }
}
