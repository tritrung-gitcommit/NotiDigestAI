package com.notidigest.ai.domain

import com.notidigest.ai.data.db.NotificationEntity
import com.notidigest.ai.service.NotificationParser
import java.time.ZoneId
import java.util.Locale

data class NotificationMinuteGroup(
    val groupKey: String,
    val latestItem: NotificationEntity,
    val items: List<NotificationEntity>,
    val combinedLines: List<String>,
    val highestImportanceLevel: Int,
    val matchedRuleName: String?,
    val matchedRuleColorHex: String?,
    val isDemoData: Boolean
)

object NotificationGrouper {

    /**
     * Gộp các thông báo cùng ứng dụng, cùng cuộc trò chuyện (người gửi/nhóm) và cùng khung phút (HH:mm)
     * vào 1 nhóm hiển thị duy nhất.
     * - Trong từng nhóm: sắp thứ tự từ cũ → mới để đọc liền mạch như khung chat.
     * - Danh sách các nhóm: sắp giảm dần theo tin mới nhất.
     */
    fun groupBySameMinute(
        items: List<NotificationEntity>,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): List<NotificationMinuteGroup> {
        if (items.isEmpty()) return emptyList()

        val grouped = LinkedHashMap<String, MutableList<NotificationEntity>>()
        for (item in items) {
            val minuteLabel = NotificationParser.formatTimeShort(item.timestamp, zoneId)
            val key = buildString {
                append(item.packageName.trim().lowercase(Locale.ROOT))
                append('|')
                append(NotificationParser.normalizeText(item.senderOrTitle))
                append('|')
                append(item.dateKey)
                append('|')
                append(minuteLabel)
            }
            grouped.getOrPut(key) { mutableListOf() }.add(item)
        }

        return grouped.entries.map { (key, bucket) ->
            val chronological = bucket.sortedWith(
                compareBy<NotificationEntity> { it.timestamp }.thenBy { it.id }
            )
            val latest = chronological.last()

            val combinedLines = mutableListOf<String>()
            val seenNormLines = HashSet<String>()
            for (entry in chronological) {
                val cleaned = NotificationParser.stripRedundantTitlePrefix(
                    content = entry.content,
                    senderOrTitle = entry.senderOrTitle
                )
                for (rawLine in cleaned.lines()) {
                    val trimmed = rawLine.trim()
                    if (trimmed.isEmpty()) continue
                    val norm = NotificationParser.normalizeText(trimmed)
                    if (seenNormLines.add(norm)) {
                        combinedLines.add(trimmed)
                    }
                }
            }
            if (combinedLines.isEmpty()) {
                combinedLines.add(latest.content.trim())
            }

            val topHighlight = chronological
                .filter { it.importanceLevel > 0 }
                .maxWithOrNull(compareBy<NotificationEntity> { it.importanceLevel }.thenBy { it.timestamp })

            NotificationMinuteGroup(
                groupKey = "${key}_${latest.id}",
                latestItem = latest,
                items = chronological,
                combinedLines = combinedLines,
                highestImportanceLevel = topHighlight?.importanceLevel ?: 0,
                matchedRuleName = topHighlight?.matchedRuleName,
                matchedRuleColorHex = topHighlight?.matchedRuleColorHex,
                isDemoData = chronological.any { it.isDemoData }
            )
        }.sortedWith(
            compareByDescending<NotificationMinuteGroup> { it.latestItem.timestamp }
                .thenByDescending { it.latestItem.id }
        )
    }
}
