package com.example.data.repository

import android.content.Context
import android.net.Uri
import com.example.data.local.ActiveTimerSnapshot
import com.example.data.local.AllowlistedDomainEntity
import com.example.data.local.AppRuleEntity
import com.example.data.local.BlockedDomainEntity
import com.example.data.local.FocusSessionEntity
import com.example.data.local.FocusTagEntity
import com.example.data.local.RegainDatabase
import com.example.data.local.RegainPreferences
import com.example.data.local.StudyChannelEntity
import com.example.data.local.StudyScheduleEntity
import com.example.data.local.StudyStampEntity
import com.example.data.local.UserPrefsState
import com.example.domain.AppCategory
import com.example.domain.FocusTheme
import com.example.domain.FocusTrack
import com.example.domain.PomodoroPhase
import com.example.domain.ScheduleStatus
import com.example.domain.TimeUtils
import com.example.domain.TimerMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream

class RegainLocalRepository(private val context: Context) {
    private val appContext = context.applicationContext
    private val db = RegainDatabase.getInstance(appContext)
    val prefs = RegainPreferences(appContext)

    val userPrefs: Flow<UserPrefsState> = prefs.userPrefsFlow
    val activeTimer: Flow<ActiveTimerSnapshot> = prefs.activeTimerFlow
    val tags: Flow<List<FocusTagEntity>> = db.focusTagDao().observeAll()
    val sessions: Flow<List<FocusSessionEntity>> = db.focusSessionDao().observeAll()
    val schedules: Flow<List<StudyScheduleEntity>> = db.studyScheduleDao().observeAll()
    val appRules: Flow<List<AppRuleEntity>> = db.appRuleDao().observeAll()
    val blockedDomains: Flow<List<BlockedDomainEntity>> = db.blockedDomainDao().observeAll()
    val allowlistedDomains: Flow<List<AllowlistedDomainEntity>> = db.allowlistedDomainDao().observeAll()
    val studyChannels: Flow<List<StudyChannelEntity>> = db.studyChannelDao().observeAll()
    val studyStamps: Flow<List<StudyStampEntity>> = db.studyStampDao().observeAll()

    fun observeTodayFocusMs(): Flow<Long> =
        db.focusSessionDao().observeTotalMsForDay(TimeUtils.currentEpochDay())

    suspend fun createInitialScheduleForGoal(dailyGoalMinutes: Int) {
        val existing = db.studyScheduleDao().getAllOnce()
        if (existing.isNotEmpty()) return
        val tagsList = db.focusTagDao().getAllOnce()
        val firstTag = tagsList.firstOrNull() ?: FocusTagEntity(id = 1L, name = "Physics", colorHex = 0xFFF59E0B)
        val secondTag = tagsList.getOrNull(1) ?: firstTag
        val block1Duration = (dailyGoalMinutes / 2).coerceIn(25, 120)
        val block2Duration = (dailyGoalMinutes - block1Duration).coerceIn(25, 120)
        val today = TimeUtils.currentEpochDay()

        db.studyScheduleDao().insert(
            StudyScheduleEntity(
                title = "Morning Deep Concept Block",
                daysMask = 127,
                startMinutesOfDay = 6 * 60 + 30,
                durationMinutes = block1Duration,
                tagId = firstTag.id,
                tagName = firstTag.name,
                isStrict = true,
                blockPresetName = "Ultra Focus",
                alarmEnabled = true,
                status = ScheduleStatus.UPCOMING.name,
                statusEpochDay = today
            )
        )
        db.studyScheduleDao().insert(
            StudyScheduleEntity(
                title = "Evening Practice & Revision",
                daysMask = 127,
                startMinutesOfDay = 18 * 60,
                durationMinutes = block2Duration,
                tagId = secondTag.id,
                tagName = secondTag.name,
                isStrict = false,
                blockPresetName = "Study Mode",
                alarmEnabled = true,
                status = ScheduleStatus.UPCOMING.name,
                statusEpochDay = today
            )
        )
    }

