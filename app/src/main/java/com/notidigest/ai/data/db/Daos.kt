package com.notidigest.ai.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface NotificationDao {

    @Query("SELECT * FROM notifications WHERE dateKey = :dateKey ORDER BY timestamp DESC, id DESC")
    fun observeByDate(dateKey: String): Flow<List<NotificationEntity>>

    @Query(
        """
        SELECT * FROM notifications
        WHERE dateKey >= :startDateKey AND dateKey <= :endDateKey
        ORDER BY timestamp DESC, id DESC
        """
    )
    fun observeByDateRange(startDateKey: String, endDateKey: String): Flow<List<NotificationEntity>>

    @Query("SELECT * FROM notifications WHERE dateKey = :dateKey ORDER BY timestamp DESC, id DESC")
    suspend fun getByDateOnce(dateKey: String): List<NotificationEntity>

    @Query(
        """
        SELECT * FROM notifications
        WHERE dateKey >= :startDateKey AND dateKey <= :endDateKey
        ORDER BY timestamp DESC, id DESC
        """
    )
    suspend fun getByDateRangeOnce(startDateKey: String, endDateKey: String): List<NotificationEntity>

    @Query(
        """
        SELECT * FROM notifications
        WHERE dateKey >= :startDateKey AND dateKey <= :endDateKey AND packageName = :packageName
        ORDER BY timestamp DESC, id DESC
        """
    )
    suspend fun getByDateRangeAndPackageOnce(
        startDateKey: String,
        endDateKey: String,
        packageName: String
    ): List<NotificationEntity>

    @Query(
        """
        SELECT * FROM notifications
        WHERE packageName = :packageName AND senderOrTitle = :senderOrTitle AND timestamp >= :sinceTimestamp
        ORDER BY timestamp DESC, id DESC
        LIMIT 1
        """
    )
    suspend fun getLatestForConversation(
        packageName: String,
        senderOrTitle: String,
        sinceTimestamp: Long
    ): NotificationEntity?

    @Query("DELETE FROM notifications WHERE id IN (:ids)")
    suspend fun deleteByIds(ids: List<Long>): Int

    @Query("SELECT * FROM notifications WHERE dateKey IN (:dateKeys) ORDER BY timestamp DESC, id DESC")
    suspend fun getByDateKeysOnce(dateKeys: List<String>): List<NotificationEntity>

    @Query("SELECT * FROM notifications ORDER BY timestamp DESC, id DESC")
    suspend fun getAllOnce(): List<NotificationEntity>

    @Query("SELECT COUNT(*) FROM notifications WHERE contentHash = :contentHash AND timestamp >= :sinceTimestamp")
    suspend fun countRecentDuplicate(contentHash: String, sinceTimestamp: Long): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: NotificationEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(entities: List<NotificationEntity>)

    @Query(
        """
        UPDATE notifications
        SET importanceLevel = :importanceLevel,
            matchedRuleName = :matchedRuleName,
            matchedRuleColorHex = :matchedRuleColorHex
        WHERE id = :id
        """
    )
    suspend fun updateHighlight(
        id: Long,
        importanceLevel: Int,
        matchedRuleName: String?,
        matchedRuleColorHex: String?
    )

    @Query("DELETE FROM notifications WHERE isDemoData = 1")
    suspend fun deleteDemoNotifications(): Int

    @Query("SELECT COUNT(*) FROM notifications WHERE isDemoData = 1")
    fun observeDemoCount(): Flow<Int>
}

@Dao
interface HighlightRuleDao {

    @Query("SELECT * FROM highlight_rules ORDER BY priority DESC, id ASC")
    fun observeAll(): Flow<List<HighlightRuleEntity>>

    @Query("SELECT * FROM highlight_rules WHERE isEnabled = 1 ORDER BY priority DESC, id ASC")
    suspend fun getEnabledRules(): List<HighlightRuleEntity>

    @Query("SELECT COUNT(*) FROM highlight_rules")
    suspend fun countRules(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(rule: HighlightRuleEntity): Long

    @Query("DELETE FROM highlight_rules WHERE id = :id")
    suspend fun deleteById(id: Long)
}

@Dao
interface DailySummaryDao {

    @Query("SELECT * FROM daily_summaries WHERE dateKey = :dateKey ORDER BY createdAt DESC LIMIT 1")
    fun observeLatestByDate(dateKey: String): Flow<DailySummaryEntity?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(summary: DailySummaryEntity): Long
}

@Dao
interface ChatMessageDao {

    @Query("SELECT * FROM chat_messages WHERE dateKey = :dateKey ORDER BY createdAt ASC, id ASC")
    fun observeByDate(dateKey: String): Flow<List<ChatMessageEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(message: ChatMessageEntity): Long

    @Query("UPDATE chat_messages SET isRuleApplied = :applied WHERE id = :id")
    suspend fun markRuleApplied(id: Long, applied: Boolean)

    @Query("DELETE FROM chat_messages WHERE dateKey = :dateKey")
    suspend fun deleteByDate(dateKey: String)
}

@Dao
interface UserFeedbackDao {

    @Query("SELECT * FROM user_feedback ORDER BY createdAt DESC, id DESC LIMIT :limit")
    fun observeRecent(limit: Int = 50): Flow<List<UserFeedbackEntity>>

    @Query("SELECT * FROM user_feedback ORDER BY createdAt DESC, id DESC LIMIT :limit")
    suspend fun getRecentOnce(limit: Int = 20): List<UserFeedbackEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: UserFeedbackEntity): Long

    @Query("DELETE FROM user_feedback WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM user_feedback")
    suspend fun deleteAll()
}
