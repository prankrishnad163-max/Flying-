package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface FocusTagDao {
    @Query("SELECT * FROM focus_tags ORDER BY isDefault DESC, id ASC")
    fun observeAll(): Flow<List<FocusTagEntity>>

    @Query("SELECT * FROM focus_tags ORDER BY isDefault DESC, id ASC")
    suspend fun getAllOnce(): List<FocusTagEntity>

    @Query("SELECT * FROM focus_tags WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): FocusTagEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(tag: FocusTagEntity): Long

    @Update
    suspend fun update(tag: FocusTagEntity)

    @Query("DELETE FROM focus_tags WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM focus_tags")
    suspend fun clearAll()
}

@Dao
interface FocusSessionDao {
    @Query("SELECT * FROM focus_sessions ORDER BY startEpochMs DESC")
    fun observeAll(): Flow<List<FocusSessionEntity>>

    @Query("SELECT * FROM focus_sessions ORDER BY startEpochMs DESC")
    suspend fun getAllOnce(): List<FocusSessionEntity>

    @Query("SELECT * FROM focus_sessions WHERE epochDay = :epochDay ORDER BY startEpochMs DESC")
    fun observeByDay(epochDay: Long): Flow<List<FocusSessionEntity>>

    @Query("SELECT COALESCE(SUM(activeDurationMs), 0) FROM focus_sessions WHERE epochDay = :epochDay")
    fun observeTotalMsForDay(epochDay: Long): Flow<Long>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(session: FocusSessionEntity): Long

    @Query("UPDATE focus_sessions SET stampFilePath = :stampPath, note = :note WHERE id = :sessionId")
    suspend fun attachStamp(sessionId: Long, stampPath: String, note: String)

    @Query("DELETE FROM focus_sessions WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM focus_sessions")
    suspend fun clearAll()
}

@Dao
interface StudyScheduleDao {
    @Query("SELECT * FROM study_schedules ORDER BY startMinutesOfDay ASC")
    fun observeAll(): Flow<List<StudyScheduleEntity>>

    @Query("SELECT * FROM study_schedules ORDER BY startMinutesOfDay ASC")
    suspend fun getAllOnce(): List<StudyScheduleEntity>

    @Query("SELECT * FROM study_schedules WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): StudyScheduleEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(schedule: StudyScheduleEntity): Long

    @Update
    suspend fun update(schedule: StudyScheduleEntity)

    @Query("DELETE FROM study_schedules WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM study_schedules")
    suspend fun clearAll()
}

@Dao
interface AppRuleDao {
    @Query("SELECT * FROM app_rules ORDER BY isBlockedInFocus DESC, appName ASC")
    fun observeAll(): Flow<List<AppRuleEntity>>

    @Query("SELECT * FROM app_rules ORDER BY appName ASC")
    suspend fun getAllOnce(): List<AppRuleEntity>

    @Query("SELECT * FROM app_rules WHERE packageName = :pkg LIMIT 1")
    suspend fun getByPackage(pkg: String): AppRuleEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(rule: AppRuleEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAllIgnore(rules: List<AppRuleEntity>)

    @Query("UPDATE app_rules SET usedTodayMillis = :usedMs, lastResetEpochDay = :epochDay WHERE packageName = :pkg")
    suspend fun updateUsage(pkg: String, usedMs: Long, epochDay: Long)

    @Query("UPDATE app_rules SET usedTodayMillis = 0, tempUnlockUntilEpochMs = 0, lastResetEpochDay = :epochDay WHERE lastResetEpochDay != :epochDay")
    suspend fun resetDailyCountersIfNeeded(epochDay: Long)

    @Query("DELETE FROM app_rules")
    suspend fun clearAll()
}

@Dao
interface BlockedDomainDao {
    @Query("SELECT * FROM blocked_domains ORDER BY createdAtMs DESC")
    fun observeAll(): Flow<List<BlockedDomainEntity>>

    @Query("SELECT * FROM blocked_domains")
    suspend fun getAllOnce(): List<BlockedDomainEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(domain: BlockedDomainEntity)

    @Query("DELETE FROM blocked_domains WHERE domain = :domain")
    suspend fun delete(domain: String)

    @Query("DELETE FROM blocked_domains")
    suspend fun clearAll()
}

@Dao
interface AllowlistedDomainDao {
    @Query("SELECT * FROM allowlisted_domains ORDER BY domain ASC")
    fun observeAll(): Flow<List<AllowlistedDomainEntity>>

    @Query("SELECT * FROM allowlisted_domains")
    suspend fun getAllOnce(): List<AllowlistedDomainEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(domain: AllowlistedDomainEntity)

    @Query("DELETE FROM allowlisted_domains WHERE domain = :domain")
    suspend fun delete(domain: String)

    @Query("DELETE FROM allowlisted_domains")
    suspend fun clearAll()
}

@Dao
interface StudyChannelDao {
    @Query("SELECT * FROM study_channels ORDER BY id ASC")
    fun observeAll(): Flow<List<StudyChannelEntity>>

    @Query("SELECT * FROM study_channels ORDER BY id ASC")
    suspend fun getAllOnce(): List<StudyChannelEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(channel: StudyChannelEntity): Long

    @Update
    suspend fun update(channel: StudyChannelEntity)

    @Query("DELETE FROM study_channels WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM study_channels")
    suspend fun clearAll()
}

@Dao
interface StudyStampDao {
    @Query("SELECT * FROM study_stamps ORDER BY capturedAtMs DESC")
    fun observeAll(): Flow<List<StudyStampEntity>>

    @Query("SELECT * FROM study_stamps ORDER BY capturedAtMs DESC")
    suspend fun getAllOnce(): List<StudyStampEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(stamp: StudyStampEntity): Long

    @Query("DELETE FROM study_stamps WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM study_stamps")
    suspend fun clearAll()
}
