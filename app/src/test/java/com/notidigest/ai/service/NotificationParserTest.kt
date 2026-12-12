package com.notidigest.ai.service

import com.notidigest.ai.data.db.NotificationEntity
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

    @Test
    fun `formatMessagingLine omits redundant sender prefix in 1-on-1 Zalo chat but keeps it in group chat`() {
        assertEquals(
            "Đúng ùi. Đc mà",
            NotificationParser.formatMessagingLine(
                sender = "Chí Hải",
                body = "Đúng ùi. Đc mà",
                conversationTitle = null,
                rawTitle = "Chí Hải"
            )
        )
        assertEquals(
            "Sếp Minh: 14h30 họp nhé",
            NotificationParser.formatMessagingLine(
                sender = "Sếp Minh",
                body = "14h30 họp nhé",
                conversationTitle = "Nhóm Dự Án",
                rawTitle = "Nhóm Dự Án"
            )
        )
    }

    @Test
    fun `extractIncrementalNewLines returns only newly appended lines`() {
        val prev = "Đúng ùi. Đc mà\nĐủ ngày đc ùi kk"
        val incoming = "Đúng ùi. Đc mà\nĐủ ngày đc ùi kk\nĐợt con anh, a ăn chay 1 tháng."

        assertEquals(
            "Đợt con anh, a ăn chay 1 tháng.",
            NotificationParser.extractIncrementalNewLines(prev, incoming)
        )
        assertEquals(
            "",
            NotificationParser.extractIncrementalNewLines(prev, prev)
        )
    }

    @Test
    fun `findRedundantCumulativeDuplicateIds detects older stacked Zalo snapshots safely`() {
        val baseTime = 1_765_532_580_000L
        val msg1 = NotificationEntity(
            id = 1L,
            packageName = "com.zing.zalo",
            appName = "Zalo",
            senderOrTitle = "Chí Hải",
            content = "Chí Hải: Đúng ùi. Đc mà",
            timestamp = baseTime,
            dateKey = "2026-12-12",
            contentHash = "h1"
        )
        val msg2 = msg1.copy(
            id = 2L,
            content = "Chí Hải: Đúng ùi. Đc mà\nChí Hải: Đủ ngày đc ùi kk",
            timestamp = baseTime + 8_000L,
            contentHash = "h2"
        )
        val msg3 = msg1.copy(
            id = 3L,
            content = "Chí Hải: Đúng ùi. Đc mà\nChí Hải: Đủ ngày đc ùi kk\nChí Hải: Đợt con anh...",
            timestamp = baseTime + 15_000L,
            contentHash = "h3"
        )
        val hiddenZalo = NotificationEntity(
            id = 4L,
            packageName = "com.zing.zalo",
            appName = "Zalo",
            senderOrTitle = "Zalo",
            content = "You have new messages",
            timestamp = baseTime + 180_000L,
            dateKey = "2026-12-12",
            contentHash = "h4"
        )

        val redundant = NotificationParser.findRedundantCumulativeDuplicateIds(
            listOf(msg3, msg1, hiddenZalo, msg2)
        )
        assertEquals(listOf(1L, 2L), redundant)
    }

    @Test
    fun `stripRedundantTitlePrefix removes duplicated group or sender prefix while keeping hidden Zalo message`() {
        assertEquals(
            "Chí Hải: Dummy gắn R=0 ohm. Kết quả giống với missing R nha a @Nam Leader QC",
            NotificationParser.stripRedundantTitlePrefix(
                content = "Group: Anh Nam & PQC 💪: Chí Hải: Dummy gắn R=0 ohm. Kết quả giống với missing R nha a @Nam Leader QC",
                senderOrTitle = "Group: Anh Nam & PQC 💪"
            )
        )
        assertEquals(
            "Ngủ trễ đi",
            NotificationParser.stripRedundantTitlePrefix(
                content = "Cục Shit Yêu ❤️❤️❤️: Ngủ trễ đi",
                senderOrTitle = "Cục Shit Yêu ❤️❤️❤️"
            )
        )
        assertEquals(
            "You have new messages",
            NotificationParser.stripRedundantTitlePrefix(
                content = "You have new messages",
                senderOrTitle = "Zalo"
            )
        )
    }

    @Test
    fun `findRedundantCumulativeDuplicateIds removes exact same-minute and prefix-mismatched duplicates`() {
        val baseTime = 1_765_564_500_000L // 01:35
        val dupA = NotificationEntity(
            id = 10L,
            packageName = "com.zing.zalo",
            appName = "Zalo",
            senderOrTitle = "Group: Anh Nam & PQC 💪",
            content = "Group: Anh Nam & PQC 💪: Chí Hải: Dummy gắn R=0 ohm.",
            timestamp = baseTime,
            dateKey = "2026-12-13",
            contentHash = "h10"
        )
        val dupB = dupA.copy(
            id = 11L,
            content = "Chí Hải: Dummy gắn R=0 ohm.",
            timestamp = baseTime + 200L,
            contentHash = "h11"
        )
        val dupC = dupA.copy(
            id = 12L,
            timestamp = baseTime + 400L,
            contentHash = "h12"
        )

        val redundant = NotificationParser.findRedundantCumulativeDuplicateIds(listOf(dupA, dupB, dupC))
        assertEquals(listOf(10L, 11L), redundant)
    }

    @Test
    fun `extractIncrementalNewLines skips single line already present in previous message`() {
        val prev = "Chí Hải: Dummy gắn R=0 ohm.\nChí Hải: Đã test xong"
        assertEquals(
            "",
            NotificationParser.extractIncrementalNewLines(prev, "Chí Hải: Dummy gắn R=0 ohm.")
        )
    }
}
