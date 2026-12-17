package com.example.ui.viewmodel

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.audio.FocusAudioEngine
import com.example.data.local.ActiveTimerSnapshot
import com.example.data.local.AllowlistedDomainEntity
import com.example.data.local.AppRuleEntity
import com.example.data.local.BlockedDomainEntity
import com.example.data.local.FocusSessionEntity
import com.example.data.local.FocusTagEntity
import com.example.data.local.StudyChannelEntity
import com.example.data.local.StudyScheduleEntity
import com.example.data.local.StudyStampEntity
import com.example.data.local.UserPrefsState
import com.example.data.repository.DailyCategorySplit
import com.example.data.repository.InstalledAppUsage
import com.example.data.repository.RegainLocalRepository
import com.example.data.repository.UsageStatsRepository
import com.example.domain.AppCategory
import com.example.domain.FocusTheme
import com.example.domain.FocusTrack
import com.example.domain.PomodoroPhase
import com.example.domain.ScheduleStatus
import com.example.domain.TimeUtils
import com.example.domain.TimerMode
import com.example.services.FocusTimerService
import com.example.services.ScheduleAlarmScheduler
import com.example.util.PermissionHealthSnapshot
import com.example.util.PermissionUtils
import com.example.widget.RegainWidgetProvider
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File

data class PendingStampPrompt(
    val sessionId: Long,
    val tagName: String,
    val tagColorHex: Long,
    val durationMinutes: Int
)

