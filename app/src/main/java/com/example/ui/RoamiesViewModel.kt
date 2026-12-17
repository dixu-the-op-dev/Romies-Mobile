package com.example.ui

import android.Manifest
import android.app.Application
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.view.accessibility.AccessibilityManager
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.RoamiesApplication
import com.example.ai.McpConnectorPreset
import com.example.ai.OfflineGemmaVariant
import com.example.ai.OfflineModelStatus
import com.example.data.RuntimeOverlayBus
import com.example.data.local.ApiKeyState
import com.example.data.local.ChatMessageEntity
import com.example.data.local.McpServerEntity
import com.example.data.local.MemoryEntity
import com.example.data.local.ReminderEntity
import com.example.data.local.RoamiesPreferences
import com.example.data.local.SkillEntity
import android.util.Base64
import com.example.data.model.BuddySize
import com.example.data.model.CompanionCharacter
import com.example.data.model.ExplainCardContent
import com.example.data.model.GeminiTtsVoice
import com.example.data.model.GyroscopicMode
import com.example.data.model.LlmProvider
import com.example.data.model.OverlayRuntimeState
import com.example.data.model.SpeechInputMode
import com.example.data.model.StructuredBuddyResponse
import com.example.data.model.ThemeMode
import com.example.data.model.VoiceOutputMode
import com.example.service.MediaProjectionPromptActivity
import com.example.service.RoamiesA11yBridge
import com.example.service.RoamiesAccessibilityService
import com.example.service.RoamiesOverlayService
import java.util.Calendar
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject

data class PermissionStatus(
  val overlayGranted: Boolean = false,
  val micGranted: Boolean = false,
  val notificationsGranted: Boolean = false,
  val screenVisionActive: Boolean = false,
  val accessibilityConnected: Boolean = false,
  val accessibilityMalfunctioning: Boolean = false,
)

sealed interface ConnectionTestState {
  data object Idle : ConnectionTestState
  data object Testing : ConnectionTestState
  data class Success(val message: String) : ConnectionTestState
  data class Error(val message: String) : ConnectionTestState
}

class RoamiesViewModel(application: Application) : AndroidViewModel(application) {
  private val app = application as RoamiesApplication
  private val repo = app.repository

  val preferences: StateFlow<RoamiesPreferences> =
    repo.preferencesFlow.stateIn(
      viewModelScope,
      SharingStarted.WhileSubscribed(5000),
      RoamiesPreferences(),
    )

  val apiKeys: StateFlow<ApiKeyState> = repo.secureKeyStore.keyState
  val memories: StateFlow<List<MemoryEntity>> =
    repo.memoriesFlow.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
  val reminders: StateFlow<List<ReminderEntity>> =
    repo.remindersFlow.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
  val skills: StateFlow<List<SkillEntity>> =
    repo.skillsFlow.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
  val mcpServers: StateFlow<List<McpServerEntity>> =
    repo.mcpServersFlow.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
  val recentChats: StateFlow<List<ChatMessageEntity>> =
    repo.recentChatFlow.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

  val overlayState: StateFlow<OverlayRuntimeState> = RuntimeOverlayBus.overlayState
  val audioAmplitude: StateFlow<Float> = RuntimeOverlayBus.audioAmplitude
  val gyroLevel: StateFlow<Float> = RuntimeOverlayBus.gyroLevel
  val wakeWordActive: StateFlow<Boolean> = RuntimeOverlayBus.wakeWordActive
  val latestResponse: StateFlow<StructuredBuddyResponse?> = RuntimeOverlayBus.latestResponse

  private val _permissions = MutableStateFlow(readPermissions(app))
  val permissions: StateFlow<PermissionStatus> = _permissions.asStateFlow()

  private val _modelTestState = MutableStateFlow<ConnectionTestState>(ConnectionTestState.Idle)
  val modelTestState: StateFlow<ConnectionTestState> = _modelTestState.asStateFlow()

  private val _geminiSpeechTestState =
    MutableStateFlow<ConnectionTestState>(ConnectionTestState.Idle)
  val geminiSpeechTestState: StateFlow<ConnectionTestState> = _geminiSpeechTestState.asStateFlow()

