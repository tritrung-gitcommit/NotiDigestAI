package com.notidigest.ai.data.ai

import kotlinx.serialization.Serializable

enum class AiProviderType(
    val displayName: String,
    val shortName: String,
    val defaultModel: String,
    val suggestedModels: List<String>,
    val defaultBaseUrl: String,
    val requiresApiKey: Boolean,
    val keyHint: String,
    val getKeyUrl: String?,
    val setupHint: String
) {
    GEMINI(
        displayName = "Google Gemini",
        shortName = "Gemini",
        defaultModel = "gemini-3.5-flash-lite",
        suggestedModels = listOf(
            "gemini-3.5-flash-lite",
            "gemini-3.6-flash",
            "gemini-3.8-flash",
            "gemini-4-neon"
        ),
        defaultBaseUrl = "https://generativelanguage.googleapis.com/v1beta",
        requiresApiKey = true,
        keyHint = "AIzaSy...",
        getKeyUrl = "https://aistudio.google.com/apikey",
        setupHint = "Có gói miễn phí tại Google AI Studio — bấm Tải danh sách Model sau khi dán Key để chọn model mới nhất."
    ),
    GROQ(
        displayName = "Groq (Nhanh & Free)",
        shortName = "Groq",
        defaultModel = "llama-3.3-70b-versatile",
        suggestedModels = listOf(
            "llama-3.3-70b-versatile",
            "llama-3.1-8b-instant",
            "meta-llama/llama-4-scout-17b-16e-instruct",
            "qwen/qwen3-32b"
        ),
        defaultBaseUrl = "https://api.groq.com/openai/v1",
        requiresApiKey = true,
        keyHint = "gsk_...",
        getKeyUrl = "https://console.groq.com/keys",
        setupHint = "Có gói miễn phí, tốc độ phản hồi cực nhanh — khuyên dùng llama-3.3-70b-versatile hoặc llama-3.1-8b-instant."
    ),
    OPENAI(
        displayName = "OpenAI",
        shortName = "OpenAI",
        defaultModel = "gpt-4.1-mini",
        suggestedModels = listOf("gpt-4.1-mini", "gpt-4o-mini", "gpt-5-mini"),
        defaultBaseUrl = "https://api.openai.com/v1",
        requiresApiKey = true,
        keyHint = "sk-...",
        getKeyUrl = "https://platform.openai.com/api-keys",
        setupHint = "Tạo API Key tại OpenAI Platform; bấm Tải danh sách Model để xem các model tài khoản đang hỗ trợ."
    ),
    OPENROUTER(
        displayName = "OpenRouter",
        shortName = "OpenRouter",
        defaultModel = "google/gemini-3.5-flash-lite",
        suggestedModels = listOf(
            "google/gemini-3.5-flash-lite",
            "openai/gpt-4.1-mini",
            "meta-llama/llama-3.3-70b-instruct:free"
        ),
        defaultBaseUrl = "https://openrouter.ai/api/v1",
        requiresApiKey = true,
        keyHint = "sk-or-v1-...",
        getKeyUrl = "https://openrouter.ai/keys",
        setupHint = "Một khóa dùng nhiều hãng AI, có sẵn một số model đuôi :free."
    ),
    OLLAMA(
        displayName = "Ollama / LM Studio (Local Wi-Fi)",
        shortName = "Ollama Local",
        defaultModel = "qwen2.5:7b",
        suggestedModels = listOf("qwen2.5:7b", "llama3.2:3b", "gemma3:4b"),
        defaultBaseUrl = "http://192.168.1.15:11434/v1",
        requiresApiKey = false,
        keyHint = "Không bắt buộc (để trống)",
        getKeyUrl = null,
        setupHint = "Chạy AI nội bộ trên máy tính cùng Wi-Fi — bấm Tải danh sách Model để lấy đúng model đã tải trên Ollama."
    );

    companion object {
        fun fromNameOrDefault(raw: String?): AiProviderType {
            return entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: GEMINI
        }

        fun normalizeBaseUrl(provider: AiProviderType, rawUrl: String?): String {
            var trimmed = rawUrl?.trim().orEmpty().trimEnd('/')
            if (trimmed.isEmpty()) return provider.defaultBaseUrl

            if (!trimmed.startsWith("http://", ignoreCase = true) &&
                !trimmed.startsWith("https://", ignoreCase = true)
            ) {
                val scheme = if (provider == OLLAMA) "http://" else "https://"
                trimmed = scheme + trimmed
            }

            val lower = trimmed.lowercase()
            return when (provider) {
                GROQ -> {
                    when {
                        lower.endsWith("/openai/v1") -> trimmed
                        lower.endsWith("/openai") -> "$trimmed/v1"
                        lower == "https://api.groq.com" || lower == "https://api.groq.com/v1" ->
                            "https://api.groq.com/openai/v1"
                        else -> trimmed
                    }
                }
                OPENAI -> {
                    if (lower == "https://api.openai.com") "$trimmed/v1" else trimmed
                }
                OPENROUTER -> {
                    when {
                        lower == "https://openrouter.ai" -> "https://openrouter.ai/api/v1"
                        lower == "https://openrouter.ai/api" -> "https://openrouter.ai/api/v1"
                        else -> trimmed
                    }
                }
                OLLAMA -> {
                    // Hỗ trợ người dùng chỉ nhập http://192.168.1.x:11434 hoặc nhầm /api/tags, /api/chat
                    val apiIdx = lower.indexOf("/api")
                    val cleanRoot = if (apiIdx > 0) trimmed.substring(0, apiIdx).trimEnd('/') else trimmed
                    if (cleanRoot.lowercase().endsWith("/v1")) cleanRoot else "$cleanRoot/v1"
                }
                GEMINI -> trimmed
            }
        }

        fun migrateDeprecatedModelIfNeeded(provider: AiProviderType, savedModel: String?): String {
            val trimmed = savedModel?.trim().orEmpty()
            if (trimmed.isEmpty()) return provider.defaultModel
            val lower = trimmed.lowercase()
            return when (provider) {
                GEMINI -> {
                    val isDeprecatedGemini = lower.startsWith("gemini-1.") ||
                        lower.startsWith("gemini-2.0") ||
                        lower.startsWith("gemini-2.5") ||
                        lower == "gemini-pro"
                    if (isDeprecatedGemini) GEMINI.defaultModel else trimmed
                }
                OPENROUTER -> {
                    if (lower == "google/gemini-2.5-flash" || lower == "google/gemini-2.0-flash-001") {
                        OPENROUTER.defaultModel
                    } else {
                        trimmed
                    }
                }
                else -> trimmed
            }
        }
    }
}

