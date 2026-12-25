package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.ActionSpeedMode
import com.example.data.model.BuddySize
import com.example.data.model.CompanionCharacter
import com.example.data.model.GeminiTtsVoice
import com.example.data.model.GyroscopicMode
import com.example.data.model.LlmProvider
import com.example.data.model.SpeechInputMode
import com.example.data.model.ThemeMode
import com.example.data.model.VoiceOutputMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.roamiesDataStore: DataStore<Preferences> by
  preferencesDataStore(name = "roamies_preferences")

data class RoamiesPreferences(
  val character: CompanionCharacter = CompanionCharacter.ROAMIE_LED,
  val buddySize: BuddySize = BuddySize.DEFAULT,
  val themeMode: ThemeMode = ThemeMode.DARK,
  val llmProvider: LlmProvider = LlmProvider.GROQ,
  val modelId: String = LlmProvider.GROQ.defaultModel,
  val customBaseUrl: String = LlmProvider.CUSTOM.defaultBaseUrl,
  val voiceOutputMode: VoiceOutputMode = VoiceOutputMode.ANDROID_TTS,
  val speechInputMode: SpeechInputMode = SpeechInputMode.ANDROID_FLOW,
  val geminiTtsVoice: GeminiTtsVoice = GeminiTtsVoice.CHARON,
  val overlayOpacity: Float = 0.96f,
  val ledGlowIntensity: Float = 0.72f,
  val cursorSpeed: Float = 1.0f,
  val gyroscopicMode: GyroscopicMode = GyroscopicMode.BALANCED,
  val actionSpeedMode: ActionSpeedMode = ActionSpeedMode.BALANCED,
  val creditSaverEnabled: Boolean = true,
  val grokCreditSaverEnabled: Boolean = true,
  val uiTreeFirstEnabled: Boolean = true,
  val frameDiffEnabled: Boolean = true,
  val maxAgentSteps: Int = 6,
  val geminiLiveModeEnabled: Boolean = false,
  val lowRamModeEnabled: Boolean = false,
  val topNotchPinned: Boolean = true,
  val wakeWordEnabled: Boolean = true,
  val screenVisionEnabled: Boolean = true,
  val remindersMemoryEnabled: Boolean = true,
  val openAppsUrlsEnabled: Boolean = true,
  val webSearchEnabled: Boolean = true,
  val accessibilityControlEnabled: Boolean = false,
  val learnSkillsEnabled: Boolean = true,
  val startOnBoot: Boolean = false,
  val buddyTouchThrough: Boolean = false,
  val onboardingCompleted: Boolean = false,
  val focusDistractions: String = "",
  val morningBriefingEnabled: Boolean = true,
  val lastBriefingDay: String = "",
  val customWakeName: String = "",
  val safetyGuardEnabled: Boolean = true,
)

class PreferencesRepository(private val context: Context) {
  private object Keys {
    val CHARACTER_ID = stringPreferencesKey("character_id")
    val BUDDY_SIZE_ID = stringPreferencesKey("buddy_size_id")
    val THEME_MODE_ID = stringPreferencesKey("theme_mode_id")
    val LLM_PROVIDER_ID = stringPreferencesKey("llm_provider_id")
    val MODEL_ID = stringPreferencesKey("model_id")
    val CUSTOM_BASE_URL = stringPreferencesKey("custom_base_url")
    val VOICE_MODE_ID = stringPreferencesKey("voice_mode_id")
    val SPEECH_INPUT_MODE_ID = stringPreferencesKey("speech_input_mode_id")
    val GEMINI_TTS_VOICE = stringPreferencesKey("gemini_tts_voice")
    val OVERLAY_OPACITY = floatPreferencesKey("overlay_opacity")
    val LED_GLOW_INTENSITY = floatPreferencesKey("led_glow_intensity")
    val CURSOR_SPEED = floatPreferencesKey("cursor_speed")
    val GYROSCOPIC_MODE_ID = stringPreferencesKey("gyroscopic_mode_id")
    val ACTION_SPEED_MODE_ID = stringPreferencesKey("action_speed_mode_id")
    val CREDIT_SAVER_ENABLED = booleanPreferencesKey("credit_saver_enabled")
    val GROK_CREDIT_SAVER_ENABLED = booleanPreferencesKey("grok_credit_saver_enabled")
    val UI_TREE_FIRST_ENABLED = booleanPreferencesKey("ui_tree_first_enabled")
    val FRAME_DIFF_ENABLED = booleanPreferencesKey("frame_diff_enabled")
    val MAX_AGENT_STEPS = intPreferencesKey("max_agent_steps")
    val GEMINI_LIVE_MODE_ENABLED = booleanPreferencesKey("gemini_live_mode_enabled")
    val LOW_RAM_MODE_ENABLED = booleanPreferencesKey("low_ram_mode_enabled")
    val TOP_NOTCH_PINNED = booleanPreferencesKey("top_notch_pinned")
    val WAKE_WORD_ENABLED = booleanPreferencesKey("wake_word_enabled")
    val ABILITY_SCREEN_VISION = booleanPreferencesKey("ability_screen_vision")
    val ABILITY_REMINDERS_MEMORY = booleanPreferencesKey("ability_reminders_memory")
    val ABILITY_OPEN_APPS_URLS = booleanPreferencesKey("ability_open_apps_urls")
    val ABILITY_WEB_SEARCH = booleanPreferencesKey("ability_web_search")
    val ABILITY_ACCESSIBILITY_CONTROL = booleanPreferencesKey("ability_accessibility_control")
    val LEARN_SKILLS_ENABLED = booleanPreferencesKey("learn_skills_enabled")
    val START_ON_BOOT = booleanPreferencesKey("start_on_boot")
    val BUDDY_TOUCH_THROUGH = booleanPreferencesKey("buddy_touch_through")
    val ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")
    val FOCUS_DISTRACTIONS = stringPreferencesKey("focus_distractions")
    val MORNING_BRIEFING_ENABLED = booleanPreferencesKey("morning_briefing_enabled")
    val LAST_BRIEFING_DAY = stringPreferencesKey("last_briefing_day")
    val CUSTOM_WAKE_NAME = stringPreferencesKey("custom_wake_name")
    val SAFETY_GUARD_ENABLED = booleanPreferencesKey("safety_guard_enabled")
  }

