package com.example.domain

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit

enum class TimerMode(val label: String) {
    COUNTDOWN("Countdown"),
    STOPWATCH("Stopwatch"),
    POMODORO("Pomodoro")
}

enum class PomodoroPhase(val label: String) {
    FOCUS("Focus"),
    SHORT_BREAK("Short Break"),
    LONG_BREAK("Long Break")
}

enum class FocusTrack(val title: String, val subtitle: String, val headphoneNote: String? = null) {
    LOFI_BEATS("Lofi Beats", "Warm soft chords & gentle desk crackle"),
    RAIN("Rain", "Filtered pink-noise monsoon rainfall"),
    DEEP_FOCUS("Deep Focus Ambience", "Warm low-pass harmonic study pad"),
    WHITE_NOISE("White Noise", "Smooth broadband distraction masking"),
    SPACE("Space", "Deep ambient cosmic brown-noise drone"),
    BINAURAL_40HZ("Binaural Beats", "40 Hz gamma focus stereo carrier", "Best with headphones")
}

enum class FocusTheme(val title: String, val subtitle: String) {
    CALM_DARK("Default Calm Dark", "Warm Amber & Obsidian"),
    LOFI_NIGHT_DESK("Lofi Night Desk", "Amber lamp glow & rain window"),
    FOREST_MIST("Nature Forest Mist", "Deep pine & emerald haze"),
    SPACE_AURORA("Deep Space Aurora", "Starfield & indigo-emerald ribbons")
}

enum class AppCategory(val label: String) {
    PRODUCTIVE("Productive"),
    DISTRACTING("Distracting"),
    OTHERS("Others")
}

enum class ScheduleStatus(val label: String) {
    UPCOMING("Upcoming"),
    RUNNING("Running"),
    PAUSED("Paused"),
    ENDED("Ended")
}

enum class RegaMood {
    IDLE,
    FOCUSED,
    CHEERING,
    SLEEPY,
    WARNING
}

enum class LeaderboardPeriod(val label: String) {
    DAILY("Daily"),
    WEEKLY("Weekly"),
    MONTHLY("Monthly")
}

data class ExamOption(
    val id: String,
    val name: String,
    val country: String,
    val category: String,
    val storyHeadline: String,
    val storyBody: String,
    val defaultDailyMinutes: Int
)

object ExamCatalog {
    val presets: List<ExamOption> = listOf(
        ExamOption(
            id = "jee_main",
            name = "JEE Main",
            country = "India",
            category = "Engineering",
            storyHeadline = "Every problem solved today builds speed for NTA day.",
            storyBody = "Consistent 3-subject blocks in Physics, Chemistry, and Maths beat cramming. Keep Shorts and reels away from your desk.",
            defaultDailyMinutes = 300
        ),
        ExamOption(
            id = "jee_adv",
            name = "JEE Advanced",
            country = "India",
            category = "IIT Entrance",
            storyHeadline = "Deep conceptual clarity comes from uninterrupted blocks.",
            storyBody = "Long 50-90 minute Strict Focus sessions train your mind for multi-concept Advanced papers.",
            defaultDailyMinutes = 360
        ),
        ExamOption(
            id = "neet",
            name = "NEET UG",
            country = "India",
            category = "Medical",
            storyHeadline = "NCERT mastery, line by line, day by day.",
            storyBody = "Pair daily Biology revision with timed Chemistry & Physics drills—and protect your sleep and attention.",
            defaultDailyMinutes = 360
        ),
        ExamOption(
            id = "boards_in",
            name = "CBSE / ICSE / State Boards",
            country = "India",
            category = "School Boards",
            storyHeadline = "Calm daily structure turns board prep into confidence.",
            storyBody = "Short Pomodoro bursts with handwritten revision notes keep every chapter fresh without burnout.",
            defaultDailyMinutes = 180
        ),
        ExamOption(
            id = "upsc",
            name = "UPSC CSE",
            country = "India",
            category = "Civil Services",
            storyHeadline = "Marathon endurance demands quiet digital boundaries.",
            storyBody = "Separate news/research allowlists from social feeds so your reading hours stay pure and measurable.",
            defaultDailyMinutes = 420
        ),
        ExamOption(
            id = "gate",
            name = "GATE",
            country = "India",
            category = "Postgraduate Engineering",
            storyHeadline = "Precision over volume—one concept mastered completely.",
            storyBody = "Track core CS/ECE/ME hours by tag and review past-year papers in Distraction-Free Study Mode.",
            defaultDailyMinutes = 240
        ),
        ExamOption(
            id = "ssc",
            name = "SSC CGL / CHSL",
            country = "India",
            category = "Government",
            storyHeadline = "Daily speed drills + zero social drift = top percentile.",
            storyBody = "Use Countdown sprints for Quant and Reasoning mock practice.",
            defaultDailyMinutes = 240
        ),
        ExamOption(
            id = "cat",
            name = "CAT",
            country = "India",
            category = "Management",
            storyHeadline = "Sharp reading comprehension thrives in silence.",
            storyBody = "Keep short-form video blocked before VARC & DILR sets to preserve working memory.",
            defaultDailyMinutes = 180
        ),
        ExamOption(
            id = "mdcat",
            name = "MDCAT",
            country = "Pakistan",
            category = "Medical",
            storyHeadline = "Focused biology & chemistry sprints every single morning.",
            storyBody = "Lock distracting feeds during peak morning hours and log every mock review.",
            defaultDailyMinutes = 300
        ),
        ExamOption(
            id = "ecat",
            name = "ECAT",
            country = "Pakistan",
            category = "Engineering",
            storyHeadline = "Steady math & physics stamina wins seat merit.",
            storyBody = "Stay consistent with daily streak schedules and distraction-free YouTube lectures.",
            defaultDailyMinutes = 240
        ),
        ExamOption(
            id = "bd_hsc",
            name = "HSC / SSC / Admission",
            country = "Bangladesh",
            category = "Boards & University",
            storyHeadline = "Strong fundamentals carry you from HSC straight to DU/BUET.",
            storyBody = "Organize subjects with color-coded Focus Tags and snap Desk Stamps after each session.",
            defaultDailyMinutes = 240
        ),
        ExamOption(
            id = "np_cee",
            name = "CEE / IOE",
            country = "Nepal",
            category = "Medical & Engineering",
            storyHeadline = "One disciplined hour at a time toward your rank.",
            storyBody = "Block Shorts & Reels automatically while reviewing past entrance sets.",
            defaultDailyMinutes = 270
        ),
        ExamOption(
            id = "id_utbk",
            name = "UTBK / SNBT",
            country = "Indonesia",
            category = "University Entrance",
            storyHeadline = "Consistent TPS & literasi practice builds calm speed.",
            storyBody = "Track daily study minutes and compare focus streaks with peers.",
            defaultDailyMinutes = 210
        ),
        ExamOption(
            id = "us_sat",
            name = "SAT / ACT / AP",
            country = "United States",
            category = "College Admissions",
            storyHeadline = "Deep focus raises both accuracy and pacing.",
            storyBody = "Use Pomodoro blocks for reading passages and timed math sections.",
            defaultDailyMinutes = 150
        ),
        ExamOption(
            id = "us_mcat",
            name = "MCAT",
            country = "United States",
            category = "Pre-Med",
            storyHeadline = "7.5-hour exam stamina starts with protected daily blocks.",
            storyBody = "Build endurance with back-to-back 50-minute Strict Focus cycles.",
            defaultDailyMinutes = 300
        ),
        ExamOption(
            id = "uk_alevels",
            name = "GCSE / A-Levels",
            country = "United Kingdom",
            category = "Secondary & Sixth Form",
            storyHeadline = "Structured active recall beats late-night scrolling.",
            storyBody = "Schedule daily revision slots with automatic app blocking.",
            defaultDailyMinutes = 180
        ),
        ExamOption(
            id = "ph_upcat",
            name = "UPCAT / Board Exams",
            country = "Philippines",
            category = "University & Licensure",
            storyHeadline = "Steady daily focus keeps every reviewer module on track.",
            storyBody = "Combine lofi focus audio with Browser Study Mode for clean online review.",
            defaultDailyMinutes = 240
        )
    )

