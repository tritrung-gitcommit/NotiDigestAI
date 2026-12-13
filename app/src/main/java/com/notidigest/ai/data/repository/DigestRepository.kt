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
import com.notidigest.ai.data.db.UserFeedbackEntity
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

data class RuleApplySnapshot(
    val createdRuleId: Long? = null,
    val previousRuleStates: List<HighlightRuleEntity> = emptyList(),
    val appliedRuleName: String = "",
    val wasMerged: Boolean = false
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

    fun observeUserFeedbacks(limit: Int = 50): Flow<List<UserFeedbackEntity>> {
        return database.userFeedbackDao().observeRecent(limit)
    }

    suspend fun saveUserFeedback(entity: UserFeedbackEntity): Long {
        return database.userFeedbackDao().insert(entity)
    }

    suspend fun deleteUserFeedback(id: Long) {
        database.userFeedbackDao().deleteById(id)
    }

    suspend fun clearUserFeedbacks() {
        database.userFeedbackDao().deleteAll()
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
        val recentFeedbacks = database.userFeedbackDao().getRecentOnce(20)
        val (rawResponse, providerUsedLabel) = completeWithSmartFailover(
            systemPrompt = PromptBuilder.buildDailyDigestSystemPrompt(
                userFeedbacks = recentFeedbacks,
                maskOtpEnabled = maskOtp
            ),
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
        val recentFeedbacks = database.userFeedbackDao().getRecentOnce(20)
        val (rawResponse, providerUsedLabel) = completeWithSmartFailover(
            systemPrompt = PromptBuilder.buildAppSummarySystemPrompt(
                appName = appName,
                userFeedbacks = recentFeedbacks,
                maskOtpEnabled = maskOtp
            ),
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
        val recentFeedbacks = database.userFeedbackDao().getRecentOnce(20)
        val maskOtp = settingsStore.getMaskOtpEnabled()

        val systemPrompt = PromptBuilder.buildChatSystemPrompt(
            scope = scope,
            notifications = contextNotifications,
            existingRules = existingRules,
            maskOtpEnabled = maskOtp,
            userFeedbacks = recentFeedbacks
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
    ): Pair<RuleApplySnapshot?, ReEvaluateSummary?> {
        val chatDao = database.chatMessageDao()
        return if (proposal.actionType.equals(ProposedRuleAction.ACTION_EXCLUDE_APP, ignoreCase = true)) {
            val currentExcluded = settingsStore.getExcludedPackages()
            val updated = currentExcluded + proposal.targetPackages.filter { it.isNotBlank() }
            settingsStore.setExcludedPackages(updated)
            chatDao.markRuleApplied(messageId, true)
            null to null
        } else {
            val ruleDao = database.highlightRuleDao()
            val allExisting = ruleDao.observeAll().first()
            val coercedPriority = proposal.priority.coerceIn(
                HighlightPriority.MIN_LEVEL,
                HighlightPriority.MAX_LEVEL
            )
            val priorityObj = HighlightPriority.fromLevel(coercedPriority)
            val resolvedName = proposal.name.trim().ifEmpty { priorityObj.personalRuleName() }
            val isPersonalBucket = HighlightPriority.isPersonalRuleName(resolvedName)
            val resolvedColor = proposal.colorHex.trim().ifEmpty { priorityObj.badgeColorHex }

            val incomingPackages = proposal.targetPackages.map { it.trim() }.filter { it.isNotEmpty() }
            val incomingSenders = proposal.vipSenders.map { it.trim() }.filter { it.isNotEmpty() }
            val incomingKeywords = proposal.keywords.map { it.trim() }.filter { it.isNotEmpty() }

            val previousStates = mutableListOf<HighlightRuleEntity>()

            // Nếu áp dụng vào bộ Luật Cá Nhân (Cá nhân · *): tự chuyển mức các VIP sender trùng khỏi bucket cũ
            if (isPersonalBucket && incomingSenders.isNotEmpty()) {
                val otherPersonalBuckets = allExisting.filter {
                    HighlightPriority.isPersonalRuleName(it.name) &&
                        !it.name.equals(resolvedName, ignoreCase = true)
                }
                for (other in otherPersonalBuckets) {
                    val existingSenders = parseRuleItems(other.vipSendersJson)
                    val remainingSenders = HighlightEngine.removeTokensCaseInsensitive(existingSenders, incomingSenders)
                    if (remainingSenders.size != existingSenders.size) {
                        previousStates.add(other)
                        val remainingKeywords = parseRuleItems(other.keywordsJson)
                        if (remainingSenders.isEmpty() && remainingKeywords.isEmpty()) {
                            ruleDao.deleteById(other.id)
                        } else {
                            ruleDao.upsert(
                                other.copy(vipSendersJson = encodeRuleItems(remainingSenders))
                            )
                        }
                    }
                }
            }

            // Nếu đã có luật trùng tên → tự gộp (auto-merge) thay vì tạo bản sao trùng tên
            val existingSameName = allExisting.firstOrNull {
                it.name.equals(resolvedName, ignoreCase = true)
            }

            val snapshot = if (existingSameName != null) {
                previousStates.add(existingSameName)
                val existingPackages = parseRuleItems(existingSameName.targetPackagesJson)
                val mergedPackages = if (existingPackages.isEmpty() || incomingPackages.isEmpty()) {
                    // Nếu 1 trong 2 áp dụng mọi app thì giữ mọi app để không vô tình thu hẹp luật cũ
                    if (existingPackages.isEmpty() && incomingPackages.isNotEmpty() &&
                        parseRuleItems(existingSameName.vipSendersJson).isEmpty() &&
                        parseRuleItems(existingSameName.keywordsJson).isEmpty()
                    ) {
                        incomingPackages
                    } else if (existingPackages.isEmpty()) {
                        emptyList()
                    } else {
                        HighlightEngine.mergeTokensDistinct(existingPackages, incomingPackages)
                    }
                } else {
                    HighlightEngine.mergeTokensDistinct(existingPackages, incomingPackages)
                }
                val mergedSenders = HighlightEngine.mergeTokensDistinct(
                    parseRuleItems(existingSameName.vipSendersJson),
                    incomingSenders
                )
                val mergedKeywords = HighlightEngine.mergeTokensDistinct(
                    parseRuleItems(existingSameName.keywordsJson),
                    incomingKeywords
                )
                ruleDao.upsert(
                    existingSameName.copy(
                        priority = coercedPriority,
                        colorHex = if (isPersonalBucket) priorityObj.badgeColorHex else existingSameName.colorHex,
                        targetPackagesJson = encodeRuleItems(mergedPackages),
                        vipSendersJson = encodeRuleItems(mergedSenders),
                        keywordsJson = encodeRuleItems(mergedKeywords),
                        isEnabled = true
                    )
                )
                RuleApplySnapshot(
                    createdRuleId = null,
                    previousRuleStates = previousStates,
                    appliedRuleName = existingSameName.name,
                    wasMerged = true
                )
            } else {
                val rule = HighlightRuleEntity(
                    name = resolvedName,
                    colorHex = if (isPersonalBucket) priorityObj.badgeColorHex else resolvedColor,
                    priority = coercedPriority,
                    targetPackagesJson = encodeRuleItems(incomingPackages),
                    vipSendersJson = encodeRuleItems(incomingSenders),
                    keywordsJson = encodeRuleItems(incomingKeywords),
                    isEnabled = true
                )
                val insertedRuleId = ruleDao.upsert(rule)
                RuleApplySnapshot(
                    createdRuleId = insertedRuleId,
                    previousRuleStates = previousStates,
                    appliedRuleName = resolvedName,
                    wasMerged = false
                )
            }

            val summary = reEvaluateAllNotifications()
            chatDao.markRuleApplied(messageId, true)
            snapshot to summary
        }
    }

    suspend fun undoProposedRule(
        messageId: Long,
        proposal: ProposedRuleAction,
        snapshot: RuleApplySnapshot?
    ): ReEvaluateSummary? {
        val chatDao = database.chatMessageDao()
        return if (proposal.actionType.equals(ProposedRuleAction.ACTION_EXCLUDE_APP, ignoreCase = true)) {
            val currentExcluded = settingsStore.getExcludedPackages()
            val updated = currentExcluded - proposal.targetPackages.toSet()
            settingsStore.setExcludedPackages(updated)
            chatDao.markRuleApplied(messageId, false)
            null
        } else {
            val ruleDao = database.highlightRuleDao()
            if (snapshot != null) {
                snapshot.createdRuleId?.takeIf { it > 0L }?.let { createdId ->
                    ruleDao.deleteById(createdId)
                }
                snapshot.previousRuleStates.forEach { prev ->
                    ruleDao.upsert(prev)
                }
            } else {
                val matching = ruleDao.observeAll().first()
                    .lastOrNull { it.name.equals(proposal.name, ignoreCase = true) }
                if (matching != null) {
                    ruleDao.deleteById(matching.id)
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
