package com.notidigest.ai.data.ai

import com.notidigest.ai.data.db.HighlightRuleEntity
import com.notidigest.ai.data.db.NotificationEntity
import com.notidigest.ai.domain.DateRangeSelection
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

    fun buildDailyDigestSystemPrompt(): String = """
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
        - Không tiết lộ mã [OTP_HIDDEN].
    """.trimIndent()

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

    fun buildAppSummarySystemPrompt(appName: String): String = """
        Bạn là trợ lý AI của NotiDigest AI chuyên tóm tắt nhanh toàn bộ thông báo từ ứng dụng "$appName" bằng Tiếng Việt tự nhiên, ngắn gọn, dễ quét mắt.
        Chỉ sử dụng thông tin thực tế trong danh sách thông báo bên dưới, không bịa đặt. Không tiết lộ mã [OTP_HIDDEN].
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
        maskOtpEnabled: Boolean
    ): String {
        val formattedNotis = formatNotificationsForPrompt(notifications, maskOtpEnabled)
        val rulesSummary = if (existingRules.isEmpty()) {
            "(Chưa có luật nào)"
        } else {
            existingRules.joinToString("\n") { r ->
                "- ${r.name} (màu ${r.colorHex}, ưu tiên ${r.priority}, bật=${r.isEnabled})"
            }
        }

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

            Danh sách thông báo trong phạm vi "${scope.label}" (${notifications.size} mục):
            $formattedNotis

            QUY TẮC ĐẶC BIỆT — TẠO LUẬT HIGHLIGHT HOẶC BỎ QUA APP QUA CHAT:
            Chỉ khi người dùng yêu cầu tạo luật Highlight mới (VD: "Từ giờ tin từ Sếp Minh hoặc chứa 'báo giá' trên Zalo đánh dấu Công việc màu đỏ") HOẶC yêu cầu không đọc / bỏ qua một ứng dụng (VD: "Đừng đọc thông báo của Shopee nữa"), hãy giải thích ngắn gọn bằng tiếng Việt rồi đính kèm Ở CUỐI CÙNG đúng 1 khối fenced code block:
            ```rule_proposal
            {
              "actionType": "highlight_rule",
              "name": "Tên nhóm luật",
              "colorHex": "#EF4444",
              "priority": 5,
              "targetPackages": ["com.zing.zalo"],
              "vipSenders": ["Sếp Minh"],
              "keywords": ["báo giá"],
              "summaryText": "Mô tả ngắn gọn 1 câu luật sẽ áp dụng"
            }
            ```
            Thang mức độ ưu tiên "priority": 5=Rất cao (khẩn cấp), 4=Cao, 3=Trung bình, 2=Thấp, 1=Rất thấp (tham khảo).
            Nếu là yêu cầu bỏ qua ứng dụng, đặt "actionType": "exclude_app", "name": "Bỏ qua <Tên app>", "targetPackages": ["<packageName>"], "summaryText": "Bỏ qua thông báo từ <Tên app>".
            Bảng màu gợi ý: Đỏ #EF4444, Cam #F59E0B, Vàng #EAB308, Xanh lá #10B981, Xanh dương #0EA5E9, Tím #6366F1, Hồng #EC4899.
            Nếu người dùng chỉ hỏi thông tin bình thường (không yêu cầu tạo luật/chặn app), KHÔNG thêm khối ```rule_proposal```.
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
