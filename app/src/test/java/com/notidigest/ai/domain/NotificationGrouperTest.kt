package com.notidigest.ai.domain

import com.notidigest.ai.data.db.NotificationEntity
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.ZoneId
import java.time.ZonedDateTime

class NotificationGrouperTest {

    private val vnZone: ZoneId = ZoneId.of("Asia/Ho_Chi_Minh")

    @Test
    fun `groups multiple same-minute messages from same conversation in chronological order`() {
        val base0729 = ZonedDateTime.of(2026, 12, 13, 7, 29, 5, 0, vnZone).toInstant().toEpochMilli()
        val m1 = NotificationEntity(
            id = 1L,
            packageName = "com.zing.zalo",
            appName = "Zalo",
            senderOrTitle = "Cục Shit Yêu ❤️❤️❤️",
            content = "Tại Hem nó thấy thông báo",
            timestamp = base0729,
            dateKey = "2026-12-13",
            contentHash = "h1"
        )
        val m2 = m1.copy(id = 2L, content = "Nó tưởng ai đột nhập", timestamp = base0729 + 5_000L, contentHash = "h2")
        val m3 = m1.copy(id = 3L, content = "[Photo]", timestamp = base0729 + 12_000L, contentHash = "h3")
        val m4 = m1.copy(id = 4L, content = "Nó dị nè", timestamp = base0729 + 20_000L, contentHash = "h4")

        // Đầu vào từ DAO là mới nhất trước (m4 -> m1)
        val groups = NotificationGrouper.groupBySameMinute(listOf(m4, m3, m2, m1), vnZone)
        assertEquals(1, groups.size)
        val g = groups.first()
        assertEquals(4, g.items.size)
        assertEquals(
            listOf("Tại Hem nó thấy thông báo", "Nó tưởng ai đột nhập", "[Photo]", "Nó dị nè"),
            g.combinedLines
        )
        assertEquals(4L, g.latestItem.id)
    }

    @Test
    fun `keeps messages from different minutes or different senders in separate cards`() {
        val t0728 = ZonedDateTime.of(2026, 12, 13, 7, 28, 50, 0, vnZone).toInstant().toEpochMilli()
        val t0729 = ZonedDateTime.of(2026, 12, 13, 7, 29, 10, 0, vnZone).toInstant().toEpochMilli()

        val msg0728 = NotificationEntity(
            id = 1L,
            packageName = "com.zing.zalo",
            appName = "Zalo",
            senderOrTitle = "Chí Hải",
            content = "Tin phút 07:28",
            timestamp = t0728,
            dateKey = "2026-12-13",
            contentHash = "h1"
        )
        val msg0729 = msg0728.copy(id = 2L, content = "Tin phút 07:29", timestamp = t0729, contentHash = "h2")
        val otherSender = msg0729.copy(id = 3L, senderOrTitle = "Sếp Minh", content = "Họp nhé", contentHash = "h3")

        val groups = NotificationGrouper.groupBySameMinute(listOf(otherSender, msg0729, msg0728), vnZone)
        assertEquals(3, groups.size)
    }

    @Test
    fun `grouped card inherits highest highlight priority and color within the minute`() {
        val t0900 = ZonedDateTime.of(2026, 12, 13, 9, 0, 10, 0, vnZone).toInstant().toEpochMilli()
        val normal = NotificationEntity(
            id = 10L,
            packageName = "com.zing.zalo",
            appName = "Zalo",
            senderOrTitle = "Nhóm Dự Án",
            content = "Chào cả nhà",
            timestamp = t0900,
            dateKey = "2026-12-13",
            importanceLevel = 0,
            contentHash = "n1"
        )
        val urgent = normal.copy(
            id = 11L,
            content = "Deadline gấp 14h hôm nay",
            timestamp = t0900 + 8_000L,
            importanceLevel = 5,
            matchedRuleName = "Công việc",
            matchedRuleColorHex = "#EF4444",
            contentHash = "n2"
        )

        val groups = NotificationGrouper.groupBySameMinute(listOf(urgent, normal), vnZone)
        assertEquals(1, groups.size)
        assertEquals(5, groups.first().highestImportanceLevel)
        assertEquals("Công việc", groups.first().matchedRuleName)
        assertEquals("#EF4444", groups.first().matchedRuleColorHex)
    }
}
