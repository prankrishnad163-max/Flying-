package com.example

import com.example.data.local.ActiveTimerSnapshot
import com.example.data.local.StudyChannelEntity
import com.example.domain.AdultFilterCatalog
import com.example.domain.ExamCatalog
import com.example.domain.FeatureFlags
import com.example.domain.ShortFeedRules
import com.example.domain.TimeUtils
import com.example.domain.TimerMode
import com.example.ui.screens.study.isYouTubeStudyUrlAllowed
import com.example.ui.screens.study.matchesCollaborativeAllowlist
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RegainDomainUnitTest {

    @Test
    fun `feature flags always unlock personal edition`() {
        assertTrue(FeatureFlags.ALL_UNLOCKED)
    }

    @Test
    fun `domain extraction and matching handle subdomains and schemes`() {
        assertEquals("x.com", ShortFeedRules.extractDomain("https://www.x.com/explore?tab=for_you"))
        assertTrue(ShortFeedRules.isDomainMatched("en.wikipedia.org", "wikipedia.org"))
        assertTrue(ShortFeedRules.isDomainMatched("wikipedia.org", "wikipedia.org"))
        assertFalse(ShortFeedRules.isDomainMatched("notwikipedia.org", "wikipedia.org"))
    }

    @Test
    fun `adult content filter catches blocked domains and keywords`() {
        assertTrue(AdultFilterCatalog.matchesAdultContent("https://www.pornhub.com/video"))
        assertTrue(AdultFilterCatalog.matchesAdultContent("https://search.example/query?q=nsfw"))
        assertFalse(AdultFilterCatalog.matchesAdultContent("https://ncert.nic.in/textbook.php"))
    }

    @Test
    fun `youtube study mode blocks shorts and allows collaborative allowlisted videos`() {
        val allowlist = listOf(
            StudyChannelEntity(id = 1, name = "Physics Wallah", handle = "@PhysicsWallah", channelId = "UC1", categoryTag = "Physics"),
            StudyChannelEntity(id = 2, name = "Khan Academy", handle = "@khanacademy", channelId = "UC2", categoryTag = "Maths")
        )

        assertFalse(isYouTubeStudyUrlAllowed("https://m.youtube.com/shorts/abc123", allowlist, studyModeEnabled = true))
        assertFalse(isYouTubeStudyUrlAllowed("https://m.youtube.com/", allowlist, studyModeEnabled = true))
        assertTrue(isYouTubeStudyUrlAllowed("https://m.youtube.com/@PhysicsWallah/videos", allowlist, studyModeEnabled = true))
        assertTrue(isYouTubeStudyUrlAllowed("https://m.youtube.com/watch?v=dQw4", allowlist, studyModeEnabled = true))

        // Co-published collaborative video where one channel matches allowlist
        assertTrue(matchesCollaborativeAllowlist(listOf("Guest Creator", "Khan Academy"), allowlist))
        assertFalse(matchesCollaborativeAllowlist(listOf("Random Gaming", "Meme Channel"), allowlist))
    }

    @Test
    fun `exam catalog story lookup returns specific exam and custom fallback`() {
        val jee = ExamCatalog.storyForExam("JEE Main")
        assertEquals("India", jee.country)
        val custom = ExamCatalog.storyForExam("Bar Exam")
        assertTrue(custom.storyBody.contains("Bar Exam"))
    }

    @Test
    fun `timer formatting handles mm_ss and hh_mm_ss`() {
        assertEquals("05:09", TimeUtils.formatDurationHms(5 * 60_000L + 9_000L))
        assertEquals("01:02:03", TimeUtils.formatDurationHms((3600 + 120 + 3) * 1000L))
        assertEquals("2h 15m", TimeUtils.formatMinutesCompact(135))
        assertEquals("45m", TimeUtils.formatMinutesCompact(45))
    }

    @Test
    fun `pause exclusion arithmetic matches elapsed minus paused`() {
        val snap = ActiveTimerSnapshot(
            isRunning = true,
            isPaused = true,
            startEpochMs = 1_000_000L,
            pauseStartedEpochMs = 1_120_000L,
            accumulatedPauseMs = 30_000L,
            mode = TimerMode.COUNTDOWN
        )
        val nowMs = 1_150_000L
        val ongoingPause = nowMs - snap.pauseStartedEpochMs // 30_000ms
        val activeMs = nowMs - snap.startEpochMs - snap.accumulatedPauseMs - ongoingPause
        // 150s total - 30s accumulated - 30s ongoing = 90s
        assertEquals(90_000L, activeMs)
    }
}
