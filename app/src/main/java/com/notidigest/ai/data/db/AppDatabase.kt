package com.notidigest.ai.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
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
        ChatMessageEntity::class,
        UserFeedbackEntity::class
    ],
    version = 2,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {

    abstract fun notificationDao(): NotificationDao
    abstract fun highlightRuleDao(): HighlightRuleDao
    abstract fun dailySummaryDao(): DailySummaryDao
    abstract fun chatMessageDao(): ChatMessageDao
    abstract fun userFeedbackDao(): UserFeedbackDao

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

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `user_feedback` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `packageName` TEXT NOT NULL,
                        `appName` TEXT NOT NULL,
                        `senderOrTitle` TEXT NOT NULL,
                        `sampleContent` TEXT NOT NULL,
                        `ratedLevel` INTEGER NOT NULL,
                        `userComment` TEXT NOT NULL,
                        `sourceTab` TEXT NOT NULL,
                        `createdAt` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_user_feedback_createdAt` ON `user_feedback` (`createdAt`)"
                )
            }
        }

        fun getInstance(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "notidigest.db"
                )
                    .addMigrations(MIGRATION_1_2)
                    .build()
                    .also { INSTANCE = it }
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