    // --- Focus Tag CRUD ---
    suspend fun addOrUpdateTag(id: Long = 0L, name: String, colorHex: Long) {
        val clean = name.trim()
        if (clean.isEmpty()) return
        if (id == 0L) {
            db.focusTagDao().insert(FocusTagEntity(name = clean, colorHex = colorHex, isDefault = false))
        } else {
            val existing = db.focusTagDao().getById(id)
            db.focusTagDao().update(
                FocusTagEntity(
                    id = id,
                    name = clean,
                    colorHex = colorHex,
                    isDefault = existing?.isDefault ?: false
                )
            )
        }
    }

    suspend fun deleteTag(id: Long) {
        db.focusTagDao().deleteById(id)
    }

    // --- Timer Precision Calculations ---
    fun computeActiveElapsedMs(snapshot: ActiveTimerSnapshot, nowMs: Long = System.currentTimeMillis()): Long {
        if (!snapshot.isRunning || snapshot.startEpochMs <= 0L) return 0L
        val ongoingPauseMs = if (snapshot.isPaused && snapshot.pauseStartedEpochMs > 0L) {
            (nowMs - snapshot.pauseStartedEpochMs).coerceAtLeast(0L)
        } else {
            0L
        }
        return (nowMs - snapshot.startEpochMs - snapshot.accumulatedPauseMs - ongoingPauseMs).coerceAtLeast(0L)
    }

    /**
     * Completes or discards the active session:
     * - Sessions <= 60 seconds are discarded cleanly without logging, coins, or celebration.
     * - Sessions > 60 seconds persist exact activeDurationMs (excluding all pauses) and pausedDurationMs.
     * Returns the saved session ID if logged, or null if discarded.
     */
    suspend fun finalizeActiveSession(nowMs: Long = System.currentTimeMillis()): Long? {
        val snapshot = prefs.getActiveTimerOnce()
        if (!snapshot.isRunning || snapshot.startEpochMs <= 0L) {
            prefs.clearActiveTimerKeepConfig()
            return null
        }

        val ongoingPauseMs = if (snapshot.isPaused && snapshot.pauseStartedEpochMs > 0L) {
            (nowMs - snapshot.pauseStartedEpochMs).coerceAtLeast(0L)
        } else {
            0L
        }
        val totalPausedMs = (snapshot.accumulatedPauseMs + ongoingPauseMs).coerceAtLeast(0L)
        val activeMs = (nowMs - snapshot.startEpochMs - totalPausedMs).coerceAtLeast(0L)

        // Update linked schedule if any
        if (snapshot.activeScheduleId > 0L) {
            val sched = db.studyScheduleDao().getById(snapshot.activeScheduleId)
            if (sched != null) {
                db.studyScheduleDao().update(
                    sched.copy(
                        status = ScheduleStatus.ENDED.name,
                        statusEpochDay = TimeUtils.currentEpochDay()
                    )
                )
            }
        }

        prefs.clearActiveTimerKeepConfig()

        // Rule C.3: Short sessions <= 60 seconds discard straight back to Home
        if (activeMs <= 60_000L) {
            return null
        }

        // Only count Focus phase (or Countdown/Stopwatch) as study duration
        val tag = db.focusTagDao().getById(snapshot.tagId)
            ?: db.focusTagDao().getAllOnce().firstOrNull()
            ?: FocusTagEntity(id = 1L, name = "Focus", colorHex = 0xFFF59E0B)

        val epochDay = TimeUtils.epochDayFromMs(nowMs)
        val sessionId = db.focusSessionDao().insert(
            FocusSessionEntity(
                tagId = tag.id,
                tagName = tag.name,
                tagColorHex = tag.colorHex,
                mode = snapshot.mode.name,
                startEpochMs = snapshot.startEpochMs,
                endEpochMs = nowMs,
                activeDurationMs = activeMs,
                pausedDurationMs = totalPausedMs,
                isStrict = snapshot.isStrict,
                completed = true,
                epochDay = epochDay
            )
        )

        val focusedMinutes = (activeMs / 60_000L).toInt().coerceAtLeast(1)
        prefs.recordCompletionRewards(
            epochDay = epochDay,
            focusedMinutes = focusedMinutes,
            addCoins = true
        )
        return sessionId
    }

