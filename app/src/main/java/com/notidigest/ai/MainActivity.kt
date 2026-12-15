package com.notidigest.ai

import android.Manifest
import android.annotation.SuppressLint
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.notidigest.ai.service.NotificationListenerRebinder
import com.notidigest.ai.ui.navigation.AppNav
import com.notidigest.ai.ui.screens.OnboardingScreen
import com.notidigest.ai.ui.theme.NotiDigestTheme
import com.notidigest.ai.ui.viewmodel.MainViewModel
import com.notidigest.ai.ui.viewmodel.PermissionStatus
import com.notidigest.ai.worker.AppUpdateScheduler
import com.notidigest.ai.worker.DigestScheduler
import java.io.File

class MainActivity : ComponentActivity() {

    private var openDigestTrigger by mutableIntStateOf(0)

    private val viewModel: MainViewModel by viewModels {
        val app = application as NotiDigestApp
        MainViewModel.factory(
            applicationContext,
            app.repository,
            app.installedAppsProvider,
            app.appUpdateManager
        )
    }

    private val postNotificationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) {
        updatePermissionStatus()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        updatePermissionStatus()
        handleDeepLinkIntent(intent)

        setContent {
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()

            NotiDigestTheme(themeConfig = uiState.uiThemeConfig) {
                when (uiState.onboardingCompleted) {
                    null -> {
                        Surface(
                            modifier = Modifier.fillMaxSize(),
                            color = MaterialTheme.colorScheme.background
                        ) {
                            Box(
                                modifier = Modifier.fillMaxSize(),
                                contentAlignment = Alignment.Center
                            ) {
                                CircularProgressIndicator()
                            }
                        }
                    }

                    false -> {
                        Surface(
                            modifier = Modifier.fillMaxSize(),
                            color = MaterialTheme.colorScheme.background
                        ) {
                            OnboardingScreen(
                                permissionStatus = uiState.permissionStatus,
                                onOpenAppInfo = ::openAppDetailsSettings,
                                onOpenNotificationAccess = ::openNotificationListenerSettings,
                                onRequestPostNotifications = ::requestPostNotificationsPermission,
                                onOpenBatterySettings = ::openBatteryOptimizationSettings,
                                onFinish = { viewModel.completeOnboarding() },
                                onTryWithDemoData = {
                                    viewModel.seedDemoNotifications()
                                    viewModel.completeOnboarding()
                                }
                            )
                        }
                    }

                    true -> {
                        AppNav(
                            uiState = uiState,
                            openDigestTrigger = openDigestTrigger,
                            loadAppIcon = viewModel::loadAppIcon,
                            parseRuleItems = viewModel::parseRuleItems,
                            onSelectDateRange = viewModel::selectDateRange,
                            onSelectFilter = viewModel::selectFilter,
                            onSearchQueryChange = viewModel::updateSearchQuery,
                            onRefreshAppSummary = viewModel::refreshSelectedAppSummary,
                            onSeedDemo = viewModel::seedDemoNotifications,
                            onClearDemo = viewModel::clearDemoNotifications,
                            onToggleMaskOtp = viewModel::setMaskOtpEnabled,
                            onUpdateUiThemeConfig = viewModel::updateUiThemeConfig,
                            onCheckForAppUpdate = { viewModel.checkForAppUpdate(manual = true) },
                            onToggleAutoCheckUpdate = viewModel::setAutoCheckUpdateEnabled,
                            onOpenUpdateDialog = viewModel::openUpdateDialog,
                            onCloseUpdateDialog = viewModel::closeUpdateDialog,
                            onDismissUpdateBanner = viewModel::dismissUpdateBanner,
                            onStartUpdateDownload = {
                                viewModel.startUpdateDownloadAndInstall(
                                    onLaunchApkInstaller = ::launchApkInstaller,
                                    onRequestInstallPermission = ::openInstallUnknownAppsSettings
                                )
                            },
                            onCancelUpdateDownload = viewModel::cancelUpdateDownload,
                            onOpenInstallPermission = ::openInstallUnknownAppsSettings,
                            onInstallReadyApk = {
                                viewModel.installDownloadedApk(
                                    onLaunchApkInstaller = ::launchApkInstaller,
                                    onRequestInstallPermission = ::openInstallUnknownAppsSettings
                                )
                            },
                            onSaveRule = viewModel::saveHighlightRule,
                            onToggleRule = viewModel::toggleHighlightRule,
                            onDeleteRule = viewModel::deleteHighlightRule,
                            onReEvaluateAll = viewModel::reEvaluateAllNotifications,
                            onUpdateExcludedPackages = viewModel::updateExcludedPackages,
                            onSaveAiConfig = viewModel::saveAiConfig,
                            onTestAiConnection = viewModel::testAiConnection,
                            onFetchAvailableModels = viewModel::fetchAvailableModels,
                            onSaveScheduleConfig = viewModel::saveScheduleConfig,
                            onTriggerScheduledDigestNow = viewModel::triggerScheduledDigestNow,
                            onGenerateDigest = viewModel::generateDailyDigest,
                            onSelectChatScope = viewModel::selectChatScope,
                            onSendChatMessage = viewModel::sendChatMessage,
                            onApplyProposal = viewModel::applyProposedRule,
                            onUndoProposal = viewModel::undoProposedRule,
                            onClearChatHistory = viewModel::clearChatHistory,
                            onSubmitUserFeedback = viewModel::submitUserFeedback,
                            onDeleteUserFeedback = viewModel::deleteUserFeedback,
                            onClearUserFeedbacks = viewModel::clearUserFeedbacks,
                            onOpenAppInfo = ::openAppDetailsSettings,
                            onOpenNotificationAccess = ::openNotificationListenerSettings,
                            onRequestPostNotifications = ::requestPostNotificationsPermission,
                            onOpenBatterySettings = ::openBatteryOptimizationSettings,
                            onForceRebindListener = viewModel::forceRebindNotificationListener,
                            onOpenXiaomiAutostart = ::openXiaomiAutostartSettings,
                            onReopenOnboarding = viewModel::reopenOnboarding,
                            onSnackbarShown = viewModel::clearSnackbar
                        )
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleDeepLinkIntent(intent)
    }

    override fun onResume() {
        super.onResume()
        updatePermissionStatus()
        viewModel.ensureNotificationListenerBound()
        viewModel.checkForUpdateIfStale()
        viewModel.retryInstallIfPermissionJustGranted(::launchApkInstaller)
        viewModel.runBackgroundDeduplication()
    }

    private fun handleDeepLinkIntent(intent: Intent?) {
        if (intent?.getBooleanExtra(DigestScheduler.EXTRA_OPEN_DIGEST, false) == true) {
            viewModel.selectToday()
            openDigestTrigger++
            intent.removeExtra(DigestScheduler.EXTRA_OPEN_DIGEST)
        }
        if (intent?.getBooleanExtra(AppUpdateScheduler.EXTRA_OPEN_APP_UPDATE, false) == true) {
            viewModel.checkForAppUpdate(manual = true, openDialogIfAvailable = true)
            intent.removeExtra(AppUpdateScheduler.EXTRA_OPEN_APP_UPDATE)
        }
    }

    private fun openInstallUnknownAppsSettings() {
        val app = application as NotiDigestApp
        runCatching {
            startActivity(app.appUpdateManager.createInstallPermissionIntent())
        }.onFailure {
            openAppDetailsSettings()
        }
    }

    private fun launchApkInstaller(apkFile: File) {
        val app = application as NotiDigestApp
        runCatching {
            startActivity(app.appUpdateManager.createInstallApkIntent(apkFile))
        }
    }

    private fun updatePermissionStatus() {
        val notificationAccessGranted = NotificationManagerCompat
            .getEnabledListenerPackages(this)
            .contains(packageName)

        val postNotificationsGranted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }

        val powerManager = getSystemService(PowerManager::class.java)
        val ignoringBatteryOptimizations = powerManager?.isIgnoringBatteryOptimizations(packageName) == true

        viewModel.refreshPermissions(
            PermissionStatus(
                notificationAccessGranted = notificationAccessGranted,
                postNotificationsGranted = postNotificationsGranted,
                ignoringBatteryOptimizations = ignoringBatteryOptimizations
            )
        )
    }

    private fun openAppDetailsSettings() {
        val intent = Intent(
            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            Uri.fromParts("package", packageName, null)
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { startActivity(intent) }
    }

    private fun openXiaomiAutostartSettings() {
        val intent = NotificationListenerRebinder.createXiaomiAutostartIntent(this)
        runCatching { startActivity(intent) }.onFailure {
            openAppDetailsSettings()
        }
    }

    private fun openNotificationListenerSettings() {
        val intent = Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { startActivity(intent) }
    }

    private fun requestPostNotificationsPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (granted) {
                openAppDetailsSettings()
            } else {
                postNotificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        } else {
            openAppDetailsSettings()
        }
    }

    @SuppressLint("BatteryLife")
    private fun openBatteryOptimizationSettings() {
        val directIntent = Intent(
            Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
            Uri.parse("package:$packageName")
        )
        runCatching {
            startActivity(directIntent)
        }.onFailure {
            runCatching {
                startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
            }
        }
    }
}
