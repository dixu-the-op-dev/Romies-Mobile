package com.example.ui.screens

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccessibilityNew
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Cast
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import com.example.data.local.ApiKeyState
import com.example.data.local.RoamiesPreferences
import com.example.data.model.CompanionCharacter
import com.example.data.model.GyroscopicMode
import com.example.data.model.LlmProvider
import com.example.data.model.OverlayRuntimeState
import com.example.data.model.RoamieMood
import com.example.ui.PermissionStatus
import com.example.ui.components.CompanionAvatar
import com.example.ui.theme.ComicInkOutlineDark
import com.example.ui.theme.ComicInkOutlineLight
import com.example.ui.theme.ComicShadowDark
import com.example.ui.theme.ComicShadowLight
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.SuccessGreen
import com.example.ui.theme.WarningAmber

@Composable
fun FirstLaunchSetupDialog(
  preferences: RoamiesPreferences,
  apiKeys: ApiKeyState,
  permissions: PermissionStatus,
  onRefreshPermissions: () -> Unit,
  onRequestScreenVision: () -> Unit,
  onSelectCharacter: (CompanionCharacter) -> Unit,
  onSelectProvider: (LlmProvider) -> Unit,
  onSaveProviderKey: (LlmProvider, String) -> Unit,
  onToggleWakeWord: (Boolean) -> Unit,
  onToggleAccessibilityControl: (Boolean) -> Unit,
  onSelectGyroscopicMode: (GyroscopicMode) -> Unit,
  onSkipSetup: () -> Unit,
  onCompleteSetup: (summonBuddyAfter: Boolean) -> Unit,
) {
  val context = LocalContext.current
  var step by remember { mutableIntStateOf(0) }
  var cameraGranted by remember {
    mutableStateOf(
      ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
        PackageManager.PERMISSION_GRANTED
    )
  }

  var keyDraft by remember(preferences.llmProvider) {
    mutableStateOf(apiKeys.keyForProvider(preferences.llmProvider))
  }
  var showKeyPlain by remember { mutableStateOf(false) }

  LaunchedEffect(apiKeys, preferences.llmProvider) {
    val stored = apiKeys.keyForProvider(preferences.llmProvider)
    if (stored.isNotBlank() && keyDraft.isBlank()) {
      keyDraft = stored
    }
  }

  val micLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
      onRefreshPermissions()
    }
  val notifLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
      onRefreshPermissions()
    }
  val cameraLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
      cameraGranted = granted
      onRefreshPermissions()
    }

  val isDark = MaterialTheme.colorScheme.background.luminance() < 0.25f
  val inkOutline = if (isDark) ComicInkOutlineDark else ComicInkOutlineLight
  val comicShadow = if (isDark) ComicShadowDark else ComicShadowLight
  val cardShape = RoundedCornerShape(26.dp)

  Dialog(
    onDismissRequest = onSkipSetup,
    properties =
      DialogProperties(
        usePlatformDefaultWidth = false,
        dismissOnBackPress = true,
        dismissOnClickOutside = false,
      ),
  ) {
    Box(
      modifier =
        Modifier.fillMaxWidth()
          .padding(horizontal = 16.dp, vertical = 20.dp)
          .widthIn(max = 560.dp)
    ) {
      // 2.5D Comic offset shadow
      Box(
        modifier =
          Modifier.matchParentSize()
            .offset(x = 5.dp, y = 5.dp)
            .background(comicShadow, cardShape)
      )

      Surface(
        shape = cardShape,
        color = MaterialTheme.colorScheme.surface,
        contentColor = MaterialTheme.colorScheme.onSurface,
        border = BorderStroke(2.dp, inkOutline),
        modifier = Modifier.fillMaxWidth().testTag("first_launch_setup_dialog"),
      ) {
        Column(
          modifier = Modifier.fillMaxWidth().padding(18.dp),
          verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          // Header
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            CompanionAvatar(
              character = preferences.character,
              size = 52.dp,
              runtimeState = OverlayRuntimeState.ACTIVE,
              mood = RoamieMood.EXCITED_HOP,
              showDropShadow = true,
              ledGlowIntensity = preferences.ledGlowIntensity,
            )
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
              Text(
                text = if (step == 0) "Quick Setup & Permissions" else "Companion & AI Setup",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.ExtraBold,
                color = MaterialTheme.colorScheme.onSurface,
              )
              Text(
                text =
                  if (step == 0) "STEP 1 OF 2 • GRANT SYSTEM ACCESS"
                  else "STEP 2 OF 2 • MODEL, VOICE & GESTURES",
                style = MaterialTheme.typography.labelMedium,
                fontFamily = JetBrainsMonoFontFamily,
                color = MaterialTheme.colorScheme.primary,
              )
            }
            IconButton(
              onClick = onSkipSetup,
              modifier = Modifier.testTag("wizard_close_button"),
            ) {
              Icon(
                imageVector = Icons.Default.Close,
                contentDescription = "Skip setup",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }

          // Progress bar pills
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Box(
              modifier =
                Modifier.weight(1f)
                  .height(6.dp)
                  .clip(RoundedCornerShape(999.dp))
                  .background(MaterialTheme.colorScheme.primary)
            )
            Box(
              modifier =
                Modifier.weight(1f)
                  .height(6.dp)
                  .clip(RoundedCornerShape(999.dp))
                  .background(
                    if (step == 1) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.outlineVariant
                  )
            )
          }

          HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

          // Scrollable step body
          Column(
            modifier =
              Modifier.fillMaxWidth()
                .heightIn(max = 420.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            if (step == 0) {
              Text(
                text = "Allow these permissions so Roamies can float over apps, hear wake words, see your screen or camera, and tap on your command.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )

              WizardPermissionItem(
                icon = Icons.Default.Layers,
                title = "Display Over Other Apps",
                subtitle = "Required for floating buddy & radial pixel menu",
                granted = permissions.overlayGranted,
                actionLabel = "Grant",
                testTag = "wizard_perm_overlay",
                onAction = {
                  context.startActivity(
                    Intent(
                      Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                      Uri.parse("package:${context.packageName}"),
                    )
                  )
                },
              )

              WizardPermissionItem(
                icon = Icons.Default.Mic,
                title = "Microphone",
                subtitle = "Required for Tap-to-Talk & \"Hey Romie\" wake word",
                granted = permissions.micGranted,
                actionLabel = "Allow",
                testTag = "wizard_perm_mic",
                onAction = { micLauncher.launch(Manifest.permission.RECORD_AUDIO) },
              )

              if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                WizardPermissionItem(
                  icon = Icons.Default.Notifications,
                  title = "Notifications",
                  subtitle = "Keeps the foreground sidekick alive & delivers nudges",
                  granted = permissions.notificationsGranted,
                  actionLabel = "Allow",
                  testTag = "wizard_perm_notif",
                  onAction = { notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) },
                )
              }

              WizardPermissionItem(
                icon = Icons.Default.CameraAlt,
                title = "Camera (Video Vision)",
                subtitle = "Used only when you open Video in the 3s hold menu",
                granted = cameraGranted,
                positiveLabel = "Allowed",
                negativeLabel = "Optional",
                actionLabel = "Allow",
                testTag = "wizard_perm_camera",
                onAction = { cameraLauncher.launch(Manifest.permission.CAMERA) },
              )

              WizardPermissionItem(
                icon = Icons.Default.Cast,
                title = "Screen Vision (MediaProjection)",
                subtitle = "Single-frame screen capture on 2x Tap or Screen Share",
                granted = permissions.screenVisionActive,
                positiveLabel = "Active",
                negativeLabel = "Recommended",
                actionLabel = "Enable",
                testTag = "wizard_perm_vision",
                onAction = onRequestScreenVision,
              )

              WizardPermissionItem(
                icon = Icons.Default.AccessibilityNew,
                title = "Accessibility Hands",
                subtitle =
                  if (permissions.accessibilityMalfunctioning) {
                    "Android paused Accessibility — toggle Roamies Mobile off & on in Settings"
                  } else {
                    "Enables eye-tracking and voice-commanded taps, scrolls & typing"
                  },
                granted = permissions.accessibilityConnected,
                positiveLabel = "Connected",
                negativeLabel =
                  if (permissions.accessibilityMalfunctioning) "Reset Needed" else "Recommended",
                actionLabel = if (permissions.accessibilityMalfunctioning) "Fix" else "Settings",
                testTag = "wizard_perm_a11y",
                onAction = {
                  context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
                },
              )
            } else {
              Text(
                text = "Pick your Mascot",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.Bold,
              )
              Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                CompanionCharacter.entries.forEach { character ->
                  val selected = preferences.character == character
                  Surface(
                    shape = RoundedCornerShape(14.dp),
                    color =
                      if (selected) MaterialTheme.colorScheme.primaryContainer
                      else MaterialTheme.colorScheme.surfaceVariant,
                    border =
                      BorderStroke(
                        if (selected) 2.dp else 1.dp,
                        if (selected) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.outline,
                      ),
                    modifier =
                      Modifier.defaultMinSize(minWidth = 84.dp, minHeight = 76.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { onSelectCharacter(character) }
                        .testTag("wizard_char_${character.id}"),
                  ) {
                    Column(
                      modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                      horizontalAlignment = Alignment.CenterHorizontally,
                      verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                      CompanionAvatar(
                        character = character,
                        size = 34.dp,
                        showDropShadow = false,
                        ledGlowIntensity = preferences.ledGlowIntensity,
                      )
                      Text(
                        text = character.displayName,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                      )
                    }
                  }
                }
              }

              Text(
                text = "AI Brain Provider",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.Bold,
              )
              Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
              ) {
                LlmProvider.entries.forEach { provider ->
                  FilterChip(
                    selected = preferences.llmProvider == provider,
                    onClick = { onSelectProvider(provider) },
                    colors = roamiesChipColors(),
                    label = { Text(provider.displayName) },
                    modifier = Modifier.testTag("wizard_provider_${provider.id}"),
                  )
                }
              }

              if (preferences.llmProvider != LlmProvider.CUSTOM) {
                OutlinedTextField(
                  value = keyDraft,
                  onValueChange = { keyDraft = it },
                  label = {
                    Text(
                      if (preferences.llmProvider == LlmProvider.GEMMA_ON_DEVICE)
                        "Hugging Face Token (optional for Gemma 4)"
                      else "${preferences.llmProvider.displayName} API Key"
                    )
                  },
                  placeholder = {
                    Text(
                      when (preferences.llmProvider) {
                        LlmProvider.GEMINI -> "AIza... or AQ..."
                        LlmProvider.GROQ -> "gsk_..."
                        else -> "Paste API key"
                      }
                    )
                  },
                  singleLine = true,
                  visualTransformation =
                    if (showKeyPlain) VisualTransformation.None else PasswordVisualTransformation(),
                  trailingIcon = {
                    IconButton(onClick = { showKeyPlain = !showKeyPlain }) {
                      Icon(
                        imageVector =
                          if (showKeyPlain) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                        contentDescription = if (showKeyPlain) "Hide API key" else "Show API key",
                      )
                    }
                  },
                  modifier = Modifier.fillMaxWidth().testTag("wizard_api_key_input"),
                )
              }

              Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
              ) {
                Column(
                  modifier = Modifier.fillMaxWidth().padding(12.dp),
                  verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                  Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                  ) {
                    Column(modifier = Modifier.weight(1f)) {
                      Text(
                        text = "Wake Word (\"Hey Romie\")",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                      )
                      Text(
                        text = "Hands-free wake by calling your buddy or AI model",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                      )
                    }
                    Switch(
                      checked = preferences.wakeWordEnabled,
                      onCheckedChange = onToggleWakeWord,
                      modifier = Modifier.testTag("wizard_toggle_wake_word"),
                    )
                  }

                  HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                  Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                  ) {
                    Column(modifier = Modifier.weight(1f)) {
                      Text(
                        text = "Accessibility Hands Control",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                      )
                      Text(
                        text =
                          if (permissions.accessibilityConnected)
                            "Service connected — tap/scroll/type ready"
                          else "Grant Accessibility permission in Step 1 first",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                      )
                    }
                    Switch(
                      checked = preferences.accessibilityControlEnabled,
                      onCheckedChange = onToggleAccessibilityControl,
                      modifier = Modifier.testTag("wizard_toggle_a11y"),
                    )
                  }
                }
              }

              Text(
                text = "Gyroscopic Shake-to-Wake",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.Bold,
              )
              Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
              ) {
                GyroscopicMode.entries.forEach { mode ->
                  FilterChip(
                    selected = preferences.gyroscopicMode == mode,
                    onClick = { onSelectGyroscopicMode(mode) },
                    colors = roamiesChipColors(),
                    label = { Text(mode.label) },
                    modifier = Modifier.testTag("wizard_gyro_${mode.id}"),
                  )
                }
              }
            }
          }

          HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

          // Footer actions
          if (step == 0) {
            val coreMissing: (() -> Unit)? =
              when {
                !permissions.overlayGranted -> {
                  {
                    context.startActivity(
                      Intent(
                        Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                        Uri.parse("package:${context.packageName}"),
                      )
                    )
                  }
                }
                !permissions.micGranted -> {
                  { micLauncher.launch(Manifest.permission.RECORD_AUDIO) }
                }
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                  !permissions.notificationsGranted -> {
                  { notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) }
                }
                else -> null
              }

            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              TextButton(
                onClick = onSkipSetup,
                modifier = Modifier.defaultMinSize(minHeight = 48.dp).testTag("wizard_skip_button"),
              ) {
                Text("Skip", color = MaterialTheme.colorScheme.onSurfaceVariant)
              }

              if (coreMissing != null) {
                OutlinedButton(
                  onClick = coreMissing,
                  shape = RoundedCornerShape(14.dp),
                  border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary),
                  modifier = Modifier.defaultMinSize(minHeight = 48.dp).testTag("wizard_grant_next_button"),
                ) {
                  Text("Grant Next", fontWeight = FontWeight.SemiBold)
                }
              }

              Button(
                onClick = { step = 1 },
                shape = RoundedCornerShape(14.dp),
                modifier =
                  Modifier.weight(1f).defaultMinSize(minHeight = 48.dp).testTag("wizard_next_step_button"),
              ) {
                Text("Next: Settings", fontWeight = FontWeight.Bold)
              }
            }
          } else {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              OutlinedButton(
                onClick = { step = 0 },
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier.defaultMinSize(minHeight = 48.dp).testTag("wizard_back_button"),
              ) {
                Text("Back")
              }

              Button(
                onClick = {
                  val cleanKey = keyDraft.trim()
                  if (cleanKey.isNotEmpty() && preferences.llmProvider != LlmProvider.CUSTOM) {
                    onSaveProviderKey(preferences.llmProvider, cleanKey)
                  }
                  onCompleteSetup(true)
                },
                colors =
                  ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                  ),
                shape = RoundedCornerShape(14.dp),
                modifier =
                  Modifier.weight(1f).defaultMinSize(minHeight = 48.dp).testTag("wizard_finish_button"),
              ) {
                Icon(
                  imageVector = Icons.Default.AutoAwesome,
                  contentDescription = null,
                  modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(6.dp))
                Text(
                  text =
                    if (permissions.overlayGranted) "Finish & Summon" else "Finish Setup",
                  fontWeight = FontWeight.Bold,
                )
              }
            }
          }
        }
      }
    }
  }
}

