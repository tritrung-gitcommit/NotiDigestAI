package com.notidigest.ai.domain

import com.notidigest.ai.data.db.AppDatabase
import com.notidigest.ai.data.db.HighlightRuleEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class HighlightEngineTest {

    private val engine = HighlightEngine()

    @Test
    fun `matches Vietnamese keyword case-insensitively`() {
        val rules = listOf(AppDatabase.defaultWorkRule())

        val result = engine.evaluate(
            packageName = "com.facebook.orca",
            senderOrTitle = "Chị Lan",
            content = "Anh gửi lại BÁO GIÁ gói Enterprise giúp em nhé!",
            rules = rules
        )

        assertEquals(2, result.importanceLevel)
        assertEquals("Công việc", result.matchedRuleName)
        assertEquals("#EF4444", result.matchedRuleColorHex)
    }

    @Test
    fun `matches VIP sender even without keyword`() {
        val rules = listOf(AppDatabase.defaultWorkRule())

        val result = engine.evaluate(
            packageName = "com.zing.zalo",
            senderOrTitle = "Sếp Minh",
            content = "Chiều nay uống cà phê trao đổi nhanh nhé.",
            rules = rules
        )

        assertEquals(2, result.importanceLevel)
        assertEquals("Công việc", result.matchedRuleName)
    }

    @Test
    fun `respects targetPackages restriction`() {
        val zaloOnlyRule = HighlightRuleEntity(
            id = 10L,
            name = "Zalo Dự Án",
            colorHex = "#F59E0B",
            priority = 2,
            targetPackagesJson = """["com.zing.zalo"]""",
            vipSendersJson = "[]",
            keywordsJson = """["chốt đơn"]""",
            isEnabled = true
        )

        val telegramResult = engine.evaluate(
            packageName = "org.telegram.messenger",
            senderOrTitle = "Nhóm bán hàng",
            content = "Vừa chốt đơn 50 triệu",
            rules = listOf(zaloOnlyRule)
        )
        assertEquals(HighlightMatch.NONE, telegramResult)

        val zaloResult = engine.evaluate(
            packageName = "com.zing.zalo",
            senderOrTitle = "Nhóm bán hàng",
            content = "Vừa chốt đơn 50 triệu",
            rules = listOf(zaloOnlyRule)
        )
        assertEquals("Zalo Dự Án", zaloResult.matchedRuleName)
    }

    @Test
    fun `higher priority rule wins and disabled rules are ignored`() {
        val disabledTopRule = HighlightRuleEntity(
            id = 1L,
            name = "Đã tắt",
            colorHex = "#000000",
            priority = 2,
            keywordsJson = """["deadline"]""",
            isEnabled = false
        )
        val mediumRule = HighlightRuleEntity(
            id = 2L,
            name = "Đáng chú ý",
            colorHex = "#10B981",
            priority = 1,
            keywordsJson = """["deadline"]""",
            isEnabled = true
        )
        val highRule = HighlightRuleEntity(
            id = 3L,
            name = "Khẩn cấp",
            colorHex = "#EF4444",
            priority = 2,
            keywordsJson = """["deadline"]""",
            isEnabled = true
        )

        val result = engine.evaluate(
            packageName = "org.telegram.messenger",
            senderOrTitle = "Team",
            content = "Sắp tới deadline rồi",
            rules = listOf(disabledTopRule, mediumRule, highRule)
        )

        assertEquals(2, result.importanceLevel)
        assertEquals("Khẩn cấp", result.matchedRuleName)
        assertEquals("#EF4444", result.matchedRuleColorHex)
    }

    @Test
    fun `returns NONE for casual message`() {
        val rules = listOf(AppDatabase.defaultWorkRule())

        val result = engine.evaluate(
            packageName = "com.shopee.vn",
            senderOrTitle = "Flash Sale 12H",
            content = "Săn voucher freeship khung giờ vàng",
            rules = rules
        )

        assertEquals(0, result.importanceLevel)
        assertNull(result.matchedRuleName)
        assertNull(result.matchedRuleColorHex)
    }
}
