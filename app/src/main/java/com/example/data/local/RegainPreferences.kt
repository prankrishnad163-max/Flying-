package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.domain.FocusTheme
import com.example.domain.FocusTrack
import com.example.domain.PomodoroPhase
import com.example.domain.TimerMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.regainDataStore: DataStore<Preferences> by preferencesDataStore(name = "regain_krishna_prefs")

data class ActiveTimerSnapshot(
    val activeSessionId: String = "",
    val isRunning: Boolean = false,
    val isPaused: Boolean = false,
    val startEpochMs: Long = 0L,
    val pauseStartedEpochMs: Long = 0L,
    val accumulatedPauseMs: Long = 0L,
    val mode: TimerMode = TimerMode.COUNTDOWN,
    val targetDurationMs: Long = 25 * 60_000L,
    val pomodoroPhase: PomodoroPhase = PomodoroPhase.FOCUS,
    val pomodoroCycle: Int = 1,
    val pomodoroTotalCycles: Int = 4,
    val pomodoroFocusMinutes: Int = 25,
    val pomodoroShortBreakMinutes: Int = 5,
    val pomodoroLongBreakMinutes: Int = 15,
    val pomodoroAutoTransition: Boolean = true,
    val tagId: Long = 1L,
    val isStrict: Boolean = false,
    val hideHomeScreen: Boolean = false,
    val blockProtection: Boolean = false,
    val activeScheduleId: Long = 0L
)

data class UserPrefsState(
    val userName: String = "Krishna",
    val discoverySource: String = "",
    val examName: String = "JEE Main",
    val examYear: Int = 2027,
    val dailyGoalMinutes: Int = 240,
    val onboardingStep: Int = 0,
    val onboardingCompleted: Boolean = false,
    val selectedTrack: FocusTrack = FocusTrack.LOFI_BEATS,
    val isAudioPlaying: Boolean = false,
    val audioVolume: Float = 0.6f,
    val selectedTheme: FocusTheme = FocusTheme.CALM_DARK,
    val strictWebsiteLockUntilEpochMs: Long = 0L,
    val strictAppLimitLockEpochDay: Long = 0L,
    val adultFilterEnabled: Boolean = true,
    val browserStudyModeEnabled: Boolean = false,
    val youtubeStudyModeEnabled: Boolean = false,
    val blockInstagramReels: Boolean = true,
    val blockYoutubeShorts: Boolean = true,
    val blockSnapchatSpotlight: Boolean = true,
    val blockFacebookReels: Boolean = true,
    val currentStreak: Int = 0,
    val longestStreak: Int = 0,
    val lastStreakEpochDay: Long = 0L,
    val focusCoinsEnabled: Boolean = true,
    val focusCoins: Int = 0,
    val selectedMascotBadge: String = "Scholar",
    val unlockedBadgesCsv: String = "Scholar",
    val lastMilestoneBannerEpochMs: Long = 0L,
    val useDynamicColor: Boolean = false,
    val soundEffectsEnabled: Boolean = true,
    val hapticsEnabled: Boolean = true,
    val alarmsEnabled: Boolean = true,
    val postSessionNudgePending: Boolean = false,
    val lastCompletedMinutes: Int = 0
)

class RegainPreferences(context: Context) {
    private val dataStore = context.applicationContext.regainDataStore

    object Keys {
        val USER_NAME = stringPreferencesKey("user_name")
        val DISCOVERY_SOURCE = stringPreferencesKey("discovery_source")
        val EXAM_NAME = stringPreferencesKey("exam_name")
        val EXAM_YEAR = intPreferencesKey("exam_year")
        val DAILY_GOAL_MINUTES = intPreferencesKey("daily_goal_minutes")
        val ONBOARDING_STEP = intPreferencesKey("onboarding_step")
        val ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")

