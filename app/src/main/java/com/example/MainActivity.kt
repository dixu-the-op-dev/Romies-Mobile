package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Hub
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.data.model.OverlayRuntimeState
import com.example.ui.RoamiesViewModel
import com.example.ui.screens.AbilitiesPanelScreen
import com.example.ui.screens.ActivityMemoryScreen
import com.example.ui.screens.BehaviorPanelScreen
import com.example.ui.screens.GeneralAboutPanelScreen
import com.example.ui.screens.ModelPanelScreen
import com.example.ui.screens.VoicePanelScreen
import com.example.ui.theme.RoamiesMobileTheme
import com.example.ui.theme.SuccessGreen
import com.example.ui.theme.WarningAmber

private enum class RoamiesPanelSection(
  val route: String,
  val label: String,
  val shortLabel: String,
  val icon: ImageVector,
) {
  ACTIVITY("activity", "Activity & Memory", "Memory", Icons.Filled.Psychology),
  ABILITIES("abilities", "Abilities", "Abilities", Icons.Filled.AutoAwesome),
  MODEL("model", "Model", "Model", Icons.Filled.Hub),
  VOICE("voice", "Voice", "Voice", Icons.Filled.GraphicEq),
  BEHAVIOR("behavior", "Behavior", "Behavior", Icons.Filled.Build),
  GENERAL("general", "General & About", "General", Icons.Filled.Tune),
}

