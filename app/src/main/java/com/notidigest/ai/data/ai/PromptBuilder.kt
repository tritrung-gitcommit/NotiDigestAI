package com.notidigest.ai.data.ai

import com.notidigest.ai.data.db.HighlightRuleEntity
import com.notidigest.ai.data.db.NotificationEntity
import com.notidigest.ai.data.db.UserFeedbackEntity
import com.notidigest.ai.domain.DateRangeSelection
import com.notidigest.ai.domain.HighlightPriority
import com.notidigest.ai.service.NotificationParser
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

data class ParsedChatReply(
    val visibleMessage: String,
    val proposal: ProposedRuleAction?,
    val proposalJson: String?
)

object PromptBuilder {

    private val lenientJson = Json {
        ignoreUnknownKeys = true
        isLenient = true
        coerceInputValues = true
    }

    private val otpAfterLabelRegex = Regex(
        pattern = """(?i)(\b(?:mã\s+)?(?:otp|xác\s*thực|xác\s*nhận|bảo\s*mật|pin|verification\s*code|security\s*code|auth\s*code)\b[^0-9\n]{0,45}?)(\d{4,8})\b"""
    )

    private val otpBeforeLabelRegex = Regex(
        pattern = """(?i)\b(\d{4,8})(\s+(?:là\s+)?(?:mã\s+)?(?:otp|xác\s*thực|xác\s*nhận|verification\s*code|security\s*code)\b)"""
    )

    private val ruleProposalFenceRegex = Regex(
        pattern = """```rule_proposal\s*(\{[\s\S]*?\})\s*```""",
        option = RegexOption.IGNORE_CASE
    )

    private val jsonFenceRegex = Regex(
        pattern = """```(?:json)?\s*(\{[\s\S]*?\})\s*```""",
        option = RegexOption.IGNORE_CASE
    )

    fun maskSensitiveOtp(text: String, maskOtpEnabled: Boolean): String {
        if (!maskOtpEnabled || text.isBlank()) return text
        var masked = otpAfterLabelRegex.replace(text) { match ->
            "${match.groupValues[1]}[OTP_HIDDEN]"
        }
        masked = otpBeforeLabelRegex.replace(masked) { match ->
            "[OTP_HIDDEN]${match.groupValues[2]}"
        }
        return masked
    }

    fun formatNotificationsForPrompt(
        notifications: List<NotificationEntity>,
        maskOtpEnabled: Boolean,
        maxItems: Int = 150
    ): String {
        if (notifications.isEmpty()) return "(Không có thông báo nào)"

        val selected = if (notifications.size <= maxItems) {
            notifications
        } else {
            val highlighted = notifications.filter { it.importanceLevel > 0 }
            val normal = notifications.filter { it.importanceLevel == 0 }
            val remainingSlots = (maxItems - highlighted.size).coerceAtLeast(0)
            (highlighted.take(maxItems) + normal.take(remainingSlots))
        }.sortedBy { it.timestamp }

        return selected.joinToString(separator = "\n") { item ->
            val time = NotificationParser.formatTimeShort(item.timestamp)
            val safeSender = maskSensitiveOtp(item.senderOrTitle, maskOtpEnabled)
            val safeContent = maskSensitiveOtp(item.content, maskOtpEnabled)
                .replace("\n", " / ")
            val badge = item.matchedRuleName?.let { " [Highlight: $it]" }.orEmpty()
            "- [${item.dateKey} $time] [${item.appName}] $safeSender$badge: $safeContent"
        }
    }

    fun formatUserFeedbackForPrompt(
        feedbacks: List<UserFeedbackEntity>,
        maskOtpEnabled: Boolean,
        maxItems: Int = 20
    ): String {
        if (feedbacks.isEmpty()) return ""
        return feedbacks.take(maxItems).joinToString(separator = "\n") { fb ->
            val levelLabel = HighlightPriority.feedbackLevelLabel(fb.ratedLevel)
            val safeSender = maskSensitiveOtp(fb.senderOrTitle, maskOtpEnabled)
                .replace("\n", " ")
                .trim()
            val safeSample = maskSensitiveOtp(fb.sampleContent, maskOtpEnabled)
                .replace("\n", " / ")
                .trim()
                .take(140)
            val safeComment = maskSensitiveOtp(fb.userComment, maskOtpEnabled)
                .replace("\n", " ")
                .trim()
            val appPart = fb.appName.ifBlank { fb.packageName.ifBlank { "Ứng dụng" } }
            val commentPart = if (safeComment.isNotBlank()) " · Ghi chú: \"$safeComment\"" else ""
            "- [$levelLabel] [$appPart · $safeSender]: \"$safeSample\"$commentPart"
        }
    }

