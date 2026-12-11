package com.notidigest.ai.service

import android.app.Notification
import android.content.Context
import android.service.notification.StatusBarNotification
import androidx.core.app.NotificationCompat
import java.security.MessageDigest
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

data class ParsedNotification(
    val packageName: String,
    val appName: String,
    val senderOrTitle: String,
    val content: String,
    val timestamp: Long,
    val dateKey: String,
    val contentHash: String
)

object NotificationParser {

    private val dateFormatter: DateTimeFormatter = DateTimeFormatter.ISO_LOCAL_DATE
    private val timeShortFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm", Locale.getDefault())
    private val timeExactFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm:ss", Locale.getDefault())
    private val whitespaceRegex = Regex("\\s+")

    private val knownAppNames = mapOf(
        "com.zing.zalo" to "Zalo",
        "org.telegram.messenger" to "Telegram",
        "org.telegram.messenger.web" to "Telegram",
        "org.thunderdog.challegram" to "Telegram X",
        "com.facebook.orca" to "Messenger",
        "com.facebook.mlite" to "Messenger Lite",
        "com.google.android.gm" to "Gmail",
        "com.microsoft.teams" to "Teams",
        "com.slack" to "Slack",
        "com.shopee.vn" to "Shopee",
        "com.VCB" to "Vietcombank",
        "vn.com.techcombank.bb.app" to "Techcombank",
        "com.mbmobile" to "MB Bank",
        "com.mservice.momotransfer" to "MoMo"
    )

    fun parse(context: Context, sbn: StatusBarNotification): ParsedNotification? {
        val notification = sbn.notification ?: return null
        if (sbn.isOngoing) return null
        if ((notification.flags and Notification.FLAG_FOREGROUND_SERVICE) != 0) return null

        val isGroupSummary = (notification.flags and Notification.FLAG_GROUP_SUMMARY) != 0
        val extras = notification.extras

        val messagingStyle = runCatching {
            NotificationCompat.MessagingStyle.extractMessagingStyleFromNotification(notification)
        }.getOrNull()

        val conversationTitle = messagingStyle?.conversationTitle?.toString()?.trim()
            ?.takeIf { it.isNotEmpty() }
            ?: extras?.getCharSequence(Notification.EXTRA_CONVERSATION_TITLE)?.toString()?.trim()
                ?.takeIf { it.isNotEmpty() }

        val rawTitle = extras?.getCharSequence(Notification.EXTRA_TITLE_BIG)?.toString()?.trim()
            ?.takeIf { it.isNotEmpty() }
            ?: extras?.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.trim()
                ?.takeIf { it.isNotEmpty() }
            ?: ""

        val messagingContent = extractMessagingStyleContent(messagingStyle, conversationTitle)
        val bigText = extras?.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString()?.trim()
            ?.takeIf { it.isNotEmpty() }
        val plainText = extras?.getCharSequence(Notification.EXTRA_TEXT)?.toString()?.trim()
            ?.takeIf { it.isNotEmpty() }
        val textLines = extras?.getCharSequenceArray(Notification.EXTRA_TEXT_LINES)
            ?.mapNotNull { it?.toString()?.trim()?.takeIf { line -> line.isNotEmpty() } }
            ?.takeIf { it.isNotEmpty() }
            ?.joinToString(separator = "\n")

        // Bỏ qua group summary rỗng hoặc chỉ là dòng gom nhóm không mang tin nhắn thực
        if (shouldIgnoreGroupSummary(isGroupSummary, messagingContent, bigText, plainText)) {
            return null
        }

        val resolvedContent = messagingContent
            ?: bigText
            ?: plainText
            ?: textLines
            ?: ""

        if (resolvedContent.isBlank()) return null

        val appName = resolveAppName(context, sbn.packageName)
        val senderOrTitle = combineSenderAndConversation(
            conversationTitle = conversationTitle,
            title = rawTitle,
            fallbackAppName = appName
        )

        val timestamp = sbn.postTime.takeIf { it > 0L } ?: System.currentTimeMillis()
        val dateKey = formatDateKey(timestamp)
        val contentHash = computeContentHash(sbn.packageName, senderOrTitle, resolvedContent)

        return ParsedNotification(
            packageName = sbn.packageName,
            appName = appName,
            senderOrTitle = senderOrTitle,
            content = resolvedContent,
            timestamp = timestamp,
            dateKey = dateKey,
            contentHash = contentHash
        )
    }

