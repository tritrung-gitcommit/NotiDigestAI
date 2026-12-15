package com.notidigest.ai.ui.viewmodel

import android.content.Context
import androidx.compose.ui.graphics.ImageBitmap
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.notidigest.ai.BuildConfig
import com.notidigest.ai.data.ai.AiConfig
import com.notidigest.ai.data.ai.AiProviderType
import com.notidigest.ai.data.ai.AllAiProfiles
import com.notidigest.ai.data.ai.AppAiSummary
import com.notidigest.ai.data.ai.ChatScope
import com.notidigest.ai.data.ai.PromptBuilder
import com.notidigest.ai.data.ai.ProposedRuleAction
import com.notidigest.ai.data.ai.StructuredDailyDigest
import com.notidigest.ai.data.apps.InstalledAppInfo
import com.notidigest.ai.data.apps.InstalledAppsProvider
import com.notidigest.ai.data.db.ChatMessageEntity
import com.notidigest.ai.data.db.DailySummaryEntity
import com.notidigest.ai.data.db.HighlightRuleEntity
import com.notidigest.ai.data.db.NotificationEntity
import com.notidigest.ai.data.db.UserFeedbackEntity
import com.notidigest.ai.data.prefs.SettingsStore
import com.notidigest.ai.data.repository.DigestRepository
import com.notidigest.ai.data.repository.RuleApplySnapshot
import com.notidigest.ai.data.update.AppUpdateInfo
import com.notidigest.ai.data.update.AppUpdateManager
import com.notidigest.ai.data.update.UpdateDownloadState
import com.notidigest.ai.domain.DateRangeSelection
import com.notidigest.ai.domain.HighlightPriority
import com.notidigest.ai.service.AppNotificationListener
import com.notidigest.ai.service.NotificationListenerRebinder
import com.notidigest.ai.service.NotificationParser
import com.notidigest.ai.ui.screens.FeedbackTargetSample
import com.notidigest.ai.ui.theme.UiThemeConfig
import com.notidigest.ai.worker.AppUpdateScheduler
import com.notidigest.ai.worker.DigestScheduler
import com.notidigest.ai.worker.ScheduleConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.File
import java.util.Locale

sealed interface FeedFilter {
    data object All : FeedFilter
    data object Highlight : FeedFilter
    data class ByApp(val packageName: String, val appName: String) : FeedFilter
}

data class AppFilterSummary(
    val packageName: String,
    val appName: String,
    val count: Int,
    val highlightCount: Int
)

data class PermissionStatus(
    val notificationAccessGranted: Boolean = false,
    val postNotificationsGranted: Boolean = true,
    val ignoringBatteryOptimizations: Boolean = false
)

data class AiTestResult(
    val isSuccess: Boolean,
    val message: String
)

data class SettingsAttentionSummary(
    val hasAppUpdate: Boolean = false,
    val needsPermissionAttention: Boolean = false,
    val needsAiConfigAttention: Boolean = false
) {
    val totalCount: Int
        get() = listOf(hasAppUpdate, needsPermissionAttention, needsAiConfigAttention).count { it }

    fun summaryLine(availableUpdateVersion: String?): String? {
        if (totalCount == 0) return null
        val highlights = buildList {
            if (hasAppUpdate) {
                add(if (!availableUpdateVersion.isNullOrBlank()) "Có bản mới v$availableUpdateVersion" else "Có bản cập nhật mới")
            }
            if (needsPermissionAttention) add("Kiểm tra quyền hệ thống")
            if (needsAiConfigAttention) add("Chưa cài đặt AI")
        }
        return "$totalCount mục cần chú ý · ${highlights.joinToString(" · ")}"
    }

    companion object {
        fun evaluate(
            hasAppUpdate: Boolean,
            permissionStatus: PermissionStatus,
            isListenerServiceConnected: Boolean,
            includeDisconnectedListener: Boolean,
            isAiReady: Boolean
        ): SettingsAttentionSummary {
            val missingAnyPermission = !permissionStatus.notificationAccessGranted ||
                !permissionStatus.postNotificationsGranted ||
                !permissionStatus.ignoringBatteryOptimizations
            val listenerDown = includeDisconnectedListener &&
                permissionStatus.notificationAccessGranted &&
                !isListenerServiceConnected
            return SettingsAttentionSummary(
                hasAppUpdate = hasAppUpdate,
                needsPermissionAttention = missingAnyPermission || listenerDown,
                needsAiConfigAttention = !isAiReady
            )
        }
    }
}

