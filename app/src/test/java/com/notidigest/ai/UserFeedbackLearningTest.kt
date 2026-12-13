package com.notidigest.ai

import com.notidigest.ai.data.ai.ChatScope
import com.notidigest.ai.data.ai.PromptBuilder
import com.notidigest.ai.data.db.UserFeedbackEntity
import com.notidigest.ai.domain.HighlightEngine
import com.notidigest.ai.domain.HighlightPriority
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class UserFeedbackLearningTest {

    @Test
    fun `personalRuleName and isPersonalRuleName follow 5-level naming convention`() {
        assertEquals("Cá nhân · Rất cao", HighlightPriority.VERY_HIGH.personalRuleName())
        assertEquals("Cá nhân · Cao", HighlightPriority.HIGH.personalRuleName())
        assertEquals("Cá nhân · Trung bình", HighlightPriority.MEDIUM.personalRuleName())
        assertEquals("Cá nhân · Thấp", HighlightPriority.LOW.personalRuleName())
        assertEquals("Cá nhân · Rất thấp", HighlightPriority.VERY_LOW.personalRuleName())

        assertTrue(HighlightPriority.isPersonalRuleName("Cá nhân · Rất cao"))
        assertTrue(HighlightPriority.isPersonalRuleName("  cá nhân · thấp "))
        assertFalse(HighlightPriority.isPersonalRuleName("Công việc"))
        assertFalse(HighlightPriority.isPersonalRuleName("Gia đình"))
    }

    @Test
    fun `mergeTokensDistinct and removeTokensCaseInsensitive handle Vietnamese tokens cleanly`() {
        val merged = HighlightEngine.mergeTokensDistinct(
            existing = listOf("Chí Hải", "missing ic"),
            incoming = listOf("chí hải", "QC-Group B", "MISSING IC", "  ")
        )
        assertEquals(listOf("Chí Hải", "missing ic", "QC-Group B"), merged)

        val remaining = HighlightEngine.removeTokensCaseInsensitive(
            existing = listOf("Chí Hải", "QC-Group B", "Auditor Ms Diễm"),
            toRemove = listOf("chí hải")
        )
        assertEquals(listOf("QC-Group B", "Auditor Ms Diễm"), remaining)
    }

    @Test
    fun `formatUserFeedbackForPrompt masks OTP and formats all levels`() {
        val feedbacks = listOf(
            UserFeedbackEntity(
                id = 1L,
                packageName = "com.zing.zalo",
                appName = "Zalo",
                senderOrTitle = "QC-Group B",
                sampleContent = "Lỗi missing IC cần check gấp mã xác thực 482910",
                ratedLevel = HighlightPriority.VERY_HIGH.level,
                userComment = "Nhóm kỹ thuật luôn ưu tiên cao nhất",
                sourceTab = "digest",
                createdAt = 2_000L
            ),
            UserFeedbackEntity(
                id = 2L,
                packageName = "com.shopee.vn",
                appName = "Shopee",
                senderOrTitle = "Flash Sale",
                sampleContent = "Giảm 50% hôm nay",
                ratedLevel = HighlightPriority.IGNORE_LEVEL,
                userComment = "Bỏ qua tin quảng cáo",
                sourceTab = "feed",
                createdAt = 1_000L
            )
        )

        val formatted = PromptBuilder.formatUserFeedbackForPrompt(
            feedbacks = feedbacks,
            maskOtpEnabled = true,
            maxItems = 10
        )

        assertTrue(formatted.contains("Rất cao (Khẩn cấp)"))
        assertTrue(formatted.contains("Không quan trọng / Bỏ qua"))
        assertTrue(formatted.contains("[OTP_HIDDEN]"))
        assertFalse(formatted.contains("482910"))
        assertTrue(formatted.contains("Nhóm kỹ thuật luôn ưu tiên cao nhất"))
    }

    @Test
    fun `buildFeedbackTrainingChatMessage suggests personal bucket and masks OTP`() {
        val prompt = PromptBuilder.buildFeedbackTrainingChatMessage(
            appName = "Zalo",
            packageName = "com.zing.zalo",
            senderOrTitle = "Trần Ngọc Phúc Hậu",
            sampleContent = "Nhờ xuống etest lắc lại, mã OTP 991122",
            ratedLevel = HighlightPriority.VERY_HIGH.level,
            userComment = "Luôn ưu tiên người gửi này",
            sourceLabel = "Tóm tắt AI",
            maskOtpEnabled = true
        )

        assertTrue(prompt.contains("Zalo (com.zing.zalo)"))
        assertTrue(prompt.contains("Cá nhân · Rất cao"))
        assertTrue(prompt.contains("priority=5"))
        assertTrue(prompt.contains("[OTP_HIDDEN]"))
        assertFalse(prompt.contains("991122"))
        assertTrue(prompt.contains("Luôn ưu tiên người gửi này"))
    }

    @Test
    fun `system prompts inject learned user feedback when available`() {
        val feedback = UserFeedbackEntity(
            id = 1L,
            packageName = "com.zing.zalo",
            appName = "Zalo",
            senderOrTitle = "Auditor Ms Diễm",
            sampleContent = "Lịch MINI LED VIOLATION SELF AUDIT",
            ratedLevel = HighlightPriority.VERY_HIGH.level,
            userComment = "Tin audit luôn cực kỳ quan trọng",
            sourceTab = "digest",
            createdAt = 5_000L
        )

        val digestSystem = PromptBuilder.buildDailyDigestSystemPrompt(listOf(feedback), maskOtpEnabled = true)
        assertTrue(digestSystem.contains("Auditor Ms Diễm"))
        assertTrue(digestSystem.contains("Tin audit luôn cực kỳ quan trọng"))

        val appSystem = PromptBuilder.buildAppSummarySystemPrompt("Zalo", listOf(feedback), maskOtpEnabled = true)
        assertTrue(appSystem.contains("Auditor Ms Diễm"))

        val chatSystem = PromptBuilder.buildChatSystemPrompt(
            scope = ChatScope.TODAY,
            notifications = emptyList(),
            existingRules = emptyList(),
            maskOtpEnabled = true,
            userFeedbacks = listOf(feedback)
        )
        assertTrue(chatSystem.contains("Auditor Ms Diễm"))
        assertTrue(chatSystem.contains("Cá nhân · Rất cao"))
        assertTrue(chatSystem.contains("Cá nhân · Trung bình"))
    }
}
