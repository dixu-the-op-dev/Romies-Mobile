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
import com.example.ai.WebSnapshotCapturer
import com.example.data.RuntimeOverlayBus
import com.example.data.local.ApiKeyState
import com.example.data.local.ChatMessageEntity
import com.example.data.local.McpServerEntity
import com.example.data.local.MemoryEntity
import com.example.data.local.ReminderEntity
import com.example.data.local.RoamiesPreferences
import com.example.data.local.SkillEntity
import android.util.Base64
import com.example.data.model.ActionSpeedMode
import com.example.data.model.BuddySize
import com.example.data.model.CompanionCharacter
import com.example.data.model.CreditSaverStats
import com.example.data.model.ExplainCardContent
import com.example.data.model.GeminiTtsVoice
import com.example.data.model.GyroscopicMode
import com.example.data.model.LlmProvider
import com.example.data.model.OverlayRuntimeState
import com.example.data.model.RouterEndpointEntry
import com.example.data.model.SpeechInputMode
import com.example.data.model.StructuredBuddyResponse
import com.example.data.model.ThemeMode
import com.example.data.model.VoiceOutputMode
import com.example.service.MediaProjectionPromptActivity
import com.example.service.RoamiesA11yBridge
import com.example.service.RoamiesAccessibilityService
import com.example.service.RoamiesOverlayService
import com.example.ui.components.resolveSolid3DModelType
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
  val routerEndpoints: StateFlow<List<RouterEndpointEntry>> = repo.secureKeyStore.routerEndpoints
  val creditSaverStats: StateFlow<CreditSaverStats> = RuntimeOverlayBus.creditSaverStats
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
  val wakeStatusText: StateFlow<String> = RuntimeOverlayBus.wakeStatusText
  val wakeLastHeard: StateFlow<String> = RuntimeOverlayBus.wakeLastHeard
  val wakeRmsLevel: StateFlow<Float> = RuntimeOverlayBus.wakeRmsLevel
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

  private val _isDiscoveringOpenRouter = MutableStateFlow(false)
  val isDiscoveringOpenRouter: StateFlow<Boolean> = _isDiscoveringOpenRouter.asStateFlow()

  private val _openRouterFreeModels = MutableStateFlow<List<String>>(emptyList())
  val openRouterFreeModels: StateFlow<List<String>> = _openRouterFreeModels.asStateFlow()

  val offlineModelStatus: StateFlow<OfflineModelStatus> = app.offlineGemmaEngine.status

  private val _uiNotice = MutableStateFlow<String?>(null)
  val uiNotice: StateFlow<String?> = _uiNotice.asStateFlow()

  private val _showFirstLaunchWizard = MutableStateFlow(false)
  val showFirstLaunchWizard: StateFlow<Boolean> = _showFirstLaunchWizard.asStateFlow()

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
      val initialPrefs = repo.preferencesFlow.first()
      if (!initialPrefs.onboardingCompleted) {
        _showFirstLaunchWizard.value = true
      }
    }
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

  fun openSetupWizard() {
    refreshPermissions()
    _showFirstLaunchWizard.value = true
  }

  fun setOnboardingCompleted(completed: Boolean) {
    viewModelScope.launch { repo.preferencesRepository.setOnboardingCompleted(completed) }
  }

  fun completeFirstLaunchSetup(summonBuddyAfter: Boolean) {
    viewModelScope.launch {
      repo.preferencesRepository.setOnboardingCompleted(true)
      _showFirstLaunchWizard.value = false
      if (summonBuddyAfter && Settings.canDrawOverlays(app)) {
        if (overlayState.value == OverlayRuntimeState.OFF) {
          ContextCompat.startForegroundService(app, Intent(app, RoamiesOverlayService::class.java))
        } else if (overlayState.value == OverlayRuntimeState.SNOOZED) {
          app.startService(
            Intent(app, RoamiesOverlayService::class.java).apply {
              action = RoamiesOverlayService.ACTION_WAKE_BUDDY
            }
          )
        }
        _uiNotice.value = "Setup complete! Hold your buddy 3s anytime to open the Pixel Radial Menu."
      } else if (summonBuddyAfter) {
        _uiNotice.value = "Setup saved! Grant Display over other apps when ready to summon your buddy."
      }
    }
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
      val activeKey = repo.secureKeyStore.nextKeyForProvider(provider).first
      val mismatch = com.example.ai.LlmApiClient.detectKeyProviderMismatch(provider, activeKey)
      if (mismatch != null) {
        _modelTestState.value = ConnectionTestState.Error(mismatch)
        return@launch
      }
      val effectiveModel =
        com.example.ai.LlmApiClient.migrateRetiredModelId(
          provider,
          modelId.ifBlank { provider.defaultModel },
        )
      if (effectiveModel != modelId && modelId.isNotBlank()) {
        repo.preferencesRepository.setModelId(effectiveModel)
      }
      _modelTestState.value = ConnectionTestState.Testing
      val result =
        app.llmApiClient.testConnection(
          provider = provider,
          apiKey = activeKey,
          modelId = effectiveModel,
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
    val (providerKey, _) = repo.secureKeyStore.nextKeyForProvider(prefs.llmProvider)
    val extraKeys = repo.secureKeyStore.getKeysForProvider(prefs.llmProvider)
    val availableRouters = repo.secureKeyStore.getRouterEndpoints()
    if (
      providerKey.isBlank() &&
        availableRouters.none { it.isAvailable() } &&
        prefs.llmProvider != LlmProvider.CUSTOM &&
        prefs.llmProvider != LlmProvider.GEMMA_ON_DEVICE
    ) {
      _uiNotice.value = "Add your ${prefs.llmProvider.displayName} API key or a free router in the Model section."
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
          routerEndpoints = availableRouters,
          extraProviderKeys = extraKeys,
          onRouterUsed = { label, keyIdx, didFailover ->
            RuntimeOverlayBus.setActiveRouterTelemetry(label, keyIdx, didFailover)
          },
          onRouter429 = { routerId -> repo.secureKeyStore.recordRouter429(routerId) },
          onRouterSuccess = { routerId -> repo.secureKeyStore.recordRouterSuccess(routerId) },
        )

      firstRes.fold(
        onSuccess = { firstResp ->
          val toolOutcome = buildToolObservation(firstResp, prefs, enabledMcp)
          val finalRes =
            if (toolOutcome.observationText != null) {
              app.llmApiClient.askRoamies(
                apiKey = providerKey,
                userPrompt = clean,
                preferences = prefs,
                memories = mems,
                skills = activeSkills,
                mcpServers = enabledMcp,
                recentMessages = hist,
                toolObservation = toolOutcome.observationText,
                routerEndpoints = availableRouters,
                extraProviderKeys = extraKeys,
                onRouterUsed = { label, keyIdx, didFailover ->
                  RuntimeOverlayBus.setActiveRouterTelemetry(label, keyIdx, didFailover)
                },
                onRouter429 = { routerId -> repo.secureKeyStore.recordRouter429(routerId) },
                onRouterSuccess = { routerId -> repo.secureKeyStore.recordRouterSuccess(routerId) },
              )
            } else Result.success(firstResp)

          val rawStructured = finalRes.getOrDefault(firstResp)
          val finalStructured = attachWebSource(rawStructured, toolOutcome)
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
                        statusBadge = "Image",
                      )
                  finalStructured.copy(
                    explainCard =
                      baseCard.copy(
                        cardType = "generated_image",
                        generatedImageBase64 = b64,
                        generatedImageMimeType = gen.mimeType,
                        statusBadge = baseCard.statusBadge ?: "Image",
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

  private data class InAppToolOutcome(
    val observationText: String? = null,
    val webSourceUrl: String? = null,
    val webSourceDomain: String? = null,
    val webSnapshotBase64: String? = null,
  )

  private suspend fun buildToolObservation(
    resp: StructuredBuddyResponse,
    prefs: RoamiesPreferences,
    enabledMcp: List<McpServerEntity>,
  ): InAppToolOutcome {
    val parts = mutableListOf<String>()
    var primaryUrl: String? = null
    if (prefs.webSearchEnabled && !resp.webSearchQuery.isNullOrBlank()) {
      app.mcpAndWebEngine.searchWeb(resp.webSearchQuery).onSuccess {
        parts.add("Web Search (${resp.webSearchQuery}):\n$it")
        if (primaryUrl == null) {
          primaryUrl = WebSnapshotCapturer.extractFirstWebUrl(it)
        }
      }
    }
    if (prefs.webSearchEnabled && !resp.fetchPageUrl.isNullOrBlank()) {
      primaryUrl = resp.fetchPageUrl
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
    val snap = primaryUrl?.let { WebSnapshotCapturer.captureSnapshot(app, it) }
    return InAppToolOutcome(
      observationText = if (parts.isEmpty()) null else parts.joinToString("\n\n"),
      webSourceUrl = snap?.url ?: primaryUrl,
      webSourceDomain = snap?.domain ?: primaryUrl?.let { WebSnapshotCapturer.extractDomain(it) },
      webSnapshotBase64 = snap?.jpegBase64,
    )
  }

  private fun attachWebSource(
    resp: StructuredBuddyResponse,
    outcome: InAppToolOutcome,
  ): StructuredBuddyResponse {
    val srcUrl = outcome.webSourceUrl ?: return resp
    val baseCard =
      resp.explainCard
        ?: ExplainCardContent(
          cardType = "web_source",
          title = outcome.webSourceDomain ?: "Web Result",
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
          webSourceDomain = baseCard.webSourceDomain ?: outcome.webSourceDomain,
          webSourceSnapshotBase64 = baseCard.webSourceSnapshotBase64 ?: outcome.webSnapshotBase64,
        )
    )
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
    viewModelScope.launch {
      repo.preferencesRepository.setWakeWordEnabled(enabled)
      if (!enabled) {
        app.voiceController.stopWakeWordDetection()
      } else if (overlayState.value == OverlayRuntimeState.OFF && app.voiceController.hasMicPermission()) {
        // Arm immediately in-app so users can test "Hey Roamie" / "Hey Skydive" right away
        armInAppWakeWordTest()
      }
    }
  }

  fun armInAppWakeWordTest() {
    if (!app.voiceController.hasMicPermission()) {
      _uiNotice.value = "Grant Microphone permission to test wake word."
      return
    }
    val prefs = preferences.value
    val groqKey = repo.secureKeyStore.getKeyForProvider(LlmProvider.GROQ)
    app.voiceController.startWakeWordDetection(
      mode = prefs.speechInputMode,
      groqApiKey = groqKey,
    ) { match ->
      _uiNotice.value = "Wake word heard: \"${match.matchedAlias}\"!"
      RuntimeOverlayBus.triggerWakeBurst()
      val cmd = match.trailingCommand.trim()
      if (cmd.isNotEmpty()) {
        askInApp(cmd)
      }
      // Keep listening for the next test phrase when overlay is off
      if (overlayState.value == OverlayRuntimeState.OFF && preferences.value.wakeWordEnabled) {
        viewModelScope.launch {
          kotlinx.coroutines.delay(900L)
          app.voiceController.rearmWakeWordIfSaved()
        }
      }
    }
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

  fun setActionSpeedMode(mode: ActionSpeedMode) {
    viewModelScope.launch { repo.preferencesRepository.setActionSpeedMode(mode) }
  }

  fun setCreditSaverEnabled(enabled: Boolean) {
    viewModelScope.launch { repo.preferencesRepository.setCreditSaverEnabled(enabled) }
  }

  fun setGrokCreditSaverEnabled(enabled: Boolean) {
    viewModelScope.launch { repo.preferencesRepository.setGrokCreditSaverEnabled(enabled) }
  }

  fun setUiTreeFirstEnabled(enabled: Boolean) {
    viewModelScope.launch { repo.preferencesRepository.setUiTreeFirstEnabled(enabled) }
  }

  fun setFrameDiffEnabled(enabled: Boolean) {
    viewModelScope.launch { repo.preferencesRepository.setFrameDiffEnabled(enabled) }
  }

  fun setMaxAgentSteps(steps: Int) {
    viewModelScope.launch { repo.preferencesRepository.setMaxAgentSteps(steps) }
  }

  fun setGeminiLiveModeEnabled(enabled: Boolean) {
    viewModelScope.launch { repo.preferencesRepository.setGeminiLiveModeEnabled(enabled) }
  }

  fun setLowRamModeEnabled(enabled: Boolean) {
    viewModelScope.launch { repo.preferencesRepository.setLowRamModeEnabled(enabled) }
  }

  fun setTopNotchPinned(pinned: Boolean) {
    viewModelScope.launch { repo.preferencesRepository.setTopNotchPinned(pinned) }
  }

  fun resetCreditSaverStats() {
    RuntimeOverlayBus.resetCreditSaverStats()
    _uiNotice.value = "Credit Saver stats reset."
  }

  fun upsertRouterEndpoint(entry: RouterEndpointEntry) {
    repo.secureKeyStore.upsertRouterEndpoint(entry)
    _uiNotice.value = "Added ${entry.name} to failover pool."
  }

  fun toggleRouterEndpoint(id: String, enabled: Boolean) {
    repo.secureKeyStore.toggleRouterEndpoint(id, enabled)
  }

  fun deleteRouterEndpoint(id: String) {
    repo.secureKeyStore.deleteRouterEndpoint(id)
    _uiNotice.value = "Removed router from failover pool."
  }

  fun clearRouterCooldown(id: String) {
    repo.secureKeyStore.clearRouterCooldown(id)
    _uiNotice.value = "Router cooldown cleared."
  }

  fun discoverOpenRouterFreeModels(apiKey: String = "") {
    viewModelScope.launch {
      _isDiscoveringOpenRouter.value = true
      app.llmApiClient.discoverOpenRouterFreeModels(apiKey).fold(
        onSuccess = { models ->
          _openRouterFreeModels.value = models
          _uiNotice.value = "Loaded ${models.size} free OpenRouter models."
        },
        onFailure = { err ->
          _uiNotice.value = err.message ?: "Could not load OpenRouter :free catalog."
        },
      )
      _isDiscoveringOpenRouter.value = false
    }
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

  val activeFocusBlock: StateFlow<com.example.focus.FocusBlock?> =
    com.example.focus.FocusModeManager.activeBlock

  fun startFocusBlock(minutes: Int, task: String) {
    val block = com.example.focus.FocusModeManager.startBlock(minutes = minutes, task = task)
    val label = if (block.task.isNotBlank()) " for \"${block.task}\"" else ""
    _uiNotice.value = "Focus block started (${block.minutes}m)$label."
  }

  fun stopFocusBlock() {
    com.example.focus.FocusModeManager.stopBlock()
    _uiNotice.value = "Focus block ended."
  }

  fun setFocusDistractions(raw: String) {
    viewModelScope.launch {
      val parsed = com.example.focus.FocusModeManager.parseDistractions(raw)
      val normalized = if (raw.isBlank()) "" else parsed.joinToString(", ")
      repo.preferencesRepository.setFocusDistractions(normalized)
      _uiNotice.value = if (normalized.isBlank()) "Using default distraction list." else "Saved ${parsed.size} distraction rule(s)."
    }
  }

  fun setMorningBriefingEnabled(enabled: Boolean) {
    viewModelScope.launch { repo.preferencesRepository.setMorningBriefingEnabled(enabled) }
  }

  fun setSafetyGuardEnabled(enabled: Boolean) {
    viewModelScope.launch {
      repo.preferencesRepository.setSafetyGuardEnabled(enabled)
      _uiNotice.value =
        if (enabled) "Safety Guardrails (HANDS_OFF) enabled."
        else "Safety Guardrails disabled. Be careful with protected apps."
    }
  }

  fun setCustomWakeName(raw: String) {
    when (val res = com.example.voice.WakeNameValidator.cleanWakeName(raw)) {
      is com.example.voice.WakeNameResult.Valid -> {
        viewModelScope.launch {
          repo.preferencesRepository.setCustomWakeName(res.normalizedName)
          _uiNotice.value =
            if (res.normalizedName.isEmpty()) "Wake name reset to default (Roamies)."
            else "Custom wake name saved: \"Hey ${res.normalizedName}\""
        }
      }
      is com.example.voice.WakeNameResult.Invalid -> {
        _uiNotice.value = res.reason
      }
    }
  }

  fun runMorningBriefingNow() {
    viewModelScope.launch {
      val prefs = preferences.value
      val openRems = repo.getActiveRemindersSnapshot()
      val text =
        com.example.ai.MorningBriefingHelper.buildInstantBriefingText(
          character = prefs.character,
          reminders = openRems,
        )
      repo.preferencesRepository.setLastBriefingDay(
        com.example.ai.MorningBriefingHelper.briefDay()
      )
      val structured =
        StructuredBuddyResponse(
          mode = "chat",
          spokenSummary = text,
          explainCard =
            ExplainCardContent(
              cardType = "summary",
              title = "Morning Briefing",
              summary = text,
              statusBadge = "Briefing",
            ),
        )
      handleInAppResponse(structured, prefs)
      _uiNotice.value = "Morning briefing ready."
    }
  }

  suspend fun buildDiagnosticsReport(): String {
    val prefs = preferences.value
    val perms = readPermissions(app)
    val configSummary =
      com.example.ai.DiagnosticsReporter.scrubConfig(
        mapOf(
          "character" to prefs.character.id,
          "provider" to prefs.llmProvider.id,
          "model" to prefs.modelId,
          "voiceOutput" to prefs.voiceOutputMode.id,
          "speechInput" to prefs.speechInputMode.id,
          "wakeWordEnabled" to prefs.wakeWordEnabled,
          "customWakeName" to prefs.customWakeName.ifBlank { "Roamies" },
          "morningBriefingEnabled" to prefs.morningBriefingEnabled,
          "safetyGuardEnabled" to prefs.safetyGuardEnabled,
          "creditSaverEnabled" to prefs.creditSaverEnabled,
          "geminiApiKey" to repo.secureKeyStore.getGeminiApiKey(),
          "groqApiKey" to repo.secureKeyStore.getKeyForProvider(LlmProvider.GROQ),
        )
      )
    val sections =
      listOf(
        "Preferences (Scrubbed)" to configSummary.entries.joinToString("\n") { "${it.key}: ${it.value}" },
        "Permissions" to
          """
          overlayGranted: ${perms.overlayGranted}
          micGranted: ${perms.micGranted}
          notificationsGranted: ${perms.notificationsGranted}
          screenVisionActive: ${perms.screenVisionActive}
          accessibilityConnected: ${perms.accessibilityConnected}
          accessibilityMalfunctioning: ${perms.accessibilityMalfunctioning}
          """.trimIndent(),
        "Runtime State" to
          """
          overlayState: ${overlayState.value}
          wakeWordActive: ${wakeWordActive.value}
          wakeStatusText: ${wakeStatusText.value}
          memoriesCount: ${memories.value.size}
          remindersCount: ${reminders.value.size}
          skillsCount: ${skills.value.size}
          mcpServersCount: ${mcpServers.value.size}
          """.trimIndent(),
      )
    return com.example.ai.DiagnosticsReporter.buildReport(
      appVersion = com.example.data.model.WhatsNewCatalog.CURRENT_VERSION,
      sections = sections,
    )
  }

  suspend fun buildExportJson(): String = repo.exportMemoryBackupJson()

  fun clearAllMemory() {
    viewModelScope.launch {
      reminders.value.forEach { app.reminderScheduler.cancelReminder(it.id) }
      repo.clearAllMemoryAndHistory()
      com.example.ai.LookSwitchGuard.reset()
      _uiNotice.value = "All memories, skills, MCP servers, routines, and history cleared."
    }
  }
}