        val ACTIVE_SESSION_ID = stringPreferencesKey("active_session_id")
        val TIMER_RUNNING = booleanPreferencesKey("timer_running")
        val TIMER_PAUSED = booleanPreferencesKey("timer_paused")
        val TIMER_START_EPOCH_MS = longPreferencesKey("timer_start_epoch_ms")
        val TIMER_PAUSE_STARTED_MS = longPreferencesKey("timer_pause_started_ms")
        val TIMER_ACCUMULATED_PAUSE_MS = longPreferencesKey("timer_accumulated_pause_ms")
        val TIMER_MODE = stringPreferencesKey("timer_mode")
        val TIMER_TARGET_MS = longPreferencesKey("timer_target_ms")
        val POMODORO_PHASE = stringPreferencesKey("pomodoro_phase")
        val POMODORO_CYCLE = intPreferencesKey("pomodoro_cycle")
        val POMODORO_TOTAL_CYCLES = intPreferencesKey("pomodoro_total_cycles")
        val POMODORO_FOCUS_MIN = intPreferencesKey("pomodoro_focus_min")
        val POMODORO_SHORT_MIN = intPreferencesKey("pomodoro_short_min")
        val POMODORO_LONG_MIN = intPreferencesKey("pomodoro_long_min")
        val POMODORO_AUTO_TRANSITION = booleanPreferencesKey("pomodoro_auto_transition")
        val TIMER_TAG_ID = longPreferencesKey("timer_tag_id")
        val TIMER_STRICT = booleanPreferencesKey("timer_strict")
        val TIMER_HIDE_HOME = booleanPreferencesKey("timer_hide_home")
        val TIMER_BLOCK_PROTECTION = booleanPreferencesKey("timer_block_protection")
        val ACTIVE_SCHEDULE_ID = longPreferencesKey("active_schedule_id")

        val SELECTED_TRACK = stringPreferencesKey("selected_track")
        val AUDIO_PLAYING = booleanPreferencesKey("audio_playing")
        val AUDIO_VOLUME = floatPreferencesKey("audio_volume")
        val SELECTED_THEME = stringPreferencesKey("selected_theme")

        val STRICT_WEBSITE_LOCK_UNTIL = longPreferencesKey("strict_website_lock_until")
        val STRICT_APP_LIMIT_LOCK_DAY = longPreferencesKey("strict_app_limit_lock_day")
        val ADULT_FILTER_ENABLED = booleanPreferencesKey("adult_filter_enabled")
        val BROWSER_STUDY_MODE = booleanPreferencesKey("browser_study_mode")
        val YOUTUBE_STUDY_MODE = booleanPreferencesKey("youtube_study_mode")
        val BLOCK_IG_REELS = booleanPreferencesKey("block_ig_reels")
        val BLOCK_YT_SHORTS = booleanPreferencesKey("block_yt_shorts")
        val BLOCK_SNAP_SPOTLIGHT = booleanPreferencesKey("block_snap_spotlight")
        val BLOCK_FB_REELS = booleanPreferencesKey("block_fb_reels")

        val CURRENT_STREAK = intPreferencesKey("current_streak")
        val LONGEST_STREAK = intPreferencesKey("longest_streak")
        val LAST_STREAK_DAY = longPreferencesKey("last_streak_day")
        val FOCUS_COINS_ENABLED = booleanPreferencesKey("focus_coins_enabled")
        val FOCUS_COINS = intPreferencesKey("focus_coins")
        val SELECTED_MASCOT_BADGE = stringPreferencesKey("selected_mascot_badge")
        val UNLOCKED_BADGES_CSV = stringPreferencesKey("unlocked_badges_csv")
        val LAST_MILESTONE_BANNER_MS = longPreferencesKey("last_milestone_banner_ms")
        val USE_DYNAMIC_COLOR = booleanPreferencesKey("use_dynamic_color")
        val SOUND_EFFECTS_ENABLED = booleanPreferencesKey("sound_effects_enabled")
        val HAPTICS_ENABLED = booleanPreferencesKey("haptics_enabled")
        val ALARMS_ENABLED = booleanPreferencesKey("alarms_enabled")
        val POST_SESSION_NUDGE_PENDING = booleanPreferencesKey("post_session_nudge_pending")
        val LAST_COMPLETED_MINUTES = intPreferencesKey("last_completed_minutes")
    }

