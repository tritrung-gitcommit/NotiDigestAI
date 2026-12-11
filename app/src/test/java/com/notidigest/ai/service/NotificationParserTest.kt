package com.notidigest.ai.service

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class NotificationParserTest {

    @Test
    fun `resolves known Vietnamese messaging apps`() {
        assertEquals("Zalo", NotificationParser.resolveKnownAppName("com.zing.zalo"))
        assertEquals("Telegram", NotificationParser.resolveKnownAppName("org.telegram.messenger"))
        assertEquals("Messenger", NotificationParser.resolveKnownAppName("com.facebook.orca"))
        assertEquals("Gmail", NotificationParser.resolveKnownAppName("com.google.android.gm"))
    }

    @Test
    fun `computes identical hash despite extra spaces and case`() {
        val hash1 = NotificationParser.computeContentHash(
            packageName = "com.zing.zalo",
            senderOrTitle = "  Sếp Minh  ",
            content = "Gửi báo cáo   KPI  hôm nay"
        )
        val hash2 = NotificationParser.computeContentHash(
            packageName = "com.zing.zalo",
            senderOrTitle = "sếp minh",
            content = "Gửi báo cáo KPI hôm nay\n"
        )
        val hash3 = NotificationParser.computeContentHash(
            packageName = "com.zing.zalo",
            senderOrTitle = "Sếp Minh",
            content = "Nội dung khác"
        )

        assertEquals(hash1, hash2)
        assertNotEquals(hash1, hash3)
    }

    @Test
    fun `ignores empty or aggregate group summary notifications`() {
        assertTrue(
            NotificationParser.shouldIgnoreGroupSummary(
                isGroupSummary = true,
                messagingContent = null,
                bigText = null,
                plainText = null
            )
        )
        assertTrue(
            NotificationParser.shouldIgnoreGroupSummary(
                isGroupSummary = true,
                messagingContent = null,
                bigText = null,
                plainText = "3 tin nhắn mới"
            )
        )
        assertFalse(
            NotificationParser.shouldIgnoreGroupSummary(
                isGroupSummary = true,
                messagingContent = "Sếp Minh: Nhớ họp lúc 14h30",
                bigText = null,
                plainText = null
            )
        )
        assertFalse(
            NotificationParser.shouldIgnoreGroupSummary(
                isGroupSummary = false,
                messagingContent = null,
                bigText = null,
                plainText = "3 tin nhắn mới"
            )
        )
    }

    @Test
    fun `combines conversation title and sender cleanly`() {
        assertEquals(
            "Nhóm Dự Án · Hùng",
            NotificationParser.combineSenderAndConversation("Nhóm Dự Án", "Hùng", "Zalo")
        )
        assertEquals(
            "Nhóm Dự Án",
            NotificationParser.combineSenderAndConversation("Nhóm Dự Án", "Nhóm Dự Án", "Zalo")
        )
        assertEquals(
            "Zalo",
            NotificationParser.combineSenderAndConversation(null, "", "Zalo")
        )
    }
}
