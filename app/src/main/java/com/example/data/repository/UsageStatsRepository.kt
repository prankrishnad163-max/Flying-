package com.example.data.repository

import android.app.AppOpsManager
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Process
import com.example.data.local.AppRuleEntity
import com.example.data.local.RegainDatabase
import com.example.domain.AppCategory
import com.example.domain.TimeUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Calendar

data class InstalledAppUsage(
    val packageName: String,
    val appName: String,
    val category: AppCategory,
    val usedTodayMinutes: Int,
    val isBlockedInFocus: Boolean,
    val dailyLimitMinutes: Int,
    val isSystemSampleFallback: Boolean
)

data class DailyCategorySplit(
    val label: String,
    val productiveMinutes: Int,
    val distractingMinutes: Int,
    val othersMinutes: Int
)

class UsageStatsRepository(context: Context) {
    private val appContext = context.applicationContext
    private val db = RegainDatabase.getInstance(appContext)

    fun hasUsageAccessPermission(): Boolean {
        val appOps = appContext.getSystemService(Context.APP_OPS_SERVICE) as? AppOpsManager ?: return false
        val mode = appOps.unsafeCheckOpNoThrow(
            AppOpsManager.OPSTR_GET_USAGE_STATS,
            Process.myUid(),
            appContext.packageName
        )
        return mode == AppOpsManager.MODE_ALLOWED
    }

    suspend fun loadAppsAndUsage(): Pair<List<InstalledAppUsage>, Boolean> = withContext(Dispatchers.IO) {
        val today = TimeUtils.currentEpochDay()
        db.appRuleDao().resetDailyCountersIfNeeded(today)
        val storedRules = db.appRuleDao().getAllOnce().associateBy { it.packageName }.toMutableMap()

        val pm = appContext.packageManager
        val launcherIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val resolved = pm.queryIntentActivities(launcherIntent, PackageManager.MATCH_ALL)

        val realUsageGranted = hasUsageAccessPermission()
        val usageMapMs: Map<String, Long> = if (realUsageGranted) {
            queryTodayUsageMapMs()
        } else {
            emptyMap()
        }

        val combined = mutableListOf<InstalledAppUsage>()
        val seenPackages = mutableSetOf<String>()

        for (ri in resolved) {
            val pkg = ri.activityInfo?.packageName ?: continue
            if (pkg == appContext.packageName || !seenPackages.add(pkg)) continue
            val appName = ri.loadLabel(pm).toString().ifBlank { pkg }
            val existingRule = storedRules[pkg]
            val defaultCategory = inferCategory(pkg)
            val category = existingRule?.let {
                enumValues<AppCategory>().firstOrNull { c -> c.name == it.category }
            } ?: defaultCategory

            val usedMs = if (realUsageGranted) {
                usageMapMs[pkg] ?: 0L
            } else {
                existingRule?.usedTodayMillis ?: defaultSampleUsageMs(pkg)
            }

            if (existingRule == null) {
                db.appRuleDao().upsert(
                    AppRuleEntity(
                        packageName = pkg,
                        appName = appName,
                        category = category.name,
                        isBlockedInFocus = category == AppCategory.DISTRACTING,
                        dailyLimitMinutes = if (category == AppCategory.DISTRACTING) 15 else 0,
                        usedTodayMillis = usedMs,
                        lastResetEpochDay = today
                    )
                )
            } else if (realUsageGranted) {
                db.appRuleDao().updateUsage(pkg, usedMs, today)
            }

            combined.add(
                InstalledAppUsage(
                    packageName = pkg,
                    appName = appName,
                    category = category,
                    usedTodayMinutes = (usedMs / 60_000L).toInt(),
                    isBlockedInFocus = existingRule?.isBlockedInFocus ?: (category == AppCategory.DISTRACTING),
                    dailyLimitMinutes = existingRule?.dailyLimitMinutes ?: if (category == AppCategory.DISTRACTING) 15 else 0,
                    isSystemSampleFallback = !realUsageGranted
                )
            )
        }

        // Merge seeded preview/emulator apps if running in minimal emulator with few launchable apps
        for ((pkg, rule) in storedRules) {
            if (!seenPackages.contains(pkg)) {
                val category = enumValues<AppCategory>().firstOrNull { it.name == rule.category } ?: AppCategory.OTHERS
                combined.add(
                    InstalledAppUsage(
                        packageName = pkg,
                        appName = rule.appName,
                        category = category,
                        usedTodayMinutes = (rule.usedTodayMillis / 60_000L).toInt(),
                        isBlockedInFocus = rule.isBlockedInFocus,
                        dailyLimitMinutes = rule.dailyLimitMinutes,
                        isSystemSampleFallback = !realUsageGranted
                    )
                )
            }
        }

        combined.sortByDescending { it.usedTodayMinutes }
        combined to realUsageGranted
    }

