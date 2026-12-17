package com.example.ui.screens.groups

import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.domain.FirestoreStudyGroup
import com.example.domain.GroupUiState
import com.example.domain.LeaderboardPeriod
import com.example.domain.TimeUtils
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.ObsidianHairline
import com.example.ui.theme.SageEmerald
import com.example.ui.theme.WarmAmber
import com.example.ui.viewmodel.GroupsViewModel
import com.example.ui.viewmodel.RegainViewModel
import com.example.util.GoogleAuthHelper

@Composable
fun GroupsScreen(
    regainViewModel: RegainViewModel,
    groupsViewModel: GroupsViewModel,
    isAuthenticated: Boolean,
    currentUserId: String?
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val userPrefs by regainViewModel.userPrefs.collectAsStateWithLifecycle()
    val activeTimer by regainViewModel.activeTimer.collectAsStateWithLifecycle()
    val sessions by regainViewModel.sessions.collectAsStateWithLifecycle()
    val tags by regainViewModel.tags.collectAsStateWithLifecycle()

    val publicGroupsState by groupsViewModel.publicGroups.collectAsStateWithLifecycle()
    val myGroupsState by groupsViewModel.myGroups.collectAsStateWithLifecycle()
    val selectedGroup by groupsViewModel.selectedGroup.collectAsStateWithLifecycle()
    val roomMembersState by groupsViewModel.activeRoomMembers.collectAsStateWithLifecycle()
    val leaderboardState by groupsViewModel.leaderboard.collectAsStateWithLifecycle()
    val actionMessage by groupsViewModel.actionMessage.collectAsStateWithLifecycle()

    var selectedTab by remember { mutableIntStateOf(0) }
    var leaderboardPeriod by remember { mutableStateOf(LeaderboardPeriod.DAILY) }
    var joinCodeInput by remember { mutableStateOf("") }
    var showCreateGroupDialog by remember { mutableStateOf(false) }
    var authLoading by remember { mutableStateOf(false) }
    var authError by remember { mutableStateOf<String?>(null) }

    val today = TimeUtils.currentEpochDay()
    val dailyMinutes = remember(sessions) {
        sessions.filter { it.epochDay == today }.sumOf { (it.activeDurationMs / 60_000L).toInt() }
    }
    val weeklyMinutes = remember(sessions) {
        sessions.filter { it.epochDay >= today - 6 }.sumOf { (it.activeDurationMs / 60_000L).toInt() }
    }
    val monthlyMinutes = remember(sessions) {
        sessions.filter { it.epochDay >= today - 29 }.sumOf { (it.activeDurationMs / 60_000L).toInt() }
    }
    val activeSubject = tags.firstOrNull { it.id == activeTimer.tagId }?.name ?: "Physics"

    LaunchedEffect(isAuthenticated, selectedGroup?.id, activeTimer.isRunning, dailyMinutes) {
        if (isAuthenticated) {
            groupsViewModel.syncPresenceAndLeaderboard(
                displayName = userPrefs.userName,
                examTag = userPrefs.examName,
                subjectTag = activeSubject,
                isFocusing = activeTimer.isRunning && !activeTimer.isPaused,
                targetMinutes = (activeTimer.targetDurationMs / 60_000L).toInt().coerceAtLeast(25),
                dailyMinutes = dailyMinutes,
                weeklyMinutes = weeklyMinutes,
                monthlyMinutes = monthlyMinutes,
                streakDays = userPrefs.currentStreak
            )
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        TabRow(selectedTabIndex = selectedTab) {
            Tab(selected = selectedTab == 0, onClick = { selectedTab = 0 }, text = { Text("Focus Rooms") })
            Tab(selected = selectedTab == 1, onClick = { selectedTab = 1 }, text = { Text("Leaderboard") })
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item { Spacer(modifier = Modifier.height(6.dp)) }

            // Cloud Auth Banner (Credential Manager Google Sign-In)
            item {
                if (!isAuthenticated) {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text(
                                "Connect Live Firestore Focus Rooms",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                "Previewing simulated offline rooms below. Sign in with Google to create private rooms, join live study halls, and sync rankings.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Button(
                                onClick = {
                                    authLoading = true
                                    authError = null
                                    val cm = CredentialManager.create(context)
                                    GoogleAuthHelper.onGoogleSignInClicked(
                                        context = context,
                                        credentialManager = cm,
                                        onAuthSuccess = { authLoading = false },
                                        onAuthError = { msg ->
                                            authLoading = false
                                            authError = msg
                                        },
                                        scope = scope,
                                        onAuthCancelled = { authLoading = false }
                                    )
                                },
                                enabled = !authLoading,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("groups_google_signin_button")
                            ) {
                                if (authLoading) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(20.dp),
                                        color = MaterialTheme.colorScheme.onPrimary,
                                        strokeWidth = 2.dp
                                    )
                                } else {
                                    Text("Sign in with Google")
                                }
                            }
                            authError?.let { err ->
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(err, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            shape = RoundedCornerShape(50)
                        ) {
                            Text(
                                "Live Cloud Sync Active",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                            )
                        }
                        Row {
                            IconButton(onClick = {
                                groupsViewModel.syncPresenceAndLeaderboard(
                                    displayName = userPrefs.userName,
                                    examTag = userPrefs.examName,
                                    subjectTag = activeSubject,
                                    isFocusing = activeTimer.isRunning && !activeTimer.isPaused,
                                    targetMinutes = 25,
                                    dailyMinutes = dailyMinutes,
                                    weeklyMinutes = weeklyMinutes,
                                    monthlyMinutes = monthlyMinutes,
                                    streakDays = userPrefs.currentStreak
                                )
                            }) {
                                Icon(Icons.Default.Sync, contentDescription = "Sync Live Status")
                            }
                            IconButton(onClick = {
                                val cm = CredentialManager.create(context)
                                GoogleAuthHelper.signOut(cm, scope)
                            }) {
                                Icon(Icons.AutoMirrored.Filled.ExitToApp, contentDescription = "Sign out")
                            }
                        }
                    }
                }
            }

            actionMessage?.let { msg ->
                item {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(msg, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                            TextButton(onClick = { groupsViewModel.clearMessage() }) { Text("OK") }
                        }
                    }
                }
            }

            if (selectedTab == 0) {
                // Join by Code & Create Room
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = joinCodeInput,
                            onValueChange = { joinCodeInput = it.uppercase().take(12) },
                            label = { Text("Enter Room Join Code") },
                            singleLine = true,
                            modifier = Modifier.weight(1f).testTag("join_code_input")
                        )
                        Button(
                            onClick = {
                                if (joinCodeInput.isNotBlank()) {
                                    groupsViewModel.joinByCode(joinCodeInput)
                                    joinCodeInput = ""
                                }
                            },
                            modifier = Modifier.height(52.dp).testTag("join_code_button")
                        ) { Text("Join") }
                    }
                }

                item {
                    OutlinedButton(
                        onClick = { showCreateGroupDialog = true },
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("create_group_button")
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Create Exam or Private Friend Room")
                    }
                }

                // Active Selected Live Focus Room
                selectedGroup?.let { group ->
                    item {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, WarmAmber.copy(alpha = 0.7f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("Live Room: ${group.name}", style = MaterialTheme.typography.titleMedium)
                                        Text(
                                            "${group.examTag} • Code: ${group.joinCode}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = WarmAmber
                                        )
                                    }
                                    Row {
                                        IconButton(onClick = {
                                            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                                type = "text/plain"
                                                putExtra(
                                                    Intent.EXTRA_TEXT,
                                                    "Join my FLYING study room '${group.name}' with code: ${group.joinCode}"
                                                )
                                            }
                                            context.startActivity(Intent.createChooser(shareIntent, "Share Room Code"))
                                        }) {
                                            Icon(Icons.Default.Share, contentDescription = "Share Code")
                                        }
                                        TextButton(onClick = { groupsViewModel.leaveGroup(group) }) {
                                            Text("Leave")
                                        }
                                    }
                                }
                                Spacer(modifier = Modifier.height(10.dp))
                                when (val mState = roomMembersState) {
                                    is GroupUiState.Loading -> CircularProgressIndicator(modifier = Modifier.size(24.dp))
                                    is GroupUiState.Error -> Text(mState.message, color = MaterialTheme.colorScheme.error)
                                    is GroupUiState.Success -> {
                                        if (mState.data.isEmpty()) {
                                            Text(
                                                "No active participants yet—start your focus timer to appear live!",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        } else {
                                            mState.data.forEach { member ->
                                                val elapsedMin = if (member.focusing && member.focusStartedAtMs > 0L) {
                                                    ((System.currentTimeMillis() - member.focusStartedAtMs) / 60_000L).coerceAtLeast(1L)
                                                } else 0L
                                                Row(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .padding(vertical = 6.dp),
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Row(
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                                    ) {
                                                        Box(
                                                            modifier = Modifier
                                                                .size(10.dp)
                                                                .background(
                                                                    if (member.focusing) SageEmerald else MaterialTheme.colorScheme.onSurfaceVariant,
                                                                    CircleShape
                                                                )
                                                        )
                                                        Column {
                                                            Text(member.displayName, style = MaterialTheme.typography.titleSmall)
                                                            Text(
                                                                "${member.subjectTag} • ${member.streakDays}d streak",
                                                                style = MaterialTheme.typography.bodySmall,
                                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                                            )
                                                        }
                                                    }
                                                    Text(
                                                        text = if (member.focusing) "${elapsedMin}m live" else "Resting",
                                                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                                        color = if (member.focusing) SageEmerald else MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // My Joined Groups
                if (myGroupsState is GroupUiState.Success) {
                    val myList = (myGroupsState as GroupUiState.Success<List<FirestoreStudyGroup>>).data
                    if (myList.isNotEmpty()) {
                        item { Text("Your Joined Rooms", style = MaterialTheme.typography.titleSmall) }
                        items(myList, key = { "my_${it.id}" }) { grp ->
                            GroupSummaryCard(
                                group = grp,
                                isMember = true,
                                onOpen = { groupsViewModel.selectGroup(grp) },
                                onJoin = {}
                            )
                        }
                    }
                }

                // Public Exam Groups
                item { Text("Public Exam Study Halls", style = MaterialTheme.typography.titleSmall) }
                when (val state = publicGroupsState) {
                    is GroupUiState.Loading -> item { CircularProgressIndicator() }
                    is GroupUiState.Error -> item {
                        Text(state.message, color = MaterialTheme.colorScheme.error)
                    }
                    is GroupUiState.Success -> {
                        if (state.data.isEmpty()) {
                            item {
                                Text(
                                    "No public exam halls yet. Create the first one above!",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        } else {
                            items(state.data, key = { "pub_${it.id}" }) { grp ->
                                val isMember = currentUserId != null && grp.memberUids.contains(currentUserId)
                                GroupSummaryCard(
                                    group = grp,
                                    isMember = isMember,
                                    onOpen = { groupsViewModel.selectGroup(grp) },
                                    onJoin = { groupsViewModel.joinPublicGroup(grp) }
                                )
                            }
                        }
                    }
                }
            } else {
                // Leaderboard Tab
                item {
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        LeaderboardPeriod.entries.forEachIndexed { idx, period ->
                            SegmentedButton(
                                selected = leaderboardPeriod == period,
                                onClick = { leaderboardPeriod = period },
                                shape = SegmentedButtonDefaults.itemShape(idx, LeaderboardPeriod.entries.size)
                            ) {
                                Text(period.label)
                            }
                        }
                    }
                }

                when (val lbState = leaderboardState) {
                    is GroupUiState.Loading -> item { CircularProgressIndicator() }
                    is GroupUiState.Error -> item {
                        Text(lbState.message, color = MaterialTheme.colorScheme.error)
                    }
                    is GroupUiState.Success -> {
                        val sorted = lbState.data.sortedByDescending {
                            when (leaderboardPeriod) {
                                LeaderboardPeriod.DAILY -> it.dailyMinutes
                                LeaderboardPeriod.WEEKLY -> it.weeklyMinutes
                                LeaderboardPeriod.MONTHLY -> it.monthlyMinutes
                            }
                        }
                        if (sorted.isEmpty()) {
                            item {
                                Text(
                                    "No leaderboard entries yet. Complete a study session and sync!",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        } else {
                            itemsIndexed(sorted, key = { _, e -> e.userId }) { idx, entry ->
                                val isSelf = currentUserId != null && entry.userId == currentUserId
                                val mins = when (leaderboardPeriod) {
                                    LeaderboardPeriod.DAILY -> entry.dailyMinutes.toInt()
                                    LeaderboardPeriod.WEEKLY -> entry.weeklyMinutes.toInt()
                                    LeaderboardPeriod.MONTHLY -> entry.monthlyMinutes.toInt()
                                }
                                Card(
                                    colors = CardDefaults.cardColors(
                                        containerColor = if (isSelf) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface
                                    ),
                                    border = BorderStroke(1.dp, if (isSelf) WarmAmber else ObsidianHairline),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(14.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                                        ) {
                                            Text(
                                                "#${idx + 1}",
                                                style = MaterialTheme.typography.titleMedium,
                                                fontWeight = FontWeight.Bold,
                                                color = if (idx < 3) WarmAmber else MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                            if (idx == 0) {
                                                Icon(Icons.Default.EmojiEvents, contentDescription = "First", tint = WarmAmber)
                                            }
                                            Column {
                                                Text(
                                                    if (isSelf) "${entry.displayName} (You)" else entry.displayName,
                                                    style = MaterialTheme.typography.titleSmall
                                                )
                                                Text(
                                                    "${entry.examTag} • ${entry.streakDays}d streak",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }
                                        Text(
                                            TimeUtils.formatMinutesCompact(mins),
                                            style = MaterialTheme.typography.titleMedium,
                                            color = SageEmerald,
                                            fontWeight = FontWeight.Bold
                                        )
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

    if (showCreateGroupDialog) {
        var groupName by remember { mutableStateOf("${userPrefs.examName} Focus Desk") }
        var examTag by remember { mutableStateOf(userPrefs.examName) }
        var isPrivate by remember { mutableStateOf(false) }

        AlertDialog(
            onDismissRequest = { showCreateGroupDialog = false },
            title = { Text("Create Study Room") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = groupName,
                        onValueChange = { groupName = it.take(60) },
                        label = { Text("Room Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = examTag,
                        onValueChange = { examTag = it.take(30) },
                        label = { Text("Exam / Subject Tag") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Private (Join by code only)")
                        Switch(checked = isPrivate, onCheckedChange = { isPrivate = it })
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    groupsViewModel.createGroup(groupName, examTag, isPrivate)
                    showCreateGroupDialog = false
                }) { Text("Create") }
            },
            dismissButton = {
                TextButton(onClick = { showCreateGroupDialog = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun GroupSummaryCard(
    group: FirestoreStudyGroup,
    isMember: Boolean,
    onOpen: () -> Unit,
    onJoin: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, ObsidianHairline),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onOpen)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.weight(1f)
            ) {
                Icon(Icons.Default.Group, contentDescription = null, tint = WarmAmber)
                Column {
                    Text(group.name, style = MaterialTheme.typography.titleSmall)
                    Text(
                        "${group.examTag} • ${group.memberCount} members • Code ${group.joinCode}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            if (isMember) {
                OutlinedButton(onClick = onOpen, modifier = Modifier.height(48.dp)) {
                    Text("Open Room")
                }
            } else {
                Button(onClick = onJoin, modifier = Modifier.height(48.dp)) {
                    Text("Join")
                }
            }
        }
    }
}