  private val _geminiImageTestState =
    MutableStateFlow<ConnectionTestState>(ConnectionTestState.Idle)
  val geminiImageTestState: StateFlow<ConnectionTestState> = _geminiImageTestState.asStateFlow()

  private val _isAskingInApp = MutableStateFlow(false)
  val isAskingInApp: StateFlow<Boolean> = _isAskingInApp.asStateFlow()

  private val _isDiscoveringMcp = MutableStateFlow(false)
  val isDiscoveringMcp: StateFlow<Boolean> = _isDiscoveringMcp.asStateFlow()

  val offlineModelStatus: StateFlow<OfflineModelStatus> = app.offlineGemmaEngine.status

  private val _uiNotice = MutableStateFlow<String?>(null)
  val uiNotice: StateFlow<String?> = _uiNotice.asStateFlow()

  private val accessibilityManager =
    app.getSystemService(Context.ACCESSIBILITY_SERVICE) as? AccessibilityManager

  private val a11yStateListener =
    AccessibilityManager.AccessibilityStateChangeListener { refreshPermissions() }

  private val a11yBroadcastReceiver =
    object : BroadcastReceiver() {
      override fun onReceive(context: Context?, intent: Intent?) {
        refreshPermissions()
      }
    }

  init {
    viewModelScope.launch {
      RuntimeOverlayBus.hasScreenVisionGrant.collect { refreshPermissions() }
    }
    viewModelScope.launch {
      RuntimeOverlayBus.accessibilityConnected.collect { refreshPermissions() }
    }
    runCatching { accessibilityManager?.addAccessibilityStateChangeListener(a11yStateListener) }
    runCatching {
      ContextCompat.registerReceiver(
        app,
        a11yBroadcastReceiver,
        IntentFilter(RoamiesAccessibilityService.ACTION_A11Y_STATE_CHANGED),
        ContextCompat.RECEIVER_NOT_EXPORTED,
      )
    }
  }

  override fun onCleared() {
    super.onCleared()
    runCatching { accessibilityManager?.removeAccessibilityStateChangeListener(a11yStateListener) }
    runCatching { app.unregisterReceiver(a11yBroadcastReceiver) }
  }

  fun refreshPermissions() {
    _permissions.value = readPermissions(app)
  }

  private fun readPermissions(context: Context): PermissionStatus {
    val overlayOk = Settings.canDrawOverlays(context)
    val micOk =
      ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
        PackageManager.PERMISSION_GRANTED
    val notifOk =
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
          PackageManager.PERMISSION_GRANTED
      } else true
    val visionOk = RuntimeOverlayBus.hasScreenVisionGrant.value
    val a11yHealth = RoamiesA11yBridge.checkHealth(context)
    val a11yOk = a11yHealth.connected || RuntimeOverlayBus.accessibilityConnected.value
    RuntimeOverlayBus.setAccessibilityConnected(a11yOk)

