package com.example.services

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import com.example.MainActivity
import com.example.R
import com.example.audio.FocusAudioEngine
import com.example.data.local.ActiveTimerSnapshot
import com.example.data.repository.RegainLocalRepository
import com.example.domain.PomodoroPhase
import com.example.domain.TimeUtils
import com.example.domain.TimerMode
import com.example.widget.RegainWidgetProvider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class FocusTimerService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private lateinit var repository: RegainLocalRepository
    private var tickerJob: Job? = null

    override fun onCreate() {
        super.onCreate()
        repository = RegainLocalRepository(this)
        ensureChannels()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START -> {
                startForegroundWithNotification("Focus session active", "Stay locked in, Krishna")
                startTicker()
            }
            ACTION_PAUSE -> {
                serviceScope.launch {
                    val snap = repository.prefs.getActiveTimerOnce()
                    if (snap.isRunning && !snap.isPaused && !snap.isStrict) {
                        repository.prefs.saveActiveTimer(
                            snap.copy(isPaused = true, pauseStartedEpochMs = System.currentTimeMillis())
                        )
                        FocusAudioEngine.stop()
                    }
                }
            }
            ACTION_RESUME -> {
                serviceScope.launch {
                    val snap = repository.prefs.getActiveTimerOnce()
                    if (snap.isRunning && snap.isPaused) {
                        val extraPause = (System.currentTimeMillis() - snap.pauseStartedEpochMs).coerceAtLeast(0L)
                        repository.prefs.saveActiveTimer(
                            snap.copy(
                                isPaused = false,
                                pauseStartedEpochMs = 0L,
                                accumulatedPauseMs = snap.accumulatedPauseMs + extraPause
                            )
                        )
                        val prefs = repository.prefs.getUserPrefsOnce()
                        if (prefs.isAudioPlaying) {
                            FocusAudioEngine.start(prefs.selectedTrack, prefs.audioVolume)
                        }
                    }
                }
            }
            ACTION_STOP -> {
                serviceScope.launch {
                    val snap = repository.prefs.getActiveTimerOnce()
                    if (snap.isStrict && snap.isRunning) return@launch
                    repository.finalizeActiveSession()
                    FocusAudioEngine.stop()
                    RegainWidgetProvider.refreshAll(this@FocusTimerService)
                    stopSelf()
                }
            }
            else -> {
                // Service restarted by START_STICKY after process kill
                serviceScope.launch {
                    val snap = repository.prefs.getActiveTimerOnce()
                    if (snap.isRunning) {
                        startForegroundWithNotification("Focus session restored", "Continuing where you left off")
                        startTicker()
                    } else {
                        stopSelf()
                    }
                }
            }
        }
        return START_STICKY
    }

    private fun startTicker() {
        tickerJob?.cancel()
        tickerJob = serviceScope.launch {
            while (isActive) {
                val snap = repository.prefs.getActiveTimerOnce()
                if (!snap.isRunning) {
                    FocusAudioEngine.stop()
                    stopSelf()
                    break
                }

                val now = System.currentTimeMillis()
                val activeMs = repository.computeActiveElapsedMs(snap, now)

                when (snap.mode) {
                    TimerMode.COUNTDOWN -> {
                        val remaining = (snap.targetDurationMs - activeMs).coerceAtLeast(0L)
                        val subtitle = if (snap.isPaused) "Paused • ${TimeUtils.formatDurationHms(remaining)}"
                        else "${TimeUtils.formatDurationHms(remaining)} remaining"
                        updateNotification(
                            if (snap.isStrict) "Strict Focus Active" else "Focus Timer Running",
                            subtitle,
                            snap
                        )
                        if (remaining == 0L && !snap.isPaused) {
                            onTimerTargetReached(snap)
                            break
                        }
                    }
                    TimerMode.STOPWATCH -> {
                        val subtitle = if (snap.isPaused) "Paused • ${TimeUtils.formatDurationHms(activeMs)}"
                        else "${TimeUtils.formatDurationHms(activeMs)} elapsed"
                        updateNotification(
                            if (snap.isStrict) "Strict Stopwatch Active" else "Stopwatch Running",
                            subtitle,
                            snap
                        )
                    }
                    TimerMode.POMODORO -> {
                        val remaining = (snap.targetDurationMs - activeMs).coerceAtLeast(0L)
                        val subtitle = "${snap.pomodoroPhase.label} (${snap.pomodoroCycle}/${snap.pomodoroTotalCycles}) • ${TimeUtils.formatDurationHms(remaining)}"
                        updateNotification("Pomodoro Focus", subtitle, snap)
                        if (remaining == 0L && !snap.isPaused) {
                            handlePomodoroTransition(snap)
                        }
                    }
                }
                delay(1000L)
            }
        }
    }

    private suspend fun handlePomodoroTransition(snap: ActiveTimerSnapshot) {
        val prefs = repository.prefs.getUserPrefsOnce()
        if (prefs.soundEffectsEnabled) {
            FocusAudioEngine.playCompletionChime()
        }
        sendCycleNotification(snap.pomodoroPhase)

        if (snap.pomodoroPhase == PomodoroPhase.FOCUS) {
            // Log completed focus cycle immediately
            val now = System.currentTimeMillis()
            val finishedId = repository.finalizeActiveSession(now)
            RegainWidgetProvider.refreshAll(this)

            val isLongBreak = snap.pomodoroCycle >= snap.pomodoroTotalCycles
            val nextPhase = if (isLongBreak) PomodoroPhase.LONG_BREAK else PomodoroPhase.SHORT_BREAK
            val nextDurationMin = if (isLongBreak) snap.pomodoroLongBreakMinutes else snap.pomodoroShortBreakMinutes

            if (snap.pomodoroAutoTransition) {
                repository.prefs.saveActiveTimer(
                    snap.copy(
                        activeSessionId = "pomo_${now}",
                        isRunning = true,
                        isPaused = false,
                        startEpochMs = now,
                        pauseStartedEpochMs = 0L,
                        accumulatedPauseMs = 0L,
                        targetDurationMs = nextDurationMin * 60_000L,
                        pomodoroPhase = nextPhase
                    )
                )
            } else if (finishedId != null) {
                FocusAudioEngine.stop()
                stopSelf()
            }
        } else {
            // Break ended -> next focus cycle or stop after long break
            if (snap.pomodoroPhase == PomodoroPhase.LONG_BREAK) {
                repository.prefs.clearActiveTimerKeepConfig()
                FocusAudioEngine.stop()
                stopSelf()
            } else {
                val now = System.currentTimeMillis()
                repository.prefs.saveActiveTimer(
                    snap.copy(
                        activeSessionId = "pomo_focus_${now}",
                        isRunning = true,
                        isPaused = false,
                        startEpochMs = now,
                        pauseStartedEpochMs = 0L,
                        accumulatedPauseMs = 0L,
                        targetDurationMs = snap.pomodoroFocusMinutes * 60_000L,
                        pomodoroPhase = PomodoroPhase.FOCUS,
                        pomodoroCycle = (snap.pomodoroCycle + 1).coerceAtMost(snap.pomodoroTotalCycles)
                    )
                )
            }
        }
    }

    private suspend fun onTimerTargetReached(snap: ActiveTimerSnapshot) {
        val prefs = repository.prefs.getUserPrefsOnce()
        if (prefs.soundEffectsEnabled) {
            FocusAudioEngine.playCompletionChime()
        }
        repository.finalizeActiveSession()
        FocusAudioEngine.stop()
        RegainWidgetProvider.refreshAll(this)
        sendCompletionNotification()
        stopSelf()
    }

    private fun startForegroundWithNotification(title: String, body: String) {
        val notification = buildNotification(title, body, null)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(NOTIF_ID_TIMER, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(NOTIF_ID_TIMER, notification)
        }
    }

    private fun updateNotification(title: String, body: String, snap: ActiveTimerSnapshot?) {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.notify(NOTIF_ID_TIMER, buildNotification(title, body, snap))
    }

    private fun buildNotification(title: String, body: String, snap: ActiveTimerSnapshot?): android.app.Notification {
        val openIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP
                putExtra("route", "timer")
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val builder = NotificationCompat.Builder(this, CHANNEL_TIMER)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(body)
            .setContentIntent(openIntent)
            .setOngoing(true)
            .setSilent(true)

        if (snap != null && !snap.isStrict) {
            val toggleAction = if (snap.isPaused) ACTION_RESUME else ACTION_PAUSE
            val toggleLabel = if (snap.isPaused) "Resume" else "Pause"
            val togglePending = PendingIntent.getService(
                this,
                1,
                Intent(this, FocusTimerService::class.java).setAction(toggleAction),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            builder.addAction(0, toggleLabel, togglePending)
        }
        return builder.build()
    }

    private fun sendCycleNotification(completedPhase: PomodoroPhase) {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val msg = if (completedPhase == PomodoroPhase.FOCUS) {
            "Focus round complete! Take a short breather, Krishna."
        } else {
            "Break finished! Ready for your next focus round."
        }
        val notif = NotificationCompat.Builder(this, CHANNEL_ALERTS)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("Pomodoro Cycle Complete")
            .setContentText(msg)
            .setAutoCancel(true)
            .build()
        nm.notify(NOTIF_ID_ALERT, notif)
    }

    private fun sendCompletionNotification() {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val notif = NotificationCompat.Builder(this, CHANNEL_ALERTS)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("Focus Session Complete!")
            .setContentText("Great work, Krishna. Open FLYING to snap your Desk Stamp.")
            .setAutoCancel(true)
            .build()
        nm.notify(NOTIF_ID_ALERT, notif)
    }

    private fun ensureChannels() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            nm.createNotificationChannel(
                NotificationChannel(CHANNEL_TIMER, "Active Focus Timer", NotificationManager.IMPORTANCE_LOW)
            )
            nm.createNotificationChannel(
                NotificationChannel(CHANNEL_ALERTS, "Schedule & Focus Alerts", NotificationManager.IMPORTANCE_HIGH)
            )
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        tickerJob?.cancel()
        serviceScope.cancel()
        super.onDestroy()
    }

    companion object {
        const val ACTION_START = "com.example.action.TIMER_START"
        const val ACTION_PAUSE = "com.example.action.TIMER_PAUSE"
        const val ACTION_RESUME = "com.example.action.TIMER_RESUME"
        const val ACTION_STOP = "com.example.action.TIMER_STOP"
        const val CHANNEL_TIMER = "regain_focus_timer"
        const val CHANNEL_ALERTS = "regain_focus_alerts"
        const val NOTIF_ID_TIMER = 1001
        const val NOTIF_ID_ALERT = 1002

        fun start(context: Context) {
            val intent = Intent(context, FocusTimerService::class.java).setAction(ACTION_START)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun sendAction(context: Context, action: String) {
            val intent = Intent(context, FocusTimerService::class.java).setAction(action)
            context.startService(intent)
        }
    }
}
