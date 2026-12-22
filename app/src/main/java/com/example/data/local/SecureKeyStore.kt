package com.example.data.local

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import com.example.BuildConfig
import com.example.data.model.LlmProvider
import com.example.data.model.RouterEndpointEntry
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject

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

  private val _routerEndpoints = MutableStateFlow(loadRouterEndpointsSafe())
  val routerEndpoints: StateFlow<List<RouterEndpointEntry>> = _routerEndpoints.asStateFlow()

  private val rotationCursorByProvider = java.util.concurrent.ConcurrentHashMap<String, Int>()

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

  fun parseMultiKeys(raw: String): List<String> =
    raw
      .split(',', ';', '\n', '\r')
      .map { cleanKey(it) }
      .filter { it.isNotEmpty() }
      .distinct()

  /**
   * Supports entering multiple comma/newline-separated API keys for any built-in provider.
   * Rotates through them round-robin on repeated calls / failovers.
   */
  fun getKeysForProvider(provider: LlmProvider): List<String> =
    parseMultiKeys(getKeyForProvider(provider))

  fun nextKeyForProvider(provider: LlmProvider): Pair<String, Int> {
    val keys = getKeysForProvider(provider)
    if (keys.isEmpty()) return "" to 0
    val idx = Math.floorMod(rotationCursorByProvider.getOrDefault(provider.id, 0), keys.size)
    return keys[idx] to idx
  }

  fun rotateKeyForProvider(provider: LlmProvider): Int {
    val next = rotationCursorByProvider.getOrDefault(provider.id, 0) + 1
    rotationCursorByProvider[provider.id] = next
    val keys = getKeysForProvider(provider)
    return if (keys.isEmpty()) 0 else Math.floorMod(next, keys.size)
  }

  fun getRouterEndpoints(): List<RouterEndpointEntry> = _routerEndpoints.value

  fun saveRouterEndpoints(entries: List<RouterEndpointEntry>) {
    val arr = JSONArray()
    entries.forEach { entry ->
      val obj = JSONObject()
        .put("id", entry.id)
        .put("name", entry.name)
        .put("baseUrl", entry.baseUrl.trim())
        .put("defaultModel", entry.defaultModel.trim())
        .put("fastModel", entry.fastModel.trim().ifBlank { entry.defaultModel.trim() })
        .put("visionModel", entry.visionModel.trim().ifBlank { entry.defaultModel.trim() })
        .put("isFreeRouter", entry.isFreeRouter)
        .put("enabled", entry.enabled)
        .put("cooldownUntilMs", entry.cooldownUntilMs)
        .put("totalRequests", entry.totalRequests)
        .put("failed429Count", entry.failed429Count)
      val keysArr = JSONArray()
      entry.apiKeys.map { cleanKey(it) }.filter { it.isNotEmpty() }.forEach { keysArr.put(it) }
      obj.put("apiKeys", keysArr)
      arr.put(obj)
    }
    prefs.edit().putString(KEY_ROUTER_POOL, arr.toString()).apply()
    _routerEndpoints.value = entries
  }

  fun upsertRouterEndpoint(entry: RouterEndpointEntry) {
    val current = _routerEndpoints.value.toMutableList()
    val idx = current.indexOfFirst { it.id == entry.id }
    if (idx >= 0) current[idx] = entry else current.add(entry)
    saveRouterEndpoints(current)
  }

  fun deleteRouterEndpoint(id: String) {
    saveRouterEndpoints(_routerEndpoints.value.filterNot { it.id == id })
  }

  fun toggleRouterEndpoint(id: String, enabled: Boolean) {
    saveRouterEndpoints(
      _routerEndpoints.value.map { if (it.id == id) it.copy(enabled = enabled) else it }
    )
  }

  fun recordRouterSuccess(id: String) {
    saveRouterEndpoints(
      _routerEndpoints.value.map {
        if (it.id == id) {
          it.copy(totalRequests = it.totalRequests + 1, cooldownUntilMs = 0L)
        } else {
          it
        }
      }
    )
  }

  fun recordRouter429(id: String, cooldownMs: Long = 60_000L) {
    val now = System.currentTimeMillis()
    saveRouterEndpoints(
      _routerEndpoints.value.map {
        if (it.id == id) {
          it.copy(
            totalRequests = it.totalRequests + 1,
            failed429Count = it.failed429Count + 1,
            cooldownUntilMs = now + cooldownMs,
          )
        } else {
          it
        }
      }
    )
  }

  fun clearRouterCooldown(id: String) {
    saveRouterEndpoints(
      _routerEndpoints.value.map { if (it.id == id) it.copy(cooldownUntilMs = 0L) else it }
    )
  }

  private fun loadRouterEndpointsSafe(): List<RouterEndpointEntry> {
    val raw = prefs.getString(KEY_ROUTER_POOL, null).orEmpty().trim()
    if (raw.isEmpty()) return emptyList()
    return try {
      val arr = JSONArray(raw)
      buildList {
        for (i in 0 until arr.length()) {
          val obj = arr.optJSONObject(i) ?: continue
          val url = obj.optString("baseUrl").trim()
          if (url.isBlank() || !(url.startsWith("http://") || url.startsWith("https://"))) continue
          val keysArr = obj.optJSONArray("apiKeys")
          val keys = buildList {
            if (keysArr != null) {
              for (k in 0 until keysArr.length()) {
                val value = cleanKey(keysArr.optString(k))
                if (value.isNotEmpty()) add(value)
              }
            }
          }
          val defModel = obj.optString("defaultModel").trim().ifBlank { "openrouter/free" }
          add(
            RouterEndpointEntry(
              id = obj.optString("id").ifBlank { "router_$i" },
              name = obj.optString("name").ifBlank { "Router ${i + 1}" },
              baseUrl = url,
              apiKeys = keys,
              defaultModel = defModel,
              fastModel = obj.optString("fastModel").trim().ifBlank { defModel },
              visionModel = obj.optString("visionModel").trim().ifBlank { defModel },
              isFreeRouter = obj.optBoolean("isFreeRouter", true),
              enabled = obj.optBoolean("enabled", true),
              cooldownUntilMs = obj.optLong("cooldownUntilMs", 0L),
              totalRequests = obj.optInt("totalRequests", 0),
              failed429Count = obj.optInt("failed429Count", 0),
            )
          )
        }
      }
    } catch (_: Exception) {
      emptyList()
    }
  }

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
    private const val KEY_ROUTER_POOL = "router_endpoint_pool_json"
  }
}
