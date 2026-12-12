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
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.notidigest.ai.MainActivity
import com.notidigest.ai.R
import com.notidigest.ai.data.update.AppUpdateInfo
import java.util.concurrent.TimeUnit

object AppUpdateScheduler {

    const val UPDATE_CHANNEL_ID = "notidigest_app_updates"
    const val EXTRA_OPEN_APP_UPDATE = "open_app_update"
    private const val UNIQUE_WORK_NAME = "notidigest_github_update_check"
    private const val NOTIFICATION_ID_UPDATE = 4099

    fun ensureUpdateNotificationChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(NotificationManager::class.java) ?: return
            val channel = NotificationChannel(
                UPDATE_CHANNEL_ID,
                "Cập nhật ứng dụng",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "Thông báo khi NotiDigest AI có phiên bản mới trên GitHub Releases"
            }
            manager.createNotificationChannel(channel)
        }
    }

    fun syncPeriodicCheck(context: Context, enabled: Boolean) {
        val workManager = WorkManager.getInstance(context.applicationContext)
        if (!enabled) {
            workManager.cancelUniqueWork(UNIQUE_WORK_NAME)
            return
        }

        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()

        val request = PeriodicWorkRequestBuilder<AppUpdateCheckWorker>(24, TimeUnit.HOURS)
            .setConstraints(constraints)
            .build()

        workManager.enqueueUniquePeriodicWork(
            UNIQUE_WORK_NAME,
            ExistingPeriodicWorkPolicy.KEEP,
            request
        )
    }

    fun showUpdateAvailableNotification(context: Context, info: AppUpdateInfo) {
        ensureUpdateNotificationChannel(context)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return
        }

        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_OPEN_APP_UPDATE, true)
        }

        val pendingIntent = PendingIntent.getActivity(
            context,
            NOTIFICATION_ID_UPDATE,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val sizeSuffix = if (info.apkSizeBytes > 0L) " (${info.formattedSize()})" else ""
        val notification = NotificationCompat.Builder(context, UPDATE_CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("🚀 NotiDigest AI v${info.versionName} đã sẵn sàng")
            .setContentText("Chạm để tự động tải và cập nhật bản mới nhất từ GitHub$sizeSuffix.")
            .setStyle(
                NotificationCompat.BigTextStyle().bigText(
                    "Phiên bản mới v${info.versionName}$sizeSuffix đã phát hành trên GitHub. Chạm vào đây để tự động tải APK và cập nhật trực tiếp (giữ nguyên toàn bộ dữ liệu)."
                )
            )
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        runCatching {
            NotificationManagerCompat.from(context).notify(NOTIFICATION_ID_UPDATE, notification)
        }
    }
}
