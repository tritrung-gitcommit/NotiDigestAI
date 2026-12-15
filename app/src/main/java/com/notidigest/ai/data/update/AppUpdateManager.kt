package com.notidigest.ai.data.update

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.core.content.FileProvider
import com.notidigest.ai.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.util.concurrent.TimeUnit

class AppUpdateManager(
    private val context: Context,
    private val repoOwner: String = BuildConfig.GITHUB_REPO_OWNER,
    private val repoName: String = BuildConfig.GITHUB_REPO_NAME
) {

    private val client = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()

    private val updatesDir: File
        get() = File(context.cacheDir, UPDATES_CACHE_FOLDER).apply { mkdirs() }

    /**
     * Kiểm tra bản Release mới nhất trên GitHub.
     * - Trả về `Result.success(AppUpdateInfo)` nếu có bản mới hơn [currentVersionName].
     * - Trả về `Result.success(null)` nếu app đang ở bản mới nhất.
     * - Trả về `Result.failure(...)` nếu lỗi mạng hoặc GitHub API trả về lỗi.
     */
    suspend fun checkForUpdate(
        currentVersionName: String = BuildConfig.VERSION_NAME
    ): Result<AppUpdateInfo?> = withContext(Dispatchers.IO) {
        runCatching {
            val url = "https://api.github.com/repos/$repoOwner/$repoName/releases/latest"
            val request = Request.Builder()
                .url(url)
                .header("Accept", "application/vnd.github+json")
                .header("User-Agent", "NotiDigestAI-Android/$currentVersionName")
                .get()
                .build()

            client.newCall(request).execute().use { response ->
                when {
                    response.code == 404 -> return@runCatching null
                    response.code == 403 -> throw IllegalStateException(
                        "GitHub tạm giới hạn tốc độ kiểm tra (HTTP 403). Hãy thử lại sau vài phút."
                    )
                    !response.isSuccessful -> throw IllegalStateException(
                        "Không thể kiểm tra cập nhật từ GitHub (HTTP ${response.code})."
                    )
                }

                val rawJson = response.body?.string().orEmpty()
                val latest = GitHubReleaseParser.parseLatestRelease(rawJson) ?: return@runCatching null
                if (VersionComparator.isNewer(latest.versionName, currentVersionName)) {
                    latest
                } else {
                    null
                }
            }
        }
    }

    /**
     * Tải file APK từ GitHub Release về thư mục cache nội bộ với tiến trình 0..100%.
     * Tái sử dụng file đã tải sẵn nếu khớp dung lượng và hợp lệ header ZIP.
     */
    suspend fun downloadApk(
        info: AppUpdateInfo,
        onProgress: (percent: Int, downloadedBytes: Long, totalBytes: Long) -> Unit
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val dir = updatesDir
            val safeTag = info.tagName.replace(Regex("[^a-zA-Z0-9._-]"), "_")
            val targetFile = File(dir, "NotiDigestAI-$safeTag.apk")
            val partFile = File(dir, "NotiDigestAI-$safeTag.apk.part")

            // Tái sử dụng cache nếu đã tải hoàn chỉnh trước đó
            if (targetFile.exists() && isValidApkArchive(targetFile, info.apkSizeBytes)) {
                val size = targetFile.length()
                onProgress(100, size, size)
                return@runCatching targetFile
            }

            // Dọn các file cập nhật cũ hơn để không tốn bộ nhớ máy
            dir.listFiles()?.forEach { file ->
                if (file.name != targetFile.name) {
                    runCatching { file.delete() }
                }
            }

            val request = Request.Builder()
                .url(info.apkDownloadUrl)
                .header("User-Agent", "NotiDigestAI-Android/${BuildConfig.VERSION_NAME}")
                .get()
                .build()

            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    throw IllegalStateException("Tải file APK thất bại (HTTP ${response.code}).")
                }
                val body = response.body ?: throw IllegalStateException("Phản hồi tải APK rỗng.")
                val totalBytes = body.contentLength().takeIf { it > 0L } ?: info.apkSizeBytes

                var downloaded = 0L
                var lastReportedPercent = -1

                onProgress(0, 0L, totalBytes)

                body.byteStream().use { input ->
                    FileOutputStream(partFile).use { output ->
                        val buffer = ByteArray(16 * 1024)
                        while (true) {
                            currentCoroutineContext().ensureActive()
                            val read = input.read(buffer)
                            if (read == -1) break
                            output.write(buffer, 0, read)
                            downloaded += read

                            val percent = if (totalBytes > 0L) {
                                ((downloaded * 100L) / totalBytes).toInt().coerceIn(0, 100)
                            } else {
                                0
                            }
                            if (percent != lastReportedPercent) {
                                lastReportedPercent = percent
                                onProgress(percent, downloaded, totalBytes)
                            }
                        }
                        output.flush()
                    }
                }

                if (!isValidApkArchive(partFile, expectedSize = 0L)) {
                    runCatching { partFile.delete() }
                    throw IllegalStateException("File tải về không phải định dạng APK hợp lệ.")
                }

                if (targetFile.exists()) {
                    targetFile.delete()
                }
                if (!partFile.renameTo(targetFile)) {
                    partFile.copyTo(targetFile, overwrite = true)
                    partFile.delete()
                }

                onProgress(100, targetFile.length(), targetFile.length())
                targetFile
            }
        }
    }

    fun canInstallPackages(): Boolean {
        return context.packageManager.canRequestPackageInstalls()
    }

    fun createInstallPermissionIntent(): Intent {
        return Intent(
            Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
            Uri.parse("package:${context.packageName}")
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }

    fun createInstallApkIntent(apkFile: File): Intent {
        val contentUri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            apkFile
        )
        return Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(contentUri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }

    private fun isValidApkArchive(file: File, expectedSize: Long): Boolean {
        if (!file.exists() || file.length() < 1024L) return false
        if (expectedSize > 0L && file.length() != expectedSize) return false
        val header = ByteArray(2)
        val read = runCatching {
            FileInputStream(file).use { it.read(header) }
        }.getOrDefault(0)
        // APK là file ZIP — 2 byte đầu luôn là 'P' (0x50) và 'K' (0x4B)
        return read == 2 && header[0] == 0x50.toByte() && header[1] == 0x4B.toByte()
    }

    companion object {
        private const val UPDATES_CACHE_FOLDER = "apk_updates"
        const val AUTO_CHECK_COOLDOWN_MS = 15L * 60L * 1000L // 15 phút (tối đa 4 req/giờ, an toàn dưới giới hạn GitHub)
    }
}