@Composable
private fun WizardPermissionItem(
  icon: ImageVector,
  title: String,
  subtitle: String,
  granted: Boolean,
  positiveLabel: String = "Granted",
  negativeLabel: String = "Required",
  actionLabel: String,
  testTag: String,
  onAction: () -> Unit,
) {
  Surface(
    shape = RoundedCornerShape(14.dp),
    color =
      if (granted) SuccessGreen.copy(alpha = 0.08f)
      else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
    border =
      BorderStroke(
        1.dp,
        if (granted) SuccessGreen.copy(alpha = 0.45f)
        else MaterialTheme.colorScheme.outline,
      ),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Icon(
        imageVector = if (granted) Icons.Default.CheckCircle else icon,
        contentDescription = null,
        tint = if (granted) SuccessGreen else MaterialTheme.colorScheme.primary,
        modifier = Modifier.size(22.dp),
      )
      Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
          text = title,
          style = MaterialTheme.typography.bodyMedium,
          fontWeight = FontWeight.SemiBold,
          color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
          text = subtitle,
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
      if (granted) {
        StatusChip(granted = true, positiveLabel = positiveLabel, negativeLabel = negativeLabel)
      } else {
        OutlinedButton(
          onClick = onAction,
          shape = RoundedCornerShape(12.dp),
          border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary),
          modifier = Modifier.defaultMinSize(minHeight = 48.dp).testTag(testTag),
        ) {
          Text(
            text = actionLabel,
            style = MaterialTheme.typography.labelLarge,
            color =
              if (negativeLabel == "Reset Needed") WarningAmber
              else MaterialTheme.colorScheme.primary,
          )
        }
      }
    }
  }
}
