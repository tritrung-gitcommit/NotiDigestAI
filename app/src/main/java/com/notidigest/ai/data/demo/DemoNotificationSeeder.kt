package com.notidigest.ai.data.demo

import com.notidigest.ai.data.db.AppDatabase
import com.notidigest.ai.data.db.NotificationEntity
import com.notidigest.ai.domain.HighlightEngine
import com.notidigest.ai.service.NotificationParser
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

class DemoNotificationSeeder(
    private val database: AppDatabase,
    private val highlightEngine: HighlightEngine
) {
    private data class DemoTemplate(
        val packageName: String,
        val appName: String,
        val senderOrTitle: String,
        val content: String,
        val hour: Int,
        val minute: Int
    )

    suspend fun seedTodayDemoNotifications(): Int {
        database.ensureDefaultRulesSeeded()
        val notificationDao = database.notificationDao()
        notificationDao.deleteDemoNotifications()

        val activeRules = database.highlightRuleDao().getEnabledRules()
        val zoneId = ZoneId.systemDefault()
        val today = LocalDate.now(zoneId)
        val dateKey = NotificationParser.todayDateKey(zoneId)

        val entities = demoTemplates.map { item ->
            val timestamp = today
                .atTime(LocalTime.of(item.hour, item.minute, 15))
                .atZone(zoneId)
                .toInstant()
                .toEpochMilli()

            val match = highlightEngine.evaluate(
                packageName = item.packageName,
                senderOrTitle = item.senderOrTitle,
                content = item.content,
                rules = activeRules
            )

            NotificationEntity(
                packageName = item.packageName,
                appName = item.appName,
                senderOrTitle = item.senderOrTitle,
                content = item.content,
                timestamp = timestamp,
                dateKey = dateKey,
                importanceLevel = match.importanceLevel,
                matchedRuleName = match.matchedRuleName,
                matchedRuleColorHex = match.matchedRuleColorHex,
                contentHash = NotificationParser.computeContentHash(
                    packageName = item.packageName,
                    senderOrTitle = item.senderOrTitle,
                    content = item.content
                ),
                isDemoData = true
            )
        }

        notificationDao.insertAll(entities)
        return entities.size
    }

    suspend fun clearDemoNotifications(): Int {
        return database.notificationDao().deleteDemoNotifications()
    }

    companion object {
        private val demoTemplates = listOf(
            DemoTemplate(
                packageName = "com.zing.zalo",
                appName = "Zalo",
                senderOrTitle = "Sếp Minh",
                content = "Em chốt lại báo cáo KPI quý 4 rồi gửi anh duyệt trước 17h hôm nay nhé.",
                hour = 8,
                minute = 25
            ),
            DemoTemplate(
                packageName = "com.zing.zalo",
                appName = "Zalo",
                senderOrTitle = "Nhóm Dự Án Web",
                content = "Khách hàng vừa đổi lịch họp gấp sang 14:30 chiều nay để chốt giao diện trang chủ, mọi người chuẩn bị slide demo.",
                hour = 9,
                minute = 40
            ),
            DemoTemplate(
                packageName = "org.telegram.messenger",
                appName = "Telegram",
                senderOrTitle = "DevOps Alert",
                content = "Cảnh báo: Deadline deploy bản staging lúc 16:00. Cần duyệt gấp PR #248 để chạy pipeline release.",
                hour = 10,
                minute = 35
            ),
            DemoTemplate(
                packageName = "com.facebook.orca",
                appName = "Messenger",
                senderOrTitle = "Chị Lan (Kinh doanh)",
                content = "Anh gửi giúp em bảng báo giá gói Enterprise cập nhật mới nhất để em gửi khách hàng ký hợp đồng chiều nay nhé!",
                hour = 11,
                minute = 15
            ),
            DemoTemplate(
                packageName = "com.shopee.vn",
                appName = "Shopee",
                senderOrTitle = "Flash Sale 12H",
                content = "Săn voucher Freeship 0Đ và mã giảm 50% khung giờ vàng 12:00 hôm nay. Xem ngay kẻo lỡ!",
                hour = 11,
                minute = 55
            ),
            DemoTemplate(
                packageName = "com.google.android.gm",
                appName = "Gmail",
                senderOrTitle = "Google Calendar",
                content = "Lời nhắc: Cuộc họp Review Sprint & Kế hoạch tuần mới bắt đầu lúc 15:00 tại phòng họp tầng 5 (Google Meet).",
                hour = 13,
                minute = 30
            ),
            DemoTemplate(
                packageName = "com.VCB",
                appName = "Vietcombank",
                senderOrTitle = "Biến động số dư & OTP",
                content = "TK 1029384756 -2.500.000 VND lúc 14:12. Nội dung: Chuyển khoản đặt cọc dịch vụ. Mã OTP xác thực giao dịch của Quý khách là 482915 (hiệu lực 2 phút).",
                hour = 14,
                minute = 12
            ),
            DemoTemplate(
                packageName = "org.telegram.messenger",
                appName = "Telegram",
                senderOrTitle = "Kênh Tin Công Nghệ",
                content = "Điểm tin chiều: Google cập nhật Jetpack Compose mới tối ưu hiệu năng danh sách dài và giảm tiêu thụ pin cho Android 15.",
                hour = 15,
                minute = 20
            ),
            DemoTemplate(
                packageName = "com.facebook.orca",
                appName = "Messenger",
                senderOrTitle = "Hội Bạn Đại Học",
                content = "Tối thứ 7 này cả nhóm hẹn cà phê ở quận 1 nha, ai đi được thả tim để đặt bàn trước!",
                hour = 16,
                minute = 10
            ),
            DemoTemplate(
                packageName = "com.zing.zalo",
                appName = "Zalo",
                senderOrTitle = "Mẹ",
                content = "Tối nay con có về ăn cơm không để mẹ nấu canh chua cá lóc?",
                hour = 17,
                minute = 40
            )
        )
    }
}