    suspend fun deleteSession(id: Long) {
        db.focusSessionDao().deleteById(id)
    }

    // --- Study Stamps (strictly internal filesDir/stamps/) ---
    fun createTempStampCaptureFile(): File {
        val dir = File(appContext.filesDir, "stamps").apply { mkdirs() }
        return File(dir, "stamp_${System.currentTimeMillis()}.jpg")
    }

    suspend fun saveStudyStampFromUri(
        sessionId: Long,
        sourceUri: Uri?,
        tagName: String,
        tagColorHex: Long,
        durationMinutes: Int,
        note: String
    ): StudyStampEntity = withContext(Dispatchers.IO) {
        val stampsDir = File(appContext.filesDir, "stamps").apply { mkdirs() }
        val now = System.currentTimeMillis()
        val destFile = File(stampsDir, "stamp_${now}.jpg")
        var savedPath = ""

        if (sourceUri != null) {
            runCatching {
                appContext.contentResolver.openInputStream(sourceUri)?.use { input ->
                    FileOutputStream(destFile).use { output ->
                        input.copyTo(output)
                    }
                }
                if (destFile.exists() && destFile.length() > 0L) {
                    savedPath = destFile.absolutePath
                }
            }
        }

        val entity = StudyStampEntity(
            sessionId = sessionId,
            filePath = savedPath,
            tagName = tagName,
            tagColorHex = tagColorHex,
            durationMinutes = durationMinutes.coerceAtLeast(1),
            note = note.trim().take(120),
            capturedAtMs = now,
            epochDay = TimeUtils.epochDayFromMs(now)
        )
        db.studyStampDao().insert(entity)
        if (sessionId > 0L) {
            db.focusSessionDao().attachStamp(sessionId, savedPath, entity.note)
        }
        entity
    }

    // --- Schedules ---
    suspend fun saveSchedule(schedule: StudyScheduleEntity): Long {
        return db.studyScheduleDao().insert(schedule)
    }

    suspend fun deleteSchedule(id: Long) {
        db.studyScheduleDao().deleteById(id)
    }

    suspend fun updateScheduleStatus(id: Long, status: ScheduleStatus, snoozedUntilMs: Long = 0L) {
        val existing = db.studyScheduleDao().getById(id) ?: return
        db.studyScheduleDao().update(
            existing.copy(
                status = status.name,
                snoozedUntilEpochMs = snoozedUntilMs,
                statusEpochDay = TimeUtils.currentEpochDay()
            )
        )
    }

    // --- App Rules & Limits ---
    suspend fun ensureMidnightReset() {
        db.appRuleDao().resetDailyCountersIfNeeded(TimeUtils.currentEpochDay())
    }

    suspend fun upsertAppRule(rule: AppRuleEntity) {
        db.appRuleDao().upsert(rule)
    }

    suspend fun setAppCategory(packageName: String, appName: String, category: AppCategory) {
        val existing = db.appRuleDao().getByPackage(packageName)
            ?: AppRuleEntity(packageName = packageName, appName = appName, lastResetEpochDay = TimeUtils.currentEpochDay())
        db.appRuleDao().upsert(existing.copy(category = category.name))
    }

    suspend fun grantMindfulUnlock(packageName: String, minutes: Int) {
        val existing = db.appRuleDao().getByPackage(packageName) ?: return
        val until = System.currentTimeMillis() + minutes * 60_000L
        db.appRuleDao().upsert(existing.copy(tempUnlockUntilEpochMs = until))
    }

