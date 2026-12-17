package com.example.ui.screens.onboarding

import android.Manifest
import android.content.Intent
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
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
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.domain.ExamCatalog
import com.example.domain.RegaMood
import com.example.domain.TimeUtils
import com.example.ui.components.RegaMascot
import com.example.ui.theme.ObsidianHairline
import com.example.ui.theme.SageEmerald
import com.example.ui.theme.WarmAmber
import com.example.ui.viewmodel.RegainViewModel
import com.example.util.GoogleAuthHelper
import com.example.util.PermissionUtils
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OnboardingScreen(
    viewModel: RegainViewModel,
    onCompleted: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val userPrefs by viewModel.userPrefs.collectAsStateWithLifecycle()
    val permissionHealth by viewModel.permissionHealth.collectAsStateWithLifecycle()

    var currentStep by remember(userPrefs.onboardingStep) { mutableIntStateOf(userPrefs.onboardingStep.coerceIn(0, 4)) }
    var nameInput by remember(userPrefs.userName) { mutableStateOf(userPrefs.userName) }
    var discoverySource by remember(userPrefs.discoverySource) { mutableStateOf(userPrefs.discoverySource) }
    var selectedExam by remember(userPrefs.examName) { mutableStateOf(userPrefs.examName) }
    var selectedYear by remember(userPrefs.examYear) { mutableIntStateOf(userPrefs.examYear) }
    var dailyGoalMinutes by remember(userPrefs.dailyGoalMinutes) { mutableIntStateOf(userPrefs.dailyGoalMinutes) }
    var examQuery by remember { mutableStateOf("") }
    var customExam by remember { mutableStateOf("") }
    var authStatus by remember { mutableStateOf<String?>(null) }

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

    val notificationLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { viewModel.refreshUsageAndPermissions() }

    val cameraLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { viewModel.refreshUsageAndPermissions() }

    val deviceAdminLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { viewModel.refreshUsageAndPermissions() }

    fun goToStep(step: Int) {
        val clamped = step.coerceIn(0, 4)
        currentStep = clamped
        viewModel.saveOnboardingProfile(nameInput, selectedExam, selectedYear, dailyGoalMinutes, discoverySource)
        viewModel.setOnboardingStep(clamped)
    }

    Surface(
        modifier = Modifier
            .fillMaxSize()
            .safeDrawingPadding(),
        color = MaterialTheme.colorScheme.background
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 20.dp, vertical = 12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                if (currentStep > 0) {
                    IconButton(
                        onClick = { goToStep(currentStep - 1) },
                        modifier = Modifier.testTag("onboarding_back_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                } else {
                    Spacer(modifier = Modifier.width(48.dp))
                }
                Text(
                    text = "Step ${currentStep + 1} of 5",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                TextButton(
                    onClick = {
                        viewModel.saveOnboardingProfile(nameInput, selectedExam, selectedYear, dailyGoalMinutes, discoverySource)
                        viewModel.finishOnboarding(dailyGoalMinutes)
                        onCompleted()
                    },
                    modifier = Modifier.testTag("onboarding_skip_button")
                ) {
                    Text("Skip")
                }
            }

            LinearProgressIndicator(
                progress = { (currentStep + 1) / 5f },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp)
                    .height(6.dp),
                color = MaterialTheme.colorScheme.primary
            )

            AnimatedContent(
                targetState = currentStep,
                modifier = Modifier.weight(1f),
                label = "onboarding_steps"
            ) { step ->
                when (step) {
                    0 -> {
                        // Step 1: Welcome + Rega + Name + Optional Discovery
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            verticalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            item {
                                Column(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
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
                                        Text(
                                            text = "FLYING",
                                            style = MaterialTheme.typography.titleLarge,
                                            color = WarmAmber
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(10.dp))
                                    RegaMascot(mood = RegaMood.CHEERING, size = 110.dp)
                                    Spacer(modifier = Modifier.height(12.dp))
                                    Text(
                                        text = "Welcome, ${nameInput.ifBlank { "Krishna" }}!",
                                        style = MaterialTheme.typography.headlineLarge
                                    )
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(
                                        text = "Meet Rega, your calm on-device focus companion. Zero paywalls, zero subscriptions, 100% yours.",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            item {
                                OutlinedTextField(
                                    value = nameInput,
                                    onValueChange = { nameInput = it },
                                    label = { Text("Your Name") },
                                    singleLine = true,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("onboarding_name_input")
                                )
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
                                            Text(
                                                text = "How did you find FLYING? (Optional)",
                                                style = MaterialTheme.typography.titleSmall
                                            )
                                            if (discoverySource.isNotBlank()) {
                                                TextButton(onClick = { discoverySource = "" }) {
                                                    Text("Clear")
                                                }
                                            }
                                        }
                                        Spacer(modifier = Modifier.height(8.dp))
                                        FlowRow(
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            verticalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            listOf("Built for Me", "Friend", "YouTube", "Reddit", "Search").forEach { src ->
                                                FilterChip(
                                                    selected = discoverySource == src,
                                                    onClick = { discoverySource = if (discoverySource == src) "" else src },
                                                    label = { Text(src) }
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    1 -> {
                        // Step 2: Searchable Exam Picker & Exam Year
                        val filtered = remember(examQuery) {
                            ExamCatalog.presets.filter {
                                examQuery.isBlank() ||
                                    it.name.contains(examQuery, ignoreCase = true) ||
                                    it.country.contains(examQuery, ignoreCase = true) ||
                                    it.category.contains(examQuery, ignoreCase = true)
                            }
                        }
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            item {
                                Text(
                                    text = "Choose Your Target Exam",
                                    style = MaterialTheme.typography.headlineMedium
                                )
                                Text(
                                    text = "Tailors your motivation story, countdown badge, and daily blocks.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                Text("Target Exam Year", style = MaterialTheme.typography.titleSmall)
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.padding(vertical = 6.dp)
                                ) {
                                    listOf(2026, 2027, 2028, 2029, 2030).forEach { yr ->
                                        FilterChip(
                                            selected = selectedYear == yr,
                                            onClick = { selectedYear = yr },
                                            label = { Text("$yr") }
                                        )
                                    }
                                }
                                OutlinedTextField(
                                    value = examQuery,
                                    onValueChange = { examQuery = it },
                                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                                    label = { Text("Search JEE, NEET, UPSC, SAT, GCSE, MDCAT...") },
                                    singleLine = true,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("exam_search_input")
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    OutlinedTextField(
                                        value = customExam,
                                        onValueChange = { customExam = it },
                                        label = { Text("Or type custom exam") },
                                        singleLine = true,
                                        modifier = Modifier.weight(1f)
                                    )
                                    OutlinedButton(
                                        onClick = {
                                            if (customExam.isNotBlank()) {
                                                selectedExam = customExam.trim()
                                                customExam = ""
                                            }
                                        },
                                        modifier = Modifier.height(52.dp)
                                    ) {
                                        Text("Use")
                                    }
                                }
                            }
                            items(filtered, key = { it.id }) { exam ->
                                val isSelected = selectedExam.equals(exam.name, ignoreCase = true)
                                Card(
                                    shape = RoundedCornerShape(14.dp),
                                    colors = CardDefaults.cardColors(
                                        containerColor = if (isSelected) {
                                            MaterialTheme.colorScheme.primaryContainer
                                        } else {
                                            MaterialTheme.colorScheme.surface
                                        }
                                    ),
                                    border = BorderStroke(
                                        1.dp,
                                        if (isSelected) MaterialTheme.colorScheme.primary else ObsidianHairline
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            selectedExam = exam.name
                                            dailyGoalMinutes = exam.defaultDailyMinutes
                                        }
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(14.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(exam.name, style = MaterialTheme.typography.titleMedium)
                                            Text(
                                                "${exam.country} • ${exam.category}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        if (isSelected) {
                                            Icon(
                                                Icons.Default.CheckCircle,
                                                contentDescription = "Selected",
                                                tint = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    2 -> {
                        // Step 3: Exam Story & Motivation + Daily Study Goal Picker
                        val story = remember(selectedExam) { ExamCatalog.storyForExam(selectedExam) }
                        val daysLeft = remember(selectedYear) { TimeUtils.daysUntilExamYear(selectedYear) }

                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            verticalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            item {
                                Card(
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                    border = BorderStroke(1.dp, WarmAmber.copy(alpha = 0.5f))
                                ) {
                                    Column(modifier = Modifier.padding(18.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Surface(
                                                color = MaterialTheme.colorScheme.primaryContainer,
                                                shape = RoundedCornerShape(50)
                                            ) {
                                                Text(
                                                    text = "$selectedExam $selectedYear",
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                                )
                                            }
                                            Surface(
                                                color = MaterialTheme.colorScheme.secondaryContainer,
                                                shape = RoundedCornerShape(50)
                                            ) {
                                                Text(
                                                    text = "$daysLeft days to target",
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                                )
                                            }
                                        }
                                        Spacer(modifier = Modifier.height(14.dp))
                                        Text(
                                            text = story.storyHeadline,
                                            style = MaterialTheme.typography.titleLarge
                                        )
                                        Spacer(modifier = Modifier.height(8.dp))
                                        Text(
                                            text = story.storyBody,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                            item {
                                Card(
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                    border = BorderStroke(1.dp, ObsidianHairline)
                                ) {
                                    Column(modifier = Modifier.padding(18.dp)) {
                                        Text("Daily Focus Goal", style = MaterialTheme.typography.titleMedium)
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Text(
                                            text = TimeUtils.formatMinutesCompact(dailyGoalMinutes) + " / day",
                                            style = MaterialTheme.typography.headlineMedium,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                        Slider(
                                            value = dailyGoalMinutes.toFloat(),
                                            onValueChange = { dailyGoalMinutes = (it / 15f).roundToInt() * 15 },
                                            valueRange = 30f..720f,
                                            modifier = Modifier.testTag("daily_goal_slider")
                                        )
                                        FlowRow(
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            verticalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            listOf(60, 120, 240, 360, 480, 600).forEach { mins ->
                                                FilterChip(
                                                    selected = dailyGoalMinutes == mins,
                                                    onClick = { dailyGoalMinutes = mins },
                                                    label = { Text(TimeUtils.formatMinutesCompact(mins)) }
                                                )
                                            }
                                        }
                                        Spacer(modifier = Modifier.height(8.dp))
                                        Text(
                                            text = "Completing setup automatically creates your morning & evening daily study schedule.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }

                    3 -> {
                        // Step 4: Optional Google / Local Profile
                        val signedInUser = remember { runCatching { Firebase.auth.currentUser }.getOrNull() }
                        Column(
                            modifier = Modifier.fillMaxSize(),
                            verticalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            Text("Profile & Cloud Rooms (Optional)", style = MaterialTheme.typography.headlineMedium)
                            Text(
                                text = "FLYING works 100% offline without login. Connect Google Sign-In now if you also want live Multiplayer Focus Rooms & Leaderboards—your screen stats and desk photos still stay strictly on-device.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Card(
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                border = BorderStroke(1.dp, ObsidianHairline)
                            ) {
                                Column(modifier = Modifier.padding(18.dp)) {
                                    Text(
                                        text = if (signedInUser != null) {
                                            "Connected as ${signedInUser.displayName ?: signedInUser.email ?: "Krishna"}"
                                        } else {
                                            "Local Offline Mode Active (${nameInput.ifBlank { "Krishna" }})"
                                        },
                                        style = MaterialTheme.typography.titleMedium
                                    )
                                    Spacer(modifier = Modifier.height(10.dp))
                                    if (signedInUser == null) {
                                        OutlinedButton(
                                            onClick = {
                                                val cm = CredentialManager.create(context)
                                                GoogleAuthHelper.onGoogleSignInClicked(
                                                    context = context,
                                                    credentialManager = cm,
                                                    onAuthSuccess = { authStatus = "Google account connected for live Groups!" },
                                                    onAuthError = { authStatus = it },
                                                    scope = scope,
                                                    onAuthCancelled = { authStatus = "Sign-in cancelled — offline mode stays active." }
                                                )
                                            },
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(48.dp)
                                                .testTag("onboarding_google_signin_button")
                                        ) {
                                            Text("Sign in with Google (Optional)")
                                        }
                                    }
                                    authStatus?.let {
                                        Spacer(modifier = Modifier.height(8.dp))
                                        Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                                    }
                                }
                            }
                        }
                    }

                    else -> {
                        // Step 5: 7 Permission Priming Cards
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            item {
                                Text("On-Device Privacy Permissions", style = MaterialTheme.typography.headlineMedium)
                                Text(
                                    text = "Grant what you need now or anytime later in Settings. Everything runs strictly on your phone.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            item {
                                PermissionPrimeCard(
                                    title = "1. Usage Access",
                                    explanation = "Reads daily app foreground totals locally so your Screen Time chart and Daily App Limits are accurate.",
                                    granted = permissionHealth.usageAccess,
                                    onAction = { PermissionUtils.openUsageAccessSettings(context) }
                                )
                            }
                            item {
                                PermissionPrimeCard(
                                    title = "2. Accessibility Shield",
                                    explanation = "Detects Reels/Shorts/Spotlight, blocked apps, and browser URLs strictly on-device with zero uploads.",
                                    granted = permissionHealth.accessibilityService,
                                    onAction = { PermissionUtils.openAccessibilitySettings(context) }
                                )
                            }
                            item {
                                PermissionPrimeCard(
                                    title = "3. Display Over Other Apps",
                                    explanation = "Shows Mindful Time-Check prompts and Strict Focus locks cleanly above distracting apps.",
                                    granted = permissionHealth.overlayPermission,
                                    onAction = { PermissionUtils.openOverlaySettings(context) }
                                )
                            }
                            item {
                                PermissionPrimeCard(
                                    title = "4. Notifications & Exact Alarms",
                                    explanation = "Rings scheduled study blocks right on time and keeps the Foreground Timer alive.",
                                    granted = permissionHealth.notifications && permissionHealth.exactAlarms,
                                    onAction = {
                                        if (!permissionHealth.notifications && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                            notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                        } else {
                                            PermissionUtils.openExactAlarmSettings(context)
                                        }
                                    }
                                )
                            }
                            item {
                                PermissionPrimeCard(
                                    title = "5. Battery Optimization Exemption",
                                    explanation = "Prevents Android from sleeping your timer or schedule alarms during long study sessions.",
                                    granted = permissionHealth.batteryExempt,
                                    onAction = { PermissionUtils.openBatteryOptimizationSettings(context) }
                                )
                            }
                            item {
                                PermissionPrimeCard(
                                    title = "6. Device Admin (Optional Strict Lock)",
                                    explanation = "Prevents accidental uninstall while Strict Mode is actively running.",
                                    granted = permissionHealth.deviceAdmin,
                                    onAction = {
                                        runCatching { deviceAdminLauncher.launch(PermissionUtils.buildDeviceAdminIntent(context)) }
                                    }
                                )
                            }
                            item {
                                PermissionPrimeCard(
                                    title = "7. Camera (Study Stamps)",
                                    explanation = "Lets you snap a desk photo stamp saved privately inside internal app storage.",
                                    granted = permissionHealth.camera,
                                    onAction = { cameraLauncher.launch(Manifest.permission.CAMERA) }
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            Button(
                onClick = {
                    if (currentStep < 4) {
                        goToStep(currentStep + 1)
                    } else {
                        viewModel.saveOnboardingProfile(nameInput, selectedExam, selectedYear, dailyGoalMinutes, discoverySource)
                        viewModel.finishOnboarding(dailyGoalMinutes)
                        onCompleted()
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("onboarding_next_button")
            ) {
                Text(if (currentStep < 4) "Continue" else "Enter FLYING")
            }
        }
    }
}

@Composable
fun PermissionPrimeCard(
    title: String,
    explanation: String,
    granted: Boolean,
    onAction: () -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, if (granted) SageEmerald.copy(alpha = 0.5f) else ObsidianHairline),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    Surface(
                        color = if (granted) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.primaryContainer,
                        shape = RoundedCornerShape(50)
                    ) {
                        Text(
                            text = if (granted) "Granted" else "Optional / Setup",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (granted) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = explanation,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            OutlinedButton(
                onClick = onAction,
                modifier = Modifier.height(48.dp)
            ) {
                Text(if (granted) "Review" else "Allow")
            }
        }
    }
}
