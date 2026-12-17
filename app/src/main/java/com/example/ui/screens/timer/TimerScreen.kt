package com.example.ui.screens.timer

import android.Manifest
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.domain.FocusTheme
import com.example.domain.FocusTrack
import com.example.domain.RegaMood
import com.example.domain.TimeUtils
import com.example.domain.TimerMode
import com.example.ui.components.FocusThemeBackdrop
import com.example.ui.components.RegaMascot
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.ObsidianHairline
import com.example.ui.theme.WarmAmber
import com.example.ui.viewmodel.RegainViewModel
import com.example.util.PermissionUtils

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun TimerScreen(
    viewModel: RegainViewModel,
    onShortSessionDiscardedToHome: () -> Unit
) {
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    val userPrefs by viewModel.userPrefs.collectAsStateWithLifecycle()
    val activeTimer by viewModel.activeTimer.collectAsStateWithLifecycle()
    val tags by viewModel.tags.collectAsStateWithLifecycle()
    val nowMs by viewModel.nowMs.collectAsStateWithLifecycle()
    val pendingStamp by viewModel.pendingStampPrompt.collectAsStateWithLifecycle()

    var selectedMode by remember(activeTimer.mode) { mutableStateOf(activeTimer.mode) }
    var countdownMinutes by remember { mutableIntStateOf(25) }
    var customHoursInput by remember { mutableStateOf("0") }
    var customMinsInput by remember { mutableStateOf("45") }
    var showCustomDurationDialog by remember { mutableStateOf(false) }

    var isStrict by remember(activeTimer.isStrict) { mutableStateOf(activeTimer.isStrict) }
    var hideHome by remember(activeTimer.hideHomeScreen) { mutableStateOf(activeTimer.hideHomeScreen) }
    var blockProtection by remember(activeTimer.blockProtection) { mutableStateOf(activeTimer.blockProtection) }

    var showAudioDrawer by remember { mutableStateOf(false) }
    var showThemeDrawer by remember { mutableStateOf(false) }
    var showTagManagerDialog by remember { mutableStateOf(false) }
    var showPomodoroConfigDialog by remember { mutableStateOf(false) }
    var showStrictInfoSheet by remember { mutableStateOf(false) }

    val activeElapsedMs = remember(activeTimer, nowMs) {
        viewModel.localRepo.computeActiveElapsedMs(activeTimer, nowMs)
    }

    val displayMs = if (activeTimer.isRunning) {
        if (activeTimer.mode == TimerMode.STOPWATCH) activeElapsedMs
        else (activeTimer.targetDurationMs - activeElapsedMs).coerceAtLeast(0L)
    } else {
        when (selectedMode) {
            TimerMode.COUNTDOWN -> countdownMinutes * 60_000L
            TimerMode.STOPWATCH -> 0L
            TimerMode.POMODORO -> activeTimer.pomodoroFocusMinutes * 60_000L
        }
    }

    val activeTag = tags.firstOrNull { it.id == activeTimer.tagId } ?: tags.firstOrNull()

    fun triggerHaptic() {
        if (userPrefs.hapticsEnabled) {
            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        FocusThemeBackdrop(theme = userPrefs.selectedTheme)

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item { Spacer(modifier = Modifier.height(6.dp)) }

            // Mode Switcher (locked while running)
            item {
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    TimerMode.entries.forEachIndexed { index, mode ->
                        SegmentedButton(
                            selected = (if (activeTimer.isRunning) activeTimer.mode else selectedMode) == mode,
                            onClick = { if (!activeTimer.isRunning) selectedMode = mode },
                            enabled = !activeTimer.isRunning,
                            shape = SegmentedButtonDefaults.itemShape(index, TimerMode.entries.size)
                        ) {
                            Text(mode.label)
                        }
                    }
                }
            }

            // Mascot & Clock Face
            item {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.padding(vertical = 8.dp)
                ) {
                    RegaMascot(
                        mood = when {
                            activeTimer.isRunning && activeTimer.isPaused -> RegaMood.SLEEPY
                            activeTimer.isRunning -> RegaMood.FOCUSED
                            else -> RegaMood.IDLE
                        },
                        badgeName = userPrefs.selectedMascotBadge,
                        size = 88.dp
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    if (activeTimer.isRunning && activeTimer.mode == TimerMode.POMODORO) {
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer,
                            shape = RoundedCornerShape(50)
                        ) {
                            Text(
                                text = "${activeTimer.pomodoroPhase.label} • Cycle ${activeTimer.pomodoroCycle}/${activeTimer.pomodoroTotalCycles}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                            )
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                    }
                    Text(
                        text = TimeUtils.formatDurationHms(displayMs),
                        style = MaterialTheme.typography.displayLarge.copy(
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold
                        ),
                        color = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.testTag("timer_clock_display")
                    )
                    if (activeTimer.isRunning && activeTimer.accumulatedPauseMs > 0L) {
                        Text(
                            text = "Paused time excluded: ${TimeUtils.formatDurationHms(activeTimer.accumulatedPauseMs)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    activeTag?.let { tag ->
                        Spacer(modifier = Modifier.height(8.dp))
                        Surface(
                            color = Color(tag.colorHex).copy(alpha = 0.20f),
                            shape = RoundedCornerShape(50)
                        ) {
                            Text(
                                text = tag.name,
                                style = MaterialTheme.typography.labelLarge,
                                color = Color(tag.colorHex),
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 5.dp)
                            )
                        }
                    }
                }
            }

            // Primary Controls
            item {
                if (!activeTimer.isRunning) {
                    Button(
                        onClick = {
                            triggerHaptic()
                            viewModel.startFocusSession(
                                mode = selectedMode,
                                durationMinutes = countdownMinutes,
                                tagId = activeTag?.id ?: 1L,
                                isStrict = isStrict,
                                hideHomeScreen = hideHome,
                                blockProtection = blockProtection,
                                playMusic = userPrefs.isAudioPlaying
                            )
                        },
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(56.dp)
                            .testTag("timer_start_button")
                    ) {
                        Icon(Icons.Default.PlayArrow, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Start ${selectedMode.label}", style = MaterialTheme.typography.titleMedium)
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        if (!activeTimer.isStrict) {
                            Button(
                                onClick = {
                                    triggerHaptic()
                                    if (activeTimer.isPaused) viewModel.resumeActiveSession()
                                    else viewModel.pauseActiveSession()
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(54.dp)
                                    .testTag("timer_pause_resume_button")
                            ) {
                                Icon(
                                    if (activeTimer.isPaused) Icons.Default.PlayArrow else Icons.Default.Pause,
                                    contentDescription = null
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(if (activeTimer.isPaused) "Resume" else "Pause")
                            }
                            OutlinedButton(
                                onClick = {
                                    triggerHaptic()
                                    viewModel.stopActiveSession(onShortSessionDiscardedToHome)
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(54.dp)
                                    .testTag("timer_stop_button")
                            ) {
                                Icon(Icons.Default.Stop, contentDescription = null)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Finish")
                            }
                        } else {
                            // Strict Mode: disable early Stop/Edit controls until countdown hits 00:00
                            val canFinishStopwatch = activeTimer.mode == TimerMode.STOPWATCH
                            OutlinedButton(
                                onClick = {
                                    if (canFinishStopwatch) {
                                        triggerHaptic()
                                        viewModel.stopActiveSession(onShortSessionDiscardedToHome)
                                    } else {
                                        showStrictInfoSheet = true
                                    }
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(54.dp)
                                    .testTag("strict_lock_status_button")
                            ) {
                                Icon(Icons.Default.Lock, contentDescription = null, tint = WarmAmber)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    if (canFinishStopwatch) "Finish Strict Stopwatch"
                                    else "Strict Mode Locked Until 00:00"
                                )
                            }
                        }
                    }
                }
            }

            // Soundscape & Theme Action Row
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = { showAudioDrawer = true },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("timer_music_button")
                    ) {
                        Icon(Icons.Default.MusicNote, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(if (userPrefs.isAudioPlaying) userPrefs.selectedTrack.title else "Focus Music")
                    }
                    OutlinedButton(
                        onClick = { showThemeDrawer = true },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("timer_theme_button")
                    ) {
                        Icon(Icons.Default.Palette, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Theme")
                    }
                }
            }

            // Idle Configuration Controls (hidden during active running timer to keep screen uncluttered)
            if (!activeTimer.isRunning) {
                if (selectedMode == TimerMode.COUNTDOWN) {
                    item {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f)),
                            border = BorderStroke(1.dp, ObsidianHairline),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("Countdown Presets", style = MaterialTheme.typography.titleSmall)
                                    TextButton(onClick = { showCustomDurationDialog = true }) {
                                        Text("Custom")
                                    }
                                }
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    listOf(15, 25, 45, 60, 90, 120).forEach { mins ->
                                        FilterChip(
                                            selected = countdownMinutes == mins,
                                            onClick = { countdownMinutes = mins },
                                            label = { Text(TimeUtils.formatMinutesCompact(mins)) }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                if (selectedMode == TimerMode.POMODORO) {
                    item {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f)),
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
                                Column {
                                    Text("Pomodoro Schedule", style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        "${activeTimer.pomodoroFocusMinutes}m focus / ${activeTimer.pomodoroShortBreakMinutes}m break / ${activeTimer.pomodoroLongBreakMinutes}m long • ${activeTimer.pomodoroTotalCycles} cycles",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                OutlinedButton(
                                    onClick = { showPomodoroConfigDialog = true },
                                    modifier = Modifier.height(48.dp)
                                ) {
                                    Text("Edit")
                                }
                            }
                        }
                    }
                }

                // Focus Tags
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f)),
                        border = BorderStroke(1.dp, ObsidianHairline),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Focus Tag", style = MaterialTheme.typography.titleSmall)
                                TextButton(onClick = { showTagManagerDialog = true }) {
                                    Icon(Icons.Default.Add, contentDescription = null)
                                    Text("Manage")
                                }
                            }
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                tags.forEach { tag ->
                                    FilterChip(
                                        selected = activeTag?.id == tag.id,
                                        onClick = { viewModel.selectTag(tag.id) },
                                        label = { Text(tag.name) }
                                    )
                                }
                            }
                        }
                    }
                }

                // Strict & Block Protection toggles
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f)),
                        border = BorderStroke(1.dp, ObsidianHairline),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Strict Mode (Lock Stop/Edit)", style = MaterialTheme.typography.bodyMedium)
                                Switch(checked = isStrict, onCheckedChange = { isStrict = it })
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Hide Home Screen Lock", style = MaterialTheme.typography.bodyMedium)
                                Switch(checked = hideHome, onCheckedChange = { hideHome = it })
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Anti-Bypass Split/PiP Guard", style = MaterialTheme.typography.bodyMedium)
                                Switch(checked = blockProtection, onCheckedChange = { blockProtection = it })
                            }
                        }
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(16.dp)) }
        }
    }

    // Audio Drawer
    if (showAudioDrawer) {
        ModalBottomSheet(onDismissRequest = { showAudioDrawer = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Offline Focus Soundscapes", style = MaterialTheme.typography.titleLarge)
                    Button(onClick = { viewModel.toggleAudioPlayPause() }) {
                        Text(if (userPrefs.isAudioPlaying) "Pause" else "Play")
                    }
                }
                Text("Volume: ${(userPrefs.audioVolume * 100).toInt()}%", style = MaterialTheme.typography.bodySmall)
                Slider(
                    value = userPrefs.audioVolume,
                    onValueChange = { viewModel.setAudioVolume(it) }
                )
                FocusTrack.entries.forEach { track ->
                    val selected = userPrefs.selectedTrack == track
                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { viewModel.selectAudioTrack(track) }
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(track.title, style = MaterialTheme.typography.titleSmall)
                                Text(
                                    text = track.headphoneNote?.let { "${track.subtitle} • $it" } ?: track.subtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (selected && userPrefs.isAudioPlaying) {
                                Text("Playing", style = MaterialTheme.typography.labelSmall, color = WarmAmber)
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))
            }
        }
    }

    // Visual Focus Theme Drawer
    if (showThemeDrawer) {
        ModalBottomSheet(onDismissRequest = { showThemeDrawer = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("Live Focus Visual Themes", style = MaterialTheme.typography.titleLarge)
                FocusTheme.entries.forEach { theme ->
                    val selected = userPrefs.selectedTheme == theme
                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                viewModel.setFocusTheme(theme)
                                showThemeDrawer = false
                            }
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Text(theme.title, style = MaterialTheme.typography.titleSmall)
                            Text(theme.subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))
            }
        }
    }

    // Custom Countdown Duration Dialog
    if (showCustomDurationDialog) {
        AlertDialog(
            onDismissRequest = { showCustomDurationDialog = false },
            title = { Text("Custom Duration") },
            text = {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = customHoursInput,
                        onValueChange = { customHoursInput = it.filter { ch -> ch.isDigit() }.take(2) },
                        label = { Text("Hours") },
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = customMinsInput,
                        onValueChange = { customMinsInput = it.filter { ch -> ch.isDigit() }.take(2) },
                        label = { Text("Minutes") },
                        modifier = Modifier.weight(1f)
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    val h = customHoursInput.toIntOrNull() ?: 0
                    val m = customMinsInput.toIntOrNull() ?: 25
                    countdownMinutes = (h * 60 + m).coerceIn(1, 720)
                    showCustomDurationDialog = false
                }) { Text("Apply") }
            },
            dismissButton = {
                TextButton(onClick = { showCustomDurationDialog = false }) { Text("Cancel") }
            }
        )
    }

    // Pomodoro Settings Dialog
    if (showPomodoroConfigDialog) {
        var focusM by remember { mutableStateOf(activeTimer.pomodoroFocusMinutes.toString()) }
        var shortM by remember { mutableStateOf(activeTimer.pomodoroShortBreakMinutes.toString()) }
        var longM by remember { mutableStateOf(activeTimer.pomodoroLongBreakMinutes.toString()) }
        var cycles by remember { mutableStateOf(activeTimer.pomodoroTotalCycles.toString()) }
        var autoNext by remember { mutableStateOf(activeTimer.pomodoroAutoTransition) }

        AlertDialog(
            onDismissRequest = { showPomodoroConfigDialog = false },
            title = { Text("Pomodoro Configuration") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(focusM, { focusM = it.filter(Char::isDigit) }, label = { Text("Focus (m)") }, modifier = Modifier.weight(1f))
                        OutlinedTextField(shortM, { shortM = it.filter(Char::isDigit) }, label = { Text("Short (m)") }, modifier = Modifier.weight(1f))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(longM, { longM = it.filter(Char::isDigit) }, label = { Text("Long (m)") }, modifier = Modifier.weight(1f))
                        OutlinedTextField(cycles, { cycles = it.filter(Char::isDigit) }, label = { Text("Cycles") }, modifier = Modifier.weight(1f))
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Auto-start next phase")
                        Switch(checked = autoNext, onCheckedChange = { autoNext = it })
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    viewModel.updatePomodoroSettings(
                        focusM.toIntOrNull() ?: 25,
                        shortM.toIntOrNull() ?: 5,
                        longM.toIntOrNull() ?: 15,
                        cycles.toIntOrNull() ?: 4,
                        autoNext
                    )
                    showPomodoroConfigDialog = false
                }) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { showPomodoroConfigDialog = false }) { Text("Cancel") }
            }
        )
    }

    // Focus Tags CRUD Dialog
    if (showTagManagerDialog) {
        var newTagName by remember { mutableStateOf("") }
        val palette = listOf(0xFFF59E0B, 0xFF34D399, 0xFF818CF8, 0xFFFB7185, 0xFF38BDF8, 0xFFA78BFA)
        var pickedColor by remember { mutableLongStateOf(palette.first()) }

        AlertDialog(
            onDismissRequest = { showTagManagerDialog = false },
            title = { Text("Manage Focus Tags") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = newTagName,
                        onValueChange = { newTagName = it },
                        label = { Text("New Tag Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        palette.forEach { hex ->
                            Box(
                                modifier = Modifier
                                    .size(28.dp)
                                    .background(Color(hex), CircleShape)
                                    .clickable { pickedColor = hex }
                            )
                        }
                    }
                    Button(
                        onClick = {
                            if (newTagName.isNotBlank()) {
                                viewModel.saveTag(0L, newTagName, pickedColor)
                                newTagName = ""
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Add Tag") }
                    tags.forEach { t ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(t.name, color = Color(t.colorHex), style = MaterialTheme.typography.bodyMedium)
                            if (tags.size > 1) {
                                IconButton(onClick = { viewModel.deleteTag(t.id) }) {
                                    Icon(Icons.Default.Delete, contentDescription = "Delete ${t.name}")
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showTagManagerDialog = false }) { Text("Done") }
            }
        )
    }

    // User-triggered Strict Info Sheet (never auto-popped)
    if (showStrictInfoSheet) {
        AlertDialog(
            onDismissRequest = { showStrictInfoSheet = false },
            title = { Text("Strict Mode Active") },
            text = {
                Text("Early exit is locked until the countdown finishes. Emergency dialer & system calls remain accessible at all times.")
            },
            confirmButton = {
                Button(onClick = { showStrictInfoSheet = false }) { Text("Keep Studying") }
            }
        )
    }

    // Post-Session Study Stamp Completion Modal (> 60 seconds only)
    pendingStamp?.let { stampPrompt ->
        var stampNote by remember { mutableStateOf("") }
        var capturedTempUri by remember { mutableStateOf<Uri?>(null) }

        val takePictureLauncher = rememberLauncherForActivityResult(
            ActivityResultContracts.TakePicture()
        ) { success ->
            if (success && capturedTempUri != null) {
                viewModel.saveStudyStamp(capturedTempUri, stampNote)
            }
        }

        val cameraPermissionLauncher = rememberLauncherForActivityResult(
            ActivityResultContracts.RequestPermission()
        ) { granted ->
            if (granted) {
                val file = viewModel.createTempStampFile()
                val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
                capturedTempUri = uri
                takePictureLauncher.launch(uri)
            }
        }

        val photoPickerLauncher = rememberLauncherForActivityResult(
            ActivityResultContracts.PickVisualMedia()
        ) { uri ->
            if (uri != null) {
                viewModel.saveStudyStamp(uri, stampNote)
            }
        }

        AlertDialog(
            onDismissRequest = { viewModel.dismissStampPrompt() },
            title = { Text("Session Complete! ${stampPrompt.durationMinutes}m") },
            text = {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    RegaMascot(mood = RegaMood.CHEERING, badgeName = userPrefs.selectedMascotBadge, size = 72.dp)
                    Text(
                        text = "Snap a private Desk Stamp (${stampPrompt.tagName}) saved strictly on your phone.",
                        style = MaterialTheme.typography.bodySmall
                    )
                    OutlinedTextField(
                        value = stampNote,
                        onValueChange = { stampNote = it.take(100) },
                        label = { Text("1-line study note (optional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Button(
                        onClick = {
                            if (PermissionUtils.hasCameraPermission(context)) {
                                val file = viewModel.createTempStampFile()
                                val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
                                capturedTempUri = uri
                                runCatching { takePictureLauncher.launch(uri) }
                            } else {
                                cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                            }
                        },
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("snap_desk_stamp_button")
                    ) {
                        Icon(Icons.Default.CameraAlt, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Snap Desk Stamp (Camera)")
                    }
                    OutlinedButton(
                        onClick = {
                            photoPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        modifier = Modifier.fillMaxWidth().height(48.dp)
                    ) {
                        Icon(Icons.Default.PhotoLibrary, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Choose Photo / Gallery")
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { viewModel.saveStudyStamp(null, stampNote) }) {
                    Text("Save Text Stamp")
                }
            },
            dismissButton = {
                TextButton(onClick = { viewModel.dismissStampPrompt() }) {
                    Text("Skip")
                }
            }
        )
    }
}
