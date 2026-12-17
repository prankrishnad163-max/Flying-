package com.example.services

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.example.data.local.StudyScheduleEntity
import java.util.Calendar

object ScheduleAlarmScheduler {
    fun scheduleNextAlarm(context: Context, schedule: StudyScheduleEntity) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val pending = buildPendingIntent(context, schedule.id)
        if (!schedule.alarmEnabled) {
            am.cancel(pending)
            return
        }

        val triggerAtMs = if (schedule.snoozedUntilEpochMs > System.currentTimeMillis()) {
            schedule.snoozedUntilEpochMs
        } else {
            computeNextTriggerMillis(schedule) ?: return
        }

        val canExact = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            am.canScheduleExactAlarms()
        } else {
            true
        }

        runCatching {
            if (canExact) {
                am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMs, pending)
            } else {
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMs, pending)
            }
        }
    }

    fun cancelAlarm(context: Context, scheduleId: Long) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        am.cancel(buildPendingIntent(context, scheduleId))
    }

    fun computeNextTriggerMillis(schedule: StudyScheduleEntity): Long? {
        val hour = (schedule.startMinutesOfDay / 60).coerceIn(0, 23)
        val minute = (schedule.startMinutesOfDay % 60).coerceIn(0, 59)
        val now = Calendar.getInstance()

        for (dayOffset in 0..7) {
            val candidate = (now.clone() as Calendar).apply {
                add(Calendar.DAY_OF_YEAR, dayOffset)
                set(Calendar.HOUR_OF_DAY, hour)
                set(Calendar.MINUTE, minute)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
            if (candidate.timeInMillis <= now.timeInMillis) continue
            if (schedule.isOneTime) {
                return candidate.timeInMillis
            }
            val dowBit = dayOfWeekToBit(candidate.get(Calendar.DAY_OF_WEEK))
            if ((schedule.daysMask and dowBit) != 0) {
                return candidate.timeInMillis
            }
        }
        return null
    }

    fun dayOfWeekToBit(calendarDayOfWeek: Int): Int = when (calendarDayOfWeek) {
        Calendar.MONDAY -> 1
        Calendar.TUESDAY -> 2
        Calendar.WEDNESDAY -> 4
        Calendar.THURSDAY -> 8
        Calendar.FRIDAY -> 16
        Calendar.SATURDAY -> 32
        Calendar.SUNDAY -> 64
        else -> 1
    }

    private fun buildPendingIntent(context: Context, scheduleId: Long): PendingIntent {
        val intent = Intent(context, ScheduleAlarmReceiver::class.java).apply {
            action = ScheduleAlarmReceiver.ACTION_TRIGGER_SCHEDULE
            putExtra(ScheduleAlarmReceiver.EXTRA_SCHEDULE_ID, scheduleId)
        }
        return PendingIntent.getBroadcast(
            context,
            scheduleId.toInt(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }
}
