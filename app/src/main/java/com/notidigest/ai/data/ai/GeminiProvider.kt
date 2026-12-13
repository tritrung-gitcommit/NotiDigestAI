package com.notidigest.ai.data.ai

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException

class GeminiProvider(
    private val config: AiConfig,
    private val httpClient: OkHttpClient
) : LlmProvider {

    private val json = Json { ignoreUnknownKeys = true }
    private val mediaType = "application/json; charset=utf-8".toMediaType()

    override val displayLabel: String
        get() = config.displayLabel()

    override suspend fun complete(
        systemPrompt: String,
        messages: List<LlmMessage>,
        expectJson: Boolean
    ): String = withContext(Dispatchers.IO) {
        val apiKey = config.apiKey.trim()
        if (apiKey.isEmpty()) {
            throw LlmException("Chưa nhập API Key cho Google Gemini. Hãy vào Cài đặt để cấu hình.")
        }

        val primaryModel = config.effectiveModel()
        val baseUrl = config.effectiveBaseUrl().trimEnd('/')

        val payloadString = buildJsonObject {
            if (systemPrompt.isNotBlank()) {
                putJsonObject("systemInstruction") {
                    putJsonArray("parts") {
                        addJsonObject { put("text", systemPrompt) }
                    }
                }
            }
            putJsonArray("contents") {
                for (msg in messages) {
                    addJsonObject {
                        put("role", if (msg.role == "assistant") "model" else "user")
                        putJsonArray("parts") {
                            addJsonObject { put("text", msg.content) }
                        }
                    }
                }
            }
            putJsonObject("generationConfig") {
                put("temperature", 0.2)
                if (expectJson) {
                    put("responseMimeType", "application/json")
                }
            }
        }.toString()

        fun buildRequestFor(modelId: String): Request {
            return Request.Builder()
                .url("$baseUrl/models/$modelId:generateContent")
                .addHeader("x-goog-api-key", apiKey)
                .addHeader("Content-Type", "application/json")
                .post(payloadString.toRequestBody(mediaType))
                .build()
        }

        // Lần gọi chính
        var lastError: Throwable? = null
        try {
            return@withContext executeRequest(buildRequestFor(primaryModel), primaryModel)
        } catch (e: GeminiHttpException) {
            lastError = e
            if (e.code != 503 && e.code != 429) {
                throw LlmException(e.message ?: "Lỗi Google Gemini (HTTP ${e.code}).", e)
            }
        }

        // Tự thử lại 1 lần sau 1.5s khi gặp 503 High Demand / 429 tạm thời
        delay(1_500L)
        try {
            return@withContext executeRequest(buildRequestFor(primaryModel), primaryModel)
        } catch (e: GeminiHttpException) {
            lastError = e
            if (e.code != 503) {
                throw LlmException(e.message ?: "Lỗi Google Gemini (HTTP ${e.code}).", e)
            }
        }

        // Nếu model chính vẫn báo 503 High Demand → tự thử model Flash dự phòng cùng hãng Gemini
        for (fallbackModel in fallbackModelsFor(primaryModel)) {
            try {
                return@withContext executeRequest(buildRequestFor(fallbackModel), fallbackModel)
            } catch (_: GeminiHttpException) {
                // Thử model dự phòng tiếp theo
            } catch (_: LlmException) {
                // Thử model dự phòng tiếp theo
            }
        }

        throw LlmException(
            lastError?.message ?: "Máy chủ Google Gemini đang quá tải tạm thời (503 High Demand).",
            lastError
        )
    }

    override suspend fun testConnection(): Result<String> = runCatching {
        val reply = complete(
            systemPrompt = "Trả lời thật ngắn gọn bằng tiếng Việt.",
            messages = listOf(LlmMessage("user", "Chỉ trả lời đúng 2 chữ: Kết nối OK")),
            expectJson = false
        )
        "Kết nối thành công tới $displayLabel (${reply.trim().take(40)})"
    }

    override suspend fun fetchAvailableModels(): Result<List<String>> = withContext(Dispatchers.IO) {
        runCatching {
            val apiKey = config.apiKey.trim()
            if (apiKey.isEmpty()) {
                throw LlmException("Hãy dán API Key Google Gemini trước khi tải danh sách Model.")
            }

            val baseUrl = config.effectiveBaseUrl().trimEnd('/')
            val request = Request.Builder()
                .url("$baseUrl/models?pageSize=100")
                .addHeader("x-goog-api-key", apiKey)
                .get()
                .build()

            val response = try {
                httpClient.newCall(request).execute()
            } catch (e: IOException) {
                throw LlmException("Không thể kết nối tới Google Gemini để tải danh sách Model.", e)
            }

            response.use { res ->
                val rawBody = res.body?.string().orEmpty()
                if (!res.isSuccessful) {
                    throw LlmException(formatApiError(res.code, rawBody))
                }
                val models = parseAvailableModelsJson(rawBody)
                if (models.isEmpty()) {
                    throw LlmException("Không tìm thấy model generateContent nào khả dụng cho API Key này.")
                }
                models
            }
        }
    }

    private fun executeRequest(request: Request, modelId: String): String {
        val response = try {
            httpClient.newCall(request).execute()
        } catch (e: IOException) {
            throw LlmException("Không thể kết nối tới Google Gemini. Hãy kiểm tra mạng Internet.", e)
        }

        response.use { res ->
            val rawBody = res.body?.string().orEmpty()
            if (!res.isSuccessful) {
                throw GeminiHttpException(res.code, formatApiError(res.code, rawBody, modelId))
            }

            return parseCandidateText(rawBody)
                ?: throw LlmException("Gemini không trả về nội dung văn bản (có thể bị lọc an toàn hoặc rỗng).")
        }
    }

    private fun parseCandidateText(rawBody: String): String? {
        return runCatching {
            val root = json.parseToJsonElement(rawBody).jsonObject
            val candidates = root["candidates"]?.jsonArray ?: return null
            val first = candidates.firstOrNull()?.jsonObject ?: return null
            val parts = first["content"]?.jsonObject?.get("parts")?.jsonArray ?: return null
            val combined = parts.mapNotNull { it.jsonObject["text"]?.jsonPrimitive?.contentOrNull }
                .joinToString("\n")
                .trim()
            combined.takeIf { it.isNotEmpty() }
        }.getOrNull()
    }

    private fun formatApiError(
        code: Int,
        rawBody: String,
        modelId: String = config.effectiveModel()
    ): String {
        val serverMsg = runCatching {
            json.parseToJsonElement(rawBody).jsonObject["error"]
                ?.jsonObject?.get("message")?.jsonPrimitive?.contentOrNull
        }.getOrNull()

        return when (code) {
            400 -> "Yêu cầu không hợp lệ (400): ${serverMsg ?: "Kiểm tra lại tên Model hoặc API Key."}"
            401, 403 -> "API Key Google Gemini không hợp lệ hoặc bị từ chối ($code)."
            404 -> "Không tìm thấy model '$modelId' (404). Model này có thể đã cũ — hãy bấm 'Tải danh sách Model từ API' hoặc thử 'gemini-3.5-flash-lite'."
            429 -> "Đã vượt giới hạn gọi miễn phí / quota của Gemini (429). Vui lòng thử lại sau ít phút hoặc chuyển sang Groq."
            503 -> "Máy chủ Google Gemini ($modelId) đang quá tải tạm thời (503 High Demand). Hãy thử lại sau vài giây hoặc chuyển sang hãng AI khác (VD: Groq)."
            else -> "Lỗi Google Gemini (HTTP $code): ${serverMsg ?: rawBody.take(180)}"
        }
    }

    private class GeminiHttpException(val code: Int, message: String) : Exception(message)

    companion object {
        private val parserJson = Json { ignoreUnknownKeys = true }
        private val excludedSubstrings = listOf(
            "embedding", "aqa", "imagen", "veo", "tts", "-image", "live", "audio", "robotics", "computer-use"
        )
        private val fallbackCandidates = listOf(
            "gemini-3.5-flash-lite",
            "gemini-3.6-flash",
            "gemini-3.8-flash"
        )

        fun fallbackModelsFor(primaryModel: String): List<String> {
            val clean = primaryModel.trim()
            return fallbackCandidates.filterNot { it.equals(clean, ignoreCase = true) }
        }

        fun parseAvailableModelsJson(rawBody: String): List<String> {
            return runCatching {
                val root = parserJson.parseToJsonElement(rawBody).jsonObject
                val modelsArray = root["models"]?.jsonArray ?: return emptyList()
                val extracted = modelsArray.mapNotNull { elem ->
                    val obj = elem.jsonObject
                    val methods = obj["supportedGenerationMethods"]?.jsonArray
                        ?.mapNotNull { it.jsonPrimitive.contentOrNull }
                        .orEmpty()
                    if ("generateContent" !in methods) return@mapNotNull null

                    val rawName = obj["name"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
                    val cleanId = rawName.removePrefix("models/")
                    if (cleanId.isEmpty()) return@mapNotNull null

                    val lower = cleanId.lowercase()
                    if (!lower.startsWith("gemini-")) return@mapNotNull null
                    if (excludedSubstrings.any { it in lower }) return@mapNotNull null
                    cleanId
                }.distinct()

                extracted.sortedWith(
                    compareByDescending<String> { modelRank(it) }.thenBy { it }
                )
            }.getOrDefault(emptyList())
        }

        private fun modelRank(id: String): Int {
            val lower = id.lowercase()
            return when {
                lower.startsWith("gemini-4") -> 400
                lower.startsWith("gemini-3.8") -> 380
                lower.startsWith("gemini-3.6") -> 360
                lower.startsWith("gemini-3.5-flash-lite") -> 355
                lower.startsWith("gemini-3.5") -> 350
                lower.startsWith("gemini-3") -> 300
                lower.startsWith("gemini-2.5") -> 200
                else -> 100
            }
        }
    }
}
