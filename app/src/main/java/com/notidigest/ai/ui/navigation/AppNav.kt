package com.notidigest.ai.ui.navigation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.notidigest.ai.data.ai.AiConfig
import com.notidigest.ai.data.ai.ChatScope
import com.notidigest.ai.data.ai.ProposedRuleAction
import com.notidigest.ai.data.db.HighlightRuleEntity
import com.notidigest.ai.domain.DateRangeSelection
import com.notidigest.ai.ui.screens.AppUpdateBanner
import com.notidigest.ai.ui.screens.AppUpdateDialog
import com.notidigest.ai.ui.screens.ChatScreen
import com.notidigest.ai.ui.screens.DigestScreen
import com.notidigest.ai.ui.screens.FeedScreen
import com.notidigest.ai.ui.screens.FeedbackTargetSample
import com.notidigest.ai.ui.screens.FeedbackTrainingSheet
import com.notidigest.ai.ui.screens.SettingsScreen
import com.notidigest.ai.ui.screens.SettingsSection
import com.notidigest.ai.ui.theme.LocalExtendedColors
import com.notidigest.ai.ui.theme.UiThemeConfig
import com.notidigest.ai.ui.viewmodel.FeedFilter
import com.notidigest.ai.ui.viewmodel.MainUiState
import com.notidigest.ai.worker.ScheduleConfig

enum class AppTab(
    val route: String,
    val label: String,
    val icon: ImageVector
) {
    DIGEST("digest", "Tóm tắt", Icons.Rounded.AutoAwesome),
    CHAT("chat", "Hỏi AI", Icons.Rounded.Forum),
    FEED("feed", "Thông báo", Icons.Rounded.Notifications),
    SETTINGS("settings", "Cài đặt", Icons.Rounded.Settings)
}