class MainActivity : ComponentActivity() {
  private val viewModel: RoamiesViewModel by viewModels()

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()
    setContent {
      val preferences by viewModel.preferences.collectAsStateWithLifecycle()
      val apiKeys by viewModel.apiKeys.collectAsStateWithLifecycle()
      val permissions by viewModel.permissions.collectAsStateWithLifecycle()
      val overlayState by viewModel.overlayState.collectAsStateWithLifecycle()
      val audioAmplitude by viewModel.audioAmplitude.collectAsStateWithLifecycle()
      val gyroLevel by viewModel.gyroLevel.collectAsStateWithLifecycle()
      val wakeWordActive by viewModel.wakeWordActive.collectAsStateWithLifecycle()
      val modelTestState by viewModel.modelTestState.collectAsStateWithLifecycle()
      val geminiSpeechTestState by viewModel.geminiSpeechTestState.collectAsStateWithLifecycle()
      val geminiImageTestState by viewModel.geminiImageTestState.collectAsStateWithLifecycle()
      val latestResponse by viewModel.latestResponse.collectAsStateWithLifecycle()
      val isAskingInApp by viewModel.isAskingInApp.collectAsStateWithLifecycle()
      val memories by viewModel.memories.collectAsStateWithLifecycle()
      val reminders by viewModel.reminders.collectAsStateWithLifecycle()
      val skills by viewModel.skills.collectAsStateWithLifecycle()
      val mcpServers by viewModel.mcpServers.collectAsStateWithLifecycle()
      val isDiscoveringMcp by viewModel.isDiscoveringMcp.collectAsStateWithLifecycle()
      val offlineStatus by viewModel.offlineModelStatus.collectAsStateWithLifecycle()
      val recentChats by viewModel.recentChats.collectAsStateWithLifecycle()
      val notice by viewModel.uiNotice.collectAsStateWithLifecycle()

      RoamiesMobileTheme(themeMode = preferences.themeMode) {
        RoamiesPanelShell(
          overlayState = overlayState,
          notice = notice,
          onClearNotice = { viewModel.clearNotice() },
          activityContent = {
            ActivityMemoryScreen(
              preferences = preferences,
              permissions = permissions,
              overlayState = overlayState,
              audioAmplitude = audioAmplitude,
              latestResponse = latestResponse,
              isAskingInApp = isAskingInApp,
              memories = memories,
              recentChats = recentChats,
              onSummonOrToggle = { viewModel.summonOrToggleBuddy() },
              onSnooze5Min = { viewModel.snoozeBuddy5Min() },
              onClearDrawings = { viewModel.clearScreenDrawings() },
              onRequestScreenVision = viewModel::requestScreenVisionFromApp,
              onRefreshPermissions = viewModel::refreshPermissions,
              onAskInApp = viewModel::askInApp,
              onAddMemory = viewModel::addMemory,
              onUpdateMemory = viewModel::updateMemory,
              onDeleteMemory = viewModel::deleteMemory,
            )
          },
          abilitiesContent = {
            AbilitiesPanelScreen(
              preferences = preferences,
              permissions = permissions,
              reminders = reminders,
              skills = skills,
              mcpServers = mcpServers,
              isDiscoveringMcp = isDiscoveringMcp,
              onToggleScreenVision = viewModel::setScreenVisionEnabled,
              onToggleRemindersMemory = viewModel::setRemindersMemoryEnabled,
              onToggleOpenAppsUrls = viewModel::setOpenAppsUrlsEnabled,
              onToggleWebSearch = viewModel::setWebSearchEnabled,
              onToggleAccessibilityControl = viewModel::setAccessibilityControlEnabled,
              onRequestScreenVision = viewModel::requestScreenVisionFromApp,
              onAddReminder = viewModel::addReminder,
              onToggleReminderCompleted = viewModel::toggleReminderCompleted,
              onDeleteReminder = viewModel::deleteReminder,
              onAddSkill = viewModel::addSkill,
              onDeleteSkill = viewModel::deleteSkill,
              onAddMcpServer = viewModel::addAndDiscoverMcpServer,
              onConnectPresetMcpServer = viewModel::connectPresetMcpServer,
              onRefreshMcpTools = viewModel::refreshMcpServerTools,
              onToggleMcpServer = viewModel::toggleMcpServer,
              onDeleteMcpServer = viewModel::deleteMcpServer,
            )
          },
          modelContent = {
            ModelPanelScreen(
              preferences = preferences,
              apiKeys = apiKeys,
              modelTestState = modelTestState,
              offlineStatus = offlineStatus,
              onSelectProvider = viewModel::setLlmProvider,
              onSelectModelId = viewModel::setModelId,
              onSetCustomBaseUrl = viewModel::setCustomBaseUrl,
              onSaveProviderKey = viewModel::saveProviderKey,
              onTestConnection = viewModel::testModelConnection,
              onDownloadOfflineModel = viewModel::downloadOfflineModel,
              onImportOfflineModel = viewModel::importOfflineModel,
              onDeleteOfflineModel = viewModel::deleteOfflineModel,
            )
          },
          voiceContent = {
            VoicePanelScreen(
              preferences = preferences,
              apiKeys = apiKeys,
              wakeWordActive = wakeWordActive,
              micGranted = permissions.micGranted,
              geminiSpeechTestState = geminiSpeechTestState,
              geminiImageTestState = geminiImageTestState,
              onSelectVoiceMode = viewModel::setVoiceOutputMode,
              onSelectSpeechInputMode = viewModel::setSpeechInputMode,
              onToggleWakeWord = { enabled ->
                viewModel.setWakeWordEnabled(enabled)
                viewModel.refreshPermissions()
              },
              onSelectGeminiVoice = viewModel::setGeminiTtsVoice,
              onSaveGeminiKey = viewModel::saveGeminiSpeechKey,
              onTestGeminiSpeech = viewModel::testGeminiSpeechConnection,
              onTestGeminiImage = viewModel::testGeminiImageConnection,
              onSaveFishCredentials = viewModel::saveFishAudioCredentials,
              onTestVoiceOutput = viewModel::testVoiceOutput,
            )
          },
          behaviorContent = {
            BehaviorPanelScreen(
              preferences = preferences,
              overlayState = overlayState,
              audioAmplitude = audioAmplitude,
              gyroLevel = gyroLevel,
              onSelectCharacter = viewModel::setCharacter,
              onSelectSize = viewModel::setBuddySize,
              onChangeLedGlow = viewModel::setLedGlowIntensity,
              onChangeCursorSpeed = viewModel::setCursorSpeed,
              onSelectGyroscopicMode = viewModel::setGyroscopicMode,
              onToggleStartOnBoot = viewModel::setStartOnBoot,
              onToggleBuddyTouchThrough = viewModel::setBuddyTouchThrough,
              onSummonOrToggle = { viewModel.summonOrToggleBuddy() },
              onSnooze5Min = { viewModel.snoozeBuddy5Min() },
            )
          },
          generalContent = {
            GeneralAboutPanelScreen(
              preferences = preferences,
              onSelectTheme = viewModel::setThemeMode,
              onChangeOpacity = viewModel::setOverlayOpacity,
              onToggleLearnSkills = viewModel::setLearnSkillsEnabled,
              onToggleStartOnBoot = viewModel::setStartOnBoot,
              onBuildExportJson = viewModel::buildExportJson,
              onClearMemory = viewModel::clearAllMemory,
            )
          },
        )
      }
    }
  }

  override fun onResume() {
    super.onResume()
    viewModel.refreshPermissions()
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun RoamiesPanelShell(
  overlayState: OverlayRuntimeState,
  notice: String?,
  onClearNotice: () -> Unit,
  activityContent: @Composable () -> Unit,
  abilitiesContent: @Composable () -> Unit,
  modelContent: @Composable () -> Unit,
  voiceContent: @Composable () -> Unit,
  behaviorContent: @Composable () -> Unit,
  generalContent: @Composable () -> Unit,
) {
  val navController = rememberNavController()
  val navBackStackEntry by navController.currentBackStackEntryAsState()
  val currentRoute = navBackStackEntry?.destination?.route ?: RoamiesPanelSection.ACTIVITY.route
  val snackbarHostState = remember { SnackbarHostState() }

  LaunchedEffect(notice) {
    if (!notice.isNullOrBlank()) {
      snackbarHostState.showSnackbar(notice)
      onClearNotice()
    }
  }

  val navigateSection: (RoamiesPanelSection) -> Unit = { section ->
    navController.navigate(section.route) {
      popUpTo(navController.graph.findStartDestination().id) { saveState = true }
      launchSingleTop = true
      restoreState = true
    }
  }

  val primaryBottomTabs = remember {
    listOf(
      RoamiesPanelSection.ACTIVITY,
      RoamiesPanelSection.ABILITIES,
      RoamiesPanelSection.MODEL,
      RoamiesPanelSection.VOICE,
      RoamiesPanelSection.BEHAVIOR,
    )
  }

  val isDark = MaterialTheme.colorScheme.background.luminance() < 0.2f

  BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
    val useRail = maxWidth >= 600.dp

    Box(
      modifier =
        Modifier.fillMaxSize().let { base ->
          if (isDark) {
            base.background(
              Brush.radialGradient(
                colors =
                  listOf(
                    Color(0xFF0F2622),
                    MaterialTheme.colorScheme.background,
                  ),
                center = Offset(320f, 120f),
                radius = 1200f,
              )
            )
          } else {
            base.background(MaterialTheme.colorScheme.background)
          }
        }
    ) {
      Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        containerColor = Color.Transparent,
        topBar = {
          TopAppBar(
            title = {
              Column {
                Text(
                  text = "Roamies Mobile",
                  style = MaterialTheme.typography.titleLarge,
                  fontWeight = FontWeight.Bold,
                )
                Text(
                  text = "CONTROL PANEL",
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.primary,
                )
              }
            },
            actions = {
              StatusPill(state = overlayState, modifier = Modifier.padding(end = 4.dp))
              if (!useRail) {
                IconButton(
                  onClick = { navigateSection(RoamiesPanelSection.GENERAL) },
                  modifier = Modifier.padding(end = 6.dp).testTag("nav_general"),
                ) {
                  Icon(
                    imageVector = Icons.Filled.Tune,
                    contentDescription = "General & About",
                    tint =
                      if (currentRoute == RoamiesPanelSection.GENERAL.route)
                        MaterialTheme.colorScheme.primary
                      else MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
              }
            },
            colors =
              TopAppBarDefaults.topAppBarColors(
                containerColor = Color.Transparent,
                titleContentColor = MaterialTheme.colorScheme.onBackground,
              ),
          )
        },
        bottomBar = {
          if (!useRail) {
            FloatingLiquidGlassBottomBar(
              sections = primaryBottomTabs,
              currentRoute = currentRoute,
              onSelect = navigateSection,
            )
          }
        },
      ) { innerPadding ->
        Row(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
          if (useRail) {
            NavigationRail(
              containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
              modifier = Modifier.testTag("panel_navigation_rail"),
            ) {
              RoamiesPanelSection.entries.forEach { section ->
                val selected = currentRoute == section.route
                NavigationRailItem(
                  selected = selected,
                  onClick = { navigateSection(section) },
                  icon = {
                    Icon(imageVector = section.icon, contentDescription = section.label)
                  },
                  label = { Text(section.shortLabel) },
                  modifier = Modifier.testTag("rail_${section.route}"),
                )
              }
            }
          }

          NavHost(
            navController = navController,
            startDestination = RoamiesPanelSection.ACTIVITY.route,
            modifier = Modifier.weight(1f).fillMaxSize(),
          ) {
            composable(RoamiesPanelSection.ACTIVITY.route) { activityContent() }
            composable(RoamiesPanelSection.ABILITIES.route) { abilitiesContent() }
            composable(RoamiesPanelSection.MODEL.route) { modelContent() }
            composable(RoamiesPanelSection.VOICE.route) { voiceContent() }
            composable(RoamiesPanelSection.BEHAVIOR.route) { behaviorContent() }
            composable(RoamiesPanelSection.GENERAL.route) { generalContent() }
          }
        }
      }
    }
  }
}

@Composable
private fun FloatingLiquidGlassBottomBar(
  sections: List<RoamiesPanelSection>,
  currentRoute: String,
  onSelect: (RoamiesPanelSection) -> Unit,
) {
  val isDark = MaterialTheme.colorScheme.background.luminance() < 0.2f
  val barBg = if (isDark) Color(0xE00D171C) else MaterialTheme.colorScheme.surface.copy(alpha = 0.94f)
  val borderCol =
    if (isDark) MaterialTheme.colorScheme.primary.copy(alpha = 0.34f)
    else MaterialTheme.colorScheme.outline

  Box(
    modifier =
      Modifier.fillMaxWidth()
        .navigationBarsPadding()
        .padding(horizontal = 14.dp, vertical = 10.dp),
    contentAlignment = Alignment.Center,
  ) {
    Surface(
      shape = RoundedCornerShape(26.dp),
      color = barBg,
      border = BorderStroke(1.dp, borderCol),
      shadowElevation = 14.dp,
      modifier = Modifier.fillMaxWidth().testTag("panel_mobile_bottom_bar"),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        sections.forEach { section ->
          val selected = currentRoute == section.route
          val itemBg =
            if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.18f)
            else Color.Transparent
          val contentTint =
            if (selected) MaterialTheme.colorScheme.primary
            else MaterialTheme.colorScheme.onSurfaceVariant

          Column(
            modifier =
              Modifier.weight(1f)
                .clip(RoundedCornerShape(18.dp))
                .background(itemBg)
                .clickable { onSelect(section) }
                .padding(vertical = 6.dp, horizontal = 2.dp)
                .testTag("nav_${section.route}"),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp),
          ) {
            Icon(
              imageVector = section.icon,
              contentDescription = section.label,
              tint = contentTint,
              modifier = Modifier.size(20.dp),
            )
            Text(
              text = section.shortLabel,
              color = contentTint,
              fontSize = 10.sp,
              fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
        }
      }
    }
  }
}

@Composable
private fun StatusPill(state: OverlayRuntimeState, modifier: Modifier = Modifier) {
  val accent =
    when (state) {
      OverlayRuntimeState.OFF -> MaterialTheme.colorScheme.onSurfaceVariant
      OverlayRuntimeState.ACTIVE -> SuccessGreen
      OverlayRuntimeState.SNOOZED,
      OverlayRuntimeState.LISTENING,
      OverlayRuntimeState.THINKING -> WarningAmber
      OverlayRuntimeState.ACTING,
      OverlayRuntimeState.GUIDING -> MaterialTheme.colorScheme.primary
    }

  Surface(
    shape = RoundedCornerShape(999.dp),
    color = accent.copy(alpha = 0.14f),
    border = BorderStroke(1.dp, accent.copy(alpha = 0.6f)),
    modifier = modifier.testTag("top_status_pill"),
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      Surface(shape = CircleShape, color = accent, modifier = Modifier.size(8.dp)) {}
      Text(
        text = state.label,
        style = MaterialTheme.typography.labelLarge,
        color = accent,
      )
    }
  }
}
