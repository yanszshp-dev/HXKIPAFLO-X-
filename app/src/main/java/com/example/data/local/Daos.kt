package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface AccessCodeDao {
    @Query("SELECT * FROM access_codes ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<AccessCodeEntity>>

    @Query("SELECT * FROM access_codes WHERE UPPER(code) = UPPER(:code) LIMIT 1")
    suspend fun getByCode(code: String): AccessCodeEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: AccessCodeEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAllIgnore(entities: List<AccessCodeEntity>)

    @Update
    suspend fun update(entity: AccessCodeEntity)

    @Query("DELETE FROM access_codes WHERE code = :code")
    suspend fun deleteByCode(code: String)
}

@Dao
interface AiMessageDao {
    @Query("SELECT * FROM ai_messages ORDER BY timestamp ASC")
    fun observeAll(): Flow<List<AiMessageEntity>>

    @Query("SELECT * FROM ai_messages WHERE role = 'assistant' ORDER BY timestamp DESC LIMIT 20")
    suspend fun getCachedResponses(): List<AiMessageEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(message: AiMessageEntity): Long

    @Query("DELETE FROM ai_messages WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM ai_messages")
    suspend fun clearAll()
}

@Dao
interface ActivityLogDao {
    @Query("SELECT * FROM activity_logs ORDER BY timestamp DESC LIMIT 50")
    fun observeRecent(): Flow<List<ActivityLogEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(log: ActivityLogEntity)

    @Query("DELETE FROM activity_logs")
    suspend fun clearAll()
}

@Dao
interface FloatingNoteDao {
    @Query("SELECT * FROM floating_notes ORDER BY updatedAt DESC")
    fun observeAll(): Flow<List<FloatingNoteEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(note: FloatingNoteEntity)

    @Query("DELETE FROM floating_notes WHERE id = :id")
    suspend fun deleteById(id: Long)
}

@Dao
interface DailyUsageDao {
    @Query("SELECT * FROM daily_usage ORDER BY dayIndex ASC")
    fun observeWeekly(): Flow<List<DailyUsageEntity>>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAllIgnore(items: List<DailyUsageEntity>)

    @Query("UPDATE daily_usage SET count = count + 1, updatedAt = :ts WHERE dayIndex = :dayIndex")
    suspend fun incrementDay(dayIndex: Int, ts: Long = System.currentTimeMillis())

    @Query("SELECT COALESCE(SUM(count), 0) FROM daily_usage")
    fun observeTotalWeeklyCount(): Flow<Int>
}
