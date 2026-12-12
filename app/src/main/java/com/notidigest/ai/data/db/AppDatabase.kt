package com.notidigest.ai.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import com.notidigest.ai.domain.HighlightPriority
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Database(
    entities = [
        NotificationEntity::class,
        HighlightRuleEntity::class,
        DailySummaryEntity::class,
        ChatMessageEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {

    abstract fun notificationDao(): NotificationDao
    abstract fun highlightRuleDao(): HighlightRuleDao
    abstract fun dailySummaryDao(): DailySummaryDao
    abstract fun chatMessageDao(): ChatMessageDao

    suspend fun ensureDefaultRulesSeeded() {
        seedMutex.withLock {
            val dao = highlightRuleDao()
            if (dao.countRules() == 0) {
                dao.upsert(defaultWorkRule())
            }
        }
    }

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null
        private val seedMutex = Mutex()
        private val json = Json { ignoreUnknownKeys = true }

        fun getInstance(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "notidigest.db"
                ).build().also { INSTANCE = it }
            }
        }

        fun defaultWorkRule(): HighlightRuleEntity {
            return HighlightRuleEntity(
                name = "Công việc",
                colorHex = "#EF4444",
                priority = HighlightPriority.VERY_HIGH.level,
                targetPackagesJson = json.encodeToString(emptyList<String>()),
                vipSendersJson = json.encodeToString(
                    listOf("Sếp", "HR", "Nhóm Dự Án", "DevOps")
                ),
                keywordsJson = json.encodeToString(
                    listOf(
                        "deadline",
                        "họp",
                        "gấp",
                        "báo cáo",
                        "duyệt",
                        "khách hàng",
                        "báo giá",
                        "kpi",
                        "hợp đồng",
                        "chuyển khoản"
                    )
                ),
                isEnabled = true
            )
        }
    }
}
