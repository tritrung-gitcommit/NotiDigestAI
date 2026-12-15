package com.notidigest.ai.service

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.service.notification.NotificationListenerService
import android.util.Log
import androidx.core.app.NotificationManagerCompat
import kotlinx.coroutines.delay
import java.util.concurrent.atomic.AtomicLong

/**
 * Bộ tự phục hồi kết nối NotificationListenerService sau khi cập nhật APK hoặc khởi động lại máy,
 * đặc biệt khắc phục lỗi treo trạng thái unbind trên Xiaomi / Redmi / POCO (HyperOS / MIUI).
 */
object NotificationListenerRebinder {

    private const val TAG = "NotiListenerRebinder"
    internal const val AUTO_TOGGLE_COOLDOWN_MS = 15_000L
    private const val SOFT_REBIND_WAIT_MS = 2_500L

    private val lastAutoToggleAtMs = AtomicLong(0L)

    fun listenerComponent(context: Context): ComponentName {
        return ComponentName(context.applicationContext, AppNotificationListener::class.java)
    }

    fun hasNotificationAccess(context: Context): Boolean {
        return runCatching {
            NotificationManagerCompat
                .getEnabledListenerPackages(context.applicationContext)
                .contains(context.applicationContext.packageName)
        }.getOrDefault(false)
    }

    fun isXiaomiDevice(): Boolean {
        return isXiaomiFamily(Build.MANUFACTURER.orEmpty(), Build.BRAND.orEmpty())
    }

    internal fun isXiaomiFamily(manufacturer: String, brand: String): Boolean {
        val combined = "${manufacturer.lowercase()} ${brand.lowercase()}"
        return "xiaomi" in combined || "redmi" in combined || "poco" in combined
    }

    internal fun shouldAllowAutoToggle(
        lastToggleMs: Long,
        nowMs: Long,
        cooldownMs: Long = AUTO_TOGGLE_COOLDOWN_MS
    ): Boolean {
        if (lastToggleMs <= 0L) return true
        return (nowMs - lastToggleMs) >= cooldownMs
    }

    /**
     * Tầng 1: Gọi API chuẩn của Android để yêu cầu NotificationManagerService rebind lại listener.
     */
    fun requestSoftRebind(context: Context): Boolean {
        val appContext = context.applicationContext
        if (!hasNotificationAccess(appContext)) return false
        return runCatching {
            NotificationListenerService.requestRebind(listenerComponent(appContext))
            true
        }.onFailure { err ->
            Log.w(TAG, "requestSoftRebind thất bại: ${err.message}")
        }.getOrDefault(false)
    }

    /**
     * Tầng 2 (đặc trị Xiaomi HyperOS / MIUI):
     * Tạm tắt rồi bật lại thành phần AppNotificationListener bằng PackageManager (DONT_KILL_APP)
     * kèm requestRebind để ép NotificationManagerService quét và kết nối lại ngay lập tức.
     */
    fun forceComponentToggleRebind(
        context: Context,
        forceNow: Boolean = false
    ): Boolean {
        val appContext = context.applicationContext
        if (!hasNotificationAccess(appContext)) return false

        val now = System.currentTimeMillis()
        if (!forceNow) {
            val prev = lastAutoToggleAtMs.get()
            if (!shouldAllowAutoToggle(prev, now)) {
                return requestSoftRebind(appContext)
            }
            if (!lastAutoToggleAtMs.compareAndSet(prev, now)) {
                return requestSoftRebind(appContext)
            }
        } else {
            lastAutoToggleAtMs.set(now)
        }

        val component = listenerComponent(appContext)
        val pm = appContext.packageManager
        return runCatching {
            pm.setComponentEnabledSetting(
                component,
                PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                PackageManager.DONT_KILL_APP
            )
            pm.setComponentEnabledSetting(
                component,
                PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
                PackageManager.DONT_KILL_APP
            )
            NotificationListenerService.requestRebind(component)
            true
        }.onFailure { err ->
            // Đảm bảo thành phần luôn ở trạng thái ENABLED ngay cả khi có lỗi hiếm gặp
            runCatching {
                pm.setComponentEnabledSetting(
                    component,
                    PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
                    PackageManager.DONT_KILL_APP
                )
            }
            Log.e(TAG, "forceComponentToggleRebind thất bại: ${err.message}", err)
        }.getOrDefault(false)
    }

    /**
     * Kiểm tra nếu đã có quyền đọc thông báo nhưng dịch vụ đang ngắt kết nối:
     * 1. Gọi requestRebind chuẩn.
     * 2. Nếu vẫn chưa kết nối sau 2.5 giây và cho phép toggle, tự kích hoạt Tầng 2.
     */
    suspend fun ensureBoundIfPermitted(
        context: Context,
        allowComponentToggle: Boolean = true
    ): Boolean {
        val appContext = context.applicationContext
        if (!hasNotificationAccess(appContext)) return false
        if (AppNotificationListener.isServiceConnected.value) return true

        requestSoftRebind(appContext)
        delay(SOFT_REBIND_WAIT_MS)
        if (AppNotificationListener.isServiceConnected.value) return true

        if (allowComponentToggle) {
            forceComponentToggleRebind(appContext, forceNow = false)
            delay(1_500L)
        }
        return AppNotificationListener.isServiceConnected.value
    }

    /**
     * Mở trang Tự khởi chạy (Autostart) trên Xiaomi / Redmi / POCO (HyperOS / MIUI),
     * tự động fallback về trang Thông tin ứng dụng nếu thiết bị không có activity này.
     */
    fun createXiaomiAutostartIntent(context: Context): Intent {
        val pm = context.packageManager
        val candidates = listOf(
            Intent().setComponent(
                ComponentName(
                    "com.miui.securitycenter",
                    "com.miui.permcenter.autostart.AutoStartManagementActivity"
                )
            ),
            Intent("miui.intent.action.OP_AUTO_START").addCategory(Intent.CATEGORY_DEFAULT)
        )

        for (candidate in candidates) {
            candidate.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            val resolved = runCatching { pm.resolveActivity(candidate, 0) }.getOrNull()
            if (resolved != null) {
                return candidate
            }
        }

        return Intent(
            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            Uri.fromParts("package", context.packageName, null)
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
}