    val userPrefsFlow: Flow<UserPrefsState> = dataStore.data.map { prefs ->
        UserPrefsState(
            userName = prefs[Keys.USER_NAME] ?: "Krishna",
            discoverySource = prefs[Keys.DISCOVERY_SOURCE] ?: "",
            examName = prefs[Keys.EXAM_NAME] ?: "JEE Main",
            examYear = prefs[Keys.EXAM_YEAR] ?: 2027,
            dailyGoalMinutes = prefs[Keys.DAILY_GOAL_MINUTES] ?: 240,
            onboardingStep = prefs[Keys.ONBOARDING_STEP] ?: 0,
            onboardingCompleted = prefs[Keys.ONBOARDING_COMPLETED] ?: false,
            selectedTrack = enumValues<FocusTrack>().firstOrNull { it.name == prefs[Keys.SELECTED_TRACK] } ?: FocusTrack.LOFI_BEATS,
            isAudioPlaying = prefs[Keys.AUDIO_PLAYING] ?: false,
            audioVolume = prefs[Keys.AUDIO_VOLUME] ?: 0.6f,
            selectedTheme = enumValues<FocusTheme>().firstOrNull { it.name == prefs[Keys.SELECTED_THEME] } ?: FocusTheme.CALM_DARK,
            strictWebsiteLockUntilEpochMs = prefs[Keys.STRICT_WEBSITE_LOCK_UNTIL] ?: 0L,
            strictAppLimitLockEpochDay = prefs[Keys.STRICT_APP_LIMIT_LOCK_DAY] ?: 0L,
            adultFilterEnabled = prefs[Keys.ADULT_FILTER_ENABLED] ?: true,
            browserStudyModeEnabled = prefs[Keys.BROWSER_STUDY_MODE] ?: false,
            youtubeStudyModeEnabled = prefs[Keys.YOUTUBE_STUDY_MODE] ?: false,
            blockInstagramReels = prefs[Keys.BLOCK_IG_REELS] ?: true,
            blockYoutubeShorts = prefs[Keys.BLOCK_YT_SHORTS] ?: true,
            blockSnapchatSpotlight = prefs[Keys.BLOCK_SNAP_SPOTLIGHT] ?: true,
            blockFacebookReels = prefs[Keys.BLOCK_FB_REELS] ?: true,
            currentStreak = prefs[Keys.CURRENT_STREAK] ?: 0,
            longestStreak = prefs[Keys.LONGEST_STREAK] ?: 0,
            lastStreakEpochDay = prefs[Keys.LAST_STREAK_DAY] ?: 0L,
            focusCoinsEnabled = prefs[Keys.FOCUS_COINS_ENABLED] ?: true,
            focusCoins = prefs[Keys.FOCUS_COINS] ?: 0,
            selectedMascotBadge = prefs[Keys.SELECTED_MASCOT_BADGE] ?: "Scholar",
            unlockedBadgesCsv = prefs[Keys.UNLOCKED_BADGES_CSV] ?: "Scholar",
            lastMilestoneBannerEpochMs = prefs[Keys.LAST_MILESTONE_BANNER_MS] ?: 0L,
            useDynamicColor = prefs[Keys.USE_DYNAMIC_COLOR] ?: false,
            soundEffectsEnabled = prefs[Keys.SOUND_EFFECTS_ENABLED] ?: true,
            hapticsEnabled = prefs[Keys.HAPTICS_ENABLED] ?: true,
            alarmsEnabled = prefs[Keys.ALARMS_ENABLED] ?: true,
            postSessionNudgePending = prefs[Keys.POST_SESSION_NUDGE_PENDING] ?: false,
            lastCompletedMinutes = prefs[Keys.LAST_COMPLETED_MINUTES] ?: 0
        )
    }

