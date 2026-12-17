package com.example

import android.app.Application
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.data.repository.FirestoreFocusGroupRepository
import com.example.data.repository.LocalPreviewFocusGroupRepository
import com.example.domain.TimerMode
import com.example.ui.screens.blocker.BlockerHubScreen
import com.example.ui.screens.groups.GroupsScreen
import com.example.ui.screens.home.HomeScreen
import com.example.ui.screens.onboarding.OnboardingScreen
import com.example.ui.screens.schedule.ScheduleScreen
import com.example.ui.screens.settings.SettingsScreen
import com.example.ui.screens.stats.StatsScreen
import com.example.ui.screens.study.BrowserStudyScreen
import com.example.ui.screens.study.YouTubeStudyScreen
import com.example.ui.screens.timer.TimerScreen
import com.example.ui.theme.ObsidianHairline
import com.example.ui.theme.RegainKrishnaTheme
import com.example.ui.theme.WarmAmber
import com.example.ui.viewmodel.GroupsViewModel
import com.example.ui.viewmodel.RegainViewModel
import com.example.util.authStateFlow
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.flow.flowOf

private object RegainRoutes {
    const val HOME = "home"
    const val TIMER = "timer"
    const val SCHEDULE = "schedule"
    const val STATS = "stats"
    const val STATS_USAGE = "stats_usage"
    const val GROUPS = "groups"
    const val BLOCKER_HUB = "blocker_hub"
    const val YOUTUBE_STUDY = "youtube_study"
    const val BROWSER_STUDY = "browser_study"
    const val SETTINGS = "settings"
}

private data class BottomNavTab(
    val route: String,
    val label: String,
    val icon: ImageVector,
    val testTag: String
)

class MainActivity : ComponentActivity() {
    private var pendingDeepLinkRoute by mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        pendingDeepLinkRoute = intent?.getStringExtra("route")