@Composable
fun AppNav(
    uiState: MainUiState,
    openDigestTrigger: Int,
    loadAppIcon: suspend (String) -> ImageBitmap?,
    parseRuleItems: (String) -> List<String>,
    onSelectDateRange: (DateRangeSelection) -> Unit,
    onSelectFilter: (FeedFilter) -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onRefreshAppSummary: () -> Unit,
    onSeedDemo: () -> Unit,
    onClearDemo: () -> Unit,
    onToggleMaskOtp: (Boolean) -> Unit,
    onUpdateUiThemeConfig: (UiThemeConfig) -> Unit,
    onCheckForAppUpdate: () -> Unit,
    onToggleAutoCheckUpdate: (Boolean) -> Unit,
    onOpenUpdateDialog: () -> Unit,
    onCloseUpdateDialog: () -> Unit,
    onDismissUpdateBanner: () -> Unit,
    onStartUpdateDownload: () -> Unit,
    onCancelUpdateDownload: () -> Unit,
    onOpenInstallPermission: () -> Unit,
    onInstallReadyApk: () -> Unit,
    onSaveRule: (
        existingId: Long,
        name: String,
        colorHex: String,
        priority: Int,
        targetPackages: List<String>,
        vipSenders: List<String>,
        keywords: List<String>,
        isEnabled: Boolean
    ) -> Unit,
    onToggleRule: (HighlightRuleEntity, Boolean) -> Unit,
    onDeleteRule: (HighlightRuleEntity) -> Unit,
    onReEvaluateAll: () -> Unit,
    onUpdateExcludedPackages: (Set<String>) -> Unit,
    onSaveAiConfig: (AiConfig) -> Unit,
    onTestAiConnection: (AiConfig) -> Unit,
    onFetchAvailableModels: (AiConfig) -> Unit,
    onSaveScheduleConfig: (ScheduleConfig) -> Unit,
    onTriggerScheduledDigestNow: () -> Unit,
    onGenerateDigest: () -> Unit,
    onSelectChatScope: (ChatScope) -> Unit,
    onSendChatMessage: (String) -> Unit,
    onApplyProposal: (Long, ProposedRuleAction) -> Unit,
    onUndoProposal: (Long, ProposedRuleAction) -> Unit,
    onClearChatHistory: () -> Unit,
    onSubmitUserFeedback: (FeedbackTargetSample, Int, String, Boolean) -> Unit,
    onDeleteUserFeedback: (Long) -> Unit,
    onClearUserFeedbacks: () -> Unit,
    onOpenAppInfo: () -> Unit,
    onOpenNotificationAccess: () -> Unit,
    onRequestPostNotifications: () -> Unit,
    onOpenBatterySettings: () -> Unit,
    onReopenOnboarding: () -> Unit,
    onSnackbarShown: () -> Unit
) {
    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    var settingsSection by remember { mutableStateOf(SettingsSection.MENU) }
    var pendingFeedbackSample by remember { mutableStateOf<FeedbackTargetSample?>(null) }

    LaunchedEffect(uiState.snackbarMessage) {
        val message = uiState.snackbarMessage
        if (!message.isNullOrBlank()) {
            snackbarHostState.showSnackbar(message)
            onSnackbarShown()
        }
    }

    fun navigateToTab(tab: AppTab) {
        navController.navigate(tab.route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    LaunchedEffect(openDigestTrigger) {
        if (openDigestTrigger > 0) {
            navigateToTab(AppTab.DIGEST)
        }
    }

    val extColors = LocalExtendedColors.current

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        bottomBar = {
            Column {
                HorizontalDivider(
                    thickness = 0.75.dp,
                    color = extColors.cardBorder.copy(alpha = 0.75f)
                )
                NavigationBar(
                    containerColor = extColors.navBarBackground,
                    tonalElevation = 0.dp
                ) {
                    AppTab.entries.forEach { tab ->
                        NavigationBarItem(
                            selected = currentRoute == tab.route,
                            onClick = {
                                if (tab == AppTab.SETTINGS) {
                                    settingsSection = SettingsSection.MENU
                                }
                                navigateToTab(tab)
                            },
                            icon = { Icon(imageVector = tab.icon, contentDescription = tab.label) },
                            label = { Text(tab.label) }
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .consumeWindowInsets(innerPadding)
        ) {
            val pendingUpdate = uiState.availableUpdate
            if (pendingUpdate != null && !uiState.updateBannerDismissed) {
                AppUpdateBanner(
                    update = pendingUpdate,
                    onClick = onOpenUpdateDialog,
                    onDismiss = onDismissUpdateBanner
                )
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxSize()
            ) {
                NavHost(
                    navController = navController,
                    startDestination = AppTab.DIGEST.route
                ) {
                composable(AppTab.DIGEST.route) {
                    DigestScreen(
                        uiState = uiState,
                        loadAppIcon = loadAppIcon,
                        onSelectDateRange = onSelectDateRange,
                        onGenerateDigest = onGenerateDigest,
                        onOpenFeedTab = { navigateToTab(AppTab.FEED) },
                        onOpenSettingsTab = {
                            settingsSection = SettingsSection.AI_CONFIG
                            navigateToTab(AppTab.SETTINGS)
                        },
                        onOpenScheduleSettings = {
                            settingsSection = SettingsSection.SCHEDULE
                            navigateToTab(AppTab.SETTINGS)
                        },
                        onSeedDemo = onSeedDemo,
                        onRateSample = { sample -> pendingFeedbackSample = sample }
                    )
                }
                composable(AppTab.CHAT.route) {
                    ChatScreen(
                        uiState = uiState,
                        onSelectScope = onSelectChatScope,
                        onSendMessage = onSendChatMessage,
                        onApplyProposal = onApplyProposal,
                        onUndoProposal = onUndoProposal,
                        onClearHistory = onClearChatHistory,
                        onOpenSettingsTab = {
                            settingsSection = SettingsSection.AI_CONFIG
                            navigateToTab(AppTab.SETTINGS)
                        }
                    )
                }
                composable(AppTab.FEED.route) {
                    FeedScreen(
                        uiState = uiState,
                        loadAppIcon = loadAppIcon,
                        onSelectDateRange = onSelectDateRange,
                        onSelectFilter = onSelectFilter,
                        onSearchQueryChange = onSearchQueryChange,
                        onRefreshAppSummary = onRefreshAppSummary,
                        onOpenAiSettings = {
                            settingsSection = SettingsSection.AI_CONFIG
                            navigateToTab(AppTab.SETTINGS)
                        },
                        onSeedDemo = onSeedDemo,
                        onRateSample = { sample -> pendingFeedbackSample = sample }
                    )
                }
                composable(AppTab.SETTINGS.route) {
                    SettingsScreen(
                        uiState = uiState,
                        currentSection = settingsSection,
                        onSelectSection = { settingsSection = it },
                        loadAppIcon = loadAppIcon,
                        parseRuleItems = parseRuleItems,
                        onOpenAppInfo = onOpenAppInfo,
                        onOpenNotificationAccess = onOpenNotificationAccess,
                        onRequestPostNotifications = onRequestPostNotifications,
                        onOpenBatterySettings = onOpenBatterySettings,
                        onReopenOnboarding = onReopenOnboarding,
                        onSeedDemo = onSeedDemo,
                        onClearDemo = onClearDemo,
                        onToggleMaskOtp = onToggleMaskOtp,
                        onUpdateUiThemeConfig = onUpdateUiThemeConfig,
                        onCheckForAppUpdate = onCheckForAppUpdate,
                        onToggleAutoCheckUpdate = onToggleAutoCheckUpdate,
                        onOpenUpdateDialog = onOpenUpdateDialog,
                        onSaveRule = onSaveRule,
                        onToggleRule = onToggleRule,
                        onDeleteRule = onDeleteRule,
                        onReEvaluateAll = onReEvaluateAll,
                        onUpdateExcludedPackages = onUpdateExcludedPackages,
                        onSaveAiConfig = onSaveAiConfig,
                        onTestAiConnection = onTestAiConnection,
                        onFetchAvailableModels = onFetchAvailableModels,
                        onSaveScheduleConfig = onSaveScheduleConfig,
                        onTriggerScheduledDigestNow = onTriggerScheduledDigestNow,
                        onDeleteUserFeedback = onDeleteUserFeedback,
                        onClearUserFeedbacks = onClearUserFeedbacks
                    )
                }
            }
            }
        }
    }

    val dialogUpdate = uiState.availableUpdate
    if (uiState.showUpdateDialog && dialogUpdate != null) {
        AppUpdateDialog(
            update = dialogUpdate,
            downloadState = uiState.updateDownloadState,
            onStartDownloadAndInstall = onStartUpdateDownload,
            onCancelDownload = onCancelUpdateDownload,
            onOpenInstallPermission = onOpenInstallPermission,
            onInstallReadyApk = onInstallReadyApk,
            onDismiss = onCloseUpdateDialog
        )
    }

    pendingFeedbackSample?.let { targetSample ->
        FeedbackTrainingSheet(
            sample = targetSample,
            aiReady = uiState.aiConfig.isReady(),
            onDismiss = { pendingFeedbackSample = null },
            onSubmitToAiChat = { ratedLevel, comment ->
                pendingFeedbackSample = null
                onSubmitUserFeedback(targetSample, ratedLevel, comment, true)
                navigateToTab(AppTab.CHAT)
            },
            onSaveFeedbackOnly = { ratedLevel, comment ->
                pendingFeedbackSample = null
                onSubmitUserFeedback(targetSample, ratedLevel, comment, false)
            }
        )
    }
}
