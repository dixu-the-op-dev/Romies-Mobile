package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.example.ai.OfflineGemmaVariant
import com.example.ai.OfflineModelStatus
import com.example.data.local.ApiKeyState
import com.example.data.local.RoamiesPreferences
import com.example.data.model.CreditSaverStats
import com.example.data.model.LlmProvider
import com.example.data.model.RouterEndpointEntry
import com.example.ui.ConnectionTestState
import com.example.ui.theme.SuccessGreen
import com.example.ui.theme.WarningAmber
import com.example.ui.theme.iosStaggeredReveal

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ModelPanelScreen(
  preferences: RoamiesPreferences,
  apiKeys: ApiKeyState,
  modelTestState: ConnectionTestState,
  offlineStatus: OfflineModelStatus = OfflineModelStatus(),
  routerEndpoints: List<RouterEndpointEntry> = emptyList(),
  creditSaverStats: CreditSaverStats = CreditSaverStats(),
  isDiscoveringOpenRouter: Boolean = false,
  openRouterFreeModels: List<String> = emptyList(),
  onSelectProvider: (LlmProvider) -> Unit,
  onSelectModelId: (String) -> Unit,
  onSetCustomBaseUrl: (String) -> Unit,
  onSaveProviderKey: (LlmProvider, String) -> Unit,
  onTestConnection: (LlmProvider, String, String, String) -> Unit,
  onDownloadOfflineModel: (OfflineGemmaVariant, String) -> Unit = { _, _ -> },
  onImportOfflineModel: (Uri, OfflineGemmaVariant) -> Unit = { _, _ -> },
  onDeleteOfflineModel: (OfflineGemmaVariant) -> Unit = {},
  onToggleCreditSaver: (Boolean) -> Unit = {},
  onToggleGrokCreditSaver: (Boolean) -> Unit = {},
  onToggleUiTreeFirst: (Boolean) -> Unit = {},
  onToggleFrameDiff: (Boolean) -> Unit = {},
  onToggleGeminiLive: (Boolean) -> Unit = {},
  onChangeMaxAgentSteps: (Int) -> Unit = {},
  onResetCreditSaverStats: () -> Unit = {},
  onUpsertRouter: (RouterEndpointEntry) -> Unit = {},
  onToggleRouter: (String, Boolean) -> Unit = { _, _ -> },
  onDeleteRouter: (String) -> Unit = {},
  onClearRouterCooldown: (String) -> Unit = {},
  onDiscoverOpenRouterFree: (String) -> Unit = {},
) {
  val selectedProvider = preferences.llmProvider
  var apiKeyInput by remember(selectedProvider) {
    mutableStateOf(apiKeys.keyForProvider(selectedProvider))
  }
  var modelInput by remember(selectedProvider, preferences.modelId) {
    mutableStateOf(preferences.modelId)
  }
  var baseUrlInput by remember(preferences.customBaseUrl) {
    mutableStateOf(preferences.customBaseUrl)
  }
  var revealKey by remember { mutableStateOf(false) }
  var pendingImportVariant by remember { mutableStateOf(OfflineGemmaVariant.GEMMA_4_E2B) }

  val importLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
      if (uri != null) {
        onImportOfflineModel(uri, pendingImportVariant)
      }
    }

  LaunchedEffect(selectedProvider, apiKeys) {
    val stored = apiKeys.keyForProvider(selectedProvider)
    if (apiKeyInput.isBlank() && stored.isNotBlank()) {
      apiKeyInput = stored
    }
  }

  LazyColumn(
    modifier = Modifier.fillMaxSize().testTag("panel_model"),
    contentPadding = PaddingValues(16.dp),
    verticalArrangement = Arrangement.spacedBy(14.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    item {
      PanelCard(modifier = Modifier.iosStaggeredReveal(0).testTag("model_provider_card")) {
        Text(
          text = "Thinking & Vision Model Provider",
          style = MaterialTheme.typography.titleMedium,
          fontWeight = FontWeight.Bold,
        )
        Text(
          text = "Choose cloud models or switch to Gemma 4 Offline to think & respond with zero internet connection.",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        FlowRow(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          LlmProvider.entries.forEach { provider ->
            FilterChip(
              selected = selectedProvider == provider,
              onClick = { onSelectProvider(provider) },
              colors = roamiesChipColors(),
              label = { Text(provider.displayName) },
              modifier = Modifier.testTag("provider_chip_${provider.id}"),
            )
          }
        }

        Text(
          text = "Suggested Models",
          style = MaterialTheme.typography.labelLarge,
          color = MaterialTheme.colorScheme.primary,
        )
        FlowRow(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          selectedProvider.suggestedModels.forEach { suggested ->
            FilterChip(
              selected = modelInput == suggested,
              onClick = {
                modelInput = suggested
                onSelectModelId(suggested)
              },
              colors = roamiesChipColors(),
              label = { Text(suggested) },
            )
          }
        }

        OutlinedTextField(
          value = modelInput,
          onValueChange = { modelInput = it },
          label = { Text("Active Model ID") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("active_model_input"),
        )

        val lowerModel = modelInput.lowercase()
        if (lowerModel.contains("qwen3-vl") || lowerModel.contains("qwen3.5") || lowerModel.contains("qwen-vl")) {
          Surface(
            shape = RoundedCornerShape(10.dp),
            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
            modifier = Modifier.fillMaxWidth().testTag("qwen_calibration_banner"),
          ) {
            Text(
              text = "Qwen3-VL / Qwen3.5 Calibration Active: normalized 0–1000 screen coordinate grid is automatically applied for accurate taps & rings.",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.primary,
              modifier = Modifier.padding(10.dp),
            )
          }
        }

        if (selectedProvider == LlmProvider.CUSTOM) {
          OutlinedTextField(
            value = baseUrlInput,
            onValueChange = { baseUrlInput = it },
            label = { Text("OpenAI-Compatible Base URL (e.g., Ollama)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("custom_base_url_input"),
          )
          Surface(
            shape = RoundedCornerShape(10.dp),
            color = WarningAmber.copy(alpha = 0.12f),
            border = BorderStroke(1.dp, WarningAmber.copy(alpha = 0.5f)),
            modifier = Modifier.fillMaxWidth().testTag("ollama_context_warning"),
          ) {
            Text(
              text = "Local Model Note: Ollama defaults to 4k/8k context. Configure 32k+ context window (num_ctx >= 32768) so Screen Vision, MCP schemas, and Autonomous Hands run reliably.",
              style = MaterialTheme.typography.bodySmall,
              color = WarningAmber,
              modifier = Modifier.padding(10.dp),
            )
          }
        }
      }
    }

    if (selectedProvider == LlmProvider.GEMMA_ON_DEVICE) {
      item {
        PanelCard(modifier = Modifier.iosStaggeredReveal(1).testTag("offline_gemma_card")) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text(
              text = "On-Device Gemma 4 Weights",
              style = MaterialTheme.typography.titleMedium,
              fontWeight = FontWeight.Bold,
            )
            StatusChip(
              granted = offlineStatus.hasAnyInstalled,
              positiveLabel =
                if (offlineStatus.activeBackend.isNotBlank()) "Loaded (${offlineStatus.activeBackend})"
                else "Offline Ready",
              negativeLabel = "Not Downloaded",
            )
          }
          Text(
            text = "Runs natively inside Roamies via LiteRT-LM (GPU/CPU) with zero network needed. Accept Gemma terms on Hugging Face if prompted (401/403), or import a `.litertlm` file directly.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )

          OfflineGemmaVariant.entries.forEach { variant ->
            val sizeBytes = offlineStatus.installedSizesById[variant.id] ?: 0L
            val isInstalled = sizeBytes > 0L
            val isDownloadingThis = offlineStatus.downloadingVariantId == variant.id
            val isActive = modelInput.equals(variant.id, ignoreCase = true)

            HorizontalDivider(color = MaterialTheme.colorScheme.outline)
            Column(
              modifier = Modifier.fillMaxWidth(),
              verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Column(modifier = Modifier.weight(1f)) {
                  Text(
                    text = variant.displayName,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.SemiBold,
                  )
                  Text(
                    text =
                      if (isInstalled) "Installed (${sizeBytes / (1024 * 1024)} MB) • ${variant.summary}"
                      else "${variant.approxSizeLabel} • ${variant.summary}",
                    style = MaterialTheme.typography.bodySmall,
                    color = if (isInstalled) SuccessGreen else MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
                if (isInstalled) {
                  IconButton(onClick = { onDeleteOfflineModel(variant) }) {
                    Icon(
                      imageVector = Icons.Default.DeleteOutline,
                      contentDescription = "Delete ${variant.displayName}",
                    )
                  }
                }
              }

              if (isDownloadingThis) {
                val pct = (offlineStatus.downloadProgress * 100f).toInt()
                val dlMb = offlineStatus.downloadedBytes / (1024 * 1024)
                val totalMb = offlineStatus.totalBytes / (1024 * 1024)
                LinearProgressIndicator(
                  progress = { offlineStatus.downloadProgress },
                  modifier = Modifier.fillMaxWidth(),
                )
                Text(
                  text =
                    if (totalMb > 0) "Downloading: $dlMb MB / $totalMb MB ($pct%)"
                    else "Downloading: $dlMb MB...",
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.primary,
                )
              }

              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                Button(
                  onClick = {
                    if (isInstalled) {
                      modelInput = variant.id
                      onSelectModelId(variant.id)
                    } else {
                      onDownloadOfflineModel(variant, apiKeyInput)
                    }
                  },
                  enabled = offlineStatus.downloadingVariantId == null,
                  modifier = Modifier.weight(1f).testTag("download_offline_${variant.id}"),
                ) {
                  Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                  Spacer(Modifier.size(6.dp))
                  Text(
                    when {
                      isInstalled && isActive -> "Active Offline"
                      isInstalled -> "Use Model"
                      isDownloadingThis -> "Downloading..."
                      else -> "Download (${variant.approxSizeLabel})"
                    }
                  )
                }
                OutlinedButton(
                  onClick = {
                    pendingImportVariant = variant
                    importLauncher.launch(arrayOf("*/*"))
                  },
                  border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                  modifier = Modifier.testTag("import_offline_${variant.id}"),
                ) {
                  Icon(Icons.Default.FolderOpen, contentDescription = null, modifier = Modifier.size(16.dp))
                  Spacer(Modifier.size(4.dp))
                  Text("Import")
                }
              }
            }
          }

          if (!offlineStatus.lastError.isNullOrBlank()) {
            Text(
              text = offlineStatus.lastError,
              color = MaterialTheme.colorScheme.error,
              style = MaterialTheme.typography.bodySmall,
              modifier = Modifier.testTag("offline_gemma_error"),
            )
          }
        }
      }
    }

    item {
      val isOfflineProvider = selectedProvider == LlmProvider.GEMMA_ON_DEVICE
      val activeVariant = OfflineGemmaVariant.fromId(modelInput)
      val offlineReady = offlineStatus.isInstalled(activeVariant)

      PanelCard(modifier = Modifier.iosStaggeredReveal(2).testTag("model_credentials_card")) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(
            text =
              if (isOfflineProvider) "Hugging Face Read Token (Optional)"
              else "${selectedProvider.displayName} API Key",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
          )
          StatusChip(
            granted =
              if (isOfflineProvider) offlineReady
              else apiKeys.keyForProvider(selectedProvider).isNotBlank() || selectedProvider == LlmProvider.CUSTOM,
            positiveLabel =
              when {
                isOfflineProvider -> "Offline Ready"
                selectedProvider == LlmProvider.CUSTOM -> "Optional"
                else -> "Saved"
              },
            negativeLabel = if (isOfflineProvider) "Download Needed" else "Needed",
          )
        }

        OutlinedTextField(
          value = apiKeyInput,
          onValueChange = { apiKeyInput = it },
          label = {
            Text(
              if (isOfflineProvider) "HF Read Token (hf_... for gated Gemma 4 downloads)"
              else "Enter ${selectedProvider.displayName} API Key(s) — comma/newline for rotation"
            )
          },
          leadingIcon = { Icon(Icons.Default.Key, contentDescription = null) },
          trailingIcon = {
            IconButton(onClick = { revealKey = !revealKey }) {
              Icon(
                imageVector = if (revealKey) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                contentDescription = "Toggle key visibility",
              )
            }
          },
          visualTransformation =
            if (revealKey) VisualTransformation.None else PasswordVisualTransformation(),
          singleLine = isOfflineProvider || !revealKey,
          maxLines = if (revealKey && !isOfflineProvider) 4 else 1,
          modifier = Modifier.fillMaxWidth().testTag("provider_api_key_input"),
        )

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          OutlinedButton(
            onClick = {
              onSaveProviderKey(selectedProvider, apiKeyInput)
              onSelectModelId(modelInput)
              if (selectedProvider == LlmProvider.CUSTOM) onSetCustomBaseUrl(baseUrlInput)
            },
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            modifier = Modifier.weight(1f).testTag("save_provider_key_button"),
          ) {
            Text(if (isOfflineProvider) "Save Token & Model" else "Save Key & Model")
          }
          Button(
            onClick = { onTestConnection(selectedProvider, apiKeyInput, modelInput, baseUrlInput) },
            enabled = modelTestState !is ConnectionTestState.Testing,
            modifier = Modifier.weight(1f).testTag("test_model_connection_button"),
          ) {
            if (modelTestState is ConnectionTestState.Testing) {
              CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
            } else {
              Text(if (isOfflineProvider) "Test Offline Model" else "Test Connection")
            }
          }
        }

        when (modelTestState) {
          is ConnectionTestState.Success ->
            Text(
              text = modelTestState.message,
              color = SuccessGreen,
              style = MaterialTheme.typography.bodySmall,
              modifier = Modifier.testTag("model_test_result"),
            )
          is ConnectionTestState.Error ->
            Text(
              text = modelTestState.message,
              color = MaterialTheme.colorScheme.error,
              style = MaterialTheme.typography.bodySmall,
              modifier = Modifier.testTag("model_test_result"),
            )
          else -> Spacer(Modifier.size(0.dp))
        }
      }
    }

    item {
      CreditSaverControlCard(
        preferences = preferences,
        stats = creditSaverStats,
        onToggleCreditSaver = onToggleCreditSaver,
        onToggleGrokCreditSaver = onToggleGrokCreditSaver,
        onToggleUiTreeFirst = onToggleUiTreeFirst,
        onToggleFrameDiff = onToggleFrameDiff,
        onToggleGeminiLive = onToggleGeminiLive,
        onChangeMaxAgentSteps = onChangeMaxAgentSteps,
        onResetStats = onResetCreditSaverStats,
      )
    }

    item {
      RouterPoolCard(
        routers = routerEndpoints,
        isDiscoveringOpenRouter = isDiscoveringOpenRouter,
        openRouterFreeModels = openRouterFreeModels,
        openRouterApiKeyHint = "",
        onUpsertRouter = onUpsertRouter,
        onToggleRouter = onToggleRouter,
        onDeleteRouter = onDeleteRouter,
        onClearCooldown = onClearRouterCooldown,
        onDiscoverOpenRouterFree = onDiscoverOpenRouterFree,
      )
    }
  }
}

