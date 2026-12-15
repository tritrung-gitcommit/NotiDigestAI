package com.notidigest.ai

import android.app.Application
import com.notidigest.ai.data.apps.InstalledAppsProvider
import com.notidigest.ai.data.db.AppDatabase
import com.notidigest.ai.data.demo.DemoNotificationSeeder
import com.notidigest.ai.data.prefs.SettingsStore
import com.notidigest.ai.data.repository.DigestRepository
import com.notidigest.ai.data.update.AppUpdateManager
import com.notidigest.ai.domain.HighlightEngine
import com.notidigest.ai.service.NotificationListenerRebinder
import com.notidigest.ai.worker.AppUpdateScheduler
import com.notidigest.ai.worker.DigestScheduler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class NotiDigestApp : Application() {

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    lateinit var database: AppDatabase
        private set
    lateinit var settingsStore: SettingsStore
        private set
    lateinit var highlightEngine: HighlightEngine
        private set
    lateinit var installedAppsProvider: InstalledAppsProvider
        private set
    lateinit var appUpdateManager: AppUpdateManager
        private set
    lateinit var repository: DigestRepository
        private set

    override fun onCreate() {
        super.onCreate()
        database = AppDatabase.getInstance(this)
        settingsStore = SettingsStore(this)
        highlightEngine = HighlightEngine()
        installedAppsProvider = InstalledAppsProvider(this)
        appUpdateManager = AppUpdateManager(this)
        val demoSeeder = DemoNotificationSeeder(database, highlightEngine)
        repository = DigestRepository(
            database = database,
            highlightEngine = highlightEngine,
            demoSeeder = demoSeeder,
            settingsStore = settingsStore
        )

        DigestScheduler.ensureNotificationChannel(this)
        AppUpdateScheduler.ensureUpdateNotificationChannel(this)

        appScope.launch {
            repository.ensureInitialized()
            NotificationListenerRebinder.ensureBoundIfPermitted(
                context = this@NotiDigestApp,
                allowComponentToggle = true
            )
            val schedule = settingsStore.getScheduleConfig()
            if (schedule.isEnabled) {
                DigestScheduler.syncSchedules(this@NotiDigestApp, schedule)
            }
            val autoUpdateEnabled = settingsStore.getAutoCheckUpdateEnabled()
            AppUpdateScheduler.syncPeriodicCheck(this@NotiDigestApp, autoUpdateEnabled)
        }
    }
}