    val activeTimerFlow: Flow<ActiveTimerSnapshot> = dataStore.data.map { prefs ->
        ActiveTimerSnapshot(
            activeSessionId = prefs[Keys.ACTIVE_SESSION_ID] ?: "",
            isRunning = prefs[Keys.TIMER_RUNNING] ?: false,
            isPaused = prefs[Keys.TIMER_PAUSED] ?: false,
            startEpochMs = prefs[Keys.TIMER_START_EPOCH_MS] ?: 0L,
            pauseStartedEpochMs = prefs[Keys.TIMER_PAUSE_STARTED_MS] ?: 0L,
            accumulatedPauseMs = prefs[Keys.TIMER_ACCUMULATED_PAUSE_MS] ?: 0L,
            mode = enumValues<TimerMode>().firstOrNull { it.name == prefs[Keys.TIMER_MODE] } ?: TimerMode.COUNTDOWN,
            targetDurationMs = prefs[Keys.TIMER_TARGET_MS] ?: (25 * 60_000L),
            pomodoroPhase = enumValues<PomodoroPhase>().firstOrNull { it.name == prefs[Keys.POMODORO_PHASE] } ?: PomodoroPhase.FOCUS,
            pomodoroCycle = prefs[Keys.POMODORO_CYCLE] ?: 1,
            pomodoroTotalCycles = prefs[Keys.POMODORO_TOTAL_CYCLES] ?: 4,
            pomodoroFocusMinutes = prefs[Keys.POMODORO_FOCUS_MIN] ?: 25,
            pomodoroShortBreakMinutes = prefs[Keys.POMODORO_SHORT_MIN] ?: 5,
            pomodoroLongBreakMinutes = prefs[Keys.POMODORO_LONG_MIN] ?: 15,
            pomodoroAutoTransition = prefs[Keys.POMODORO_AUTO_TRANSITION] ?: true,
            tagId = prefs[Keys.TIMER_TAG_ID] ?: 1L,
            isStrict = prefs[Keys.TIMER_STRICT] ?: false,
            hideHomeScreen = prefs[Keys.TIMER_HIDE_HOME] ?: false,
            blockProtection = prefs[Keys.TIMER_BLOCK_PROTECTION] ?: false,
            activeScheduleId = prefs[Keys.ACTIVE_SCHEDULE_ID] ?: 0L
        )
    }

    suspend fun getUserPrefsOnce(): UserPrefsState = userPrefsFlow.first()
    suspend fun getActiveTimerOnce(): ActiveTimerSnapshot = activeTimerFlow.first()

    suspend fun updateOnboardingStep(step: Int) {
        dataStore.edit { it[Keys.ONBOARDING_STEP] = step }
    }

    suspend fun saveProfile(
        userName: String,
        examName: String,
        examYear: Int,
        dailyGoalMinutes: Int,
        discoverySource: String? = null
    ) {
        dataStore.edit { prefs ->
            prefs[Keys.USER_NAME] = userName.ifBlank { "Krishna" }
            prefs[Keys.EXAM_NAME] = examName.ifBlank { "JEE Main" }
            prefs[Keys.EXAM_YEAR] = examYear
            prefs[Keys.DAILY_GOAL_MINUTES] = dailyGoalMinutes.coerceIn(30, 720)
            if (discoverySource != null) {
                prefs[Keys.DISCOVERY_SOURCE] = discoverySource
            }
        }
    }

    suspend fun completeOnboarding() {
        dataStore.edit { it[Keys.ONBOARDING_COMPLETED] = true }
    }

