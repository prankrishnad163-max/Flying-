package com.example.ui.screens.home

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.domain.AppCategory
import com.example.domain.RegaMood
import com.example.domain.ScheduleStatus
import com.example.domain.TimeUtils
import com.example.domain.TimerMode
import com.example.ui.components.DailyGoalRing
import com.example.ui.components.RegaMascot
import com.example.ui.theme.CoralRose
import com.example.ui.theme.ObsidianHairline
import com.example.ui.theme.SageEmerald
import com.example.ui.theme.WarmAmber
import com.example.ui.viewmodel.RegainViewModel

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun HomeScreen(
    viewModel: RegainViewModel,
    onNavigateToTimer: () -> Unit,
    onNavigateToSchedule: () -> Unit,
    onNavigateToStatsUsage: () -> Unit,
    onOpenBlockerHub: () -> Unit,
    onOpenYoutubeStudy: () -> Unit,
    onOpenBrowserStudy: () -> Unit
) {
    val userPrefs by viewModel.userPrefs.collectAsStateWithLifecycle()
    val activeTimer by viewModel.activeTimer.collectAsStateWithLifecycle()
    val todayFocusMs by viewModel.todayFocusMs.collectAsStateWithLifecycle()
    val installedApps by viewModel.installedApps.collectAsStateWithLifecycle()
    val schedules by viewModel.schedules.collectAsStateWithLifecycle()
    val tags by viewModel.tags.collectAsStateWithLifecycle()

    var showQuickStartSheet by remember { mutableStateOf(false) }

    val focusedMin = (todayFocusMs / 60_000L).toInt()
    val goalMin = userPrefs.dailyGoalMinutes.coerceAtLeast(30)
    val progress = focusedMin.toFloat() / goalMin.toFloat()
    val daysToExam = remember(userPrefs.examYear) { TimeUtils.daysUntilExamYear(userPrefs.examYear) }

    val prodMin = installedApps.filter { it.category == AppCategory.PRODUCTIVE }.sumOf { it.usedTodayMinutes }
    val distMin = installedApps.filter { it.category == AppCategory.DISTRACTING }.sumOf { it.usedTodayMinutes }
    val otherMin = installedApps.filter { it.category == AppCategory.OTHERS }.sumOf { it.usedTodayMinutes }
    val totalScreenMin = prodMin + distMin + otherMin

    val regaMood = when {
        activeTimer.isRunning && activeTimer.isStrict -> RegaMood.FOCUSED
        progress >= 1f -> RegaMood.CHEERING
        distMin > 60 && focusedMin < 30 -> RegaMood.WARNING
        focusedMin == 0 -> RegaMood.SLEEPY
        else -> RegaMood.IDLE
    }

    val nextSchedule = remember(schedules) {
        schedules.firstOrNull { it.status == ScheduleStatus.RUNNING.name }
            ?: schedules.firstOrNull { it.status == ScheduleStatus.UPCOMING.name }
            ?: schedules.firstOrNull()
    }

    val sevenDaysMs = 7L * 24L * 3600_000L
    val showMilestoneCard = progress >= 1f &&
        (System.currentTimeMillis() - userPrefs.lastMilestoneBannerEpochMs > sevenDaysMs)

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item { Spacer(modifier = Modifier.height(4.dp)) }

        // 1. Daily Goal Progress Ring + Exam Countdown + Dynamic Rega
        item {
            Card(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, ObsidianHairline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    DailyGoalRing(
                        progress = progress,
                        focusedText = TimeUtils.formatMinutesCompact(focusedMin),
                        goalText = TimeUtils.formatMinutesCompact(goalMin)
                    )
                    Spacer(modifier = Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Namaste, ${userPrefs.userName}",
                            style = MaterialTheme.typography.titleLarge
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer,
                            shape = RoundedCornerShape(50)
                        ) {
                            Text(
                                text = "${userPrefs.examName} • $daysToExam days",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = when (regaMood) {
                                RegaMood.CHEERING -> "Daily target crushed! Keep your streak glowing."
                                RegaMood.FOCUSED -> "Strict lock active — stay locked in."
                                RegaMood.WARNING -> "Distracting apps creeping up — start a 25m block!"
                                RegaMood.SLEEPY -> "Ready for your first study block today."
                                RegaMood.IDLE -> "Steady momentum today. Next block awaits."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    RegaMascot(
                        mood = regaMood,
                        badgeName = userPrefs.selectedMascotBadge,
                        size = 76.dp
                    )
                }
            }
        }

        // 4. Prominent Start Focus CTA (opens Ultra Focus Quick-Settings Sheet)
        item {
            Button(
                onClick = {
                    if (activeTimer.isRunning) {
                        onNavigateToTimer()
                    } else {
                        showQuickStartSheet = true
                    }
                },
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(58.dp)
                    .testTag("home_start_focus_button")
            ) {
                Icon(Icons.Default.PlayArrow, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (activeTimer.isRunning) "Open Active Focus Timer" else "Start Focus Session",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        // 5. Post-Session Nudge (after completing > 1m session)
        if (userPrefs.postSessionNudgePending && !activeTimer.isRunning) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Nice ${userPrefs.lastCompletedMinutes}m focus block!",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                            Text(
                                text = "Lock in your next study block on the Schedule tab.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                        }
                        Row {
                            TextButton(onClick = { viewModel.dismissPostSessionNudge() }) {
                                Text("Dismiss")
                            }
                            TextButton(onClick = {
                                viewModel.dismissPostSessionNudge()
                                onNavigateToSchedule()
                            }) {
                                Text("Schedule")
                            }
                        }
                    }
                }
            }
        }

        // 6. Gentle Goal-Milestone Card (<= once every 7 days)
        if (showMilestoneCard) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(Icons.Default.Star, contentDescription = null, tint = WarmAmber)
                            Column {
                                Text(
                                    text = "Daily Milestone Reached!",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                                Text(
                                    text = "You crossed ${TimeUtils.formatMinutesCompact(goalMin)} of focused study today.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                        }
                        TextButton(onClick = { viewModel.markMilestoneShown() }) {
                            Text("Nice!")
                        }
                    }
                }
            }
        }

        // 2. Screen Time Card (Productive vs Distracting split + tap to Usage Stats)
        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, ObsidianHairline),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onNavigateToStatsUsage() }
                    .testTag("home_screen_time_card")
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Today's Screen Time", style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = TimeUtils.formatMinutesCompact(totalScreenMin),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        SplitChip("Productive", TimeUtils.formatMinutesCompact(prodMin), SageEmerald, Modifier.weight(1f))
                        SplitChip("Distracting", TimeUtils.formatMinutesCompact(distMin), CoralRose, Modifier.weight(1f))
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Tap to recategorize apps & view Usage Stats",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // 3. Active / Next Schedule Banner
        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, ObsidianHairline),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onNavigateToSchedule() }
                    .testTag("home_schedule_banner")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            Icons.Default.CalendarMonth,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Column {
                            Text(
                                text = nextSchedule?.title ?: "No study block scheduled",
                                style = MaterialTheme.typography.titleSmall
                            )
                            Text(
                                text = if (nextSchedule != null) {
                                    val h = nextSchedule.startMinutesOfDay / 60
                                    val m = nextSchedule.startMinutesOfDay % 60
                                    String.format("%02d:%02d • %dm • %s", h, m, nextSchedule.durationMinutes, nextSchedule.tagName)
                                } else {
                                    "Tap to add your first daily focus block"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    if (nextSchedule != null) {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            shape = RoundedCornerShape(50)
                        ) {
                            Text(
                                text = nextSchedule.status.lowercase().replaceFirstChar { it.uppercase() },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
            }
        }

        // Quick Tools: Blocker Shield, YouTube Study Mode, Browser Study Mode
        item {
            Text("Distraction Shields & Study Modes", style = MaterialTheme.typography.titleSmall)
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                QuickToolCard(
                    title = "App & Feed Blocker",
                    subtitle = "Reels, Shorts & Limits",
                    icon = { Icon(Icons.Default.Block, contentDescription = null, tint = CoralRose) },
                    onClick = onOpenBlockerHub,
                    modifier = Modifier.weight(1f).testTag("open_blocker_hub_card")
                )
                QuickToolCard(
                    title = "YouTube Study",
                    subtitle = "Channels Allowlist",
                    icon = { Icon(Icons.Default.PlayCircle, contentDescription = null, tint = WarmAmber) },
                    onClick = onOpenYoutubeStudy,
                    modifier = Modifier.weight(1f).testTag("open_yt_study_card")
                )
                QuickToolCard(
                    title = "Study Browser",
                    subtitle = "Allowlist & Filter",
                    icon = { Icon(Icons.Default.Language, contentDescription = null, tint = SageEmerald) },
                    onClick = onOpenBrowserStudy,
                    modifier = Modifier.weight(1f).testTag("open_browser_study_card")
                )
            }
        }

        item { Spacer(modifier = Modifier.height(16.dp)) }
    }

    if (showQuickStartSheet) {
        var durationMin by remember { mutableIntStateOf(25) }
        var isStrict by remember { mutableStateOf(true) }
        var blockShortFeeds by remember { mutableStateOf(userPrefs.blockYoutubeShorts) }
        var hideHome by remember { mutableStateOf(false) }
        var blockProtection by remember { mutableStateOf(true) }
        var playMusic by remember { mutableStateOf(false) }
        var selectedTagId by remember(tags, activeTimer.tagId) {
            mutableLongStateOf(tags.firstOrNull { it.id == activeTimer.tagId }?.id ?: tags.firstOrNull()?.id ?: 1L)
        }

        ModalBottomSheet(onDismissRequest = { showQuickStartSheet = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Default.Shield, contentDescription = null, tint = WarmAmber)
                    Text("Ultra Focus Quick-Settings", style = MaterialTheme.typography.titleLarge)
                }

                Text("Duration", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(15, 25, 45, 60, 90).forEach { mins ->
                        FilterChip(
                            selected = durationMin == mins,
                            onClick = { durationMin = mins },
                            label = { Text("${mins}m") }
                        )
                    }
                }

                Text("Subject Tag", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    tags.forEach { tag ->
                        FilterChip(
                            selected = selectedTagId == tag.id,
                            onClick = { selectedTagId = tag.id },
                            label = { Text(tag.name) }
                        )
                    }
                }

                QuickSwitchRow("Strict Mode (No early exit)", isStrict) { isStrict = it }
                QuickSwitchRow("Reels / Shorts / Spotlight Blocker", blockShortFeeds) { blockShortFeeds = it }
                QuickSwitchRow("Hide Home Screen Lock", hideHome) { hideHome = it }
                QuickSwitchRow("Anti-Bypass Block Protection", blockProtection) { blockProtection = it }
                QuickSwitchRow("Play Focus Music (${userPrefs.selectedTrack.title})", playMusic) { playMusic = it }

                Button(
                    onClick = {
                        viewModel.setBlockingToggles(
                            igReels = blockShortFeeds,
                            ytShorts = blockShortFeeds,
                            snapSpotlight = blockShortFeeds,
                            fbReels = blockShortFeeds
                        )
                        viewModel.startFocusSession(
                            mode = TimerMode.COUNTDOWN,
                            durationMinutes = durationMin,
                            tagId = selectedTagId,
                            isStrict = isStrict,
                            hideHomeScreen = hideHome,
                            blockProtection = blockProtection,
                            playMusic = playMusic
                        )
                        showQuickStartSheet = false
                        onNavigateToTimer()
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("ultra_focus_launch_button")
                ) {
                    Text("Begin ${durationMin}m Focus")
                }
                OutlinedButton(
                    onClick = {
                        showQuickStartSheet = false
                        onNavigateToTimer()
                    },
                    modifier = Modifier.fillMaxWidth().height(48.dp)
                ) {
                    Text("Customize in Timer")
                }
                Spacer(modifier = Modifier.height(12.dp))
            }
        }
    }
}

@Composable
private fun SplitChip(
    label: String,
    value: String,
    accent: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant,
        shape = RoundedCornerShape(12.dp),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(value, style = MaterialTheme.typography.titleMedium, color = accent, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun QuickToolCard(
    title: String,
    subtitle: String,
    icon: @Composable () -> Unit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, ObsidianHairline),
        modifier = modifier.clickable(onClick = onClick)
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            icon()
            Text(title, style = MaterialTheme.typography.labelLarge)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun QuickSwitchRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
