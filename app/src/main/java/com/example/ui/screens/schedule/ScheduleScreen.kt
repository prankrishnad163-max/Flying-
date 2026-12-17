package com.example.ui.screens.schedule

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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.Snooze
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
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
import com.example.data.local.StudyScheduleEntity
import com.example.domain.ScheduleStatus
import com.example.ui.theme.CoralRose
import com.example.ui.theme.ObsidianHairline
import com.example.ui.theme.SageEmerald
import com.example.ui.theme.WarmAmber
import com.example.ui.viewmodel.RegainViewModel
import java.time.LocalDate

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ScheduleScreen(viewModel: RegainViewModel) {
    val schedules by viewModel.schedules.collectAsStateWithLifecycle()
    val tags by viewModel.tags.collectAsStateWithLifecycle()

    var showWeekGrid by remember { mutableStateOf(false) }
    var selectedDayIndex by remember { mutableIntStateOf((LocalDate.now().dayOfWeek.value - 1).coerceIn(0, 6)) }
    var editingSchedule by remember { mutableStateOf<StudyScheduleEntity?>(null) }
    var showCreateDialog by remember { mutableStateOf(false) }
    var pauseWarningSchedule by remember { mutableStateOf<StudyScheduleEntity?>(null) }
    var snoozeTargetSchedule by remember { mutableStateOf<StudyScheduleEntity?>(null) }

    val dayLabels = listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")
    val dayBits = listOf(1, 2, 4, 8, 16, 32, 64)

    val dayFiltered = remember(schedules, selectedDayIndex) {
        val bit = dayBits[selectedDayIndex]
        schedules.filter { it.isOneTime || (it.daysMask and bit) != 0 }
    }

    Scaffold(
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    editingSchedule = null
                    showCreateDialog = true
                },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.testTag("add_schedule_fab")
            ) {
                Icon(Icons.Default.Add, contentDescription = "Add Study Schedule")
            }
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item { Spacer(modifier = Modifier.height(4.dp)) }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Schedule Planner", style = MaterialTheme.typography.headlineMedium)
                    SingleChoiceSegmentedButtonRow {
                        SegmentedButton(
                            selected = !showWeekGrid,
                            onClick = { showWeekGrid = false },
                            shape = SegmentedButtonDefaults.itemShape(0, 2)
                        ) { Text("Day") }
                        SegmentedButton(
                            selected = showWeekGrid,
                            onClick = { showWeekGrid = true },
                            shape = SegmentedButtonDefaults.itemShape(1, 2)
                        ) { Text("Week") }
                    }
                }
            }

            // Weekly Calendar Strip
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    dayLabels.forEachIndexed { idx, label ->
                        val selected = idx == selectedDayIndex
                        Surface(
                            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, if (selected) WarmAmber else ObsidianHairline),
                            modifier = Modifier
                                .weight(1f)
                                .padding(horizontal = 2.dp)
                                .clickable { selectedDayIndex = idx }
                        ) {
                            Column(
                                modifier = Modifier.padding(vertical = 10.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                                )
                                val count = schedules.count { (it.daysMask and dayBits[idx]) != 0 }
                                Text(
                                    text = "$count",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            if (showWeekGrid) {
                items(dayLabels.indices.toList()) { dayIdx ->
                    val bit = dayBits[dayIdx]
                    val itemsForDay = schedules.filter { (it.daysMask and bit) != 0 }
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, ObsidianHairline),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Text(dayLabels[dayIdx], style = MaterialTheme.typography.titleSmall, color = WarmAmber)
                            Spacer(modifier = Modifier.height(6.dp))
                            if (itemsForDay.isEmpty()) {
                                Text("No blocks scheduled", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            } else {
                                itemsForDay.forEach { sc ->
                                    val h = sc.startMinutesOfDay / 60
                                    val m = sc.startMinutesOfDay % 60
                                    Text(
                                        text = String.format("%02d:%02d • %s (%dm • %s)", h, m, sc.title, sc.durationMinutes, sc.tagName),
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                }
                            }
                        }
                    }
                }
            } else {
                if (dayFiltered.isEmpty()) {
                    item {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, ObsidianHairline),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text("No study blocks on ${dayLabels[selectedDayIndex]}", style = MaterialTheme.typography.titleMedium)
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    "Tap + to add an unlimited repeating or one-time auto-lock study block.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                } else {
                    items(dayFiltered, key = { it.id }) { schedule ->
                        ScheduleTimelineCard(
                            schedule = schedule,
                            onEdit = {
                                editingSchedule = schedule
                                showCreateDialog = true
                            },
                            onPause = { pauseWarningSchedule = schedule },
                            onSnooze = { snoozeTargetSchedule = schedule },
                            onDelete = { viewModel.deleteSchedule(schedule.id) }
                        )
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(72.dp)) }
        }
    }

    // Mandatory Streak Warning Confirmation Dialog before pausing a scheduled session
    pauseWarningSchedule?.let { target ->
        AlertDialog(
            onDismissRequest = { pauseWarningSchedule = null },
            title = { Text("Pause Scheduled Session?") },
            text = {
                Text("Pausing this scheduled session will reset your current streak. Continue?")
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.pauseScheduledSessionWithStreakReset(target)
                        pauseWarningSchedule = null
                    },
                    modifier = Modifier.testTag("confirm_pause_streak_reset_button")
                ) {
                    Text("Pause & Reset Streak")
                }
            },
            dismissButton = {
                TextButton(onClick = { pauseWarningSchedule = null }) {
                    Text("Keep Running")
                }
            }
        )
    }

    // Snooze picker dialog
    snoozeTargetSchedule?.let { target ->
        AlertDialog(
            onDismissRequest = { snoozeTargetSchedule = null },
            title = { Text("Snooze '${target.title}'") },
            text = { Text("Delay the exact auto-lock alarm briefly:") },
            confirmButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = {
                        viewModel.snoozeSchedule(target, 5)
                        snoozeTargetSchedule = null
                    }) { Text("+5 min") }
                    Button(onClick = {
                        viewModel.snoozeSchedule(target, 10)
                        snoozeTargetSchedule = null
                    }) { Text("+10 min") }
                }
            },
            dismissButton = {
                TextButton(onClick = { snoozeTargetSchedule = null }) { Text("Cancel") }
            }
        )
    }

    // Create / Edit Schedule Dialog
    if (showCreateDialog) {
        val initial = editingSchedule
        var title by remember { mutableStateOf(initial?.title ?: "Focused Study Block") }
        var hourInput by remember { mutableStateOf(((initial?.startMinutesOfDay ?: 390) / 60).toString()) }
        var minuteInput by remember { mutableStateOf(((initial?.startMinutesOfDay ?: 390) % 60).toString()) }
        var durationInput by remember { mutableStateOf((initial?.durationMinutes ?: 50).toString()) }
        var daysMask by remember { mutableIntStateOf(initial?.daysMask ?: 127) }
        var isOneTime by remember { mutableStateOf(initial?.isOneTime ?: false) }
        var isStrict by remember { mutableStateOf(initial?.isStrict ?: true) }
        var alarmEnabled by remember { mutableStateOf(initial?.alarmEnabled ?: true) }
        var selectedTagId by remember { mutableLongStateOf(initial?.tagId ?: tags.firstOrNull()?.id ?: 1L) }

        AlertDialog(
            onDismissRequest = { showCreateDialog = false },
            title = { Text(if (initial == null) "New Study Schedule" else "Edit Schedule") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it },
                        label = { Text("Block Title") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("schedule_title_input")
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = hourInput,
                            onValueChange = { hourInput = it.filter(Char::isDigit).take(2) },
                            label = { Text("Hour (0-23)") },
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = minuteInput,
                            onValueChange = { minuteInput = it.filter(Char::isDigit).take(2) },
                            label = { Text("Min") },
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = durationInput,
                            onValueChange = { durationInput = it.filter(Char::isDigit).take(3) },
                            label = { Text("Duration") },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Text("Attach Focus Tag", style = MaterialTheme.typography.labelLarge)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        tags.forEach { tag ->
                            FilterChip(
                                selected = selectedTagId == tag.id,
                                onClick = { selectedTagId = tag.id },
                                label = { Text(tag.name) }
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("One-time only")
                        Switch(checked = isOneTime, onCheckedChange = { isOneTime = it })
                    }
                    if (!isOneTime) {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            dayLabels.forEachIndexed { idx, d ->
                                val bit = dayBits[idx]
                                val on = (daysMask and bit) != 0
                                FilterChip(
                                    selected = on,
                                    onClick = {
                                        daysMask = if (on) (daysMask and bit.inv()) else (daysMask or bit)
                                    },
                                    label = { Text(d) }
                                )
                            }
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Strict Auto-Lock")
                        Switch(checked = isStrict, onCheckedChange = { isStrict = it })
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Start Alarm")
                        Switch(checked = alarmEnabled, onCheckedChange = { alarmEnabled = it })
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val h = (hourInput.toIntOrNull() ?: 6).coerceIn(0, 23)
                        val m = (minuteInput.toIntOrNull() ?: 0).coerceIn(0, 59)
                        val dur = (durationInput.toIntOrNull() ?: 45).coerceIn(5, 360)
                        val tag = tags.firstOrNull { it.id == selectedTagId }
                        viewModel.saveSchedule(
                            StudyScheduleEntity(
                                id = initial?.id ?: 0L,
                                title = title.ifBlank { "Study Block" },
                                daysMask = if (daysMask == 0) 127 else daysMask,
                                startMinutesOfDay = h * 60 + m,
                                durationMinutes = dur,
                                tagId = tag?.id ?: 1L,
                                tagName = tag?.name ?: "Focus",
                                isStrict = isStrict,
                                blockPresetName = if (isStrict) "Strict Lock" else "Standard",
                                alarmEnabled = alarmEnabled,
                                isOneTime = isOneTime
                            )
                        )
                        showCreateDialog = false
                    },
                    modifier = Modifier.testTag("save_schedule_button")
                ) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { showCreateDialog = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun ScheduleTimelineCard(
    schedule: StudyScheduleEntity,
    onEdit: () -> Unit,
    onPause: () -> Unit,
    onSnooze: () -> Unit,
    onDelete: () -> Unit
) {
    val status = enumValues<ScheduleStatus>().firstOrNull { it.name == schedule.status } ?: ScheduleStatus.UPCOMING
    val badgeColor = when (status) {
        ScheduleStatus.RUNNING -> SageEmerald
        ScheduleStatus.PAUSED -> CoralRose
        ScheduleStatus.UPCOMING -> WarmAmber
        ScheduleStatus.ENDED -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    val h = schedule.startMinutesOfDay / 60
    val m = schedule.startMinutesOfDay % 60

    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, ObsidianHairline),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onEdit)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(schedule.title, style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = String.format("%02d:%02d • %dm • %s", h, m, schedule.durationMinutes, schedule.tagName),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Surface(
                    color = badgeColor.copy(alpha = 0.16f),
                    shape = RoundedCornerShape(50)
                ) {
                    Text(
                        text = status.label,
                        style = MaterialTheme.typography.labelSmall,
                        color = badgeColor,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = onSnooze,
                        modifier = Modifier.height(48.dp)
                    ) {
                        Icon(Icons.Default.Snooze, contentDescription = null)
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Snooze")
                    }
                    OutlinedButton(
                        onClick = onPause,
                        modifier = Modifier.height(48.dp).testTag("pause_schedule_${schedule.id}_button")
                    ) {
                        Icon(Icons.Default.Pause, contentDescription = null)
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Pause")
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (schedule.alarmEnabled) {
                        Icon(Icons.Default.Alarm, contentDescription = "Alarm On", tint = WarmAmber)
                    }
                    IconButton(onClick = onDelete) {
                        Icon(Icons.Default.Delete, contentDescription = "Delete Schedule")
                    }
                }
            }
        }
    }
}