    suspend fun saveActiveTimer(snapshot: ActiveTimerSnapshot) {
        dataStore.edit { prefs ->
            prefs[Keys.ACTIVE_SESSION_ID] = snapshot.activeSessionId
            prefs[Keys.TIMER_RUNNING] = snapshot.isRunning
            prefs[Keys.TIMER_PAUSED] = snapshot.isPaused
            prefs[Keys.TIMER_START_EPOCH_MS] = snapshot.startEpochMs
            prefs[Keys.TIMER_PAUSE_STARTED_MS] = snapshot.pauseStartedEpochMs
            prefs[Keys.TIMER_ACCUMULATED_PAUSE_MS] = snapshot.accumulatedPauseMs
            prefs[Keys.TIMER_MODE] = snapshot.mode.name
            prefs[Keys.TIMER_TARGET_MS] = snapshot.targetDurationMs
            prefs[Keys.POMODORO_PHASE] = snapshot.pomodoroPhase.name
            prefs[Keys.POMODORO_CYCLE] = snapshot.pomodoroCycle
            prefs[Keys.POMODORO_TOTAL_CYCLES] = snapshot.pomodoroTotalCycles
            prefs[Keys.POMODORO_FOCUS_MIN] = snapshot.pomodoroFocusMinutes
            prefs[Keys.POMODORO_SHORT_MIN] = snapshot.pomodoroShortBreakMinutes
            prefs[Keys.POMODORO_LONG_MIN] = snapshot.pomodoroLongBreakMinutes
            prefs[Keys.POMODORO_AUTO_TRANSITION] = snapshot.pomodoroAutoTransition
            prefs[Keys.TIMER_TAG_ID] = snapshot.tagId
            prefs[Keys.TIMER_STRICT] = snapshot.isStrict
            prefs[Keys.TIMER_HIDE_HOME] = snapshot.hideHomeScreen
            prefs[Keys.TIMER_BLOCK_PROTECTION] = snapshot.blockProtection
            prefs[Keys.ACTIVE_SCHEDULE_ID] = snapshot.activeScheduleId
        }
    }

    suspend fun clearActiveTimerKeepConfig() {
        dataStore.edit { prefs ->
            prefs[Keys.ACTIVE_SESSION_ID] = ""
            prefs[Keys.TIMER_RUNNING] = false
            prefs[Keys.TIMER_PAUSED] = false
            prefs[Keys.TIMER_START_EPOCH_MS] = 0L
            prefs[Keys.TIMER_PAUSE_STARTED_MS] = 0L
            prefs[Keys.TIMER_ACCUMULATED_PAUSE_MS] = 0L
            prefs[Keys.POMODORO_PHASE] = PomodoroPhase.FOCUS.name
            prefs[Keys.POMODORO_CYCLE] = 1
            prefs[Keys.TIMER_STRICT] = false
            prefs[Keys.TIMER_HIDE_HOME] = false
            prefs[Keys.TIMER_BLOCK_PROTECTION] = false
            prefs[Keys.ACTIVE_SCHEDULE_ID] = 0L
        }
    }

    suspend fun setAudioSettings(track: FocusTrack, playing: Boolean, volume: Float) {
        dataStore.edit { prefs ->
            prefs[Keys.SELECTED_TRACK] = track.name
            prefs[Keys.AUDIO_PLAYING] = playing
            prefs[Keys.AUDIO_VOLUME] = volume.coerceIn(0f, 1f)
        }
    }

    suspend fun setFocusTheme(theme: FocusTheme) {
        dataStore.edit { it[Keys.SELECTED_THEME] = theme.name }
    }

    suspend fun setStrictWebsiteLockUntil(epochMs: Long) {
        dataStore.edit { it[Keys.STRICT_WEBSITE_LOCK_UNTIL] = epochMs }
    }

    suspend fun setStrictAppLimitLockDay(epochDay: Long) {
        dataStore.edit { it[Keys.STRICT_APP_LIMIT_LOCK_DAY] = epochDay }
    }

    suspend fun setBlockingToggles(
        adultFilter: Boolean? = null,
        browserStudyMode: Boolean? = null,
        youtubeStudyMode: Boolean? = null,
        igReels: Boolean? = null,
        ytShorts: Boolean? = null,
        snapSpotlight: Boolean? = null,
        fbReels: Boolean? = null
    ) {
        dataStore.edit { prefs ->
            adultFilter?.let { prefs[Keys.ADULT_FILTER_ENABLED] = it }
            browserStudyMode?.let { prefs[Keys.BROWSER_STUDY_MODE] = it }
            youtubeStudyMode?.let { prefs[Keys.YOUTUBE_STUDY_MODE] = it }
            igReels?.let { prefs[Keys.BLOCK_IG_REELS] = it }
            ytShorts?.let { prefs[Keys.BLOCK_YT_SHORTS] = it }
            snapSpotlight?.let { prefs[Keys.BLOCK_SNAP_SPOTLIGHT] = it }
            fbReels?.let { prefs[Keys.BLOCK_FB_REELS] = it }
        }
    }

