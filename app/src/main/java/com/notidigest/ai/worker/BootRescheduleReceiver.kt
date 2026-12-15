package com.notidigest.ai.worker

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.notidigest.ai.data.prefs.SettingsStore
import com.notidigest.ai.service.NotificationListenerRebinder
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class BootRescheduleReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        if (action != Intent.ACTION_BOOT_COMPLETED &&
            action != Intent.ACTION_MY_PACKAGE_REPLACED &&
            action != Intent.ACTION_TIME_CHANGED &&
            action != Intent.ACTION_TIMEZONE_CHANGED
        ) {
            return
        }

        val pendingResult = goAsync()
        val appContext = context.applicationContext
        CoroutineScope(Dispatchers.IO).launch {
            try {
                if (action == Intent.ACTION_MY_PACKAGE_REPLACED || action == Intent.ACTION_BOOT_COMPLETED) {
                    NotificationListenerRebinder.ensureBoundIfPermitted(
                        context = appContext,
                        allowComponentToggle = true
                    )
                }
                val settingsStore = SettingsStore(appContext)
                val config = settingsStore.getScheduleConfig()
                if (config.isEnabled) {
                    DigestScheduler.syncSchedules(appContext, config)
                }
                val autoUpdateEnabled = settingsStore.getAutoCheckUpdateEnabled()
                AppUpdateScheduler.syncPeriodicCheck(appContext, autoUpdateEnabled)
            } finally {
                pendingResult.finish()
            }
        }
    }
}
