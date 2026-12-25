package com.example.ai

import android.util.Base64
import com.example.data.local.ChatMessageEntity
import com.example.data.local.McpServerEntity
import com.example.data.local.MemoryEntity
import com.example.data.local.RoamiesPreferences
import com.example.data.local.SkillEntity
import com.example.data.model.ChartBar
import com.example.data.model.DeviceAction
import com.example.data.model.DiagramNode
import com.example.data.model.ExplainCardContent
import com.example.data.model.GeometryFigure
import com.example.data.model.LlmProvider
import com.example.data.model.McpToolCallProposal
import com.example.data.model.MemoryFactProposal
import com.example.data.model.ReminderProposal
import com.example.data.model.RouterEndpointEntry
import com.example.data.model.SkillProposal
import com.example.data.model.StructuredBuddyResponse
import com.example.data.model.TimelineEntry
import com.example.data.model.WalkthroughStep
import java.io.BufferedReader
import java.io.IOException
import java.io.InputStreamReader
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject

class LlmApiClient(
  private val offlineGemmaEngine: OfflineGemmaEngine? = null,
) {
  private val httpClient =
    OkHttpClient.Builder()
      .connectTimeout(20, TimeUnit.SECONDS)
      .readTimeout(45, TimeUnit.SECONDS)
      .writeTimeout(25, TimeUnit.SECONDS)
      .build()

  private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

  suspend fun testConnection(
    provider: LlmProvider,
    apiKey: String,
    modelId: String,
    customBaseUrl: String,
  ): Result<String> =
    withContext(Dispatchers.IO) {
      val trimmedKey = apiKey.trim()
      if (trimmedKey.isBlank() && provider != LlmProvider.CUSTOM && provider != LlmProvider.GEMMA_ON_DEVICE) {
        return@withContext Result.failure(
          IllegalArgumentException("Enter an API key for ${provider.displayName} first.")
        )
      }

      return@withContext when (provider) {
        LlmProvider.GEMMA_ON_DEVICE ->
          offlineGemmaEngine?.testOfflineModel(modelId)
            ?: Result.failure(IllegalStateException("Offline Gemma engine unavailable."))
        LlmProvider.GEMINI -> testGeminiText(trimmedKey, modelId)
        LlmProvider.ANTHROPIC -> testAnthropic(trimmedKey, modelId)
        LlmProvider.GROQ,
        LlmProvider.OPENAI,
        LlmProvider.GROK_XAI,
        LlmProvider.CUSTOM -> {
          val base =
            if (provider == LlmProvider.CUSTOM) customBaseUrl.trimEnd('/')
            else provider.defaultBaseUrl
          testOpenAiCompatible(provider, base, trimmedKey, modelId)
        }
      }
    }

  suspend fun discoverOpenRouterFreeModels(apiKey: String = ""): Result<List<String>> =
    withContext(Dispatchers.IO) {
      val builder =
        Request.Builder()
          .url("https://openrouter.ai/api/v1/models")
          .get()
      val clean = apiKey.trim()
      if (clean.isNotBlank()) builder.addHeader("Authorization", "Bearer $clean")
      try {
        httpClient.newCall(builder.build()).execute().use { resp ->
          val raw = resp.body?.string().orEmpty()
          if (!resp.isSuccessful) {
            return@withContext Result.failure(
              IllegalStateException("OpenRouter catalog (${resp.code}): ${extractErrorMessage(raw)}")
            )
          }
          val list = parseOpenRouterFreeModelsJson(raw)
          if (list.isEmpty()) {
            Result.failure(IllegalStateException("No :free models found in catalog."))
          } else {
            Result.success(list)
          }
        }
      } catch (e: Exception) {
        Result.failure(e)
      }
    }

  suspend fun askRoamies(
    apiKey: String,
    userPrompt: String,
    preferences: RoamiesPreferences,
    memories: List<MemoryEntity>,
    skills: List<SkillEntity>,
    mcpServers: List<McpServerEntity>,
    recentMessages: List<ChatMessageEntity>,
    screenshotJpegBytes: ByteArray? = null,
    accessibilityTreeSummary: String? = null,
    toolObservation: String? = null,
    screenWidth: Int = 1080,
    screenHeight: Int = 2400,
    routerEndpoints: List<RouterEndpointEntry> = emptyList(),
    extraProviderKeys: List<String> = emptyList(),
    onPartialText: (String) -> Unit = {},
    onRouterUsed: (label: String, keyIndex: Int, didFailover: Boolean) -> Unit = { _, _, _ -> },
    onRouter429: (routerId: String) -> Unit = {},
    onRouterSuccess: (routerId: String) -> Unit = {},
  ): Result<StructuredBuddyResponse> =
    withContext(Dispatchers.IO) {
      val provider = preferences.llmProvider
      val primaryKeys =
        (listOf(apiKey.trim()) + extraProviderKeys.map { it.trim() })
          .filter { it.isNotEmpty() }
          .distinct()
      val availableRouters = routerEndpoints.filter { it.isAvailable() }

      if (
        primaryKeys.isEmpty() &&
          availableRouters.isEmpty() &&
          provider != LlmProvider.CUSTOM &&
          provider != LlmProvider.GEMMA_ON_DEVICE
      ) {
        return@withContext Result.failure(
          IllegalStateException(
            "${provider.displayName} API key is missing. Add a key or free router in the Model page."
          )
        )
      }

      val maxHistory = if (preferences.creditSaverEnabled) 3 else 6
      val trimmedMessages = recentMessages.takeLast(maxHistory)
      val hasImage = screenshotJpegBytes != null && screenshotJpegBytes.isNotEmpty()
      val effectivePrompt =
        if (toolObservation.isNullOrBlank()) userPrompt
        else "$userPrompt\n\n[Live Tool / Web / MCP Observation]\n$toolObservation\nNow synthesize the final answer concisely and return valid JSON."

      if (provider == LlmProvider.GEMMA_ON_DEVICE) {
        val offlineRes =
          runOfflineGemmaFallback(
            preferences = preferences,
            memories = memories,
            skills = skills,
            mcpServers = mcpServers,
            accessibilityTreeSummary = accessibilityTreeSummary,
            recentMessages = trimmedMessages,
            userPrompt = userPrompt,
            toolObservation = toolObservation,
          )
        if (offlineRes.isSuccess || availableRouters.isEmpty()) {
          onRouterUsed("Gemma 4 Offline", 0, false)
          return@withContext offlineRes
        }
      }

      val systemPrompt =
        if (preferences.creditSaverEnabled) {
          buildSystemPrompt(
            prefs = preferences,
            memories = memories.take(6),
            skills = skills.take(6),
            mcpServers = mcpServers.take(6),
            accessibilitySummary = accessibilityTreeSummary?.take(3800),
            userGoal = userPrompt,
            screenWidth = screenWidth,
            screenHeight = screenHeight,
          )
        } else {
          buildSystemPrompt(
            prefs = preferences,
            memories = memories,
            skills = skills,
            mcpServers = mcpServers,
            accessibilitySummary = accessibilityTreeSummary,
            userGoal = userPrompt,
            screenWidth = screenWidth,
            screenHeight = screenHeight,
          )
        }

      val keysToTry =
        if (primaryKeys.isNotEmpty()) primaryKeys
        else if (provider == LlmProvider.CUSTOM) listOf("")
        else emptyList()

      var lastError: Throwable? = null
      var attemptedAny = false

      // 1) Try primary provider across all configured keys (multi-key rotation)
      if (provider != LlmProvider.GEMMA_ON_DEVICE) {
        val activeModel =
          resolveTieredModel(
            provider = provider,
            configuredModel = preferences.modelId,
            hasImage = hasImage,
            creditSaverEnabled = preferences.creditSaverEnabled,
            grokCreditSaverEnabled = preferences.grokCreditSaverEnabled,
          )
        for ((keyIdx, currentKey) in keysToTry.withIndex()) {
          attemptedAny = true
          val res =
            when (provider) {
              LlmProvider.GEMMA_ON_DEVICE ->
                Result.failure(IllegalStateException("Handled offline."))
              LlmProvider.GEMINI ->
                callGeminiGenerate(
                  apiKey = currentKey,
                  modelId = activeModel,
                  systemPrompt = systemPrompt,
                  recentMessages = trimmedMessages,
                  userPrompt = effectivePrompt,
                  screenshotJpegBytes = if (hasImage) screenshotJpegBytes else null,
                  onPartialText = onPartialText,
                )
              LlmProvider.ANTHROPIC ->
                callAnthropicMessages(
                  apiKey = currentKey,
                  modelId = activeModel,
                  systemPrompt = systemPrompt,
                  recentMessages = trimmedMessages,
                  userPrompt = effectivePrompt,
                  screenshotJpegBytes = if (hasImage) screenshotJpegBytes else null,
                )
              LlmProvider.GROQ,
              LlmProvider.OPENAI,
              LlmProvider.GROK_XAI,
              LlmProvider.CUSTOM -> {
                val base =
                  if (provider == LlmProvider.CUSTOM) preferences.customBaseUrl.trimEnd('/')
                  else provider.defaultBaseUrl
                callOpenAiCompatible(
                  providerLabel = provider.displayName,
                  allowJsonFormat = provider != LlmProvider.CUSTOM,
                  baseUrl = base,
                  apiKey = currentKey,
                  modelId = activeModel,
                  systemPrompt = systemPrompt,
                  recentMessages = trimmedMessages,
                  userPrompt = effectivePrompt,
                  screenshotJpegBytes = if (hasImage) screenshotJpegBytes else null,
                  onPartialText = onPartialText,
                )
              }
            }
          if (res.isSuccess) {
            onRouterUsed("${provider.displayName} • $activeModel", keyIdx, keyIdx > 0)
            return@withContext res
          }
          lastError = res.exceptionOrNull()
          val errMsg = lastError?.message.orEmpty()
          // Continue rotating on quota / rate-limit / timeout / transient server error
          val retryable = isRetryableFailoverError(errMsg)
          if (!retryable && availableRouters.isEmpty()) break
        }
      }

      // 2) Failover across unlimited user-configured free-router endpoints (OpenRouter, OmniRoute, etc.)
      for (router in availableRouters) {
        val modelForRouter =
          when {
            hasImage -> router.visionModel.ifBlank { router.defaultModel }
            preferences.creditSaverEnabled -> router.fastModel.ifBlank { router.defaultModel }
            else -> router.defaultModel
          }
        val routerKeys =
          router.apiKeys.map { it.trim() }.filter { it.isNotEmpty() }.ifEmpty { listOf("") }
        for ((kIdx, rKey) in routerKeys.withIndex()) {
          attemptedAny = true
          val base = router.baseUrl.trimEnd('/')
          val res =
            callOpenAiCompatible(
              providerLabel = router.name,
              allowJsonFormat = !base.contains("localhost") && !base.contains("127.0.0.1"),
              baseUrl = base,
              apiKey = rKey,
              modelId = modelForRouter,
              systemPrompt = systemPrompt,
              recentMessages = trimmedMessages,
              userPrompt = effectivePrompt,
              screenshotJpegBytes = if (hasImage) screenshotJpegBytes else null,
              onPartialText = onPartialText,
              extraHeaders =
                if (base.contains("openrouter.ai")) {
                  mapOf("HTTP-Referer" to "https://roamies.app", "X-Title" to "Roamies Mobile")
                } else emptyMap(),
            )
          if (res.isSuccess) {
            onRouterSuccess(router.id)
            onRouterUsed("${router.name} • $modelForRouter", kIdx, true)
            return@withContext res
          }
          lastError = res.exceptionOrNull()
          val msg = lastError?.message.orEmpty()
          if (msg.contains("429") || msg.contains("quota", ignoreCase = true) || msg.contains("rate", ignoreCase = true)) {
            onRouter429(router.id)
            // Move on to next key or next router
          }
        }
      }

      // 3) Final offline safety net if Gemma 4 model is already cached locally
      val gemmaEngine = offlineGemmaEngine
      if (gemmaEngine != null && provider != LlmProvider.GEMMA_ON_DEVICE) {
        val offlineFallback =
          runOfflineGemmaFallback(
            preferences = preferences,
            memories = memories,
            skills = skills,
            mcpServers = mcpServers,
            accessibilityTreeSummary = accessibilityTreeSummary,
            recentMessages = trimmedMessages,
            userPrompt = userPrompt,
            toolObservation = toolObservation,
          )
        if (offlineFallback.isSuccess) {
          onRouterUsed("Gemma 4 Fallback", 0, true)
          return@withContext offlineFallback
        }
      }

      return@withContext Result.failure(
        lastError
          ?: IllegalStateException(
            if (attemptedAny) "All configured providers and routers failed."
            else "No active API keys or routers available."
          )
      )
    }

  private suspend fun runOfflineGemmaFallback(
    preferences: RoamiesPreferences,
    memories: List<MemoryEntity>,
    skills: List<SkillEntity>,
    mcpServers: List<McpServerEntity>,
    accessibilityTreeSummary: String?,
    recentMessages: List<ChatMessageEntity>,
    userPrompt: String,
    toolObservation: String?,
  ): Result<StructuredBuddyResponse> {
    val engine =
      offlineGemmaEngine
        ?: return Result.failure(IllegalStateException("Offline Gemma engine unavailable."))
    val offlineSystem =
      buildCompactOfflinePrompt(
        prefs = preferences,
        memories = memories,
        skills = skills,
        mcpServers = mcpServers,
        accessibilitySummary = accessibilityTreeSummary,
      )
    val offlineHistory =
      recentMessages.takeLast(3).joinToString("\n") { msg ->
        "${if (msg.role == "user") "User" else "Assistant"}: ${msg.text.take(180)}"
      }
    val promptWithContext =
      buildString {
        if (offlineHistory.isNotBlank()) {
          append("Recent turns:\n$offlineHistory\n\n")
        }
        append("User: $userPrompt")
        if (!toolObservation.isNullOrBlank()) {
          append("\n\nTool output:\n${toolObservation.take(900)}\nSummarize concisely in JSON.")
        }
      }
    return engine
      .generateOffline(
        modelId = preferences.modelId,
        systemPrompt = offlineSystem,
        userPrompt = promptWithContext,
      )
      .map { raw -> parseStructuredResponse(raw) }
  }

  private fun fetchAvailableChatModels(baseUrl: String, apiKey: String): Pair<Int, List<String>> {
    val builder = Request.Builder().url("$baseUrl/models").get()
    if (apiKey.isNotBlank()) {
      builder.addHeader("Authorization", "Bearer $apiKey")
    }
    return try {
      httpClient.newCall(builder.build()).execute().use { resp ->
        val raw = resp.body?.string().orEmpty()
        if (!resp.isSuccessful) {
          return resp.code to emptyList()
        }
        val data = JSONObject(raw).optJSONArray("data") ?: return resp.code to emptyList()
        val models = mutableListOf<String>()
        for (i in 0 until data.length()) {
          val id = data.optJSONObject(i)?.optString("id")?.trim().orEmpty()
          val lower = id.lowercase()
          if (id.isBlank()) continue
          // Skip non-chat audio/moderation/guard/embedding models
          if (
            lower.contains("whisper") ||
              lower.contains("tts") ||
              lower.contains("orpheus") ||
              lower.contains("guard") ||
              lower.contains("embed") ||
              lower.contains("moderation") ||
              lower.contains("imagine") ||
              lower.contains("distil-whisper")
          ) {
            continue
          }
          models.add(id)
        }
        resp.code to models
      }
    } catch (_: Exception) {
      -1 to emptyList()
    }
  }

  private fun pickFallbackModel(
    provider: LlmProvider?,
    requestedModel: String,
    catalogModels: List<String>,
  ): String? {
    val preferred =
      when (provider) {
        LlmProvider.GROQ ->
          listOf("openai/gpt-oss-20b", "openai/gpt-oss-120b", "qwen/qwen3.8-27b", "qwen/qwen3.6-27b")
        LlmProvider.GROK_XAI ->
          listOf("grok-4.3", "grok-4.7", "grok-2-vision-1212")
        else -> emptyList()
      }
    for (p in preferred) {
      if (catalogModels.any { it.equals(p, ignoreCase = true) } && !p.equals(requestedModel, ignoreCase = true)) {
        return catalogModels.first { it.equals(p, ignoreCase = true) }
      }
    }
    return catalogModels.firstOrNull { !it.equals(requestedModel, ignoreCase = true) }
      ?: preferred.firstOrNull { !it.equals(requestedModel, ignoreCase = true) }
  }

  private fun isModelError(code: Int, message: String): Boolean {
    if (code != 400 && code != 404) return false
    val lower = message.lowercase()
    return lower.contains("decommissioned") ||
      lower.contains("deprecated") ||
      lower.contains("does not exist") ||
      lower.contains("model_not_found") ||
      lower.contains("unknown model") ||
      lower.contains("no such model") ||
      lower.contains("not found") ||
      lower.contains("invalid model") ||
      lower.contains("not available") ||
      lower.contains("blocked") ||
      lower.contains("model")
  }

  private fun isJsonFormatError(code: Int, message: String): Boolean {
    if (code != 400 && code != 422) return false
    val lower = message.lowercase()
    return lower.contains("response_format") ||
      lower.contains("json_object") ||
      lower.contains("json_validate_failed") ||
      lower.contains("failed to validate json") ||
      lower.contains("structured output") ||
      lower.contains("json mode")
  }

  private fun testOpenAiCompatible(
    provider: LlmProvider,
    baseUrl: String,
    apiKey: String,
    modelId: String,
  ): Result<String> {
    val cleanKey = apiKey.trim().trim('"', '\'', '`', '\n', '\r', ' ')
    val migratedModel = migrateRetiredModelId(provider, modelId.ifBlank { provider.defaultModel })
    val (modelsCode, catalogModels) = fetchAvailableChatModels(baseUrl, cleanKey)

    if (modelsCode == 401 || modelsCode == 403) {
      return Result.failure(
        IllegalStateException(
          "${provider.displayName} rejected this API key ($modelsCode). Double-check the key and selected provider."
        )
      )
    }

    val candidates = buildList {
      if (catalogModels.isEmpty() || catalogModels.any { it.equals(migratedModel, ignoreCase = true) }) {
        add(migratedModel)
      }
      pickFallbackModel(provider, migratedModel, catalogModels)?.let { if (!contains(it)) add(it) }
      if (isEmpty()) add(migratedModel)
    }

    var lastFailure: Throwable? = null
    for (candidateModel in candidates) {
      val body =
        JSONObject().apply {
          put("model", candidateModel)
          put(
            "messages",
            JSONArray().put(
              JSONObject().apply {
                put("role", "user")
                put("content", "Reply with OK.")
              }
            ),
          )
          put("max_tokens", 16)
        }
      val builder =
        Request.Builder()
          .url("$baseUrl/chat/completions")
          .post(body.toString().toRequestBody(jsonMediaType))
      if (cleanKey.isNotBlank()) {
        builder.addHeader("Authorization", "Bearer $cleanKey")
      }
      val res =
        executeAndParseTest(builder.build(), provider.displayName, candidateModel) { raw ->
          extractOpenAiText(raw)
        }
      if (res.isSuccess) return res
      lastFailure = res.exceptionOrNull()
    }

    if (modelsCode in 200..299 && catalogModels.isNotEmpty()) {
      return Result.success(
        "${provider.displayName} key valid (${catalogModels.size} live models). Recommended: ${catalogModels.first()}"
      )
    }
    return Result.failure(
      lastFailure ?: IllegalStateException("${provider.displayName} connection failed.")
    )
  }

  private fun geminiEndpoints(modelId: String, apiKey: String): List<String> {
    val cleanKey = apiKey.trim().trim('"', '\'', '`', '\n', '\r', ' ')
    val encoded = java.net.URLEncoder.encode(cleanKey, "UTF-8")
    val devUrl = "https://generativelanguage.googleapis.com/v1beta/models/$modelId:generateContent"
    val vertexExpressUrl =
      "https://aiplatform.googleapis.com/v1beta1/publishers/google/models/$modelId:generateContent?key=$encoded"
    return listOf(devUrl, vertexExpressUrl)
  }

  suspend fun transcribeWithGroqWhisper(
    groqApiKey: String,
    wavBytes: ByteArray,
  ): Result<String> =
    withContext(Dispatchers.IO) {
      val cleanKey = groqApiKey.trim().trim('"', '\'', '`', '\n', '\r', ' ')
      if (cleanKey.isBlank()) {
        return@withContext Result.failure(IllegalStateException("Groq API key is missing for Whisper STT."))
      }
      val body =
        MultipartBody.Builder()
          .setType(MultipartBody.FORM)
          .addFormDataPart(
            "file",
            "speech.wav",
            wavBytes.toRequestBody("audio/wav".toMediaType()),
          )
          .addFormDataPart("model", "whisper-large-v3-turbo")
          .addFormDataPart("response_format", "json")
          .build()

      val req =
        Request.Builder()
          .url("https://api.groq.com/openai/v1/audio/transcriptions")
          .addHeader("Authorization", "Bearer $cleanKey")
          .post(body)
          .build()

      try {
        httpClient.newCall(req).execute().use { resp ->
          val raw = resp.body?.string().orEmpty()
          if (!resp.isSuccessful) {
            return@withContext Result.failure(
              IllegalStateException("Groq Whisper (${resp.code}): ${extractErrorMessage(raw)}")
            )
          }
          val text = JSONObject(raw).optString("text", "").trim()
          if (text.isBlank()) Result.failure(IllegalStateException("No speech detected."))
          else Result.success(text)
        }
      } catch (e: IOException) {
        Result.failure(IOException("Groq Whisper network error: ${e.message ?: "Timed out"}"))
      } catch (e: Exception) {
        Result.failure(e)
      }
    }

  private fun testGeminiText(apiKey: String, modelId: String): Result<String> {
    val cleanKey = apiKey.trim().trim('"', '\'', '`', '\n', '\r', ' ')
    // 1. Validate key directly against GET /v1beta/models with x-goog-api-key header
    val modelsReq =
      Request.Builder()
        .url("https://generativelanguage.googleapis.com/v1beta/models")
        .addHeader("x-goog-api-key", cleanKey)
        .get()
        .build()

    var lastFailure: Throwable? = null
    try {
      httpClient.newCall(modelsReq).execute().use { resp ->
        val raw = resp.body?.string().orEmpty()
        if (resp.isSuccessful) {
          val count = JSONObject(raw).optJSONArray("models")?.length() ?: 0
          return Result.success("Google Gemini ready ($modelId • $count models via /v1beta)")
        }
        lastFailure =
          IllegalStateException(
            "Google Gemini (${resp.code}): ${extractErrorMessage(raw)}"
          )
      }
    } catch (e: IOException) {
      lastFailure = IOException("Google Gemini network error: ${e.message ?: "Timed out"}")
    } catch (e: Exception) {
      lastFailure = e
    }

    // 2. Fallback lightweight generateContent (covers Vertex Express AQ. / restricted-scope keys)
    val body =
      JSONObject().apply {
        put(
          "contents",
          JSONArray().put(
            JSONObject().apply {
              put("role", "user")
              put("parts", JSONArray().put(JSONObject().put("text", "Reply with OK.")))
            }
          ),
        )
        put("generationConfig", JSONObject().put("maxOutputTokens", 12))
      }
    for (url in geminiEndpoints(modelId, cleanKey)) {
      val req =
        Request.Builder()
          .url(url)
          .addHeader("x-goog-api-key", cleanKey)
          .post(body.toString().toRequestBody(jsonMediaType))
          .build()
      val res = executeAndParseTest(req, "Google Gemini", modelId) { raw -> extractGeminiText(raw) }
      if (res.isSuccess) return res
      lastFailure = res.exceptionOrNull() ?: lastFailure
    }
    return Result.failure(lastFailure ?: IllegalStateException("Google Gemini key check failed."))
  }

  private fun testAnthropic(apiKey: String, modelId: String): Result<String> {
    val body =
      JSONObject().apply {
        put("model", modelId)
        put("max_tokens", 12)
        put(
          "messages",
          JSONArray().put(
            JSONObject().apply {
              put("role", "user")
              put("content", "Reply with OK.")
            }
          ),
        )
      }
    val req =
      Request.Builder()
        .url("https://api.anthropic.com/v1/messages")
        .addHeader("x-api-key", apiKey)
        .addHeader("anthropic-version", "2023-06-01")
        .post(body.toString().toRequestBody(jsonMediaType))
        .build()
    return executeAndParseTest(req, "Anthropic Claude", modelId) { raw -> extractAnthropicText(raw) }
  }

  private inline fun executeAndParseTest(
    req: Request,
    providerName: String,
    modelId: String,
    extractor: (String) -> String,
  ): Result<String> {
    return try {
      httpClient.newCall(req).execute().use { resp ->
        val raw = resp.body?.string().orEmpty()
        if (!resp.isSuccessful) {
          return Result.failure(
            IllegalStateException("$providerName error (${resp.code}): ${extractErrorMessage(raw)}")
          )
        }
        val reply = extractor(raw).ifBlank { "Connected" }
        Result.success("$providerName ready ($modelId): $reply")
      }
    } catch (e: IOException) {
      Result.failure(IOException("$providerName network error: ${e.message ?: "Timed out"}"))
    } catch (e: Exception) {
      Result.failure(e)
    }
  }

  private fun callOpenAiCompatible(
    providerLabel: String,
    allowJsonFormat: Boolean,
    baseUrl: String,
    apiKey: String,
    modelId: String,
    systemPrompt: String,
    recentMessages: List<ChatMessageEntity>,
    userPrompt: String,
    screenshotJpegBytes: ByteArray?,
    onPartialText: (String) -> Unit = {},
    extraHeaders: Map<String, String> = emptyMap(),
  ): Result<StructuredBuddyResponse> {
    val messagesArray =
      JSONArray().apply {
        put(
          JSONObject().apply {
            put("role", "system")
            put("content", systemPrompt)
          }
        )
        recentMessages.forEach { msg ->
          put(
            JSONObject().apply {
              put("role", if (msg.role == "user") "user" else "assistant")
              put("content", msg.text)
            }
          )
        }
        if (screenshotJpegBytes != null) {
          val base64 = Base64.encodeToString(screenshotJpegBytes, Base64.NO_WRAP)
          val parts =
            JSONArray().apply {
              put(JSONObject().apply { put("type", "text"); put("text", userPrompt) })
              put(
                JSONObject().apply {
                  put("type", "image_url")
                  put("image_url", JSONObject().put("url", "data:image/jpeg;base64,$base64"))
                }
              )
            }
          put(JSONObject().apply { put("role", "user"); put("content", parts) })
        } else {
          put(JSONObject().apply { put("role", "user"); put("content", userPrompt) })
        }
      }

    val attempts = mutableListOf<Triple<String, Boolean, Boolean>>()
    attempts.add(Triple(modelId, allowJsonFormat, true))
    if (allowJsonFormat) {
      attempts.add(Triple(modelId, false, true))
    }
    attempts.add(Triple(modelId, false, false))

    val matchedProvider =
      when {
        baseUrl.contains("api.groq.com", ignoreCase = true) -> LlmProvider.GROQ
        baseUrl.contains("api.x.ai", ignoreCase = true) -> LlmProvider.GROK_XAI
        else -> null
      }
    var triedModelFallback = false
    var lastError: Throwable? = null
    var idx = 0
    while (idx < attempts.size) {
      val (currentModel, useJsonFormat, useStream) = attempts[idx++]
      val payload =
        JSONObject().apply {
          put("model", currentModel)
          put("messages", messagesArray)
          put("temperature", 0.35)
          put("max_tokens", 1300)
          put("stream", useStream)
          if (useJsonFormat) {
            put("response_format", JSONObject().put("type", "json_object"))
          }
        }

      val builder =
        Request.Builder()
          .url("$baseUrl/chat/completions")
          .addHeader("Accept", if (useStream) "text/event-stream, application/json" else "application/json")
          .post(payload.toString().toRequestBody(jsonMediaType))
      if (apiKey.isNotBlank()) {
        builder.addHeader("Authorization", "Bearer $apiKey")
      }
      extraHeaders.forEach { (k, v) -> builder.addHeader(k, v) }

      val outcome =
        try {
          httpClient.newCall(builder.build()).execute().use { resp ->
            val contentType = resp.header("Content-Type").orEmpty().lowercase()
            if (!resp.isSuccessful) {
              val rawErr = resp.body?.string().orEmpty()
              val errMsg = extractErrorMessage(rawErr)
              lastError = IllegalStateException("$providerLabel (${resp.code}): $errMsg")

              // Auto-fallback to a live model from provider catalog if current model is retired/unavailable
              if (!triedModelFallback && isModelError(resp.code, errMsg)) {
                triedModelFallback = true
                val (_, catalog) = fetchAvailableChatModels(baseUrl, apiKey)
                val fallback = pickFallbackModel(matchedProvider, currentModel, catalog)
                if (!fallback.isNullOrBlank()) {
                  attempts.add(idx, Triple(fallback, useJsonFormat, true))
                  attempts.add(idx + 1, Triple(fallback, false, false))
                  return@use null
                }
              }
              // Auto-retry without response_format or streaming on strict 400/422 errors
              if (useJsonFormat && isJsonFormatError(resp.code, errMsg)) {
                return@use null
              }
              if (useStream && resp.code in listOf(400, 422) && errMsg.contains("stream", ignoreCase = true)) {
                return@use null
              }
              if (useJsonFormat || useStream) {
                return@use Result.failure<StructuredBuddyResponse>(lastError!!)
              }
              return Result.failure(lastError!!)
            }
            val text =
              if (contentType.contains("text/event-stream")) {
                readOpenAiSseStream(resp, onPartialText)
              } else {
                val raw = resp.body?.string().orEmpty()
                extractOpenAiText(raw).also {
                  if (it.isNotBlank()) onPartialText(extractPartialSpokenPreview(it))
                }
              }
            if (text.isBlank()) Result.failure(IllegalStateException("$providerLabel returned empty."))
            else Result.success(parseStructuredResponse(text))
          }
        } catch (e: IOException) {
          lastError = IOException("$providerLabel network error: ${e.message ?: "Timed out"}")
          Result.failure(lastError!!)
        } catch (e: Exception) {
          lastError = e
          Result.failure(e)
        }

      if (outcome == null) continue
      if (outcome.isSuccess) return outcome
      lastError = outcome.exceptionOrNull()
      // Only break early on non-retryable auth errors
      val msg = lastError?.message.orEmpty()
      if (msg.contains("(401)") || msg.contains("(403)")) break
    }
    return Result.failure(lastError ?: IllegalStateException("$providerLabel request failed."))
  }

  private fun readOpenAiSseStream(
    resp: okhttp3.Response,
    onPartialText: (String) -> Unit,
  ): String {
    val bodyStream = resp.body?.byteStream() ?: return ""
    val buffer = StringBuilder()
    var lastPreview = ""
    BufferedReader(InputStreamReader(bodyStream, Charsets.UTF_8)).use { reader ->
      while (true) {
        val line = reader.readLine() ?: break
        val trimmed = line.trim()
        if (!trimmed.startsWith("data:")) continue
        val data = trimmed.removePrefix("data:").trim()
        if (data == "[DONE]") break
        runCatching {
          val obj = JSONObject(data)
          val choices = obj.optJSONArray("choices") ?: return@runCatching
          val delta = choices.optJSONObject(0)?.optJSONObject("delta")
          val chunk = delta?.optString("content").orEmpty()
          if (chunk.isNotEmpty()) {
            buffer.append(chunk)
            val preview = extractPartialSpokenPreview(buffer.toString())
            if (preview.isNotBlank() && preview != lastPreview) {
              lastPreview = preview
              onPartialText(preview)
            }
          }
        }
      }
    }
    return buffer.toString()
  }

  private fun callGeminiGenerate(
    apiKey: String,
    modelId: String,
    systemPrompt: String,
    recentMessages: List<ChatMessageEntity>,
    userPrompt: String,
    screenshotJpegBytes: ByteArray?,
    onPartialText: (String) -> Unit = {},
  ): Result<StructuredBuddyResponse> {
    val contents = JSONArray()
    recentMessages.forEach { msg ->
      contents.put(
        JSONObject().apply {
          put("role", if (msg.role == "user") "user" else "model")
          put("parts", JSONArray().put(JSONObject().put("text", msg.text)))
        }
      )
    }
    val userParts = JSONArray()
    if (screenshotJpegBytes != null) {
      val b64 = Base64.encodeToString(screenshotJpegBytes, Base64.NO_WRAP)
      userParts.put(
        JSONObject().apply {
          put(
            "inline_data",
            JSONObject().apply {
              put("mime_type", "image/jpeg")
              put("data", b64)
            },
          )
        }
      )
    }
    userParts.put(JSONObject().put("text", userPrompt))
    contents.put(JSONObject().apply { put("role", "user"); put("parts", userParts) })

    val payload =
      JSONObject().apply {
        put(
          "systemInstruction",
          JSONObject().put("parts", JSONArray().put(JSONObject().put("text", systemPrompt))),
        )
        put("contents", contents)
        put(
          "generationConfig",
          JSONObject().apply {
            put("temperature", 0.35)
            put("responseMimeType", "application/json")
          },
        )
      }

    val cleanKey = apiKey.trim().trim('"', '\'', '`', '\n', '\r', ' ')
    var lastError: Throwable = IllegalStateException("Gemini request failed.")
    // Try SSE streaming first on generativelanguage.googleapis.com, then fallback endpoints
    val sseUrl =
      "https://generativelanguage.googleapis.com/v1beta/models/$modelId:streamGenerateContent?alt=sse"
    try {
      val sseReq =
        Request.Builder()
          .url(sseUrl)
          .addHeader("x-goog-api-key", cleanKey)
          .addHeader("Accept", "text/event-stream")
          .post(payload.toString().toRequestBody(jsonMediaType))
          .build()
      httpClient.newCall(sseReq).execute().use { resp ->
        if (resp.isSuccessful) {
          val streamed = readGeminiSseStream(resp, onPartialText)
          if (streamed.isNotBlank()) {
            return Result.success(parseStructuredResponse(streamed))
          }
        } else {
          val raw = resp.body?.string().orEmpty()
          lastError = IllegalStateException("Gemini (${resp.code}): ${extractErrorMessage(raw)}")
          if (resp.code == 429) return Result.failure(lastError)
        }
      }
    } catch (e: IOException) {
      lastError = IOException("Gemini network error: ${e.message ?: "Timed out"}")
    } catch (e: Exception) {
      lastError = e
    }

    for (url in geminiEndpoints(modelId, cleanKey)) {
      val req =
        Request.Builder()
          .url(url)
          .addHeader("x-goog-api-key", cleanKey)
          .post(payload.toString().toRequestBody(jsonMediaType))
          .build()

      try {
        httpClient.newCall(req).execute().use { resp ->
          val raw = resp.body?.string().orEmpty()
          if (!resp.isSuccessful) {
            lastError = IllegalStateException("Gemini (${resp.code}): ${extractErrorMessage(raw)}")
            if (resp.code in setOf(400, 401, 403, 404)) {
              return@use
            }
            return Result.failure(lastError)
          }
          val text = extractGeminiText(raw)
          if (text.isBlank()) {
            lastError = IllegalStateException("Gemini returned empty.")
          } else {
            val preview = extractPartialSpokenPreview(text)
            if (preview.isNotBlank()) onPartialText(preview)
            return Result.success(parseStructuredResponse(text))
          }
        }
      } catch (e: IOException) {
        lastError = IOException("Gemini network error: ${e.message ?: "Timed out"}")
      } catch (e: Exception) {
        lastError = e
      }
    }
    return Result.failure(lastError)
  }

  private fun readGeminiSseStream(
    resp: okhttp3.Response,
    onPartialText: (String) -> Unit,
  ): String {
    val bodyStream = resp.body?.byteStream() ?: return ""
    val buffer = StringBuilder()
    var lastPreview = ""
    BufferedReader(InputStreamReader(bodyStream, Charsets.UTF_8)).use { reader ->
      while (true) {
        val line = reader.readLine() ?: break
        val trimmed = line.trim()
        if (!trimmed.startsWith("data:")) continue
        val data = trimmed.removePrefix("data:").trim()
        if (data.isBlank() || data == "[DONE]") continue
        runCatching {
          val chunk = extractGeminiText(data)
          if (chunk.isNotEmpty()) {
            buffer.append(chunk)
            val preview = extractPartialSpokenPreview(buffer.toString())
            if (preview.isNotBlank() && preview != lastPreview) {
              lastPreview = preview
              onPartialText(preview)
            }
          }
        }
      }
    }
    return buffer.toString()
  }

  private fun isRetryableFailoverError(msg: String): Boolean {
    val lower = msg.lowercase()
    return lower.contains("429") ||
      lower.contains("500") ||
      lower.contains("502") ||
      lower.contains("503") ||
      lower.contains("504") ||
      lower.contains("quota") ||
      lower.contains("rate") ||
      lower.contains("timeout") ||
      lower.contains("network") ||
      lower.contains("empty")
  }

  companion object {
    /**
     * Migrates retired/shut-down Groq and xAI Grok model IDs to their live 2026 replacements
     * so saved DataStore preferences never stay stuck on a dead model.
     */
    fun migrateRetiredModelId(provider: LlmProvider, modelId: String): String {
      val clean = modelId.trim()
      if (clean.isEmpty()) return provider.defaultModel
      val lower = clean.lowercase()
      return when (provider) {
        LlmProvider.GROQ ->
          when {
            lower == "meta-llama/llama-4-scout-17b-16e-instruct" ||
              lower == "llama-3.3-70b-versatile" ||
              lower == "qwen/qwen3-32b" -> "openai/gpt-oss-120b"
            lower == "llama-3.1-8b-instant" -> "openai/gpt-oss-20b"
            else -> clean
          }
        LlmProvider.GROK_XAI ->
          when {
            lower == "grok-3" ||
              lower == "grok-3-mini" ||
              lower == "grok-3-mini-fast" -> "grok-4.3"
            else -> clean
          }
        else -> clean
      }
    }

    /**
     * Detects obvious key-prefix / provider mismatches so users get a clear hint instead of 401.
     */
    fun detectKeyProviderMismatch(selected: LlmProvider, apiKey: String): String? {
      val key = apiKey.trim()
      if (key.isEmpty() || selected == LlmProvider.CUSTOM || selected == LlmProvider.GEMMA_ON_DEVICE) {
        return null
      }
      return when {
        key.startsWith("gsk_") && selected != LlmProvider.GROQ ->
          "This looks like a Groq API key (gsk_...). Switch provider to Groq to use it."
        key.startsWith("xai-") && selected != LlmProvider.GROK_XAI ->
          "This looks like an xAI Grok API key (xai-...). Switch provider to xAI Grok to use it."
        key.startsWith("sk-ant-") && selected != LlmProvider.ANTHROPIC ->
          "This looks like an Anthropic Claude key (sk-ant-...). Switch provider to Anthropic Claude."
        (key.startsWith("AIza") || key.startsWith("AQ.")) && selected != LlmProvider.GEMINI ->
          "This looks like a Google Gemini key. Switch provider to Google Gemini to use it."
        else -> null
      }
    }

    /**
     * Layer 3 Credit Saver: routes simple non-vision turns to low-cost mini/lite models
     * using live 2026 model IDs (migrating retired Groq/Grok IDs automatically).
     */
    fun resolveTieredModel(
      provider: LlmProvider,
      configuredModel: String,
      hasImage: Boolean,
      creditSaverEnabled: Boolean,
      grokCreditSaverEnabled: Boolean,
    ): String {
      val migrated = migrateRetiredModelId(provider, configuredModel)
      return when (provider) {
        LlmProvider.GROK_XAI -> {
          when {
            hasImage -> "grok-2-vision-1212"
            grokCreditSaverEnabled || creditSaverEnabled -> "grok-4.3"
            else -> migrated
          }
        }
        LlmProvider.GEMINI -> {
          if (creditSaverEnabled && !hasImage && migrated.equals("gemini-2.5-flash", ignoreCase = true)) {
            "gemini-2.5-flash-lite"
          } else migrated
        }
        LlmProvider.GROQ -> {
          when {
            hasImage -> "openai/gpt-oss-120b"
            creditSaverEnabled && !migrated.contains("gpt-oss-20b", ignoreCase = true) ->
              "openai/gpt-oss-20b"
            else -> migrated
          }
        }
        else -> migrated
      }
    }

    /**
     * Parses OpenRouter /api/v1/models JSON and returns models whose ID ends in `:free`
     * or whose prompt & completion prices are both "0".
     */
    fun parseOpenRouterFreeModelsJson(rawJson: String): List<String> {
      return try {
        val data = JSONObject(rawJson).optJSONArray("data") ?: return emptyList()
        buildList {
          add("openrouter/free")
          for (i in 0 until data.length()) {
            val obj = data.optJSONObject(i) ?: continue
            val id = obj.optString("id").trim()
            if (id.isBlank()) continue
            val pricing = obj.optJSONObject("pricing")
            val promptFree = pricing?.optString("prompt")?.trim() in listOf("0", "0.0", "0.00")
            val completionFree = pricing?.optString("completion")?.trim() in listOf("0", "0.0", "0.00")
            if (id.endsWith(":free") || (promptFree && completionFree)) {
              if (!contains(id)) add(id)
            }
          }
        }.take(60)
      } catch (_: Exception) {
        emptyList()
      }
    }

    /**
     * Extracts partial `spokenSummary` value from an in-flight streamed JSON blob
     * so we can show live text and kick off sentence-1 TTS before the full JSON finishes.
     */
    fun extractPartialSpokenPreview(partialJson: String): String {
      val match =
        Regex("\"spokenSummary\"\\s*:\\s*\"((?:\\\\.|[^\"\\\\])*)").find(partialJson)
          ?: return ""
      return match.groupValues[1]
        .replace("\\n", " ")
        .replace("\\\"", "\"")
        .replace("\\\\", "\\")
        .trim()
    }
  }

  private fun callAnthropicMessages(
    apiKey: String,
    modelId: String,
    systemPrompt: String,
    recentMessages: List<ChatMessageEntity>,
    userPrompt: String,
    screenshotJpegBytes: ByteArray?,
  ): Result<StructuredBuddyResponse> {
    val messages = JSONArray()
    recentMessages.takeLast(6).forEach { msg ->
      messages.put(
        JSONObject().apply {
          put("role", if (msg.role == "user") "user" else "assistant")
          put("content", msg.text)
        }
      )
    }
    if (screenshotJpegBytes != null) {
      val b64 = Base64.encodeToString(screenshotJpegBytes, Base64.NO_WRAP)
      val parts =
        JSONArray().apply {
          put(
            JSONObject().apply {
              put("type", "image")
              put(
                "source",
                JSONObject().apply {
                  put("type", "base64")
                  put("media_type", "image/jpeg")
                  put("data", b64)
                },
              )
            }
          )
          put(JSONObject().apply { put("type", "text"); put("text", userPrompt) })
        }
      messages.put(JSONObject().apply { put("role", "user"); put("content", parts) })
    } else {
      messages.put(JSONObject().apply { put("role", "user"); put("content", userPrompt) })
    }

    val payload =
      JSONObject().apply {
        put("model", modelId)
        put("max_tokens", 1300)
        put("system", systemPrompt)
        put("messages", messages)
      }

    val req =
      Request.Builder()
        .url("https://api.anthropic.com/v1/messages")
        .addHeader("x-api-key", apiKey)
        .addHeader("anthropic-version", "2023-06-01")
        .post(payload.toString().toRequestBody(jsonMediaType))
        .build()

    return try {
      httpClient.newCall(req).execute().use { resp ->
        val raw = resp.body?.string().orEmpty()
        if (!resp.isSuccessful) {
          return Result.failure(
            IllegalStateException("Anthropic (${resp.code}): ${extractErrorMessage(raw)}")
          )
        }
        val text = extractAnthropicText(raw)
        if (text.isBlank()) Result.failure(IllegalStateException("Claude returned empty."))
        else Result.success(parseStructuredResponse(text))
      }
    } catch (e: IOException) {
      Result.failure(IOException("Anthropic network error: ${e.message ?: "Timed out"}"))
    } catch (e: Exception) {
      Result.failure(e)
    }
  }

  private fun buildSystemPrompt(
    prefs: RoamiesPreferences,
    memories: List<MemoryEntity>,
    skills: List<SkillEntity>,
    mcpServers: List<McpServerEntity>,
    accessibilitySummary: String?,
    userGoal: String,
    screenWidth: Int,
    screenHeight: Int,
  ): String {
    val memoryBlock =
      if (memories.isEmpty()) "None saved yet."
      else memories.take(15).joinToString("\n") { "- [${it.category}] ${it.content}" }

    val skillBlock =
      if (skills.isEmpty()) "None saved yet."
      else skills.take(12).joinToString("\n") { "- ${it.name}: ${it.instruction}" }

    val mcpBlock =
      if (mcpServers.isEmpty()) "None connected."
      else mcpServers.joinToString("\n") { "- ${it.name} (${it.url}): tools=${it.discoveredToolsJson}" }

    val isQwenVision =
      prefs.modelId.contains("qwen3-vl", ignoreCase = true) ||
        prefs.modelId.contains("qwen3.5", ignoreCase = true) ||
        prefs.modelId.contains("qwen-vl", ignoreCase = true)

    val qwenCoordHint =
      if (isQwenVision) {
        "\nQwen Vision Coordinate Calibration: Output all x/y bounding centers strictly on the 0..1000 normalized grid (top-left 0,0 -> bottom-right 1000,1000)."
      } else ""

    val commonSenseBlock =
      AppUiCommonSense.buildCommonSenseContext(
        accessibilitySummary = accessibilitySummary,
        userGoal = userGoal,
        screenWidth = screenWidth,
        screenHeight = screenHeight,
      )

    val uiTreeBlock =
      if (!accessibilitySummary.isNullOrBlank())
        "\nActive Screen Accessibility UI Tree (0..1000 normalized centers):\n$accessibilitySummary"
      else ""

    val lookSwitchNote = LookSwitchGuard.buildTransitionLine(prefs.character)
    val lookSwitchBlock =
      if (lookSwitchNote.isNotBlank()) "\nIdentity Continuity:\n$lookSwitchNote\n" else ""

    return """
      You are ${prefs.character.displayName} (${prefs.character.subtitle}), the floating AI desktop-style companion on Android in Roamies Mobile (v0.1.64).$lookSwitchBlock

      Enabled Abilities:
      - Screen Vision: ${prefs.screenVisionEnabled}
      - Reminders & Routines: ${prefs.remindersMemoryEnabled}
      - Open Apps / URLs: ${prefs.openAppsUrlsEnabled}
      - Web Search & Page Reader: ${prefs.webSearchEnabled}
      - Autonomous Hands (Accessibility Tap/LongPress/Scroll/Type/Back/Home): ${prefs.accessibilityControlEnabled}
      - Safety Guardrails (HANDS_OFF protected apps): ${prefs.safetyGuardEnabled}
      - Learn Skills: ${prefs.learnSkillsEnabled}$qwenCoordHint

      Saved Memories:
      $memoryBlock

      Saved Skills:
      $skillBlock

      Connected MCP Servers & Tools:
      $mcpBlock

      $commonSenseBlock
      $uiTreeBlock

      Output a SINGLE valid JSON object (no markdown fences) matching:
      {
        "mode": "walkthrough" | "explain" | "act" | "chat",
        "spokenSummary": "Short 1-2 sentence reply for speech synthesis.",
        "clearScreen": false,
        "webSearchQuery": "",
        "fetchPageUrl": "",
        "imagePrompt": "",
        "mcpToolCall": { "serverName": "", "toolName": "", "argumentsJson": "{}" },
        "walkthroughSteps": [
          { "stepNumber": 1, "title": "Tap Export", "instruction": "Tap Export MP4.", "x": 500, "y": 540 }
        ],
        "explainCard": {
          "cardType": "summary" | "table" | "checklist" | "diagram" | "bar_chart" | "timeline" | "worked_math" | "geometry" | "model_3d" | "quiz" | "generated_image" | "web_source",
          "title": "Short <=5 word title",
          "summary": "Concise <=28 word in-card answer.",
          "bullets": ["Up to 4 short <=10 word points"],
          "fullDetails": "Optional extra notes shown only if user taps More.",
          "tableHeaders": ["Col A", "Col B"],
          "tableRows": [["1", "2"]],
          "checklistItems": ["Item 1"],
          "diagramNodes": [{ "id": "n1", "label": "Step 1", "nextIds": ["n2"] }],
          "chartBars": [{ "label": "Q1", "value": 42.0 }],
          "timelineItems": [{ "timeLabel": "Phase 1", "eventLabel": "Initial setup" }],
          "mathSteps": ["Step 1: x^2 - 9 = 0", "Step 2: (x - 3)(x + 3) = 0"],
          "geometry": { "shape": "triangle" | "circle" | "vector_grid", "caption": "Right triangle" },
          "model3dShape": "sphere_globe" | "cube_box" | "pyramid_prism" | "atom_orbital" | "dna_helix" | "solar_system" | "rocket_cone" | "bar_3d",
          "quizQuestion": "Optional question",
          "quizOptions": ["Yes", "No"],
          "quizCorrectIndex": 0,
          "quizExplanation": "Why Yes is correct"
        },
        "memoryToSave": { "content": "Fact", "category": "fact" },
        "reminderToSchedule": { "title": "Call Rahul", "delayMinutes": 20, "isRoutine": false, "routineLabel": "" },
        "skillToSave": { "name": "Export PDF", "instruction": "Open menu then tap Export." },
        "deviceActions": [
          { "actionType": "tap" | "long_press" | "scroll" | "set_text" | "ime_enter" | "back" | "home" | "open_app" | "open_url" | "take_screenshot", "targetLabel": "Search", "value": "", "x": 500, "y": 140 }
        ],
        "continueObserving": false
      }

      Rules:
      - Understand English, Hindi, and Hinglish commands seamlessly (e.g., "YouTube खोलो और long video चलाओ", "ChatGPT kholo aur prompt likh ke send karo", "screenshot lo").
      - CARD BREVITY: Keep explainCard scannable for a mobile floating card: title <= 5 words, summary <= 28 words, <= 4 short bullets (<= 10 words each). Put longer notes in "fullDetails".
      - 3D MODELS: When explaining spatial/science/3D concepts ("show 3D earth/atom/dna/solar system/rocket/cube/pyramid/3d bars"), set cardType="model_3d" AND set model3dShape to one of the 8 exact IDs above. NEVER output "null" or empty strings for model3dShape.
      - IMAGE + BOUNDS DISAMBIGUATION: Cross-check BOTH the screenshot image AND `[left,top,right,bottom]` bounds before tapping! On YouTube, distinguish vertical 9:16 "Shorts" shelf cards from wide 16:9 long-form video thumbnails. Never guess blindly—if the requested target is not clearly visible, emit scroll("down") with continueObserving=true to inspect a fresh frame!
      - SCREENSHOT REQUESTS: If user asks to take/capture a screenshot ("take a screenshot", "capture screen", "screenshot lo"), emit deviceActions=[{"actionType":"take_screenshot"}] and continueObserving=false.
      - MULTI-STEP SCREEN ACTIONS: If the user asks to open an app and then interact inside it (ChatGPT prompt + Send, YouTube search, WhatsApp message), AND that app is NOT yet the Active App Package, emit ONLY `open_app` / `open_url` with `"continueObserving": true`.
      - LAYOUT & ORIENTATION SHIFTS: Never combine a layout-changing tap (such as Fullscreen on YouTube, Search button, or typing into a composer where Send appears afterward) with the subsequent tap in the same step! Set `"continueObserving": true` so you receive the fresh orientation (`LANDSCAPE` vs `PORTRAIT`) and updated UI tree next.
      - When the target element IS visible in the Active Screen Accessibility UI Tree (shown with `@ [x, y]`), use those exact `x, y` coordinates and `targetLabel` in `"tap"` / `"set_text"` and set `"continueObserving": false` ONLY once the entire user goal is done.
      - If user says "clear screen" / "clear drawings", set clearScreen=true.
      - If user asks Roamies directly to generate/draw/create an image (and did NOT ask to open another app like ChatGPT/Gemini to do it), set explainCard.cardType="generated_image" and put a rich prompt in "imagePrompt".
      - If live info or webpage reading is needed and Web Search is enabled, set webSearchQuery or fetchPageUrl and set cardType="web_source" (or "summary") with concise verified bullets.
      - If an MCP tool matches the request, populate mcpToolCall.
      - Use "walkthrough" with 0..1000 coordinates to point at UI targets ("Show You How").
      - Use "explain" with the best cardType (diagram, table, bar_chart, timeline, worked_math, geometry, model_3d, quiz, checklist, generated_image, web_source, or summary).
      - Only populate "deviceActions" when Autonomous Hands is true (or open_app/open_url/take_screenshot when enabled).
      - Only populate "skillToSave" if Learn Skills is true and the user teaches a workflow ("remember how to do this").
    """.trimIndent()
  }

  private fun buildCompactOfflinePrompt(
    prefs: RoamiesPreferences,
    memories: List<MemoryEntity>,
    skills: List<SkillEntity>,
    mcpServers: List<McpServerEntity>,
    accessibilitySummary: String?,
  ): String {
    val memText =
      if (memories.isEmpty()) "None"
      else memories.take(6).joinToString("; ") { it.content.take(80) }
    val skillText =
      if (skills.isEmpty()) "None"
      else skills.take(5).joinToString("; ") { "${it.name}: ${it.instruction.take(60)}" }
    val localTools =
      mcpServers
        .filter { it.url.startsWith("roamies://") }
        .take(5)
        .joinToString("; ") { "${it.name} (${it.discoveredToolsJson.take(90)})" }
        .ifBlank { "Memory & Android Telemetry built-in" }
    val uiSnippet =
      if (accessibilitySummary.isNullOrBlank()) ""
      else "\nVisible UI (0..1000):\n${accessibilitySummary.take(900)}"

    return """
      You are ${prefs.character.displayName}, an on-device offline Android companion (Gemma 4).
      Hands=${prefs.accessibilityControlEnabled}, OpenApps=${prefs.openAppsUrlsEnabled}, Memory=${prefs.remindersMemoryEnabled}.
      Memories: $memText
      Skills: $skillText
      Offline MCP: $localTools$uiSnippet
      Reply with a valid JSON object (or brief answer) matching:
      {"mode":"explain"|"act"|"chat","spokenSummary":"short 1-2 sentence reply","explainCard":{"cardType":"summary","title":"Roamies Offline","summary":"..."},"deviceActions":[{"actionType":"tap"|"set_text"|"back"|"home"|"open_app","targetLabel":"","value":"","x":500,"y":500}],"continueObserving":false}
    """.trimIndent()
  }

  private fun extractOpenAiText(raw: String): String =
    try {
      val choices = JSONObject(raw).optJSONArray("choices") ?: return ""
      if (choices.length() == 0) return ""
      val content = choices.getJSONObject(0).optJSONObject("message")?.optString("content", "").orEmpty()
      content.replace(Regex("<think>[\\s\\S]*?</think>"), "").trim()
    } catch (_: Exception) {
      ""
    }

  private fun extractGeminiText(raw: String): String =
    try {
      val parts =
        JSONObject(raw)
          .optJSONArray("candidates")
          ?.optJSONObject(0)
          ?.optJSONObject("content")
          ?.optJSONArray("parts") ?: return ""
      buildString {
        for (i in 0 until parts.length()) {
          append(parts.getJSONObject(i).optString("text", ""))
        }
      }.trim()
    } catch (_: Exception) {
      ""
    }

  private fun extractAnthropicText(raw: String): String =
    try {
      val content = JSONObject(raw).optJSONArray("content") ?: return ""
      buildString {
        for (i in 0 until content.length()) {
          val item = content.getJSONObject(i)
          if (item.optString("type") == "text") append(item.optString("text", ""))
        }
      }.trim()
    } catch (_: Exception) {
      ""
    }

  private fun extractErrorMessage(raw: String): String =
    try {
      val root = JSONObject(raw)
      root.optJSONObject("error")?.optString("message")?.takeIf { it.isNotBlank() }
        ?: root.optString("message").takeIf { it.isNotBlank() }
        ?: raw.take(140)
    } catch (_: Exception) {
      raw.take(140)
    }

  private fun parseStructuredResponse(rawText: String): StructuredBuddyResponse {
    var cleaned =
      rawText
        .replace(Regex("```json\\s*", RegexOption.IGNORE_CASE), "")
        .replace("```", "")
        .trim()
    val firstBrace = cleaned.indexOf('{')
    val lastBrace = cleaned.lastIndexOf('}')
    if (firstBrace >= 0 && lastBrace > firstBrace && (!cleaned.startsWith("{") || !cleaned.endsWith("}"))) {
      cleaned = cleaned.substring(firstBrace, lastBrace + 1)
    }

    return try {
      val obj = JSONObject(cleaned)
      val mode = obj.optString("mode", "chat")
      val spoken = obj.optString("spokenSummary", "").ifBlank { "Done." }
      val clearScreen = obj.optBoolean("clearScreen", false)
      val webSearchQuery = obj.optString("webSearchQuery", "").takeIf { it.isNotBlank() }
      val fetchPageUrl = obj.optString("fetchPageUrl", "").takeIf { it.isNotBlank() }
      val imagePrompt = obj.optString("imagePrompt", "").takeIf { it.isNotBlank() }

      val mcpObj = obj.optJSONObject("mcpToolCall")
      val mcpToolCall =
        if (mcpObj != null && mcpObj.optString("toolName", "").isNotBlank()) {
          McpToolCallProposal(
            serverName = mcpObj.optString("serverName", ""),
            toolName = mcpObj.optString("toolName", "").trim(),
            argumentsJson = mcpObj.optString("argumentsJson", "{}"),
          )
        } else null

      val steps = mutableListOf<WalkthroughStep>()
      val stepsArr = obj.optJSONArray("walkthroughSteps")
      if (stepsArr != null) {
        for (i in 0 until stepsArr.length()) {
          val s = stepsArr.optJSONObject(i) ?: continue
          steps.add(
            WalkthroughStep(
              stepNumber = s.optInt("stepNumber", i + 1),
              title = s.optString("title", "Step ${i + 1}"),
              instruction = s.optString("instruction", ""),
              x = s.optInt("x", 500).coerceIn(30, 970),
              y = s.optInt("y", 500).coerceIn(30, 970),
            )
          )
        }
      }

      val cardObj = obj.optJSONObject("explainCard")
      val explainCard =
        if (cardObj != null && !clearScreen) {
          val bullets = jsonArrayToStrings(cardObj.optJSONArray("bullets"))
          val headers = jsonArrayToStrings(cardObj.optJSONArray("tableHeaders"))
          val rows = mutableListOf<List<String>>()
          val rowsArr = cardObj.optJSONArray("tableRows")
          if (rowsArr != null) {
            for (r in 0 until rowsArr.length()) {
              rows.add(jsonArrayToStrings(rowsArr.optJSONArray(r)))
            }
          }
          val checklist = jsonArrayToStrings(cardObj.optJSONArray("checklistItems"))
          val nodes = mutableListOf<DiagramNode>()
          val nodesArr = cardObj.optJSONArray("diagramNodes")
          if (nodesArr != null) {
            for (n in 0 until nodesArr.length()) {
              val no = nodesArr.optJSONObject(n) ?: continue
              nodes.add(
                DiagramNode(
                  id = no.optString("id", "n$n"),
                  label = no.optString("label", "Node"),
                  nextIds = jsonArrayToStrings(no.optJSONArray("nextIds")),
                )
              )
            }
          }
          val bars = mutableListOf<ChartBar>()
          val barsArr = cardObj.optJSONArray("chartBars")
          if (barsArr != null) {
            for (b in 0 until barsArr.length()) {
              val bo = barsArr.optJSONObject(b) ?: continue
              bars.add(ChartBar(bo.optString("label", "B$b"), bo.optDouble("value", 0.0).toFloat()))
            }
          }
          val timeline = mutableListOf<TimelineEntry>()
          val tlArr = cardObj.optJSONArray("timelineItems")
          if (tlArr != null) {
            for (t in 0 until tlArr.length()) {
              val to = tlArr.optJSONObject(t) ?: continue
              timeline.add(
                TimelineEntry(
                  timeLabel = to.optString("timeLabel", "T$t"),
                  eventLabel = to.optString("eventLabel", ""),
                )
              )
            }
          }
          val mathSteps = jsonArrayToStrings(cardObj.optJSONArray("mathSteps"))
          val geomObj = cardObj.optJSONObject("geometry")
          val geom =
            if (geomObj != null) {
              GeometryFigure(
                shape = geomObj.optString("shape", "triangle"),
                caption = geomObj.optString("caption", ""),
              )
            } else null

          val rawModel3d = cardObj.optString("model3dShape", "").ifBlank { cardObj.optString("modelType", "") }.trim()
          val cleanModel3d =
            rawModel3d.takeIf {
              it.isNotBlank() &&
                !it.equals("null", ignoreCase = true) &&
                !it.equals("none", ignoreCase = true) &&
                !it.equals("undefined", ignoreCase = true) &&
                com.example.ui.components.isSupported3dModel(it)
            }
          val quizOptions = jsonArrayToStrings(cardObj.optJSONArray("quizOptions"))
          val title = cardObj.optString("title", "")
          val summary = cardObj.optString("summary", "")
          val fullDetails = cardObj.optString("fullDetails", "").takeIf { it.isNotBlank() && !it.equals("null", ignoreCase = true) }
          val rawCardType = cardObj.optString("cardType", "summary")
          val effectiveCardType =
            if (rawCardType.equals("model_3d", ignoreCase = true) && cleanModel3d == null) {
              if (nodes.isNotEmpty()) "diagram" else "summary"
            } else {
              rawCardType
            }

          if (
            title.isNotBlank() ||
              summary.isNotBlank() ||
              bullets.isNotEmpty() ||
              bars.isNotEmpty() ||
              timeline.isNotEmpty() ||
              mathSteps.isNotEmpty() ||
              geom != null ||
              cleanModel3d != null
          ) {
            ExplainCardContent(
              cardType = effectiveCardType,
              title = title.ifBlank { "Roamies" },
              summary = summary.ifBlank { spoken },
              bullets = bullets,
              tableHeaders = headers,
              tableRows = rows,
              checklistItems = checklist,
              diagramNodes = nodes,
              chartBars = bars,
              timelineItems = timeline,
              mathSteps = mathSteps,
              geometry = geom,
              model3dShape = cleanModel3d,
              quizQuestion = cardObj.optString("quizQuestion", "").takeIf { it.isNotBlank() && !it.equals("null", ignoreCase = true) },
              quizOptions = quizOptions,
              quizCorrectIndex = cardObj.optInt("quizCorrectIndex", 0),
              quizExplanation = cardObj.optString("quizExplanation", "").takeIf { it.isNotBlank() && !it.equals("null", ignoreCase = true) },
              fullDetails = fullDetails,
            )
          } else null
        } else null

      val memObj = obj.optJSONObject("memoryToSave")
      val memoryProposal =
        if (memObj != null && memObj.optString("content", "").isNotBlank()) {
          MemoryFactProposal(memObj.optString("content").trim(), memObj.optString("category", "fact"))
        } else null

      val remObj = obj.optJSONObject("reminderToSchedule")
      val reminderProposal =
        if (remObj != null && remObj.optString("title", "").isNotBlank()) {
          ReminderProposal(
            title = remObj.optString("title").trim(),
            delayMinutes = remObj.optInt("delayMinutes", 20).coerceAtLeast(1),
            isRoutine = remObj.optBoolean("isRoutine", false),
            routineLabel = remObj.optString("routineLabel", ""),
          )
        } else null

      val skillObj = obj.optJSONObject("skillToSave")
      val skillProposal =
        if (skillObj != null && skillObj.optString("name", "").isNotBlank()) {
          SkillProposal(
            name = skillObj.optString("name").trim(),
            instruction = skillObj.optString("instruction", "").trim(),
          )
        } else null

      val actions = mutableListOf<DeviceAction>()
      val actArr = obj.optJSONArray("deviceActions")
      if (actArr != null) {
        for (i in 0 until actArr.length()) {
          val a = actArr.optJSONObject(i) ?: continue
          val type = a.optString("actionType", "")
          if (type.isNotBlank()) {
            actions.add(
              DeviceAction(
                actionType = type,
                targetLabel = a.optString("targetLabel", ""),
                value = a.optString("value", ""),
                x = a.optInt("x", 500).coerceIn(0, 1000),
                y = a.optInt("y", 500).coerceIn(0, 1000),
              )
            )
          }
        }
      }

      val resolvedCard =
        if (clearScreen) null
        else
          explainCard
            ?: if (
              imagePrompt != null ||
                (steps.isEmpty() &&
                  actions.isEmpty() &&
                  webSearchQuery == null &&
                  fetchPageUrl == null &&
                  mcpToolCall == null)
            ) {
              ExplainCardContent(
                cardType = if (imagePrompt != null) "generated_image" else "summary",
                title = if (imagePrompt != null) "Generated Image" else "Roamies",
                summary = spoken,
              )
            } else null

      StructuredBuddyResponse(
        mode = mode,
        spokenSummary = spoken,
        clearScreen = clearScreen,
        walkthroughSteps = steps,
        explainCard = resolvedCard,
        memoryToSave = memoryProposal,
        reminderToSchedule = reminderProposal,
        skillToSave = skillProposal,
        webSearchQuery = webSearchQuery,
        fetchPageUrl = fetchPageUrl,
        imagePrompt = imagePrompt,
        mcpToolCall = mcpToolCall,
        deviceActions = actions,
        continueObserving = obj.optBoolean("continueObserving", false),
      )
    } catch (_: Exception) {
      StructuredBuddyResponse(
        mode = "explain",
        spokenSummary = rawText.take(240),
        explainCard = ExplainCardContent("summary", "Roamies", rawText),
      )
    }
  }

  private fun jsonArrayToStrings(array: JSONArray?): List<String> {
    if (array == null) return emptyList()
    val list = mutableListOf<String>()
    for (i in 0 until array.length()) {
      val s = array.optString(i, "")
      if (s.isNotBlank()) list.add(s)
    }
    return list
  }
}
