package com.notidigest.ai.ui.viewmodel

import android.content.Context
import androidx.compose.ui.graphics.ImageBitmap
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.notidigest.ai.data.ai.AiConfig
import com.notidigest.ai.data.ai.AiProviderType
import com.notidigest.ai.data.ai.AllAiProfiles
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
import com.notidigest.ai.data.prefs.SettingsStore
import com.notidigest.ai.data.repository.DigestRepository
import com.notidigest.ai.domain.DateRangeSelection
import com.notidigest.ai.service.AppNotificationListener
import com.notidigest.ai.service.NotificationParser
import com.notidigest.ai.worker.DigestScheduler
import com.notidigest.ai.worker.ScheduleConfig
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.Locale

enum class FeedFilter(val label: String) {
    ALL("Tất cả"),
    HIGHLIGHT("Highlight"),
    ZALO("Zalo"),
    TELEGRAM("Telegram"),
    MESSENGER("Messenger")
}

data class PermissionStatus(
    val notificationAccessGranted: Boolean = false,
    val postNotificationsGranted: Boolean = true,
    val ignoringBatteryOptimizations: Boolean = false
)

data class AiTestResult(
    val isSuccess: Boolean,
    val message: String
)

data class MainUiState(
    val selectedDateRange: DateRangeSelection = DateRangeSelection.today(),
    val selectedDateKey: String = NotificationParser.todayDateKey(),
    val selectedFilter: FeedFilter = FeedFilter.ALL,
    val searchQuery: String = "",
    val allNotificationsForDate: List<NotificationEntity> = emptyList(),
    val filteredNotifications: List<NotificationEntity> = emptyList(),
    val highlightNotifications: List<NotificationEntity> = emptyList(),
    val highlightRules: List<HighlightRuleEntity> = emptyList(),
    val installedApps: List<InstalledAppInfo> = emptyList(),
    val excludedPackages: Set<String> = SettingsStore.DEFAULT_EXCLUDED_PACKAGES,
    val demoCount: Int = 0,
    val maskOtpEnabled: Boolean = true,
    val onboardingCompleted: Boolean? = null,
    val permissionStatus: PermissionStatus = PermissionStatus(),
    val isListenerServiceConnected: Boolean = false,
    val allAiProfiles: AllAiProfiles = AllAiProfiles(),
    val aiConfig: AiConfig = AiConfig(),
    val scheduleConfig: ScheduleConfig = ScheduleConfig(),
    val latestSummary: DailySummaryEntity? = null,
    val parsedSummary: StructuredDailyDigest? = null,
    val isSummarizing: Boolean = false,
    val summaryError: String? = null,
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
)