    suspend fun loadWeeklyCategorySplit(todayApps: List<InstalledAppUsage>, hasPermission: Boolean): List<DailyCategorySplit> {
        val prodToday = todayApps.filter { it.category == AppCategory.PRODUCTIVE }.sumOf { it.usedTodayMinutes }
        val distToday = todayApps.filter { it.category == AppCategory.DISTRACTING }.sumOf { it.usedTodayMinutes }
        val othToday = todayApps.filter { it.category == AppCategory.OTHERS }.sumOf { it.usedTodayMinutes }

        if (!hasPermission) {
            // Clean 7-day sample chart matching today's categorized split on day 7
            val days = listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Today")
            val sampleProd = listOf(85, 110, 95, 130, 120, 145, prodToday.coerceAtLeast(60))
            val sampleDist = listOf(65, 52, 74, 40, 48, 35, distToday.coerceAtLeast(28))
            val sampleOth = listOf(30, 25, 28, 22, 34, 24, othToday.coerceAtLeast(18))
            return days.indices.map { i ->
                DailyCategorySplit(days[i], sampleProd[i], sampleDist[i], sampleOth[i])
            }
        }

        val usm = appContext.getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager
            ?: return listOf(DailyCategorySplit("Today", prodToday, distToday, othToday))

        val rulesMap = db.appRuleDao().getAllOnce().associateBy { it.packageName }
        val cal = Calendar.getInstance()
        val result = mutableListOf<DailyCategorySplit>()
        val dayLabels = listOf("Sun", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat")

        for (offset in 6 downTo 0) {
            val dayStart = (cal.clone() as Calendar).apply {
                add(Calendar.DAY_OF_YEAR, -offset)
                set(Calendar.HOUR_OF_DAY, 0)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
            val dayEnd = (dayStart.clone() as Calendar).apply {
                add(Calendar.DAY_OF_YEAR, 1)
            }
            val stats = usm.queryUsageStats(UsageStatsManager.INTERVAL_DAILY, dayStart.timeInMillis, dayEnd.timeInMillis)
            var p = 0
            var d = 0
            var o = 0
            stats?.forEach { st ->
                val mins = (st.totalTimeInForeground / 60_000L).toInt()
                if (mins > 0) {
                    val catName = rulesMap[st.packageName]?.category ?: inferCategory(st.packageName).name
                    when (catName) {
                        AppCategory.PRODUCTIVE.name -> p += mins
                        AppCategory.DISTRACTING.name -> d += mins
                        else -> o += mins
                    }
                }
            }
            val label = if (offset == 0) "Today" else dayLabels[dayStart.get(Calendar.DAY_OF_WEEK) - 1]
            result.add(DailyCategorySplit(label, p, d, o))
        }
        return result
    }

    private fun queryTodayUsageMapMs(): Map<String, Long> {
        val usm = appContext.getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager ?: return emptyMap()
        val start = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        val end = System.currentTimeMillis()
        val list = usm.queryUsageStats(UsageStatsManager.INTERVAL_DAILY, start, end) ?: return emptyMap()
        val map = mutableMapOf<String, Long>()
        for (item in list) {
            if (item.totalTimeInForeground > 0L) {
                map[item.packageName] = (map[item.packageName] ?: 0L) + item.totalTimeInForeground
            }
        }
        return map
    }

    private fun inferCategory(pkg: String): AppCategory {
        val lower = pkg.lowercase()
        return when {
            listOf("instagram", "youtube", "snapchat", "facebook", "reddit", "twitter", "tiktok", "netflix", "primevideo", "twitch", "games").any { lower.contains(it) } -> AppCategory.DISTRACTING
            listOf("khan", "docs", "notion", "anki", "duolingo", "coursera", "udemy", "physics", "ncert", "calculator", "calendar", "notes", "obsidian", "acrobat", "pdf").any { lower.contains(it) } -> AppCategory.PRODUCTIVE
            else -> AppCategory.OTHERS
        }
    }

    private fun defaultSampleUsageMs(pkg: String): Long {
        return when (inferCategory(pkg)) {
            AppCategory.PRODUCTIVE -> 24 * 60_000L
            AppCategory.DISTRACTING -> 14 * 60_000L
            AppCategory.OTHERS -> 9 * 60_000L
        }
    }
}
