package com.example.services

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import com.example.MainActivity
import com.example.R
import com.example.audio.FocusAudioEngine
import com.example.data.local.ActiveTimerSnapshot
import com.example.data.local.RegainDatabase
import com.example.data.repository.RegainLocalRepository
import com.example.domain.ScheduleStatus
import com.example.domain.TimerMode
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class ScheduleAlarmReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val pendingResult = goAsync()
        val appContext = context.applicationContext
        val repo = RegainLocalRepository(appContext)
        val db = RegainDatabase.getInstance(appContext)

        CoroutineScope(Dispatchers.IO).launch {
            try {
                if (intent.action == Intent.ACTION_BOOT_COMPLETED) {
                    val all = db.studyScheduleDao().getAllOnce()
                    all.forEach { ScheduleAlarmScheduler.scheduleNextAlarm(appContext, it) }
                    val active = repo.prefs.getActiveTimerOnce()
                    if (active.isRunning) {
                        FocusTimerService.start(appContext)
                    }
                    return@launch
                }

                val scheduleId = intent.getLongExtra(EXTRA_SCHEDULE_ID, -1L)
                if (scheduleId <= 0L) return@launch
                val schedule = db.studyScheduleDao().getById(scheduleId) ?: return@launch

                val prefs = repo.prefs.getUserPrefsOnce()
                val active = repo.prefs.getActiveTimerOnce()
                if (!active.isRunning) {
                    val now = System.currentTimeMillis()
                    repo.prefs.saveActiveTimer(
                        active.copy(
                            activeSessionId = "sched_${schedule.id}_$now",
                            isRunning = true,
                            isPaused = false,
                            startEpochMs = now,
                            pauseStartedEpochMs = 0L,
                            accumulatedPauseMs = 0L,
                            mode = TimerMode.COUNTDOWN,
                            targetDurationMs = schedule.durationMinutes * 60_000L,
                            tagId = schedule.tagId,
                            isStrict = schedule.isStrict,
                            blockProtection = schedule.isStrict,
                            activeScheduleId = schedule.id
                        )
                    )
                    repo.updateScheduleStatus(schedule.id, ScheduleStatus.RUNNING)
                    FocusTimerService.start(appContext)
                }

                if (prefs.soundEffectsEnabled) {
                    FocusAudioEngine.playCompletionChime()
                }
                showScheduleStartNotification(appContext, schedule.title, schedule.tagName, schedule.durationMinutes)

                if (!schedule.isOneTime) {
                    ScheduleAlarmScheduler.scheduleNextAlarm(appContext, schedule.copy(snoozedUntilEpochMs = 0L))
                }
            } finally {
                pendingResult.finish()
            }
        }
    }

    private fun showScheduleStartNotification(
        context: Context,
        title: String,
        tagName: String,
        durationMin: Int
    ) {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            nm.createNotificationChannel(
                NotificationChannel(
                    FocusTimerService.CHANNEL_ALERTS,
                    "Schedule & Focus Alerts",
                    NotificationManager.IMPORTANCE_HIGH
                )
            )
        }
        val openPending = PendingIntent.getActivity(
            context,
            200,
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra("route", "timer")
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notif = NotificationCompat.Builder(context, FocusTimerService.CHANNEL_ALERTS)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("Scheduled Block Started: $title")
            .setContentText("$tagName • ${durationMin}m auto-lock engaged")
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setContentIntent(openPending)
            .setAutoCancel(true)
            .build()
        nm.notify(3001, notif)
    }

    companion object {
        const val ACTION_TRIGGER_SCHEDULE = "com.example.action.TRIGGER_SCHEDULE"
        const val EXTRA_SCHEDULE_ID = "extra_schedule_id"
    }
}