    private fun extractMessagingStyleContent(
        style: NotificationCompat.MessagingStyle?,
        conversationTitle: String?
    ): String? {
        val messages = style?.messages ?: return null
        if (messages.isEmpty()) return null

        val recentMessages = messages.takeLast(5).mapNotNull { msg ->
            val body = msg.text?.toString()?.trim().orEmpty()
            if (body.isEmpty()) return@mapNotNull null

            val sender = msg.person?.name?.toString()?.trim().orEmpty()
            if (sender.isNotEmpty() && !sender.equals(conversationTitle, ignoreCase = true)) {
                "$sender: $body"
            } else {
                body
            }
        }

        return recentMessages.takeIf { it.isNotEmpty() }?.joinToString(separator = "\n")
    }

    fun shouldIgnoreGroupSummary(
        isGroupSummary: Boolean,
        messagingContent: String?,
        bigText: String?,
        plainText: String?
    ): Boolean {
        if (!isGroupSummary) return false
        if (!messagingContent.isNullOrBlank()) return false
        if (!bigText.isNullOrBlank()) return false
        // Với thông báo nhóm của Android/Zalo/Messenger, group summary thường rỗng hoặc chỉ ghi "2 tin nhắn mới"
        if (plainText.isNullOrBlank()) return true
        val lower = plainText.lowercase(Locale.ROOT)
        return lower.contains("new message") ||
            lower.contains("tin nhắn mới") ||
            lower.contains("thông báo mới") ||
            lower.contains("messages from")
    }

    fun combineSenderAndConversation(
        conversationTitle: String?,
        title: String,
        fallbackAppName: String
    ): String {
        val cleanConv = conversationTitle?.trim().orEmpty()
        val cleanTitle = title.trim()
        return when {
            cleanConv.isNotEmpty() && cleanTitle.isNotEmpty() &&
                !cleanConv.equals(cleanTitle, ignoreCase = true) &&
                !cleanTitle.contains(cleanConv, ignoreCase = true) -> "$cleanConv · $cleanTitle"
            cleanConv.isNotEmpty() -> cleanConv
            cleanTitle.isNotEmpty() -> cleanTitle
            else -> fallbackAppName
        }
    }

    fun resolveKnownAppName(packageName: String): String? = knownAppNames[packageName]

    private fun resolveAppName(context: Context, packageName: String): String {
        resolveKnownAppName(packageName)?.let { return it }
        return runCatching {
            val pm = context.packageManager
            val appInfo = pm.getApplicationInfo(packageName, 0)
            pm.getApplicationLabel(appInfo).toString().trim().takeIf { it.isNotEmpty() }
        }.getOrNull() ?: packageName.substringAfterLast('.')
    }

    fun computeContentHash(packageName: String, senderOrTitle: String, content: String): String {
        val normalized = buildString {
            append(packageName.trim().lowercase(Locale.ROOT))
            append('|')
            append(normalizeText(senderOrTitle))
            append('|')
            append(normalizeText(content))
        }
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(normalized.toByteArray(Charsets.UTF_8))
        return digest.joinToString(separator = "") { byte -> "%02x".format(byte) }
    }

    fun normalizeText(input: String): String {
        return whitespaceRegex.replace(input.trim(), " ").lowercase(Locale.ROOT)
    }

    fun formatDateKey(epochMillis: Long, zoneId: ZoneId = ZoneId.systemDefault()): String {
        return Instant.ofEpochMilli(epochMillis).atZone(zoneId).toLocalDate().format(dateFormatter)
    }

    fun todayDateKey(zoneId: ZoneId = ZoneId.systemDefault()): String {
        return LocalDate.now(zoneId).format(dateFormatter)
    }

    fun yesterdayDateKey(zoneId: ZoneId = ZoneId.systemDefault()): String {
        return LocalDate.now(zoneId).minusDays(1).format(dateFormatter)
    }

    fun formatTimeShort(epochMillis: Long, zoneId: ZoneId = ZoneId.systemDefault()): String {
        return Instant.ofEpochMilli(epochMillis).atZone(zoneId).format(timeShortFormatter)
    }

    fun formatTimeExact(epochMillis: Long, zoneId: ZoneId = ZoneId.systemDefault()): String {
        return Instant.ofEpochMilli(epochMillis).atZone(zoneId).format(timeExactFormatter)
    }
}
