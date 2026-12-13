package com.notidigest.ai.data.repository

import com.notidigest.ai.data.ai.AiConfig
import com.notidigest.ai.data.ai.AiProviderType
import com.notidigest.ai.data.ai.AllAiProfiles
import com.notidigest.ai.data.ai.ChatScope
import com.notidigest.ai.data.ai.LlmException
import com.notidigest.ai.data.ai.LlmFactory
import com.notidigest.ai.data.ai.LlmMessage
import com.notidigest.ai.data.ai.PromptBuilder
import com.notidigest.ai.data.ai.ProposedRuleAction
import com.notidigest.ai.data.db.AppDatabase
import com.notidigest.ai.data.db.ChatMessageEntity
import com.notidigest.ai.data.db.DailySummaryEntity
import com.notidigest.ai.data.db.HighlightRuleEntity
import com.notidigest.ai.data.db.NotificationEntity
import com.notidigest.ai.data.demo.DemoNotificationSeeder
import com.notidigest.ai.data.prefs.SettingsStore
import com.notidigest.ai.domain.DateRangeSelection
import com.notidigest.ai.domain.HighlightEngine
import com.notidigest.ai.domain.HighlightPriority
import com.notidigest.ai.service.NotificationParser
import com.notidigest.ai.ui.theme.UiThemeConfig
import com.notidigest.ai.worker.ScheduleConfig
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.time.LocalDate
import java.time.format.DateTimeFormatter

data class ReEvaluateSummary(
    val totalEvaluated: Int,
    val totalHighlighted: Int
)