data class MainUiState(
    val selectedDateRange: DateRangeSelection = DateRangeSelection.today(),
    val selectedDateKey: String = NotificationParser.todayDateKey(),
    val selectedFilter: FeedFilter = FeedFilter.All,
    val availableAppFilters: List<AppFilterSummary> = emptyList(),
    val searchQuery: String = "",
    val allNotificationsForDate: List<NotificationEntity> = emptyList(),
    val filteredNotifications: List<NotificationEntity> = emptyList(),
    val highlightNotifications: List<NotificationEntity> = emptyList(),
    val highlightRules: List<HighlightRuleEntity> = emptyList(),
    val userFeedbacks: List<UserFeedbackEntity> = emptyList(),
    val installedApps: List<InstalledAppInfo> = emptyList(),
    val excludedPackages: Set<String> = SettingsStore.DEFAULT_EXCLUDED_PACKAGES,
    val demoCount: Int = 0,
    val maskOtpEnabled: Boolean = true,
    val onboardingCompleted: Boolean? = null,
    val permissionStatus: PermissionStatus = PermissionStatus(),
    val isListenerServiceConnected: Boolean = false,
    val isRebindingListener: Boolean = false,
    val allAiProfiles: AllAiProfiles = AllAiProfiles(),
    val aiConfig: AiConfig = AiConfig(),
    val scheduleConfig: ScheduleConfig = ScheduleConfig(),
    val uiThemeConfig: UiThemeConfig = UiThemeConfig.DEFAULT,
    val autoCheckUpdateEnabled: Boolean = true,
    val availableUpdate: AppUpdateInfo? = null,
    val updateBannerDismissed: Boolean = false,
    val showUpdateDialog: Boolean = false,
    val isCheckingUpdate: Boolean = false,
    val updateCheckMessage: String? = null,
    val updateDownloadState: UpdateDownloadState = UpdateDownloadState.Idle,
    val latestSummary: DailySummaryEntity? = null,
    val parsedSummary: StructuredDailyDigest? = null,
    val isSummarizing: Boolean = false,
    val summaryError: String? = null,
    val selectedAppSummaryEntity: DailySummaryEntity? = null,
    val parsedAppSummary: AppAiSummary? = null,
    val isSummarizingApp: Boolean = false,
    val appSummaryError: String? = null,
    val chatScope: ChatScope = ChatScope.TODAY,
    val chatMessages: List<ChatMessageEntity> = emptyList(),
    val isSendingChat: Boolean = false,
    val chatError: String? = null,
    val isTestingAi: Boolean = false,
    val aiTestResult: AiTestResult? = null,
    val fetchedModelsByProvider: Map<AiProviderType, List<String>> = emptyMap(),
    val isFetchingModels: Boolean = false,
    val fetchModelsError: String? = null,
    val snackbarMessage: String? = null
) {
    fun settingsAttention(includeDisconnectedListener: Boolean = true): SettingsAttentionSummary {
        return SettingsAttentionSummary.evaluate(
            hasAppUpdate = availableUpdate != null,
            permissionStatus = permissionStatus,
            isListenerServiceConnected = isListenerServiceConnected,
            includeDisconnectedListener = includeDisconnectedListener,
            isAiReady = aiConfig.isReady()
        )
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
class MainViewModel(
    private val appContext: Context,
    private val repository: DigestRepository,
    private val installedAppsProvider: InstalledAppsProvider,
    private val appUpdateManager: AppUpdateManager
) : ViewModel() {

    private val viLocale: Locale = Locale.forLanguageTag("vi-VN")

    private val selectedDateRange = MutableStateFlow(DateRangeSelection.today())
    private val selectedFilter = MutableStateFlow<FeedFilter>(FeedFilter.All)
    private val searchQuery = MutableStateFlow("")
    private val installedApps = MutableStateFlow<List<InstalledAppInfo>>(emptyList())
    private val permissionStatus = MutableStateFlow(PermissionStatus())
    private val snackbarMessage = MutableStateFlow<String?>(null)

    private val isSummarizing = MutableStateFlow(false)
    private val summaryError = MutableStateFlow<String?>(null)
    private val isSummarizingApp = MutableStateFlow(false)
    private val appSummaryError = MutableStateFlow<String?>(null)
    private val chatScope = MutableStateFlow(ChatScope.TODAY)
    private val isSendingChat = MutableStateFlow(false)
    private val chatError = MutableStateFlow<String?>(null)
    private val isTestingAi = MutableStateFlow(false)
    private val aiTestResult = MutableStateFlow<AiTestResult?>(null)
    private val fetchedModelsByProvider = MutableStateFlow<Map<AiProviderType, List<String>>>(emptyMap())
    private val isFetchingModels = MutableStateFlow(false)
    private val fetchModelsError = MutableStateFlow<String?>(null)

    private val availableUpdate = MutableStateFlow<AppUpdateInfo?>(null)
    private val updateBannerDismissed = MutableStateFlow(false)
    private val showUpdateDialog = MutableStateFlow(false)
    private val isCheckingUpdate = MutableStateFlow(false)
    private val updateCheckMessage = MutableStateFlow<String?>(null)
    private val updateDownloadState = MutableStateFlow<UpdateDownloadState>(UpdateDownloadState.Idle)
    private val isRebindingListener = MutableStateFlow(false)

    private val appliedRuleSnapshotsByMessageId = mutableMapOf<Long, RuleApplySnapshot>()
    private var autoAppSummaryJob: Job? = null
    private var updateDownloadJob: Job? = null
    private var ensureListenerBoundJob: Job? = null
    private var lastForegroundDedupMs: Long = 0L

    init {
        refreshInstalledApps()
        checkForUpdateIfStale()
    }

    private val notificationsForDate = selectedDateRange.flatMapLatest { range ->
        repository.observeNotificationsByRange(range)
    }

    private val latestSummaryForDate = selectedDateRange.flatMapLatest { range ->
        repository.observeLatestSummary(range.storageKey)
    }

    private val selectedAppSummaryFlow = combine(
        selectedDateRange,
        selectedFilter
    ) { range, filter -> range to filter }.flatMapLatest { (range, filter) ->
        if (filter is FeedFilter.ByApp) {
            repository.observeAppSummary(range, filter.packageName)
        } else {
            flowOf(null)
        }
    }

    private val chatMessagesForDate = selectedDateRange.flatMapLatest { range ->
        repository.observeChatMessages(range.endDateKey)
    }

    private val filterControlsFlow = combine(
        selectedDateRange,
        selectedFilter,
        searchQuery,
        notificationsForDate,
        repository.observeUserFeedbacks(50)
    ) { range, filter, query, notifications, feedbacks ->
        FilterBundle(range, filter, query, notifications, feedbacks)
    }

    private val settingsFlow = combine(
        repository.observeHighlightRules(),
        repository.demoCountFlow,
        repository.maskOtpEnabledFlow,
        repository.onboardingCompletedFlow,
        repository.excludedPackagesFlow
    ) { rules, demoCount, maskOtp, onboardingDone, excluded ->
        SettingsBundle(rules, demoCount, maskOtp, onboardingDone, excluded)
    }

    private val appUpdateStatusFlow = combine(
        availableUpdate,
        updateBannerDismissed,
        showUpdateDialog,
        isCheckingUpdate,
        updateCheckMessage
    ) { info, dismissed, showDialog, checking, checkMsg ->
        AppUpdateStatusBundle(info, dismissed, showDialog, checking, checkMsg)
    }

    private val appUpdateFlow = combine(
        repository.autoCheckUpdateEnabledFlow,
        appUpdateStatusFlow,
        updateDownloadState
    ) { autoEnabled, status, downloadState ->
        AppUpdateBundle(autoEnabled, status, downloadState)
    }

    private val appSummaryStateFlow = combine(
        selectedAppSummaryFlow,
        isSummarizingApp,
        appSummaryError,
        repository.uiThemeConfigFlow,
        appUpdateFlow
    ) { entity, loading, err, themeConfig, updateBundle ->
        AppSummaryBundle(entity, loading, err, themeConfig, updateBundle)
    }

    private val aiFlow = combine(
        repository.allAiProfilesFlow,
        latestSummaryForDate,
        isSummarizing,
        summaryError,
        chatMessagesForDate
    ) { allProfiles, summary, summarizing, sumErr, chatMsgs ->
        AiBundle(allProfiles, summary, summarizing, sumErr, chatMsgs)
    }

    private val chatAndTestFlow = combine(
        chatScope,
        isSendingChat,
        chatError,
        isTestingAi,
        aiTestResult
    ) { scope, sending, chatErr, testing, testRes ->
        ChatAndTestBundle(scope, sending, chatErr, testing, testRes)
    }

    private val modelDiscoveryFlow = combine(
        fetchedModelsByProvider,
        isFetchingModels,
        fetchModelsError,
        repository.scheduleConfigFlow,
        appSummaryStateFlow
    ) { modelsMap, fetching, fetchErr, schedule, appSummary ->
        ModelDiscoveryBundle(modelsMap, fetching, fetchErr, schedule, appSummary)
    }

    private val listenerStatusFlow = combine(
        AppNotificationListener.isServiceConnected,
        isRebindingListener
    ) { connected, rebinding ->
        connected to rebinding
    }

    private val deviceFlow = combine(
        installedApps,
        permissionStatus,
        listenerStatusFlow,
        snackbarMessage,
        modelDiscoveryFlow
    ) { apps, perms, listenerStatus, message, discovery ->
        DeviceBundle(
            apps = apps,
            perms = perms,
            listenerConnected = listenerStatus.first,
            isRebindingListener = listenerStatus.second,
            message = message,
            discovery = discovery
        )
    }

    val uiState: StateFlow<MainUiState> = combine(
        filterControlsFlow,
        settingsFlow,
        aiFlow,
        chatAndTestFlow,
        deviceFlow
    ) { filterBundle, settingsBundle, aiBundle, chatTestBundle, deviceBundle ->
        val availableApps = buildAppFilterSummaries(filterBundle.notifications)
        val effectiveFilter = when (val raw = filterBundle.filter) {
            is FeedFilter.ByApp -> {
                if (availableApps.any { it.packageName == raw.packageName }) raw else FeedFilter.All
            }
            else -> raw
        }

        val filtered = applyFilterAndSearch(
            items = filterBundle.notifications,
            filter = effectiveFilter,
            query = filterBundle.query
        )
        val highlights = filterBundle.notifications.filter { it.importanceLevel > 0 }
        val parsedDigest = aiBundle.latestSummary?.let { entity ->
            PromptBuilder.parseStructuredDigest(entity.summaryJson)
        }
        val appSummaryEntity = if (effectiveFilter is FeedFilter.ByApp) {
            deviceBundle.discovery.appSummary.entity
        } else {
            null
        }
        val parsedAppSummary = appSummaryEntity?.let { entity ->
            PromptBuilder.parseAppSummary(entity.summaryJson)
        }

        MainUiState(
            selectedDateRange = filterBundle.dateRange,
            selectedDateKey = filterBundle.dateRange.endDateKey,
            selectedFilter = effectiveFilter,
            availableAppFilters = availableApps,
            searchQuery = filterBundle.query,
            allNotificationsForDate = filterBundle.notifications,
            filteredNotifications = filtered,
            highlightNotifications = highlights,
            highlightRules = settingsBundle.rules,
            userFeedbacks = filterBundle.userFeedbacks,
            installedApps = deviceBundle.apps,
            excludedPackages = settingsBundle.excludedPackages,
            demoCount = settingsBundle.demoCount,
            maskOtpEnabled = settingsBundle.maskOtp,
            onboardingCompleted = settingsBundle.onboardingDone,
            permissionStatus = deviceBundle.perms,
            isListenerServiceConnected = deviceBundle.listenerConnected,
            isRebindingListener = deviceBundle.isRebindingListener,
            allAiProfiles = aiBundle.allProfiles,
            aiConfig = aiBundle.allProfiles.activeConfig(),
            scheduleConfig = deviceBundle.discovery.scheduleConfig,
            uiThemeConfig = deviceBundle.discovery.appSummary.uiThemeConfig,
            autoCheckUpdateEnabled = deviceBundle.discovery.appSummary.appUpdate.autoCheckEnabled,
            availableUpdate = deviceBundle.discovery.appSummary.appUpdate.status.availableUpdate,
            updateBannerDismissed = deviceBundle.discovery.appSummary.appUpdate.status.bannerDismissed,
            showUpdateDialog = deviceBundle.discovery.appSummary.appUpdate.status.showDialog,
            isCheckingUpdate = deviceBundle.discovery.appSummary.appUpdate.status.isChecking,
            updateCheckMessage = deviceBundle.discovery.appSummary.appUpdate.status.checkMessage,
            updateDownloadState = deviceBundle.discovery.appSummary.appUpdate.downloadState,
            latestSummary = aiBundle.latestSummary,
            parsedSummary = parsedDigest,
            isSummarizing = aiBundle.isSummarizing,
            summaryError = aiBundle.summaryError,
            selectedAppSummaryEntity = appSummaryEntity,
            parsedAppSummary = parsedAppSummary,
            isSummarizingApp = deviceBundle.discovery.appSummary.isLoading,
            appSummaryError = deviceBundle.discovery.appSummary.error,
            chatScope = chatTestBundle.chatScope,
            chatMessages = aiBundle.chatMessages,
            isSendingChat = chatTestBundle.isSendingChat,
            chatError = chatTestBundle.chatError,
            isTestingAi = chatTestBundle.isTestingAi,
            aiTestResult = chatTestBundle.aiTestResult,
            fetchedModelsByProvider = deviceBundle.discovery.modelsByProvider,
            isFetchingModels = deviceBundle.discovery.isFetching,
            fetchModelsError = deviceBundle.discovery.error,
            snackbarMessage = deviceBundle.message
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = MainUiState()
    )

    fun refreshInstalledApps(forceRefresh: Boolean = false) {
        viewModelScope.launch {
            installedApps.value = installedAppsProvider.getApps(forceRefresh)
        }
    }

    fun runBackgroundDeduplication() {
        val now = System.currentTimeMillis()
        if (now - lastForegroundDedupMs < 15_000L) return
        lastForegroundDedupMs = now
        viewModelScope.launch {
            runCatching { repository.cleanupCumulativeDuplicates() }
        }
    }

    fun ensureNotificationListenerBound() {
        if (AppNotificationListener.isServiceConnected.value) return
        if (!NotificationListenerRebinder.hasNotificationAccess(appContext)) return
        if (ensureListenerBoundJob?.isActive == true) return
        ensureListenerBoundJob = viewModelScope.launch {
            NotificationListenerRebinder.ensureBoundIfPermitted(
                context = appContext,
                allowComponentToggle = true
            )
        }
    }

    fun forceRebindNotificationListener() {
        if (isRebindingListener.value) return
        if (!NotificationListenerRebinder.hasNotificationAccess(appContext)) {
            snackbarMessage.value = "Bạn chưa bật Quyền đọc thông báo trong Cài đặt hệ thống."
            return
        }
        viewModelScope.launch {
            isRebindingListener.value = true
            NotificationListenerRebinder.forceComponentToggleRebind(
                context = appContext,
                forceNow = true
            )
            var connected = AppNotificationListener.isServiceConnected.value
            repeat(14) {
                if (connected) return@repeat
                delay(250L)
                connected = AppNotificationListener.isServiceConnected.value
            }
            isRebindingListener.value = false
            snackbarMessage.value = if (connected) {
                "✓ Đã kích hoạt lại dịch vụ đọc thông báo thành công!"
            } else if (NotificationListenerRebinder.isXiaomiDevice()) {
                "HyperOS vẫn đang chặn dịch vụ — hãy bật Tự khởi chạy (Autostart) hoặc tắt/bật lại Quyền đọc thông báo."
            } else {
                "Đã gửi yêu cầu kích hoạt lại — hãy thử tắt/bật lại Quyền đọc thông báo nếu chưa thấy tin mới."
            }
        }
    }

    suspend fun loadAppIcon(packageName: String): ImageBitmap? {
        return installedAppsProvider.loadAppIcon(packageName)
    }

    fun updateUiThemeConfig(config: UiThemeConfig) {
        viewModelScope.launch {
            repository.saveUiThemeConfig(config)
        }
    }

    fun checkForUpdateIfStale() {
        viewModelScope.launch {
            val autoEnabled = repository.autoCheckUpdateEnabledFlow.first()
            if (!autoEnabled) return@launch
            val lastCheck = repository.getLastUpdateCheckMs()
            val now = System.currentTimeMillis()
            if (now - lastCheck < AppUpdateManager.AUTO_CHECK_COOLDOWN_MS) return@launch
            checkForAppUpdateInternal(manual = false, openDialogIfAvailable = false)
        }
    }

    fun checkForAppUpdate(manual: Boolean, openDialogIfAvailable: Boolean = false) {
        viewModelScope.launch {
            checkForAppUpdateInternal(manual = manual, openDialogIfAvailable = openDialogIfAvailable)
        }
    }

    private suspend fun checkForAppUpdateInternal(
        manual: Boolean,
        openDialogIfAvailable: Boolean
    ) {
        if (isCheckingUpdate.value) return
        isCheckingUpdate.value = true
        if (manual) {
            updateCheckMessage.value = null
        }

        val result = appUpdateManager.checkForUpdate(BuildConfig.VERSION_NAME)
        isCheckingUpdate.value = false

        result.onSuccess { info ->
            repository.setLastUpdateCheckMs(System.currentTimeMillis())
            if (info != null) {
                availableUpdate.value = info
                val dismissedTag = repository.getDismissedUpdateTag()
                updateBannerDismissed.value = !manual && dismissedTag == info.tagName
                updateCheckMessage.value = "Có phiên bản mới v${info.versionName} (${info.formattedSize()})"
                if (openDialogIfAvailable) {
                    updateBannerDismissed.value = false
                    showUpdateDialog.value = true
                }
            } else {
                availableUpdate.value = null
                if (manual) {
                    updateCheckMessage.value = "Bạn đang dùng phiên bản mới nhất (v${BuildConfig.VERSION_NAME})."
                }
            }
        }.onFailure { err ->
            if (manual) {
                updateCheckMessage.value = err.message ?: "Không thể kết nối GitHub để kiểm tra cập nhật."
            }
        }
    }

    fun openUpdateDialog() {
        if (availableUpdate.value != null) {
            showUpdateDialog.value = true
        }
    }

    fun closeUpdateDialog() {
        if (updateDownloadState.value !is UpdateDownloadState.Downloading) {
            showUpdateDialog.value = false
        }
    }

    fun dismissUpdateBanner() {
        val tag = availableUpdate.value?.tagName ?: return
        updateBannerDismissed.value = true
        viewModelScope.launch {
            repository.setDismissedUpdateTag(tag)
        }
    }

    fun setAutoCheckUpdateEnabled(enabled: Boolean) {
        viewModelScope.launch {
            repository.setAutoCheckUpdateEnabled(enabled)
            AppUpdateScheduler.syncPeriodicCheck(appContext, enabled)
            snackbarMessage.value = if (enabled) {
                "Đã bật tự động kiểm tra bản cập nhật mỗi ngày"
            } else {
                "Đã tắt tự động kiểm tra cập nhật"
            }
        }
    }

    fun startUpdateDownloadAndInstall(
        onLaunchApkInstaller: (File) -> Unit,
        onRequestInstallPermission: () -> Unit
    ) {
        val info = availableUpdate.value ?: return
        if (updateDownloadState.value is UpdateDownloadState.Downloading) return

        updateDownloadJob?.cancel()
        updateDownloadJob = viewModelScope.launch {
            updateDownloadState.value = UpdateDownloadState.Downloading(
                percent = 0,
                downloadedBytes = 0L,
                totalBytes = info.apkSizeBytes
            )
            try {
                val result = appUpdateManager.downloadApk(info) { percent, downloaded, total ->
                    updateDownloadState.value = UpdateDownloadState.Downloading(
                        percent = percent,
                        downloadedBytes = downloaded,
                        totalBytes = total
                    )
                }
                result.onSuccess { apkFile ->
                    if (appUpdateManager.canInstallPackages()) {
                        updateDownloadState.value = UpdateDownloadState.ReadyToInstall(apkFile.absolutePath)
                        onLaunchApkInstaller(apkFile)
                    } else {
                        updateDownloadState.value = UpdateDownloadState.NeedsInstallPermission(apkFile.absolutePath)
                        onRequestInstallPermission()
                    }
                }.onFailure { err ->
                    if (err is CancellationException) throw err
                    updateDownloadState.value = UpdateDownloadState.Error(
                        err.message ?: "Tải bản cập nhật thất bại. Vui lòng thử lại."
                    )
                }
            } catch (_: CancellationException) {
                updateDownloadState.value = UpdateDownloadState.Idle
            }
        }
    }

    fun cancelUpdateDownload() {
        updateDownloadJob?.cancel()
        updateDownloadJob = null
        updateDownloadState.value = UpdateDownloadState.Idle
    }

    fun installDownloadedApk(
        onLaunchApkInstaller: (File) -> Unit,
        onRequestInstallPermission: () -> Unit
    ) {
        val path = when (val state = updateDownloadState.value) {
            is UpdateDownloadState.ReadyToInstall -> state.apkFilePath
            is UpdateDownloadState.NeedsInstallPermission -> state.apkFilePath
            else -> return
        }
        val file = File(path)
        if (!file.exists()) {
            updateDownloadState.value = UpdateDownloadState.Error("File APK tạm đã bị xóa, hãy tải lại.")
            return
        }
        if (appUpdateManager.canInstallPackages()) {
            updateDownloadState.value = UpdateDownloadState.ReadyToInstall(file.absolutePath)
            onLaunchApkInstaller(file)
        } else {
            updateDownloadState.value = UpdateDownloadState.NeedsInstallPermission(file.absolutePath)
            onRequestInstallPermission()
        }
    }

    fun retryInstallIfPermissionJustGranted(onLaunchApkInstaller: (File) -> Unit) {
        val pending = updateDownloadState.value as? UpdateDownloadState.NeedsInstallPermission ?: return
        if (!appUpdateManager.canInstallPackages()) return
        val file = File(pending.apkFilePath)
        if (file.exists()) {
            updateDownloadState.value = UpdateDownloadState.ReadyToInstall(file.absolutePath)
            onLaunchApkInstaller(file)
        }
    }

    fun selectDate(dateKey: String) {
        selectDateRange(DateRangeSelection.single(dateKey))
    }

    fun selectDateRange(range: DateRangeSelection) {
        selectedDateRange.value = range
        summaryError.value = null
        chatError.value = null
        appSummaryError.value = null

        val currentFilter = selectedFilter.value
        if (currentFilter is FeedFilter.ByApp) {
            scheduleAutoAppSummary(range, currentFilter.packageName, currentFilter.appName, forceRefresh = false)
        }
    }

    fun selectToday() {
        selectDateRange(DateRangeSelection.today())
    }

    fun selectFilter(filter: FeedFilter) {
        selectedFilter.value = filter
        appSummaryError.value = null

        if (filter is FeedFilter.ByApp) {
            scheduleAutoAppSummary(
                range = selectedDateRange.value,
                packageName = filter.packageName,
                appName = filter.appName,
                forceRefresh = false
            )
        } else {
            autoAppSummaryJob?.cancel()
            isSummarizingApp.value = false
        }
    }

    fun refreshSelectedAppSummary() {
        val filter = selectedFilter.value as? FeedFilter.ByApp ?: return
        scheduleAutoAppSummary(
            range = selectedDateRange.value,
            packageName = filter.packageName,
            appName = filter.appName,
            forceRefresh = true
        )
    }

    private fun scheduleAutoAppSummary(
        range: DateRangeSelection,
        packageName: String,
        appName: String,
        forceRefresh: Boolean
    ) {
        autoAppSummaryJob?.cancel()
        autoAppSummaryJob = viewModelScope.launch {
            if (!forceRefresh) {
                delay(350L)
            }

            val aiConfig = repository.aiConfigFlow.first()
            if (!aiConfig.isReady()) {
                isSummarizingApp.value = false
                if (forceRefresh) {
                    appSummaryError.value = "Chưa cấu hình API Key AI trong Tab Cài đặt."
                }
                return@launch
            }

            val notificationsForApp = uiState.value.allNotificationsForDate
                .filter { it.packageName == packageName }

            // Kiểm tra nhanh cache Room trước khi bật spinner để chuyển qua app đã tóm tắt đạt 0ms mượt mà
            if (!forceRefresh) {
                val cached = repository.observeAppSummary(range, packageName).first()
                if (cached != null && notificationsForApp.isNotEmpty() && cached.notificationCount >= notificationsForApp.size) {
                    isSummarizingApp.value = false
                    return@launch
                }
            }

            isSummarizingApp.value = true
            appSummaryError.value = null

            val result = repository.generateAppSummary(
                dateRange = range,
                packageName = packageName,
                appName = appName,
                forceRefresh = forceRefresh
            )
            result.onFailure { err ->
                appSummaryError.value = err.message ?: "Không thể tóm tắt thông báo của $appName."
            }
            isSummarizingApp.value = false
        }
    }

    fun updateSearchQuery(query: String) {
        searchQuery.value = query
    }

    fun refreshPermissions(status: PermissionStatus) {
        permissionStatus.value = status
    }

    fun seedDemoNotifications() {
        viewModelScope.launch {
            val count = repository.seedDemoNotifications()
            selectedDateRange.value = DateRangeSelection.today()
            snackbarMessage.value = "Đã tạo $count thông báo mẫu tiếng Việt cho hôm nay."
        }
    }

    fun clearDemoNotifications() {
        viewModelScope.launch {
            val removed = repository.clearDemoNotifications()
            snackbarMessage.value = if (removed > 0) {
                "Đã xóa sạch $removed thông báo mẫu."
            } else {
                "Hiện không có thông báo mẫu nào."
            }
        }
    }

    fun saveAiConfig(config: AiConfig) {
        viewModelScope.launch {
            repository.saveAiConfig(config)
            aiTestResult.value = null
            summaryError.value = null
            appSummaryError.value = null
            snackbarMessage.value = "Đã lưu & kích hoạt ${config.displayLabel()} làm nguồn AI chính."
        }
    }

    fun testAiConnection(config: AiConfig) {
        viewModelScope.launch {
            isTestingAi.value = true
            aiTestResult.value = null
            summaryError.value = null
            appSummaryError.value = null

            // Lưu trước rồi đọc ngược lại từ DataStore để xác nhận chắc chắn API Key đã lưu bền vững
            repository.saveAiConfig(config)
            val persisted = repository.getAiConfig()
            val effectiveConfig = if (persisted.providerType == config.providerType && persisted.isReady()) {
                persisted
            } else {
                config
            }

            val result = repository.testAiConnection(effectiveConfig)
            aiTestResult.value = result.fold(
                onSuccess = { msg ->
                    val persistenceWarning = if (!persisted.isReady()) {
                        " (Cảnh báo: bộ nhớ bảo mật chưa lưu được Key, hãy bấm Lưu & Dùng lại)"
                    } else {
                        " · Đã lưu & đặt làm nguồn AI chính"
                    }
                    AiTestResult(isSuccess = true, message = "$msg$persistenceWarning")
                },
                onFailure = { err ->
                    AiTestResult(
                        isSuccess = false,
                        message = err.message ?: "Kết nối AI thất bại."
                    )
                }
            )
            isTestingAi.value = false
        }
    }

    fun fetchAvailableModels(config: AiConfig) {
        if (isFetchingModels.value) return
        viewModelScope.launch {
            isFetchingModels.value = true
            fetchModelsError.value = null
            val result = repository.fetchAvailableModels(config)
            result.fold(
                onSuccess = { models ->
                    fetchedModelsByProvider.value =
                        fetchedModelsByProvider.value + (config.providerType to models)
                    snackbarMessage.value =
                        "Đã tải ${models.size} model khả dụng của ${config.providerType.shortName}."
                },
                onFailure = { err ->
                    fetchModelsError.value = err.message ?: "Không thể tải danh sách Model."
                }
            )
            isFetchingModels.value = false
        }
    }

    fun generateDailyDigest() {
        if (isSummarizing.value) return
        val range = selectedDateRange.value
        viewModelScope.launch {
            isSummarizing.value = true
            summaryError.value = null
            val result = repository.generateDailyDigest(range)
            result.fold(
                onSuccess = { summary ->
                    snackbarMessage.value =
                        "Đã tạo bản tin AI (${summary.notificationCount} thông báo · ${summary.providerUsed})."
                },
                onFailure = { err ->
                    summaryError.value = err.message ?: "Không thể tóm tắt thông báo."
                }
            )
            isSummarizing.value = false
        }
    }

    fun saveScheduleConfig(config: ScheduleConfig) {
        viewModelScope.launch {
            repository.saveScheduleConfig(config)
            DigestScheduler.syncSchedules(appContext, config)
            snackbarMessage.value = if (config.isEnabled && config.activeSlots().isNotEmpty()) {
                "Đã bật lịch tự động tóm tắt: ${config.fullActiveSlotsLabel()}."
            } else {
                "Đã tắt lịch tự động tóm tắt."
            }
        }
    }

    fun triggerScheduledDigestNow() {
        val currentAi = uiState.value.aiConfig
        if (!currentAi.isReady()) {
            snackbarMessage.value = "Hãy cấu hình API Key AI trước khi chạy thử lịch tóm tắt."
            return
        }
        DigestScheduler.runNowForTest(appContext)
        snackbarMessage.value = "Đã gửi tác vụ WorkManager chạy nền — chờ vài giây để nhận thông báo bản tin!"
    }

    fun selectChatScope(scope: ChatScope) {
        chatScope.value = scope
    }

    fun sendChatMessage(text: String) {
        if (isSendingChat.value || text.isBlank()) return
        val dateKey = selectedDateRange.value.endDateKey
        val scope = chatScope.value
        viewModelScope.launch {
            isSendingChat.value = true
            chatError.value = null
            val result = repository.sendChatMessage(
                dateKey = dateKey,
                scope = scope,
                userText = text
            )
            result.onFailure { err ->
                chatError.value = err.message ?: "Không thể gửi câu hỏi cho AI."
            }
            isSendingChat.value = false
        }
    }

    fun submitUserFeedback(
        sample: FeedbackTargetSample,
        ratedLevel: Int,
        comment: String,
        sendToAiChat: Boolean
    ) {
        val dateKey = selectedDateRange.value.endDateKey
        val scope = chatScope.value
        val coercedLevel = ratedLevel.coerceIn(
            HighlightPriority.IGNORE_LEVEL,
            HighlightPriority.MAX_LEVEL
        )
        val cleanComment = comment.trim()

        viewModelScope.launch {
            repository.saveUserFeedback(
                UserFeedbackEntity(
                    packageName = sample.packageName,
                    appName = sample.appName,
                    senderOrTitle = sample.senderOrTitle,
                    sampleContent = sample.content.take(500),
                    ratedLevel = coercedLevel,
                    userComment = cleanComment,
                    sourceTab = sample.sourceTab,
                    createdAt = System.currentTimeMillis()
                )
            )

            val levelLabel = HighlightPriority.feedbackShortLabel(coercedLevel)
            if (!sendToAiChat) {
                snackbarMessage.value = "Đã lưu đánh giá \"$levelLabel\" để AI học cho các lần tóm tắt sau."
                return@launch
            }

            val aiReady = repository.getAiConfig().isReady()
            if (!aiReady) {
                snackbarMessage.value = "Đã lưu đánh giá \"$levelLabel\". Hãy cấu hình API Key AI để AI đề xuất luật qua Chat."
                return@launch
            }

            val maskOtp = uiState.value.maskOtpEnabled
            val trainingPrompt = PromptBuilder.buildFeedbackTrainingChatMessage(
                appName = sample.appName,
                packageName = sample.packageName,
                senderOrTitle = sample.senderOrTitle,
                sampleContent = sample.content,
                ratedLevel = coercedLevel,
                userComment = cleanComment,
                sourceLabel = sample.sourceLabel,
                maskOtpEnabled = maskOtp
            )

            isSendingChat.value = true
            chatError.value = null
            val result = repository.sendChatMessage(
                dateKey = dateKey,
                scope = scope,
                userText = trainingPrompt
            )
            result.onFailure { err ->
                chatError.value = err.message ?: "Không thể gửi yêu cầu dạy AI."
            }
            isSendingChat.value = false
        }
    }

    fun deleteUserFeedback(id: Long) {
        viewModelScope.launch {
            repository.deleteUserFeedback(id)
            snackbarMessage.value = "Đã xóa mục đánh giá khỏi trí nhớ AI."
        }
    }

    fun clearUserFeedbacks() {
        viewModelScope.launch {
            repository.clearUserFeedbacks()
            snackbarMessage.value = "Đã xóa toàn bộ đánh giá đã dạy AI."
        }
    }

    fun applyProposedRule(messageId: Long, proposal: ProposedRuleAction) {
        viewModelScope.launch {
            val (snapshot, summary) = repository.applyProposedRule(messageId, proposal)
            if (snapshot != null) {
                appliedRuleSnapshotsByMessageId[messageId] = snapshot
            }
            snackbarMessage.value = if (proposal.actionType == ProposedRuleAction.ACTION_EXCLUDE_APP) {
                "Đã thêm ứng dụng vào danh sách bỏ qua."
            } else {
                val hl = summary?.totalHighlighted ?: 0
                val ruleName = snapshot?.appliedRuleName?.ifBlank { proposal.name } ?: proposal.name
                val verb = if (snapshot?.wasMerged == true) "Đã gộp vào luật" else "Đã lưu luật"
                "$verb \"$ruleName\" và quét lại ($hl mục Highlight)."
            }
        }
    }

    fun undoProposedRule(messageId: Long, proposal: ProposedRuleAction) {
        viewModelScope.launch {
            val snapshot = appliedRuleSnapshotsByMessageId.remove(messageId)
            val summary = repository.undoProposedRule(messageId, proposal, snapshot)
            snackbarMessage.value = if (proposal.actionType == ProposedRuleAction.ACTION_EXCLUDE_APP) {
                "Đã hoàn tác danh sách ứng dụng bỏ qua."
            } else {
                val hl = summary?.totalHighlighted ?: 0
                val ruleName = snapshot?.appliedRuleName?.ifBlank { proposal.name } ?: proposal.name
                "Đã hoàn tác luật \"$ruleName\" (còn $hl mục Highlight)."
            }
        }
    }

    fun clearChatHistory() {
        val dateKey = selectedDateRange.value.endDateKey
        viewModelScope.launch {
            repository.clearChatHistory(dateKey)
            chatError.value = null
            snackbarMessage.value = "Đã xóa lịch sử trò chuyện ngày $dateKey."
        }
    }

    fun saveHighlightRule(
        existingId: Long,
        name: String,
        colorHex: String,
        priority: Int,
        targetPackages: List<String>,
        vipSenders: List<String>,
        keywords: List<String>,
        isEnabled: Boolean
    ) {
        viewModelScope.launch {
            val cleanName = name.trim()
            if (cleanName.isEmpty()) return@launch
            val rule = HighlightRuleEntity(
                id = existingId,
                name = cleanName,
                colorHex = colorHex,
                priority = priority.coerceIn(
                    HighlightPriority.MIN_LEVEL,
                    HighlightPriority.MAX_LEVEL
                ),
                targetPackagesJson = repository.encodeRuleItems(targetPackages),
                vipSendersJson = repository.encodeRuleItems(vipSenders),
                keywordsJson = repository.encodeRuleItems(keywords),
                isEnabled = isEnabled
            )
            val summary = repository.saveHighlightRule(rule)
            snackbarMessage.value =
                "Đã lưu luật \"$cleanName\" · Quét lại ${summary.totalEvaluated} thông báo (${summary.totalHighlighted} mục Highlight)."
        }
    }

    fun toggleHighlightRule(rule: HighlightRuleEntity, enabled: Boolean) {
        viewModelScope.launch {
            val summary = repository.toggleHighlightRule(rule, enabled)
            val stateLabel = if (enabled) "Đã bật" else "Đã tắt"
            snackbarMessage.value =
                "$stateLabel luật \"${rule.name}\" · Còn ${summary.totalHighlighted} mục Highlight."
        }
    }

    fun deleteHighlightRule(rule: HighlightRuleEntity) {
        viewModelScope.launch {
            val summary = repository.deleteHighlightRule(rule.id)
            snackbarMessage.value =
                "Đã xóa luật \"${rule.name}\" · Quét lại còn ${summary.totalHighlighted} mục Highlight."
        }
    }

    fun reEvaluateAllNotifications() {
        viewModelScope.launch {
            val summary = repository.reEvaluateAllNotifications()
            snackbarMessage.value =
                "Đã quét lại ${summary.totalEvaluated} thông báo (${summary.totalHighlighted} mục Highlight)."
        }
    }

    fun updateExcludedPackages(packages: Set<String>) {
        viewModelScope.launch {
            repository.setExcludedPackages(packages)
            val userSelectedCount = (packages - SettingsStore.REQUIRED_EXCLUDED_PACKAGES).size
            snackbarMessage.value = "Đã cập nhật danh sách bỏ qua ($userSelectedCount ứng dụng)."
        }
    }

    fun completeOnboarding() {
        viewModelScope.launch {
            repository.setOnboardingCompleted(true)
        }
    }

    fun reopenOnboarding() {
        viewModelScope.launch {
            repository.setOnboardingCompleted(false)
        }
    }

    fun setMaskOtpEnabled(enabled: Boolean) {
        viewModelScope.launch {
            repository.setMaskOtpEnabled(enabled)
        }
    }

    fun clearSnackbar() {
        snackbarMessage.value = null
    }

    fun parseRuleItems(rawJson: String): List<String> = repository.parseRuleItems(rawJson)

    private fun buildAppFilterSummaries(items: List<NotificationEntity>): List<AppFilterSummary> {
        if (items.isEmpty()) return emptyList()
        return items.groupBy { it.packageName }
            .map { (pkg, group) ->
                val displayName = group.firstOrNull { it.appName.isNotBlank() }?.appName
                    ?: pkg.substringAfterLast('.')
                AppFilterSummary(
                    packageName = pkg,
                    appName = displayName,
                    count = group.size,
                    highlightCount = group.count { it.importanceLevel > 0 }
                )
            }
            .sortedWith(
                compareByDescending<AppFilterSummary> { it.count }
                    .thenBy { it.appName.lowercase(viLocale) }
            )
    }

    private fun applyFilterAndSearch(
        items: List<NotificationEntity>,
        filter: FeedFilter,
        query: String
    ): List<NotificationEntity> {
        val byFilter = when (filter) {
            FeedFilter.All -> items
            FeedFilter.Highlight -> items.filter { it.importanceLevel > 0 }
            is FeedFilter.ByApp -> items.filter { it.packageName == filter.packageName }
        }

        val cleanQuery = query.trim().lowercase(viLocale)
        if (cleanQuery.isEmpty()) return byFilter

        return byFilter.filter { item ->
            item.senderOrTitle.lowercase(viLocale).contains(cleanQuery) ||
                item.content.lowercase(viLocale).contains(cleanQuery) ||
                item.appName.lowercase(viLocale).contains(cleanQuery) ||
                (item.matchedRuleName?.lowercase(viLocale)?.contains(cleanQuery) == true)
        }
    }

    private data class FilterBundle(
        val dateRange: DateRangeSelection,
        val filter: FeedFilter,
        val query: String,
        val notifications: List<NotificationEntity>,
        val userFeedbacks: List<UserFeedbackEntity>
    )

    private data class SettingsBundle(
        val rules: List<HighlightRuleEntity>,
        val demoCount: Int,
        val maskOtp: Boolean,
        val onboardingDone: Boolean,
        val excludedPackages: Set<String>
    )

    private data class AiBundle(
        val allProfiles: AllAiProfiles,
        val latestSummary: DailySummaryEntity?,
        val isSummarizing: Boolean,
        val summaryError: String?,
        val chatMessages: List<ChatMessageEntity>
    )

    private data class ChatAndTestBundle(
        val chatScope: ChatScope,
        val isSendingChat: Boolean,
        val chatError: String?,
        val isTestingAi: Boolean,
        val aiTestResult: AiTestResult?
    )

    private data class AppUpdateStatusBundle(
        val availableUpdate: AppUpdateInfo?,
        val bannerDismissed: Boolean,
        val showDialog: Boolean,
        val isChecking: Boolean,
        val checkMessage: String?
    )

    private data class AppUpdateBundle(
        val autoCheckEnabled: Boolean,
        val status: AppUpdateStatusBundle,
        val downloadState: UpdateDownloadState
    )

    private data class AppSummaryBundle(
        val entity: DailySummaryEntity?,
        val isLoading: Boolean,
        val error: String?,
        val uiThemeConfig: UiThemeConfig,
        val appUpdate: AppUpdateBundle
    )

    private data class ModelDiscoveryBundle(
        val modelsByProvider: Map<AiProviderType, List<String>>,
        val isFetching: Boolean,
        val error: String?,
        val scheduleConfig: ScheduleConfig,
        val appSummary: AppSummaryBundle
    )

    private data class DeviceBundle(
        val apps: List<InstalledAppInfo>,
        val perms: PermissionStatus,
        val listenerConnected: Boolean,
        val isRebindingListener: Boolean,
        val message: String?,
        val discovery: ModelDiscoveryBundle
    )

    companion object {
        fun factory(
            appContext: Context,
            repository: DigestRepository,
            installedAppsProvider: InstalledAppsProvider,
            appUpdateManager: AppUpdateManager
        ): ViewModelProvider.Factory {
            return object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return MainViewModel(
                        appContext = appContext.applicationContext,
                        repository = repository,
                        installedAppsProvider = installedAppsProvider,
                        appUpdateManager = appUpdateManager
                    ) as T
                }
            }
        }
    }
}