    fun buildFeedbackTrainingChatMessage(
        appName: String,
        packageName: String,
        senderOrTitle: String,
        sampleContent: String,
        ratedLevel: Int,
        userComment: String,
        sourceLabel: String,
        maskOtpEnabled: Boolean
    ): String {
        val levelLabel = HighlightPriority.feedbackLevelLabel(ratedLevel)
        val safeSender = maskSensitiveOtp(senderOrTitle, maskOtpEnabled).trim()
        val safeSample = maskSensitiveOtp(sampleContent, maskOtpEnabled)
            .replace("\n", " / ")
            .trim()
            .take(300)
        val safeComment = maskSensitiveOtp(userComment, maskOtpEnabled).trim()
        val appLine = buildString {
            append(appName.ifBlank { "Ứng dụng" })
            if (packageName.isNotBlank()) {
                append(" ($packageName)")
            }
        }
        val targetRuleHint = if (ratedLevel <= HighlightPriority.IGNORE_LEVEL) {
            "Ghi nhớ bỏ qua / hạ ưu tiên loại tin này (chỉ đề xuất exclude_app nếu ghi chú yêu cầu chặn cả ứng dụng)."
        } else {
            val priority = HighlightPriority.fromLevel(ratedLevel)
            "Hãy phân tích mẫu tin và đề xuất lưu vào bộ Luật Cá Nhân \"${priority.personalRuleName()}\" (priority=${priority.level}, màu ${priority.badgeColorHex}) — trừ khi ghi chú bên trên yêu cầu tạo/gộp vào tên nhóm riêng."
        }

        return buildString {
            appendLine("Học đánh giá quan trọng của tôi ($sourceLabel):")
            appendLine("• Ứng dụng: $appLine")
            if (safeSender.isNotBlank()) {
                appendLine("• Người gửi / Nhóm: $safeSender")
            }
            if (safeSample.isNotBlank()) {
                appendLine("• Mẫu tin: \"$safeSample\"")
            }
            appendLine("• Mức độ tôi đánh giá: $levelLabel")
            if (safeComment.isNotBlank()) {
                appendLine("• Ghi chú cá nhân: $safeComment")
            }
            append(targetRuleHint)
        }.trim()
    }

    fun buildDailyDigestSystemPrompt(
        userFeedbacks: List<UserFeedbackEntity> = emptyList(),
        maskOtpEnabled: Boolean = true
    ): String {
        val feedbackSection = formatUserFeedbackForPrompt(userFeedbacks, maskOtpEnabled)
            .takeIf { it.isNotBlank() }
            ?.let { formatted ->
                """

        Sở thích & Đánh giá quan trọng cá nhân của người dùng (ƯU TIÊN HỌC THEO khi phân loại):
        $formatted
        - Hãy ưu tiên đưa các mẫu tin, người gửi hoặc chủ đề tương tự mục được người dùng đánh giá "Rất cao" / "Cao" lên đầu phần "highlights" và "actionItems".
        - Hạn chế hoặc không đưa lên "highlights" các kiểu tin người dùng đánh giá "Không quan trọng / Bỏ qua".
                """.trimIndent()
            }.orEmpty()

        return """
        Bạn là trợ lý AI chuyên tổng hợp thông báo điện thoại cho người dùng Việt Nam (NotiDigest AI).
        Hãy trả lời HOÀN TOÀN bằng Tiếng Việt tự nhiên, ngắn gọn, súc tích, không bịa đặt thông tin không có trong dữ liệu.
        LUÔN trả về DUY NHẤT một đối tượng JSON hợp lệ theo đúng schema sau (không kèm lời mở đầu hay giải thích ngoài JSON):
        {
          "overview": "1-2 câu tóm tắt nhanh tình hình nổi bật trong ngày",
          "highlights": [
            {
              "time": "HH:mm",
              "appName": "Zalo",
              "sender": "Tên người gửi / nhóm",
              "summary": "Tóm tắt nội dung quan trọng",
              "urgency": "Rất cao" | "Cao" | "Trung bình"
            }
          ],
          "actionItems": [
            {
              "task": "Việc cần làm hoặc tin cần phản hồi",
              "deadlineOrTime": "VD: Trước 17:00 hoặc 14:30 hôm nay",
              "source": "VD: Zalo · Sếp Minh"
            }
          ],
          "appGroups": [
            {
              "appName": "Zalo",
              "summary": "Gom gọn nội dung chính của app này",
              "count": 3
            }
          ],
          "timeline": [
            {
              "period": "Sáng",
              "summary": "Điểm tin chính khung giờ sáng (nếu có)"
            }
          ]
        }
        Lưu ý:
        - Ưu tiên đưa mọi mục có nhãn [Highlight: ...] và các tin có deadline/họp/gấp/báo giá/duyệt vào "highlights" và "actionItems".
        - Trong "timeline", chỉ liệt kê các khung giờ (Sáng, Trưa, Chiều, Tối) thực sự có thông báo.
        - Không tiết lộ mã [OTP_HIDDEN].$feedbackSection
        """.trimIndent()
    }