    suspend fun recordCompletionRewards(
        epochDay: Long,
        focusedMinutes: Int,
        addCoins: Boolean
    ) {
        dataStore.edit { prefs ->
            val lastDay = prefs[Keys.LAST_STREAK_DAY] ?: 0L
            val curStreak = prefs[Keys.CURRENT_STREAK] ?: 0
            val newStreak = when {
                lastDay == epochDay -> curStreak.coerceAtLeast(1)
                lastDay == epochDay - 1L -> curStreak + 1
                else -> 1
            }
            val longest = maxOf(prefs[Keys.LONGEST_STREAK] ?: 0, newStreak)
            prefs[Keys.CURRENT_STREAK] = newStreak
            prefs[Keys.LONGEST_STREAK] = longest
            prefs[Keys.LAST_STREAK_DAY] = epochDay
            if (addCoins && (prefs[Keys.FOCUS_COINS_ENABLED] ?: true)) {
                prefs[Keys.FOCUS_COINS] = (prefs[Keys.FOCUS_COINS] ?: 0) + focusedMinutes.coerceAtLeast(0)
            }
            prefs[Keys.POST_SESSION_NUDGE_PENDING] = true
            prefs[Keys.LAST_COMPLETED_MINUTES] = focusedMinutes
        }
    }

    suspend fun resetStreak() {
        dataStore.edit { prefs ->
            prefs[Keys.CURRENT_STREAK] = 0
        }
    }

    suspend fun dismissPostSessionNudge() {
        dataStore.edit { it[Keys.POST_SESSION_NUDGE_PENDING] = false }
    }

    suspend fun markMilestoneBannerShown(nowMs: Long) {
        dataStore.edit { it[Keys.LAST_MILESTONE_BANNER_MS] = nowMs }
    }

    suspend fun unlockAndSelectBadge(badge: String, cost: Int) {
        dataStore.edit { prefs ->
            val currentCsv = prefs[Keys.UNLOCKED_BADGES_CSV] ?: "Scholar"
            val set = currentCsv.split(",").filter { it.isNotBlank() }.toMutableSet()
            if (set.contains(badge)) {
                prefs[Keys.SELECTED_MASCOT_BADGE] = badge
            } else {
                val coins = prefs[Keys.FOCUS_COINS] ?: 0
                if (coins >= cost) {
                    prefs[Keys.FOCUS_COINS] = coins - cost
                    set.add(badge)
                    prefs[Keys.UNLOCKED_BADGES_CSV] = set.joinToString(",")
                    prefs[Keys.SELECTED_MASCOT_BADGE] = badge
                }
            }
        }
    }

    suspend fun updateAppSettings(
        useDynamicColor: Boolean? = null,
        soundEffects: Boolean? = null,
        haptics: Boolean? = null,
        alarms: Boolean? = null,
        focusCoinsEnabled: Boolean? = null
    ) {
        dataStore.edit { prefs ->
            useDynamicColor?.let { prefs[Keys.USE_DYNAMIC_COLOR] = it }
            soundEffects?.let { prefs[Keys.SOUND_EFFECTS_ENABLED] = it }
            haptics?.let { prefs[Keys.HAPTICS_ENABLED] = it }
            alarms?.let { prefs[Keys.ALARMS_ENABLED] = it }
            focusCoinsEnabled?.let { prefs[Keys.FOCUS_COINS_ENABLED] = it }
        }
    }

    suspend fun clearAllPreferences() {
        dataStore.edit { it.clear() }
    }
}