data class AiConfig(
    val providerType: AiProviderType = AiProviderType.GEMINI,
    val apiKey: String = "",
    val baseUrl: String = AiProviderType.GEMINI.defaultBaseUrl,
    val model: String = AiProviderType.GEMINI.defaultModel
) {
    fun isReady(): Boolean {
        val hasModel = model.isNotBlank()
        val hasUrl = baseUrl.isNotBlank()
        val hasKey = !providerType.requiresApiKey || apiKey.isNotBlank()
        return hasModel && hasUrl && hasKey
    }

    fun effectiveBaseUrl(): String = AiProviderType.normalizeBaseUrl(providerType, baseUrl)
    fun effectiveModel(): String = model.trim().ifEmpty { providerType.defaultModel }
    fun displayLabel(): String = "${providerType.shortName} · ${effectiveModel()}"
}

data class AllAiProfiles(
    val activeProvider: AiProviderType = AiProviderType.GEMINI,
    val profiles: Map<AiProviderType, AiConfig> = defaultProfiles()
) {
    fun profileFor(provider: AiProviderType): AiConfig {
        return profiles[provider] ?: AiConfig(
            providerType = provider,
            apiKey = "",
            baseUrl = provider.defaultBaseUrl,
            model = provider.defaultModel
        )
    }

    fun activeConfig(): AiConfig = profileFor(activeProvider)

    companion object {
        fun defaultProfiles(): Map<AiProviderType, AiConfig> {
            return AiProviderType.entries.associateWith { type ->
                AiConfig(
                    providerType = type,
                    apiKey = "",
                    baseUrl = type.defaultBaseUrl,
                    model = type.defaultModel
                )
            }
        }
    }
}

data class LlmMessage(
    val role: String, // "user" | "assistant"
    val content: String
)

enum class ChatScope(val label: String) {
    TODAY("Hôm nay"),
    LAST_3_DAYS("3 ngày"),
    HIGHLIGHT_ONLY("Chỉ Highlight")
}

@Serializable
data class StructuredDailyDigest(
    val overview: String = "",
    val highlights: List<DigestHighlightItem> = emptyList(),
    val actionItems: List<DigestActionItem> = emptyList(),
    val appGroups: List<DigestAppGroup> = emptyList(),
    val timeline: List<DigestTimelineBlock> = emptyList()
)

@Serializable
data class DigestHighlightItem(
    val time: String = "",
    val appName: String = "",
    val sender: String = "",
    val summary: String = "",
    val urgency: String = "Cao"
)

@Serializable
data class DigestActionItem(
    val task: String = "",
    val deadlineOrTime: String = "",
    val source: String = ""
)

@Serializable
data class DigestAppGroup(
    val appName: String = "",
    val summary: String = "",
    val count: Int = 0
)

@Serializable
data class DigestTimelineBlock(
    val period: String = "",
    val summary: String = ""
)

@Serializable
data class AppAiSummary(
    val overview: String = "",
    val keyPoints: List<String> = emptyList(),
    val actionItems: List<String> = emptyList()
)

@Serializable
data class ProposedRuleAction(
    val actionType: String = ACTION_HIGHLIGHT_RULE,
    val name: String = "",
    val colorHex: String = "#EF4444",
    val priority: Int = 2,
    val targetPackages: List<String> = emptyList(),
    val vipSenders: List<String> = emptyList(),
    val keywords: List<String> = emptyList(),
    val summaryText: String = ""
) {
    companion object {
        const val ACTION_HIGHLIGHT_RULE = "highlight_rule"
        const val ACTION_EXCLUDE_APP = "exclude_app"
    }
}
