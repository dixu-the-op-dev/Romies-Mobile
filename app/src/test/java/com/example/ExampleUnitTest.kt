package com.example

import com.example.ai.AppUiCommonSense
import com.example.ai.FrameDiffHelper
import com.example.ai.GeminiApiClient
import com.example.ai.GeneratedImageResult
import com.example.ai.LlmApiClient
import com.example.ai.LocalFastPathRouter
import com.example.ai.McpAndWebEngine
import com.example.ai.McpCatalog
import com.example.ai.McpEcosystem
import com.example.ai.OfflineGemmaVariant
import com.example.ai.WebSnapshotCapturer
import com.example.data.FlingParticle
import com.example.data.RuntimeOverlayBus
import com.example.data.local.RoamiesPreferences
import com.example.data.model.ActionSpeedMode
import com.example.data.model.BuddySize
import com.example.data.model.CompanionCharacter
import com.example.data.model.CursorMode
import com.example.data.model.CursorVisualStyle
import com.example.data.model.uiTheme
import com.example.data.model.RouterEndpointEntry
import com.example.data.model.RouterPreset
import com.example.data.model.ExplainCardContent
import com.example.data.model.GeminiTtsVoice
import com.example.data.model.GyroscopicMode
import com.example.data.model.LlmProvider
import com.example.data.model.OverlayRuntimeState
import com.example.data.model.RoamieMood
import com.example.data.model.SpeechInputMode
import com.example.data.model.StructuredBuddyResponse
import com.example.data.model.ToolUseAnimation
import com.example.data.model.VoiceOutputMode
import com.example.service.AccessibilityHealth
import com.example.service.PixelMenuOption
import com.example.service.RoamiesAccessibilityService
import com.example.service.RoamiesOverlayService
import com.example.ui.components.Solid3DModelType
import com.example.ui.components.isSupported3dModel
import com.example.ui.components.resolveEffectiveRoamieMood
import com.example.ui.components.resolveSolid3DModelType
import com.example.ui.theme.IosMotionCatalog
import com.example.ui.theme.MotionCategory
import com.example.voice.WakeWordMatcher
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ExampleUnitTest {
  @Test
  fun companionModels_resolveDefaultsAndValues() {
    assertEquals(9, CompanionCharacter.entries.size)
    assertEquals(CompanionCharacter.ROAMIE_LED, CompanionCharacter.fromId("unknown"))
    assertEquals(CompanionCharacter.SKYDIVE, CompanionCharacter.fromId("skydive"))
    assertEquals(CursorVisualStyle.CLASSIC_ARROW, CompanionCharacter.ROAMIE_LED.uiTheme.cursorStyle)
    assertEquals(CursorVisualStyle.SKYDIVE_ROUNDED_TRIANGLE, CompanionCharacter.SKYDIVE.uiTheme.cursorStyle)
    assertEquals("Ask Skydive...", CompanionCharacter.SKYDIVE.uiTheme.askPlaceholder)
    assertEquals("Zephyr", CompanionCharacter.SKYDIVE.defaultGeminiVoiceId)
    assertEquals("Charon", CompanionCharacter.JARVIS.defaultGeminiVoiceId)
    assertEquals(GeminiTtsVoice.CHARON, GeminiTtsVoice.fromName(null))
    assertEquals(VoiceOutputMode.ANDROID_TTS, VoiceOutputMode.fromId(null))
    assertEquals(SpeechInputMode.ANDROID_FLOW, SpeechInputMode.fromId(null))
    assertEquals(SpeechInputMode.GROQ_WHISPER, SpeechInputMode.fromId("groq_whisper"))
    assertTrue(VoiceOutputMode.ANDROID_TTS.costLabel.contains("Free"))
    assertEquals(CompanionCharacter.RITA_X, CompanionCharacter.fromId("rita_x"))
    assertEquals(48, BuddySize.SMALL.dpValue)
    assertEquals(68, BuddySize.DEFAULT.dpValue)
    assertEquals(84, BuddySize.LARGE.dpValue)
    assertEquals(LlmProvider.GROQ, LlmProvider.fromId(null))
    assertEquals("openai/gpt-oss-20b", LlmProvider.GROQ.defaultModel)
    assertEquals(7, LlmProvider.entries.size)
    assertEquals("gemma-4-E2B-it", LlmProvider.GEMMA_ON_DEVICE.defaultModel)
    assertEquals(3, OfflineGemmaVariant.entries.size)
    assertEquals(OfflineGemmaVariant.GEMMA_4_E2B, OfflineGemmaVariant.fromId("gemma-4-E2B-it"))
    assertEquals("gemma-4-E4B-it.litertlm", OfflineGemmaVariant.GEMMA_4_E4B.fileName)
    assertEquals(4, ToolUseAnimation.entries.size)
    assertEquals(5, CursorMode.entries.size)
    assertEquals(1.0f, RoamiesPreferences().cursorSpeed, 0.001f)
    assertEquals(4, GyroscopicMode.entries.size)
    assertEquals(GyroscopicMode.BALANCED, GyroscopicMode.fromId(null))
    assertEquals(GyroscopicMode.BALANCED, RoamiesPreferences().gyroscopicMode)
    assertTrue(RoamiesPreferences().wakeWordEnabled)
    assertFalse(RoamiesPreferences().buddyTouchThrough)
    assertFalse(RoamiesPreferences().onboardingCompleted)
  }

  @Test
  fun appUiCommonSense_providesPlaybooksForYouTubeOrientationAndChatGptWorkflows() {
    val ytLandscape =
      "Screen Orientation: LANDSCAPE (2400x1080)\nActive App Package: com.google.android.youtube\n- \"Player\" (clickable) @ [500, 500]"
    assertEquals("com.google.android.youtube", AppUiCommonSense.extractActivePackage(ytLandscape))
    val ytContext =
      AppUiCommonSense.buildCommonSenseContext(
        accessibilitySummary = ytLandscape,
        userGoal = "full screen a paused half screen video and then play it",
        screenWidth = 2400,
        screenHeight = 1080,
      )
    assertTrue(ytContext.contains("LANDSCAPE / HORIZONTAL"))
    assertTrue(ytContext.contains("YouTube UI Rules"))
    assertTrue(ytContext.contains("ANTI-DESCRIPTION SAFEGUARD"))
    assertTrue(ytContext.contains("NEVER batch Fullscreen + Play in the same step"))

    val chatGptContext =
      AppUiCommonSense.buildCommonSenseContext(
        accessibilitySummary = "Active App Package: com.openai.chatgpt\n- \"Message\" (editable) @ [420, 920]",
        userGoal = "open chatgpt and ask him to create a image for top 10 new video ideas",
        screenWidth = 1080,
        screenHeight = 2400,
      )
    assertTrue(chatGptContext.contains("AI Chat App UI Rules"))
    assertTrue(chatGptContext.contains("continueObserving"))
    assertTrue(chatGptContext.contains("Universal Common-Sense Rules"))
  }

  @Test
  fun wakeWordMatcher_recognizesAllCompanionsAndAiModels() {
    val romie = WakeWordMatcher.match("Hey Romie")
    assertNotNull(romie)
    assertEquals(CompanionCharacter.ROAMIE_LED, romie?.characterMatch)

    val romy = WakeWordMatcher.match("hey romy open youtube")
    assertNotNull(romy)
    assertEquals(CompanionCharacter.ROAMIE_LED, romy?.characterMatch)
    assertEquals("open youtube", romy?.trailingCommand)

    val skydive = WakeWordMatcher.match("Hey Skydive")
    assertNotNull(skydive)
    assertEquals(CompanionCharacter.SKYDIVE, skydive?.characterMatch)
    assertEquals(CompanionCharacter.SKYDIVE, WakeWordMatcher.match("hey chatgpt skydive open maps")?.characterMatch)

    val jarvis = WakeWordMatcher.match("Hey Jarvis, what is on my screen")
    assertNotNull(jarvis)
    assertEquals(CompanionCharacter.JARVIS, jarvis?.characterMatch)
    assertEquals("what is on my screen", jarvis?.trailingCommand)

    val glay = WakeWordMatcher.match("Hey Glay")
    assertNotNull(glay)
    assertEquals(CompanionCharacter.GLAYOS, glay?.characterMatch)

    val ultren = WakeWordMatcher.match("Hey Ultren")
    assertNotNull(ultren)
    assertEquals(CompanionCharacter.ULTREN, ultren?.characterMatch)

    val ultron = WakeWordMatcher.match("Hey Ultron play music")
    assertNotNull(ultron)
    assertEquals(CompanionCharacter.ULTREN, ultron?.characterMatch)
    assertEquals("play music", ultron?.trailingCommand)

    assertEquals(CompanionCharacter.SARAH, WakeWordMatcher.match("Ok Sarah")?.characterMatch)
    assertEquals(CompanionCharacter.ADRIAN, WakeWordMatcher.match("Hi Adrian")?.characterMatch)
    assertEquals(CompanionCharacter.RITA_X, WakeWordMatcher.match("Hey Rita")?.characterMatch)
    assertEquals(CompanionCharacter.ANIME_GIRL, WakeWordMatcher.match("Hey Anime Girl")?.characterMatch)

    assertEquals(LlmProvider.GEMINI, WakeWordMatcher.match("Hey Gemini")?.providerMatch)
    assertEquals(LlmProvider.GROQ, WakeWordMatcher.match("Hey Groq")?.providerMatch)
    assertEquals(LlmProvider.GROK_XAI, WakeWordMatcher.match("Hey Grok")?.providerMatch)
    assertEquals(LlmProvider.ANTHROPIC, WakeWordMatcher.match("Hey Claude")?.providerMatch)
    assertEquals(LlmProvider.OPENAI, WakeWordMatcher.match("Hey ChatGPT")?.providerMatch)
    assertEquals(LlmProvider.CUSTOM, WakeWordMatcher.match("Hey Ollama")?.providerMatch)
    assertEquals(LlmProvider.GEMMA_ON_DEVICE, WakeWordMatcher.match("Hey Gemma")?.providerMatch)
    assertEquals(LlmProvider.GEMMA_ON_DEVICE, WakeWordMatcher.match("Hey Gemma 4 explain this")?.providerMatch)

    // Ensure everyday speech without wake trigger does not false-wake
    assertNull(WakeWordMatcher.match("hello world what is the weather today"))
    assertNull(WakeWordMatcher.match("play some ultra bass music"))
  }

  @Test
  fun mcpCatalog_coversChatGptGeminiClaudeAndHolmesEcosystems() = kotlinx.coroutines.test.runTest {
    assertTrue(McpCatalog.presets.size >= 25)
    assertTrue(McpCatalog.filterByEcosystem(McpEcosystem.BUILTIN).size >= 6)
    assertTrue(McpCatalog.filterByEcosystem(McpEcosystem.CHATGPT).any { it.id == "github" })
    assertTrue(McpCatalog.filterByEcosystem(McpEcosystem.GEMINI).any { it.id == "builtin_google_apps" })
    assertTrue(McpCatalog.filterByEcosystem(McpEcosystem.CLAUDE).any { it.id == "context7" })
    assertTrue(McpCatalog.filterByEcosystem(McpEcosystem.HOLMES).any { it.id == "holmes_kubernetes" })
    assertTrue(McpCatalog.filterByEcosystem(McpEcosystem.HOLMES).any { it.id == "holmes_datadog" })

    val engine = McpAndWebEngine()
    val tools = engine.discoverMcpTools("roamies://builtin/holmes_diagnostics", "").getOrThrow()
    assertTrue(tools.any { it.name == "probe_http_endpoint" })
  }

  @Test
  fun apiClientsAndImageModels_initializeCleanly() {
    assertNotNull(LlmApiClient())
    assertNotNull(GeminiApiClient())
    assertNotNull(McpAndWebEngine())

    val card =
      ExplainCardContent(
        cardType = "generated_image",
        title = "Cyberpunk City",
        summary = "Generated by Gemini",
        generatedImageBase64 = "AAEC",
        generatedImageMimeType = "image/png",
      )
    val resp =
      StructuredBuddyResponse(
        mode = "explain",
        spokenSummary = "Here is your image.",
        explainCard = card,
        imagePrompt = "Neon cyberpunk skyline",
        continueObserving = true,
      )
    val defaultResp = StructuredBuddyResponse(mode = "answer", spokenSummary = "Done")
    val img = GeneratedImageResult(byteArrayOf(1, 2, 3), "image/png", "Neon skyline")
    assertEquals("Neon cyberpunk skyline", resp.imagePrompt)
    assertTrue(resp.continueObserving)
    assertFalse(defaultResp.continueObserving)
    assertEquals("AAEC", resp.explainCard?.generatedImageBase64)
    assertEquals(3, img.imageBytes.size)

    RuntimeOverlayBus.triggerWakeBurst()
    RuntimeOverlayBus.triggerTapHop()
    assertTrue(RuntimeOverlayBus.wakeBurstTimestamp.value > 0L)
    assertTrue(RuntimeOverlayBus.tapHopTimestamp.value > 0L)

    RuntimeOverlayBus.setCursorState(
      mode = CursorMode.POINTER,
      targetX = 420,
      targetY = 760,
      label = "Tapping Play",
      pulseTap = true,
    )
    assertTrue(RuntimeOverlayBus.cursorState.value.visible)
    assertEquals(CursorMode.POINTER, RuntimeOverlayBus.cursorState.value.mode)
    assertEquals("Tapping Play", RuntimeOverlayBus.cursorState.value.label)

    RuntimeOverlayBus.triggerDizzy(durationMs = 500L)
    assertTrue(RuntimeOverlayBus.dizzyUntilMillis.value > System.currentTimeMillis())

    RuntimeOverlayBus.emitFlingParticles(
      listOf(
        FlingParticle(
          id = 1L,
          xPx = 200f,
          yPx = 300f,
          vxPx = 120f,
          vyPx = -80f,
          radiusDp = 4f,
          createdAtMs = System.currentTimeMillis(),
        )
      )
    )
    assertTrue(RuntimeOverlayBus.flingParticles.value.isNotEmpty())
    RuntimeOverlayBus.clearFlingParticles()
    RuntimeOverlayBus.clearCursor()
    assertFalse(RuntimeOverlayBus.cursorState.value.visible)
    assertTrue(RuntimeOverlayBus.flingParticles.value.isEmpty())

    RuntimeOverlayBus.setGyroTelemetry(1.8f, -2.5f, 3.0f)
    assertEquals(1.0f, RuntimeOverlayBus.gyroLevel.value, 0.001f)
    assertEquals(-1.0f, RuntimeOverlayBus.gyroTiltX.value, 0.001f)
    assertEquals(1.0f, RuntimeOverlayBus.gyroTiltY.value, 0.001f)
    RuntimeOverlayBus.setGyroTelemetry(0f, 0f, 0f)

    assertFalse(AccessibilityHealth(enabledInSettings = false, connected = false).isMalfunctioning)
    assertFalse(AccessibilityHealth(enabledInSettings = true, connected = true).isMalfunctioning)
    assertTrue(AccessibilityHealth(enabledInSettings = true, connected = false).isMalfunctioning)

    RuntimeOverlayBus.reportActivityFocus(180, 740, "Search")
    assertEquals(180, RuntimeOverlayBus.gazeTarget.value.xNorm)
    assertEquals(740, RuntimeOverlayBus.gazeTarget.value.yNorm)
    assertEquals("Search", RuntimeOverlayBus.gazeTarget.value.activityLabel)
    assertTrue(RuntimeOverlayBus.gazeTarget.value.updatedAtMs > 0L)

    RuntimeOverlayBus.updateBuddyPosition(
      winX = 800,
      winY = 900,
      buddySizePx = 200,
      screenWidth = 1000,
      screenHeight = 2000,
    )
    assertEquals(900, RuntimeOverlayBus.buddyPosition.value.xNorm)
    assertEquals(500, RuntimeOverlayBus.buddyPosition.value.yNorm)

    val fullscreenScore =
      RoamiesAccessibilityService.scoreNodeMatch(
        query = "fullscreen",
        nodeText = "Enter fullscreen",
        nodeViewId = "fullscreen_button",
        isClickable = true,
        widthRatio = 0.08f,
        heightRatio = 0.05f,
      )
    val descriptionScore =
      RoamiesAccessibilityService.scoreNodeMatch(
        query = "Enter fullscreen",
        nodeText = "Expand description ...more",
        nodeViewId = "expand_description_button",
        isClickable = true,
        widthRatio = 0.40f,
        heightRatio = 0.06f,
      )
    assertTrue(fullscreenScore > 100)
    assertTrue(descriptionScore < 0)
    assertTrue(RoamiesAccessibilityService.isPlayerControlQuery("Enter fullscreen"))
    assertFalse(
      RoamiesAccessibilityService.isSafePortraitPlayerControlFallback(
        query = "Enter fullscreen",
        normY = 355,
        screenWidth = 1080,
        screenHeight = 2400,
      )
    )
    assertTrue(
      RoamiesAccessibilityService.isSafePortraitPlayerControlFallback(
        query = "Enter fullscreen",
        normY = 315,
        screenWidth = 1080,
        screenHeight = 2400,
      )
    )
  }

  @Test
  fun roamieMood_dynamicErrorBar_solid3d_and_visionTargetingRulesWork() {
    // 1. All 12 expressive moods and state resolution
    assertEquals(12, RoamieMood.entries.size)
    assertEquals(
      RoamieMood.DIZZY_FLING,
      resolveEffectiveRoamieMood(
        explicitMood = null,
        runtimeState = OverlayRuntimeState.ACTIVE,
        toolAnimation = ToolUseAnimation.NONE,
        isSnoozeTargeted = false,
        isDizzy = true,
        audioAmplitude = 0.5f,
        isGazeTrackingActive = true,
      ),
    )
    assertEquals(
      RoamieMood.SLEEPY_SNOOZE,
      resolveEffectiveRoamieMood(
        explicitMood = null,
        runtimeState = OverlayRuntimeState.SNOOZED,
        toolAnimation = ToolUseAnimation.NONE,
        isSnoozeTargeted = false,
        isDizzy = false,
        audioAmplitude = 0f,
        isGazeTrackingActive = false,
      ),
    )
    assertEquals(
      RoamieMood.WINK_SUCCESS,
      resolveEffectiveRoamieMood(
        explicitMood = RoamieMood.WINK_SUCCESS,
        runtimeState = OverlayRuntimeState.THINKING,
        toolAnimation = ToolUseAnimation.SCREEN_VISION,
        isSnoozeTargeted = false,
        isDizzy = false,
        audioAmplitude = 0f,
        isGazeTrackingActive = false,
      ),
    )

    // 2. Top Dynamic Error Bar strict 2-word classification + OOPS_ERROR trigger
    assertEquals("Image Failed", RuntimeOverlayBus.classifyShortErrorTitle("Gemini image generation returned text instead of image bytes"))
    assertEquals("Key Invalid", RuntimeOverlayBus.classifyShortErrorTitle("HTTP 403 Invalid API key"))
    assertEquals("Quota Hit", RuntimeOverlayBus.classifyShortErrorTitle("HTTP 429 Quota exceeded"))
    assertEquals("Net Offline", RuntimeOverlayBus.classifyShortErrorTitle("Unable to resolve host generativelanguage.googleapis.com"))
    assertEquals("No Screen", RuntimeOverlayBus.classifyShortErrorTitle("MediaProjection screen permission denied"))
    assertEquals("Tap Failed", RuntimeOverlayBus.classifyShortErrorTitle("Accessibility tap blocked"))

    RuntimeOverlayBus.reportDynamicError(
      shortTitle = "API Error Too Long Extra Words",
      details = "HTTP 500 Internal Server Error",
      retryPrompt = "Open YouTube",
      includeScreenOnRetry = true,
    )
    val err = RuntimeOverlayBus.dynamicError.value
    assertNotNull(err)
    assertEquals("API Error", err?.shortTitle)
    assertEquals("Open YouTube", err?.retryPrompt)
    assertTrue(err?.includeScreenOnRetry == true)
    assertEquals(RoamieMood.OOPS_ERROR, RuntimeOverlayBus.moodOverride.value?.mood)
    RuntimeOverlayBus.clearDynamicError()
    RuntimeOverlayBus.clearMoodOverride()
    assertNull(RuntimeOverlayBus.dynamicError.value)

    // 3. Solid 3D Engine model resolution (never allows null/empty/unknown)
    assertEquals(8, Solid3DModelType.entries.size)
    assertEquals(Solid3DModelType.SPHERE_GLOBE, resolveSolid3DModelType("sphere_globe"))
    assertEquals(Solid3DModelType.SPHERE_GLOBE, resolveSolid3DModelType("black_hole"))
    assertEquals(Solid3DModelType.CUBE_BOX, resolveSolid3DModelType("cube_box"))
    assertEquals(Solid3DModelType.PYRAMID_PRISM, resolveSolid3DModelType("pyramid_prism"))
    assertEquals(Solid3DModelType.ATOM_ORBITAL, resolveSolid3DModelType("atom_orbital"))
    assertEquals(Solid3DModelType.DNA_HELIX, resolveSolid3DModelType("dna_helix"))
    assertEquals(Solid3DModelType.SOLAR_SYSTEM, resolveSolid3DModelType("solar_system"))
    assertEquals(Solid3DModelType.ROCKET_CONE, resolveSolid3DModelType("rocket_cone"))
    assertEquals(Solid3DModelType.BAR_3D, resolveSolid3DModelType("bar_3d"))
    assertNull(resolveSolid3DModelType(null))
    assertNull(resolveSolid3DModelType(""))
    assertNull(resolveSolid3DModelType("null"))
    assertNull(resolveSolid3DModelType("none"))
    assertNull(resolveSolid3DModelType("undefined"))
    assertFalse(isSupported3dModel("null"))
    assertTrue(isSupported3dModel("atom_orbital"))

    // 4. WebSnapshotCapturer URL & domain extraction
    val sampleSearch = "Top Result: Mars Facts\nURL: https://science.nasa.gov/mars/overview\nAnother: https://example.com"
    assertEquals("https://science.nasa.gov/mars/overview", WebSnapshotCapturer.extractFirstWebUrl(sampleSearch))
    assertEquals("science.nasa.gov", WebSnapshotCapturer.extractDomain("https://www.science.nasa.gov/mars/"))

    // 5. Accessibility normalized bounds formatting & cutout inset mapping
    val nodeLine =
      RoamiesAccessibilityService.formatNodeLine(
        label = "Long Video Title - Channel Name",
        className = "ViewGroup",
        clickable = true,
        editable = false,
        focused = false,
        scrollable = false,
        leftPx = 0,
        topPx = 1200,
        rightPx = 1080,
        bottomPx = 1800,
        screenW = 1080,
        screenH = 2400,
      )
    assertTrue(nodeLine.contains("bounds=[0,500,1000,750]"))
    assertTrue(nodeLine.contains("@ [500, 625]"))
    val mapped =
      RoamiesAccessibilityService.mapNormalizedToScreenPx(
        normX = 2,
        normY = 500,
        screenWidth = 1080,
        screenHeight = 2400,
        leftInsetPx = 80,
        rightInsetPx = 40,
      )
    assertEquals(81f, mapped.first, 0.01f)
    assertEquals(1200f, mapped.second, 0.01f)

    // 6. YouTube Shorts vs Long Video prompt disambiguation rules
    val ytPortrait =
      "Screen Orientation: PORTRAIT (1080x2400)\nActive App Package: com.google.android.youtube\n- \"Shorts\" (TextView) bounds=[20,300,200,360] @ [110, 330]"
    val disambigContext =
      AppUiCommonSense.buildCommonSenseContext(
        accessibilitySummary = ytPortrait,
        userGoal = "long video chala do",
        screenWidth = 1080,
        screenHeight = 2400,
      )
    assertTrue(disambigContext.contains("SHORTS vs LONG VIDEO DISAMBIGUATION"))
    assertTrue(disambigContext.contains("16:9"))

    // 7. 3s-hold Transparent Pixel Radial Menu & Video Vision Action Constants
    assertEquals(4, PixelMenuOption.entries.size)
    assertEquals(
      listOf("Chat", "Mic", "Video", "Screen Share"),
      PixelMenuOption.entries.map { it.label },
    )
    assertEquals(4, PixelMenuOption.entries.map { it.testTag }.distinct().size)
    assertEquals(
      4,
      PixelMenuOption.entries.map { Pair(it.dxSign, it.dySign) }.distinct().size,
    )
    assertEquals("com.example.action.ASK_IMAGE_FILE", RoamiesOverlayService.ACTION_ASK_IMAGE_FILE)
    assertEquals("extra_image_file_path", RoamiesOverlayService.EXTRA_IMAGE_FILE_PATH)
  }

  @Test
  fun skydiveCreditSaver_localRouter_frameDiff_and_freeRouterPoolWork() {
    // 1. Layer 1 Local Fast Path Router (0-credit unambiguous intents)
    assertEquals("YouTube", LocalFastPathRouter.match("open yt")?.deviceActions?.first()?.value)
    assertEquals("back", LocalFastPathRouter.match("go back")?.deviceActions?.first()?.actionType)
    assertEquals("home", LocalFastPathRouter.match("home screen")?.deviceActions?.first()?.actionType)
    assertEquals("down", LocalFastPathRouter.match("scroll down")?.deviceActions?.first()?.value)
    assertEquals("up", LocalFastPathRouter.match("volume up")?.deviceActions?.first()?.value)
    assertEquals("play_pause", LocalFastPathRouter.match("pause music")?.deviceActions?.first()?.value)
    assertEquals("take_screenshot", LocalFastPathRouter.match("take a screenshot")?.deviceActions?.first()?.actionType)
    assertEquals("300", LocalFastPathRouter.match("set timer for 5 minutes")?.deviceActions?.first()?.value)
    assertEquals("Stopped.", LocalFastPathRouter.match("ruko")?.spokenSummary)
    // Compound multi-step prompts MUST bypass local fast path for cloud planner
    assertNull(LocalFastPathRouter.match("open chatgpt and create an image for minecraft"))
    assertNull(LocalFastPathRouter.match("open YouTube then play a long video"))
    assertTrue(LocalFastPathRouter.requiresVisionPixels("explain this chart on my screen"))
    assertTrue(LocalFastPathRouter.requiresVisionPixels("long video chala do"))
    assertFalse(LocalFastPathRouter.requiresVisionPixels("set timer 2 minutes"))

    // 2. Layer 2 FrameDiffHelper signature comparisons
    val frameA = IntArray(256) { 100 }
    val frameSame = IntArray(256) { 101 }
    val frameChanged = IntArray(256) { 180 }
    assertFalse(FrameDiffHelper.hasMeaningfulChange(frameA, frameSame, threshold = 0.025f))
    assertTrue(FrameDiffHelper.hasMeaningfulChange(frameA, frameChanged, threshold = 0.025f))
    assertEquals(1f, FrameDiffHelper.diffRatio(null, frameA), 0.001f)

    // 3. Layer 3 Tiered Model Routing & Grok Credit Saver
    assertEquals(
      "grok-4.3",
      LlmApiClient.resolveTieredModel(
        provider = LlmProvider.GROK_XAI,
        configuredModel = "grok-2-vision-1212",
        hasImage = false,
        creditSaverEnabled = true,
        grokCreditSaverEnabled = true,
      ),
    )
    assertEquals(
      "grok-2-vision-1212",
      LlmApiClient.resolveTieredModel(
        provider = LlmProvider.GROK_XAI,
        configuredModel = "grok-3-mini",
        hasImage = true,
        creditSaverEnabled = true,
        grokCreditSaverEnabled = true,
      ),
    )
    assertEquals(
      "gemini-2.5-flash-lite",
      LlmApiClient.resolveTieredModel(
        provider = LlmProvider.GEMINI,
        configuredModel = "gemini-2.5-flash",
        hasImage = false,
        creditSaverEnabled = true,
        grokCreditSaverEnabled = false,
      ),
    )
    assertEquals(
      "openai/gpt-oss-20b",
      LlmApiClient.resolveTieredModel(
        provider = LlmProvider.GROQ,
        configuredModel = "meta-llama/llama-4-scout-17b-16e-instruct",
        hasImage = false,
        creditSaverEnabled = true,
        grokCreditSaverEnabled = false,
      ),
    )
    assertEquals(
      "openai/gpt-oss-120b",
      LlmApiClient.resolveTieredModel(
        provider = LlmProvider.GROQ,
        configuredModel = "llama-3.1-8b-instant",
        hasImage = true,
        creditSaverEnabled = true,
        grokCreditSaverEnabled = false,
      ),
    )
    assertNotNull(LlmApiClient.detectKeyProviderMismatch(LlmProvider.GROK_XAI, "gsk_test123"))
    assertNotNull(LlmApiClient.detectKeyProviderMismatch(LlmProvider.GROQ, "xai-test123"))
    assertNull(LlmApiClient.detectKeyProviderMismatch(LlmProvider.GROQ, "gsk_test123"))

    // 4. Unlimited Router Pool cooldown & multi-key round-robin rotation
    val now = 1_000_000L
    val router =
      RouterEndpointEntry(
        id = "r1",
        name = "OpenRouter Free",
        baseUrl = RouterPreset.OPENROUTER_FREE.baseUrl,
        apiKeys = listOf("key_a", "key_b", "key_c"),
        defaultModel = "openrouter/free",
        cooldownUntilMs = now + 30_000L,
      )
    assertFalse(router.isAvailable(now))
    assertTrue(router.isAvailable(now + 31_000L))
    assertEquals("key_a", router.nextActiveKey(0))
    assertEquals("key_b", router.nextActiveKey(1))
    assertEquals("key_c", router.nextActiveKey(2))
    assertEquals("key_a", router.nextActiveKey(3))

    // 5. Streaming partial spokenSummary extraction
    val partialJson = """{"mode":"answer","spokenSummary":"Opening YouTube right now"""
    assertEquals("Opening YouTube right now", LlmApiClient.extractPartialSpokenPreview(partialJson))

    // 6. ActionSpeedMode presets & SPEED_DASH mood
    assertEquals(3, ActionSpeedMode.entries.size)
    assertEquals(ActionSpeedMode.BALANCED, ActionSpeedMode.fromId("unknown"))
    assertTrue(ActionSpeedMode.FAST.stepDelayMs < ActionSpeedMode.BALANCED.stepDelayMs)
    assertTrue(ActionSpeedMode.BALANCED.stepDelayMs < ActionSpeedMode.DELIBERATE.stepDelayMs)
    assertTrue(RoamieMood.entries.contains(RoamieMood.SPEED_DASH))
    assertEquals(9, RouterPreset.entries.size)
  }

  @Test
  fun iosMotionCatalog_hasOver100DistinctPresets_andPhoneticWakeWordVariantsWork() {
    assertTrue("Expected >= 100 motion presets, got ${IosMotionCatalog.count}", IosMotionCatalog.count >= 100)
    assertEquals(IosMotionCatalog.count, IosMotionCatalog.all.map { it.id }.distinct().size)
    assertEquals(MotionCategory.entries.size, IosMotionCatalog.all.map { it.category }.distinct().size)

    // New phonetic STT misfires that Android speech recognizers commonly emit
    assertEquals(CompanionCharacter.ROAMIE_LED, WakeWordMatcher.match("a roamie")?.characterMatch)
    assertEquals(CompanionCharacter.ROAMIE_LED, WakeWordMatcher.match("ay rommy open camera")?.characterMatch)
    assertEquals("open camera", WakeWordMatcher.match("ay rommy open camera")?.trailingCommand)
    assertEquals(CompanionCharacter.ROAMIE_LED, WakeWordMatcher.match("hey rami")?.characterMatch)
    assertEquals(CompanionCharacter.ROAMIE_LED, WakeWordMatcher.match("hey roomy")?.characterMatch)
    assertEquals(CompanionCharacter.SKYDIVE, WakeWordMatcher.match("hey skydrive")?.characterMatch)
    assertEquals(CompanionCharacter.SKYDIVE, WakeWordMatcher.match("ok sky open notes")?.characterMatch)
    assertEquals(CompanionCharacter.JARVIS, WakeWordMatcher.match("hay jerviz")?.characterMatch)
  }

  @Test
  fun roamiesParityModules_workCorrectly() {
    // 1. FocusModeManager
    val parsed = com.example.focus.FocusModeManager.parseDistractions("https://www.youtube.com/watch?v=1, Reddit, reddit")
    assertEquals(listOf("youtube.com", "Reddit"), parsed)
    val hit =
      com.example.focus.FocusModeManager.matchDistraction(
        packageName = "com.google.android.youtube",
        appLabelOrTitle = "YouTube",
      )
    assertNotNull(hit)
    assertNull(
      com.example.focus.FocusModeManager.matchDistraction(
        packageName = "com.aistudio.roamies.kxmpzq",
        appLabelOrTitle = "Roamies Mobile",
      )
    )
    val startMs = 1_700_000_000_000L
    val block = com.example.focus.FocusModeManager.startBlock(minutes = 25, task = "Ship APK", nowMs = startMs)
    val (afterOne, resOne) = com.example.focus.FocusModeManager.check(block, "com.google.android.youtube", "YouTube", nowMs = startMs + 20_000L)
    assertEquals(com.example.focus.FocusCheckResult.None, resOne)
    val (afterTwo, resTwo) = com.example.focus.FocusModeManager.check(afterOne!!, "com.google.android.youtube", "YouTube", nowMs = startMs + 40_000L)
    assertTrue(resTwo is com.example.focus.FocusCheckResult.Nudge)
    assertNotNull(afterTwo)
    com.example.focus.FocusModeManager.stopBlock()

    // 2. MorningBriefingHelper (4 AM rollover)
    val dayStr = com.example.ai.MorningBriefingHelper.briefDay(1_700_000_000_000L)
    assertTrue(dayStr.matches(Regex("\\d{4}-\\d{2}-\\d{2}")))
    val note = com.example.ai.MorningBriefingHelper.buildBriefNote(enabled = true, lastDay = "", byVoice = true, reminders = emptyList())
    assertNotNull(note)
    assertNull(com.example.ai.MorningBriefingHelper.buildBriefNote(enabled = true, lastDay = com.example.ai.MorningBriefingHelper.briefDay(), byVoice = true, reminders = emptyList()))

    // 3. LookSwitchGuard
    com.example.ai.LookSwitchGuard.reset()
    com.example.ai.LookSwitchGuard.recordSpeaker(CompanionCharacter.JARVIS)
    assertEquals("", com.example.ai.LookSwitchGuard.buildTransitionLine(CompanionCharacter.JARVIS))
    val switchNote = com.example.ai.LookSwitchGuard.buildTransitionLine(CompanionCharacter.SKYDIVE)
    assertTrue(switchNote.contains("ChatGPT Skydive"))
    assertTrue(switchNote.contains("JARVIS"))
    com.example.ai.LookSwitchGuard.reset()

    // 4. SafetyGuard (HANDS_OFF)
    assertEquals(com.example.ai.SafetyLevel.BLOCK, com.example.ai.SafetyGuard.checkPackageHandsOff("com.x8bit.bitwarden").level)
    assertEquals(com.example.ai.SafetyLevel.BLOCK, com.example.ai.SafetyGuard.checkPackageHandsOff("com.google.android.apps.authenticator2").level)
    assertEquals(com.example.ai.SafetyLevel.BLOCK, com.example.ai.SafetyGuard.checkPackageHandsOff("com.paypal.android.p2pmobile").level)
    assertEquals(com.example.ai.SafetyLevel.SAFE, com.example.ai.SafetyGuard.checkPackageHandsOff("com.google.android.youtube").level)
    assertEquals(com.example.ai.SafetyLevel.BLOCK, com.example.ai.SafetyGuard.checkFilePathAccess("/home/user/.env").level)

    // 5. DiagnosticsReporter redaction
    val redacted = com.example.ai.DiagnosticsReporter.redact("key=gsk_1234567890abcdef1234 email=test@example.com Authorization: Bearer abcdefghijklmnopqrstuvwxyz")
    assertFalse(redacted.contains("gsk_1234567890abcdef1234"))
    assertFalse(redacted.contains("test@example.com"))
    assertTrue(redacted.contains("<key>"))
    assertTrue(redacted.contains("<email>"))
    assertTrue(redacted.contains("Bearer <token>"))

    // 6. WakeNameValidator
    assertEquals(com.example.voice.WakeNameResult.Valid("Nova"), com.example.voice.WakeNameValidator.cleanWakeName("Hey Nova"))
    assertEquals(com.example.voice.WakeNameResult.Valid(""), com.example.voice.WakeNameValidator.cleanWakeName("Roamies"))
    assertTrue(com.example.voice.WakeNameValidator.cleanWakeName("siri") is com.example.voice.WakeNameResult.Invalid)
    assertTrue(com.example.voice.WakeNameValidator.cleanWakeName("hey buddy two") is com.example.voice.WakeNameResult.Invalid)
    assertTrue(com.example.voice.WakeNameValidator.cleanWakeName("ab") is com.example.voice.WakeNameResult.Invalid)

    // 7. WhatsNewCatalog
    assertEquals("v0.1.64-mobile", com.example.data.model.WhatsNewCatalog.CURRENT_VERSION)
    assertTrue(com.example.data.model.WhatsNewCatalog.releases.first().items.size >= 5)
  }
}
