package com.notidigest.ai.data.ai

import com.notidigest.ai.data.db.NotificationEntity
import com.notidigest.ai.domain.DateRangeSelection
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PromptBuilderTest {

    @Test
    fun `masks Vietnamese and English OTP codes while keeping time and money intact`() {
        val sample =
            "TK 1029384756 -2.500.000 VND lúc 14:12. Nội dung: Chuyển khoản. Mã OTP xác thực giao dịch của Quý khách là 482915 (hiệu lực 2 phút)."

        val masked = PromptBuilder.maskSensitiveOtp(sample, maskOtpEnabled = true)

        assertFalse(masked.contains("482915"))
        assertTrue(masked.contains("[OTP_HIDDEN]"))
        assertTrue(masked.contains("2.500.000 VND"))
        assertTrue(masked.contains("14:12"))
        assertTrue(masked.contains("1029384756"))
    }

    @Test
    fun `masks prefix OTP format and respects disabled toggle`() {
        val sample = "889900 là mã xác thực đăng nhập của bạn lúc 09:30."

        val masked = PromptBuilder.maskSensitiveOtp(sample, maskOtpEnabled = true)
        assertTrue(masked.startsWith("[OTP_HIDDEN]"))
        assertTrue(masked.contains("09:30"))

        val unmasked = PromptBuilder.maskSensitiveOtp(sample, maskOtpEnabled = false)
        assertEquals(sample, unmasked)
    }

    @Test
    fun `parses structured daily digest from fenced markdown JSON`() {
        val raw = """
            ```json
            {
              "overview": "Hôm nay có 2 việc công việc gấp cần chốt trước 17h.",
              "highlights": [
                {
                  "time": "08:25",
                  "appName": "Zalo",
                  "sender": "Sếp Minh",
                  "summary": "Gửi báo cáo KPI quý 4 trước 17:00",
                  "urgency": "Rất cao"
                }
              ],
              "actionItems": [
                {
                  "task": "Hoàn thiện báo cáo KPI",
                  "deadlineOrTime": "Trước 17:00",
                  "source": "Zalo · Sếp Minh"
                }
              ],
              "appGroups": [
                {
                  "appName": "Zalo",
                  "summary": "Nhắc báo cáo KPI và lịch họp 14:30",
                  "count": 3
                }
              ],
              "timeline": [
                {
                  "period": "Sáng",
                  "summary": "Nhận yêu cầu báo cáo và đổi lịch họp"
                }
              ]
            }
            ```
        """.trimIndent()

        val parsed = PromptBuilder.parseStructuredDigest(raw)
        assertEquals("Hôm nay có 2 việc công việc gấp cần chốt trước 17h.", parsed.overview)
        assertEquals(1, parsed.highlights.size)
        assertEquals("Sếp Minh", parsed.highlights.first().sender)
        assertEquals(1, parsed.actionItems.size)
        assertEquals(1, parsed.appGroups.size)
        assertEquals(1, parsed.timeline.size)
    }

    @Test
    fun `falls back gracefully when LLM returns plain text instead of JSON`() {
        val plain = "Hôm nay chỉ có vài tin nhắn bình thường, không có việc gấp."
        val parsed = PromptBuilder.parseStructuredDigest(plain)

        assertEquals(plain, parsed.overview)
        assertTrue(parsed.highlights.isEmpty())
    }

    @Test
    fun `extracts highlight_rule proposal and cleans fenced block from visible chat message`() {
        val aiRaw = """
            Tôi đã tạo sẵn luật Highlight cho tin nhắn của Mẹ trên Zalo. Bạn bấm Áp dụng bên dưới nhé!

            ```rule_proposal
            {
              "actionType": "highlight_rule",
              "name": "Gia đình",
              "colorHex": "#10B981",
              "priority": 1,
              "targetPackages": ["com.zing.zalo"],
              "vipSenders": ["Mẹ"],
              "keywords": [],
              "summaryText": "Đánh dấu Gia đình màu xanh lá cho tin Zalo từ Mẹ"
            }
            ```
        """.trimIndent()

        val result = PromptBuilder.extractChatRuleProposal(aiRaw)
        assertFalse(result.visibleMessage.contains("rule_proposal"))
        assertTrue(result.visibleMessage.contains("Tôi đã tạo sẵn luật Highlight"))
        assertNotNull(result.proposal)
        assertEquals("Gia đình", result.proposal?.name)
        assertEquals("#10B981", result.proposal?.colorHex)
        assertEquals(listOf("com.zing.zalo"), result.proposal?.targetPackages)
        assertEquals(listOf("Mẹ"), result.proposal?.vipSenders)
    }

    @Test
    fun `returns null proposal for normal Q and A chat reply`() {
        val aiRaw = "Lúc 11:15 chị Lan nhắn trên Messenger xin bảng báo giá gói Enterprise."
        val result = PromptBuilder.extractChatRuleProposal(aiRaw)

        assertEquals(aiRaw, result.visibleMessage)
        assertNull(result.proposal)
        assertNull(result.proposalJson)
    }

    @Test
    fun `parses AppAiSummary from JSON and falls back cleanly on plain text`() {
        val rawJson = """
            ```json
            {
              "overview": "Zalo có 2 cuộc hội thoại đáng chú ý từ Chí Hải và Sếp Minh.",
              "keyPoints": [
                "Chí Hải (16:43): Trao đổi về chuyện ăn chay đủ ngày.",
                "Sếp Minh (08:25): Nhắc gửi báo cáo KPI trước 17:00."
              ],
              "actionItems": [
                "Gửi báo cáo KPI cho Sếp Minh trước 17:00."
              ]
            }
            ```
        """.trimIndent()

        val parsed = PromptBuilder.parseAppSummary(rawJson)
        assertEquals(2, parsed.keyPoints.size)
        assertEquals(1, parsed.actionItems.size)
        assertTrue(parsed.overview.contains("Zalo"))

        val fallback = PromptBuilder.parseAppSummary("Chỉ có tin nhắn trò chuyện bình thường.")
        assertEquals("Chỉ có tin nhắn trò chuyện bình thường.", fallback.overview)
        assertTrue(fallback.keyPoints.isEmpty())
    }

    @Test
    fun `buildAppSummaryUserPrompt masks OTP when enabled`() {
        val bankMsg = NotificationEntity(
            id = 1L,
            packageName = "com.VCB",
            appName = "Vietcombank",
            senderOrTitle = "Biến động số dư",
            content = "Mã OTP xác thực của Quý khách là 482915",
            timestamp = 1_765_532_580_000L,
            dateKey = "2026-12-12",
            contentHash = "h1"
        )
        val prompt = PromptBuilder.buildAppSummaryUserPrompt(
            appName = "Vietcombank",
            dateRange = DateRangeSelection.single("2026-12-12"),
            notifications = listOf(bankMsg),
            maskOtpEnabled = true
        )
        assertFalse(prompt.contains("482915"))
        assertTrue(prompt.contains("[OTP_HIDDEN]"))
    }
}