class RegainViewModel @JvmOverloads constructor(
    application: Application
) : AndroidViewModel(application) {

    val localRepo = RegainLocalRepository(application)
    val usageRepo = UsageStatsRepository(application)

    val userPrefsLoaded: StateFlow<UserPrefsState?> = localRepo.userPrefs
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val userPrefs: StateFlow<UserPrefsState> = localRepo.userPrefs
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), UserPrefsState())

    val activeTimer: StateFlow<ActiveTimerSnapshot> = localRepo.activeTimer
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), ActiveTimerSnapshot())

    val tags: StateFlow<List<FocusTagEntity>> = localRepo.tags
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val sessions: StateFlow<List<FocusSessionEntity>> = localRepo.sessions
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val schedules: StateFlow<List<StudyScheduleEntity>> = localRepo.schedules
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val appRules: StateFlow<List<AppRuleEntity>> = localRepo.appRules
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val blockedDomains: StateFlow<List<BlockedDomainEntity>> = localRepo.blockedDomains
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allowlistedDomains: StateFlow<List<AllowlistedDomainEntity>> = localRepo.allowlistedDomains
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val studyChannels: StateFlow<List<StudyChannelEntity>> = localRepo.studyChannels
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val studyStamps: StateFlow<List<StudyStampEntity>> = localRepo.studyStamps
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val todayFocusMs: StateFlow<Long> = localRepo.observeTodayFocusMs()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0L)

    private val _nowMs = MutableStateFlow(System.currentTimeMillis())
    val nowMs: StateFlow<Long> = _nowMs.asStateFlow()

    private val _installedApps = MutableStateFlow<List<InstalledAppUsage>>(emptyList())
    val installedApps: StateFlow<List<InstalledAppUsage>> = _installedApps.asStateFlow()

    private val _usagePermissionGranted = MutableStateFlow(false)
    val usagePermissionGranted: StateFlow<Boolean> = _usagePermissionGranted.asStateFlow()

    private val _weeklyCategorySplit = MutableStateFlow<List<DailyCategorySplit>>(emptyList())
    val weeklyCategorySplit: StateFlow<List<DailyCategorySplit>> = _weeklyCategorySplit.asStateFlow()

    private val _permissionHealth = MutableStateFlow(PermissionUtils.checkAll(application))
    val permissionHealth: StateFlow<PermissionHealthSnapshot> = _permissionHealth.asStateFlow()

    private val _pendingStampPrompt = MutableStateFlow<PendingStampPrompt?>(null)
    val pendingStampPrompt: StateFlow<PendingStampPrompt?> = _pendingStampPrompt.asStateFlow()

    private val _statusBanner = MutableStateFlow<String?>(null)
    val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

    init {
        viewModelScope.launch {
            localRepo.ensureMidnightReset()
            refreshUsageAndPermissions()
        }
        viewModelScope.launch {
            while (isActive) {
                _nowMs.value = System.currentTimeMillis()
                delay(1000L)
            }
        }
    }

    fun refreshUsageAndPermissions() {
        viewModelScope.launch {
            _permissionHealth.value = PermissionUtils.checkAll(getApplication())
            val (apps, granted) = usageRepo.loadAppsAndUsage()
            _installedApps.value = apps
            _usagePermissionGranted.value = granted
            _weeklyCategorySplit.value = usageRepo.loadWeeklyCategorySplit(apps, granted)
        }
    }

    fun clearStatusBanner() {
        _statusBanner.value = null
    }

    fun showStatus(message: String) {
        _statusBanner.value = message
    }

    // --- Onboarding ---
    fun setOnboardingStep(step: Int) {
        viewModelScope.launch { localRepo.prefs.updateOnboardingStep(step) }
    }

    fun saveOnboardingProfile(
        userName: String,
        examName: String,
        examYear: Int,
        dailyGoalMinutes: Int,
        discoverySource: String?
    ) {
        viewModelScope.launch {
            localRepo.prefs.saveProfile(userName, examName, examYear, dailyGoalMinutes, discoverySource)
        }
    }

    fun finishOnboarding(dailyGoalMinutes: Int) {
        viewModelScope.launch {
            localRepo.createInitialScheduleForGoal(dailyGoalMinutes)
            localRepo.schedules.let {
                // Schedule alarms for created blocks
                val created = com.example.data.local.RegainDatabase.getInstance(getApplication())
                    .studyScheduleDao().getAllOnce()
                created.forEach { ScheduleAlarmScheduler.scheduleNextAlarm(getApplication(), it) }
            }
            localRepo.prefs.completeOnboarding()
            RegainWidgetProvider.refreshAll(getApplication())
        }
    }

    // --- Focus Timer Engine ---
    fun startFocusSession(
        mode: TimerMode,
        durationMinutes: Int,
        tagId: Long,
        isStrict: Boolean,
        hideHomeScreen: Boolean,
        blockProtection: Boolean,
        playMusic: Boolean,
        scheduleId: Long = 0L
    ) {
        viewModelScope.launch {
            val now = System.currentTimeMillis()
            val current = localRepo.prefs.getActiveTimerOnce()
            val targetMs = when (mode) {
                TimerMode.STOPWATCH -> 0L
                TimerMode.POMODORO -> current.pomodoroFocusMinutes * 60_000L
                TimerMode.COUNTDOWN -> durationMinutes.coerceIn(1, 720) * 60_000L
            }

            localRepo.prefs.saveActiveTimer(
                current.copy(
                    activeSessionId = "focus_$now",
                    isRunning = true,
                    isPaused = false,
                    startEpochMs = now,
                    pauseStartedEpochMs = 0L,
                    accumulatedPauseMs = 0L,
                    mode = mode,
                    targetDurationMs = targetMs,
                    pomodoroPhase = PomodoroPhase.FOCUS,
                    pomodoroCycle = 1,
                    tagId = tagId,
                    isStrict = isStrict,
                    hideHomeScreen = hideHomeScreen,
                    blockProtection = blockProtection,
                    activeScheduleId = scheduleId
                )
            )
            if (scheduleId > 0L) {
                localRepo.updateScheduleStatus(scheduleId, ScheduleStatus.RUNNING)
            }
            val uPrefs = localRepo.prefs.getUserPrefsOnce()
            if (playMusic) {
                localRepo.prefs.setAudioSettings(uPrefs.selectedTrack, true, uPrefs.audioVolume)
                FocusAudioEngine.start(uPrefs.selectedTrack, uPrefs.audioVolume)
            }
            FocusTimerService.start(getApplication())
            RegainWidgetProvider.refreshAll(getApplication())
        }
    }

    fun pauseActiveSession() {
        viewModelScope.launch {
            val snap = localRepo.prefs.getActiveTimerOnce()
            if (!snap.isRunning || snap.isPaused || snap.isStrict) return@launch
            localRepo.prefs.saveActiveTimer(
                snap.copy(isPaused = true, pauseStartedEpochMs = System.currentTimeMillis())
            )
            FocusAudioEngine.stop()
            FocusTimerService.sendAction(getApplication(), FocusTimerService.ACTION_PAUSE)
        }
    }

    fun resumeActiveSession() {
        viewModelScope.launch {
            val snap = localRepo.prefs.getActiveTimerOnce()
            if (!snap.isRunning || !snap.isPaused) return@launch
            val extraPause = (System.currentTimeMillis() - snap.pauseStartedEpochMs).coerceAtLeast(0L)
            localRepo.prefs.saveActiveTimer(
                snap.copy(
                    isPaused = false,
                    pauseStartedEpochMs = 0L,
                    accumulatedPauseMs = snap.accumulatedPauseMs + extraPause
                )
            )
            val uPrefs = localRepo.prefs.getUserPrefsOnce()
            if (uPrefs.isAudioPlaying) {
                FocusAudioEngine.start(uPrefs.selectedTrack, uPrefs.audioVolume)
            }
            FocusTimerService.sendAction(getApplication(), FocusTimerService.ACTION_RESUME)
        }
    }

    fun stopActiveSession(onShortDiscard: () -> Unit = {}) {
        viewModelScope.launch {
            val snap = localRepo.prefs.getActiveTimerOnce()
            if (!snap.isRunning) return@launch
            val now = System.currentTimeMillis()
            val activeMs = localRepo.computeActiveElapsedMs(snap, now)
            if (snap.isStrict && snap.mode != TimerMode.STOPWATCH && activeMs < snap.targetDurationMs) {
                _statusBanner.value = "Strict Mode is locked until the countdown finishes."
                return@launch
            }
            val savedId = localRepo.finalizeActiveSession(now)
            FocusAudioEngine.stop()
            FocusTimerService.sendAction(getApplication(), FocusTimerService.ACTION_STOP)
            RegainWidgetProvider.refreshAll(getApplication())

            if (savedId == null) {
                // Rule C.3: <= 60s discards straight to Home without celebration or stamp screen
                onShortDiscard()
            } else {
                val uPrefs = localRepo.prefs.getUserPrefsOnce()
                if (uPrefs.soundEffectsEnabled) {
                    FocusAudioEngine.playCompletionChime()
                }
                val tag = tags.value.firstOrNull { it.id == snap.tagId }
                _pendingStampPrompt.value = PendingStampPrompt(
                    sessionId = savedId,
                    tagName = tag?.name ?: "Focus",
                    tagColorHex = tag?.colorHex ?: 0xFFF59E0B,
                    durationMinutes = (activeMs / 60_000L).toInt().coerceAtLeast(1)
                )
            }
        }
    }

    fun updatePomodoroSettings(
        focusMin: Int,
        shortBreakMin: Int,
        longBreakMin: Int,
        cycles: Int,
        autoTransition: Boolean
    ) {
        viewModelScope.launch {
            val current = localRepo.prefs.getActiveTimerOnce()
            localRepo.prefs.saveActiveTimer(
                current.copy(
                    pomodoroFocusMinutes = focusMin.coerceIn(10, 90),
                    pomodoroShortBreakMinutes = shortBreakMin.coerceIn(2, 30),
                    pomodoroLongBreakMinutes = longBreakMin.coerceIn(5, 60),
                    pomodoroTotalCycles = cycles.coerceIn(1, 8),
                    pomodoroAutoTransition = autoTransition
                )
            )
        }
    }

    fun selectTag(tagId: Long) {
        viewModelScope.launch {
            val current = localRepo.prefs.getActiveTimerOnce()
            localRepo.prefs.saveActiveTimer(current.copy(tagId = tagId))
        }
    }

    fun saveTag(id: Long = 0L, name: String, colorHex: Long) {
        viewModelScope.launch { localRepo.addOrUpdateTag(id, name, colorHex) }
    }

    fun deleteTag(id: Long) {
        viewModelScope.launch { localRepo.deleteTag(id) }
    }

    fun deleteSession(id: Long) {
        viewModelScope.launch { localRepo.deleteSession(id) }
    }

    // --- Study Stamps ---
    fun createTempStampFile(): File = localRepo.createTempStampCaptureFile()

    fun saveStudyStamp(sourceUri: Uri?, note: String) {
        val prompt = _pendingStampPrompt.value ?: return
        viewModelScope.launch {
            localRepo.saveStudyStampFromUri(
                sessionId = prompt.sessionId,
                sourceUri = sourceUri,
                tagName = prompt.tagName,
                tagColorHex = prompt.tagColorHex,
                durationMinutes = prompt.durationMinutes,
                note = note
            )
            _pendingStampPrompt.value = null
            _statusBanner.value = "Desk Stamp saved locally to your Stamp Book."
        }
    }

    fun dismissStampPrompt() {
        _pendingStampPrompt.value = null
    }

    // --- Focus Audio & Themes ---
    fun selectAudioTrack(track: FocusTrack) {
        viewModelScope.launch {
            val uPrefs = localRepo.prefs.getUserPrefsOnce()
            localRepo.prefs.setAudioSettings(track, true, uPrefs.audioVolume)
            FocusAudioEngine.start(track, uPrefs.audioVolume)
        }
    }

    fun toggleAudioPlayPause() {
        viewModelScope.launch {
            val uPrefs = localRepo.prefs.getUserPrefsOnce()
            val next = !uPrefs.isAudioPlaying
            localRepo.prefs.setAudioSettings(uPrefs.selectedTrack, next, uPrefs.audioVolume)
            if (next) FocusAudioEngine.start(uPrefs.selectedTrack, uPrefs.audioVolume)
            else FocusAudioEngine.stop()
        }
    }

    fun setAudioVolume(vol: Float) {
        viewModelScope.launch {
            val uPrefs = localRepo.prefs.getUserPrefsOnce()
            localRepo.prefs.setAudioSettings(uPrefs.selectedTrack, uPrefs.isAudioPlaying, vol)
            FocusAudioEngine.setVolume(vol)
        }
    }

    fun setFocusTheme(theme: FocusTheme) {
        viewModelScope.launch { localRepo.prefs.setFocusTheme(theme) }
    }

    // --- App Blocker & Categorization ---
    fun setAppCategory(pkg: String, appName: String, category: AppCategory) {
        viewModelScope.launch {
            localRepo.setAppCategory(pkg, appName, category)
            refreshUsageAndPermissions()
        }
    }

    fun toggleAppFocusBlock(app: InstalledAppUsage) {
        viewModelScope.launch {
            val existing = appRules.value.firstOrNull { it.packageName == app.packageName }
            val nextBlocked = !(existing?.isBlockedInFocus ?: app.isBlockedInFocus)
            localRepo.upsertAppRule(
                AppRuleEntity(
                    packageName = app.packageName,
                    appName = app.appName,
                    category = app.category.name,
                    isBlockedInFocus = nextBlocked,
                    dailyLimitMinutes = existing?.dailyLimitMinutes ?: app.dailyLimitMinutes,
                    usedTodayMillis = existing?.usedTodayMillis ?: (app.usedTodayMinutes * 60_000L),
                    lastResetEpochDay = TimeUtils.currentEpochDay()
                )
            )
            refreshUsageAndPermissions()
        }
    }

    fun setAppDailyLimit(app: InstalledAppUsage, limitMinutes: Int) {
        viewModelScope.launch {
            val uPrefs = localRepo.prefs.getUserPrefsOnce()
            val today = TimeUtils.currentEpochDay()
            if (uPrefs.strictAppLimitLockEpochDay == today && limitMinutes > app.dailyLimitMinutes) {
                _statusBanner.value = "Strict App Limit Lock is active until midnight."
                return@launch
            }
            val existing = appRules.value.firstOrNull { it.packageName == app.packageName }
            localRepo.upsertAppRule(
                AppRuleEntity(
                    packageName = app.packageName,
                    appName = app.appName,
                    category = app.category.name,
                    isBlockedInFocus = existing?.isBlockedInFocus ?: app.isBlockedInFocus,
                    dailyLimitMinutes = limitMinutes.coerceIn(0, 360),
                    usedTodayMillis = existing?.usedTodayMillis ?: (app.usedTodayMinutes * 60_000L),
                    lastResetEpochDay = today
                )
            )
            refreshUsageAndPermissions()
        }
    }

    fun lockDailyLimitsForToday() {
        viewModelScope.launch {
            localRepo.prefs.setStrictAppLimitLockDay(TimeUtils.currentEpochDay())
            _statusBanner.value = "Daily App Limits locked until local midnight."
        }
    }

    // --- Short Feeds, Websites & YouTube Study Mode ---
    fun setBlockingToggles(
        adultFilter: Boolean? = null,
        browserStudyMode: Boolean? = null,
        youtubeStudyMode: Boolean? = null,
        igReels: Boolean? = null,
        ytShorts: Boolean? = null,
        snapSpotlight: Boolean? = null,
        fbReels: Boolean? = null
    ) {
        viewModelScope.launch {
            val uPrefs = localRepo.prefs.getUserPrefsOnce()
            if (adultFilter == false && uPrefs.strictWebsiteLockUntilEpochMs > System.currentTimeMillis()) {
                _statusBanner.value = "Strict Website Lock prevents disabling the Adult Filter until expiry."
                return@launch
            }
            localRepo.prefs.setBlockingToggles(
                adultFilter = adultFilter,
                browserStudyMode = browserStudyMode,
                youtubeStudyMode = youtubeStudyMode,
                igReels = igReels,
                ytShorts = ytShorts,
                snapSpotlight = snapSpotlight,
                fbReels = fbReels
            )
        }
    }

    fun addBlockedDomain(domain: String) {
        viewModelScope.launch { localRepo.addBlockedDomain(domain) }
    }

    fun removeBlockedDomain(domain: String) {
        viewModelScope.launch {
            val uPrefs = localRepo.prefs.getUserPrefsOnce()
            if (uPrefs.strictWebsiteLockUntilEpochMs > System.currentTimeMillis()) {
                _statusBanner.value = "Strict Website Lock active — domains cannot be removed until lock expires."
                return@launch
            }
            localRepo.removeBlockedDomain(domain)
        }
    }

    fun engageStrictWebsiteLock(days: Int) {
        viewModelScope.launch {
            val until = System.currentTimeMillis() + days * 24L * 3600_000L
            localRepo.prefs.setStrictWebsiteLockUntil(until)
            _statusBanner.value = "Irreversible Strict Website Lock committed for $days day(s)."
        }
    }

    fun addAllowlistedDomain(domain: String, label: String) {
        viewModelScope.launch { localRepo.addAllowlistedDomain(domain, label) }
    }

    fun removeAllowlistedDomain(domain: String) {
        viewModelScope.launch { localRepo.removeAllowlistedDomain(domain) }
    }

    fun saveStudyChannel(channel: StudyChannelEntity) {
        viewModelScope.launch { localRepo.saveStudyChannel(channel) }
    }

    fun deleteStudyChannel(id: Long) {
        viewModelScope.launch { localRepo.deleteStudyChannel(id) }
    }

    // --- Schedules ---
    fun saveSchedule(schedule: StudyScheduleEntity) {
        viewModelScope.launch {
            val savedId = localRepo.saveSchedule(schedule)
            val withId = if (schedule.id == 0L) schedule.copy(id = savedId) else schedule
            ScheduleAlarmScheduler.scheduleNextAlarm(getApplication(), withId)
        }
    }

    fun deleteSchedule(id: Long) {
        viewModelScope.launch {
            ScheduleAlarmScheduler.cancelAlarm(getApplication(), id)
            localRepo.deleteSchedule(id)
        }
    }

    fun snoozeSchedule(schedule: StudyScheduleEntity, minutes: Int) {
        viewModelScope.launch {
            val until = System.currentTimeMillis() + minutes * 60_000L
            val updated = schedule.copy(
                snoozedUntilEpochMs = until,
                status = ScheduleStatus.UPCOMING.name
            )
            localRepo.saveSchedule(updated)
            ScheduleAlarmScheduler.scheduleNextAlarm(getApplication(), updated)
            _statusBanner.value = "Snoozed '${schedule.title}' by ${minutes}m."
        }
    }

    fun pauseScheduledSessionWithStreakReset(schedule: StudyScheduleEntity) {
        viewModelScope.launch {
            localRepo.updateScheduleStatus(schedule.id, ScheduleStatus.PAUSED)
            localRepo.prefs.resetStreak()
            val snap = localRepo.prefs.getActiveTimerOnce()
            if (snap.isRunning && snap.activeScheduleId == schedule.id) {
                localRepo.prefs.saveActiveTimer(
                    snap.copy(isPaused = true, pauseStartedEpochMs = System.currentTimeMillis())
                )
                FocusTimerService.sendAction(getApplication(), FocusTimerService.ACTION_PAUSE)
            }
            _statusBanner.value = "Scheduled block paused. Streak reset."
        }
    }

    // --- Gamification & Settings ---
    fun dismissPostSessionNudge() {
        viewModelScope.launch { localRepo.prefs.dismissPostSessionNudge() }
    }

    fun markMilestoneShown() {
        viewModelScope.launch { localRepo.prefs.markMilestoneBannerShown(System.currentTimeMillis()) }
    }

    fun unlockOrSelectBadge(badge: String, cost: Int) {
        viewModelScope.launch { localRepo.prefs.unlockAndSelectBadge(badge, cost) }
    }

    fun updateSettings(
        useDynamicColor: Boolean? = null,
        soundEffects: Boolean? = null,
        haptics: Boolean? = null,
        alarms: Boolean? = null,
        focusCoinsEnabled: Boolean? = null
    ) {
        viewModelScope.launch {
            localRepo.prefs.updateAppSettings(useDynamicColor, soundEffects, haptics, alarms, focusCoinsEnabled)
        }
    }

    suspend fun buildBackupJson(): String = localRepo.exportBackupJson()

    suspend fun restoreBackupJson(raw: String): Result<Int> = localRepo.importBackupJson(raw)

    fun clearAllLocalData(onResult: (Boolean) -> Unit) {
        viewModelScope.launch {
            val cleared = localRepo.clearAllLocalData()
            onResult(cleared)
        }
    }
}
