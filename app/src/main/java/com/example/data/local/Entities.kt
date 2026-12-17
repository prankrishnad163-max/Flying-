package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.example.domain.AppCategory
import com.example.domain.ScheduleStatus
import com.example.domain.TimerMode

@Entity(tableName = "focus_tags")
data class FocusTagEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val colorHex: Long,
    val isDefault: Boolean = false
)

@Entity(tableName = "focus_sessions")
data class FocusSessionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val tagId: Long,
    val tagName: String,
    val tagColorHex: Long,
    val mode: String = TimerMode.COUNTDOWN.name,
    val startEpochMs: Long,
    val endEpochMs: Long,
    val activeDurationMs: Long,
    val pausedDurationMs: Long,
    val isStrict: Boolean = false,
    val completed: Boolean = true,
    val epochDay: Long,
    val stampFilePath: String? = null,
    val note: String = ""
)

@Entity(tableName = "study_schedules")
data class StudyScheduleEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val daysMask: Int, // Bitmask: Mon=1, Tue=2, Wed=4, Thu=8, Fri=16, Sat=32, Sun=64; 127 = Daily
    val startMinutesOfDay: Int, // e.g., 6 * 60 = 360 (6:00 AM)
    val durationMinutes: Int,
    val tagId: Long,
    val tagName: String,
    val isStrict: Boolean = true,
    val blockPresetName: String = "Deep Focus",
    val alarmEnabled: Boolean = true,
    val isOneTime: Boolean = false,
    val targetDateEpochDay: Long = 0L,
    val snoozedUntilEpochMs: Long = 0L,
    val status: String = ScheduleStatus.UPCOMING.name,
    val statusEpochDay: Long = 0L
)

@Entity(tableName = "app_rules")
data class AppRuleEntity(
    @PrimaryKey val packageName: String,
    val appName: String,
    val category: String = AppCategory.OTHERS.name,
    val isBlockedInFocus: Boolean = false,
    val dailyLimitMinutes: Int = 0, // 0 = no limit
    val usedTodayMillis: Long = 0L,
    val lastResetEpochDay: Long = 0L,
    val tempUnlockUntilEpochMs: Long = 0L
)

@Entity(tableName = "blocked_domains")
data class BlockedDomainEntity(
    @PrimaryKey val domain: String,
    val createdAtMs: Long = System.currentTimeMillis()
)

@Entity(tableName = "allowlisted_domains")
data class AllowlistedDomainEntity(
    @PrimaryKey val domain: String,
    val label: String
)

@Entity(tableName = "study_channels")
data class StudyChannelEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val handle: String,
    val channelId: String,
    val categoryTag: String
)

@Entity(tableName = "study_stamps")
data class StudyStampEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val sessionId: Long,
    val filePath: String,
    val tagName: String,
    val tagColorHex: Long,
    val durationMinutes: Int,
    val note: String,
    val capturedAtMs: Long,
    val epochDay: Long
)