  val preferencesFlow: Flow<RoamiesPreferences> =
    context.roamiesDataStore.data.map { prefs ->
      val provider = LlmProvider.fromId(prefs[Keys.LLM_PROVIDER_ID])
      val rawSavedModel = prefs[Keys.MODEL_ID]?.takeIf { it.isNotBlank() } ?: provider.defaultModel
      val migratedModel =
        com.example.ai.LlmApiClient.migrateRetiredModelId(provider, rawSavedModel)
      RoamiesPreferences(
        character = CompanionCharacter.fromId(prefs[Keys.CHARACTER_ID]),
        buddySize = BuddySize.fromId(prefs[Keys.BUDDY_SIZE_ID]),
        themeMode = ThemeMode.fromId(prefs[Keys.THEME_MODE_ID]),
        llmProvider = provider,
        modelId = migratedModel,
        customBaseUrl =
          prefs[Keys.CUSTOM_BASE_URL]?.takeIf { it.isNotBlank() }
            ?: LlmProvider.CUSTOM.defaultBaseUrl,
        voiceOutputMode = VoiceOutputMode.fromId(prefs[Keys.VOICE_MODE_ID]),
        speechInputMode = SpeechInputMode.fromId(prefs[Keys.SPEECH_INPUT_MODE_ID]),
        geminiTtsVoice = GeminiTtsVoice.fromName(prefs[Keys.GEMINI_TTS_VOICE]),
        overlayOpacity = (prefs[Keys.OVERLAY_OPACITY] ?: 0.96f).coerceIn(0.4f, 1.0f),
        ledGlowIntensity = (prefs[Keys.LED_GLOW_INTENSITY] ?: 0.72f).coerceIn(0.15f, 1.0f),
        cursorSpeed = (prefs[Keys.CURSOR_SPEED] ?: 1.0f).coerceIn(0.5f, 2.0f),
        gyroscopicMode = GyroscopicMode.fromId(prefs[Keys.GYROSCOPIC_MODE_ID]),
        actionSpeedMode = ActionSpeedMode.fromId(prefs[Keys.ACTION_SPEED_MODE_ID]),
        creditSaverEnabled = prefs[Keys.CREDIT_SAVER_ENABLED] ?: true,
        grokCreditSaverEnabled = prefs[Keys.GROK_CREDIT_SAVER_ENABLED] ?: true,
        uiTreeFirstEnabled = prefs[Keys.UI_TREE_FIRST_ENABLED] ?: true,
        frameDiffEnabled = prefs[Keys.FRAME_DIFF_ENABLED] ?: true,
        maxAgentSteps = (prefs[Keys.MAX_AGENT_STEPS] ?: 6).coerceIn(2, 10),
        geminiLiveModeEnabled = prefs[Keys.GEMINI_LIVE_MODE_ENABLED] ?: false,
        lowRamModeEnabled = prefs[Keys.LOW_RAM_MODE_ENABLED] ?: false,
        topNotchPinned = prefs[Keys.TOP_NOTCH_PINNED] ?: true,
        wakeWordEnabled = prefs[Keys.WAKE_WORD_ENABLED] ?: true,
        screenVisionEnabled = prefs[Keys.ABILITY_SCREEN_VISION] ?: true,
        remindersMemoryEnabled = prefs[Keys.ABILITY_REMINDERS_MEMORY] ?: true,
        openAppsUrlsEnabled = prefs[Keys.ABILITY_OPEN_APPS_URLS] ?: true,
        webSearchEnabled = prefs[Keys.ABILITY_WEB_SEARCH] ?: true,
        accessibilityControlEnabled = prefs[Keys.ABILITY_ACCESSIBILITY_CONTROL] ?: false,
        learnSkillsEnabled = prefs[Keys.LEARN_SKILLS_ENABLED] ?: true,
        startOnBoot = prefs[Keys.START_ON_BOOT] ?: false,
        buddyTouchThrough = prefs[Keys.BUDDY_TOUCH_THROUGH] ?: false,
        onboardingCompleted = prefs[Keys.ONBOARDING_COMPLETED] ?: false,
        focusDistractions = prefs[Keys.FOCUS_DISTRACTIONS] ?: "",
        morningBriefingEnabled = prefs[Keys.MORNING_BRIEFING_ENABLED] ?: true,
        lastBriefingDay = prefs[Keys.LAST_BRIEFING_DAY] ?: "",
        customWakeName = prefs[Keys.CUSTOM_WAKE_NAME] ?: "",
        safetyGuardEnabled = prefs[Keys.SAFETY_GUARD_ENABLED] ?: true,
      )
    }