    return PermissionStatus(
      overlayGranted = overlayOk,
      micGranted = micOk,
      notificationsGranted = notifOk,
      screenVisionActive = visionOk,
      accessibilityConnected = a11yOk,
      accessibilityMalfunctioning = a11yHealth.isMalfunctioning,
    )
  }

  fun clearNotice() {
    _uiNotice.value = null
  }

  fun saveProviderKey(provider: LlmProvider, key: String) {
    repo.secureKeyStore.saveProviderKey(provider, key)
    _modelTestState.value = ConnectionTestState.Idle
    _uiNotice.value =
      if (provider == LlmProvider.GEMMA_ON_DEVICE) "Hugging Face token saved securely."
      else "${provider.displayName} API key saved securely."
  }

  fun downloadOfflineModel(variant: OfflineGemmaVariant, hfToken: String) {
    val cleanToken = hfToken.trim()
    if (cleanToken.isNotEmpty()) {
      repo.secureKeyStore.saveHuggingFaceToken(cleanToken)
    }
    viewModelScope.launch {
      _modelTestState.value = ConnectionTestState.Idle
      val effectiveToken = cleanToken.ifBlank { repo.secureKeyStore.getHuggingFaceToken() }
      val result = app.offlineGemmaEngine.downloadModel(variant, effectiveToken)
      result.fold(
        onSuccess = { file ->
          repo.preferencesRepository.setLlmProvider(LlmProvider.GEMMA_ON_DEVICE)
          repo.preferencesRepository.setModelId(variant.id)
          _uiNotice.value = "${variant.displayName} ready offline (${file.length() / (1024 * 1024)} MB)."
        },
        onFailure = { err ->
          _uiNotice.value = err.message ?: "Offline download failed."
        },
      )
    }
  }

  fun importOfflineModel(uri: Uri, variant: OfflineGemmaVariant) {
    viewModelScope.launch {
      _modelTestState.value = ConnectionTestState.Idle
      app.offlineGemmaEngine.importLocalModelUri(uri, variant).fold(
        onSuccess = { file ->
          repo.preferencesRepository.setLlmProvider(LlmProvider.GEMMA_ON_DEVICE)
          repo.preferencesRepository.setModelId(variant.id)
          _uiNotice.value = "Imported ${variant.fileName} (${file.length() / (1024 * 1024)} MB) for offline use."
        },
        onFailure = { err ->
          _uiNotice.value = err.message ?: "Failed to import .litertlm model."
        },
      )
    }
  }

  fun deleteOfflineModel(variant: OfflineGemmaVariant) {
    viewModelScope.launch {
      app.offlineGemmaEngine.deleteModel(variant)
      _uiNotice.value = "Removed ${variant.fileName} from device storage."
    }
  }

  fun saveGeminiSpeechKey(key: String) {
    repo.secureKeyStore.saveGeminiApiKey(key)
    _geminiSpeechTestState.value = ConnectionTestState.Idle
    _uiNotice.value = "Gemini Speech API key saved securely."
  }

  fun saveFishAudioCredentials(apiKey: String, referenceId: String) {
    repo.secureKeyStore.saveFishAudioCredentials(apiKey, referenceId)
    _uiNotice.value = "Fish Audio credentials saved securely."
  }

  fun testModelConnection(
    provider: LlmProvider,
    keyInput: String,
    modelId: String,
    customBaseUrl: String,
  ) {
    viewModelScope.launch {
      val trimmed = keyInput.trim()
      if (trimmed.isNotEmpty()) {
        repo.secureKeyStore.saveProviderKey(provider, trimmed)
      }
      if (modelId.isNotBlank()) {
        repo.preferencesRepository.setModelId(modelId)
      }
      if (provider == LlmProvider.CUSTOM && customBaseUrl.isNotBlank()) {
        repo.preferencesRepository.setCustomBaseUrl(customBaseUrl)
      }
      val activeKey = repo.secureKeyStore.getKeyForProvider(provider)
      _modelTestState.value = ConnectionTestState.Testing
      val result =
        app.llmApiClient.testConnection(
          provider = provider,
          apiKey = activeKey,
          modelId = modelId.ifBlank { provider.defaultModel },
          customBaseUrl = customBaseUrl.ifBlank { LlmProvider.CUSTOM.defaultBaseUrl },
        )
      _modelTestState.value =
        result.fold(
          onSuccess = { msg -> ConnectionTestState.Success(msg) },
          onFailure = { err ->
            ConnectionTestState.Error(err.message ?: "${provider.displayName} connection failed.")
          },
        )
    }
  }

  fun testGeminiSpeechConnection(keyInput: String) {
    viewModelScope.launch {
      val trimmed = keyInput.trim()
      if (trimmed.isNotEmpty()) {
        repo.secureKeyStore.saveGeminiApiKey(trimmed)
      }
      val activeKey = repo.secureKeyStore.getGeminiApiKey()
      _geminiSpeechTestState.value = ConnectionTestState.Testing
      val voiceName = preferences.value.geminiTtsVoice.voiceName
      val result = app.geminiApiClient.testSpeechConnection(activeKey, voiceName)
      _geminiSpeechTestState.value =
        result.fold(
          onSuccess = { msg -> ConnectionTestState.Success(msg) },
          onFailure = { err ->
            ConnectionTestState.Error(err.message ?: "Gemini speech test failed.")
          },
        )
    }
  }

  fun testGeminiImageConnection(keyInput: String) {
    viewModelScope.launch {
      val trimmed = keyInput.trim()
      if (trimmed.isNotEmpty()) {
        repo.secureKeyStore.saveGeminiApiKey(trimmed)
      }
      val activeKey = repo.secureKeyStore.getGeminiApiKey()
      _geminiImageTestState.value = ConnectionTestState.Testing
      val result = app.geminiApiClient.testImageConnection(activeKey)
      _geminiImageTestState.value =
        result.fold(
          onSuccess = { msg -> ConnectionTestState.Success(msg) },
          onFailure = { err ->
            ConnectionTestState.Error(err.message ?: "Gemini image test failed.")
          },
        )
    }
  }

  fun summonOrToggleBuddy(): Boolean {
    refreshPermissions()
    if (!Settings.canDrawOverlays(app)) {
      _uiNotice.value = "Grant 'Display over other apps' first."
      return false
    }
    val state = overlayState.value
    val intent = Intent(app, RoamiesOverlayService::class.java)
    when (state) {
      OverlayRuntimeState.OFF -> ContextCompat.startForegroundService(app, intent)
      OverlayRuntimeState.SNOOZED -> {
        intent.action = RoamiesOverlayService.ACTION_WAKE_BUDDY
        app.startService(intent)
      }
      else -> {
        intent.action = RoamiesOverlayService.ACTION_STOP_OVERLAY
        app.startService(intent)
      }
    }
    return true
  }

  fun snoozeBuddy5Min() {
    if (overlayState.value == OverlayRuntimeState.OFF) return
    val intent =
      Intent(app, RoamiesOverlayService::class.java).apply {
        action = RoamiesOverlayService.ACTION_SNOOZE_BUDDY
      }
    app.startService(intent)
  }

  fun clearScreenDrawings() {
    RuntimeOverlayBus.clearAllDrawings()
    if (overlayState.value != OverlayRuntimeState.OFF) {
      app.startService(
        Intent(app, RoamiesOverlayService::class.java).apply {
          action = RoamiesOverlayService.ACTION_CLEAR_SCREEN
        }
      )
    }
  }

  fun requestScreenVisionFromApp() {
    if (!Settings.canDrawOverlays(app)) {
      _uiNotice.value = "Grant 'Display over other apps' and summon the buddy first."
      return
    }
    if (overlayState.value == OverlayRuntimeState.OFF) {
      ContextCompat.startForegroundService(app, Intent(app, RoamiesOverlayService::class.java))
    }
    val promptIntent =
      Intent(app, MediaProjectionPromptActivity::class.java).apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
      }
    app.startActivity(promptIntent)
  }

  fun askInApp(prompt: String) {
    val clean = prompt.trim()
    if (clean.isEmpty()) return
    val prefs = preferences.value
    val providerKey = repo.secureKeyStore.getKeyForProvider(prefs.llmProvider)
    if (providerKey.isBlank() && prefs.llmProvider != LlmProvider.CUSTOM && prefs.llmProvider != LlmProvider.GEMMA_ON_DEVICE) {
      _uiNotice.value = "Add your ${prefs.llmProvider.displayName} API key in the Model section."
      return
    }
    viewModelScope.launch {
      _isAskingInApp.value = true
      val mems = repo.getMemoriesSnapshot()
      val activeSkills = if (prefs.learnSkillsEnabled) repo.getSkillsSnapshot() else emptyList()
      val enabledMcp = repo.getEnabledMcpServersSnapshot()
      val hist = recentChats.value.reversed()
      repo.addChatMessage("user", clean, hadScreenshot = false)

      val firstRes =
        app.llmApiClient.askRoamies(
          apiKey = providerKey,
          userPrompt = clean,
          preferences = prefs,
          memories = mems,
          skills = activeSkills,
          mcpServers = enabledMcp,
          recentMessages = hist,
        )

      firstRes.fold(
        onSuccess = { firstResp ->
          val toolObs = buildToolObservation(firstResp, prefs, enabledMcp)
          val finalRes =
            if (toolObs != null) {
              app.llmApiClient.askRoamies(
                apiKey = providerKey,
                userPrompt = clean,
                preferences = prefs,
                memories = mems,
                skills = activeSkills,
                mcpServers = enabledMcp,
                recentMessages = hist,
                toolObservation = toolObs,
              )
            } else Result.success(firstResp)

          val finalStructured = finalRes.getOrDefault(firstResp)
          val imgPrompt = finalStructured.imagePrompt?.trim().orEmpty()
          val enriched =
            if (imgPrompt.isNotBlank()) {
              val geminiKey = repo.secureKeyStore.getGeminiApiKey()
              app.geminiApiClient.generateImage(geminiKey, imgPrompt).fold(
                onSuccess = { gen ->
                  val b64 = Base64.encodeToString(gen.imageBytes, Base64.NO_WRAP)
                  val baseCard =
                    finalStructured.explainCard
                      ?: ExplainCardContent(
                        cardType = "generated_image",
                        title = "Generated Image",
                        summary = finalStructured.spokenSummary,
                      )
                  finalStructured.copy(
                    explainCard =
                      baseCard.copy(
                        cardType = "generated_image",
                        generatedImageBase64 = b64,
                        generatedImageMimeType = gen.mimeType,
                      )
                  )
                },
                onFailure = { err ->
                  _uiNotice.value = err.message ?: "Gemini image generation failed."
                  finalStructured
                },
              )
            } else finalStructured

          _isAskingInApp.value = false
          handleInAppResponse(enriched, prefs)
        },
        onFailure = { err ->
          _isAskingInApp.value = false
          _uiNotice.value = err.message ?: "${prefs.llmProvider.displayName} request failed."
        },
      )
    }
  }

  private suspend fun buildToolObservation(
    resp: StructuredBuddyResponse,
    prefs: RoamiesPreferences,
    enabledMcp: List<McpServerEntity>,
  ): String? {
    val parts = mutableListOf<String>()
    if (prefs.webSearchEnabled && !resp.webSearchQuery.isNullOrBlank()) {
      app.mcpAndWebEngine.searchWeb(resp.webSearchQuery).onSuccess {
        parts.add("Web Search (${resp.webSearchQuery}):\n$it")
      }
    }
    if (prefs.webSearchEnabled && !resp.fetchPageUrl.isNullOrBlank()) {
      app.mcpAndWebEngine.fetchWebPageText(resp.fetchPageUrl).onSuccess {
        parts.add("Webpage Content (${resp.fetchPageUrl}):\n$it")
      }
    }
    val call = resp.mcpToolCall
    if (call != null && enabledMcp.isNotEmpty()) {
      val srv =
        enabledMcp.firstOrNull {
          it.name.equals(call.serverName, ignoreCase = true) ||
            it.discoveredToolsJson.contains(call.toolName, ignoreCase = true)
        } ?: enabledMcp.first()
      app.mcpAndWebEngine
        .callMcpTool(
          serverUrl = srv.url,
          apiKey = srv.apiKey,
          toolName = call.toolName,
          argumentsJson = call.argumentsJson,
          context = app,
          repository = repo,
        )
        .onSuccess { parts.add("MCP ${srv.name}.${call.toolName}:\n$it") }
        .onFailure { parts.add("MCP error: ${it.message}") }
    }
    return if (parts.isEmpty()) null else parts.joinToString("\n\n")
  }

  private suspend fun handleInAppResponse(
    structured: StructuredBuddyResponse,
    prefs: RoamiesPreferences,
  ) {
    repo.addChatMessage("assistant", structured.spokenSummary, responseMode = structured.mode)
    if (prefs.remindersMemoryEnabled) {
      structured.memoryToSave?.let { repo.addMemory(it.content, it.category) }
      structured.reminderToSchedule?.let { rem ->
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
        val id = repo.addReminder(entity)
        app.reminderScheduler.scheduleReminder(entity.copy(id = id))
      }
    }
    if (prefs.learnSkillsEnabled) {
      structured.skillToSave?.let { repo.addSkill(it.name, it.instruction) }
    }
    RuntimeOverlayBus.publishResponse(structured)
    app.voiceController.speak(
      text = structured.spokenSummary,
      mode = prefs.voiceOutputMode,
      character = prefs.character,
      geminiApiKey = repo.secureKeyStore.getGeminiApiKey(),
      geminiTtsVoice = prefs.geminiTtsVoice,
      fishApiKey = repo.secureKeyStore.getFishAudioApiKey(),
      fishReferenceId = repo.secureKeyStore.getFishAudioReferenceId(),
      onFallbackNotice = { _uiNotice.value = it },
    )
  }

  fun addAndDiscoverMcpServer(name: String, url: String, apiKey: String) {
    val cleanName = name.trim()
    val cleanUrl = url.trim()
    if (cleanName.isEmpty() || cleanUrl.isEmpty()) {
      _uiNotice.value = "Enter both an MCP server name and URL."
      return
    }
    viewModelScope.launch {
      _isDiscoveringMcp.value = true
      val res = app.mcpAndWebEngine.discoverMcpTools(cleanUrl, apiKey.trim())
      _isDiscoveringMcp.value = false
      res.fold(
        onSuccess = { tools ->
          val arr = JSONArray()
          tools.forEach { t ->
            arr.put(JSONObject().put("name", t.name).put("description", t.description))
          }
          repo.addMcpServer(cleanName, cleanUrl, apiKey.trim(), arr.toString())
          _uiNotice.value = "Connected $cleanName • Discovered ${tools.size} tool(s)."
        },
        onFailure = { err ->
          repo.addMcpServer(cleanName, cleanUrl, apiKey.trim(), "[]")
          _uiNotice.value = "Saved $cleanName (tool discovery note: ${err.message})."
        },
      )
    }
  }

  fun connectPresetMcpServer(
    preset: McpConnectorPreset,
    customUrl: String,
    apiKey: String,
  ) {
    val targetUrl = customUrl.trim().ifBlank { preset.defaultUrl }
    val cleanKey = apiKey.trim()
    viewModelScope.launch {
      _isDiscoveringMcp.value = true
      val res = app.mcpAndWebEngine.discoverMcpTools(targetUrl, cleanKey)
      _isDiscoveringMcp.value = false
      val toolsArr = JSONArray()
      res.onSuccess { tools ->
        tools.forEach { t ->
          toolsArr.put(JSONObject().put("name", t.name).put("description", t.description))
        }
      }
      if (toolsArr.length() == 0) {
        preset.sampleTools.forEach { toolName ->
          toolsArr.put(JSONObject().put("name", toolName).put("description", preset.description))
        }
      }
      val existing =
        mcpServers.value.firstOrNull {
          it.url.equals(targetUrl, ignoreCase = true) ||
            it.name.equals(preset.name, ignoreCase = true)
        }
      if (existing != null) {
        repo.updateMcpServer(
          existing.copy(
            url = targetUrl,
            apiKey = cleanKey,
            isEnabled = true,
            discoveredToolsJson = toolsArr.toString(),
          )
        )
      } else {
        repo.addMcpServer(
          name = preset.name,
          url = targetUrl,
          apiKey = cleanKey,
          discoveredToolsJson = toolsArr.toString(),
        )
      }
      res.fold(
        onSuccess = { tools ->
          _uiNotice.value = "${preset.name} active • ${tools.size} tool(s) ready."
        },
        onFailure = { err ->
          _uiNotice.value = "Saved ${preset.name} (${err.message ?: "check URL / auth"})."
        },
      )
    }
  }

  fun refreshMcpServerTools(server: McpServerEntity) {
    viewModelScope.launch {
      _isDiscoveringMcp.value = true
      val res = app.mcpAndWebEngine.discoverMcpTools(server.url, server.apiKey)
      _isDiscoveringMcp.value = false
      res.fold(
        onSuccess = { tools ->
          val arr = JSONArray()
          tools.forEach { t ->
            arr.put(JSONObject().put("name", t.name).put("description", t.description))
          }
          repo.updateMcpServer(server.copy(discoveredToolsJson = arr.toString()))
          _uiNotice.value = "${server.name}: ${tools.size} tool(s) discovered."
        },
        onFailure = { err ->
          _uiNotice.value = "${server.name}: ${err.message ?: "Discovery failed."}"
        },
      )
    }
  }

  fun toggleMcpServer(server: McpServerEntity) {
    viewModelScope.launch { repo.updateMcpServer(server.copy(isEnabled = !server.isEnabled)) }
  }

  fun deleteMcpServer(id: Long) {
    viewModelScope.launch { repo.deleteMcpServer(id) }
  }

  fun setCharacter(character: CompanionCharacter) {
    viewModelScope.launch { repo.preferencesRepository.setCharacter(character) }
  }

  fun setBuddySize(size: BuddySize) {
    viewModelScope.launch { repo.preferencesRepository.setBuddySize(size) }
  }

  fun setThemeMode(mode: ThemeMode) {
    viewModelScope.launch { repo.preferencesRepository.setThemeMode(mode) }
  }

  fun setLlmProvider(provider: LlmProvider) {
    _modelTestState.value = ConnectionTestState.Idle
    viewModelScope.launch { repo.preferencesRepository.setLlmProvider(provider) }
  }

  fun setModelId(modelId: String) {
    viewModelScope.launch { repo.preferencesRepository.setModelId(modelId) }
  }

  fun setCustomBaseUrl(url: String) {
    viewModelScope.launch { repo.preferencesRepository.setCustomBaseUrl(url) }
  }

  fun setVoiceOutputMode(mode: VoiceOutputMode) {
    viewModelScope.launch { repo.preferencesRepository.setVoiceOutputMode(mode) }
  }

  fun setSpeechInputMode(mode: SpeechInputMode) {
    viewModelScope.launch { repo.preferencesRepository.setSpeechInputMode(mode) }
  }

  fun setGeminiTtsVoice(voice: GeminiTtsVoice) {
    viewModelScope.launch { repo.preferencesRepository.setGeminiTtsVoice(voice) }
  }

  fun testVoiceOutput() {
    viewModelScope.launch {
      val prefs = repo.preferencesFlow.first()
      if (prefs.voiceOutputMode == VoiceOutputMode.OFF) {
        _uiNotice.value = "Voice output is currently set to Off."
        return@launch
      }
      app.voiceController.speak(
        text =
          "Systems online. ${prefs.character.displayName} uses ${prefs.llmProvider.displayName} for thinking and ${prefs.geminiTtsVoice.displayLabel} for speech.",
        mode = prefs.voiceOutputMode,
        character = prefs.character,
        geminiApiKey = repo.secureKeyStore.getGeminiApiKey(),
        geminiTtsVoice = prefs.geminiTtsVoice,
        fishApiKey = repo.secureKeyStore.getFishAudioApiKey(),
        fishReferenceId = repo.secureKeyStore.getFishAudioReferenceId(),
        onFallbackNotice = { _uiNotice.value = it },
      )
    }
  }

  fun setOverlayOpacity(opacity: Float) {
    viewModelScope.launch { repo.preferencesRepository.setOverlayOpacity(opacity) }
  }

  fun setLedGlowIntensity(intensity: Float) {
    viewModelScope.launch { repo.preferencesRepository.setLedGlowIntensity(intensity) }
  }

  fun setCursorSpeed(speed: Float) {
    viewModelScope.launch { repo.preferencesRepository.setCursorSpeed(speed) }
  }

  fun setGyroscopicMode(mode: GyroscopicMode) {
    viewModelScope.launch { repo.preferencesRepository.setGyroscopicMode(mode) }
  }

  fun setWakeWordEnabled(enabled: Boolean) {
    viewModelScope.launch { repo.preferencesRepository.setWakeWordEnabled(enabled) }
  }

  fun setScreenVisionEnabled(enabled: Boolean) {
    viewModelScope.launch { repo.preferencesRepository.setScreenVisionEnabled(enabled) }
  }

  fun setRemindersMemoryEnabled(enabled: Boolean) {
    viewModelScope.launch { repo.preferencesRepository.setRemindersMemoryEnabled(enabled) }
  }

  fun setOpenAppsUrlsEnabled(enabled: Boolean) {
    viewModelScope.launch { repo.preferencesRepository.setOpenAppsUrlsEnabled(enabled) }
  }

  fun setWebSearchEnabled(enabled: Boolean) {
    viewModelScope.launch { repo.preferencesRepository.setWebSearchEnabled(enabled) }
  }

  fun setAccessibilityControlEnabled(enabled: Boolean) {
    viewModelScope.launch { repo.preferencesRepository.setAccessibilityControlEnabled(enabled) }
  }

  fun setLearnSkillsEnabled(enabled: Boolean) {
    viewModelScope.launch { repo.preferencesRepository.setLearnSkillsEnabled(enabled) }
  }

  fun setStartOnBoot(enabled: Boolean) {
    viewModelScope.launch { repo.preferencesRepository.setStartOnBoot(enabled) }
  }

  fun setBuddyTouchThrough(enabled: Boolean) {
    viewModelScope.launch { repo.preferencesRepository.setBuddyTouchThrough(enabled) }
  }

  fun addMemory(content: String, category: String = "fact") {
    if (content.isBlank()) return
    viewModelScope.launch { repo.addMemory(content, category) }
  }

  fun updateMemory(memory: MemoryEntity, newContent: String) {
    if (newContent.isBlank()) return
    viewModelScope.launch { repo.updateMemory(memory.copy(content = newContent.trim())) }
  }

  fun deleteMemory(id: Long) {
    viewModelScope.launch { repo.deleteMemory(id) }
  }

  fun addSkill(name: String, instruction: String) {
    if (name.isBlank() || instruction.isBlank()) return
    viewModelScope.launch { repo.addSkill(name, instruction) }
  }

  fun deleteSkill(id: Long) {
    viewModelScope.launch { repo.deleteSkill(id) }
  }

  fun addReminder(
    title: String,
    delayMinutes: Int,
    isRoutine: Boolean,
    routineHour: Int,
    routineMinute: Int,
  ) {
    if (title.isBlank()) return
    viewModelScope.launch {
      val triggerAt =
        if (isRoutine) {
          val cal =
            Calendar.getInstance().apply {
              set(Calendar.HOUR_OF_DAY, routineHour)
              set(Calendar.MINUTE, routineMinute)
              set(Calendar.SECOND, 0)
              set(Calendar.MILLISECOND, 0)
              if (timeInMillis <= System.currentTimeMillis()) {
                add(Calendar.DAY_OF_YEAR, 1)
              }
            }
          cal.timeInMillis
        } else {
          System.currentTimeMillis() + delayMinutes.coerceAtLeast(1) * 60_000L
        }

      val entity =
        ReminderEntity(
          title = title.trim(),
          triggerAtMillis = triggerAt,
          isRoutine = isRoutine,
          routineLabel = if (isRoutine) "Daily %02d:%02d".format(routineHour, routineMinute) else "",
          hourOfDay = routineHour,
          minuteOfDay = routineMinute,
        )
      val id = repo.addReminder(entity)
      app.reminderScheduler.scheduleReminder(entity.copy(id = id))
    }
  }

  fun toggleReminderCompleted(reminder: ReminderEntity) {
    viewModelScope.launch {
      val updated = reminder.copy(isCompleted = !reminder.isCompleted)
      repo.updateReminder(updated)
      if (updated.isCompleted) {
        app.reminderScheduler.cancelReminder(updated.id)
      } else {
        app.reminderScheduler.scheduleReminder(updated)
      }
    }
  }

  fun deleteReminder(reminder: ReminderEntity) {
    viewModelScope.launch {
      app.reminderScheduler.cancelReminder(reminder.id)
      repo.deleteReminder(reminder.id)
    }
  }

  suspend fun buildExportJson(): String = repo.exportMemoryBackupJson()

  fun clearAllMemory() {
    viewModelScope.launch {
      reminders.value.forEach { app.reminderScheduler.cancelReminder(it.id) }
      repo.clearAllMemoryAndHistory()
      _uiNotice.value = "All memories, skills, MCP servers, routines, and history cleared."
    }
  }
}
