package com.notidigest.ai.domain

import com.notidigest.ai.data.db.AppDatabase
import com.notidigest.ai.data.db.HighlightRuleEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class HighlightRuleReEvaluationTest {

    private val engine = HighlightEngine()

    @Test
    fun `adding custom family rule re-evaluates normal Zalo message from Mom into Highlight`() {
        val workRule = AppDatabase.defaultWorkRule().copy(id = 1L)
        val before = engine.evaluate(
            packageName = "com.zing.zalo",
            senderOrTitle = "Mẹ",
            content = "Tối nay con có về ăn cơm không?",
            rules = listOf(workRule)
        )
        assertEquals(HighlightMatch.NONE, before)

        val familyRule = HighlightRuleEntity(
            id = 2L,
            name = "Gia đình",
            colorHex = "#10B981",
            priority = 1,
            targetPackagesJson = """["com.zing.zalo"]""",
            vipSendersJson = """["Mẹ"]""",
            keywordsJson = "[]",
            isEnabled = true
        )

        val after = engine.evaluate(
            packageName = "com.zing.zalo",
            senderOrTitle = "Mẹ",
            content = "Tối nay con có về ăn cơm không?",
            rules = listOf(workRule, familyRule)
        )
        assertEquals(1, after.importanceLevel)
        assertEquals("Gia đình", after.matchedRuleName)
        assertEquals("#10B981", after.matchedRuleColorHex)
    }

    @Test
    fun `disabling high priority rule falls back cleanly to secondary rule or NONE`() {
        val workRule = AppDatabase.defaultWorkRule().copy(id = 1L, isEnabled = false)
        val financeRule = HighlightRuleEntity(
            id = 2L,
            name = "Tài chính",
            colorHex = "#F59E0B",
            priority = 1,
            targetPackagesJson = "[]",
            vipSendersJson = "[]",
            keywordsJson = """["chuyển khoản"]""",
            isEnabled = true
        )

        val bankMatch = engine.evaluate(
            packageName = "com.VCB",
            senderOrTitle = "Vietcombank",
            content = "Chuyển khoản đặt cọc dịch vụ",
            rules = listOf(workRule, financeRule)
        )
        assertEquals("Tài chính", bankMatch.matchedRuleName)
        assertEquals("#F59E0B", bankMatch.matchedRuleColorHex)

        val meetingMatch = engine.evaluate(
            packageName = "com.zing.zalo",
            senderOrTitle = "Nhóm Dự Án",
            content = "Lịch họp gấp lúc 14h30",
            rules = listOf(workRule, financeRule)
        )
        assertEquals(0, meetingMatch.importanceLevel)
        assertNull(meetingMatch.matchedRuleName)
    }

    @Test
    fun `app-only rule highlights every message from target app`() {
        val slackAllRule = HighlightRuleEntity(
            id = 5L,
            name = "Toàn bộ Slack",
            colorHex = "#6366F1",
            priority = 2,
            targetPackagesJson = """["com.slack"]""",
            vipSendersJson = "[]",
            keywordsJson = "[]",
            isEnabled = true
        )

        val slackMatch = engine.evaluate(
            packageName = "com.slack",
            senderOrTitle = "general",
            content = "Chào buổi sáng mọi người",
            rules = listOf(slackAllRule)
        )
        assertEquals(2, slackMatch.importanceLevel)
        assertEquals("Toàn bộ Slack", slackMatch.matchedRuleName)

        val zaloMatch = engine.evaluate(
            packageName = "com.zing.zalo",
            senderOrTitle = "general",
            content = "Chào buổi sáng mọi người",
            rules = listOf(slackAllRule)
        )
        assertEquals(HighlightMatch.NONE, zaloMatch)
    }

    @Test
    fun `parseUserTokens splits delimiters and deduplicates Vietnamese terms`() {
        val tokens = HighlightEngine.parseUserTokens("  Báo giá, báo giá ; Deadline\n HỌP , họp  , ")
        assertEquals(listOf("Báo giá", "Deadline", "HỌP"), tokens)
    }
}
