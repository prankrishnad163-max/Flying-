package com.example.ui.screens.blocker

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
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
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.domain.TimeUtils
import com.example.ui.theme.CoralRose
import com.example.ui.theme.ObsidianHairline
import com.example.ui.theme.WarmAmber
import com.example.ui.viewmodel.RegainViewModel
import com.example.util.PermissionUtils
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun BlockerHubScreen(
    viewModel: RegainViewModel,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val userPrefs by viewModel.userPrefs.collectAsStateWithLifecycle()
    val installedApps by viewModel.installedApps.collectAsStateWithLifecycle()
    val blockedDomains by viewModel.blockedDomains.collectAsStateWithLifecycle()
    val permissionHealth by viewModel.permissionHealth.collectAsStateWithLifecycle()

    var selectedTab by remember { mutableIntStateOf(0) }
    var domainInput by remember { mutableStateOf("") }
    var showStrictLockConfirmDays by remember { mutableStateOf<Int?>(null) }

    val today = TimeUtils.currentEpochDay()
    val isAppLimitLocked = userPrefs.strictAppLimitLockEpochDay == today
    val isWebsiteLocked = userPrefs.strictWebsiteLockUntilEpochMs > System.currentTimeMillis()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("App, Feed & Web Blocker") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            if (!permissionHealth.accessibilityService) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Enable Accessibility Shield", style = MaterialTheme.typography.titleSmall)
                            Text(
                                "Required on physical devices for live app blocking, Mindful Pop-Up, Reels/Shorts blocking, and URL inspection.",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                        OutlinedButton(
                            onClick = { PermissionUtils.openAccessibilitySettings(context) },
                            modifier = Modifier.height(48.dp)
                        ) { Text("Setup") }
                    }
                }
            }

            TabRow(selectedTabIndex = selectedTab) {
                Tab(selected = selectedTab == 0, onClick = { selectedTab = 0 }, text = { Text("Apps & Limits") })
                Tab(selected = selectedTab == 1, onClick = { selectedTab = 1 }, text = { Text("Short Feeds") })
                Tab(selected = selectedTab == 2, onClick = { selectedTab = 2 }, text = { Text("Websites") })
            }

            when (selectedTab) {
                0 -> {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        item { Spacer(modifier = Modifier.height(6.dp)) }
                        item {
                            Card(
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                border = BorderStroke(1.dp, ObsidianHairline)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(14.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("Strict Daily Limit Lock", style = MaterialTheme.typography.titleSmall)
                                        Text(
                                            if (isAppLimitLocked) "Locked until midnight — limits cannot be increased."
                                            else "Prevent increasing or disabling daily app limits until midnight.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Button(
                                        onClick = { viewModel.lockDailyLimitsForToday() },
                                        enabled = !isAppLimitLocked,
                                        modifier = Modifier.height(48.dp)
                                    ) {
                                        Text(if (isAppLimitLocked) "Locked" else "Lock Today")
                                    }
                                }
                            }
                        }

                        items(installedApps, key = { it.packageName }) { app ->
                            Card(
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                border = BorderStroke(1.dp, ObsidianHairline)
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
                                                "Used today: ${app.usedTodayMinutes}m • Limit: ${if (app.dailyLimitMinutes == 0) "Off" else "${app.dailyLimitMinutes}m"}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        Switch(
                                            checked = app.isBlockedInFocus,
                                            onCheckedChange = { viewModel.toggleAppFocusBlock(app) }
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(6.dp))
                                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        listOf(0, 10, 15, 20, 30, 60).forEach { limit ->
                                            FilterChip(
                                                selected = app.dailyLimitMinutes == limit,
                                                enabled = !isAppLimitLocked || limit <= app.dailyLimitMinutes,
                                                onClick = { viewModel.setAppDailyLimit(app, limit) },
                                                label = { Text(if (limit == 0) "No Limit" else "${limit}m/d") }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                        item { Spacer(modifier = Modifier.height(16.dp)) }
                    }
                }

                1 -> {
                    // Reels, Shorts & Spotlight toggles
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        item {
                            Text(
                                "All short-video scanning runs strictly on-device. DMs, profiles, search, and comments remain accessible.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        item {
                            ShortFeedToggleCard(
                                title = "Instagram Reels Blocker",
                                subtitle = "Closes Reels viewer while keeping DMs & search open.",
                                checked = userPrefs.blockInstagramReels,
                                onCheckedChange = { viewModel.setBlockingToggles(igReels = it) }
                            )
                        }
                        item {
                            ShortFeedToggleCard(
                                title = "YouTube Shorts Blocker",
                                subtitle = "Blocks Shorts shelf/player while keeping long lectures usable.",
                                checked = userPrefs.blockYoutubeShorts,
                                onCheckedChange = { viewModel.setBlockingToggles(ytShorts = it) }
                            )
                        }
                        item {
                            ShortFeedToggleCard(
                                title = "Snapchat Spotlight Blocker",
                                subtitle = "Blocks Spotlight endless video feed while keeping chats open.",
                                checked = userPrefs.blockSnapchatSpotlight,
                                onCheckedChange = { viewModel.setBlockingToggles(snapSpotlight = it) }
                            )
                        }
                        item {
                            ShortFeedToggleCard(
                                title = "Facebook Reels Blocker",
                                subtitle = "Exits short-form Reels loops automatically.",
                                checked = userPrefs.blockFacebookReels,
                                onCheckedChange = { viewModel.setBlockingToggles(fbReels = it) }
                            )
                        }
                    }
                }

                else -> {
                    // Website Blocker, Adult Filter, and Irreversible Strict Website Lock
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        item { Spacer(modifier = Modifier.height(6.dp)) }

                        item {
                            Card(
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                border = BorderStroke(1.dp, ObsidianHairline)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(14.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("Built-In Adult Content Filter", style = MaterialTheme.typography.titleSmall)
                                        Text(
                                            "Curated local adult-domain and keyword shield.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Switch(
                                        checked = userPrefs.adultFilterEnabled,
                                        enabled = !isWebsiteLocked || !userPrefs.adultFilterEnabled,
                                        onCheckedChange = { viewModel.setBlockingToggles(adultFilter = it) }
                                    )
                                }
                            }
                        }

                        // Irreversible Strict Website Lock
                        item {
                            Card(
                                colors = CardDefaults.cardColors(
                                    containerColor = if (isWebsiteLocked) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.surface
                                ),
                                border = BorderStroke(1.dp, if (isWebsiteLocked) CoralRose else WarmAmber.copy(alpha = 0.5f))
                            ) {
                                Column(modifier = Modifier.padding(16.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Icon(Icons.Default.Lock, contentDescription = null, tint = if (isWebsiteLocked) CoralRose else WarmAmber)
                                        Text("Strict Website Lock (Commit Once)", style = MaterialTheme.typography.titleSmall)
                                    }
                                    Spacer(modifier = Modifier.height(4.dp))
                                    if (isWebsiteLocked) {
                                        val expiryText = Instant.ofEpochMilli(userPrefs.strictWebsiteLockUntilEpochMs)
                                            .atZone(ZoneId.systemDefault())
                                            .format(DateTimeFormatter.ofPattern("dd MMM yyyy, HH:mm"))
                                        Text(
                                            "Irreversible lock active until $expiryText. Domains cannot be removed and Adult Filter cannot be turned off.",
                                            style = MaterialTheme.typography.bodySmall
                                        )
                                    } else {
                                        Text(
                                            "Once committed, blocked domains cannot be deleted or edited until the chosen lock timer expires.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Spacer(modifier = Modifier.height(8.dp))
                                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            listOf(1 to "24 Hours", 7 to "7 Days", 30 to "30 Days", 90 to "90 Days").forEach { (days, label) ->
                                                OutlinedButton(
                                                    onClick = { showStrictLockConfirmDays = days },
                                                    modifier = Modifier.height(48.dp)
                                                ) { Text(label) }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // Add Domain
                        item {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                OutlinedTextField(
                                    value = domainInput,
                                    onValueChange = { domainInput = it },
                                    label = { Text("Block domain (e.g. x.com)") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f).testTag("blocked_domain_input")
                                )
                                Button(
                                    onClick = {
                                        if (domainInput.isNotBlank()) {
                                            viewModel.addBlockedDomain(domainInput)
                                            domainInput = ""
                                        }
                                    },
                                    modifier = Modifier.height(52.dp).testTag("add_blocked_domain_button")
                                ) { Text("Block") }
                            }
                        }

                        items(blockedDomains, key = { it.domain }) { item ->
                            Card(
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                border = BorderStroke(1.dp, ObsidianHairline)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp, vertical = 8.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(item.domain, style = MaterialTheme.typography.bodyLarge)
                                    IconButton(
                                        enabled = !isWebsiteLocked,
                                        onClick = { viewModel.removeBlockedDomain(item.domain) }
                                    ) {
                                        Icon(Icons.Default.Delete, contentDescription = "Remove ${item.domain}")
                                    }
                                }
                            }
                        }
                        item { Spacer(modifier = Modifier.height(16.dp)) }
                    }
                }
            }
        }
    }

    showStrictLockConfirmDays?.let { days ->
        AlertDialog(
            onDismissRequest = { showStrictLockConfirmDays = null },
            title = { Text("Commit $days-Day Website Lock?") },
            text = {
                Text("This is irreversible for $days day(s). You will not be able to delete blocked domains or turn off the Adult Filter until the timer expires.")
            },
            confirmButton = {
                Button(onClick = {
                    viewModel.engageStrictWebsiteLock(days)
                    showStrictLockConfirmDays = null
                }) { Text("Commit Lock") }
            },
            dismissButton = {
                TextButton(onClick = { showStrictLockConfirmDays = null }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun ShortFeedToggleCard(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, ObsidianHairline)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Switch(checked = checked, onCheckedChange = onCheckedChange)
        }
    }
}
