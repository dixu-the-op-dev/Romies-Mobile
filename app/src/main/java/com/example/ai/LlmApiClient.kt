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
import com.example.data.model.SkillProposal
import com.example.data.model.StructuredBuddyResponse
import com.example.data.model.TimelineEntry
import com.example.data.model.WalkthroughStep
import java.io.IOException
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
  ): Result<StructuredBuddyResponse> =
    withContext(Dispatchers.IO) {
      val provider = preferences.llmProvider
      val trimmedKey = apiKey.trim()
      if (trimmedKey.isBlank() && provider != LlmProvider.CUSTOM && provider != LlmProvider.GEMMA_ON_DEVICE) {
        return@withContext Result.failure(
          IllegalStateException(
            "${provider.displayName} API key is missing. Add it in the Model page."
          )
        )
      }

      if (provider == LlmProvider.GEMMA_ON_DEVICE) {
        val engine =
          offlineGemmaEngine
            ?: return@withContext Result.failure(IllegalStateException("Offline Gemma engine unavailable."))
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
        return@withContext engine
          .generateOffline(
            modelId = preferences.modelId,
            systemPrompt = offlineSystem,
            userPrompt = promptWithContext,
          )
          .map { raw -> parseStructuredResponse(raw) }
      }

      val systemPrompt =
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
      val effectivePrompt =
        if (toolObservation.isNullOrBlank()) userPrompt
        else "$userPrompt\n\n[Live Tool / Web / MCP Observation]\n$toolObservation\nNow synthesize the final answer concisely and return valid JSON."
      val hasImage = screenshotJpegBytes != null && screenshotJpegBytes.isNotEmpty()

      return@withContext when (provider) {
        LlmProvider.GEMMA_ON_DEVICE ->
          Result.failure(IllegalStateException("Handled offline above."))
        LlmProvider.GEMINI ->
          callGeminiGenerate(
            apiKey = trimmedKey,
            modelId = preferences.modelId,
            systemPrompt = systemPrompt,
            recentMessages = recentMessages,
            userPrompt = effectivePrompt,
            screenshotJpegBytes = if (hasImage) screenshotJpegBytes else null,
          )
        LlmProvider.ANTHROPIC ->
          callAnthropicMessages(
            apiKey = trimmedKey,
            modelId = preferences.modelId,
            systemPrompt = systemPrompt,
            recentMessages = recentMessages,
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
          val activeModel =
            if (
              provider == LlmProvider.GROQ &&
                hasImage &&
                !preferences.modelId.contains("scout", ignoreCase = true) &&
                !preferences.modelId.contains("qwen", ignoreCase = true)
            ) {
              "meta-llama/llama-4-scout-17b-16e-instruct"
            } else preferences.modelId

          callOpenAiCompatible(
            provider = provider,
            baseUrl = base,
            apiKey = trimmedKey,
            modelId = activeModel,
            systemPrompt = systemPrompt,
            recentMessages = recentMessages,
            userPrompt = effectivePrompt,
            screenshotJpegBytes = if (hasImage) screenshotJpegBytes else null,
          )
        }
      }
    }

  private fun testOpenAiCompatible(
    provider: LlmProvider,
    baseUrl: String,
    apiKey: String,
    modelId: String,
  ): Result<String> {
    val body =
      JSONObject().apply {
        put("model", modelId)
        put(
          "messages",
          JSONArray().put(
            JSONObject().apply {
              put("role", "user")
              put("content", "Reply with OK.")
            }
          ),
        )
        put("max_tokens", 12)
      }
    val builder =
      Request.Builder()
        .url("$baseUrl/chat/completions")
        .post(body.toString().toRequestBody(jsonMediaType))
    if (apiKey.isNotBlank()) {
      builder.addHeader("Authorization", "Bearer $apiKey")
    }
    return executeAndParseTest(builder.build(), provider.displayName, modelId) { raw ->
      extractOpenAiText(raw)
    }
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
    provider: LlmProvider,
    baseUrl: String,
    apiKey: String,
    modelId: String,
    systemPrompt: String,
    recentMessages: List<ChatMessageEntity>,
    userPrompt: String,
    screenshotJpegBytes: ByteArray?,
  ): Result<StructuredBuddyResponse> {
    val messagesArray =
      JSONArray().apply {
        put(
          JSONObject().apply {
            put("role", "system")
            put("content", systemPrompt)
          }
        )
        recentMessages.takeLast(6).forEach { msg ->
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

    val payload =
      JSONObject().apply {
        put("model", modelId)
        put("messages", messagesArray)
        put("temperature", 0.35)
        put("max_tokens", 1300)
        if (provider != LlmProvider.CUSTOM) {
          put("response_format", JSONObject().put("type", "json_object"))
        }
      }

    val builder =
      Request.Builder()
        .url("$baseUrl/chat/completions")
        .post(payload.toString().toRequestBody(jsonMediaType))
    if (apiKey.isNotBlank()) {
      builder.addHeader("Authorization", "Bearer $apiKey")
    }

    return try {
      httpClient.newCall(builder.build()).execute().use { resp ->
        val raw = resp.body?.string().orEmpty()
        if (!resp.isSuccessful) {
          return Result.failure(
            IllegalStateException("${provider.displayName} (${resp.code}): ${extractErrorMessage(raw)}")
          )
        }
        val text = extractOpenAiText(raw)
        if (text.isBlank()) Result.failure(IllegalStateException("${provider.displayName} returned empty."))
        else Result.success(parseStructuredResponse(text))
      }
    } catch (e: IOException) {
      Result.failure(IOException("${provider.displayName} network error: ${e.message ?: "Timed out"}"))
    } catch (e: Exception) {
      Result.failure(e)
    }
  }

  private fun callGeminiGenerate(
    apiKey: String,
    modelId: String,
    systemPrompt: String,
    recentMessages: List<ChatMessageEntity>,
    userPrompt: String,
    screenshotJpegBytes: ByteArray?,
  ): Result<StructuredBuddyResponse> {
    val contents = JSONArray()
    recentMessages.takeLast(6).forEach { msg ->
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

    return """
      You are ${prefs.character.displayName} (${prefs.character.subtitle}), the floating AI desktop-style companion on Android in Roamies Mobile (v0.1.63).

      Enabled Abilities:
      - Screen Vision: ${prefs.screenVisionEnabled}
      - Reminders & Routines: ${prefs.remindersMemoryEnabled}
      - Open Apps / URLs: ${prefs.openAppsUrlsEnabled}
      - Web Search & Page Reader: ${prefs.webSearchEnabled}
      - Autonomous Hands (Accessibility Tap/LongPress/Scroll/Type/Back/Home): ${prefs.accessibilityControlEnabled}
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
          "cardType": "summary" | "table" | "checklist" | "diagram" | "bar_chart" | "timeline" | "worked_math" | "geometry" | "model_3d" | "quiz" | "generated_image",
          "title": "Card Title",
          "summary": "Clear explanation.",
          "bullets": ["Point 1"],
          "tableHeaders": ["Col A", "Col B"],
          "tableRows": [["1", "2"]],
          "checklistItems": ["Item 1"],
          "diagramNodes": [{ "id": "n1", "label": "Step 1", "nextIds": ["n2"] }],
          "chartBars": [{ "label": "Q1", "value": 42.0 }],
          "timelineItems": [{ "timeLabel": "Phase 1", "eventLabel": "Initial setup" }],
          "mathSteps": ["Step 1: x^2 - 9 = 0", "Step 2: (x - 3)(x + 3) = 0"],
          "geometry": { "shape": "triangle" | "circle" | "vector_grid", "caption": "Right triangle" },
          "model3dShape": "cube" | "pyramid" | "sphere",
          "quizQuestion": "Optional question",
          "quizOptions": ["Yes", "No"],
          "quizCorrectIndex": 0,
          "quizExplanation": "Why Yes is correct"
        },
        "memoryToSave": { "content": "Fact", "category": "fact" },
        "reminderToSchedule": { "title": "Call Rahul", "delayMinutes": 20, "isRoutine": false, "routineLabel": "" },
        "skillToSave": { "name": "Export PDF", "instruction": "Open menu then tap Export." },
        "deviceActions": [
          { "actionType": "tap" | "long_press" | "scroll" | "set_text" | "ime_enter" | "back" | "home" | "open_app" | "open_url", "targetLabel": "Search", "value": "", "x": 500, "y": 140 }
        ],
        "continueObserving": false
      }

      Rules:
      - Understand English, Hindi, and Hinglish commands seamlessly (e.g., "YouTube खोलो और पहली वीडियो चलाओ/टैप करो", "ChatGPT kholo aur prompt likh ke send karo").
      - MULTI-STEP SCREEN ACTIONS: If the user asks to open an app and then interact inside it (ChatGPT prompt + Send, YouTube search, WhatsApp message), AND that app is NOT yet the Active App Package, emit ONLY `open_app` / `open_url` with `"continueObserving": true`.
      - LAYOUT & ORIENTATION SHIFTS: Never combine a layout-changing tap (such as Fullscreen on YouTube, Search button, or typing into a composer where Send appears afterward) with the subsequent tap in the same step! Set `"continueObserving": true` so you receive the fresh orientation (`LANDSCAPE` vs `PORTRAIT`) and updated UI tree next.
      - When the target element IS visible in the Active Screen Accessibility UI Tree (shown with `@ [x, y]`), use those exact `x, y` coordinates and `targetLabel` in `"tap"` / `"set_text"` and set `"continueObserving": false` ONLY once the entire user goal is done.
      - If user says "clear screen" / "clear drawings", set clearScreen=true.
      - If user asks Roamies directly to generate/draw/create an image (and did NOT ask to open another app like ChatGPT/Gemini to do it), set explainCard.cardType="generated_image" and put a rich prompt in "imagePrompt".
      - If live info or webpage reading is needed and Web Search is enabled, set webSearchQuery or fetchPageUrl.
      - If an MCP tool matches the request, populate mcpToolCall.
      - Use "walkthrough" with 0..1000 coordinates to point at UI targets ("Show You How").
      - Use "explain" with the best cardType (diagram, table, bar_chart, timeline, worked_math, geometry, model_3d, quiz, checklist, generated_image, or summary).
      - Only populate "deviceActions" when Autonomous Hands is true (or open_app/open_url if Open Apps is enabled).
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

          val model3d = cardObj.optString("model3dShape", "").takeIf { it.isNotBlank() }
          val quizOptions = jsonArrayToStrings(cardObj.optJSONArray("quizOptions"))
          val title = cardObj.optString("title", "")
          val summary = cardObj.optString("summary", "")

          if (
            title.isNotBlank() ||
              summary.isNotBlank() ||
              bullets.isNotEmpty() ||
              bars.isNotEmpty() ||
              timeline.isNotEmpty() ||
              mathSteps.isNotEmpty() ||
              geom != null ||
              model3d != null
          ) {
            ExplainCardContent(
              cardType = cardObj.optString("cardType", "summary"),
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
              model3dShape = model3d,
              quizQuestion = cardObj.optString("quizQuestion", "").takeIf { it.isNotBlank() },
              quizOptions = quizOptions,
              quizCorrectIndex = cardObj.optInt("quizCorrectIndex", 0),
              quizExplanation = cardObj.optString("quizExplanation", "").takeIf { it.isNotBlank() },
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