  suspend fun setCharacter(character: CompanionCharacter) {
    context.roamiesDataStore.edit {
      it[Keys.CHARACTER_ID] = character.id
      if (it[Keys.GEMINI_TTS_VOICE] == null || character == CompanionCharacter.JARVIS) {
        it[Keys.GEMINI_TTS_VOICE] = character.defaultGeminiVoiceId
      }
    }
  }

  suspend fun setBuddySize(size: BuddySize) {
    context.roamiesDataStore.edit { it[Keys.BUDDY_SIZE_ID] = size.id }
  }

  suspend fun setThemeMode(mode: ThemeMode) {
    context.roamiesDataStore.edit { it[Keys.THEME_MODE_ID] = mode.id }
  }

  suspend fun setLlmProvider(provider: LlmProvider) {
    context.roamiesDataStore.edit {
      it[Keys.LLM_PROVIDER_ID] = provider.id
      it[Keys.MODEL_ID] = provider.defaultModel
    }
  }

  suspend fun setModelId(modelId: String) {
    context.roamiesDataStore.edit { it[Keys.MODEL_ID] = modelId.trim() }
  }

  suspend fun setCustomBaseUrl(url: String) {
    context.roamiesDataStore.edit { it[Keys.CUSTOM_BASE_URL] = url.trim() }
  }

  suspend fun setVoiceOutputMode(mode: VoiceOutputMode) {
    context.roamiesDataStore.edit { it[Keys.VOICE_MODE_ID] = mode.id }
  }

  suspend fun setSpeechInputMode(mode: SpeechInputMode) {
    context.roamiesDataStore.edit { it[Keys.SPEECH_INPUT_MODE_ID] = mode.id }
  }

  suspend fun setGeminiTtsVoice(voice: GeminiTtsVoice) {
    context.roamiesDataStore.edit { it[Keys.GEMINI_TTS_VOICE] = voice.voiceName }
  }

  suspend fun setOverlayOpacity(opacity: Float) {
    context.roamiesDataStore.edit { it[Keys.OVERLAY_OPACITY] = opacity.coerceIn(0.4f, 1.0f) }
  }

  suspend fun setLedGlowIntensity(intensity: Float) {
    context.roamiesDataStore.edit { it[Keys.LED_GLOW_INTENSITY] = intensity.coerceIn(0.15f, 1.0f) }
  }

  suspend fun setCursorSpeed(speed: Float) {
    context.roamiesDataStore.edit { it[Keys.CURSOR_SPEED] = speed.coerceIn(0.5f, 2.0f) }
  }

  suspend fun setGyroscopicMode(mode: GyroscopicMode) {
    context.roamiesDataStore.edit { it[Keys.GYROSCOPIC_MODE_ID] = mode.id }
  }

