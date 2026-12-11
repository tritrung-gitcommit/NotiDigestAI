package com.notidigest.ai.worker

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.notidigest.ai.data.prefs.SettingsStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class BootRescheduleReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        if (action != Intent.ACTION_BOOT_COMPLETED &&
            action != Intent.ACTION_TIME_CHANGED &&
            action != Intent.ACTION_TIMEZONE_CHANGED
        ) {
            return
        }

        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val settingsStore = SettingsStore(context.applicationContext)
                val config = settingsStore.getScheduleConfig()
                if (config.isEnabled) {
                    DigestScheduler.syncSchedules(context.applicationContext, config)
                }
            } finally {
                pendingResult.finish()
            }
        }
    }
}
