package com.example.ui.screens.settings

import android.Manifest
import android.content.Intent
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Android
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Upload
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.domain.ExamCatalog
import com.example.domain.FeatureFlags
import com.example.domain.TimeUtils
import com.example.ui.screens.onboarding.PermissionPrimeCard
import com.example.ui.theme.CoralRose
import com.example.ui.theme.ObsidianHairline
import com.example.ui.theme.SageEmerald
import com.example.ui.theme.WarmAmber
import com.example.ui.viewmodel.RegainViewModel
import com.example.util.PermissionUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import kotlin.math.roundToInt

private data class MascotBadgeReward(val name: String, val costCoins: Int)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    viewModel: RegainViewModel,
    onBack: () -> Unit,
    onOpenBlockerHub: () -> Unit,
    onOpenYoutubeStudy: () -> Unit,
    onOpenBrowserStudy: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val userPrefs by viewModel.userPrefs.collectAsStateWithLifecycle()
    val activeTimer by viewModel.activeTimer.collectAsStateWithLifecycle()
    val permissionHealth by viewModel.permissionHealth.collectAsStateWithLifecycle()
    val sessions by viewModel.sessions.collectAsStateWithLifecycle()
    val schedules by viewModel.schedules.collectAsStateWithLifecycle()
    val studyStamps by viewModel.studyStamps.collectAsStateWithLifecycle()

    var nameInput by remember(userPrefs.userName) { mutableStateOf(userPrefs.userName) }
    var examInput by remember(userPrefs.examName) { mutableStateOf(userPrefs.examName) }
    var yearInput by remember(userPrefs.examYear) { mutableIntStateOf(userPrefs.examYear) }
    var goalInput by remember(userPrefs.dailyGoalMinutes) { mutableIntStateOf(userPrefs.dailyGoalMinutes) }
    var showExamPickerDialog by remember { mutableStateOf(false) }
    var clearConfirmStage by remember { mutableIntStateOf(0) }
    var isSharingApk by remember { mutableStateOf(false) }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refreshUsageAndPermissions()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val exportBackupLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val json = viewModel.buildBackupJson()
                withContext(Dispatchers.IO) {
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        out.write(json.toByteArray(Charsets.UTF_8))
                    }
                }
                viewModel.showStatus("Backup exported cleanly to JSON.")
            }
        }
    }

    val importBackupLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val raw = withContext(Dispatchers.IO) {
                    context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }.orEmpty()
                }
                if (raw.isNotBlank()) {
                    viewModel.restoreBackupJson(raw)
                        .onSuccess { count -> viewModel.showStatus("Restored $count items from backup.") }
                        .onFailure { viewModel.showStatus("Invalid backup file.") }
                }
            }
        }
    }

    val notificationLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { viewModel.refreshUsageAndPermissions() }

    val cameraLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { viewModel.refreshUsageAndPermissions() }

    val deviceAdminLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { viewModel.refreshUsageAndPermissions() }

    val unlockedBadges = remember(userPrefs.unlockedBadgesCsv) {
        userPrefs.unlockedBadgesCsv.split(",").filter { it.isNotBlank() }.toSet()
    }
    val badgeCatalog = remember {
        listOf(
            MascotBadgeReward("Scholar", 0),
            MascotBadgeReward("Night Owl", 30),
            MascotBadgeReward("Amber Crown", 60),
            MascotBadgeReward("Zen Halo", 100),
            MascotBadgeReward("Topper Cap", 150)
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Settings") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item { Spacer(modifier = Modifier.height(4.dp)) }

            // 1. Personal Free Edition Badge + Privacy Guarantee
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = Color.White,
                            border = BorderStroke(1.dp, ObsidianHairline),
                            modifier = Modifier.size(44.dp)
                        ) {
                            Image(
                                painter = painterResource(id = R.drawable.flying_logo),
                                contentDescription = "FLYING logo",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(4.dp)
                            )
                        }
                        Column {
                            Text(
                                text = "FLYING • 100% Free Personal Edition",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            Text(
                                text = "All Pro features unlocked (${FeatureFlags.ALL_UNLOCKED}). Screen content, usage stats, and desk photos never leave your device.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                    }
                }
            }

            // 2. Profile & Exam Editor
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, ObsidianHairline)
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Study Profile", style = MaterialTheme.typography.titleMedium)
                        OutlinedTextField(
                            value = nameInput,
                            onValueChange = { nameInput = it },
                            label = { Text("Name") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("settings_name_input")
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Target Exam", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text("$examInput ($yearInput)", style = MaterialTheme.typography.titleSmall)
                            }
                            OutlinedButton(
                                onClick = { showExamPickerDialog = true },
                                modifier = Modifier.height(48.dp)
                            ) { Text("Change") }
                        }
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(2026, 2027, 2028, 2029, 2030).forEach { yr ->
                                FilterChip(
                                    selected = yearInput == yr,
                                    onClick = { yearInput = yr },
                                    label = { Text("$yr") }
                                )
                            }
                        }
                        Text("Daily Goal: ${TimeUtils.formatMinutesCompact(goalInput)}", style = MaterialTheme.typography.bodyMedium)
                        Slider(
                            value = goalInput.toFloat(),
                            onValueChange = { goalInput = (it / 15f).roundToInt() * 15 },
                            valueRange = 30f..720f
                        )
                        Button(
                            onClick = {
                                viewModel.saveOnboardingProfile(nameInput, examInput, yearInput, goalInput, null)
                                viewModel.showStatus("Study profile updated.")
                            },
                            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("settings_save_profile_button")
                        ) { Text("Save Profile") }
                    }
                }
            }

            // 3. Blocker & Study Mode Shortcuts
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, ObsidianHairline)
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Distraction Shields & Study Tools", style = MaterialTheme.typography.titleMedium)
                        OutlinedButton(
                            onClick = onOpenBlockerHub,
                            modifier = Modifier.fillMaxWidth().height(48.dp)
                        ) {
                            Icon(Icons.Default.Block, contentDescription = null, tint = CoralRose)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("App, Reels/Shorts & Website Blocker")
                        }
                        OutlinedButton(
                            onClick = onOpenYoutubeStudy,
                            modifier = Modifier.fillMaxWidth().height(48.dp)
                        ) {
                            Icon(Icons.Default.PlayCircle, contentDescription = null, tint = WarmAmber)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("YouTube Study Mode & Allowlist")
                        }
                        OutlinedButton(
                            onClick = onOpenBrowserStudy,
                            modifier = Modifier.fillMaxWidth().height(48.dp)
                        ) {
                            Icon(Icons.Default.Language, contentDescription = null, tint = SageEmerald)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Browser Study Mode & Domains")
                        }
                    }
                }
            }

            // 4. App Preferences & Rega Coin Shop
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, ObsidianHairline)
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Appearance, Feedback & Rega Rewards", style = MaterialTheme.typography.titleMedium)
                        SettingsSwitchRow("Dynamic System Colors (Android 12+)", userPrefs.useDynamicColor) {
                            viewModel.updateSettings(useDynamicColor = it)
                        }
                        SettingsSwitchRow("Completion Sound Chime", userPrefs.soundEffectsEnabled) {
                            viewModel.updateSettings(soundEffects = it)
                        }
                        SettingsSwitchRow("Haptic Feedback", userPrefs.hapticsEnabled) {
                            viewModel.updateSettings(haptics = it)
                        }
                        SettingsSwitchRow("Schedule Start Alarms", userPrefs.alarmsEnabled) {
                            viewModel.updateSettings(alarms = it)
                        }
                        SettingsSwitchRow("Focus Coins & Mascot Badges", userPrefs.focusCoinsEnabled) {
                            viewModel.updateSettings(focusCoinsEnabled = it)
                        }

                        if (userPrefs.focusCoinsEnabled) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Rega Mascot Badges", style = MaterialTheme.typography.titleSmall)
                                Surface(
                                    color = MaterialTheme.colorScheme.primaryContainer,
                                    shape = RoundedCornerShape(50)
                                ) {
                                    Text(
                                        "${userPrefs.focusCoins} Focus Coins",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }
                            }
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                badgeCatalog.forEach { badge ->
                                    val isUnlocked = unlockedBadges.contains(badge.name)
                                    val isSelected = userPrefs.selectedMascotBadge == badge.name
                                    val canAfford = userPrefs.focusCoins >= badge.costCoins
                                    FilterChip(
                                        selected = isSelected,
                                        enabled = isUnlocked || canAfford,
                                        onClick = { viewModel.unlockOrSelectBadge(badge.name, badge.costCoins) },
                                        label = {
                                            Text(
                                                if (isUnlocked) badge.name
                                                else "${badge.name} (${badge.costCoins}c)"
                                            )
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 5. Permissions Health Dashboard
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, ObsidianHairline)
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Permissions Health", style = MaterialTheme.typography.titleMedium)
                            IconButton(onClick = { viewModel.refreshUsageAndPermissions() }) {
                                Icon(Icons.Default.Refresh, contentDescription = "Refresh Permissions")
                            }
                        }
                        PermissionPrimeCard(
                            title = "Usage Access",
                            explanation = "Reads local app screen time & enforces Daily App Limits.",
                            granted = permissionHealth.usageAccess,
                            onAction = { PermissionUtils.openUsageAccessSettings(context) }
                        )
                        PermissionPrimeCard(
                            title = "Accessibility Shield",
                            explanation = "On-device Reels/Shorts/Spotlight, blocked app & URL guard.",
                            granted = permissionHealth.accessibilityService,
                            onAction = { PermissionUtils.openAccessibilitySettings(context) }
                        )
                        PermissionPrimeCard(
                            title = "Display Over Other Apps",
                            explanation = "Displays Mindful Prompts & Strict Lock reliably.",
                            granted = permissionHealth.overlayPermission,
                            onAction = { PermissionUtils.openOverlaySettings(context) }
                        )
                        PermissionPrimeCard(
                            title = "Notifications & Exact Alarms",
                            explanation = "Runs foreground timer & exact schedule reminders.",
                            granted = permissionHealth.notifications && permissionHealth.exactAlarms,
                            onAction = {
                                if (!permissionHealth.notifications && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                    notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                } else {
                                    PermissionUtils.openExactAlarmSettings(context)
                                }
                            }
                        )
                        PermissionPrimeCard(
                            title = "Battery Optimization Exemption",
                            explanation = "Keeps long sessions uninterrupted in background.",
                            granted = permissionHealth.batteryExempt,
                            onAction = { PermissionUtils.openBatteryOptimizationSettings(context) }
                        )
                        PermissionPrimeCard(
                            title = "Device Admin (Strict Uninstall Lock)",
                            explanation = "Optional uninstall safeguard during active Strict Mode.",
                            granted = permissionHealth.deviceAdmin,
                            onAction = { runCatching { deviceAdminLauncher.launch(PermissionUtils.buildDeviceAdminIntent(context)) } }
                        )
                        PermissionPrimeCard(
                            title = "Camera (Study Stamps)",
                            explanation = "Captures private Desk Stamps saved strictly on-device.",
                            granted = permissionHealth.camera,
                            onAction = { cameraLauncher.launch(Manifest.permission.CAMERA) }
                        )
                    }
                }
            }

            // 6. Backup, Diagnostics & Data Wipe
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, ObsidianHairline)
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Local Backup & Diagnostics", style = MaterialTheme.typography.titleMedium)
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                            OutlinedButton(
                                onClick = { exportBackupLauncher.launch("flying_backup.json") },
                                modifier = Modifier.weight(1f).height(48.dp)
                            ) {
                                Icon(Icons.Default.Upload, contentDescription = null)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Export")
                            }
                            OutlinedButton(
                                onClick = { importBackupLauncher.launch(arrayOf("application/json", "*/*")) },
                                modifier = Modifier.weight(1f).height(48.dp)
                            ) {
                                Icon(Icons.Default.Download, contentDescription = null)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Import")
                            }
                        }
                        OutlinedButton(
                            onClick = {
                                val diag = JSONObject().apply {
                                    put("app", "FLYING")
                                    put("allUnlocked", FeatureFlags.ALL_UNLOCKED)
                                    put("exam", userPrefs.examName)
                                    put("sessionsCount", sessions.size)
                                    put("schedulesCount", schedules.size)
                                    put("stampsCount", studyStamps.size)
                                    put("usageAccess", permissionHealth.usageAccess)
                                    put("accessibility", permissionHealth.accessibilityService)
                                    put("overlay", permissionHealth.overlayPermission)
                                    put("exactAlarms", permissionHealth.exactAlarms)
                                    put("batteryExempt", permissionHealth.batteryExempt)
                                }.toString(2)
                                val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_SUBJECT, "FLYING Diagnostics (Non-Sensitive)")
                                    putExtra(Intent.EXTRA_TEXT, diag)
                                }
                                context.startActivity(Intent.createChooser(sendIntent, "Share Diagnostics"))
                            },
                            modifier = Modifier.fillMaxWidth().height(48.dp)
                        ) {
                            Icon(Icons.Default.Share, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Share Non-Sensitive Diagnostics JSON")
                        }
                        OutlinedButton(
                            onClick = {
                                if (isSharingApk) return@OutlinedButton
                                isSharingApk = true
                                scope.launch {
                                    val shareResult = withContext(Dispatchers.IO) {
                                        runCatching {
                                            val srcPath = context.applicationInfo.sourceDir
                                            val srcFile = File(srcPath)
                                            val outFile = File(context.cacheDir, "FLYING.apk")
                                            srcFile.inputStream().use { input ->
                                                outFile.outputStream().use { output ->
                                                    input.copyTo(output)
                                                }
                                            }
                                            FileProvider.getUriForFile(
                                                context,
                                                "${context.packageName}.fileprovider",
                                                outFile
                                            )
                                        }
                                    }
                                    isSharingApk = false
                                    shareResult.onSuccess { uri ->
                                        val apkIntent = Intent(Intent.ACTION_SEND).apply {
                                            type = "application/vnd.android.package-archive"
                                            putExtra(Intent.EXTRA_STREAM, uri)
                                            putExtra(Intent.EXTRA_SUBJECT, "FLYING Android APK")
                                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                        }
                                        runCatching {
                                            context.startActivity(Intent.createChooser(apkIntent, "Share FLYING APK"))
                                        }.onFailure {
                                            viewModel.showStatus("No app available to share the APK file.")
                                        }
                                    }.onFailure {
                                        viewModel.showStatus("Unable to prepare APK file from installed package.")
                                    }
                                }
                            },
                            enabled = !isSharingApk,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("share_apk_button")
                        ) {
                            Icon(Icons.Default.Android, contentDescription = null, tint = SageEmerald)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(if (isSharingApk) "Preparing FLYING.apk..." else "Share App APK (Phone to Phone)")
                        }
                        Button(
                            onClick = { clearConfirmStage = 1 },
                            enabled = !(activeTimer.isRunning && activeTimer.isStrict),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.errorContainer,
                                contentColor = MaterialTheme.colorScheme.onErrorContainer
                            ),
                            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("clear_all_data_button")
                        ) {
                            Icon(Icons.Default.DeleteForever, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                if (activeTimer.isRunning && activeTimer.isStrict) "Disabled During Strict Mode"
                                else "Clear All Local Data"
                            )
                        }
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(20.dp)) }
        }
    }

    if (showExamPickerDialog) {
        var customExam by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showExamPickerDialog = false },
            title = { Text("Select Target Exam") },
            text = {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.height(320.dp)) {
                    item {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            OutlinedTextField(
                                value = customExam,
                                onValueChange = { customExam = it },
                                label = { Text("Custom exam") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            Button(onClick = {
                                if (customExam.isNotBlank()) {
                                    examInput = customExam.trim()
                                    showExamPickerDialog = false
                                }
                            }) { Text("Set") }
                        }
                    }
                    items(ExamCatalog.presets.size) { idx ->
                        val ex = ExamCatalog.presets[idx]
                        Surface(
                            color = if (examInput == ex.name) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth().clickable {
                                examInput = ex.name
                                showExamPickerDialog = false
                            }
                        ) {
                            Text(
                                "${ex.name} (${ex.country})",
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showExamPickerDialog = false }) { Text("Close") }
            }
        )
    }

    if (clearConfirmStage == 1) {
        AlertDialog(
            onDismissRequest = { clearConfirmStage = 0 },
            title = { Text("Erase Local Study Data?") },
            text = { Text("This deletes all sessions, schedules, blocked lists, and local Desk Stamps stored on this device.") },
            confirmButton = {
                Button(onClick = { clearConfirmStage = 2 }) { Text("Continue") }
            },
            dismissButton = {
                TextButton(onClick = { clearConfirmStage = 0 }) { Text("Cancel") }
            }
        )
    }

    if (clearConfirmStage == 2) {
        AlertDialog(
            onDismissRequest = { clearConfirmStage = 0 },
            title = { Text("Final Confirmation") },
            text = { Text("Are you completely sure? Export a backup first if you want to keep your history.") },
            confirmButton = {
                Button(
                    onClick = {
                        clearConfirmStage = 0
                        viewModel.clearAllLocalData { cleared ->
                            viewModel.showStatus(
                                if (cleared) "All local data reset cleanly."
                                else "Cannot clear data while Strict Mode is active."
                            )
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = CoralRose)
                ) { Text("Erase Everything") }
            },
            dismissButton = {
                TextButton(onClick = { clearConfirmStage = 0 }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun SettingsSwitchRow(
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
