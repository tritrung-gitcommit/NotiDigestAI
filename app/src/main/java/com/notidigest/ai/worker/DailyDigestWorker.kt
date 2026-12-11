package com.notidigest.ai.worker

import android.content.Context
import android.util.Log
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.notidigest.ai.NotiDigestApp
import com.notidigest.ai.data.ai.PromptBuilder
import com.notidigest.ai.domain.DateRangeSelection
import kotlinx.coroutines.flow.first

class DailyDigestWorker(
    appContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        val app = applicationContext as? NotiDigestApp ?: return Result.failure()
        val isManualTest = inputData.getBoolean(DigestScheduler.KEY_IS_MANUAL_TEST, false)
        val scheduleConfig = app.settingsStore.getScheduleConfig()

        return try {
            val aiConfig = app.settingsStore.getAiConfig()
            if (!aiConfig.isReady()) {
                Log.w(TAG, "Bỏ qua lịch tóm tắt tự động: chưa cấu hình API Key / Model AI.")
                return Result.success()
            }

            val todayRange = DateRangeSelection.today()
            val todayNotifications = app.database.notificationDao().getByDateRangeOnce(
                startDateKey = todayRange.startDateKey,
                endDateKey = todayRange.endDateKey
            )
            if (todayNotifications.isEmpty()) {
                Log.i(TAG, "Hôm nay chưa có thông báo nào để tóm tắt.")
                return Result.success()
            }

            if (!isManualTest && scheduleConfig.onlyIfNewNotifications) {
                val latestSummary = app.database.dailySummaryDao()
                    .observeLatestByDate(todayRange.storageKey)
                    .first()
                if (latestSummary != null && todayNotifications.size <= latestSummary.notificationCount) {
                    Log.i(TAG, "Không có thông báo mới kể từ bản tóm tắt gần nhất — bỏ qua để tiết kiệm API.")
                    return Result.success()
                }
            }

            val digestResult = app.repository.generateDailyDigest(todayRange)
            digestResult.fold(
                onSuccess = { summary ->
                    val highlightCount = todayNotifications.count { it.importanceLevel > 0 }
                    val otherCount = (todayNotifications.size - highlightCount).coerceAtLeast(0)
                    val parsed = PromptBuilder.parseStructuredDigest(summary.summaryJson)
                    DigestScheduler.showDigestReadyNotification(
                        context = applicationContext,
                        highlightCount = highlightCount,
                        otherCount = otherCount,
                        overviewPreview = parsed.overview.takeIf { it.isNotBlank() }
                    )
                    Result.success()
                },
                onFailure = { err ->
                    Log.e(TAG, "Lỗi khi chạy tóm tắt nền: ${err.message}", err)
                    if (!isManualTest && runAttemptCount < 2) {
                        Result.retry()
                    } else {
                        Result.failure()
                    }
                }
            )
        } finally {
            if (!isManualTest) {
                // Tự động đặt lịch lại cho mốc giờ kế tiếp (ngày hôm sau) để tránh trôi giờ
                val latestSchedule = runCatching { app.settingsStore.getScheduleConfig() }
                    .getOrDefault(scheduleConfig)
                if (latestSchedule.isEnabled) {
                    DigestScheduler.syncSchedules(applicationContext, latestSchedule)
                }
            }
        }
    }

    companion object {
        private const val TAG = "DailyDigestWorker"
    }
}