        setContent {
            val viewModel: RegainViewModel = viewModel()
            val loadedPrefs by viewModel.userPrefsLoaded.collectAsStateWithLifecycle()
            val effectivePrefs = loadedPrefs ?: com.example.data.local.UserPrefsState()

            RegainKrishnaTheme(
                darkTheme = true,
                dynamicColor = effectivePrefs.useDynamicColor
            ) {
                when {
                    loadedPrefs == null -> {
                        Surface(
                            modifier = Modifier.fillMaxSize(),
                            color = MaterialTheme.colorScheme.background
                        ) {
                            Box(modifier = Modifier.fillMaxSize())
                        }
                    }
                    !effectivePrefs.onboardingCompleted -> {
                        OnboardingScreen(
                            viewModel = viewModel,
                            onCompleted = { /* StateFlow switches automatically */ }
                        )
                    }
                    else -> {
                        RegainMainShell(
                            viewModel = viewModel,
                            deepLinkRoute = pendingDeepLinkRoute,
                            onDeepLinkConsumed = { pendingDeepLinkRoute = null }
                        )
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        pendingDeepLinkRoute = intent.getStringExtra("route")
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun RegainMainShell(
    viewModel: RegainViewModel,
    deepLinkRoute: String?,
    onDeepLinkConsumed: () -> Unit
) {
    val context = LocalContext.current
    val app = context.applicationContext as Application
    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }

    val userPrefs by viewModel.userPrefs.collectAsStateWithLifecycle()
    val activeTimer by viewModel.activeTimer.collectAsStateWithLifecycle()
    val statusBanner by viewModel.statusBanner.collectAsStateWithLifecycle()
    val authFlow = remember {
        runCatching { Firebase.auth.authStateFlow() }.getOrElse { flowOf(null) }
    }
    val initialUser = remember {
        runCatching { Firebase.auth.currentUser }.getOrNull()
    }
    val currentUser by authFlow.collectAsStateWithLifecycle(initialValue = initialUser)

    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route ?: RegainRoutes.HOME

    val topLevelTabs = remember {
        listOf(
            BottomNavTab(RegainRoutes.HOME, "Home", Icons.Default.Home, "nav_home"),
            BottomNavTab(RegainRoutes.TIMER, "Timer", Icons.Default.Timer, "nav_timer"),
            BottomNavTab(RegainRoutes.SCHEDULE, "Schedule", Icons.Default.CalendarMonth, "nav_schedule"),
            BottomNavTab(RegainRoutes.STATS, "Stats", Icons.Default.BarChart, "nav_stats"),
            BottomNavTab(RegainRoutes.GROUPS, "Groups", Icons.Default.Group, "nav_groups")
        )
    }

    val showChromeBars = currentRoute in setOf(
        RegainRoutes.HOME,
        RegainRoutes.TIMER,
        RegainRoutes.SCHEDULE,
        RegainRoutes.STATS,
        RegainRoutes.STATS_USAGE,
        RegainRoutes.GROUPS
    )

    LaunchedEffect(statusBanner) {
        val msg = statusBanner
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearStatusBanner()
        }
    }

    LaunchedEffect(deepLinkRoute) {
        val route = deepLinkRoute ?: return@LaunchedEffect
        when (route) {
            "timer_quick_start" -> {
                if (!activeTimer.isRunning) {
                    viewModel.startFocusSession(
                        mode = TimerMode.COUNTDOWN,
                        durationMinutes = 25,
                        tagId = activeTimer.tagId,
                        isStrict = false,
                        hideHomeScreen = false,
                        blockProtection = false,
                        playMusic = false
                    )
                }
                navController.navigate(RegainRoutes.TIMER) { launchSingleTop = true }
            }
            "timer" -> navController.navigate(RegainRoutes.TIMER) { launchSingleTop = true }
            "stats" -> navController.navigate(RegainRoutes.STATS) { launchSingleTop = true }
            "schedule" -> navController.navigate(RegainRoutes.SCHEDULE) { launchSingleTop = true }
            "groups" -> navController.navigate(RegainRoutes.GROUPS) { launchSingleTop = true }
        }
        onDeepLinkConsumed()
    }

    fun navigateTopTab(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        contentWindowInsets = WindowInsets.navigationBars,
        topBar = {
            if (showChromeBars) {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background
                    ),
                    title = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = Color.White,
                                border = BorderStroke(1.dp, ObsidianHairline),
                                modifier = Modifier
                                    .size(34.dp)
                                    .testTag("top_bar_flying_logo")
                            ) {
                                Image(
                                    painter = painterResource(id = R.drawable.flying_logo),
                                    contentDescription = "FLYING logo",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(3.dp)
                                )
                            }
                            Text(
                                text = "FLYING",
                                style = MaterialTheme.typography.titleLarge
                            )
                        }
                    },
                    actions = {
                        // Subtle Mascot Streak & Focus Coins Pill
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            shape = RoundedCornerShape(50),
                            modifier = Modifier.padding(end = 4.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    Icons.Default.LocalFireDepartment,
                                    contentDescription = "Streak",
                                    tint = WarmAmber,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = if (userPrefs.focusCoinsEnabled) {
                                        "${userPrefs.currentStreak}d • ${userPrefs.focusCoins}c"
                                    } else {
                                        "${userPrefs.currentStreak}d"
                                    },
                                    style = MaterialTheme.typography.labelMedium
                                )
                            }
                        }
                        IconButton(
                            onClick = { navController.navigate(RegainRoutes.SETTINGS) },
                            modifier = Modifier.testTag("top_settings_button")
                        ) {
                            Icon(Icons.Default.Settings, contentDescription = "Settings")
                        }
                    }
                )
            }
        },
        bottomBar = {
            if (showChromeBars) {
                NavigationBar(
                    containerColor = MaterialTheme.colorScheme.surface
                ) {
                    topLevelTabs.forEach { tab ->
                        val selected = currentRoute == tab.route ||
                            (tab.route == RegainRoutes.STATS && currentRoute == RegainRoutes.STATS_USAGE)
                        NavigationBarItem(
                            selected = selected,
                            onClick = { navigateTopTab(tab.route) },
                            icon = { Icon(tab.icon, contentDescription = tab.label) },
                            label = { Text(tab.label, maxLines = 1) },
                            modifier = Modifier.testTag(tab.testTag)
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = RegainRoutes.HOME,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            composable(RegainRoutes.HOME) {
                HomeScreen(
                    viewModel = viewModel,
                    onNavigateToTimer = { navigateTopTab(RegainRoutes.TIMER) },
                    onNavigateToSchedule = { navigateTopTab(RegainRoutes.SCHEDULE) },
                    onNavigateToStatsUsage = { navController.navigate(RegainRoutes.STATS_USAGE) },
                    onOpenBlockerHub = { navController.navigate(RegainRoutes.BLOCKER_HUB) },
                    onOpenYoutubeStudy = { navController.navigate(RegainRoutes.YOUTUBE_STUDY) },
                    onOpenBrowserStudy = { navController.navigate(RegainRoutes.BROWSER_STUDY) }
                )
            }

            composable(RegainRoutes.TIMER) {
                TimerScreen(
                    viewModel = viewModel,
                    onShortSessionDiscardedToHome = { navigateTopTab(RegainRoutes.HOME) }
                )
            }

            composable(RegainRoutes.SCHEDULE) {
                ScheduleScreen(viewModel = viewModel)
            }

            composable(RegainRoutes.STATS) {
                StatsScreen(viewModel = viewModel, initialSubTab = 0)
            }

            composable(RegainRoutes.STATS_USAGE) {
                StatsScreen(viewModel = viewModel, initialSubTab = 1)
            }

            composable(RegainRoutes.GROUPS) {
                val uid = currentUser?.uid
                key(uid ?: "preview") {
                    val groupsVm: GroupsViewModel = viewModel(
                        key = uid ?: "preview",
                        factory = viewModelFactory {
                            initializer {
                                if (uid != null) {
                                    val fs = FirebaseFirestore.getInstance(app.getString(R.string.firestore_database_id))
                                    GroupsViewModel(
                                        repository = FirestoreFocusGroupRepository(fs),
                                        currentUserId = uid,
                                        isPreviewMode = false
                                    )
                                } else {
                                    GroupsViewModel(
                                        repository = LocalPreviewFocusGroupRepository(),
                                        currentUserId = null,
                                        isPreviewMode = true
                                    )
                                }
                            }
                        }
                    )
                    GroupsScreen(
                        regainViewModel = viewModel,
                        groupsViewModel = groupsVm,
                        isAuthenticated = uid != null,
                        currentUserId = uid
                    )
                }
            }

            composable(RegainRoutes.BLOCKER_HUB) {
                BlockerHubScreen(
                    viewModel = viewModel,
                    onBack = { navController.popBackStack() }
                )
            }

            composable(RegainRoutes.YOUTUBE_STUDY) {
                YouTubeStudyScreen(
                    viewModel = viewModel,
                    onBack = { navController.popBackStack() }
                )
            }

            composable(RegainRoutes.BROWSER_STUDY) {
                BrowserStudyScreen(
                    viewModel = viewModel,
                    onBack = { navController.popBackStack() }
                )
            }

            composable(RegainRoutes.SETTINGS) {
                SettingsScreen(
                    viewModel = viewModel,
                    onBack = { navController.popBackStack() },
                    onOpenBlockerHub = { navController.navigate(RegainRoutes.BLOCKER_HUB) },
                    onOpenYoutubeStudy = { navController.navigate(RegainRoutes.YOUTUBE_STUDY) },
                    onOpenBrowserStudy = { navController.navigate(RegainRoutes.BROWSER_STUDY) }
                )
            }
        }
    }
}