class DigestRepository(
    private val database: AppDatabase,
    private val highlightEngine: HighlightEngine,
    private val demoSeeder: DemoNotificationSeeder,
    private val settingsStore: SettingsStore,
    private val llmFactory: LlmFactory = LlmFactory()
) {

    private val json = Json { ignoreUnknownKeys = true }

    val onboardingCompletedFlow: Flow<Boolean> = settingsStore.onboardingCompletedFlow
    val maskOtpEnabledFlow: Flow<Boolean> = settingsStore.maskOtpEnabledFlow
    val excludedPackagesFlow: Flow<Set<String>> = settingsStore.excludedPackagesFlow
    val allAiProfilesFlow: Flow<AllAiProfiles> = settingsStore.allAiProfilesFlow
    val aiConfigFlow: Flow<AiConfig> = settingsStore.aiConfigFlow
    val scheduleConfigFlow: Flow<ScheduleConfig> = settingsStore.scheduleConfigFlow
    val uiThemeConfigFlow: Flow<UiThemeConfig> = settingsStore.uiThemeConfigFlow
    val autoCheckUpdateEnabledFlow: Flow<Boolean> = settingsStore.autoCheckUpdateEnabledFlow
    val demoCountFlow: Flow<Int> = database.notificationDao().observeDemoCount()

    fun observeNotificationsByDate(dateKey: String): Flow<List<NotificationEntity>> {
        return database.notificationDao().observeByDate(dateKey)
    }

    fun observeNotificationsByRange(range: DateRangeSelection): Flow<List<NotificationEntity>> {
        return database.notificationDao().observeByDateRange(range.startDateKey, range.endDateKey)
    }

    fun observeHighlightRules(): Flow<List<HighlightRuleEntity>> {
        return database.highlightRuleDao().observeAll()
    }

    fun observeLatestSummary(storageKey: String): Flow<DailySummaryEntity?> {
        return database.dailySummaryDao().observeLatestByDate(storageKey)
    }

    fun appSummaryStorageKey(dateRange: DateRangeSelection, packageName: String): String {
        return "app:${dateRange.storageKey}:$packageName"
    }

    fun observeAppSummary(dateRange: DateRangeSelection, packageName: String): Flow<DailySummaryEntity?> {
        return database.dailySummaryDao().observeLatestByDate(appSummaryStorageKey(dateRange, packageName))
    }

    fun observeChatMessages(dateKey: String): Flow<List<ChatMessageEntity>> {
        return database.chatMessageDao().observeByDate(dateKey)
    }

    suspend fun ensureInitialized() {
        database.ensureDefaultRulesSeeded()
        migratePriorityScaleIfNeeded()
        cleanupCumulativeDuplicates()
    }

    private suspend fun migratePriorityScaleIfNeeded() {
        if (settingsStore.getPriorityScaleV2Migrated()) return
        val dao = database.highlightRuleDao()
        val existing = dao.observeAll().first()
        val isLegacyScale = existing.isNotEmpty() && existing.all { it.priority <= 2 }
        if (isLegacyScale) {
            existing.forEach { rule ->
                val upgraded = HighlightPriority.migrateLegacyPriority(rule.priority)
                if (upgraded != rule.priority) {
                    dao.upsert(rule.copy(priority = upgraded))
                }
            }
            reEvaluateAllNotifications()
        }
        settingsStore.setPriorityScaleV2Migrated(true)
    }

    suspend fun cleanupCumulativeDuplicates(): Int {
        val dao = database.notificationDao()
        val allItems = dao.getAllOnce()
        val redundantIds = NotificationParser.findRedundantCumulativeDuplicateIds(allItems)
        if (redundantIds.isEmpty()) return 0
        var removed = 0
        redundantIds.chunked(200).forEach { chunk ->
            removed += dao.deleteByIds(chunk)
        }
        return removed
    }

    suspend fun seedDemoNotifications(): Int {
        return demoSeeder.seedTodayDemoNotifications()
    }

    suspend fun clearDemoNotifications(): Int {
        return demoSeeder.clearDemoNotifications()
    }

    suspend fun setOnboardingCompleted(completed: Boolean) {
        settingsStore.setOnboardingCompleted(completed)
    }

    suspend fun setMaskOtpEnabled(enabled: Boolean) {
        settingsStore.setMaskOtpEnabled(enabled)
    }

    suspend fun setExcludedPackages(packages: Set<String>) {
        settingsStore.setExcludedPackages(packages)
    }

    suspend fun saveAiConfig(config: AiConfig) {
        settingsStore.saveAiConfig(config)
    }

    suspend fun saveScheduleConfig(config: ScheduleConfig) {
        settingsStore.saveScheduleConfig(config)
    }

    suspend fun getAiConfig(): AiConfig = settingsStore.getAiConfig()

    suspend fun testAiConnection(config: AiConfig): Result<String> {
        return llmFactory.create(config).testConnection()
    }

    suspend fun fetchAvailableModels(config: AiConfig): Result<List<String>> {
        return llmFactory.create(config).fetchAvailableModels()
    }

    /**
     * Gọi AI với nguồn chính đang kích hoạt; nếu gặp lỗi quá tải tạm thời (503 High Demand / 429)
     * sẽ tự động dự phòng sang hãng Cloud AI khác đã nhập sẵn API Key (VD: Gemini quá tải → tự sang Groq).
     */
    private suspend fun completeWithSmartFailover(
        systemPrompt: String,
        messages: List<LlmMessage>,
        expectJson: Boolean
    ): Pair<String, String> {
        val allProfiles = settingsStore.allAiProfilesFlow.first()
        val primaryConfig = allProfiles.activeConfig()
        if (!primaryConfig.isReady()) {
            throw LlmException("Bạn chưa cấu hình API Key / Model AI. Hãy mở Tab Cài đặt để thiết lập.")
        }

        val primaryProvider = llmFactory.create(primaryConfig)
        try {
            val reply = primaryProvider.complete(
                systemPrompt = systemPrompt,
                messages = messages,
                expectJson = expectJson
            )
            return reply to primaryProvider.displayLabel
        } catch (primaryError: Throwable) {
            if (!isTransientOverloadError(primaryError)) {
                throw primaryError
            }

            val fallbackOrder = listOf(
                AiProviderType.GROQ,
                AiProviderType.GEMINI,
                AiProviderType.OPENROUTER,
                AiProviderType.OPENAI
            )
            val backups = fallbackOrder
                .filter { it != primaryConfig.providerType }
                .map { allProfiles.profileFor(it) }
                .filter { it.isReady() }

            for (backupConfig in backups) {
                val backupProvider = llmFactory.create(backupConfig)
                val attempt = runCatching {
                    backupProvider.complete(
                        systemPrompt = systemPrompt,
                        messages = messages,
                        expectJson = expectJson
                    )
                }
                if (attempt.isSuccess) {
                    return attempt.getOrThrow() to "${backupProvider.displayLabel} (dự phòng)"
                }
            }

            throw primaryError
        }
    }

    private fun isTransientOverloadError(error: Throwable): Boolean {
        val msg = error.message.orEmpty().lowercase()
        return "503" in msg ||
            "429" in msg ||
            "high demand" in msg ||
            "overloaded" in msg ||
            "quá tải" in msg ||
            "vượt giới hạn" in msg
    }

    suspend fun generateDailyDigest(dateRange: DateRangeSelection): Result<DailySummaryEntity> = runCatching {
        val notifications = database.notificationDao().getByDateRangeOnce(
            startDateKey = dateRange.startDateKey,
            endDateKey = dateRange.endDateKey
        )
        if (notifications.isEmpty()) {
            throw LlmException("Chưa có thông báo nào trong khoảng ${dateRange.formatDisplayVietnamese()} để tóm tắt.")
        }

        val maskOtp = settingsStore.getMaskOtpEnabled()
        val (rawResponse, providerUsedLabel) = completeWithSmartFailover(
            systemPrompt = PromptBuilder.buildDailyDigestSystemPrompt(),
            messages = listOf(
                LlmMessage(
                    role = "user",
                    content = PromptBuilder.buildDailyDigestUserPrompt(
                        dateRange = dateRange,
                        notifications = notifications,
                        maskOtpEnabled = maskOtp
                    )
                )
            ),
            expectJson = true
        )

        val structured = PromptBuilder.parseStructuredDigest(rawResponse)
        val entity = DailySummaryEntity(
            dateKey = dateRange.storageKey,
            summaryJson = PromptBuilder.encodeStructuredDigest(structured),
            providerUsed = providerUsedLabel,
            notificationCount = notifications.size,
            createdAt = System.currentTimeMillis()
        )
        val insertedId = database.dailySummaryDao().insert(entity)
        entity.copy(id = insertedId)
    }

    suspend fun generateAppSummary(
        dateRange: DateRangeSelection,
        packageName: String,
        appName: String,
        forceRefresh: Boolean = false
    ): Result<DailySummaryEntity> = runCatching {
        val appNotifications = database.notificationDao().getByDateRangeAndPackageOnce(
            startDateKey = dateRange.startDateKey,
            endDateKey = dateRange.endDateKey,
            packageName = packageName
        )
        if (appNotifications.isEmpty()) {
            throw LlmException("Không có thông báo nào của $appName trong khoảng ${dateRange.formatDisplayVietnamese()}.")
        }

        val storageKey = appSummaryStorageKey(dateRange, packageName)
        if (!forceRefresh) {
            val cached = database.dailySummaryDao().observeLatestByDate(storageKey).first()
            if (cached != null && cached.notificationCount >= appNotifications.size) {
                return@runCatching cached
            }
        }

        val maskOtp = settingsStore.getMaskOtpEnabled()
        val (rawResponse, providerUsedLabel) = completeWithSmartFailover(
            systemPrompt = PromptBuilder.buildAppSummarySystemPrompt(appName),
            messages = listOf(
                LlmMessage(
                    role = "user",
                    content = PromptBuilder.buildAppSummaryUserPrompt(
                        appName = appName,
                        dateRange = dateRange,
                        notifications = appNotifications,
                        maskOtpEnabled = maskOtp
                    )
                )
            ),
            expectJson = true
        )

        val parsed = PromptBuilder.parseAppSummary(rawResponse)
        val entity = DailySummaryEntity(
            dateKey = storageKey,
            summaryJson = PromptBuilder.encodeAppSummary(parsed),
            providerUsed = providerUsedLabel,
            notificationCount = appNotifications.size,
            createdAt = System.currentTimeMillis()
        )
        val insertedId = database.dailySummaryDao().insert(entity)
        entity.copy(id = insertedId)
    }

    suspend fun sendChatMessage(
        dateKey: String,
        scope: ChatScope,
        userText: String
    ): Result<Unit> = runCatching {
        val cleanText = userText.trim()
        if (cleanText.isEmpty()) return@runCatching

        val config = settingsStore.getAiConfig()
        if (!config.isReady()) {
            throw LlmException("Bạn chưa cấu hình API Key / Model AI. Hãy mở Tab Cài đặt để thiết lập.")
        }

        val chatDao = database.chatMessageDao()
        val previousMessages = chatDao.observeByDate(dateKey).first().takeLast(10)

        val now = System.currentTimeMillis()
        chatDao.insert(
            ChatMessageEntity(
                dateKey = dateKey,
                role = "user",
                message = cleanText,
                createdAt = now
            )
        )

        val contextNotifications = loadNotificationsForScope(dateKey, scope)
        val existingRules = database.highlightRuleDao().observeAll().first()
        val maskOtp = settingsStore.getMaskOtpEnabled()

        val systemPrompt = PromptBuilder.buildChatSystemPrompt(
            scope = scope,
            notifications = contextNotifications,
            existingRules = existingRules,
            maskOtpEnabled = maskOtp
        )

        val conversation = previousMessages.map { LlmMessage(it.role, it.message) } +
            LlmMessage("user", cleanText)

        val (rawReply, _) = completeWithSmartFailover(
            systemPrompt = systemPrompt,
            messages = conversation,
            expectJson = false
        )

        val parsedReply = PromptBuilder.extractChatRuleProposal(rawReply)
        chatDao.insert(
            ChatMessageEntity(
                dateKey = dateKey,
                role = "assistant",
                message = parsedReply.visibleMessage,
                proposedRuleJson = parsedReply.proposalJson,
                isRuleApplied = false,
                createdAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun applyProposedRule(
        messageId: Long,
        proposal: ProposedRuleAction
    ): Pair<Long?, ReEvaluateSummary?> {
        val chatDao = database.chatMessageDao()
        return if (proposal.actionType.equals(ProposedRuleAction.ACTION_EXCLUDE_APP, ignoreCase = true)) {
            val currentExcluded = settingsStore.getExcludedPackages()
            val updated = currentExcluded + proposal.targetPackages.filter { it.isNotBlank() }
            settingsStore.setExcludedPackages(updated)
            chatDao.markRuleApplied(messageId, true)
            null to null
        } else {
            val rule = HighlightRuleEntity(
                name = proposal.name.ifBlank { "Luật AI đề xuất" },
                colorHex = proposal.colorHex.ifBlank { "#EF4444" },
                priority = proposal.priority.coerceIn(
                    HighlightPriority.MIN_LEVEL,
                    HighlightPriority.MAX_LEVEL
                ),
                targetPackagesJson = encodeRuleItems(proposal.targetPackages),
                vipSendersJson = encodeRuleItems(proposal.vipSenders),
                keywordsJson = encodeRuleItems(proposal.keywords),
                isEnabled = true
            )
            val insertedRuleId = database.highlightRuleDao().upsert(rule)
            val summary = reEvaluateAllNotifications()
            chatDao.markRuleApplied(messageId, true)
            insertedRuleId to summary
        }
    }

    suspend fun undoProposedRule(
        messageId: Long,
        proposal: ProposedRuleAction,
        createdRuleId: Long?
    ): ReEvaluateSummary? {
        val chatDao = database.chatMessageDao()
        return if (proposal.actionType.equals(ProposedRuleAction.ACTION_EXCLUDE_APP, ignoreCase = true)) {
            val currentExcluded = settingsStore.getExcludedPackages()
            val updated = currentExcluded - proposal.targetPackages.toSet()
            settingsStore.setExcludedPackages(updated)
            chatDao.markRuleApplied(messageId, false)
            null
        } else {
            if (createdRuleId != null && createdRuleId > 0L) {
                database.highlightRuleDao().deleteById(createdRuleId)
            } else {
                val matching = database.highlightRuleDao().observeAll().first()
                    .lastOrNull { it.name.equals(proposal.name, ignoreCase = true) }
                if (matching != null) {
                    database.highlightRuleDao().deleteById(matching.id)
                }
            }
            val summary = reEvaluateAllNotifications()
            chatDao.markRuleApplied(messageId, false)
            summary
        }
    }

    suspend fun clearChatHistory(dateKey: String) {
        database.chatMessageDao().deleteByDate(dateKey)
    }

    suspend fun saveHighlightRule(rule: HighlightRuleEntity): ReEvaluateSummary {
        database.highlightRuleDao().upsert(rule)
        return reEvaluateAllNotifications()
    }

    suspend fun toggleHighlightRule(rule: HighlightRuleEntity, enabled: Boolean): ReEvaluateSummary {
        database.highlightRuleDao().upsert(rule.copy(isEnabled = enabled))
        return reEvaluateAllNotifications()
    }

    suspend fun deleteHighlightRule(ruleId: Long): ReEvaluateSummary {
        database.highlightRuleDao().deleteById(ruleId)
        return reEvaluateAllNotifications()
    }

    suspend fun reEvaluateDate(dateKey: String): ReEvaluateSummary {
        val rules = database.highlightRuleDao().getEnabledRules()
        val notificationDao = database.notificationDao()
        val items = notificationDao.getByDateOnce(dateKey)
        return applyRulesToItems(items, rules)
    }

    suspend fun reEvaluateAllNotifications(): ReEvaluateSummary {
        val rules = database.highlightRuleDao().getEnabledRules()
        val items = database.notificationDao().getAllOnce()
        return applyRulesToItems(items, rules)
    }

    private suspend fun loadNotificationsForScope(
        dateKey: String,
        scope: ChatScope
    ): List<NotificationEntity> {
        val notificationDao = database.notificationDao()
        return when (scope) {
            ChatScope.TODAY -> notificationDao.getByDateOnce(dateKey)
            ChatScope.HIGHLIGHT_ONLY -> notificationDao.getByDateOnce(dateKey)
                .filter { it.importanceLevel > 0 }
            ChatScope.LAST_3_DAYS -> {
                val baseDate = runCatching { LocalDate.parse(dateKey, DateTimeFormatter.ISO_LOCAL_DATE) }
                    .getOrElse { LocalDate.now() }
                val keys = (0L..2L).map { offset ->
                    baseDate.minusDays(offset).format(DateTimeFormatter.ISO_LOCAL_DATE)
                }
                notificationDao.getByDateKeysOnce(keys)
            }
        }
    }

    private suspend fun applyRulesToItems(
        items: List<NotificationEntity>,
        rules: List<HighlightRuleEntity>
    ): ReEvaluateSummary {
        val notificationDao = database.notificationDao()
        var highlightedCount = 0

        for (item in items) {
            val match = highlightEngine.evaluate(
                packageName = item.packageName,
                senderOrTitle = item.senderOrTitle,
                content = item.content,
                rules = rules
            )
            if (match.importanceLevel > 0) {
                highlightedCount++
            }
            if (item.importanceLevel != match.importanceLevel ||
                item.matchedRuleName != match.matchedRuleName ||
                item.matchedRuleColorHex != match.matchedRuleColorHex
            ) {
                notificationDao.updateHighlight(
                    id = item.id,
                    importanceLevel = match.importanceLevel,
                    matchedRuleName = match.matchedRuleName,
                    matchedRuleColorHex = match.matchedRuleColorHex
                )
            }
        }

        return ReEvaluateSummary(
            totalEvaluated = items.size,
            totalHighlighted = highlightedCount
        )
    }

    fun parseRuleItems(rawJson: String): List<String> {
        return highlightEngine.parseStringList(rawJson)
    }

    fun encodeRuleItems(items: List<String>): String {
        val cleaned = items.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
        return json.encodeToString(cleaned)
    }

    suspend fun saveUiThemeConfig(config: UiThemeConfig) {
        settingsStore.saveUiThemeConfig(config)
    }

    suspend fun setAutoCheckUpdateEnabled(enabled: Boolean) {
        settingsStore.setAutoCheckUpdateEnabled(enabled)
    }

    suspend fun getLastUpdateCheckMs(): Long = settingsStore.getLastUpdateCheckMs()

    suspend fun setLastUpdateCheckMs(timestampMs: Long) {
        settingsStore.setLastUpdateCheckMs(timestampMs)
    }

    suspend fun getDismissedUpdateTag(): String = settingsStore.getDismissedUpdateTag()

    suspend fun setDismissedUpdateTag(tag: String) {
        settingsStore.setDismissedUpdateTag(tag)
    }
}
