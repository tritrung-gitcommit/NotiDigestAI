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

class AppNotificationListener : NotificationListenerService() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val highlightEngine = HighlightEngine()

    private val database: AppDatabase by lazy { AppDatabase.getInstance(applicationContext) }
    private val settingsStore: SettingsStore by lazy { SettingsStore(applicationContext) }

    override fun onListenerConnected() {
        super.onListenerConnected()
        _isServiceConnected.value = true
    }

    override fun onListenerDisconnected() {
        super.onListenerDisconnected()
        _isServiceConnected.value = false
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        if (sbn == null) return

        serviceScope.launch {
            runCatching {
                val excludedPackages = settingsStore.getExcludedPackages()
                if (sbn.packageName in excludedPackages) return@launch

                val parsed = NotificationParser.parse(applicationContext, sbn) ?: return@launch

                database.ensureDefaultRulesSeeded()

                val notificationDao = database.notificationDao()
                val duplicateSince = parsed.timestamp - DEDUP_WINDOW_MS
                val recentDuplicates = notificationDao.countRecentDuplicate(
                    contentHash = parsed.contentHash,
                    sinceTimestamp = duplicateSince
                )
                if (recentDuplicates > 0) return@launch

                val rules = database.highlightRuleDao().getEnabledRules()
                val match = highlightEngine.evaluate(
                    packageName = parsed.packageName,
                    senderOrTitle = parsed.senderOrTitle,
                    content = parsed.content,
                    rules = rules
                )

                val entity = NotificationEntity(
                    packageName = parsed.packageName,
                    appName = parsed.appName,
                    senderOrTitle = parsed.senderOrTitle,
                    content = parsed.content,
                    timestamp = parsed.timestamp,
                    dateKey = parsed.dateKey,
                    importanceLevel = match.importanceLevel,
                    matchedRuleName = match.matchedRuleName,
                    matchedRuleColorHex = match.matchedRuleColorHex,
                    contentHash = parsed.contentHash,
                    isDemoData = false
                )

                notificationDao.insert(entity)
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
        const val DEDUP_WINDOW_MS = 30_000L

        private val _isServiceConnected = MutableStateFlow(false)
        val isServiceConnected: StateFlow<Boolean> = _isServiceConnected.asStateFlow()
    }
}
