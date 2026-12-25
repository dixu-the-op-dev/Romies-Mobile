package com.example.service

import android.annotation.SuppressLint
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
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
import android.view.WindowInsets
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
import androidx.core.content.ContextCompat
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
import android.graphics.BitmapFactory
import android.media.AudioManager
import android.provider.AlarmClock
import android.view.KeyEvent
import com.example.ai.FrameDiffHelper
import com.example.ai.GeminiLiveClient
import com.example.ai.LocalFastPathRouter
import com.example.ai.WebSnapshotCapturer
import com.example.data.FlingParticle
import com.example.data.RuntimeOverlayBus
import com.example.data.local.McpServerEntity
import com.example.data.local.ReminderEntity
import com.example.data.local.RoamiesPreferences
import com.example.data.model.ActionSpeedMode
import com.example.data.model.CompanionCharacter
import com.example.data.model.CursorMode
import com.example.data.model.DeviceAction
import com.example.data.model.ExplainCardContent
import com.example.data.model.GyroscopicMode
import com.example.data.model.LlmProvider
import com.example.data.model.OverlayRuntimeState
import com.example.data.model.RoamieMood
import com.example.data.model.StructuredBuddyResponse
import com.example.data.model.ToolUseAnimation
import com.example.reminders.ReminderScheduler
import com.example.ui.components.resolveSolid3DModelType
import com.example.ui.theme.RoamiesMobileTheme
import com.example.voice.WakeWordMatch
import java.util.Calendar
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin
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

  private var dynamicErrorView: ComposeView? = null
  private var dynamicErrorLifecycle: OverlayLifecycleOwner? = null
  private var dynamicErrorParams: WindowManager.LayoutParams? = null

  private var pixelMenuView: ComposeView? = null
  private var pixelMenuLifecycle: OverlayLifecycleOwner? = null

  private var isDragging by mutableStateOf(false)
  private var isInSnoozeZone by mutableStateOf(false)
  private var showTextInput by mutableStateOf(false)
  private var showPixelMenu by mutableStateOf(false)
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
  private var lastCharacter: CompanionCharacter? = null
  private var cursorPassthroughActive = false
  private var isScreenInteractive by mutableStateOf(true)
  private var activeTaskJob: Job? = null
  private var dizzyDriftJob: Job? = null
  private var lastFrameSignature: IntArray? = null
  private val geminiLiveClient = GeminiLiveClient()

  private val a11yFocusReceiver =
    object : BroadcastReceiver() {
      override fun onReceive(context: Context?, intent: Intent?) {
        if (intent?.action != RoamiesAccessibilityService.ACTION_A11Y_ACTIVITY_FOCUS) return
        val x = intent.getIntExtra(RoamiesAccessibilityService.EXTRA_FOCUS_X, 500)
        val y = intent.getIntExtra(RoamiesAccessibilityService.EXTRA_FOCUS_Y, 500)
        val label = intent.getStringExtra(RoamiesAccessibilityService.EXTRA_FOCUS_LABEL).orEmpty()
        val pkg = intent.getStringExtra(RoamiesAccessibilityService.EXTRA_FOCUS_PACKAGE).orEmpty()
        RuntimeOverlayBus.reportActivityFocus(x, y, label)
        if (pkg.isNotBlank()) {
          val state = RuntimeOverlayBus.overlayState.value
          val canNudge =
            com.example.focus.FocusModeManager.nudgeAllowedNow(
              isBusy = state == OverlayRuntimeState.THINKING || state == OverlayRuntimeState.ACTING,
              isVoiceActive = state == OverlayRuntimeState.LISTENING,
            )
          when (
            val result =
              com.example.focus.FocusModeManager.onForegroundObserved(
                packageName = pkg,
                title = label,
                customDistractionsText = latestPrefs.focusDistractions,
                canNudgeNow = canNudge,
              )
          ) {
            is com.example.focus.FocusCheckResult.Nudge -> {
              val msg =
                com.example.focus.FocusModeManager.formatNudgeMessage(result.target, result.task)
              RuntimeOverlayBus.setStatusBanner(msg)
              app.voiceController.speak(
                text = msg,
                mode = latestPrefs.voiceOutputMode,
                character = latestPrefs.character,
                geminiApiKey = app.secureKeyStore.getGeminiApiKey(),
                geminiTtsVoice = latestPrefs.geminiTtsVoice,
                fishApiKey = app.secureKeyStore.getFishAudioApiKey(),
                fishReferenceId = app.secureKeyStore.getFishAudioReferenceId(),
                onFallbackNotice = {},
              )
            }
            is com.example.focus.FocusCheckResult.Ended -> {
              RuntimeOverlayBus.setStatusBanner("Focus block complete!")
            }
            com.example.focus.FocusCheckResult.None -> Unit
          }
        }
      }
    }

  private val screenStateReceiver =
    object : BroadcastReceiver() {
      override fun onReceive(context: Context?, intent: Intent?) {
        when (intent?.action) {
          Intent.ACTION_SCREEN_OFF -> {
            isScreenInteractive = false
            shakeDetector.stop()
          }
          Intent.ACTION_SCREEN_ON -> {
            isScreenInteractive = true
            if (RuntimeOverlayBus.overlayState.value == OverlayRuntimeState.SNOOZED) {
              shakeDetector.start()
            } else if (latestPrefs.gyroscopicMode != GyroscopicMode.OFF) {
              shakeDetector.startParallaxOnly()
            }
          }
        }
      }
    }

  override fun onBind(intent: Intent?): IBinder? = null

  override fun onCreate() {
    super.onCreate()
    app = applicationContext as RoamiesApplication
    windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager
    screenCapturer = ScreenVisionCapturer(this)
    touchSlopPx = ViewConfiguration.get(this).scaledTouchSlop.toFloat().coerceAtLeast(16f)
    shakeDetector =
      ShakeDetector(
        context = this,
        onDoubleShake = { serviceScope.launch { wakeFromSnooze() } },
        onVisibleShake = { serviceScope.launch { triggerDizzyDriftAndBounce() } },
      )
    app.voiceController.setOnStopCueListener {
      serviceScope.launch { cancelActiveTask("Stopped.") }
    }
    refreshScreenMetrics()
    runCatching {
      ContextCompat.registerReceiver(
        this,
        a11yFocusReceiver,
        IntentFilter(RoamiesAccessibilityService.ACTION_A11Y_ACTIVITY_FOCUS),
        ContextCompat.RECEIVER_NOT_EXPORTED,
      )
    }
    runCatching {
      val screenFilter =
        IntentFilter().apply {
          addAction(Intent.ACTION_SCREEN_OFF)
          addAction(Intent.ACTION_SCREEN_ON)
        }
      ContextCompat.registerReceiver(
        this,
        screenStateReceiver,
        screenFilter,
        ContextCompat.RECEIVER_NOT_EXPORTED,
      )
    }

    promoteForeground(includeMediaProjection = false, isSnoozed = false)

    if (!Settings.canDrawOverlays(this)) {
      RuntimeOverlayBus.reportDynamicError("No Overlay", "Grant Display over other apps to summon your buddy.")
      stopSelf()
      return
    }

    setupOverlayWindows()
    snapBuddyToDefaultAnchor()
    RuntimeOverlayBus.setSnoozeUntil(0L)
    RuntimeOverlayBus.setToolAnimation(ToolUseAnimation.NONE)
    RuntimeOverlayBus.setOverlayState(OverlayRuntimeState.ACTIVE)
    RuntimeOverlayBus.triggerWakeBurst()

    serviceScope.launch {
      app.repository.preferencesFlow.collect { prefs ->
        latestPrefs = prefs
        val charChanged = lastCharacter != null && lastCharacter != prefs.character
        lastCharacter = prefs.character
        buddySizePx = (prefs.buddySize.dpValue * resources.displayMetrics.density).roundToInt()
        if (charChanged) {
          snapBuddyToDefaultAnchor()
        } else {
          clampBuddyInsideScreen()
        }
        applyOverlayTouchability()
        shakeDetector.setMode(prefs.gyroscopicMode)
        if (isScreenInteractive && RuntimeOverlayBus.overlayState.value != OverlayRuntimeState.SNOOZED) {
          if (prefs.gyroscopicMode != GyroscopicMode.OFF) {
            shakeDetector.startParallaxOnly()
          } else {
            shakeDetector.stop()
          }
        }
        updateDynamicErrorOverlayVisibility(RuntimeOverlayBus.dynamicError.value != null)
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
      RuntimeOverlayBus.dynamicError.collect { err ->
        updateDynamicErrorOverlayVisibility(err != null)
      }
    }

    serviceScope.launch {
      RuntimeOverlayBus.overlayState.collect {
        updateDockVisibilityAndFocus()
        updateDynamicErrorOverlayVisibility(RuntimeOverlayBus.dynamicError.value != null)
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
        closePixelRadialMenu()
        updateDockVisibilityAndFocus()
      }
      ACTION_ASK_IMAGE_FILE -> {
        val filePath = intent.getStringExtra(EXTRA_IMAGE_FILE_PATH).orEmpty()
        val prompt =
          intent.getStringExtra(EXTRA_FOLLOWUP_PROMPT)
            ?: "Look at this live camera photo and explain or answer clearly and concisely."
        if (filePath.isNotBlank()) {
          if (RuntimeOverlayBus.overlayState.value == OverlayRuntimeState.SNOOZED) {
            wakeFromSnooze()
          }
          handleImageFileVisionPrompt(filePath, prompt)
        }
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
            !followup.isNullOrBlank() && isTakeScreenshotCommand(followup) -> handleTakeScreenshotCommand(followup)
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
      val bounds = windowManager.maximumWindowMetrics.bounds
      screenWidthPx = bounds.width().coerceAtLeast(320)
      screenHeightPx = bounds.height().coerceAtLeast(480)
      densityDpi = resources.configuration.densityDpi
    } else {
      val dm = DisplayMetrics()
      @Suppress("DEPRECATION") windowManager.defaultDisplay.getRealMetrics(dm)
      screenWidthPx = dm.widthPixels.coerceAtLeast(320)
      screenHeightPx = dm.heightPixels.coerceAtLeast(480)
      densityDpi = dm.densityDpi
    }
    publishCurrentBuddyPosition()
  }

  private fun publishCurrentBuddyPosition() {
    val p = buddyParams ?: return
    RuntimeOverlayBus.updateBuddyPosition(
      winX = p.x,
      winY = p.y,
      buddySizePx = buddySizePx,
      screenWidth = screenWidthPx,
      screenHeight = screenHeightPx,
    )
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
          else "1x Tap: Talk • 2x Tap: Ask Screen • 3s Hold: Menu • Drag down: Snooze"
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
        val (anchorX, anchorY) = computeDefaultAnchor(latestPrefs.character)
        x = anchorX
        y = anchorY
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

          RoamiesMobileTheme(themeMode = prefs.themeMode, isSkydiveMinimal = prefs.character == CompanionCharacter.SKYDIVE) {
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
              animationsPaused = !isScreenInteractive || runtimeState == OverlayRuntimeState.SNOOZED,
              lowRamMode = prefs.lowRamModeEnabled,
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
                  openPixelRadialMenu()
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
            publishCurrentBuddyPosition()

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
    publishCurrentBuddyPosition()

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

          RoamiesMobileTheme(themeMode = prefs.themeMode, isSkydiveMinimal = prefs.character == CompanionCharacter.SKYDIVE) {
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
              opacity = prefs.overlayOpacity,
              character = prefs.character,
              onCommitVoice = { app.voiceController.finishListeningAndCommit() },
              onCancelVoice = {
                app.voiceController.stopListening()
                RuntimeOverlayBus.setOverlayState(OverlayRuntimeState.ACTIVE)
              },
              onSendText = { prompt ->
                showTextInput = false
                updateDockVisibilityAndFocus()
                when {
                  isClearScreenCommand(prompt) -> {
                    RuntimeOverlayBus.clearAllDrawings()
                    updateDockVisibilityAndFocus()
                  }
                  isTakeScreenshotCommand(prompt) -> handleTakeScreenshotCommand(prompt)
                  else -> {
                    val looksLikeScreenQuery = containsScreenOrActionCue(prompt)
                    if (looksLikeScreenQuery && prefs.screenVisionEnabled && screenCapturer.hasActiveProjection) {
                      submitPrompt(prompt, includeScreen = true)
                    } else {
                      submitPrompt(prompt, includeScreen = false)
                    }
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
              onDragCardDelta = { dx, dy ->
                val p = dockParams ?: return@FloatingTypeBarAndCards
                p.x = (p.x + dx.roundToInt()).coerceIn(0, (screenWidthPx - 200).coerceAtLeast(0))
                p.y = (p.y + dy.roundToInt()).coerceIn(0, (screenHeightPx - 200).coerceAtLeast(0))
                try {
                  windowManager.updateViewLayout(this, p)
                } catch (_: Exception) {}
              },
              onAskAboutImage = {
                submitPrompt("Explain what is shown on this screenshot clearly and concisely.", includeScreen = true)
              },
              onOpenUrl = { url ->
                val safeUrl = if (url.startsWith("http")) url else "https://$url"
                try {
                  startActivity(
                    Intent(Intent.ACTION_VIEW, Uri.parse(safeUrl)).apply {
                      addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                  )
                } catch (_: Exception) {
                  RuntimeOverlayBus.reportDynamicError("Link Error", "Could not open URL: $safeUrl")
                }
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

  private fun openPixelRadialMenu() {
    if (showPixelMenu) return
    showTextInput = false
    showSnoozeZone(false)
    updateDockVisibilityAndFocus()
    showPixelMenu = true
    buddyView?.visibility = View.INVISIBLE
    RuntimeOverlayBus.triggerTapHop()
    emitPopUpWakeParticles()

    if (pixelMenuView == null) {
      val lc = OverlayLifecycleOwner().also { it.onCreate() }
      pixelMenuLifecycle = lc
      val params =
        WindowManager.LayoutParams(
          WindowManager.LayoutParams.MATCH_PARENT,
          WindowManager.LayoutParams.MATCH_PARENT,
          WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
          WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
          PixelFormat.TRANSLUCENT,
        )
      val view =
        ComposeView(this).apply {
          isFocusableInTouchMode = true
          setViewTreeLifecycleOwner(lc)
          setViewTreeSavedStateRegistryOwner(lc)
          setViewTreeViewModelStoreOwner(lc)
          setContent {
            val prefs by app.repository.preferencesFlow.collectAsState(initial = RoamiesPreferences())
            RoamiesMobileTheme(themeMode = prefs.themeMode, isSkydiveMinimal = prefs.character == CompanionCharacter.SKYDIVE) {
              PixelRadialMenuOverlay(
                character = prefs.character,
                ledGlowIntensity = prefs.ledGlowIntensity,
                opacity = prefs.overlayOpacity,
                onDismiss = { closePixelRadialMenu() },
                onSelectOption = { option ->
                  closePixelRadialMenu()
                  when (option) {
                    PixelMenuOption.CHAT -> openTypeInputBar()
                    PixelMenuOption.MIC -> handleTalkGesture()
                    PixelMenuOption.VIDEO -> launchVideoVision()
                    PixelMenuOption.SCREEN_SHARE -> handleAskScreenGesture()
                  }
                },
              )
            }
          }
        }
      pixelMenuView = view
      try {
        windowManager.addView(view, params)
        view.requestFocus()
      } catch (_: Exception) {
        pixelMenuLifecycle?.onDestroy()
        pixelMenuLifecycle = null
        pixelMenuView = null
        showPixelMenu = false
        buddyView?.visibility = View.VISIBLE
      }
    }
  }

  private fun closePixelRadialMenu() {
    showPixelMenu = false
    pixelMenuView?.let { v ->
      try {
        windowManager.removeView(v)
      } catch (_: Exception) {}
    }
    pixelMenuLifecycle?.onDestroy()
    pixelMenuLifecycle = null
    pixelMenuView = null
    if (RuntimeOverlayBus.overlayState.value != OverlayRuntimeState.SNOOZED) {
      buddyView?.visibility = View.VISIBLE
    }
    updateDockVisibilityAndFocus()
  }

  private fun launchVideoVision() {
    RuntimeOverlayBus.triggerTapHop()
    startActivity(
      Intent(this, VideoVisionActivity::class.java).apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
      }
    )
  }

  private fun snoozeForFiveMinutes() {
    app.voiceController.stopListening()
    app.voiceController.stopSpeaking()
    showTextInput = false
    closePixelRadialMenu()
    showSnoozeZone(false)
    buddyView?.visibility = View.GONE
    dockView?.visibility = View.GONE
    updateGuidanceOverlayVisibility(false)
    updateDynamicErrorOverlayVisibility(false)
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
    wakeFromSnooze()
    val command = match.trailingCommand.trim()
    if (command.isNotEmpty()) {
      when {
        isClearScreenCommand(command) -> {
          RuntimeOverlayBus.clearAllDrawings()
          updateDockVisibilityAndFocus()
          syncWakeWordListener()
        }
        isTakeScreenshotCommand(command) -> handleTakeScreenshotCommand(command)
        else -> {
          val asksScreen = containsScreenOrActionCue(command) || latestPrefs.accessibilityControlEnabled
          submitPrompt(command, includeScreen = asksScreen && screenCapturer.hasActiveProjection)
        }
      }
    } else {
      serviceScope.launch {
        delay(240L)
        handleTalkGesture()
      }
    }
  }

  private fun computeRightCenterEdgeAnchor(): Pair<Int, Int> {
    var topInset = statusBarTopInsetPx()
    var bottomInset = (24 * resources.displayMetrics.density).roundToInt()
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
      val insets =
        windowManager.currentWindowMetrics.windowInsets.getInsetsIgnoringVisibility(
          WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout()
        )
      topInset = insets.top
      bottomInset = insets.bottom
    }
    val usableHeight = (screenHeightPx - topInset - bottomInset).coerceAtLeast(buddySizePx)
    val anchorX = (screenWidthPx - buddySizePx).coerceAtLeast(0)
    val anchorY = (topInset + (usableHeight - buddySizePx) / 2f).roundToInt().coerceAtLeast(topInset)
    return anchorX to anchorY
  }

  private fun computeSkydiveTopCenterAnchor(): Pair<Int, Int> {
    val topInset = statusBarTopInsetPx()
    val anchorX = ((screenWidthPx - buddySizePx) / 2f).roundToInt().coerceAtLeast(0)
    val anchorY = topInset + (6 * resources.displayMetrics.density).roundToInt()
    return anchorX to anchorY
  }

  private fun computeDefaultAnchor(character: CompanionCharacter): Pair<Int, Int> =
    if (character == CompanionCharacter.SKYDIVE) {
      computeSkydiveTopCenterAnchor()
    } else {
      computeRightCenterEdgeAnchor()
    }

  private fun snapBuddyToDefaultAnchor() {
    val p = buddyParams ?: return
    val view = buddyView ?: return
    val (ax, ay) = computeDefaultAnchor(latestPrefs.character)
    p.x = ax
    p.y = ay
    try {
      windowManager.updateViewLayout(view, p)
    } catch (_: Exception) {}
    publishCurrentBuddyPosition()
  }

  private fun snapBuddyToRightCenterEdge() = snapBuddyToDefaultAnchor()

  private fun cancelActiveTask(spokenFeedback: String? = null) {
    RuntimeOverlayBus.requestStop()
    activeTaskJob?.cancel()
    activeTaskJob = null
    geminiLiveClient.disconnect()
    app.voiceController.stopListening()
    app.voiceController.stopSpeaking()
    RuntimeOverlayBus.setToolAnimation(ToolUseAnimation.NONE)
    RuntimeOverlayBus.clearCursor()
    RuntimeOverlayBus.setStreamingPartialText("")
    RuntimeOverlayBus.setOverlayState(OverlayRuntimeState.ACTIVE)
    if (!spokenFeedback.isNullOrBlank()) {
      speakGuaranteed(spokenFeedback, latestPrefs)
    }
  }

  private fun speakGuaranteed(text: String, prefs: RoamiesPreferences) {
    val clean = text.trim()
    if (clean.isEmpty()) return
    app.voiceController.speak(
      text = clean,
      mode = prefs.voiceOutputMode,
      character = prefs.character,
      geminiApiKey = app.secureKeyStore.getGeminiApiKey(),
      geminiTtsVoice = prefs.geminiTtsVoice,
      fishApiKey = app.secureKeyStore.getFishAudioApiKey(),
      fishReferenceId = app.secureKeyStore.getFishAudioReferenceId(),
      onFallbackNotice = { notice ->
        RuntimeOverlayBus.reportDynamicError(
          shortTitle = RuntimeOverlayBus.classifyShortErrorTitle(notice, "Voice Error"),
          details = notice,
        )
      },
    )
  }

  private fun triggerDizzyDriftAndBounce() {
    val p = buddyParams ?: return
    val view = buddyView ?: return
    if (RuntimeOverlayBus.overlayState.value == OverlayRuntimeState.SNOOZED || view.visibility != View.VISIBLE) {
      return
    }
    dizzyDriftJob?.cancel()
    snapJob?.cancel()
    flingJob?.cancel()
    RuntimeOverlayBus.triggerDizzyDrift(3000L)
    emitPopUpWakeParticles()

    dizzyDriftJob =
      serviceScope.launch {
        val startX = p.x.toFloat()
        val startY = p.y.toFloat()
        val maxX = (screenWidthPx - buddySizePx).coerceAtLeast(0).toFloat()
        val maxY = (screenHeightPx - buddySizePx).coerceAtLeast(0).toFloat()
        val targetX = (startX - screenWidthPx * 0.36f).coerceIn(0f, maxX)
        val totalMs = 2800L
        var elapsed = 0L
        val stepMs = 16L
        while (elapsed < totalMs) {
          val t = elapsed.toFloat() / totalMs
          val waveX =
            if (t < 0.72f) {
              val u = t / 0.72f
              startX + (targetX - startX) * sin(u * Math.PI).toFloat()
            } else {
              val (ax, _) = computeDefaultAnchor(latestPrefs.character)
              val u = (t - 0.72f) / 0.28f
              startX + (ax.toFloat() - startX) * u
            }
          val waveY = (startY + sin(elapsed * 0.014).toFloat() * 72f).coerceIn(0f, maxY)
          p.x = waveX.roundToInt().coerceIn(0, maxX.roundToInt())
          p.y = waveY.roundToInt().coerceIn(0, maxY.roundToInt())
          try {
            windowManager.updateViewLayout(view, p)
          } catch (_: Exception) {}
          publishCurrentBuddyPosition()
          if (elapsed % 128L == 0L) {
            val now = System.currentTimeMillis()
            RuntimeOverlayBus.emitFlingParticles(
              listOf(
                FlingParticle(
                  id = now + elapsed,
                  xPx = p.x + buddySizePx / 2f,
                  yPx = p.y + buddySizePx / 2f,
                  vxPx = (Random.nextFloat() - 0.5f) * 140f,
                  vyPx = -80f - Random.nextFloat() * 90f,
                  radiusDp = 3f + Random.nextFloat() * 3f,
                  createdAtMs = now,
                )
              )
            )
          }
          delay(stepMs)
          elapsed += stepMs
        }
        snapBuddyToRightCenterEdge()
      }
  }

  private fun wakeFromSnooze() {
    snoozeJob?.cancel()
    snoozeJob = null
    isInSnoozeZone = false
    shakeDetector.stopWakeListening()
    shakeDetector.setBuddyVisible(true)
    RuntimeOverlayBus.setSnoozeUntil(0L)
    if (RuntimeOverlayBus.overlayState.value == OverlayRuntimeState.SNOOZED ||
      buddyView?.visibility != View.VISIBLE
    ) {
      buddyView?.visibility = View.VISIBLE
      snapBuddyToRightCenterEdge()
      updateDockVisibilityAndFocus()
      updateDynamicErrorOverlayVisibility(RuntimeOverlayBus.dynamicError.value != null)
      RuntimeOverlayBus.setOverlayState(OverlayRuntimeState.ACTIVE)
      RuntimeOverlayBus.triggerWakeBurst()
      RuntimeOverlayBus.triggerMood(RoamieMood.EXCITED_HOP, 1400L)
      emitPopUpWakeParticles()
      promoteForeground(
        includeMediaProjection = screenCapturer.hasActiveProjection,
        isSnoozed = false,
        includeMicrophone = latestPrefs.wakeWordEnabled && app.voiceController.hasMicPermission(),
      )
    } else {
      RuntimeOverlayBus.triggerWakeBurst()
      RuntimeOverlayBus.triggerMood(RoamieMood.EXCITED_HOP, 1100L)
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
          publishCurrentBuddyPosition()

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
          publishCurrentBuddyPosition()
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
    publishCurrentBuddyPosition()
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
            val prefs by app.repository.preferencesFlow.collectAsState(initial = RoamiesPreferences())
            val resp by RuntimeOverlayBus.latestResponse.collectAsState()
            val idx by RuntimeOverlayBus.walkthroughStepIndex.collectAsState()
            val ripple by RuntimeOverlayBus.activeTapRipple.collectAsState()
            GuidanceAndFeedbackOverlay(
              steps = resp?.walkthroughSteps.orEmpty(),
              currentIndex = idx,
              tapRipple = ripple,
              character = prefs.character,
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
              character = prefs.character,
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

  private fun statusBarTopInsetPx(): Int {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
      val insets =
        windowManager.currentWindowMetrics.windowInsets.getInsetsIgnoringVisibility(
          WindowInsets.Type.statusBars() or WindowInsets.Type.displayCutout()
        )
      if (insets.top > 0) return insets.top
    }
    val resId = resources.getIdentifier("status_bar_height", "dimen", "android")
    return if (resId > 0) resources.getDimensionPixelSize(resId) else (28 * resources.displayMetrics.density).roundToInt()
  }

  private fun updateDynamicErrorOverlayVisibility(show: Boolean) {
    val showSkydivePill =
      latestPrefs.character == CompanionCharacter.SKYDIVE && latestPrefs.topNotchPinned
    val shouldShow =
      (show || showSkydivePill) &&
        RuntimeOverlayBus.overlayState.value != OverlayRuntimeState.SNOOZED &&
        !cursorPassthroughActive
    val desiredTopOffset =
      if (showSkydivePill) {
        statusBarTopInsetPx() + buddySizePx + (10 * resources.displayMetrics.density).roundToInt()
      } else {
        statusBarTopInsetPx() + (6 * resources.displayMetrics.density).roundToInt()
      }

    if (shouldShow && dynamicErrorView == null) {
      val lc = OverlayLifecycleOwner().also { it.onCreate() }
      dynamicErrorLifecycle = lc
      val params =
        WindowManager.LayoutParams(
          WindowManager.LayoutParams.WRAP_CONTENT,
          WindowManager.LayoutParams.WRAP_CONTENT,
          WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
          WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
          PixelFormat.TRANSLUCENT,
        ).apply {
          gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
          y = desiredTopOffset
        }
      dynamicErrorParams = params
      val view =
        ComposeView(this).apply {
          setViewTreeLifecycleOwner(lc)
          setViewTreeSavedStateRegistryOwner(lc)
          setViewTreeViewModelStoreOwner(lc)
          setContent {
            val prefs by app.repository.preferencesFlow.collectAsState(initial = RoamiesPreferences())
            val errNotice by RuntimeOverlayBus.dynamicError.collectAsState()
            val rtState by RuntimeOverlayBus.overlayState.collectAsState()
            val amp by RuntimeOverlayBus.audioAmplitude.collectAsState()
            val liveConnected by RuntimeOverlayBus.isGeminiLiveConnected.collectAsState()
            val isBusy =
              rtState == OverlayRuntimeState.LISTENING ||
                rtState == OverlayRuntimeState.THINKING ||
                rtState == OverlayRuntimeState.ACTING
            RoamiesMobileTheme(themeMode = prefs.themeMode, isSkydiveMinimal = prefs.character == CompanionCharacter.SKYDIVE) {
              TopDynamicErrorBar(
                notice = errNotice,
                onDismiss = { RuntimeOverlayBus.clearDynamicError() },
                onRetry = { retryPrompt, withScreen -> submitPrompt(retryPrompt, withScreen) },
                character = prefs.character,
                runtimeState = rtState,
                notchPinned = prefs.topNotchPinned,
                isBusyOrListening = isBusy,
                audioAmplitude = amp,
                actionSpeedShortLabel = prefs.actionSpeedMode.shortLabel,
                isTypeOpen = showTextInput,
                isGeminiLiveActive = liveConnected,
                onTapPill = { handleTalkGesture() },
                onToggleVoiceOrType = {
                  if (showTextInput) {
                    showTextInput = false
                    updateDockVisibilityAndFocus()
                    handleTalkGesture()
                  } else {
                    app.voiceController.stopListening()
                    openTypeInputBar()
                  }
                },
                onCycleSpeed = {
                  serviceScope.launch {
                    val order = ActionSpeedMode.entries
                    val nextIdx = (order.indexOf(prefs.actionSpeedMode) + 1) % order.size
                    app.repository.preferencesRepository.setActionSpeedMode(order[nextIdx])
                  }
                },
                onStopAction = { cancelActiveTask("Stopped.") },
              )
            }
          }
        }
      dynamicErrorView = view
      windowManager.addView(view, params)
    } else if (shouldShow && dynamicErrorView != null) {
      val p = dynamicErrorParams
      if (p != null && p.y != desiredTopOffset) {
        p.y = desiredTopOffset
        try {
          windowManager.updateViewLayout(dynamicErrorView, p)
        } catch (_: Exception) {}
      }
      dynamicErrorView?.visibility = View.VISIBLE
    } else if (!shouldShow && dynamicErrorView != null) {
      if (!show && !showSkydivePill) {
        try {
          windowManager.removeView(dynamicErrorView)
        } catch (_: Exception) {}
        dynamicErrorLifecycle?.onDestroy()
        dynamicErrorLifecycle = null
        dynamicErrorView = null
        dynamicErrorParams = null
      } else {
        dynamicErrorView?.visibility = View.INVISIBLE
      }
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
      bView.alpha = if (cursorPassthroughActive) 0.25f else 1f
      if (bParams.flags != desiredFlags) {
        bParams.flags = desiredFlags
        try {
          windowManager.updateViewLayout(bView, bParams)
        } catch (_: Exception) {}
      }
    }
    updateDockVisibilityAndFocus()
    updateDynamicErrorOverlayVisibility(RuntimeOverlayBus.dynamicError.value != null)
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
          RuntimeOverlayBus.activeNudge.value != null)

    // Hide dock cards during automated Accessibility tap/scroll gestures so they never steal taps
    view.visibility =
      when {
        !hasContent -> View.GONE
        cursorPassthroughActive -> View.INVISIBLE
        else -> View.VISIBLE
      }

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
      RuntimeOverlayBus.clearDynamicError()
      RuntimeOverlayBus.setOverlayState(OverlayRuntimeState.LISTENING)
      app.voiceController.startListening(
        mode = prefs.speechInputMode,
        groqApiKey = groqKey,
        hint = "Speak naturally — tap Send or pause",
        onResult = { spoken ->
          RuntimeOverlayBus.setOverlayState(OverlayRuntimeState.ACTIVE)
          when {
            isClearScreenCommand(spoken) -> {
              RuntimeOverlayBus.clearAllDrawings()
              updateDockVisibilityAndFocus()
            }
            isTakeScreenshotCommand(spoken) -> handleTakeScreenshotCommand(spoken)
            else -> {
              val asksScreen = containsScreenOrActionCue(spoken) || prefs.accessibilityControlEnabled
              submitPrompt(spoken, includeScreen = asksScreen && screenCapturer.hasActiveProjection)
            }
          }
        },
        onError = { err ->
          RuntimeOverlayBus.setOverlayState(OverlayRuntimeState.ACTIVE)
          RuntimeOverlayBus.reportDynamicError("Voice Error", err)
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
        RuntimeOverlayBus.reportDynamicError("No Screen", "Screen Vision is toggled OFF in Abilities.")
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
      RuntimeOverlayBus.clearDynamicError()
      RuntimeOverlayBus.setOverlayState(OverlayRuntimeState.LISTENING)
      app.voiceController.startListening(
        mode = prefs.speechInputMode,
        groqApiKey = groqKey,
        hint = "Ask about your screen — tap Send when ready",
        onResult = { spoken ->
          RuntimeOverlayBus.setOverlayState(OverlayRuntimeState.ACTIVE)
          when {
            isClearScreenCommand(spoken) -> {
              RuntimeOverlayBus.clearAllDrawings()
              updateDockVisibilityAndFocus()
            }
            isTakeScreenshotCommand(spoken) -> handleTakeScreenshotCommand(spoken)
            else -> submitPrompt(spoken, includeScreen = true)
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
        "screenshot",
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

  private fun isTakeScreenshotCommand(text: String): Boolean {
    val clean = text.trim().lowercase()
    return clean.contains("take a screenshot") ||
      clean.contains("take screenshot") ||
      clean.contains("capture screen") ||
      clean.contains("capture the screen") ||
      clean.contains("screenshot lo") ||
      clean.contains("screenshot le") ||
      clean == "screenshot"
  }

  private fun isClearScreenCommand(text: String): Boolean {
    val clean = text.trim().lowercase()
    return clean == "clear screen" ||
      clean == "clear drawings" ||
      clean == "clear" ||
      clean.contains("clear the screen")
  }

  private fun handleTakeScreenshotCommand(promptText: String) {
    if (!screenCapturer.hasActiveProjection) {
      startActivity(
        Intent(this, MediaProjectionPromptActivity::class.java).apply {
          addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
          putExtra(MediaProjectionPromptActivity.EXTRA_PENDING_PROMPT, promptText.ifBlank { "take a screenshot" })
        }
      )
      return
    }
    serviceScope.launch {
      refreshScreenMetrics()
      RuntimeOverlayBus.setToolAnimation(ToolUseAnimation.SCREEN_VISION)
      val captured = captureFullScreenshotHidingOverlays()
      RuntimeOverlayBus.setToolAnimation(ToolUseAnimation.NONE)
      if (captured != null) {
        RuntimeOverlayBus.triggerMood(RoamieMood.WINK_SUCCESS, 2200L)
        val spokenMsg = "Screenshot saved to ${captured.savedLocationLabel}."
        val prefs = app.repository.preferencesFlow.first()
        speakGuaranteed(spokenMsg, prefs)
        RuntimeOverlayBus.publishResponse(
          StructuredBuddyResponse(
            mode = "explain",
            spokenSummary = spokenMsg,
            explainCard =
              ExplainCardContent(
                cardType = "screenshot",
                title = "Screenshot Saved",
                summary = "Full-resolution PNG saved to ${captured.savedLocationLabel}.",
                bullets =
                  listOf(
                    "Share immediately or tap Ask AI to explain",
                    "Stored cleanly in Gallery without broad permissions",
                  ),
                savedScreenshotBase64 = captured.thumbnailJpegBase64,
                savedScreenshotLabel = captured.savedLocationLabel,
                statusBadge = "Saved",
              ),
          )
        )
      } else {
        RuntimeOverlayBus.reportDynamicError(
          shortTitle = "No Screen",
          details = "Screenshot capture returned empty frame. Re-grant Screen Vision permission.",
          retryPrompt = promptText.ifBlank { "take a screenshot" },
          includeScreenOnRetry = true,
        )
      }
    }
  }

  private fun handleImageFileVisionPrompt(filePath: String, prompt: String) {
    serviceScope.launch(Dispatchers.IO) {
      val imageBytes =
        try {
          val file = java.io.File(filePath)
          val bytes = if (file.exists()) file.readBytes() else null
          runCatching { file.delete() }
          bytes
        } catch (_: Exception) {
          null
        }
      launch(Dispatchers.Main.immediate) {
        if (imageBytes != null && imageBytes.isNotEmpty()) {
          submitPrompt(prompt, includeScreen = false, overrideImageJpegBytes = imageBytes)
        } else {
          RuntimeOverlayBus.reportDynamicError(
            shortTitle = "Camera Failed",
            details = "Could not read captured camera frame for AI analysis.",
          )
        }
      }
    }
  }

  private fun submitPrompt(
    prompt: String,
    includeScreen: Boolean,
    overrideImageJpegBytes: ByteArray? = null,
  ) {
    activeTaskJob?.cancel()
    RuntimeOverlayBus.clearStop()
    val startedAtMs = System.currentTimeMillis()
    activeTaskJob = serviceScope.launch {
      val prefs = app.repository.preferencesFlow.first()

      // Layer 1 Credit Saver: zero-credit <150ms local fast path for simple single commands
      if (prefs.creditSaverEnabled && overrideImageJpegBytes == null) {
        val fastMatch = LocalFastPathRouter.match(prompt)
        if (fastMatch != null) {
          RuntimeOverlayBus.recordLocalFastHit(850L)
          if (fastMatch.deviceActions.any { it.actionType == "take_screenshot" }) {
            handleTakeScreenshotCommand(prompt)
            return@launch
          }
          if (fastMatch.spokenSummary == "Stopped.") {
            cancelActiveTask("Stopped.")
            return@launch
          }
          RuntimeOverlayBus.triggerMood(RoamieMood.SPEED_DASH, 1100L)
          applyStructuredResponse(
            userPrompt = prompt,
            resp = fastMatch,
            prefs = prefs,
            speakAloud = true,
            recordChat = true,
            isIntermediateStep = false,
          )
          return@launch
        }
      }

      val providerKeys = app.secureKeyStore.getKeysForProvider(prefs.llmProvider)
      val providerKey = providerKeys.firstOrNull().orEmpty()
      val routers = app.secureKeyStore.getRouterEndpoints()
      val hasAnyRouter = routers.any { it.isAvailable() }
      if (
        providerKey.isBlank() &&
          !hasAnyRouter &&
          prefs.llmProvider != LlmProvider.CUSTOM &&
          prefs.llmProvider != LlmProvider.GEMMA_ON_DEVICE
      ) {
        RuntimeOverlayBus.reportDynamicError(
          shortTitle = "Key Invalid",
          details = "Add a ${prefs.llmProvider.displayName} API key or free router in the Model section.",
        )
        return@launch
      }

      RuntimeOverlayBus.setOverlayState(OverlayRuntimeState.THINKING)
      RuntimeOverlayBus.setStreamingPartialText("")
      val bp = buddyParams
      val buddyNormX =
        if (bp != null) (((bp.x + buddySizePx / 2f) / screenWidthPx.coerceAtLeast(1)) * 1000f).roundToInt()
        else 500
      val buddyNormY =
        if (bp != null) (((bp.y + buddySizePx / 2f) / screenHeightPx.coerceAtLeast(1)) * 1000f).roundToInt()
        else 500
      RuntimeOverlayBus.setCursorState(CursorMode.THINKING_SCAN, buddyNormX, buddyNormY, "Thinking")

      // Optional Gemini Live WebSocket fast path for pure conversational turns
      val geminiKey = app.secureKeyStore.getGeminiApiKey()
      if (
        prefs.geminiLiveModeEnabled &&
          geminiKey.isNotBlank() &&
          !includeScreen &&
          overrideImageJpegBytes == null &&
          !LocalFastPathRouter.requiresVisionPixels(prompt)
      ) {
        var streamedFirstSentence = false
        val liveRes =
          geminiLiveClient.sendTurn(
            apiKey = geminiKey,
            prompt = prompt,
            systemInstruction = "You are ${prefs.character.displayName}, a snappy helpful Android voice companion. Reply concisely in 1-2 sentences.",
            onPartialText = { partial ->
              RuntimeOverlayBus.setStreamingPartialText(partial)
              if (!streamedFirstSentence && partial.length >= 24 && (partial.contains('.') || partial.contains('!') || partial.contains('?'))) {
                val sentence = partial.substringBefore('.').substringBefore('!').substringBefore('?').trim()
                if (sentence.length >= 10) {
                  streamedFirstSentence = true
                  app.voiceController.speakSentenceChunk(sentence, prefs.voiceOutputMode, prefs.character, isFirstChunk = true)
                }
              }
            },
          )
        if (liveRes.isSuccess) {
          val reply = liveRes.getOrNull().orEmpty()
          RuntimeOverlayBus.setActiveRouterTelemetry("Gemini Live WS", 0, false)
          RuntimeOverlayBus.publishResponse(
            StructuredBuddyResponse(
              mode = "chat",
              spokenSummary = reply,
              explainCard =
                ExplainCardContent(
                  cardType = "summary",
                  title = "${prefs.character.displayName} Live",
                  summary = reply,
                  statusBadge = "Live WS",
                ),
            )
          )
          if (!streamedFirstSentence) {
            speakGuaranteed(reply, prefs)
          }
          RuntimeOverlayBus.setStreamingPartialText("")
          RuntimeOverlayBus.setOverlayState(OverlayRuntimeState.ACTIVE)
          RuntimeOverlayBus.clearCursor()
          return@launch
        }
        // On failure, silently fall through to Hybrid Credit-Saver below
      }

      val memories = app.repository.getMemoriesSnapshot()
      val skills = if (prefs.learnSkillsEnabled) app.repository.getSkillsSnapshot() else emptyList()
      val mcpServers = app.repository.getEnabledMcpServersSnapshot()
      val history = app.repository.recentChatFlow.first().reversed()

      refreshScreenMetrics()
      var currentA11yTree =
        if (prefs.accessibilityControlEnabled) {
          RoamiesA11yBridge.captureVisibleNodesSummary(this@RoamiesOverlayService, screenWidthPx, screenHeightPx)
        } else null

      // Layer 2 Credit Saver: UI-Tree-First (skip JPEG when tree is rich and vision pixels aren't needed)
      val treeIsRich = currentA11yTree.orEmpty().lines().count { it.startsWith("- ") } >= 4
      val needsPixels = LocalFastPathRouter.requiresVisionPixels(prompt) || overrideImageJpegBytes != null
      val shouldCaptureInitial =
        overrideImageJpegBytes == null &&
          includeScreen &&
          prefs.screenVisionEnabled &&
          screenCapturer.hasActiveProjection &&
          (!prefs.uiTreeFirstEnabled || !treeIsRich || needsPixels)

      if (includeScreen && !shouldCaptureInitial && overrideImageJpegBytes == null && prefs.uiTreeFirstEnabled) {
        RuntimeOverlayBus.recordVisionSkip(1200L)
      }

      val initialScreenshot =
        overrideImageJpegBytes ?: if (shouldCaptureInitial) captureScreenIfAllowed(true, prefs) else null
      if (initialScreenshot != null) {
        RuntimeOverlayBus.setToolAnimation(ToolUseAnimation.SCREEN_VISION)
        updateLastFrameSignature(initialScreenshot)
      }

      app.repository.addChatMessage(
        role = "user",
        text = prompt,
        hadScreenshot = initialScreenshot != null,
      )

      val executedLog = mutableListOf<String>()
      val maxSteps = prefs.maxAgentSteps.coerceIn(2, 10)
      var currentStep = 0
      var currentPrompt = prompt
      var currentScreenshot = initialScreenshot
      var lastSpokenSummary = ""
      var spokeFinal = false

      while (currentStep < maxSteps) {
        if (RuntimeOverlayBus.isStopRequestedSince(startedAtMs)) {
          RuntimeOverlayBus.clearCursor()
          RuntimeOverlayBus.setToolAnimation(ToolUseAnimation.NONE)
          RuntimeOverlayBus.setOverlayState(OverlayRuntimeState.ACTIVE)
          return@launch
        }
        currentStep++
        refreshScreenMetrics()
        var startedEarlyTts = false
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
            routerEndpoints = routers,
            extraProviderKeys = providerKeys.drop(1),
            onPartialText = { partial ->
              RuntimeOverlayBus.setStreamingPartialText(partial)
              if (
                currentStep == 1 &&
                  !startedEarlyTts &&
                  partial.length >= 22 &&
                  (partial.contains('.') || partial.contains('!') || partial.contains('?'))
              ) {
                val sentence =
                  partial.substringBefore('.').substringBefore('!').substringBefore('?').trim()
                if (sentence.length >= 10) {
                  startedEarlyTts = true
                  app.voiceController.speakSentenceChunk(
                    sentence,
                    prefs.voiceOutputMode,
                    prefs.character,
                    isFirstChunk = true,
                  )
                }
              }
            },
            onRouterUsed = { label, keyIdx, didFailover ->
              RuntimeOverlayBus.setActiveRouterTelemetry(label, keyIdx, didFailover)
            },
            onRouter429 = { id -> app.secureKeyStore.recordRouter429(id) },
            onRouterSuccess = { id -> app.secureKeyStore.recordRouterSuccess(id) },
          )

        var stepSucceeded = false
        var shouldContinue = false

        firstResult.fold(
          onSuccess = { firstResp ->
            stepSucceeded = true
            lastSpokenSummary = firstResp.spokenSummary
            if (firstResp.deviceActions.any { it.actionType.equals("take_screenshot", ignoreCase = true) }) {
              RuntimeOverlayBus.setToolAnimation(ToolUseAnimation.NONE)
              RuntimeOverlayBus.clearCursor()
              RuntimeOverlayBus.setOverlayState(OverlayRuntimeState.ACTIVE)
              spokeFinal = true
              handleTakeScreenshotCommand(currentPrompt)
              shouldContinue = false
              return@fold
            }

            val webOutcome = executeWebOrMcpToolIfRequested(firstResp, prefs, mcpServers)
            val rawFinal =
              if (webOutcome.observationText != null) {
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
                  toolObservation = webOutcome.observationText,
                  screenWidth = screenWidthPx,
                  screenHeight = screenHeightPx,
                  routerEndpoints = routers,
                  extraProviderKeys = providerKeys.drop(1),
                ).getOrDefault(firstResp)
              } else {
                firstResp
              }
            lastSpokenSummary = rawFinal.spokenSummary
            val withWebCard = attachWebSourceToResponse(rawFinal, webOutcome)
            val enriched = enrichResponseWithGeminiImage(withWebCard, currentScreenshot, currentPrompt)
            val runnableCount = countRunnableActions(enriched, prefs)
            val willContinueLoop =
              currentStep < maxSteps &&
                enriched.continueObserving &&
                runnableCount > 0 &&
                prefs.accessibilityControlEnabled &&
                !RuntimeOverlayBus.isStopRequestedSince(startedAtMs)

            val shouldSpeakNow = !willContinueLoop && !startedEarlyTts
            if (shouldSpeakNow || startedEarlyTts) spokeFinal = !willContinueLoop

            val outcome =
              applyStructuredResponse(
                userPrompt = prompt,
                resp = enriched,
                prefs = prefs,
                speakAloud = shouldSpeakNow,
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
                delay(prefs.actionSpeedMode.stepDelayMs.coerceAtLeast(350L))
                var settledSummary = ""
                for (attempt in 0 until 6) {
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
                    delay(260L)
                    break
                  }
                  delay(320L)
                }
                refreshScreenMetrics()
                currentA11yTree =
                  RoamiesA11yBridge.captureVisibleNodesSummary(
                    this@RoamiesOverlayService,
                    screenWidthPx,
                    screenHeightPx,
                  ).ifBlank { settledSummary }
              } else {
                delay(prefs.actionSpeedMode.stepDelayMs.coerceAtLeast(220L) + 280L)
                refreshScreenMetrics()
                currentA11yTree =
                  RoamiesA11yBridge.captureVisibleNodesSummary(
                    this@RoamiesOverlayService,
                    screenWidthPx,
                    screenHeightPx,
                  )
              }

              // Frame-diff credit saver: only upload a fresh screenshot if pixels changed meaningfully
              val stepTreeRich = currentA11yTree.orEmpty().lines().count { it.startsWith("- ") } >= 4
              val wantsStepPixels = !prefs.uiTreeFirstEnabled || !stepTreeRich || needsPixels
              if (wantsStepPixels && (includeScreen || screenCapturer.hasActiveProjection)) {
                val candidate = captureScreenIfAllowed(true, prefs)
                if (candidate != null && prefs.frameDiffEnabled && !isFrameChanged(candidate)) {
                  currentScreenshot = null
                  RuntimeOverlayBus.recordVisionSkip(1200L)
                } else {
                  currentScreenshot = candidate
                  if (candidate != null) updateLastFrameSignature(candidate)
                }
              } else {
                currentScreenshot = null
                if (prefs.uiTreeFirstEnabled) RuntimeOverlayBus.recordVisionSkip(1200L)
              }

              currentPrompt =
                buildString {
                  append("Goal: $prompt\n")
                  append("Done: ${executedLog.joinToString(" -> ")}\n")
                  append("Inspect updated live UI tree & finish goal, or set continueObserving=false.")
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
            val details = err.message ?: "${prefs.llmProvider.displayName} request failed."
            RuntimeOverlayBus.reportDynamicError(
              shortTitle = RuntimeOverlayBus.classifyShortErrorTitle(details, "API Error"),
              details = details,
              retryPrompt = prompt,
              includeScreenOnRetry = includeScreen,
            )
            speakGuaranteed("Sorry, I hit an error: ${RuntimeOverlayBus.classifyShortErrorTitle(details, "API Error")}.", prefs)
            spokeFinal = true
          },
        )

        if (!stepSucceeded || !shouldContinue) break
      }

      // Guaranteed voice output even when the loop exits early or reaches maxSteps
      if (!spokeFinal && lastSpokenSummary.isNotBlank() && !RuntimeOverlayBus.isStopRequestedSince(startedAtMs)) {
        speakGuaranteed(lastSpokenSummary, prefs)
      }
      RuntimeOverlayBus.setStreamingPartialText("")
      if (RuntimeOverlayBus.overlayState.value == OverlayRuntimeState.THINKING) {
        RuntimeOverlayBus.setOverlayState(OverlayRuntimeState.ACTIVE)
      }
    }
  }

  private fun updateLastFrameSignature(jpegBytes: ByteArray) {
    runCatching {
      val opts = BitmapFactory.Options().apply { inSampleSize = 8 }
      val bmp = BitmapFactory.decodeByteArray(jpegBytes, 0, jpegBytes.size, opts) ?: return
      lastFrameSignature = FrameDiffHelper.signatureFromBitmap(bmp)
      bmp.recycle()
    }
  }

  private fun isFrameChanged(jpegBytes: ByteArray): Boolean {
    return runCatching {
      val opts = BitmapFactory.Options().apply { inSampleSize = 8 }
      val bmp = BitmapFactory.decodeByteArray(jpegBytes, 0, jpegBytes.size, opts) ?: return true
      val sig = FrameDiffHelper.signatureFromBitmap(bmp)
      bmp.recycle()
      val changed = FrameDiffHelper.hasMeaningfulChange(lastFrameSignature, sig)
      if (changed) lastFrameSignature = sig
      changed
    }.getOrDefault(true)
  }

  private suspend fun <T> withOverlaysHiddenForCapture(block: suspend () -> T): T {
    val wasBuddyVisible = buddyView?.visibility == View.VISIBLE
    val wasCursorVisible = cursorView?.visibility == View.VISIBLE
    val wasGuidanceVisible = guidanceView?.visibility == View.VISIBLE
    val wasPixelMenuVisible = pixelMenuView?.visibility == View.VISIBLE
    buddyView?.visibility = View.INVISIBLE
    dockView?.visibility = View.INVISIBLE
    cursorView?.visibility = View.INVISIBLE
    guidanceView?.visibility = View.INVISIBLE
    dynamicErrorView?.visibility = View.INVISIBLE
    pixelMenuView?.visibility = View.INVISIBLE
    return try {
      delay(105L)
      block()
    } finally {
      if (wasBuddyVisible && RuntimeOverlayBus.overlayState.value != OverlayRuntimeState.SNOOZED && !showPixelMenu) {
        buddyView?.visibility = View.VISIBLE
      }
      if (wasCursorVisible) {
        cursorView?.visibility = View.VISIBLE
      }
      if (wasGuidanceVisible) {
        guidanceView?.visibility = View.VISIBLE
      }
      if (wasPixelMenuVisible && showPixelMenu) {
        pixelMenuView?.visibility = View.VISIBLE
      }
      updateDockVisibilityAndFocus()
      updateDynamicErrorOverlayVisibility(RuntimeOverlayBus.dynamicError.value != null)
    }
  }

  private suspend fun captureScreenIfAllowed(
    includeScreen: Boolean,
    prefs: RoamiesPreferences,
  ): ByteArray? {
    if (!includeScreen || !prefs.screenVisionEnabled || !screenCapturer.hasActiveProjection) {
      return null
    }
    return withOverlaysHiddenForCapture {
      screenCapturer.captureSingleFrameJpeg(screenWidthPx, screenHeightPx, densityDpi)
    }
  }

  private suspend fun captureFullScreenshotHidingOverlays(): CapturedScreenshotResult? {
    if (!screenCapturer.hasActiveProjection) return null
    return withOverlaysHiddenForCapture {
      screenCapturer.captureAndSaveScreenshot(screenWidthPx, screenHeightPx, densityDpi)
    }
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

  private data class WebAndMcpOutcome(
    val observationText: String? = null,
    val webSourceUrl: String? = null,
    val webSourceDomain: String? = null,
    val webSnapshotBase64: String? = null,
  )

  private suspend fun executeWebOrMcpToolIfRequested(
    resp: StructuredBuddyResponse,
    prefs: RoamiesPreferences,
    mcpServers: List<McpServerEntity>,
  ): WebAndMcpOutcome {
    val obsParts = mutableListOf<String>()
    var primaryUrl: String? = null

    if (prefs.webSearchEnabled && !resp.webSearchQuery.isNullOrBlank()) {
      RuntimeOverlayBus.setToolAnimation(ToolUseAnimation.WEB_MCP)
      app.mcpAndWebEngine.searchWeb(resp.webSearchQuery).onSuccess { text ->
        obsParts.add("Web Search (${resp.webSearchQuery}):\n$text")
        if (primaryUrl == null) {
          primaryUrl = WebSnapshotCapturer.extractFirstWebUrl(text)
        }
      }
    }

    if (prefs.webSearchEnabled && !resp.fetchPageUrl.isNullOrBlank()) {
      RuntimeOverlayBus.setToolAnimation(ToolUseAnimation.WEB_MCP)
      primaryUrl = resp.fetchPageUrl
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

    val capturedSnap =
      primaryUrl?.let { targetUrl ->
        WebSnapshotCapturer.captureSnapshot(this@RoamiesOverlayService, targetUrl)
      }

    return WebAndMcpOutcome(
      observationText = if (obsParts.isEmpty()) null else obsParts.joinToString("\n\n"),
      webSourceUrl = capturedSnap?.url ?: primaryUrl,
      webSourceDomain = capturedSnap?.domain ?: primaryUrl?.let { WebSnapshotCapturer.extractDomain(it) },
      webSnapshotBase64 = capturedSnap?.jpegBase64,
    )
  }

  private fun attachWebSourceToResponse(
    resp: StructuredBuddyResponse,
    webOutcome: WebAndMcpOutcome,
  ): StructuredBuddyResponse {
    val srcUrl = webOutcome.webSourceUrl ?: return resp
    val baseCard =
      resp.explainCard
        ?: ExplainCardContent(
          cardType = "web_source",
          title = webOutcome.webSourceDomain ?: "Web Result",
          summary = resp.spokenSummary,
          statusBadge = "Web",
        )
    val keep3d = resolveSolid3DModelType(baseCard.model3dShape) != null
    val updatedType = if (keep3d || baseCard.cardType != "summary") baseCard.cardType else "web_source"
    return resp.copy(
      explainCard =
        baseCard.copy(
          cardType = updatedType,
          webSourceUrl = baseCard.webSourceUrl ?: srcUrl,
          webSourceDomain = baseCard.webSourceDomain ?: webOutcome.webSourceDomain,
          webSourceSnapshotBase64 = baseCard.webSourceSnapshotBase64 ?: webOutcome.webSnapshotBase64,
        )
    )
  }

  private suspend fun enrichResponseWithGeminiImage(
    resp: StructuredBuddyResponse,
    screenshotBytes: ByteArray?,
    retryPrompt: String,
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
              statusBadge = "Image",
            )
        RuntimeOverlayBus.triggerMood(RoamieMood.WINK_SUCCESS, 1800L)
        resp.copy(
          explainCard =
            baseCard.copy(
              cardType = "generated_image",
              generatedImageBase64 = b64,
              generatedImageMimeType = generated.mimeType,
              statusBadge = baseCard.statusBadge ?: "Image",
            )
        )
      },
      onFailure = { err ->
        val msg = err.message ?: "Gemini image generation failed."
        RuntimeOverlayBus.reportDynamicError(
          shortTitle = RuntimeOverlayBus.classifyShortErrorTitle(msg, "Image Failed"),
          details = msg,
          retryPrompt = retryPrompt,
          includeScreenOnRetry = screenshotBytes != null,
        )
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
      RuntimeOverlayBus.reportDynamicError(
        shortTitle = "Tap Failed",
        details =
          if (a11yHealth.isMalfunctioning) {
            "Accessibility needs a quick off/on reset in Android Settings."
          } else {
            "Enable Accessibility Hands in Abilities for screen taps & typing."
          },
      )
    }

    val runnableActions =
      resp.deviceActions.filter { act ->
        when (act.actionType.lowercase()) {
          "open_url", "open_app" -> prefs.openAppsUrlsEnabled
          "volume", "media", "set_timer" -> true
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
        onFallbackNotice = { notice ->
          RuntimeOverlayBus.reportDynamicError(
            shortTitle = RuntimeOverlayBus.classifyShortErrorTitle(notice, "Voice Error"),
            details = notice,
          )
        },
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
      if (outcome.executedCount > 0) {
        RuntimeOverlayBus.triggerMood(RoamieMood.WINK_SUCCESS, 1300L)
      }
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
    val speedPreset = latestPrefs.actionSpeedMode
    val glideWaitMs = (speedPreset.glideWaitMs / cursorSpeed.coerceIn(0.6f, 1.8f)).roundToInt().toLong().coerceIn(85L, 650L)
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
            RuntimeOverlayBus.reportDynamicError("Link Error", "Could not open link: $safeUrl")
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
            RuntimeOverlayBus.reportDynamicError(
              shortTitle = "App Missing",
              details = "App not found: ${act.value.ifBlank { act.targetLabel }}",
            )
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
            if (ok) {
              count++
            } else {
              RuntimeOverlayBus.reportDynamicError("Tap Failed", "Enable Accessibility Hands to tap.")
            }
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
            if (ok) {
              count++
            } else {
              RuntimeOverlayBus.reportDynamicError("Tap Failed", "Enable Accessibility Hands to long press.")
            }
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
            if (ok) {
              count++
            } else {
              RuntimeOverlayBus.reportDynamicError("Tap Failed", "Enable Accessibility Hands to scroll.")
            }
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
            if (ok) {
              count++
            } else {
              RuntimeOverlayBus.reportDynamicError("Type Failed", "Focus an editable input field first.")
            }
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
        "volume" -> {
          val am = getSystemService(Context.AUDIO_SERVICE) as AudioManager
          when (act.value.lowercase()) {
            "up" -> am.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_RAISE, AudioManager.FLAG_SHOW_UI)
            "down" -> am.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_LOWER, AudioManager.FLAG_SHOW_UI)
            "mute" -> am.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_MUTE, AudioManager.FLAG_SHOW_UI)
          }
          count++
        }
        "media" -> {
          val am = getSystemService(Context.AUDIO_SERVICE) as AudioManager
          val keyCode =
            when (act.value.lowercase()) {
              "next" -> KeyEvent.KEYCODE_MEDIA_NEXT
              "previous" -> KeyEvent.KEYCODE_MEDIA_PREVIOUS
              else -> KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE
            }
          am.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, keyCode))
          am.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_UP, keyCode))
          count++
        }
        "set_timer" -> {
          val secs = act.value.toIntOrNull() ?: 60
          runCatching {
            startActivity(
              Intent(AlarmClock.ACTION_SET_TIMER).apply {
                putExtra(AlarmClock.EXTRA_LENGTH, secs)
                putExtra(AlarmClock.EXTRA_SKIP_UI, false)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
              }
            )
            count++
            launchedApp = true
          }
        }
      }
      delay(speedPreset.stepDelayMs)
    }
    return ActionExecutionOutcome(count, launchedApp)
  }

  override fun onDestroy() {
    super.onDestroy()
    runCatching { unregisterReceiver(a11yFocusReceiver) }
    runCatching { unregisterReceiver(screenStateReceiver) }
    holdJob?.cancel()
    singleTapJob?.cancel()
    snoozeJob?.cancel()
    snapJob?.cancel()
    flingJob?.cancel()
    dizzyDriftJob?.cancel()
    activeTaskJob?.cancel()
    geminiLiveClient.disconnect()
    shakeDetector.stop()
    app.voiceController.stopWakeWordDetection()
    app.voiceController.stopListening()
    app.voiceController.stopSpeaking()
    screenCapturer.releaseProjection()
    showSnoozeZone(false)
    closePixelRadialMenu()
    updateGuidanceOverlayVisibility(false)
    updateCursorOverlayVisibility(false)
    updateDynamicErrorOverlayVisibility(false)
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
    const val ACTION_ASK_IMAGE_FILE = "com.example.action.ASK_IMAGE_FILE"

    const val EXTRA_RESULT_CODE = "extra_result_code"
    const val EXTRA_RESULT_DATA = "extra_result_data"
    const val EXTRA_FOLLOWUP_PROMPT = "extra_followup_prompt"
    const val EXTRA_WITH_SCREEN = "extra_with_screen"
    const val EXTRA_TRIGGER_VOICE_AFTER_GRANT = "extra_trigger_voice_after_grant"
    const val EXTRA_IMAGE_FILE_PATH = "extra_image_file_path"
  }
}
