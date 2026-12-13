package com.notidigest.ai.domain

import com.notidigest.ai.data.db.HighlightRuleEntity
import kotlinx.serialization.json.Json
import java.util.Locale

enum class HighlightPriority(
    val level: Int,
    val label: String,
    val shortLabel: String,
    val description: String,
    val badgeColorHex: String
) {
    VERY_HIGH(
        level = 5,
        label = "Rất cao (Khẩn cấp)",
        shortLabel = "Rất cao",
        description = "Ưu tiên số 1: công việc gấp, deadline, sếp, sự cố cần xử lý ngay.",
        badgeColorHex = "#EF4444"
    ),
    HIGH(
        level = 4,
        label = "Cao (Quan trọng)",
        shortLabel = "Cao",
        description = "Thông tin quan trọng cần xem và phản hồi sớm trong ngày.",
        badgeColorHex = "#F97316"
    ),
    MEDIUM(
        level = 3,
        label = "Trung bình (Đáng chú ý)",
        shortLabel = "Trung bình",
        description = "Gắn thẻ nổi bật rõ ràng nhưng nhường ưu tiên cho mức Cao / Rất cao.",
        badgeColorHex = "#F59E0B"
    ),
    LOW(
        level = 2,
        label = "Thấp (Theo dõi nhẹ)",
        shortLabel = "Thấp",
        description = "Đánh dấu theo dõi khi rảnh, không cần xử lý gấp.",
        badgeColorHex = "#0EA5E9"
    ),
    VERY_LOW(
        level = 1,
        label = "Rất thấp (Tham khảo)",
        shortLabel = "Rất thấp",
        description = "Gắn nhãn phân loại nhẹ để dễ lọc và tra cứu lại khi cần.",
        badgeColorHex = "#64748B"
    );

    fun personalRuleName(): String = "$PERSONAL_RULE_PREFIX$shortLabel"

    companion object {
        const val IGNORE_LEVEL = 0
        const val MIN_LEVEL = 1
        const val MAX_LEVEL = 5
        const val PERSONAL_RULE_PREFIX = "Cá nhân · "

        fun fromLevel(level: Int): HighlightPriority {
            val coerced = level.coerceIn(MIN_LEVEL, MAX_LEVEL)
            return entries.firstOrNull { it.level == coerced } ?: MEDIUM
        }

        fun feedbackLevelLabel(level: Int): String = if (level <= IGNORE_LEVEL) {
            "Không quan trọng / Bỏ qua"
        } else {
            fromLevel(level).label
        }

        fun feedbackShortLabel(level: Int): String = if (level <= IGNORE_LEVEL) {
            "Không quan trọng"
        } else {
            fromLevel(level).shortLabel
        }

        fun isPersonalRuleName(name: String): Boolean {
            return name.trim().startsWith(PERSONAL_RULE_PREFIX, ignoreCase = true)
        }

        /** Nâng cấp thang ưu tiên cũ (2=Rất cao, 1=Trung bình) lên thang 5 mức (1..5). */
        fun migrateLegacyPriority(oldPriority: Int): Int = when (oldPriority) {
            2 -> VERY_HIGH.level
            1 -> MEDIUM.level
            else -> oldPriority.coerceIn(MIN_LEVEL, MAX_LEVEL)
        }
    }
}

data class HighlightMatch(
    val importanceLevel: Int,
    val matchedRuleName: String?,
    val matchedRuleColorHex: String?
) {
    companion object {
        val NONE = HighlightMatch(
            importanceLevel = 0,
            matchedRuleName = null,
            matchedRuleColorHex = null
        )
    }
}

class HighlightEngine {

    private val json = Json { ignoreUnknownKeys = true }
    private val viLocale: Locale = Locale.forLanguageTag("vi-VN")

    fun evaluate(
        packageName: String,
        senderOrTitle: String,
        content: String,
        rules: List<HighlightRuleEntity>
    ): HighlightMatch {
        val normalizedPackage = packageName.trim().lowercase(Locale.ROOT)
        val normalizedSender = senderOrTitle.trim().lowercase(viLocale)
        val normalizedCombined = "$senderOrTitle $content".trim().lowercase(viLocale)

        val activeRules = rules
            .filter { it.isEnabled }
            .sortedWith(compareByDescending<HighlightRuleEntity> { it.priority }.thenBy { it.id })

        for (rule in activeRules) {
            val targetPackages = parseStringList(rule.targetPackagesJson)
                .map { it.lowercase(Locale.ROOT) }
            val vipSenders = parseStringList(rule.vipSendersJson)
                .map { it.lowercase(viLocale) }
            val keywords = parseStringList(rule.keywordsJson)
                .map { it.lowercase(viLocale) }

            if (targetPackages.isNotEmpty() && normalizedPackage !in targetPackages) {
                continue
            }

            val hasSpecificFilters = vipSenders.isNotEmpty() || keywords.isNotEmpty()
            val matched = if (!hasSpecificFilters) {
                // Nếu user chọn riêng 1 danh sách app mà không giới hạn từ khóa/VIP → khớp mọi tin từ app đó
                targetPackages.isNotEmpty()
            } else {
                val senderHit = vipSenders.any { vip -> normalizedSender.contains(vip) }
                val keywordHit = keywords.any { kw -> normalizedCombined.contains(kw) }
                senderHit || keywordHit
            }

            if (matched) {
                return HighlightMatch(
                    importanceLevel = rule.priority.coerceIn(
                        HighlightPriority.MIN_LEVEL,
                        HighlightPriority.MAX_LEVEL
                    ),
                    matchedRuleName = rule.name,
                    matchedRuleColorHex = rule.colorHex
                )
            }
        }

        return HighlightMatch.NONE
    }

    fun parseStringList(rawJson: String): List<String> {
        if (rawJson.isBlank()) return emptyList()
        return runCatching {
            json.decodeFromString<List<String>>(rawJson)
                .map { it.trim() }
                .filter { it.isNotEmpty() }
        }.getOrDefault(emptyList())
    }

    companion object {
        private val tokenSplitRegex = Regex("[,;\\n]+")

        fun parseUserTokens(rawInput: String): List<String> {
            val viLocale = Locale.forLanguageTag("vi-VN")
            val seen = HashSet<String>()
            val result = mutableListOf<String>()
            for (part in rawInput.split(tokenSplitRegex)) {
                val cleaned = part.trim()
                if (cleaned.isEmpty()) continue
                val key = cleaned.lowercase(viLocale)
                if (seen.add(key)) {
                    result.add(cleaned)
                }
            }
            return result
        }

        fun mergeTokensDistinct(existing: List<String>, incoming: List<String>): List<String> {
            val viLocale = Locale.forLanguageTag("vi-VN")
            val seen = HashSet<String>()
            val merged = mutableListOf<String>()
            for (raw in existing + incoming) {
                val cleaned = raw.trim()
                if (cleaned.isEmpty()) continue
                val key = cleaned.lowercase(viLocale)
                if (seen.add(key)) {
                    merged.add(cleaned)
                }
            }
            return merged
        }

        fun removeTokensCaseInsensitive(existing: List<String>, toRemove: List<String>): List<String> {
            if (existing.isEmpty() || toRemove.isEmpty()) return existing
            val viLocale = Locale.forLanguageTag("vi-VN")
            val removeKeys = toRemove.mapNotNull { it.trim().takeIf(String::isNotEmpty)?.lowercase(viLocale) }.toSet()
            if (removeKeys.isEmpty()) return existing
            return existing.filter { item ->
                item.trim().lowercase(viLocale) !in removeKeys
            }
        }
    }
}
