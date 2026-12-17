package com.example.ui.screens.stats

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.data.local.StudyStampEntity
import com.example.domain.AppCategory
import com.example.domain.TimeUtils
import com.example.ui.components.FocusTrendChart
import com.example.ui.components.StackedCategoryBarChart
import com.example.ui.components.TagDistributionDonut
import com.example.ui.components.TagSlice
import com.example.ui.components.TrendPoint
import com.example.ui.theme.CoralRose
import com.example.ui.theme.ObsidianHairline
import com.example.ui.theme.SageEmerald
import com.example.ui.theme.SoftIndigo
import com.example.ui.theme.WarmAmber
import com.example.ui.viewmodel.RegainViewModel
import com.example.util.PermissionUtils
import java.io.File
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StatsScreen(
    viewModel: RegainViewModel,
    initialSubTab: Int = 0
) {
    val context = LocalContext.current
    val sessions by viewModel.sessions.collectAsStateWithLifecycle()
    val installedApps by viewModel.installedApps.collectAsStateWithLifecycle()
    val usageGranted by viewModel.usagePermissionGranted.collectAsStateWithLifecycle()
    val weeklySplit by viewModel.weeklyCategorySplit.collectAsStateWithLifecycle()
    val studyStamps by viewModel.studyStamps.collectAsStateWithLifecycle()
    val tags by viewModel.tags.collectAsStateWithLifecycle()

    var selectedTab by remember(initialSubTab) { mutableIntStateOf(initialSubTab.coerceIn(0, 3)) }
    var trendDays by remember { mutableIntStateOf(7) }
    var selectedTagFilter by remember { mutableStateOf<String?>(null) }
    var zoomedStamp by remember { mutableStateOf<StudyStampEntity?>(null) }

    Column(modifier = Modifier.fillMaxSize()) {
        TabRow(selectedTabIndex = selectedTab) {
            listOf("Analytics", "Usage & Apps", "Stamp Book", "History").forEachIndexed { idx, title ->
                Tab(
                    selected = selectedTab == idx,
                    onClick = { selectedTab = idx },
                    text = { Text(title, maxLines = 1) }
                )
            }
        }

        when (selectedTab) {
            0 -> {
                // Analytics Charts
                val today = TimeUtils.currentEpochDay()
                val trendPoints = remember(sessions, trendDays) {
                    (trendDays - 1 downTo 0).map { offset ->
                        val day = today - offset
                        val mins = sessions.filter { it.epochDay == day }
                            .sumOf { (it.activeDurationMs / 60_000L).toInt() }
                        val date = LocalDate.ofEpochDay(day)
                        TrendPoint(
                            label = if (offset == 0) "Today" else date.format(DateTimeFormatter.ofPattern("d/M")),
                            minutes = mins
                        )
                    }
                }

                val tagSlices = remember(sessions) {
                    sessions.groupBy { it.tagName }.map { (name, list) ->
                        val mins = list.sumOf { (it.activeDurationMs / 60_000L).toInt().coerceAtLeast(1) }
                        val color = Color(list.firstOrNull()?.tagColorHex ?: 0xFFF59E0B)
                        TagSlice(name, mins, color)
                    }.sortedByDescending { it.minutes }
                }

                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    item { Spacer(modifier = Modifier.height(6.dp)) }

                    item {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, ObsidianHairline)
                        ) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                Text("Productive vs Distracting vs Others", style = MaterialTheme.typography.titleMedium)
                                Text(
                                    text = if (usageGranted) "Live Android UsageStats" else "Preview sample data • Grant Usage Access for real stats",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(modifier = Modifier.height(12.dp))
                                StackedCategoryBarChart(items = weeklySplit)
                                Spacer(modifier = Modifier.height(10.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                                    LegendDot("Productive", SageEmerald)
                                    LegendDot("Distracting", CoralRose)
                                    LegendDot("Others", SoftIndigo)
                                }
                            }
                        }
                    }

                    item {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, ObsidianHairline)
                        ) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("Focus Hours Trend", style = MaterialTheme.typography.titleMedium)
                                    SingleChoiceSegmentedButtonRow {
                                        SegmentedButton(
                                            selected = trendDays == 7,
                                            onClick = { trendDays = 7 },
                                            shape = SegmentedButtonDefaults.itemShape(0, 2)
                                        ) { Text("7D") }
                                        SegmentedButton(
                                            selected = trendDays == 30,
                                            onClick = { trendDays = 30 },
                                            shape = SegmentedButtonDefaults.itemShape(1, 2)
                                        ) { Text("30D") }
                                    }
                                }
                                Spacer(modifier = Modifier.height(10.dp))
                                FocusTrendChart(points = trendPoints)
                            }
                        }
                    }

                    item {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, ObsidianHairline)
                        ) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                Text("Focus Tag Breakdown", style = MaterialTheme.typography.titleMedium)
                                Spacer(modifier = Modifier.height(12.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                                ) {
                                    TagDistributionDonut(slices = tagSlices)
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        if (tagSlices.isEmpty()) {
                                            Text(
                                                "Complete a >1m focus session to populate subject analytics.",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        } else {
                                            val totalMins = tagSlices.sumOf { it.minutes }.coerceAtLeast(1)
                                            tagSlices.forEach { slice ->
                                                val pct = (slice.minutes * 100) / totalMins
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.SpaceBetween
                                                ) {
                                                    LegendDot(slice.name, slice.color)
                                                    Text(
                                                        "${TimeUtils.formatMinutesCompact(slice.minutes)} ($pct%)",
                                                        style = MaterialTheme.typography.bodySmall
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    item { Spacer(modifier = Modifier.height(16.dp)) }
                }
            }

            1 -> {
                // Usage & Custom App Categorization
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    item { Spacer(modifier = Modifier.height(6.dp)) }

                    if (!usageGranted) {
                        item {
                            Card(
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(14.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("Preview Sample Usage", style = MaterialTheme.typography.titleSmall)
                                        Text(
                                            "Enable Usage Access to read live app foreground minutes on-device.",
                                            style = MaterialTheme.typography.bodySmall
                                        )
                                    }
                                    OutlinedButton(
                                        onClick = { PermissionUtils.openUsageAccessSettings(context) },
                                        modifier = Modifier.height(48.dp)
                                    ) { Text("Enable") }
                                }
                            }
                        }
                    }

                    items(installedApps, key = { it.packageName }) { app ->
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, ObsidianHairline),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(app.appName, style = MaterialTheme.typography.titleSmall)
                                        Text(
                                            app.packageName,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Text(
                                        TimeUtils.formatMinutesCompact(app.usedTodayMinutes),
                                        style = MaterialTheme.typography.titleSmall,
                                        color = WarmAmber
                                    )
                                }
                                Spacer(modifier = Modifier.height(8.dp))
                                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                                    AppCategory.entries.forEachIndexed { idx, cat ->
                                        SegmentedButton(
                                            selected = app.category == cat,
                                            onClick = { viewModel.setAppCategory(app.packageName, app.appName, cat) },
                                            shape = SegmentedButtonDefaults.itemShape(idx, AppCategory.entries.size),
                                            modifier = Modifier.testTag("cat_${app.packageName}_${cat.name}")
                                        ) {
                                            Text(cat.label, maxLines = 1)
                                        }
                                    }
                                }
                            }
                        }
                    }
                    item { Spacer(modifier = Modifier.height(16.dp)) }
                }
            }

            2 -> {
                // Monthly Stamp Book Calendar Grid
                val currentMonth = YearMonth.now()
                val daysInMonth = currentMonth.lengthOfMonth()
                val stampsByDay = remember(studyStamps) {
                    studyStamps.groupBy { LocalDate.ofEpochDay(it.epochDay) }
                }

                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item { Spacer(modifier = Modifier.height(6.dp)) }
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text("Desk Stamp Book", style = MaterialTheme.typography.titleLarge)
                                Text(
                                    "${currentMonth.month.name.lowercase().replaceFirstChar { it.uppercase() }} ${currentMonth.year} • ${studyStamps.size} total stamps",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    // 7-column calendar rows
                    val weeks = (1..daysInMonth).chunked(7)
                    items(weeks) { weekDays ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            for (i in 0 until 7) {
                                val dayNum = weekDays.getOrNull(i)
                                if (dayNum == null) {
                                    Spacer(modifier = Modifier.weight(1f))
                                } else {
                                    val date = currentMonth.atDay(dayNum)
                                    val stamp = stampsByDay[date]?.firstOrNull()
                                    Surface(
                                        color = if (stamp != null) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
                                        shape = RoundedCornerShape(10.dp),
                                        border = BorderStroke(1.dp, if (stamp != null) WarmAmber else ObsidianHairline),
                                        modifier = Modifier
                                            .weight(1f)
                                            .aspectRatio(0.85f)
                                            .clickable(enabled = stamp != null) { zoomedStamp = stamp }
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            if (stamp != null && stamp.filePath.isNotBlank() && File(stamp.filePath).exists()) {
                                                AsyncImage(
                                                    model = File(stamp.filePath),
                                                    contentDescription = "Study Stamp day $dayNum",
                                                    contentScale = ContentScale.Crop,
                                                    modifier = Modifier
                                                        .fillMaxSize()
                                                        .clip(RoundedCornerShape(10.dp))
                                                )
                                            }
                                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                                Text(
                                                    text = "$dayNum",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.Bold
                                                )
                                                if (stamp != null) {
                                                    Icon(
                                                        Icons.Default.CameraAlt,
                                                        contentDescription = "Stamped",
                                                        tint = WarmAmber,
                                                        modifier = Modifier.size(14.dp)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    if (studyStamps.isEmpty()) {
                        item {
                            Card(
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                border = BorderStroke(1.dp, ObsidianHairline)
                            ) {
                                Text(
                                    text = "Finish any focus session (> 1 min) and tap 'Snap Desk Stamp' to fill your monthly Stamp Book—all photos stay strictly inside private app storage.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(16.dp)
                                )
                            }
                        }
                    }
                    item { Spacer(modifier = Modifier.height(16.dp)) }
                }
            }

            else -> {
                // Session History Log with tag filters & delete
                val filteredSessions = remember(sessions, selectedTagFilter) {
                    if (selectedTagFilter == null) sessions
                    else sessions.filter { it.tagName == selectedTagFilter }
                }
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    item { Spacer(modifier = Modifier.height(6.dp)) }
                    item {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(
                                selected = selectedTagFilter == null,
                                onClick = { selectedTagFilter = null },
                                label = { Text("All") }
                            )
                            tags.forEach { tag ->
                                FilterChip(
                                    selected = selectedTagFilter == tag.name,
                                    onClick = { selectedTagFilter = tag.name },
                                    label = { Text(tag.name) }
                                )
                            }
                        }
                    }
                    if (filteredSessions.isEmpty()) {
                        item {
                            Card(
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                border = BorderStroke(1.dp, ObsidianHairline),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    "No logged focus sessions yet (> 60s). Start a session in the Timer tab!",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(18.dp)
                                )
                            }
                        }
                    } else {
                        items(filteredSessions, key = { it.id }) { session ->
                            Card(
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                border = BorderStroke(1.dp, ObsidianHairline),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(14.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            Box(
                                                modifier = Modifier
                                                    .size(10.dp)
                                                    .background(Color(session.tagColorHex), CircleShape)
                                            )
                                            Text(
                                                "${session.tagName} • ${TimeUtils.formatDurationHms(session.activeDurationMs)}",
                                                style = MaterialTheme.typography.titleSmall
                                            )
                                        }
                                        Text(
                                            text = "${session.mode} • Paused excluded: ${TimeUtils.formatDurationHms(session.pausedDurationMs)}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    IconButton(onClick = { viewModel.deleteSession(session.id) }) {
                                        Icon(Icons.Default.Delete, contentDescription = "Delete session")
                                    }
                                }
                            }
                        }
                    }
                    item { Spacer(modifier = Modifier.height(16.dp)) }
                }
            }
        }
    }

    zoomedStamp?.let { stamp ->
        AlertDialog(
            onDismissRequest = { zoomedStamp = null },
            title = { Text("${stamp.tagName} • ${stamp.durationMinutes}m") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (stamp.filePath.isNotBlank() && File(stamp.filePath).exists()) {
                        AsyncImage(
                            model = File(stamp.filePath),
                            contentDescription = "Zoomed Desk Stamp",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(220.dp)
                                .clip(RoundedCornerShape(14.dp))
                        )
                    }
                    if (stamp.note.isNotBlank()) {
                        Text(stamp.note, style = MaterialTheme.typography.bodyMedium)
                    }
                    Text(
                        "Stored locally on device • ${LocalDate.ofEpochDay(stamp.epochDay)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { zoomedStamp = null }) { Text("Close") }
            }
        )
    }
}

@Composable
private fun LegendDot(label: String, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Box(modifier = Modifier.size(10.dp).background(color, CircleShape))
        Text(label, style = MaterialTheme.typography.bodySmall)
    }
}
