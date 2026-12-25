package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.data.model.CompanionCharacter
import com.example.data.model.OverlayRuntimeState
import com.example.ui.RoamiesViewModel
import com.example.ui.components.IosAmbientMeshBackground
import com.example.ui.components.IosFloatingGlassTabBar
import com.example.ui.components.IosTabItem
import com.example.ui.screens.AbilitiesPanelScreen
import com.example.ui.screens.ActivityMemoryScreen
import com.example.ui.screens.BehaviorPanelScreen
import com.example.ui.screens.FirstLaunchSetupDialog
import com.example.ui.screens.GeneralAboutPanelScreen
import com.example.ui.screens.ModelPanelScreen
import com.example.ui.screens.VoicePanelScreen
import com.example.ui.theme.LocalIosGlassTokens
import com.example.ui.theme.RoamiesMobileTheme
import com.example.ui.theme.SuccessGreen
import com.example.ui.theme.WarningAmber
import com.example.ui.theme.iosBouncePress
import com.example.ui.theme.iosIconPop
import com.example.ui.theme.iosNavEnter
import com.example.ui.theme.iosNavExit
import com.example.ui.theme.iosStatusContentTransform
import com.example.ui.theme.rememberIosBreathAlpha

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
      val routerEndpoints by viewModel.routerEndpoints.collectAsStateWithLifecycle()
      val creditSaverStats by viewModel.creditSaverStats.collectAsStateWithLifecycle()
      val isDiscoveringOpenRouter by viewModel.isDiscoveringOpenRouter.collectAsStateWithLifecycle()
      val openRouterFreeModels by viewModel.openRouterFreeModels.collectAsStateWithLifecycle()
      val permissions by viewModel.permissions.collectAsStateWithLifecycle()
      val overlayState by viewModel.overlayState.collectAsStateWithLifecycle()
      val audioAmplitude by viewModel.audioAmplitude.collectAsStateWithLifecycle()
      val gyroLevel by viewModel.gyroLevel.collectAsStateWithLifecycle()
      val wakeWordActive by viewModel.wakeWordActive.collectAsStateWithLifecycle()
      val wakeStatusText by viewModel.wakeStatusText.collectAsStateWithLifecycle()
      val wakeLastHeard by viewModel.wakeLastHeard.collectAsStateWithLifecycle()
      val wakeRmsLevel by viewModel.wakeRmsLevel.collectAsStateWithLifecycle()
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
      val showFirstLaunchWizard by viewModel.showFirstLaunchWizard.collectAsStateWithLifecycle()
      val activeFocusBlock by viewModel.activeFocusBlock.collectAsStateWithLifecycle()

      val isSkydive = preferences.character == CompanionCharacter.SKYDIVE
      RoamiesMobileTheme(
        themeMode = preferences.themeMode,
        isSkydiveMinimal = isSkydive,
      ) {
        RoamiesPanelShell(
          overlayState = overlayState,
          isSkydiveMinimal = isSkydive,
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
              activeFocusBlock = activeFocusBlock,
              onStartFocusBlock = viewModel::startFocusBlock,
              onStopFocusBlock = viewModel::stopFocusBlock,
              onSaveFocusDistractions = viewModel::setFocusDistractions,
              onToggleMorningBriefing = viewModel::setMorningBriefingEnabled,
              onRunMorningBriefingNow = viewModel::runMorningBriefingNow,
              onToggleSafetyGuard = viewModel::setSafetyGuardEnabled,
            )
          },
          modelContent = {
            ModelPanelScreen(
              preferences = preferences,
              apiKeys = apiKeys,
              modelTestState = modelTestState,
              offlineStatus = offlineStatus,
              routerEndpoints = routerEndpoints,
              creditSaverStats = creditSaverStats,
              isDiscoveringOpenRouter = isDiscoveringOpenRouter,
              openRouterFreeModels = openRouterFreeModels,
              onSelectProvider = viewModel::setLlmProvider,
              onSelectModelId = viewModel::setModelId,
              onSetCustomBaseUrl = viewModel::setCustomBaseUrl,
              onSaveProviderKey = viewModel::saveProviderKey,
              onTestConnection = viewModel::testModelConnection,
              onDownloadOfflineModel = viewModel::downloadOfflineModel,
              onImportOfflineModel = viewModel::importOfflineModel,
              onDeleteOfflineModel = viewModel::deleteOfflineModel,
              onToggleCreditSaver = viewModel::setCreditSaverEnabled,
              onToggleGrokCreditSaver = viewModel::setGrokCreditSaverEnabled,
              onToggleUiTreeFirst = viewModel::setUiTreeFirstEnabled,
              onToggleFrameDiff = viewModel::setFrameDiffEnabled,
              onToggleGeminiLive = viewModel::setGeminiLiveModeEnabled,
              onChangeMaxAgentSteps = viewModel::setMaxAgentSteps,
              onResetCreditSaverStats = viewModel::resetCreditSaverStats,
              onUpsertRouter = viewModel::upsertRouterEndpoint,
              onToggleRouter = viewModel::toggleRouterEndpoint,
              onDeleteRouter = viewModel::deleteRouterEndpoint,
              onClearRouterCooldown = viewModel::clearRouterCooldown,
              onDiscoverOpenRouterFree = viewModel::discoverOpenRouterFreeModels,
            )
          },
          voiceContent = {
            VoicePanelScreen(
              preferences = preferences,
              apiKeys = apiKeys,
              wakeWordActive = wakeWordActive,
              wakeStatusText = wakeStatusText,
              wakeLastHeard = wakeLastHeard,
              wakeRmsLevel = wakeRmsLevel,
              micGranted = permissions.micGranted,
              geminiSpeechTestState = geminiSpeechTestState,
              geminiImageTestState = geminiImageTestState,
              onSelectVoiceMode = viewModel::setVoiceOutputMode,
              onSelectSpeechInputMode = viewModel::setSpeechInputMode,
              onToggleWakeWord = { enabled ->
                viewModel.setWakeWordEnabled(enabled)
                viewModel.refreshPermissions()
              },
              onTestWakeWord = viewModel::armInAppWakeWordTest,
              onSelectGeminiVoice = viewModel::setGeminiTtsVoice,
              onSaveGeminiKey = viewModel::saveGeminiSpeechKey,
              onTestGeminiSpeech = viewModel::testGeminiSpeechConnection,
              onTestGeminiImage = viewModel::testGeminiImageConnection,
              onSaveFishCredentials = viewModel::saveFishAudioCredentials,
              onTestVoiceOutput = viewModel::testVoiceOutput,
              onSaveCustomWakeName = viewModel::setCustomWakeName,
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
              onSelectActionSpeedMode = viewModel::setActionSpeedMode,
              onToggleTopNotchPinned = viewModel::setTopNotchPinned,
              onToggleLowRamMode = viewModel::setLowRamModeEnabled,
            )
          },
          generalContent = {
            GeneralAboutPanelScreen(
              preferences = preferences,
              onSelectTheme = viewModel::setThemeMode,
              onChangeOpacity = viewModel::setOverlayOpacity,
              onToggleLearnSkills = viewModel::setLearnSkillsEnabled,
              onToggleStartOnBoot = viewModel::setStartOnBoot,
              onOpenSetupWizard = viewModel::openSetupWizard,
              onBuildExportJson = viewModel::buildExportJson,
              onClearMemory = viewModel::clearAllMemory,
              onBuildDiagnosticsReport = viewModel::buildDiagnosticsReport,
            )
          },
        )

        if (showFirstLaunchWizard) {
          FirstLaunchSetupDialog(
            preferences = preferences,
            apiKeys = apiKeys,
            permissions = permissions,
            onRefreshPermissions = viewModel::refreshPermissions,
            onRequestScreenVision = viewModel::requestScreenVisionFromApp,
            onSelectCharacter = viewModel::setCharacter,
            onSelectProvider = viewModel::setLlmProvider,
            onSaveProviderKey = viewModel::saveProviderKey,
            onToggleWakeWord = viewModel::setWakeWordEnabled,
            onToggleAccessibilityControl = viewModel::setAccessibilityControlEnabled,
            onSelectGyroscopicMode = viewModel::setGyroscopicMode,
            onSkipSetup = { viewModel.completeFirstLaunchSetup(summonBuddyAfter = false) },
            onCompleteSetup = { summon ->
              viewModel.completeFirstLaunchSetup(summonBuddyAfter = summon)
            },
          )
        }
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
  isSkydiveMinimal: Boolean,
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
  val tokens = LocalIosGlassTokens.current

  LaunchedEffect(notice) {
    if (!notice.isNullOrBlank()) {
      snackbarHostState.showSnackbar(notice)
      onClearNotice()
    }
  }

  val navigateByRoute: (String) -> Unit = { route ->
    navController.navigate(route) {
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
    ).map { IosTabItem(it.route, it.label, it.shortLabel, it.icon) }
  }

  val activeSection =
    RoamiesPanelSection.entries.firstOrNull { it.route == currentRoute }
      ?: RoamiesPanelSection.ACTIVITY

  BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
    val useRail = maxWidth >= 600.dp

    IosAmbientMeshBackground {
      Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        containerColor = Color.Transparent,
        contentColor = MaterialTheme.colorScheme.onBackground,
        topBar = {
          TopAppBar(
            title = {
              Column(verticalArrangement = Arrangement.spacedBy(0.dp)) {
                Text(
                  text = if (isSkydiveMinimal) "Skydive" else "Roamies",
                  style = MaterialTheme.typography.headlineSmall,
                  fontWeight = FontWeight.Bold,
                  color = MaterialTheme.colorScheme.onBackground,
                )
                AnimatedContent(
                  targetState = activeSection.label,
                  transitionSpec = { iosStatusContentTransform() },
                  label = "header_subtitle_swap",
                ) { subtitle ->
                  Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
              }
            },
            actions = {
              StatusPill(state = overlayState, modifier = Modifier.padding(end = 6.dp))
              if (!useRail) {
                val isGeneral = currentRoute == RoamiesPanelSection.GENERAL.route
                Surface(
                  shape = CircleShape,
                  color =
                    if (isGeneral) MaterialTheme.colorScheme.primaryContainer
                    else tokens.glassFillTop,
                  border = BorderStroke(1.dp, tokens.glassBorderTop.copy(alpha = 0.45f)),
                  modifier = Modifier.padding(end = 10.dp).iosBouncePress(pressedScale = 0.90f),
                ) {
                  IconButton(
                    onClick = { navigateByRoute(RoamiesPanelSection.GENERAL.route) },
                    modifier = Modifier.testTag("nav_general"),
                  ) {
                    Icon(
                      imageVector = Icons.Filled.Tune,
                      contentDescription = "General & About",
                      tint =
                        if (isGeneral) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                      modifier = Modifier.size(20.dp).iosIconPop(isGeneral),
                    )
                  }
                }
              }
            },
            colors =
              TopAppBarDefaults.topAppBarColors(
                containerColor = Color.Transparent,
                titleContentColor = MaterialTheme.colorScheme.onBackground,
                actionIconContentColor = MaterialTheme.colorScheme.onBackground,
              ),
          )
        },
        bottomBar = {
          if (!useRail) {
            IosFloatingGlassTabBar(
              items = primaryBottomTabs,
              currentRoute = currentRoute,
              onSelect = { item -> navigateByRoute(item.route) },
              modifier = Modifier.navigationBarsPadding(),
            )
          }
        },
      ) { innerPadding ->
        Row(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
          if (useRail) {
            NavigationRail(
              containerColor = tokens.glassBarFill,
              contentColor = MaterialTheme.colorScheme.onSurface,
              modifier = Modifier.testTag("panel_navigation_rail"),
            ) {
              RoamiesPanelSection.entries.forEach { section ->
                val selected = currentRoute == section.route
                NavigationRailItem(
                  selected = selected,
                  onClick = { navigateByRoute(section.route) },
                  icon = {
                    Icon(
                      imageVector = section.icon,
                      contentDescription = section.label,
                      modifier = Modifier.iosIconPop(selected),
                    )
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
            enterTransition = { iosNavEnter(forward = true) },
            exitTransition = { iosNavExit(forward = true) },
            popEnterTransition = { iosNavEnter(forward = false) },
            popExitTransition = { iosNavExit(forward = false) },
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
private fun StatusPill(state: OverlayRuntimeState, modifier: Modifier = Modifier) {
  val tokens = LocalIosGlassTokens.current
  val accent by
    animateColorAsState(
      targetValue =
        when (state) {
          OverlayRuntimeState.OFF -> MaterialTheme.colorScheme.onSurfaceVariant
          OverlayRuntimeState.ACTIVE -> SuccessGreen
          OverlayRuntimeState.SNOOZED,
          OverlayRuntimeState.LISTENING,
          OverlayRuntimeState.THINKING -> WarningAmber
          OverlayRuntimeState.ACTING,
          OverlayRuntimeState.GUIDING -> MaterialTheme.colorScheme.primary
        },
      animationSpec = tween(260),
      label = "status_pill_color",
    )
  val pulse = rememberIosBreathAlpha(min = 0.42f, max = 1f, durationMs = 1500)

  Surface(
    shape = CircleShape,
    color = tokens.glassFillTop,
    contentColor = accent,
    border = BorderStroke(1.dp, tokens.glassBorderTop.copy(alpha = 0.50f)),
    modifier = modifier.iosBouncePress(pressedScale = 0.94f).testTag("top_status_pill"),
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      Box(
        modifier =
          Modifier.size(7.dp)
            .clip(CircleShape)
            .background(
              accent.copy(alpha = if (state == OverlayRuntimeState.OFF) 0.7f else pulse)
            )
      )
      AnimatedContent(
        targetState = state.label,
        transitionSpec = { iosStatusContentTransform() },
        label = "status_label_morph",
      ) { label ->
        Text(
          text = label,
          style = MaterialTheme.typography.labelMedium,
          fontWeight = FontWeight.SemiBold,
          color = MaterialTheme.colorScheme.onSurface,
        )
      }
    }
  }
}