  suspend fun setWakeWordEnabled(enabled: Boolean) {
    context.roamiesDataStore.edit { it[Keys.WAKE_WORD_ENABLED] = enabled }
  }

  suspend fun setScreenVisionEnabled(enabled: Boolean) {
    context.roamiesDataStore.edit { it[Keys.ABILITY_SCREEN_VISION] = enabled }
  }

  suspend fun setRemindersMemoryEnabled(enabled: Boolean) {
    context.roamiesDataStore.edit { it[Keys.ABILITY_REMINDERS_MEMORY] = enabled }
  }

  suspend fun setOpenAppsUrlsEnabled(enabled: Boolean) {
    context.roamiesDataStore.edit { it[Keys.ABILITY_OPEN_APPS_URLS] = enabled }
  }

  suspend fun setWebSearchEnabled(enabled: Boolean) {
    context.roamiesDataStore.edit { it[Keys.ABILITY_WEB_SEARCH] = enabled }
  }

  suspend fun setAccessibilityControlEnabled(enabled: Boolean) {
    context.roamiesDataStore.edit { it[Keys.ABILITY_ACCESSIBILITY_CONTROL] = enabled }
  }

  suspend fun setLearnSkillsEnabled(enabled: Boolean) {
    context.roamiesDataStore.edit { it[Keys.LEARN_SKILLS_ENABLED] = enabled }
  }

  suspend fun setStartOnBoot(enabled: Boolean) {
    context.roamiesDataStore.edit { it[Keys.START_ON_BOOT] = enabled }
  }

  suspend fun setBuddyTouchThrough(enabled: Boolean) {
    context.roamiesDataStore.edit { it[Keys.BUDDY_TOUCH_THROUGH] = enabled }
  }

  suspend fun setOnboardingCompleted(completed: Boolean) {
    context.roamiesDataStore.edit { it[Keys.ONBOARDING_COMPLETED] = completed }
  }

  suspend fun setActionSpeedMode(mode: ActionSpeedMode) {
    context.roamiesDataStore.edit { it[Keys.ACTION_SPEED_MODE_ID] = mode.id }
  }

  suspend fun setCreditSaverEnabled(enabled: Boolean) {
    context.roamiesDataStore.edit { it[Keys.CREDIT_SAVER_ENABLED] = enabled }
  }

  suspend fun setGrokCreditSaverEnabled(enabled: Boolean) {
    context.roamiesDataStore.edit { it[Keys.GROK_CREDIT_SAVER_ENABLED] = enabled }
  }

  suspend fun setUiTreeFirstEnabled(enabled: Boolean) {
    context.roamiesDataStore.edit { it[Keys.UI_TREE_FIRST_ENABLED] = enabled }
  }

  suspend fun setFrameDiffEnabled(enabled: Boolean) {
    context.roamiesDataStore.edit { it[Keys.FRAME_DIFF_ENABLED] = enabled }
  }

  suspend fun setMaxAgentSteps(steps: Int) {
    context.roamiesDataStore.edit { it[Keys.MAX_AGENT_STEPS] = steps.coerceIn(2, 10) }
  }

  suspend fun setGeminiLiveModeEnabled(enabled: Boolean) {
    context.roamiesDataStore.edit { it[Keys.GEMINI_LIVE_MODE_ENABLED] = enabled }
  }

  suspend fun setLowRamModeEnabled(enabled: Boolean) {
    context.roamiesDataStore.edit { it[Keys.LOW_RAM_MODE_ENABLED] = enabled }
  }

  suspend fun setTopNotchPinned(pinned: Boolean) {
    context.roamiesDataStore.edit { it[Keys.TOP_NOTCH_PINNED] = pinned }
  }

  suspend fun setFocusDistractions(distractions: String) {
    context.roamiesDataStore.edit { it[Keys.FOCUS_DISTRACTIONS] = distractions.trim() }
  }

  suspend fun setMorningBriefingEnabled(enabled: Boolean) {
    context.roamiesDataStore.edit { it[Keys.MORNING_BRIEFING_ENABLED] = enabled }
  }

  suspend fun setLastBriefingDay(day: String) {
    context.roamiesDataStore.edit { it[Keys.LAST_BRIEFING_DAY] = day.trim() }
  }

  suspend fun setCustomWakeName(name: String) {
    context.roamiesDataStore.edit { it[Keys.CUSTOM_WAKE_NAME] = name.trim() }
  }

  suspend fun setSafetyGuardEnabled(enabled: Boolean) {
    context.roamiesDataStore.edit { it[Keys.SAFETY_GUARD_ENABLED] = enabled }
  }
}
