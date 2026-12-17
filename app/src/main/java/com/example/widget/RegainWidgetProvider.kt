package com.example.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import com.example.MainActivity
import com.example.R
import com.example.data.local.RegainDatabase
import com.example.data.local.RegainPreferences
import com.example.domain.TimeUtils
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class RegainWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        val pendingResult = goAsync()
        val appContext = context.applicationContext
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val prefs = RegainPreferences(appContext).getUserPrefsOnce()
                val db = RegainDatabase.getInstance(appContext)
                val todayMs = db.focusSessionDao().observeTotalMsForDay(TimeUtils.currentEpochDay()).first()
                val focusedMin = (todayMs / 60_000L).toInt()
                val goalMin = prefs.dailyGoalMinutes.coerceAtLeast(30)
                val progressPct = ((focusedMin * 100f) / goalMin).toInt().coerceIn(0, 100)

                val launchIntent = Intent(appContext, MainActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                    putExtra("route", "timer_quick_start")
                }
                val pendingIntent = PendingIntent.getActivity(
                    appContext,
                    401,
                    launchIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )

                for (widgetId in appWidgetIds) {
                    val views = RemoteViews(appContext.packageName, R.layout.widget_regain)
                    views.setTextViewText(
                        R.id.widget_title,
                        "${prefs.userName} • ${prefs.examName}"
                    )
                    views.setTextViewText(
                        R.id.widget_focus_stats,
                        "${TimeUtils.formatMinutesCompact(focusedMin)} / ${TimeUtils.formatMinutesCompact(goalMin)} today"
                    )
                    views.setTextViewText(
                        R.id.widget_streak_text,
                        "${prefs.currentStreak}d streak"
                    )
                    views.setProgressBar(R.id.widget_progress, 100, progressPct, false)
                    views.setOnClickPendingIntent(R.id.widget_start_button, pendingIntent)
                    views.setOnClickPendingIntent(R.id.widget_root, pendingIntent)
                    appWidgetManager.updateAppWidget(widgetId, views)
                }
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        fun refreshAll(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(ComponentName(context, RegainWidgetProvider::class.java))
            if (ids.isNotEmpty()) {
                val intent = Intent(context, RegainWidgetProvider::class.java).apply {
                    action = AppWidgetManager.ACTION_APPWIDGET_UPDATE
                    putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, ids)
                }
                context.sendBroadcast(intent)
            }
        }
    }
}