    // --- Websites & YouTube Channels ---
    suspend fun addBlockedDomain(rawDomain: String) {
        val clean = rawDomain.trim().lowercase()
            .removePrefix("https://").removePrefix("http://").removePrefix("www.")
            .substringBefore("/").trim()
        if (clean.contains(".") && clean.length <= 120) {
            db.blockedDomainDao().insert(BlockedDomainEntity(domain = clean))
        }
    }

    suspend fun removeBlockedDomain(domain: String) {
        val prefsNow = prefs.getUserPrefsOnce()
        if (prefsNow.strictWebsiteLockUntilEpochMs > System.currentTimeMillis()) return
        db.blockedDomainDao().delete(domain)
    }

    suspend fun addAllowlistedDomain(rawDomain: String, label: String) {
        val clean = rawDomain.trim().lowercase()
            .removePrefix("https://").removePrefix("http://").removePrefix("www.")
            .substringBefore("/").trim()
        if (clean.contains(".") && clean.length <= 120) {
            db.allowlistedDomainDao().insert(
                AllowlistedDomainEntity(domain = clean, label = label.ifBlank { clean })
            )
        }
    }

    suspend fun removeAllowlistedDomain(domain: String) {
        db.allowlistedDomainDao().delete(domain)
    }

    suspend fun saveStudyChannel(channel: StudyChannelEntity) {
        if (channel.id == 0L) db.studyChannelDao().insert(channel)
        else db.studyChannelDao().update(channel)
    }

    suspend fun deleteStudyChannel(id: Long) {
        db.studyChannelDao().deleteById(id)
    }

    // --- Local Backup Export / Import (JSON) ---
    suspend fun exportBackupJson(): String = withContext(Dispatchers.IO) {
        val user = prefs.getUserPrefsOnce()
        val root = JSONObject()
        root.put("version", 1)
        root.put("exportedAtMs", System.currentTimeMillis())
        root.put("profile", JSONObject().apply {
            put("userName", user.userName)
            put("examName", user.examName)
            put("examYear", user.examYear)
            put("dailyGoalMinutes", user.dailyGoalMinutes)
            put("currentStreak", user.currentStreak)
            put("longestStreak", user.longestStreak)
            put("focusCoins", user.focusCoins)
            put("selectedTheme", user.selectedTheme.name)
            put("selectedTrack", user.selectedTrack.name)
        })

        val tagsArr = JSONArray()
        db.focusTagDao().getAllOnce().forEach { t ->
            tagsArr.put(JSONObject().apply {
                put("id", t.id)
                put("name", t.name)
                put("colorHex", t.colorHex)
                put("isDefault", t.isDefault)
            })
        }
        root.put("tags", tagsArr)

        val sessionsArr = JSONArray()
        db.focusSessionDao().getAllOnce().forEach { s ->
            sessionsArr.put(JSONObject().apply {
                put("tagId", s.tagId)
                put("tagName", s.tagName)
                put("tagColorHex", s.tagColorHex)
                put("mode", s.mode)
                put("startEpochMs", s.startEpochMs)
                put("endEpochMs", s.endEpochMs)
                put("activeDurationMs", s.activeDurationMs)
                put("pausedDurationMs", s.pausedDurationMs)
                put("isStrict", s.isStrict)
                put("epochDay", s.epochDay)
                put("note", s.note)
            })
        }
        root.put("sessions", sessionsArr)

        val schedArr = JSONArray()
        db.studyScheduleDao().getAllOnce().forEach { sc ->
            schedArr.put(JSONObject().apply {
                put("title", sc.title)
                put("daysMask", sc.daysMask)
                put("startMinutesOfDay", sc.startMinutesOfDay)
                put("durationMinutes", sc.durationMinutes)
                put("tagId", sc.tagId)
                put("tagName", sc.tagName)
                put("isStrict", sc.isStrict)
                put("blockPresetName", sc.blockPresetName)
                put("alarmEnabled", sc.alarmEnabled)
            })
        }
        root.put("schedules", schedArr)

        val domainsArr = JSONArray()
        db.blockedDomainDao().getAllOnce().forEach { domainsArr.put(it.domain) }
        root.put("blockedDomains", domainsArr)

        val channelsArr = JSONArray()
        db.studyChannelDao().getAllOnce().forEach { ch ->
            channelsArr.put(JSONObject().apply {
                put("name", ch.name)
                put("handle", ch.handle)
                put("channelId", ch.channelId)
                put("categoryTag", ch.categoryTag)
            })
        }
        root.put("studyChannels", channelsArr)

        root.toString(2)
    }