    fun storyForExam(examName: String): ExamOption {
        return presets.firstOrNull { it.name.equals(examName, ignoreCase = true) }
            ?: ExamOption(
                id = "custom",
                name = examName.ifBlank { "Target Exam" },
                country = "Global",
                category = "Custom Goal",
                storyHeadline = "Deep, uninterrupted study hours compound faster than anything else.",
                storyBody = "Every protected block you finish for ${examName.ifBlank { "your goal" }} builds momentum, clarity, and unshakable confidence.",
                defaultDailyMinutes = 240
            )
    }
}

object AdultFilterCatalog {
    val blockedKeywords = listOf(
        "porn", "xxx", "hentai", "xvideos", "xnxx", "pornhub", "redtube", "youporn",
        "onlyfans", "chaturbate", "nsfw", "erotica", "camgirl", "escort", "brazzers",
        "xhamster", "spankbang", "rule34", "nhentai", "stripchat"
    )

    val blockedDomains = listOf(
        "pornhub.com", "xvideos.com", "xnxx.com", "xhamster.com", "redtube.com",
        "youporn.com", "chaturbate.com", "onlyfans.com", "rule34.xxx", "nhentai.net",
        "spankbang.com", "stripchat.com", "brazzers.com"
    )

    fun matchesAdultContent(urlOrQuery: String): Boolean {
        val lower = urlOrQuery.lowercase()
        return blockedDomains.any { lower.contains(it) } ||
            blockedKeywords.any { lower.contains(it) }
    }
}

object TimeUtils {
    fun currentEpochDay(zoneId: ZoneId = ZoneId.systemDefault()): Long {
        return LocalDate.now(zoneId).toEpochDay()
    }

    fun epochDayFromMs(epochMs: Long, zoneId: ZoneId = ZoneId.systemDefault()): Long {
        return Instant.ofEpochMilli(epochMs).atZone(zoneId).toLocalDate().toEpochDay()
    }

    fun daysUntilExamYear(examYear: Int, zoneId: ZoneId = ZoneId.systemDefault()): Long {
        val today = LocalDate.now(zoneId)
        val target = LocalDate.of(examYear.coerceAtLeast(today.year), 5, 1)
        val adjusted = if (target.isBefore(today)) LocalDate.of(today.year + 1, 5, 1) else target
        return ChronoUnit.DAYS.between(today, adjusted).coerceAtLeast(0)
    }

    fun formatDurationHms(totalMs: Long): String {
        val totalSeconds = (totalMs / 1000L).coerceAtLeast(0L)
        val hours = totalSeconds / 3600L
        val minutes = (totalSeconds % 3600L) / 60L
        val seconds = totalSeconds % 60L
        return if (hours > 0) {
            String.format("%02d:%02d:%02d", hours, minutes, seconds)
        } else {
            String.format("%02d:%02d", minutes, seconds)
        }
    }

    fun formatMinutesCompact(minutes: Int): String {
        val safe = minutes.coerceAtLeast(0)
        val h = safe / 60
        val m = safe % 60
        return when {
            h > 0 && m > 0 -> "${h}h ${m}m"
            h > 0 -> "${h}h"
            else -> "${m}m"
        }
    }
}