@OptIn(ExperimentalCoroutinesApi::class)
class MainViewModel(
    private val appContext: Context,
    private val repository: DigestRepository,
    private val installedAppsProvider: InstalledAppsProvider
) : ViewModel() {

    private val viLocale: Locale = Locale.forLanguageTag("vi-VN")

    private val selectedDateRange = MutableStateFlow(DateRangeSelection.today())
    private val selectedFilter = MutableStateFlow(FeedFilter.ALL)
    private val searchQuery = MutableStateFlow("")
    private val installedApps = MutableStateFlow<List<InstalledAppInfo>>(emptyList())
    private val permissionStatus = MutableStateFlow(PermissionStatus())
    private val snackbarMessage = MutableStateFlow<String?>(null)

    private val isSummarizing = MutableStateFlow(false)
    private val summaryError = MutableStateFlow<String?>(null)
    private val chatScope = MutableStateFlow(ChatScope.TODAY)
    private val isSendingChat = MutableStateFlow(false)
    private val chatError = MutableStateFlow<String?>(null)
    private val isTestingAi = MutableStateFlow(false)
    private val aiTestResult = MutableStateFlow<AiTestResult?>(null)
    private val fetchedModelsByProvider = MutableStateFlow<Map<AiProviderType, List<String>>>(emptyMap())
    private val isFetchingModels = MutableStateFlow(false)
    private val fetchModelsError = MutableStateFlow<String?>(null)

    private val createdRuleIdsByMessageId = mutableMapOf<Long, Long>()

    init {
        refreshInstalledApps()
    }

    private val notificationsForDate = selectedDateRange.flatMapLatest { range ->
        repository.observeNotificationsByRange(range)
    }

    private val latestSummaryForDate = selectedDateRange.flatMapLatest { range ->
        repository.observeLatestSummary(range.storageKey)
    }

    private val chatMessagesForDate = selectedDateRange.flatMapLatest { range ->
        repository.observeChatMessages(range.endDateKey)
    }

    private val filterControlsFlow = combine(
        selectedDateRange,
        selectedFilter,
        searchQuery,
        notificationsForDate
    ) { range, filter, query, notifications ->
        FilterBundle(range, filter, query, notifications)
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
        repository.scheduleConfigFlow
    ) { modelsMap, fetching, fetchErr, schedule ->
        ModelDiscoveryBundle(modelsMap, fetching, fetchErr, schedule)
    }

    private val deviceFlow = combine(
        installedApps,
        permissionStatus,
        AppNotificationListener.isServiceConnected,
        snackbarMessage,
        modelDiscoveryFlow
    ) { apps, perms, listenerConnected, message, discovery ->
        DeviceBundle(apps, perms, listenerConnected, message, discovery)
    }

    val uiState: StateFlow<MainUiState> = combine(
        filterControlsFlow,
        settingsFlow,
        aiFlow,
        chatAndTestFlow,
        deviceFlow
    ) { filterBundle, settingsBundle, aiBundle, chatTestBundle, deviceBundle ->
        val filtered = applyFilterAndSearch(
            items = filterBundle.notifications,
            filter = filterBundle.filter,
            query = filterBundle.query
        )
        val highlights = filterBundle.notifications.filter { it.importanceLevel > 0 }
        val parsedDigest = aiBundle.latestSummary?.let { entity ->
            PromptBuilder.parseStructuredDigest(entity.summaryJson)
        }

        MainUiState(
            selectedDateRange = filterBundle.dateRange,
            selectedDateKey = filterBundle.dateRange.endDateKey,
            selectedFilter = filterBundle.filter,
            searchQuery = filterBundle.query,
            allNotificationsForDate = filterBundle.notifications,
            filteredNotifications = filtered,
            highlightNotifications = highlights,
            highlightRules = settingsBundle.rules,
            installedApps = deviceBundle.apps,
            excludedPackages = settingsBundle.excludedPackages,
            demoCount = settingsBundle.demoCount,
            maskOtpEnabled = settingsBundle.maskOtp,
            onboardingCompleted = settingsBundle.onboardingDone,
            permissionStatus = deviceBundle.perms,
            isListenerServiceConnected = deviceBundle.listenerConnected,
            allAiProfiles = aiBundle.allProfiles,
            aiConfig = aiBundle.allProfiles.activeConfig(),
            scheduleConfig = deviceBundle.discovery.scheduleConfig,
            latestSummary = aiBundle.latestSummary,
            parsedSummary = parsedDigest,
            isSummarizing = aiBundle.isSummarizing,
            summaryError = aiBundle.summaryError,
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

    suspend fun loadAppIcon(packageName: String): ImageBitmap? {
        return installedAppsProvider.loadAppIcon(packageName)
    }

    fun selectDate(dateKey: String) {
        selectedDateRange.value = DateRangeSelection.single(dateKey)
        summaryError.value = null
        chatError.value = null
    }

    fun selectDateRange(range: DateRangeSelection) {
        selectedDateRange.value = range
        summaryError.value = null
        chatError.value = null
    }

    fun selectToday() {
        selectDateRange(DateRangeSelection.today())
    }

    fun selectFilter(filter: FeedFilter) {
        selectedFilter.value = filter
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
            snackbarMessage.value = "Đã lưu cấu hình AI (${config.displayLabel()})."
        }
    }

    fun testAiConnection(config: AiConfig) {
        viewModelScope.launch {
            isTestingAi.value = true
            aiTestResult.value = null
            repository.saveAiConfig(config)
            val result = repository.testAiConnection(config)
            aiTestResult.value = result.fold(
                onSuccess = { msg -> AiTestResult(isSuccess = true, message = msg) },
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
                "Đã bật lịch tự động tóm tắt: ${config.activeSlotsLabel()}."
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

    fun applyProposedRule(messageId: Long, proposal: ProposedRuleAction) {
        viewModelScope.launch {
            val (createdId, summary) = repository.applyProposedRule(messageId, proposal)
            if (createdId != null) {
                createdRuleIdsByMessageId[messageId] = createdId
            }
            snackbarMessage.value = if (proposal.actionType == ProposedRuleAction.ACTION_EXCLUDE_APP) {
                "Đã thêm ứng dụng vào danh sách bỏ qua."
            } else {
                val hl = summary?.totalHighlighted ?: 0
                "Đã áp dụng luật \"${proposal.name}\" và quét lại ($hl mục Highlight)."
            }
        }
    }

    fun undoProposedRule(messageId: Long, proposal: ProposedRuleAction) {
        viewModelScope.launch {
            val createdId = createdRuleIdsByMessageId.remove(messageId)
            val summary = repository.undoProposedRule(messageId, proposal, createdId)
            snackbarMessage.value = if (proposal.actionType == ProposedRuleAction.ACTION_EXCLUDE_APP) {
                "Đã hoàn tác danh sách ứng dụng bỏ qua."
            } else {
                val hl = summary?.totalHighlighted ?: 0
                "Đã hoàn tác luật \"${proposal.name}\" (còn $hl mục Highlight)."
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
                priority = priority.coerceIn(1, 2),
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

    private fun applyFilterAndSearch(
        items: List<NotificationEntity>,
        filter: FeedFilter,
        query: String
    ): List<NotificationEntity> {
        val byFilter = when (filter) {
            FeedFilter.ALL -> items
            FeedFilter.HIGHLIGHT -> items.filter { it.importanceLevel > 0 }
            FeedFilter.ZALO -> items.filter {
                it.packageName == "com.zing.zalo" || it.appName.equals("Zalo", ignoreCase = true)
            }
            FeedFilter.TELEGRAM -> items.filter {
                it.packageName.contains("telegram", ignoreCase = true) ||
                    it.packageName == "org.thunderdog.challegram" ||
                    it.appName.contains("Telegram", ignoreCase = true)
            }
            FeedFilter.MESSENGER -> items.filter {
                it.packageName == "com.facebook.orca" ||
                    it.packageName == "com.facebook.mlite" ||
                    it.appName.contains("Messenger", ignoreCase = true)
            }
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
        val notifications: List<NotificationEntity>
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

    private data class ModelDiscoveryBundle(
        val modelsByProvider: Map<AiProviderType, List<String>>,
        val isFetching: Boolean,
        val error: String?,
        val scheduleConfig: ScheduleConfig
    )

    private data class DeviceBundle(
        val apps: List<InstalledAppInfo>,
        val perms: PermissionStatus,
        val listenerConnected: Boolean,
        val message: String?,
        val discovery: ModelDiscoveryBundle
    )

    companion object {
        fun factory(
            appContext: Context,
            repository: DigestRepository,
            installedAppsProvider: InstalledAppsProvider
        ): ViewModelProvider.Factory {
            return object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return MainViewModel(
                        appContext = appContext.applicationContext,
                        repository = repository,
                        installedAppsProvider = installedAppsProvider
                    ) as T
                }
            }
        }
    }
}
