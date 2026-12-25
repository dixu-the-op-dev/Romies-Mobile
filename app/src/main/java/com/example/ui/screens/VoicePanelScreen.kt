package com.example.ui.screens

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Hearing
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.RecordVoiceOver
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
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.example.data.local.ApiKeyState
import com.example.data.local.RoamiesPreferences
import com.example.data.model.GeminiTtsVoice
import com.example.data.model.SpeechInputMode
import com.example.data.model.VoiceOutputMode
import com.example.ui.ConnectionTestState
import com.example.ui.components.IosAudioWaveBars
import com.example.ui.components.IosGlassPill
import com.example.ui.theme.SuccessGreen
import com.example.ui.theme.iosAccordionEnter
import com.example.ui.theme.iosAccordionExit
import com.example.ui.theme.iosBouncePress
import com.example.ui.theme.iosStaggeredReveal
import com.example.ui.theme.iosStatusContentTransform
import com.example.voice.WakeWordMatcher

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun VoicePanelScreen(
  preferences: RoamiesPreferences,
  apiKeys: ApiKeyState,
  wakeWordActive: Boolean,
  wakeStatusText: String = "Paused",
  wakeLastHeard: String = "",
  wakeRmsLevel: Float = 0f,
  micGranted: Boolean,
  geminiSpeechTestState: ConnectionTestState,
  geminiImageTestState: ConnectionTestState,
  onSelectVoiceMode: (VoiceOutputMode) -> Unit,
  onSelectSpeechInputMode: (SpeechInputMode) -> Unit,
  onToggleWakeWord: (Boolean) -> Unit,
  onTestWakeWord: () -> Unit = {},
  onSelectGeminiVoice: (GeminiTtsVoice) -> Unit,
  onSaveGeminiKey: (String) -> Unit,
  onTestGeminiSpeech: (String) -> Unit,
  onTestGeminiImage: (String) -> Unit,
  onSaveFishCredentials: (String, String) -> Unit,
  onTestVoiceOutput: () -> Unit,
  onSaveCustomWakeName: (String) -> Unit = {},
) {
  val micPermissionLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
      onToggleWakeWord(granted)
    }
  var geminiKeyInput by remember { mutableStateOf(apiKeys.geminiApiKey) }
  var revealGemini by remember { mutableStateOf(false) }

  var fishKeyInput by remember { mutableStateOf(apiKeys.fishAudioApiKey) }
  var fishRefInput by remember { mutableStateOf(apiKeys.fishAudioReferenceId) }
  var revealFish by remember { mutableStateOf(false) }

  LaunchedEffect(apiKeys) {
    if (geminiKeyInput.isBlank() && apiKeys.geminiApiKey.isNotBlank()) {
      geminiKeyInput = apiKeys.geminiApiKey
    }
    if (fishKeyInput.isBlank() && apiKeys.fishAudioApiKey.isNotBlank()) {
      fishKeyInput = apiKeys.fishAudioApiKey
    }
    if (fishRefInput.isBlank() && apiKeys.fishAudioReferenceId.isNotBlank()) {
      fishRefInput = apiKeys.fishAudioReferenceId
    }
  }

  LazyColumn(
    modifier = Modifier.fillMaxSize().testTag("panel_voice"),
    contentPadding = PaddingValues(16.dp),
    verticalArrangement = Arrangement.spacedBy(14.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    item {
      PanelCard(modifier = Modifier.iosStaggeredReveal(0).testTag("voice_engine_card")) {
        Text(
          text = "Speech Engine",
          style = MaterialTheme.typography.titleMedium,
          fontWeight = FontWeight.Bold,
        )
        Text(
          text = "Gemini Speech (`Charon` / Sharon) is selected by default for JARVIS while your thinking model runs separately.",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        VoiceOutputMode.entries.forEach { mode ->
          Row(
            modifier = Modifier.fillMaxWidth().iosBouncePress(pressedScale = 0.98f),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            RadioButton(
              selected = preferences.voiceOutputMode == mode,
              onClick = { onSelectVoiceMode(mode) },
              modifier = Modifier.testTag("voice_mode_${mode.id}"),
            )
            Column(modifier = Modifier.weight(1f)) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Text(mode.label, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                Text(
                  text = mode.costLabel,
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.primary,
                )
              }
              Text(
                mode.description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
        }

        TactileComicButton(
          onClick = onTestVoiceOutput,
          modifier = Modifier.fillMaxWidth().testTag("test_voice_output_button"),
        ) {
          Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(Modifier.size(6.dp))
          Text("Test Voice Output")
        }
      }
    }

    item {
      PanelCard(modifier = Modifier.iosStaggeredReveal(1).testTag("speech_input_mode_card")) {
        Text(
          text = "Speech Input (Whisper Flow)",
          style = MaterialTheme.typography.titleMedium,
          fontWeight = FontWeight.Bold,
        )
        Text(
          text = "Claude / Wispr-Flow live streaming transcript bar with partial-speech recovery and optional Groq Whisper HD fallback.",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        SpeechInputMode.entries.forEach { mode ->
          Row(
            modifier = Modifier.fillMaxWidth().iosBouncePress(pressedScale = 0.98f),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            RadioButton(
              selected = preferences.speechInputMode == mode,
              onClick = { onSelectSpeechInputMode(mode) },
              modifier = Modifier.testTag("speech_mode_${mode.id}"),
            )
            Column(modifier = Modifier.weight(1f)) {
              Text(mode.label, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
              Text(
                mode.description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
        }
      }
    }

    item {
      PanelCard(
        modifier = Modifier.iosStaggeredReveal(2).testTag("wake_word_card"),
        shimmerEnabled = wakeWordActive,
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.weight(1f),
          ) {
            Icon(
              imageVector = Icons.Default.RecordVoiceOver,
              contentDescription = null,
              tint = if (wakeWordActive) SuccessGreen else MaterialTheme.colorScheme.primary,
            )
            Column {
              Text(
                text = "Wake Word Detection",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
              )
              AnimatedContent(
                targetState =
                  when {
                    !preferences.wakeWordEnabled -> "Paused"
                    !micGranted -> "Microphone permission needed"
                    wakeWordActive -> wakeStatusText
                    else -> "Tap Test or Summon Buddy to listen"
                  },
                transitionSpec = { iosStatusContentTransform() },
                label = "wake_status_anim",
              ) { status ->
                Text(
                  text = status,
                  style = MaterialTheme.typography.bodySmall,
                  color =
                    if (wakeWordActive && preferences.wakeWordEnabled) SuccessGreen
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
          }
          Switch(
            checked = preferences.wakeWordEnabled,
            onCheckedChange = { wantEnable ->
              if (wantEnable && !micGranted) {
                micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
              } else {
                onToggleWakeWord(wantEnable)
              }
            },
            modifier = Modifier.testTag("wake_word_toggle"),
          )
        }

        // Live audio wave + Test Wake button row
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            IosAudioWaveBars(
              active = wakeWordActive && preferences.wakeWordEnabled,
              level = wakeRmsLevel,
              accentColor = if (wakeWordActive) SuccessGreen else MaterialTheme.colorScheme.primary,
            )
            Text(
              text = if (wakeWordActive) "Mic live" else "Standby",
              style = MaterialTheme.typography.labelMedium,
              color = if (wakeWordActive) SuccessGreen else MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }

          OutlinedButton(
            onClick = {
              if (!micGranted) {
                micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
              } else {
                onTestWakeWord()
              }
            },
            shape = CircleShape,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)),
            modifier = Modifier.iosBouncePress(pressedScale = 0.93f).testTag("test_wake_word_button"),
          ) {
            Icon(
              imageVector = Icons.Default.Hearing,
              contentDescription = null,
              modifier = Modifier.size(16.dp),
              tint = MaterialTheme.colorScheme.primary,
            )
            Spacer(Modifier.size(6.dp))
            Text(
              text = if (wakeWordActive) "Restart Listener" else "Listen & Test",
              style = MaterialTheme.typography.labelMedium,
              color = MaterialTheme.colorScheme.primary,
            )
          }
        }

        AnimatedVisibility(
          visible = wakeLastHeard.isNotBlank(),
          enter = iosAccordionEnter(),
          exit = iosAccordionExit(),
        ) {
          Box(modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))) {
            IosGlassPill(
              text = "Last heard: \"$wakeLastHeard\"",
              accentColor = MaterialTheme.colorScheme.primary,
              dotVisible = true,
            )
          }
        }

        Text(
          text = "Offline-first with automatic Android STT fallback (zero API credit burn). Say any companion or AI name:",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        val wakeExamples = remember { WakeWordMatcher.supportedExamples() }
        FlowRow(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(6.dp),
          verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          wakeExamples.forEach { phrase ->
            Surface(
              shape = RoundedCornerShape(999.dp),
              color = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f),
              border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
              modifier = Modifier.iosBouncePress(pressedScale = 0.93f),
            ) {
              Text(
                text = phrase,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
              )
            }
          }
        }

        var customWakeInput by remember(preferences.customWakeName) {
          mutableStateOf(preferences.customWakeName)
        }
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          OutlinedTextField(
            value = customWakeInput,
            onValueChange = { customWakeInput = it },
            label = { Text("Custom wake name (optional)") },
            placeholder = { Text("e.g., Nova or Jarvis (blank = Roamies)") },
            singleLine = true,
            modifier = Modifier.weight(1f).testTag("custom_wake_name_input"),
          )
          OutlinedButton(
            onClick = { onSaveCustomWakeName(customWakeInput) },
            modifier = Modifier.testTag("save_custom_wake_name_button"),
          ) {
            Text(if (customWakeInput.isBlank()) "Reset" else "Save")
          }
        }
      }
    }

    item {
      PanelCard(modifier = Modifier.testTag("gemini_speech_card")) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(
            text = "Gemini Voice & Image API",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
          )
          StatusChip(
            granted = apiKeys.geminiApiKey.isNotBlank(),
            positiveLabel = "Key Ready",
            negativeLabel = "Needed",
          )
        }
        Text(
          text = "Your Gemini API key powers both neural speech generation (Charon / Puck) and AI image generation inside Explain Cards, while Groq handles thinking & text output.",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        Text(
          text = "Select Gemini Voice",
          style = MaterialTheme.typography.labelLarge,
          color = MaterialTheme.colorScheme.primary,
        )
        FlowRow(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          GeminiTtsVoice.entries.forEach { voice ->
            FilterChip(
              selected = preferences.geminiTtsVoice == voice,
              onClick = { onSelectGeminiVoice(voice) },
              colors = roamiesChipColors(),
              label = { Text(voice.displayLabel) },
              modifier = Modifier.testTag("gemini_voice_${voice.voiceName.lowercase()}"),
            )
          }
        }

        OutlinedTextField(
          value = geminiKeyInput,
          onValueChange = { geminiKeyInput = it },
          label = { Text("Gemini Speech API Key") },
          leadingIcon = { Icon(Icons.Default.Key, contentDescription = null) },
          trailingIcon = {
            IconButton(onClick = { revealGemini = !revealGemini }) {
              Icon(
                imageVector = if (revealGemini) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                contentDescription = "Toggle Gemini key visibility",
              )
            }
          },
          visualTransformation =
            if (revealGemini) VisualTransformation.None else PasswordVisualTransformation(),
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("gemini_speech_key_input"),
        )

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          OutlinedButton(
            onClick = { onSaveGeminiKey(geminiKeyInput) },
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            modifier = Modifier.weight(1f).testTag("save_gemini_key_button"),
          ) {
            Text("Save Key")
          }
          Button(
            onClick = { onTestGeminiSpeech(geminiKeyInput) },
            enabled = geminiSpeechTestState !is ConnectionTestState.Testing,
            modifier = Modifier.weight(1f).testTag("test_gemini_speech_button"),
          ) {
            if (geminiSpeechTestState is ConnectionTestState.Testing) {
              CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
            } else {
              Text("Test TTS")
            }
          }
          OutlinedButton(
            onClick = { onTestGeminiImage(geminiKeyInput) },
            enabled = geminiImageTestState !is ConnectionTestState.Testing,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.6f)),
            modifier = Modifier.weight(1f).testTag("test_gemini_image_button"),
          ) {
            if (geminiImageTestState is ConnectionTestState.Testing) {
              CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
            } else {
              Text("Test Image")
            }
          }
        }

        when (geminiSpeechTestState) {
          is ConnectionTestState.Success ->
            Text(
              text = geminiSpeechTestState.message,
              color = SuccessGreen,
              style = MaterialTheme.typography.bodySmall,
            )
          is ConnectionTestState.Error ->
            Text(
              text = geminiSpeechTestState.message,
              color = MaterialTheme.colorScheme.error,
              style = MaterialTheme.typography.bodySmall,
            )
          else -> Unit
        }
        when (geminiImageTestState) {
          is ConnectionTestState.Success ->
            Text(
              text = geminiImageTestState.message,
              color = SuccessGreen,
              style = MaterialTheme.typography.bodySmall,
            )
          is ConnectionTestState.Error ->
            Text(
              text = geminiImageTestState.message,
              color = MaterialTheme.colorScheme.error,
              style = MaterialTheme.typography.bodySmall,
            )
          else -> Unit
        }
      }
    }

    item {
      PanelCard(modifier = Modifier.testTag("fish_audio_card")) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(
            text = "Fish Audio Credentials",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
          )
          StatusChip(
            granted = apiKeys.fishAudioApiKey.isNotBlank(),
            positiveLabel = "Saved",
            negativeLabel = "Optional",
          )
        }
        OutlinedTextField(
          value = fishKeyInput,
          onValueChange = { fishKeyInput = it },
          label = { Text("Fish Audio API Key") },
          trailingIcon = {
            IconButton(onClick = { revealFish = !revealFish }) {
              Icon(
                imageVector = if (revealFish) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                contentDescription = "Toggle Fish key visibility",
              )
            }
          },
          visualTransformation =
            if (revealFish) VisualTransformation.None else PasswordVisualTransformation(),
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
          value = fishRefInput,
          onValueChange = { fishRefInput = it },
          label = { Text("Voice Reference ID (Optional)") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )
        OutlinedButton(
          onClick = { onSaveFishCredentials(fishKeyInput, fishRefInput) },
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Text("Save Fish Audio Credentials")
        }
      }
    }
  }
}
