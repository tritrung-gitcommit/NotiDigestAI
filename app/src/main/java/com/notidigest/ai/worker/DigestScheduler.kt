package com.notidigest.ai.worker

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.Data
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import com.notidigest.ai.MainActivity
import com.notidigest.ai.R
import java.time.Duration
import java.time.ZonedDateTime
import java.util.concurrent.TimeUnit

object DigestScheduler {

    const val WORK_SLOT_1 = "notidigest_daily_slot_1"
    const val WORK_SLOT_2 = "notidigest_daily_slot_2"
    const val TAG_DAILY_DIGEST_SLOT = "notidigest_daily_slot_tag"
    const val WORK_MANUAL_TEST = "notidigest_daily_manual_test"

    const val KEY_IS_MANUAL_TEST = "is_manual_test"
    const val EXTRA_OPEN_DIGEST = "extra_open_digest"

    const val CHANNEL_ID = "notidigest_daily_brief"
    private const val NOTIFICATION_ID = 4001

    fun computeInitialDelayMillis(
        hour: Int,
        minute: Int,
        now: ZonedDateTime = ZonedDateTime.now()
    ): Long {
        val safeHour = hour.coerceIn(0, 23)
        val safeMinute = minute.coerceIn(0, 59)
        var target = now.withHour(safeHour).withMinute(safeMinute).withSecond(0).withNano(0)
        if (!target.isAfter(now)) {
            target = target.plusDays(1)
        }
        return Duration.between(now, target).toMillis().coerceAtLeast(1_000L)
    }

    fun syncSchedules(context: Context, config: ScheduleConfig) {
        val workManager = WorkManager.getInstance(context.applicationContext)

        // Hủy sạch các lịch cũ (cả slot động lẫn 2 tên cũ v1.3–v1.6) trước khi đồng bộ danh sách mới
        workManager.cancelAllWorkByTag(TAG_DAILY_DIGEST_SLOT)
        workManager.cancelUniqueWork(WORK_SLOT_1)
        workManager.cancelUniqueWork(WORK_SLOT_2)

        if (!config.isEnabled) return

        config.activeSlots().forEach { slot ->
            enqueueSlot(
                workManager = workManager,
                uniqueWorkName = "notidigest_daily_slot_${slot.id}",
                hour = slot.hour,
                minute = slot.minute
            )
        }
    }

    fun runNowForTest(context: Context) {
        val workManager = WorkManager.getInstance(context.applicationContext)
        val inputData = Data.Builder()
            .putBoolean(KEY_IS_MANUAL_TEST, true)
            .build()

        val request = OneTimeWorkRequestBuilder<DailyDigestWorker>()
            .setInputData(inputData)
            .setConstraints(
                Constraints.Builder()
                    .setRequiredNetworkType(NetworkType.CONNECTED)
                    .build()
            )
            .build()

        workManager.enqueueUniqueWork(
            WORK_MANUAL_TEST,
            ExistingWorkPolicy.REPLACE,
            request
        )
    }

    fun ensureNotificationChannel(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        val existing = manager.getNotificationChannel(CHANNEL_ID)
        if (existing != null) return

        val channel = NotificationChannel(
            CHANNEL_ID,
            "Bản tin tóm tắt AI định kỳ",
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = "Thông báo gọn khi bản tin tóm tắt thông báo trong ngày đã sẵn sàng."
        }
        manager.createNotificationChannel(channel)
    }

    fun showDigestReadyNotification(
        context: Context,
        highlightCount: Int,
        otherCount: Int,
        overviewPreview: String? = null
    ) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return
        }

        ensureNotificationChannel(context)

        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(EXTRA_OPEN_DIGEST, true)
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            NOTIFICATION_ID,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val summaryLine = buildString {
            append("$highlightCount mục quan trọng")
            if (otherCount > 0) {
                append(", $otherCount thông báo khác")
            }
            append(".")
        }
        val expandedText = if (!overviewPreview.isNullOrBlank()) {
            "$summaryLine\n$overviewPreview"
        } else {
            summaryLine
        }

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_notidigest)
            .setContentTitle("✨ Bản tin hôm nay đã sẵn sàng")
            .setContentText(summaryLine)
            .setStyle(NotificationCompat.BigTextStyle().bigText(expandedText))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        runCatching {
            NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, notification)
        }
    }

    private fun enqueueSlot(
        workManager: WorkManager,
        uniqueWorkName: String,
        hour: Int,
        minute: Int
    ) {
        val delayMs = computeInitialDelayMillis(hour, minute)
        val inputData = Data.Builder()
            .putBoolean(KEY_IS_MANUAL_TEST, false)
            .build()

        val request = OneTimeWorkRequestBuilder<DailyDigestWorker>()
            .addTag(TAG_DAILY_DIGEST_SLOT)
            .setInitialDelay(delayMs, TimeUnit.MILLISECONDS)
            .setInputData(inputData)
            .setConstraints(
                Constraints.Builder()
                    .setRequiredNetworkType(NetworkType.CONNECTED)
                    .build()
            )
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 15, TimeUnit.MINUTES)
            .build()

        workManager.enqueueUniqueWork(
            uniqueWorkName,
            ExistingWorkPolicy.REPLACE,
            request
        )
    }
}