    suspend fun importBackupJson(rawJson: String): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            val root = JSONObject(rawJson)
            val profile = root.optJSONObject("profile")
            if (profile != null) {
                prefs.saveProfile(
                    userName = profile.optString("userName", "Krishna"),
                    examName = profile.optString("examName", "JEE Main"),
                    examYear = profile.optInt("examYear", 2027),
                    dailyGoalMinutes = profile.optInt("dailyGoalMinutes", 240)
                )
                prefs.completeOnboarding()
            }
            var importedCount = 0
            val tagsArr = root.optJSONArray("tags")
            if (tagsArr != null) {
                for (i in 0 until tagsArr.length()) {
                    val obj = tagsArr.getJSONObject(i)
                    db.focusTagDao().insert(
                        FocusTagEntity(
                            name = obj.optString("name", "Study"),
                            colorHex = obj.optLong("colorHex", 0xFFF59E0B),
                            isDefault = obj.optBoolean("isDefault", false)
                        )
                    )
                    importedCount++
                }
            }
            val sessionsArr = root.optJSONArray("sessions")
            if (sessionsArr != null) {
                for (i in 0 until sessionsArr.length()) {
                    val obj = sessionsArr.getJSONObject(i)
                    db.focusSessionDao().insert(
                        FocusSessionEntity(
                            tagId = obj.optLong("tagId", 1L),
                            tagName = obj.optString("tagName", "Study"),
                            tagColorHex = obj.optLong("tagColorHex", 0xFFF59E0B),
                            mode = obj.optString("mode", TimerMode.COUNTDOWN.name),
                            startEpochMs = obj.optLong("startEpochMs", System.currentTimeMillis()),
                            endEpochMs = obj.optLong("endEpochMs", System.currentTimeMillis()),
                            activeDurationMs = obj.optLong("activeDurationMs", 0L),
                            pausedDurationMs = obj.optLong("pausedDurationMs", 0L),
                            isStrict = obj.optBoolean("isStrict", false),
                            completed = true,
                            epochDay = obj.optLong("epochDay", TimeUtils.currentEpochDay()),
                            note = obj.optString("note", "")
                        )
                    )
                    importedCount++
                }
            }
            val domainsArr = root.optJSONArray("blockedDomains")
            if (domainsArr != null) {
                for (i in 0 until domainsArr.length()) {
                    addBlockedDomain(domainsArr.getString(i))
                    importedCount++
                }
            }
            importedCount
        }
    }

    suspend fun clearAllLocalData(): Boolean {
        val active = prefs.getActiveTimerOnce()
        if (active.isRunning && active.isStrict) return false
        withContext(Dispatchers.IO) {
            db.focusSessionDao().clearAll()
            db.studyScheduleDao().clearAll()
            db.appRuleDao().clearAll()
            db.blockedDomainDao().clearAll()
            db.allowlistedDomainDao().clearAll()
            db.studyChannelDao().clearAll()
            db.studyStampDao().clearAll()
            db.focusTagDao().clearAll()
            File(appContext.filesDir, "stamps").deleteRecursively()
            prefs.clearAllPreferences()
            RegainDatabase.seedDefaults(db)
        }
        return true
    }
}
