package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import com.example.data.local.ApiKeyState
import com.example.data.local.RoamiesPreferences
import com.example.data.model.LlmProvider
import com.example.ui.ConnectionTestState
import com.example.ui.theme.SuccessGreen
import com.example.ui.theme.WarningAmber

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ModelPanelScreen(
  preferences: RoamiesPreferences,
  apiKeys: ApiKeyState,
  modelTestState: ConnectionTestState,
  onSelectProvider: (LlmProvider) -> Unit,
  onSelectModelId: (String) -> Unit,
  onSetCustomBaseUrl: (String) -> Unit,
  onSaveProviderKey: (LlmProvider, String) -> Unit,
  onTestConnection: (LlmProvider, String, String, String) -> Unit,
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
      PanelCard(modifier = Modifier.testTag("model_provider_card")) {
        Text(
          text = "Thinking & Vision Model Provider",
          style = MaterialTheme.typography.titleMedium,
          fontWeight = FontWeight.Bold,
        )
        Text(
          text = "Groq is selected by default for fast thinking and multimodal vision. Switch providers anytime.",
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
            shape = androidx.compose.foundation.shape.RoundedCornerShape(10.dp),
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
            shape = androidx.compose.foundation.shape.RoundedCornerShape(10.dp),
            color = com.example.ui.theme.WarningAmber.copy(alpha = 0.12f),
            border = BorderStroke(1.dp, com.example.ui.theme.WarningAmber.copy(alpha = 0.5f)),
            modifier = Modifier.fillMaxWidth().testTag("ollama_context_warning"),
          ) {
            Text(
              text = "Local Model Note: Ollama defaults to 4k/8k context. Configure 32k+ context window (num_ctx >= 32768) so Screen Vision, MCP schemas, and Autonomous Hands run reliably.",
              style = MaterialTheme.typography.bodySmall,
              color = com.example.ui.theme.WarningAmber,
              modifier = Modifier.padding(10.dp),
            )
          }
        }
      }
    }

    item {
      PanelCard(modifier = Modifier.testTag("model_credentials_card")) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(
            text = "${selectedProvider.displayName} API Key",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
          )
          StatusChip(
            granted = apiKeys.keyForProvider(selectedProvider).isNotBlank() || selectedProvider == LlmProvider.CUSTOM,
            positiveLabel = if (selectedProvider == LlmProvider.CUSTOM) "Optional" else "Saved",
            negativeLabel = "Needed",
          )
        }

        OutlinedTextField(
          value = apiKeyInput,
          onValueChange = { apiKeyInput = it },
          label = { Text("Enter ${selectedProvider.displayName} API Key") },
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
          singleLine = true,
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
            Text("Save Key & Model")
          }
          Button(
            onClick = { onTestConnection(selectedProvider, apiKeyInput, modelInput, baseUrlInput) },
            enabled = modelTestState !is ConnectionTestState.Testing,
            modifier = Modifier.weight(1f).testTag("test_model_connection_button"),
          ) {
            if (modelTestState is ConnectionTestState.Testing) {
              CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
            } else {
              Text("Test Connection")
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
  }
}
