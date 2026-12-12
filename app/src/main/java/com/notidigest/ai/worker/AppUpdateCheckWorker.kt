package com.notidigest.ai.worker

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.notidigest.ai.BuildConfig
import com.notidigest.ai.data.prefs.SettingsStore
import com.notidigest.ai.data.update.AppUpdateManager

class AppUpdateCheckWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val settingsStore = SettingsStore(applicationContext)
        if (!settingsStore.getAutoCheckUpdateEnabled()) {
            return Result.success()
        }

        val updateManager = AppUpdateManager(applicationContext)
        val result = updateManager.checkForUpdate(BuildConfig.VERSION_NAME)
        val update = result.getOrNull() ?: return Result.success()

        settingsStore.setLastUpdateCheckMs(System.currentTimeMillis())

        val lastNotified = settingsStore.getLastNotifiedUpdateTag()
        val dismissed = settingsStore.getDismissedUpdateTag()
        if (update.tagName != lastNotified && update.tagName != dismissed) {
            settingsStore.setLastNotifiedUpdateTag(update.tagName)
            AppUpdateScheduler.showUpdateAvailableNotification(applicationContext, update)
        }

        return Result.success()
    }
}
