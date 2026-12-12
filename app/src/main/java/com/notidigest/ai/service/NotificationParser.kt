package com.notidigest.ai.service

import android.app.Notification
import android.content.Context
import android.service.notification.StatusBarNotification
import androidx.core.app.NotificationCompat
import com.notidigest.ai.data.db.NotificationEntity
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
    val contentHash: String,
    val isFromHistoryStack: Boolean = false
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
        return parseAll(context, sbn).lastOrNull()
    }

    fun parseAll(context: Context, sbn: StatusBarNotification): List<ParsedNotification> {
        val notification = sbn.notification ?: return emptyList()
        if (sbn.isOngoing) return emptyList()
        if ((notification.flags and Notification.FLAG_FOREGROUND_SERVICE) != 0) return emptyList()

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

        val appName = resolveAppName(context, sbn.packageName)
        val senderOrTitle = combineSenderAndConversation(
            conversationTitle = conversationTitle,
            title = rawTitle,
            fallbackAppName = appName
        )
        val fallbackTimestamp = sbn.postTime.takeIf { it > 0L } ?: System.currentTimeMillis()

        // Ưu tiên tách từng tin nhắn trong MessagingStyle để tránh Zalo/Messenger tích lũy lặp tin cũ
        val styleMessages = messagingStyle?.messages.orEmpty()
        if (styleMessages.isNotEmpty()) {
            val recent = styleMessages.takeLast(6)
            val parsedList = mutableListOf<ParsedNotification>()
            val lastIndex = recent.lastIndex

            recent.forEachIndexed { index, msg ->
                val body = msg.text?.toString()?.trim().orEmpty()
                if (body.isEmpty()) return@forEachIndexed

                val formattedContent = stripRedundantTitlePrefix(
                    content = formatMessagingLine(
                        sender = msg.person?.name?.toString(),
                        body = body,
                        conversationTitle = conversationTitle,
                        rawTitle = rawTitle
                    ),
                    senderOrTitle = senderOrTitle
                )
                if (formattedContent.isBlank()) return@forEachIndexed
                val ts = msg.timestamp.takeIf { it > 0L } ?: fallbackTimestamp
                val dateKey = formatDateKey(ts)
                val contentHash = computeContentHash(sbn.packageName, senderOrTitle, formattedContent)

                parsedList.add(
                    ParsedNotification(
                        packageName = sbn.packageName,
                        appName = appName,
                        senderOrTitle = senderOrTitle,
                        content = formattedContent,
                        timestamp = ts,
                        dateKey = dateKey,
                        contentHash = contentHash,
                        isFromHistoryStack = index < lastIndex
                    )
                )
            }

            if (parsedList.isNotEmpty()) {
                return parsedList
            }
        }

        val bigText = extras?.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString()?.trim()
            ?.takeIf { it.isNotEmpty() }
        val plainText = extras?.getCharSequence(Notification.EXTRA_TEXT)?.toString()?.trim()
            ?.takeIf { it.isNotEmpty() }
        val textLines = extras?.getCharSequenceArray(Notification.EXTRA_TEXT_LINES)
            ?.mapNotNull { it?.toString()?.trim()?.takeIf { line -> line.isNotEmpty() } }
            ?.takeIf { it.isNotEmpty() }
            ?.joinToString(separator = "\n")

        // Bỏ qua group summary rỗng hoặc dòng gom nhóm của hệ thống
        if (shouldIgnoreGroupSummary(isGroupSummary, null, bigText, plainText)) {
            return emptyList()
        }

        val resolvedContent = stripRedundantTitlePrefix(
            content = bigText
                ?: plainText
                ?: textLines
                ?: "",
            senderOrTitle = senderOrTitle
        )

        if (resolvedContent.isBlank()) return emptyList()

        val dateKey = formatDateKey(fallbackTimestamp)
        val contentHash = computeContentHash(sbn.packageName, senderOrTitle, resolvedContent)

        return listOf(
            ParsedNotification(
                packageName = sbn.packageName,
                appName = appName,
                senderOrTitle = senderOrTitle,
                content = resolvedContent,
                timestamp = fallbackTimestamp,
                dateKey = dateKey,
                contentHash = contentHash,
                isFromHistoryStack = false
            )
        )
    }

    fun formatMessagingLine(
        sender: String?,
        body: String,
        conversationTitle: String?,
        rawTitle: String
    ): String {
        val cleanBody = body.trim()
        val cleanSender = sender?.trim().orEmpty()
        if (cleanSender.isEmpty()) return cleanBody

        val matchesConversation = !conversationTitle.isNullOrBlank() &&
            cleanSender.equals(conversationTitle.trim(), ignoreCase = true)
        val matchesRawTitle = rawTitle.isNotBlank() &&
            cleanSender.equals(rawTitle.trim(), ignoreCase = true)

        return if (matchesConversation || matchesRawTitle) {
            cleanBody
        } else {
            "$cleanSender: $cleanBody"
        }
    }

    /**
     * Loại bỏ tiền tố lặp trùng với tiêu đề cuộc trò chuyện ở đầu mỗi dòng
     * (VD: Title = "Group: Anh Nam & PQC 💪", Content = "Group: Anh Nam & PQC 💪: Chí Hải: ..."
     *  → "Chí Hải: ..."; hoặc Chat 1-1 "Tên A: Nội dung" → "Nội dung").
     * Giữ nguyên tin nhắn ẩn Zalo ("You have new messages") vì không chứa tiền tố tiêu đề.
     */
    fun stripRedundantTitlePrefix(content: String, senderOrTitle: String): String {
        val cleanContent = content.trim()
        if (cleanContent.isEmpty()) return ""
        val cleanTitle = senderOrTitle.trim()
        if (cleanTitle.isEmpty()) return cleanContent

        val candidates = buildList {
            add(cleanTitle)
            if (cleanTitle.contains(" · ")) {
                cleanTitle.split(" · ")
                    .map { it.trim() }
                    .filter { it.isNotEmpty() }
                    .forEach { add(it) }
            }
        }.distinct()

        return cleanContent.lines()
            .map { rawLine -> stripSingleLinePrefix(rawLine.trim(), candidates) }
            .filter { it.isNotEmpty() }
            .joinToString(separator = "\n")
    }

    private fun stripSingleLinePrefix(line: String, titleCandidates: List<String>): String {
        if (line.isEmpty()) return ""
        for (candidate in titleCandidates) {
            if (line.length <= candidate.length) continue
            if (!line.startsWith(candidate, ignoreCase = true)) continue
            val rest = line.substring(candidate.length).trimStart()
            if (rest.startsWith(":") || rest.startsWith("：")) {
                val stripped = rest.drop(1).trim()
                if (stripped.isNotEmpty()) {
                    return stripped
                }
            }
        }
        return line
    }

    fun extractIncrementalNewLines(previousContent: String, incomingContent: String): String {
        val prevLines = previousContent.lines().map { it.trim() }.filter { it.isNotEmpty() }
        val newLines = incomingContent.lines().map { it.trim() }.filter { it.isNotEmpty() }
        if (prevLines.isEmpty() || newLines.isEmpty()) return incomingContent.trim()

        val prevNorm = prevLines.map { normalizeText(it) }
        val newNorm = newLines.map { normalizeText(it) }

        if (newNorm == prevNorm) return ""

        // Nếu tin mới là 1 dòng đơn đã xuất hiện y hệt trong tin vừa lưu cùng hội thoại → bỏ qua
        if (newNorm.size == 1 && prevNorm.contains(newNorm[0])) {
            return ""
        }

        // Trường hợp app nối thêm dòng mới vào cuối nội dung cũ (VD: [A] -> [A, B] -> [A, B, C])
        if (newNorm.size > prevNorm.size && newNorm.subList(0, prevNorm.size) == prevNorm) {
            return newLines.subList(prevNorm.size, newLines.size).joinToString(separator = "\n")
        }

        return incomingContent.trim()
    }

    fun findRedundantCumulativeDuplicateIds(
        items: List<NotificationEntity>,
        windowMs: Long = 10 * 60 * 1000L
    ): List<Long> {
        if (items.size < 2) return emptyList()

        val redundantIds = LinkedHashSet<Long>()
        val grouped = items.groupBy {
            Triple(
                it.packageName.trim().lowercase(Locale.ROOT),
                normalizeText(it.senderOrTitle),
                it.dateKey
            )
        }

        for ((_, group) in grouped) {
            if (group.size < 2) continue
            val chronological = group.sortedWith(compareBy<NotificationEntity> { it.timestamp }.thenBy { it.id })
            val normalizedLinesById = chronological.associate { entity ->
                val cleaned = stripRedundantTitlePrefix(entity.content, entity.senderOrTitle)
                entity.id to cleaned.lines().map { normalizeText(it) }.filter { it.isNotEmpty() }
            }

            for (i in 0 until chronological.lastIndex) {
                val earlier = chronological[i]
                if (earlier.id in redundantIds) continue
                val earlierLines = normalizedLinesById[earlier.id].orEmpty()
                if (earlierLines.isEmpty()) continue

                for (j in (i + 1) until chronological.size) {
                    val later = chronological[j]
                    if (later.id in redundantIds) continue
                    if (later.timestamp - earlier.timestamp > windowMs) break

                    val laterLines = normalizedLinesById[later.id].orEmpty()
                    if (laterLines.isEmpty()) continue

                    val isExactOrPrefix = laterLines.size >= earlierLines.size &&
                        laterLines.subList(0, earlierLines.size) == earlierLines

                    if (isExactOrPrefix) {
                        redundantIds.add(earlier.id)
                        break
                    }

                    // Nếu bản sau chỉ là 1 dòng lặp lại đã có sẵn trong bản trước cùng cửa sổ thời gian
                    if (laterLines.size == 1 && earlierLines.contains(laterLines[0])) {
                        redundantIds.add(later.id)
                    }
                }
            }
        }

        return redundantIds.toList()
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
