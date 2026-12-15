package com.notidigest.ai.service

import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.util.Log
import com.notidigest.ai.data.db.AppDatabase
import com.notidigest.ai.data.db.NotificationEntity
import com.notidigest.ai.data.prefs.SettingsStore
import com.notidigest.ai.domain.HighlightEngine
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

class AppNotificationListener : NotificationListenerService() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val processingMutex = Mutex()
    private val highlightEngine = HighlightEngine()

    private val database: AppDatabase by lazy { AppDatabase.getInstance(applicationContext) }
    private val settingsStore: SettingsStore by lazy { SettingsStore(applicationContext) }

    override fun onListenerConnected() {
        super.onListenerConnected()
        _isServiceConnected.value = true
        // Đồng bộ nhanh các thông báo đang hiện trên thanh trạng thái sau khi vừa kết nối lại (chống trùng tự động)
        serviceScope.launch {
            val active = runCatching { activeNotifications }.getOrNull().orEmpty()
            for (sbn in active) {
                processStatusBarNotification(sbn)
            }
        }
    }

    override fun onListenerDisconnected() {
        super.onListenerDisconnected()
        _isServiceConnected.value = false
        // Tự yêu cầu Android / HyperOS kết nối lại ngay nếu dịch vụ vừa bị ngắt bất ngờ
        NotificationListenerRebinder.requestSoftRebind(applicationContext)
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        if (sbn == null) return
        if (!_isServiceConnected.value) {
            _isServiceConnected.value = true
        }

        serviceScope.launch {
            processStatusBarNotification(sbn)
        }
    }

    private suspend fun processStatusBarNotification(sbn: StatusBarNotification) {
        processingMutex.withLock {
            runCatching {
                val excludedPackages = settingsStore.getExcludedPackages()
                if (sbn.packageName in excludedPackages) return@withLock

                val parsedItems = NotificationParser.parseAll(applicationContext, sbn)
                if (parsedItems.isEmpty()) return@withLock

                database.ensureDefaultRulesSeeded()

                val notificationDao = database.notificationDao()
                val rules = database.highlightRuleDao().getEnabledRules()

                for (parsed in parsedItems) {
                    var contentToSave = parsed.content
                    var hashToSave = parsed.contentHash

                    if (parsed.isFromHistoryStack) {
                        // Tin cũ trong mảng MessagingStyle tích lũy (Zalo/Messenger) → chống lặp trong 30 phút
                        val recentCount = notificationDao.countRecentDuplicate(
                            contentHash = hashToSave,
                            sinceTimestamp = parsed.timestamp - HISTORY_STACK_DEDUP_WINDOW_MS
                        )
                        if (recentCount > 0) continue
                    } else {
                        // Chống trùng tuyệt đối trong 2 phút (ngăn Zalo/HyperOS phát lại thông báo cùng khung giờ)
                        val recentCount = notificationDao.countRecentDuplicate(
                            contentHash = hashToSave,
                            sinceTimestamp = parsed.timestamp - DEDUP_WINDOW_MS
                        )
                        if (recentCount > 0) continue

                        // Kiểm tra trường hợp app nối thêm dòng mới hoặc phát lại tin trùng tiền tố tiêu đề
                        val latestSameConv = notificationDao.getLatestForConversation(
                            packageName = parsed.packageName,
                            senderOrTitle = parsed.senderOrTitle,
                            sinceTimestamp = parsed.timestamp - INCREMENTAL_MERGE_WINDOW_MS
                        )
                        if (latestSameConv != null) {
                            val normalizedPrev = NotificationParser.stripRedundantTitlePrefix(
                                content = latestSameConv.content,
                                senderOrTitle = latestSameConv.senderOrTitle
                            )
                            val incremental = NotificationParser.extractIncrementalNewLines(
                                previousContent = normalizedPrev,
                                incomingContent = contentToSave
                            )
                            if (incremental.isBlank()) continue
                            if (incremental != contentToSave) {
                                contentToSave = incremental
                                hashToSave = NotificationParser.computeContentHash(
                                    packageName = parsed.packageName,
                                    senderOrTitle = parsed.senderOrTitle,
                                    content = contentToSave
                                )
                                val incrementalDup = notificationDao.countRecentDuplicate(
                                    contentHash = hashToSave,
                                    sinceTimestamp = parsed.timestamp - DEDUP_WINDOW_MS
                                )
                                if (incrementalDup > 0) continue
                            }
                        }
                    }

                    val match = highlightEngine.evaluate(
                        packageName = parsed.packageName,
                        senderOrTitle = parsed.senderOrTitle,
                        content = contentToSave,
                        rules = rules
                    )

                    val entity = NotificationEntity(
                        packageName = parsed.packageName,
                        appName = parsed.appName,
                        senderOrTitle = parsed.senderOrTitle,
                        content = contentToSave,
                        timestamp = parsed.timestamp,
                        dateKey = parsed.dateKey,
                        importanceLevel = match.importanceLevel,
                        matchedRuleName = match.matchedRuleName,
                        matchedRuleColorHex = match.matchedRuleColorHex,
                        contentHash = hashToSave,
                        isDemoData = false
                    )

                    notificationDao.insert(entity)
                }
            }.onFailure { error ->
                Log.e(TAG, "Không thể xử lý thông báo từ ${sbn.packageName}", error)
            }
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        _isServiceConnected.value = false
        serviceScope.cancel()
    }

    companion object {
        private const val TAG = "AppNotificationListener"
        const val DEDUP_WINDOW_MS = 2 * 60 * 1000L
        const val INCREMENTAL_MERGE_WINDOW_MS = 5 * 60 * 1000L
        const val HISTORY_STACK_DEDUP_WINDOW_MS = 30 * 60 * 1000L

        private val _isServiceConnected = MutableStateFlow(false)
        val isServiceConnected: StateFlow<Boolean> = _isServiceConnected.asStateFlow()
    }
}
