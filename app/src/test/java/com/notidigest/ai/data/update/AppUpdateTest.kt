package com.notidigest.ai.data.update

import com.notidigest.ai.ui.viewmodel.PermissionStatus
import com.notidigest.ai.ui.viewmodel.SettingsAttentionSummary
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AppUpdateTest {

    @Test
    fun versionComparator_handlesSemverMultiDigitAndPrefixes() {
        assertTrue(VersionComparator.isNewer("v1.6.0", "1.5.0"))
        assertTrue(VersionComparator.isNewer("v1.10.0", "1.6.0"))
        assertTrue(VersionComparator.isNewer("2.0.0", "1.9.9"))
        assertTrue(VersionComparator.isNewer("1.6.0", "1.6.0-beta"))

        assertFalse(VersionComparator.isNewer("v1.6.0", "1.6.0"))
        assertFalse(VersionComparator.isNewer("v1.5.0", "1.6.0"))
        assertFalse(VersionComparator.isNewer("1.6.0-rc1", "1.6.0"))
        assertFalse(VersionComparator.isNewer("", "1.6.0"))
    }

    @Test
    fun parseLatestRelease_selectsPreferredApkAssetAndMetadata() {
        val sampleJson = """
            {
              "tag_name": "v1.6.0",
              "name": "NotiDigest AI v1.6.0",
              "body": "- Tự động cập nhật từ GitHub\n- Bộ 6 mẫu giao diện UI/UX",
              "draft": false,
              "prerelease": false,
              "html_url": "https://github.com/tritrung-gitcommit/NotiDigestAI/releases/tag/v1.6.0",
              "published_at": "2026-12-13T00:00:00Z",
              "assets": [
                {
                  "name": "checksums.sha256",
                  "browser_download_url": "https://github.com/tritrung-gitcommit/NotiDigestAI/releases/download/v1.6.0/checksums.sha256",
                  "size": 128
                },
                {
                  "name": "NotiDigestAI-v1.6.0.apk",
                  "browser_download_url": "https://github.com/tritrung-gitcommit/NotiDigestAI/releases/download/v1.6.0/NotiDigestAI-v1.6.0.apk",
                  "size": 12582912
                }
              ]
            }
        """.trimIndent()

        val info = GitHubReleaseParser.parseLatestRelease(sampleJson)
        assertNotNull(info)
        requireNotNull(info)
        assertEquals("1.6.0", info.versionName)
        assertEquals("v1.6.0", info.tagName)
        assertEquals("NotiDigestAI-v1.6.0.apk", info.apkName)
        assertEquals("12.0 MB", info.formattedSize())
        assertTrue(info.releaseNotes.contains("GitHub"))
    }

    @Test
    fun parseLatestRelease_ignoresDraftPrereleaseOrMissingApk() {
        val draftJson = """
            {
              "tag_name": "v1.7.0",
              "draft": true,
              "prerelease": false,
              "assets": [
                { "name": "NotiDigestAI-v1.7.0.apk", "browser_download_url": "https://example.com/a.apk", "size": 5000 }
              ]
            }
        """.trimIndent()
        assertNull(GitHubReleaseParser.parseLatestRelease(draftJson))

        val preJson = """
            {
              "tag_name": "v1.7.0-beta",
              "draft": false,
              "prerelease": true,
              "assets": [
                { "name": "NotiDigestAI-v1.7.0-beta.apk", "browser_download_url": "https://example.com/a.apk", "size": 5000 }
              ]
            }
        """.trimIndent()
        assertNull(GitHubReleaseParser.parseLatestRelease(preJson))

        val noApkJson = """
            {
              "tag_name": "v1.7.0",
              "draft": false,
              "prerelease": false,
              "assets": [
                { "name": "notes.txt", "browser_download_url": "https://example.com/notes.txt", "size": 200 }
              ]
            }
        """.trimIndent()
        assertNull(GitHubReleaseParser.parseLatestRelease(noApkJson))
    }

    @Test
    fun formatFileSize_formatsKbAndMbCleanly() {
        assertEquals("—", formatFileSize(0L))
        assertEquals("512 KB", formatFileSize(512L * 1024L))
        assertEquals("12.0 MB", formatFileSize(12L * 1024L * 1024L))
    }

    @Test
    fun settingsAttention_countsUpdatePermissionsAndAiConfigAccurately() {
        val allGranted = PermissionStatus(
            notificationAccessGranted = true,
            postNotificationsGranted = true,
            ignoringBatteryOptimizations = true
        )

        val clean = SettingsAttentionSummary.evaluate(
            hasAppUpdate = false,
            permissionStatus = allGranted,
            isListenerServiceConnected = true,
            includeDisconnectedListener = true,
            isAiReady = true
        )
        assertEquals(0, clean.totalCount)
        assertNull(clean.summaryLine(null))

        val onlyUpdate = SettingsAttentionSummary.evaluate(
            hasAppUpdate = true,
            permissionStatus = allGranted,
            isListenerServiceConnected = true,
            includeDisconnectedListener = true,
            isAiReady = true
        )
        assertEquals(1, onlyUpdate.totalCount)
        assertTrue(onlyUpdate.summaryLine("1.8.2")!!.contains("v1.8.2"))

        val disconnectedOnXiaomi = SettingsAttentionSummary.evaluate(
            hasAppUpdate = false,
            permissionStatus = allGranted,
            isListenerServiceConnected = false,
            includeDisconnectedListener = true,
            isAiReady = true
        )
        assertEquals(1, disconnectedOnXiaomi.totalCount)
        assertTrue(disconnectedOnXiaomi.needsPermissionAttention)

        val allThree = SettingsAttentionSummary.evaluate(
            hasAppUpdate = true,
            permissionStatus = PermissionStatus(notificationAccessGranted = false),
            isListenerServiceConnected = false,
            includeDisconnectedListener = true,
            isAiReady = false
        )
        assertEquals(3, allThree.totalCount)
        assertEquals(15L * 60L * 1000L, AppUpdateManager.AUTO_CHECK_COOLDOWN_MS)
    }
}