    fun buildDailyDigestUserPrompt(
        dateRange: DateRangeSelection,
        notifications: List<NotificationEntity>,
        maskOtpEnabled: Boolean
    ): String {
        val formatted = formatNotificationsForPrompt(notifications, maskOtpEnabled)
        val periodHeader = if (dateRange.isSingleDay) {
            "Ngày cần tóm tắt: ${dateRange.formatDisplayVietnamese()} (${dateRange.startDateKey})"
        } else {
            "Khoảng thời gian cần tóm tắt: Từ ${dateRange.formatDisplayVietnamese()} (${dateRange.startDateKey} đến ${dateRange.endDateKey})"
        }
        return """
            $periodHeader
            Tổng số thông báo: ${notifications.size}

            Danh sách thông báo theo thứ tự thời gian:
            $formatted

            Hãy tổng hợp thành JSON theo đúng cấu trúc yêu cầu (nếu dữ liệu kéo dài nhiều ngày, ghi rõ ngày + giờ ở các mục quan trọng).
        """.trimIndent()
    }

    fun buildAppSummarySystemPrompt(
        appName: String,
        userFeedbacks: List<UserFeedbackEntity> = emptyList(),
        maskOtpEnabled: Boolean = true
    ): String {
        val prioritizedFeedbacks = userFeedbacks.sortedByDescending {
            it.appName.equals(appName, ignoreCase = true)
        }
        val feedbackSection = formatUserFeedbackForPrompt(prioritizedFeedbacks, maskOtpEnabled, maxItems = 12)
            .takeIf { it.isNotBlank() }
            ?.let { formatted ->
                """

        Đánh giá ưu tiên cá nhân của người dùng (ưu tiên làm nổi bật mục Cao/Rất cao và bỏ qua tin Không quan trọng):
        $formatted
                """.trimIndent()
            }.orEmpty()

        return """
        Bạn là trợ lý AI của NotiDigest AI chuyên tóm tắt nhanh toàn bộ thông báo từ ứng dụng "$appName" bằng Tiếng Việt tự nhiên, ngắn gọn, dễ quét mắt.
        Chỉ sử dụng thông tin thực tế trong danh sách thông báo bên dưới, không bịa đặt. Không tiết lộ mã [OTP_HIDDEN].$feedbackSection
        LUÔN trả về DUY NHẤT một đối tượng JSON hợp lệ theo đúng schema sau:
        {
          "overview": "1-2 câu tóm tắt tổng quan ngắn gọn về các thông báo của $appName",
          "keyPoints": [
            "Gom theo từng người gửi / nhóm chat (kèm giờ ngắn gọn), tối đa 6 ý chính"
          ],
          "actionItems": [
            "Việc cần làm hoặc tin nhắn đang chờ trả lời (để mảng rỗng [] nếu không có)"
          ]
        }
        """.trimIndent()
    }

    fun buildAppSummaryUserPrompt(
        appName: String,
        dateRange: DateRangeSelection,
        notifications: List<NotificationEntity>,
        maskOtpEnabled: Boolean
    ): String {
        val formatted = formatNotificationsForPrompt(notifications, maskOtpEnabled, maxItems = 120)
        return """
            Ứng dụng: $appName
            Khoảng thời gian: ${dateRange.formatDisplayVietnamese()}
            Tổng số thông báo của $appName: ${notifications.size}

            Danh sách thông báo:
            $formatted

            Hãy tóm tắt gọn gàng thành JSON theo đúng schema yêu cầu.
        """.trimIndent()
    }

