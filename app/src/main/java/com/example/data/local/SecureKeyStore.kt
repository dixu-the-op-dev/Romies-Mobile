package com.example.data.local

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import com.example.BuildConfig
import com.example.data.model.LlmProvider
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class ApiKeyState(
  val groqApiKey: String = "",
  val geminiApiKey: String = "",
  val openAiApiKey: String = "",
  val anthropicApiKey: String = "",
  val grokXaiApiKey: String = "",
  val customApiKey: String = "",
  val fishAudioApiKey: String = "",
  val fishAudioReferenceId: String = "",
  val huggingFaceToken: String = "",
) {
  fun keyForProvider(provider: LlmProvider): String =
    when (provider) {
      LlmProvider.GROQ -> groqApiKey
      LlmProvider.GEMINI -> geminiApiKey
      LlmProvider.OPENAI -> openAiApiKey
      LlmProvider.ANTHROPIC -> anthropicApiKey
      LlmProvider.GROK_XAI -> grokXaiApiKey
      LlmProvider.CUSTOM -> customApiKey
      LlmProvider.GEMMA_ON_DEVICE -> huggingFaceToken
    }
}

@Suppress("DEPRECATION")
class SecureKeyStore(context: Context) {
  private val appContext = context.applicationContext
  private val prefs: SharedPreferences by lazy { createEncryptedPrefs() }

  private val _keyState = MutableStateFlow(loadStateSafe())
  val keyState: StateFlow<ApiKeyState> = _keyState.asStateFlow()

  private fun createEncryptedPrefs(): SharedPreferences {
    return try {
      val masterKey =
        MasterKey.Builder(appContext).setKeyScheme(MasterKey.KeyScheme.AES256_GCM).build()
      EncryptedSharedPreferences.create(
        appContext,
        PREFS_FILE,
        masterKey,
        EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
        EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM,
      )
    } catch (_: Exception) {
      try {
        appContext.deleteSharedPreferences(PREFS_FILE)
        val masterKey =
          MasterKey.Builder(appContext).setKeyScheme(MasterKey.KeyScheme.AES256_GCM).build()
        EncryptedSharedPreferences.create(
          appContext,
          PREFS_FILE,
          masterKey,
          EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
          EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM,
        )
      } catch (_: Exception) {
        appContext.getSharedPreferences(PREFS_FILE, Context.MODE_PRIVATE)
      }
    }
  }

  private fun cleanKey(raw: String?): String =
    raw.orEmpty().trim().trim('"', '\'', '`', '\n', '\r', ' ')

  private fun sanitizeSecret(raw: String?, placeholder: String): String {
    val trimmed = cleanKey(raw)
    return if (trimmed.isEmpty() || trimmed == placeholder || trimmed == "null") "" else trimmed
  }

  private fun loadStateSafe(): ApiKeyState {
    val storedGroq = cleanKey(prefs.getString(KEY_GROQ, ""))
    val storedGemini = cleanKey(prefs.getString(KEY_GEMINI, ""))
    val effectiveGroq =
      storedGroq.ifBlank { sanitizeSecret(BuildConfig.GROQ_API_KEY, "MY_GROQ_API_KEY") }
    val effectiveGemini =
      storedGemini.ifBlank { sanitizeSecret(BuildConfig.GEMINI_API_KEY, "MY_GEMINI_API_KEY") }

    return ApiKeyState(
      groqApiKey = effectiveGroq,
      geminiApiKey = effectiveGemini,
      openAiApiKey = cleanKey(prefs.getString(KEY_OPENAI, "")),
      anthropicApiKey = cleanKey(prefs.getString(KEY_ANTHROPIC, "")),
      grokXaiApiKey = cleanKey(prefs.getString(KEY_GROK_XAI, "")),
      customApiKey = cleanKey(prefs.getString(KEY_CUSTOM, "")),
      fishAudioApiKey = cleanKey(prefs.getString(KEY_FISH_AUDIO, "")),
      fishAudioReferenceId = cleanKey(prefs.getString(KEY_FISH_REF_ID, "")),
      huggingFaceToken = cleanKey(prefs.getString(KEY_HF_TOKEN, "")),
    )
  }

  fun saveProviderKey(provider: LlmProvider, key: String) {
    val trimmed = cleanKey(key)
    val prefKey =
      when (provider) {
        LlmProvider.GROQ -> KEY_GROQ
        LlmProvider.GEMINI -> KEY_GEMINI
        LlmProvider.OPENAI -> KEY_OPENAI
        LlmProvider.ANTHROPIC -> KEY_ANTHROPIC
        LlmProvider.GROK_XAI -> KEY_GROK_XAI
        LlmProvider.CUSTOM -> KEY_CUSTOM
        LlmProvider.GEMMA_ON_DEVICE -> KEY_HF_TOKEN
      }
    prefs.edit().putString(prefKey, trimmed).apply()
    _keyState.value = loadStateSafe()
  }

  fun saveHuggingFaceToken(token: String) = saveProviderKey(LlmProvider.GEMMA_ON_DEVICE, token)

  fun saveGeminiApiKey(key: String) = saveProviderKey(LlmProvider.GEMINI, key)

  fun saveFishAudioCredentials(apiKey: String, referenceId: String) {
    prefs
      .edit()
      .putString(KEY_FISH_AUDIO, cleanKey(apiKey))
      .putString(KEY_FISH_REF_ID, cleanKey(referenceId))
      .apply()
    _keyState.value = loadStateSafe()
  }

  fun getKeyForProvider(provider: LlmProvider): String = _keyState.value.keyForProvider(provider)

  fun getGeminiApiKey(): String = _keyState.value.geminiApiKey

  fun getFishAudioApiKey(): String = _keyState.value.fishAudioApiKey

  fun getFishAudioReferenceId(): String = _keyState.value.fishAudioReferenceId

  fun getHuggingFaceToken(): String = _keyState.value.huggingFaceToken

  companion object {
    private const val PREFS_FILE = "roamies_secure_keys"
    private const val KEY_GROQ = "groq_api_key"
    private const val KEY_GEMINI = "gemini_api_key"
    private const val KEY_OPENAI = "openai_api_key"
    private const val KEY_ANTHROPIC = "anthropic_api_key"
    private const val KEY_GROK_XAI = "grok_xai_api_key"
    private const val KEY_CUSTOM = "custom_api_key"
    private const val KEY_FISH_AUDIO = "fish_audio_api_key"
    private const val KEY_FISH_REF_ID = "fish_audio_reference_id"
    private const val KEY_HF_TOKEN = "hf_read_token"
  }
}
