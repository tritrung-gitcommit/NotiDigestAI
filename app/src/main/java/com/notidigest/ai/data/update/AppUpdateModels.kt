package com.notidigest.ai.data.update

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.util.Locale

data class AppUpdateInfo(
    val versionName: String,
    val tagName: String,
    val releaseTitle: String,
    val releaseNotes: String,
    val apkName: String,
    val apkDownloadUrl: String,
    val apkSizeBytes: Long,
    val htmlUrl: String,
    val publishedAt: String
) {
    fun formattedSize(): String = formatFileSize(apkSizeBytes)
}

sealed interface UpdateDownloadState {
    data object Idle : UpdateDownloadState
    data class Downloading(
        val percent: Int,
        val downloadedBytes: Long,
        val totalBytes: Long
    ) : UpdateDownloadState
    data class ReadyToInstall(val apkFilePath: String) : UpdateDownloadState
    data class NeedsInstallPermission(val apkFilePath: String) : UpdateDownloadState
    data class Error(val message: String) : UpdateDownloadState
}

@Serializable
private data class GitHubReleaseDto(
    @SerialName("tag_name") val tagName: String = "",
    val name: String? = null,
    val body: String? = null,
    val draft: Boolean = false,
    val prerelease: Boolean = false,
    @SerialName("html_url") val htmlUrl: String = "",
    @SerialName("published_at") val publishedAt: String? = null,
    val assets: List<GitHubAssetDto> = emptyList()
)

@Serializable
private data class GitHubAssetDto(
    val name: String = "",
    @SerialName("browser_download_url") val browserDownloadUrl: String = "",
    val size: Long = 0L
)

object VersionComparator {

    fun normalize(raw: String): String {
        return raw.trim().removePrefix("v").removePrefix("V").trim()
    }

    /**
     * Trả về > 0 nếu [v1] mới hơn [v2], 0 nếu bằng nhau, < 0 nếu cũ hơn.
     * Hỗ trợ Semantic Versioning (VD: "v1.10.0" > "1.6.0", "1.6.0" > "1.6.0-beta").
     */
    fun compare(v1: String, v2: String): Int {
        val n1 = normalize(v1)
        val n2 = normalize(v2)
        if (n1 == n2) return 0
        if (n1.isEmpty()) return -1
        if (n2.isEmpty()) return 1

        val (core1, pre1) = splitCoreAndPreRelease(n1)
        val (core2, pre2) = splitCoreAndPreRelease(n2)

        val parts1 = core1.split('.').map { it.takeWhile(Char::isDigit).toIntOrNull() ?: 0 }
        val parts2 = core2.split('.').map { it.takeWhile(Char::isDigit).toIntOrNull() ?: 0 }
        val maxLen = maxOf(parts1.size, parts2.size)

        for (i in 0 until maxLen) {
            val a = parts1.getOrElse(i) { 0 }
            val b = parts2.getOrElse(i) { 0 }
            if (a != b) return a.compareTo(b)
        }

        // Bản chính thức (không có hậu tố) luôn mới hơn bản pre-release cùng số
        return when {
            pre1 == null && pre2 == null -> 0
            pre1 == null -> 1
            pre2 == null -> -1
            else -> pre1.compareTo(pre2, ignoreCase = true)
        }
    }

    fun isNewer(remoteVersion: String, currentVersion: String): Boolean {
        return compare(remoteVersion, currentVersion) > 0
    }

    private fun splitCoreAndPreRelease(normalized: String): Pair<String, String?> {
        val dashIdx = normalized.indexOf('-')
        return if (dashIdx >= 0) {
            normalized.substring(0, dashIdx) to normalized.substring(dashIdx + 1).ifBlank { null }
        } else {
            normalized to null
        }
    }
}

object GitHubReleaseParser {

    private val json = Json { ignoreUnknownKeys = true }

    fun parseLatestRelease(rawJson: String): AppUpdateInfo? {
        if (rawJson.isBlank()) return null
        val dto = runCatching { json.decodeFromString<GitHubReleaseDto>(rawJson) }.getOrNull()
            ?: return null

        if (dto.draft || dto.prerelease) return null
        val cleanTag = dto.tagName.trim()
        if (cleanTag.isEmpty()) return null

        val apkAssets = dto.assets.filter { asset ->
            asset.name.endsWith(".apk", ignoreCase = true) &&
                asset.browserDownloadUrl.startsWith("https://", ignoreCase = true)
        }
        if (apkAssets.isEmpty()) return null

        val chosenAsset = apkAssets.firstOrNull {
            it.name.contains("NotiDigestAI", ignoreCase = true)
        } ?: apkAssets.first()

        val versionName = VersionComparator.normalize(cleanTag)
        val title = dto.name?.trim().takeUnless { it.isNullOrBlank() } ?: "NotiDigest AI v$versionName"
        val notes = dto.body?.trim().orEmpty()

        return AppUpdateInfo(
            versionName = versionName,
            tagName = cleanTag,
            releaseTitle = title,
            releaseNotes = notes,
            apkName = chosenAsset.name,
            apkDownloadUrl = chosenAsset.browserDownloadUrl,
            apkSizeBytes = chosenAsset.size,
            htmlUrl = dto.htmlUrl.trim(),
            publishedAt = dto.publishedAt?.trim().orEmpty()
        )
    }
}

fun formatFileSize(bytes: Long): String {
    if (bytes <= 0L) return "—"
    val kb = bytes / 1024.0
    if (kb < 1024.0) {
        return String.format(Locale.US, "%.0f KB", kb)
    }
    val mb = kb / 1024.0
    return String.format(Locale.US, "%.1f MB", mb)
}
