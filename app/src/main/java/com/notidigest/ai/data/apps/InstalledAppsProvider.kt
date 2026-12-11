package com.notidigest.ai.data.apps

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.drawable.toBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Locale

data class InstalledAppInfo(
    val packageName: String,
    val appName: String,
    val isPopularChatOrWork: Boolean
)

class InstalledAppsProvider(private val context: Context) {

    private val viLocale: Locale = Locale.forLanguageTag("vi-VN")
    private val iconCache = LruCache<String, ImageBitmap>(150)

    @Volatile
    private var cachedApps: List<InstalledAppInfo>? = null

    suspend fun getApps(forceRefresh: Boolean = false): List<InstalledAppInfo> {
        if (!forceRefresh) {
            cachedApps?.let { return it }
        }

        return withContext(Dispatchers.IO) {
            val pm = context.packageManager
            val launcherIntent = Intent(Intent.ACTION_MAIN).apply {
                addCategory(Intent.CATEGORY_LAUNCHER)
            }

            val resolved = runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    pm.queryIntentActivities(
                        launcherIntent,
                        PackageManager.ResolveInfoFlags.of(0L)
                    )
                } else {
                    @Suppress("DEPRECATION")
                    pm.queryIntentActivities(launcherIntent, 0)
                }
            }.getOrDefault(emptyList())

            val appsByPackage = LinkedHashMap<String, InstalledAppInfo>()

            for (info in resolved) {
                val pkg = info.activityInfo?.packageName ?: continue
                if (pkg == context.packageName) continue
                if (appsByPackage.containsKey(pkg)) continue

                val label = runCatching {
                    info.loadLabel(pm).toString().trim()
                }.getOrDefault("").ifEmpty {
                    PRIORITY_PACKAGES[pkg] ?: pkg.substringAfterLast('.')
                }

                appsByPackage[pkg] = InstalledAppInfo(
                    packageName = pkg,
                    appName = label,
                    isPopularChatOrWork = pkg in PRIORITY_PACKAGES
                )
            }

            val sorted = appsByPackage.values.sortedWith(
                compareByDescending<InstalledAppInfo> { it.isPopularChatOrWork }
                    .thenBy { it.appName.lowercase(viLocale) }
            )

            cachedApps = sorted
            sorted
        }
    }

    suspend fun loadAppIcon(packageName: String): ImageBitmap? {
        iconCache.get(packageName)?.let { return it }

        return withContext(Dispatchers.IO) {
            runCatching {
                val drawable = context.packageManager.getApplicationIcon(packageName)
                val bitmap = drawable.toBitmap(width = 96, height = 96).asImageBitmap()
                iconCache.put(packageName, bitmap)
                bitmap
            }.getOrNull()
        }
    }

    companion object {
        // Chỉ dùng để ưu tiên xếp lên đầu danh sách nếu app thực sự đã cài trên điện thoại
        private val PRIORITY_PACKAGES: Map<String, String> = linkedMapOf(
            "com.zing.zalo" to "Zalo",
            "org.telegram.messenger" to "Telegram",
            "org.telegram.messenger.web" to "Telegram",
            "com.facebook.orca" to "Messenger",
            "com.facebook.mlite" to "Messenger Lite",
            "com.google.android.gm" to "Gmail",
            "com.microsoft.teams" to "Microsoft Teams",
            "com.slack" to "Slack",
            "com.VCB" to "Vietcombank",
            "vn.com.techcombank.bb.app" to "Techcombank",
            "com.mbmobile" to "MB Bank",
            "com.mservice.momotransfer" to "MoMo",
            "com.shopee.vn" to "Shopee"
        )
    }
}
