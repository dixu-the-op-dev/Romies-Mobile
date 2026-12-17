package com.example

import com.example.ai.AppUiCommonSense
import com.example.ai.GeminiApiClient
import com.example.ai.GeneratedImageResult
import com.example.ai.LlmApiClient
import com.example.ai.McpAndWebEngine
import com.example.ai.McpCatalog
import com.example.ai.McpEcosystem
import com.example.ai.OfflineGemmaVariant
import com.example.data.FlingParticle
import com.example.data.RuntimeOverlayBus
import com.example.data.local.RoamiesPreferences
import com.example.data.model.BuddySize
import com.example.data.model.CompanionCharacter
import com.example.data.model.CursorMode
import com.example.data.model.ExplainCardContent
import com.example.data.model.GeminiTtsVoice
import com.example.data.model.GyroscopicMode
import com.example.data.model.LlmProvider
import com.example.data.model.SpeechInputMode
import com.example.data.model.StructuredBuddyResponse
import com.example.data.model.ToolUseAnimation
import com.example.data.model.VoiceOutputMode
import com.example.service.AccessibilityHealth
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
    assertEquals(8, CompanionCharacter.entries.size)
    assertEquals(CompanionCharacter.ROAMIE_LED, CompanionCharacter.fromId("unknown"))
    assertEquals("Charon", CompanionCharacter.JARVIS.defaultGeminiVoiceId)
    assertEquals(GeminiTtsVoice.CHARON, GeminiTtsVoice.fromName(null))
    assertEquals(VoiceOutputMode.GEMINI_VOICE, VoiceOutputMode.fromId(null))
    assertEquals(SpeechInputMode.ANDROID_FLOW, SpeechInputMode.fromId(null))
    assertEquals(SpeechInputMode.GROQ_WHISPER, SpeechInputMode.fromId("groq_whisper"))
    assertTrue(VoiceOutputMode.ANDROID_TTS.costLabel.contains("Free"))
    assertEquals(CompanionCharacter.RITA_X, CompanionCharacter.fromId("rita_x"))
    assertEquals(48, BuddySize.SMALL.dpValue)
    assertEquals(68, BuddySize.DEFAULT.dpValue)
    assertEquals(84, BuddySize.LARGE.dpValue)
    assertEquals(LlmProvider.GROQ, LlmProvider.fromId(null))
    assertEquals("meta-llama/llama-4-scout-17b-16e-instruct", LlmProvider.GROQ.defaultModel)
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
  }
}
