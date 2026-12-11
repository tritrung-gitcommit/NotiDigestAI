package com.notidigest.ai.domain

import com.notidigest.ai.data.db.HighlightRuleEntity
import kotlinx.serialization.json.Json
import java.util.Locale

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
                    importanceLevel = rule.priority.coerceIn(1, 2),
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
    }
}
