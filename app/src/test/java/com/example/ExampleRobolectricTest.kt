package com.example

import android.content.Context
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.PreferencesRepository
import com.example.data.local.RoamiesDatabase
import com.example.data.local.SecureKeyStore
import com.example.data.repository.RoamiesRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class ExampleRobolectricTest {

  @get:Rule val composeTestRule = createAndroidComposeRule<MainActivity>()

  @Test
  fun appName_matchesRoamiesMobile() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    assertEquals("Roamies Mobile", context.getString(R.string.app_name))
  }

  @Test
  @Config(qualifiers = "w390dp-h844dp")
  fun phoneLayout_navigatesAllSixPanelSections() {
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("top_status_pill").assertIsDisplayed()
    composeTestRule.onNodeWithTag("panel_mobile_bottom_bar").assertIsDisplayed()
    composeTestRule.onNodeWithTag("summon_buddy_button").assertIsDisplayed()

    composeTestRule.onNodeWithTag("nav_abilities").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("abilities_subtab_connections").assertIsDisplayed()
    composeTestRule.onNodeWithTag("abilities_subtab_routines").assertIsDisplayed()
    composeTestRule.onNodeWithTag("abilities_subtab_skills").assertIsDisplayed()
    composeTestRule.onNodeWithTag("toggle_screen_vision").assertIsDisplayed()
    composeTestRule.onNodeWithTag("panel_abilities").performScrollToNode(hasTestTag("mcp_catalog_card"))
    composeTestRule.onNodeWithTag("mcp_filter_chatgpt").assertIsDisplayed()
    composeTestRule.onNodeWithTag("mcp_filter_gemini").assertIsDisplayed()
    composeTestRule.onNodeWithTag("mcp_filter_claude").assertIsDisplayed()
    composeTestRule.onNodeWithTag("mcp_filter_holmes").assertIsDisplayed()

    composeTestRule.onNodeWithTag("nav_model").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("provider_chip_groq").assertIsDisplayed()
    composeTestRule.onNodeWithTag("provider_chip_gemma_on_device").performScrollTo().performClick()
    composeTestRule.waitUntil(timeoutMillis = 5_000) {
      composeTestRule
        .onAllNodes(hasTestTag("offline_gemma_card"))
        .fetchSemanticsNodes()
        .isNotEmpty() ||
        composeTestRule
          .onNodeWithTag("provider_chip_gemma_on_device")
          .fetchSemanticsNode()
          .config
          .getOrNull(SemanticsProperties.Selected) == true
    }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("panel_model").performScrollToNode(hasTestTag("offline_gemma_card"))
    composeTestRule.onNodeWithTag("offline_gemma_card").assertIsDisplayed()
    composeTestRule.onNodeWithTag("download_offline_gemma-4-E2B-it").performScrollTo().assertIsDisplayed()

    composeTestRule.onNodeWithTag("nav_voice").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("voice_mode_gemini_voice").assertIsDisplayed()
    composeTestRule.onNodeWithTag("panel_voice").performScrollToNode(hasTestTag("speech_input_mode_card"))
    composeTestRule.onNodeWithTag("speech_mode_android_flow").assertIsDisplayed()
    composeTestRule.onNodeWithTag("speech_mode_groq_whisper").assertIsDisplayed()
    composeTestRule.onNodeWithTag("panel_voice").performScrollToNode(hasTestTag("wake_word_card"))
    composeTestRule.onNodeWithTag("wake_word_toggle").assertIsDisplayed()
    composeTestRule.onNodeWithTag("panel_voice").performScrollToNode(hasTestTag("gemini_speech_card"))
    composeTestRule.onNodeWithTag("test_gemini_image_button").performScrollTo().assertIsDisplayed()

    composeTestRule.onNodeWithTag("nav_behavior").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("character_card_roamie_led").assertIsDisplayed()
    composeTestRule.onNodeWithTag("character_card_jarvis").assertIsDisplayed()
    composeTestRule.onNodeWithTag("panel_behavior").performScrollToNode(hasTestTag("gyroscopic_mode_card"))
    composeTestRule.onNodeWithTag("gyro_mode_balanced").assertIsDisplayed()
    composeTestRule.onNodeWithTag("gyro_level_meter").assertIsDisplayed()
    composeTestRule.onNodeWithTag("panel_behavior").performScrollToNode(hasTestTag("buddy_size_card"))
    composeTestRule.onNodeWithTag("cursor_speed_slider").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("behavior_toggle_touch_through").performScrollTo().assertIsDisplayed()

    composeTestRule.onNodeWithTag("nav_general").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("theme_dark").assertIsDisplayed()
  }

  @Test
  @Config(qualifiers = "w840dp-h900dp")
  fun tabletFoldableLayout_rendersSixSectionNavigationRail() {
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("rail_activity").assertIsDisplayed()
    composeTestRule.onNodeWithTag("rail_model").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("provider_chip_groq").assertIsDisplayed()
    composeTestRule.onNodeWithTag("rail_behavior").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("character_card_roamie_led").assertIsDisplayed()
  }

  @Test
  fun roomRepository_exportsMemoriesSkillsAndMcpServersJson() = runTest {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val db = Room.inMemoryDatabaseBuilder(context, RoamiesDatabase::class.java).build()
    val keyStore = SecureKeyStore(context)
    keyStore.saveGeminiApiKey(" \"AQ.TestVertexExpressKey123\"\n ")
    assertEquals("AQ.TestVertexExpressKey123", keyStore.getGeminiApiKey())
    keyStore.saveGeminiApiKey(" \"AIzaTestSanitizedKey123\"\n ")
    assertEquals("AIzaTestSanitizedKey123", keyStore.getGeminiApiKey())
    val repo =
      RoamiesRepository(
        dao = db.roamiesDao(),
        preferencesRepository = PreferencesRepository(context),
        secureKeyStore = keyStore,
      )
    repo.addMemory("Prefer dark HUD theme", "preference")
    val saved = repo.memoriesFlow.first().first()
    repo.updateMemory(saved.copy(content = "Prefer mint-teal obsidian HUD"))
    repo.addSkill("Morning Briefing", "Open calendar and summarize schedule")
    repo.addMcpServer(
      name = "Local Docs",
      url = "https://mcp.example.com/sse",
      apiKey = "",
      discoveredToolsJson = """[{"name":"search_docs","description":"Search docs"}]""",
    )
    val json = repo.exportMemoryBackupJson()
    assertTrue(json.contains("Prefer mint-teal obsidian HUD"))
    assertTrue(json.contains("Morning Briefing"))
    assertTrue(json.contains("Local Docs"))
    val health = com.example.service.RoamiesA11yBridge.checkHealth(context)
    assertEquals(false, health.connected)
    val pingReply =
      com.example.service.RoamiesA11yBridgeProvider()
        .call(com.example.service.RoamiesA11yBridgeProvider.METHOD_PING, null, null)
    assertEquals(false, pingReply.getBoolean(com.example.service.RoamiesA11yBridgeProvider.KEY_CONNECTED))
    db.close()
  }

  @Test
  fun openRouterFreeCatalog_parsesFreeModelsAndExcludesPaid() {
    val sampleCatalog =
      """
      {
        "data": [
          {"id": "meta-llama/llama-4-scout:free", "pricing": {"prompt": "0", "completion": "0"}},
          {"id": "paid/model-x", "pricing": {"prompt": "0.001", "completion": "0.002"}},
          {"id": "google/gemma-3-27b-it:free", "pricing": {"prompt": "0.0", "completion": "0.0"}}
        ]
      }
      """.trimIndent()
    val parsedFree = com.example.ai.LlmApiClient.parseOpenRouterFreeModelsJson(sampleCatalog)
    assertTrue(parsedFree.contains("openrouter/free"))
    assertTrue(parsedFree.contains("meta-llama/llama-4-scout:free"))
    assertTrue(parsedFree.contains("google/gemma-3-27b-it:free"))
    assertEquals(false, parsedFree.contains("paid/model-x"))
  }
}
