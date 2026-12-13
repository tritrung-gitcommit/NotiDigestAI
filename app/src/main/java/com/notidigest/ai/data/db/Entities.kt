package com.notidigest.ai.data.db

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "notifications",
    indices = [
        Index(value = ["dateKey", "timestamp"]),
        Index(value = ["contentHash", "timestamp"])
    ]
)
data class NotificationEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val packageName: String,
    val appName: String,
    val senderOrTitle: String,
    val content: String,
    val timestamp: Long,
    val dateKey: String,
    val importanceLevel: Int = 0, // 0 = Thường, 1 = Đáng chú ý, 2 = Quan trọng / Công việc
    val matchedRuleName: String? = null,
    val matchedRuleColorHex: String? = null,
    val contentHash: String,
    val isDemoData: Boolean = false
)

@Entity(tableName = "highlight_rules")
data class HighlightRuleEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val colorHex: String,
    val priority: Int = 2, // 2 = Rất cao, 1 = Trung bình
    val targetPackagesJson: String = "[]",
    val vipSendersJson: String = "[]",
    val keywordsJson: String = "[]",
    val isEnabled: Boolean = true
)

@Entity(
    tableName = "daily_summaries",
    indices = [Index(value = ["dateKey", "createdAt"])]
)
data class DailySummaryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val dateKey: String,
    val summaryJson: String,
    val providerUsed: String,
    val notificationCount: Int,
    val createdAt: Long
)

@Entity(
    tableName = "chat_messages",
    indices = [Index(value = ["dateKey", "createdAt"])]
)
data class ChatMessageEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val dateKey: String,
    val role: String, // "user" | "assistant"
    val message: String,
    val proposedRuleJson: String? = null,
    val isRuleApplied: Boolean = false,
    val createdAt: Long
)

@Entity(
    tableName = "user_feedback",
    indices = [Index(value = ["createdAt"])]
)
data class UserFeedbackEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val packageName: String,
    val appName: String,
    val senderOrTitle: String,
    val sampleContent: String,
    val ratedLevel: Int, // 0 = Không quan trọng/Bỏ qua, 1..5 = HighlightPriority
    val userComment: String = "",
    val sourceTab: String = "feed", // "feed" | "digest"
    val createdAt: Long
)