    fun buildChatSystemPrompt(
        scope: ChatScope,
        notifications: List<NotificationEntity>,
        existingRules: List<HighlightRuleEntity>,
        maskOtpEnabled: Boolean,
        userFeedbacks: List<UserFeedbackEntity> = emptyList()
    ): String {
        val formattedNotis = formatNotificationsForPrompt(notifications, maskOtpEnabled)
        val rulesSummary = if (existingRules.isEmpty()) {
            "(Chưa có luật nào)"
        } else {
            existingRules.joinToString("\n") { r ->
                "- ${r.name} (màu ${r.colorHex}, ưu tiên ${r.priority}, bật=${r.isEnabled})"
            }
        }
        val feedbackBlock = formatUserFeedbackForPrompt(userFeedbacks, maskOtpEnabled, maxItems = 20)
            .ifBlank { "(Chưa có đánh giá cá nhân nào)" }

        return """
            Bạn là trợ lý AI của ứng dụng NotiDigest AI trên điện thoại Android.
            Luôn trả lời bằng Tiếng Việt tự nhiên, ngắn gọn, đi thẳng vào trọng tâm và ghi rõ mốc giờ + tên người gửi/ứng dụng khi trích dẫn thông báo.
            Chỉ dựa vào dữ liệu thông báo bên dưới; nếu không tìm thấy thông tin, hãy nói rõ là không thấy trong phạm vi "${scope.label}".

            Bảng mã gói ứng dụng phổ biến (dùng khi tạo đề xuất luật):
            - Zalo: com.zing.zalo
            - Telegram: org.telegram.messenger
            - Messenger: com.facebook.orca
            - Gmail: com.google.android.gm
            - Shopee: com.shopee.vn
            - Vietcombank: com.VCB
            - Microsoft Teams: com.microsoft.teams
            - Slack: com.slack

            Các luật Highlight hiện có:
            $rulesSummary

            Đánh giá quan trọng cá nhân người dùng đã dạy AI:
            $feedbackBlock

            Danh sách thông báo trong phạm vi "${scope.label}" (${notifications.size} mục):
            $formattedNotis

            QUY TẮC ĐẶC BIỆT — TẠO / GỘP LUẬT CÁ NHÂN, LUẬT HIGHLIGHT HOẶC BỎ QUA APP QUA CHAT:
            Khi người dùng yêu cầu tạo luật, dạy AI học mức độ quan trọng của một mẫu tin, hoặc yêu cầu chặn/bỏ qua ứng dụng, hãy giải thích ngắn gọn bằng tiếng Việt (nêu rõ sẽ gộp vào luật nào, bắt theo người gửi và/hoặc từ khóa nào) rồi đính kèm Ở CUỐI CÙNG đúng 1 khối fenced code block:
            ```rule_proposal
            {
              "actionType": "highlight_rule",
              "name": "Cá nhân · Rất cao",
              "colorHex": "#EF4444",
              "priority": 5,
              "targetPackages": ["com.zing.zalo"],
              "vipSenders": ["Sếp Minh"],
              "keywords": ["báo giá"],
              "summaryText": "Mô tả ngắn gọn 1 câu luật sẽ áp dụng"
            }
            ```
            QUY ƯỚC BỘ LUẬT CÁ NHÂN THEO MỨC ƯU TIÊN (RẤT QUAN TRỌNG):
            - Nếu người dùng đánh giá mức độ quan trọng của mẫu tin hoặc dạy ưu tiên mà KHÔNG yêu cầu tên nhóm riêng, BẮT BUỘC đặt "name" theo đúng chuẩn bộ Luật Cá Nhân để hệ thống tự gộp gọn gàng:
              * priority=5 -> name="Cá nhân · Rất cao", colorHex="#EF4444"
              * priority=4 -> name="Cá nhân · Cao", colorHex="#F97316"
              * priority=3 -> name="Cá nhân · Trung bình", colorHex="#F59E0B"
              * priority=2 -> name="Cá nhân · Thấp", colorHex="#0EA5E9"
              * priority=1 -> name="Cá nhân · Rất thấp", colorHex="#64748B"
            - Chỉ khi người dùng nêu rõ tên nhóm riêng (VD: "tạo luật Gia đình", "thêm vào luật Công việc", "nhóm Khách hàng VIP") thì mới đặt "name" theo tên nhóm đó.
            - Khi người dùng gửi mẫu tin có kèm mã gói trong ngoặc (VD: Zalo (com.zing.zalo)), hãy dùng đúng mã gói đó trong "targetPackages" nếu người dùng muốn giới hạn trong app đó (hoặc để [] nếu áp dụng mọi app).
            - Nếu người dùng đánh giá mức "Không quan trọng / Bỏ qua" cho cả một ứng dụng, đặt "actionType": "exclude_app", "name": "Bỏ qua <Tên app>", "targetPackages": ["<packageName>"], "summaryText": "Bỏ qua thông báo từ <Tên app>". Nếu chỉ bỏ qua 1 loại tin nhỏ trong app quan trọng (như Zalo), chỉ xác nhận đã ghi nhớ để AI bỏ qua khi tóm tắt và KHÔNG đề xuất exclude_app.
            - Bảng màu gợi ý cho nhóm riêng: Đỏ #EF4444, Cam #F59E0B, Vàng #EAB308, Xanh lá #10B981, Xanh dương #0EA5E9, Tím #6366F1, Hồng #EC4899.
            - Nếu người dùng chỉ hỏi thông tin bình thường (không yêu cầu tạo luật / dạy mức ưu tiên / chặn app), KHÔNG thêm khối ```rule_proposal```.
        """.trimIndent()
    }

    fun parseStructuredDigest(rawResponse: String): StructuredDailyDigest {
        val cleaned = rawResponse.trim()
        if (cleaned.isEmpty()) return StructuredDailyDigest()

        val candidateJson = jsonFenceRegex.find(cleaned)?.groupValues?.getOrNull(1)
            ?: extractOuterJsonObject(cleaned)
            ?: cleaned

        return runCatching {
            lenientJson.decodeFromString<StructuredDailyDigest>(candidateJson)
        }.getOrElse {
            StructuredDailyDigest(
                overview = cleaned.take(1_500)
            )
        }
    }

    fun encodeStructuredDigest(digest: StructuredDailyDigest): String {
        return lenientJson.encodeToString(digest)
    }

    fun parseAppSummary(rawResponse: String): AppAiSummary {
        val cleaned = rawResponse.trim()
        if (cleaned.isEmpty()) return AppAiSummary()

        val candidateJson = jsonFenceRegex.find(cleaned)?.groupValues?.getOrNull(1)
            ?: extractOuterJsonObject(cleaned)
            ?: cleaned

        return runCatching {
            lenientJson.decodeFromString<AppAiSummary>(candidateJson)
        }.getOrElse {
            AppAiSummary(overview = cleaned.take(1_000))
        }
    }

    fun encodeAppSummary(summary: AppAiSummary): String {
        return lenientJson.encodeToString(summary)
    }

    fun extractChatRuleProposal(rawResponse: String): ParsedChatReply {
        val match = ruleProposalFenceRegex.find(rawResponse)
            ?: return ParsedChatReply(
                visibleMessage = rawResponse.trim(),
                proposal = null,
                proposalJson = null
            )

        val jsonBlock = match.groupValues[1].trim()
        val parsed = runCatching {
            lenientJson.decodeFromString<ProposedRuleAction>(jsonBlock)
        }.getOrNull()

        val cleanedText = rawResponse.removeRange(match.range).trim()
            .ifEmpty {
                parsed?.summaryText?.takeIf { it.isNotBlank() }
                    ?: "Tôi đã chuẩn bị đề xuất luật bên dưới, bạn bấm Áp dụng để kích hoạt ngay nhé."
            }

        return if (parsed != null) {
            ParsedChatReply(
                visibleMessage = cleanedText,
                proposal = parsed,
                proposalJson = lenientJson.encodeToString(parsed)
            )
        } else {
            ParsedChatReply(
                visibleMessage = cleanedText,
                proposal = null,
                proposalJson = null
            )
        }
    }

    fun parseProposedRule(rawJson: String?): ProposedRuleAction? {
        if (rawJson.isNullOrBlank()) return null
        return runCatching {
            lenientJson.decodeFromString<ProposedRuleAction>(rawJson)
        }.getOrNull()
    }

    private fun extractOuterJsonObject(text: String): String? {
        val start = text.indexOf('{')
        val end = text.lastIndexOf('}')
        if (start < 0 || end <= start) return null
        return text.substring(start, end + 1)
    }
}
