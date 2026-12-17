package com.example.ui.screens.study

import android.annotation.SuppressLint
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.local.StudyChannelEntity
import com.example.ui.theme.CoralRose
import com.example.ui.theme.ObsidianHairline
import com.example.ui.theme.SageEmerald
import com.example.ui.theme.WarmAmber
import com.example.ui.viewmodel.RegainViewModel
import java.net.URLEncoder

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun YouTubeStudyScreen(
    viewModel: RegainViewModel,
    onBack: () -> Unit
) {
    val userPrefs by viewModel.userPrefs.collectAsStateWithLifecycle()
    val channels by viewModel.studyChannels.collectAsStateWithLifecycle()

    var selectedTab by remember { mutableIntStateOf(0) }
    var searchQuery by remember { mutableStateOf("") }
    var selectedChannelId by remember(channels) { mutableStateOf(channels.firstOrNull()?.id) }
    var blockedReason by remember { mutableStateOf<String?>(null) }
    var showAddChannelDialog by remember { mutableStateOf(false) }

    val activeChannel = channels.firstOrNull { it.id == selectedChannelId } ?: channels.firstOrNull()
    val initialUrl = remember(activeChannel) {
        if (activeChannel != null) buildChannelUrl(activeChannel)
        else "https://m.youtube.com/results?search_query=physics+lecture"
    }
    var currentUrl by remember(initialUrl) { mutableStateOf(initialUrl) }
    var webViewRef by remember { mutableStateOf<WebView?>(null) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("YouTube Study Mode") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    Switch(
                        checked = userPrefs.youtubeStudyModeEnabled,
                        onCheckedChange = { viewModel.setBlockingToggles(youtubeStudyMode = it) },
                        modifier = Modifier.padding(end = 12.dp).testTag("youtube_study_mode_switch")
                    )
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            TabRow(selectedTabIndex = selectedTab) {
                Tab(selected = selectedTab == 0, onClick = { selectedTab = 0 }, text = { Text("Study Player") })
                Tab(selected = selectedTab == 1, onClick = { selectedTab = 1 }, text = { Text("Allowlisted Channels") })
            }

            if (selectedTab == 0) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // Allowlisted channel chips
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        channels.forEach { ch ->
                            FilterChip(
                                selected = activeChannel?.id == ch.id,
                                onClick = {
                                    selectedChannelId = ch.id
                                    blockedReason = null
                                    val url = buildChannelUrl(ch)
                                    currentUrl = url
                                    webViewRef?.loadUrl(url)
                                },
                                label = { Text(ch.name) }
                            )
                        }
                    }

                    // Collaborative Video & Lecture Search Bar
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            label = { Text("Search lectures or co-published videos") },
                            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                            singleLine = true,
                            modifier = Modifier.weight(1f).testTag("yt_study_search_input")
                        )
                        Button(
                            onClick = {
                                val raw = searchQuery.trim()
                                if (raw.isNotEmpty()) {
                                    blockedReason = null
                                    val scoped = if (activeChannel != null && !raw.contains(activeChannel.name, ignoreCase = true)) {
                                        "$raw ${activeChannel.name}"
                                    } else {
                                        raw
                                    }
                                    val encoded = URLEncoder.encode(scoped, "UTF-8")
                                    val url = "https://m.youtube.com/results?search_query=$encoded"
                                    currentUrl = url
                                    webViewRef?.loadUrl(url)
                                }
                            },
                            modifier = Modifier.height(52.dp).testTag("yt_study_search_button")
                        ) {
                            Text("Search")
                        }
                        IconButton(onClick = { webViewRef?.reload() }) {
                            Icon(Icons.Default.Refresh, contentDescription = "Reload Player")
                        }
                    }

                    blockedReason?.let { reason ->
                        Surface(
                            color = MaterialTheme.colorScheme.errorContainer,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = reason,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                    modifier = Modifier.weight(1f)
                                )
                                TextButton(onClick = { blockedReason = null }) { Text("OK") }
                            }
                        }
                    }

                    // Distraction-Free In-App YouTube WebView
                    Card(
                        border = BorderStroke(1.dp, ObsidianHairline),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                    ) {
                        StudyYouTubeWebView(
                            initialUrl = currentUrl,
                            allowlistedChannels = channels,
                            studyModeEnabled = userPrefs.youtubeStudyModeEnabled,
                            onWebViewReady = { webViewRef = it },
                            onBlocked = { blockedReason = it }
                        )
                    }
                }
            } else {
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
                            Column(modifier = Modifier.padding(14.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Icon(Icons.Default.Shield, contentDescription = null, tint = SageEmerald)
                                    Text("Distraction-Free Rules & Co-Published Videos", style = MaterialTheme.typography.titleSmall)
                                }
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    "Shorts shelves, home feed recommendations, comments, and autoplay next are hidden inside the player. Co-published collaborative videos are permitted whenever at least one creator matches your allowlist.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(modifier = Modifier.height(10.dp))
                                Button(
                                    onClick = { showAddChannelDialog = true },
                                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("add_study_channel_button")
                                ) {
                                    Icon(Icons.Default.Add, contentDescription = null)
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Add Allowlisted Channel")
                                }
                            }
                        }
                    }

                    items(channels, key = { it.id }) { ch ->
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
                                    Text(ch.name, style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        "${ch.handle} • ${ch.categoryTag}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = WarmAmber
                                    )
                                }
                                Row {
                                    TextButton(onClick = {
                                        selectedChannelId = ch.id
                                        currentUrl = buildChannelUrl(ch)
                                        selectedTab = 0
                                    }) { Text("Open") }
                                    IconButton(onClick = { viewModel.deleteStudyChannel(ch.id) }) {
                                        Icon(Icons.Default.Delete, contentDescription = "Delete ${ch.name}", tint = CoralRose)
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

    if (showAddChannelDialog) {
        var name by remember { mutableStateOf("") }
        var handle by remember { mutableStateOf("@") }
        var channelId by remember { mutableStateOf("") }
        var categoryTag by remember { mutableStateOf("Physics") }

        AlertDialog(
            onDismissRequest = { showAddChannelDialog = false },
            title = { Text("Allowlist YouTube Channel") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text("Channel Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = handle,
                        onValueChange = { handle = it },
                        label = { Text("Handle (e.g. @khanacademy)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = channelId,
                        onValueChange = { channelId = it },
                        label = { Text("Channel ID (optional UC...)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = categoryTag,
                        onValueChange = { categoryTag = it },
                        label = { Text("Subject Tag") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    if (name.isNotBlank()) {
                        val cleanHandle = handle.trim().let { if (it.startsWith("@") || it.isBlank()) it else "@$it" }
                        viewModel.saveStudyChannel(
                            StudyChannelEntity(
                                name = name.trim(),
                                handle = cleanHandle,
                                channelId = channelId.trim(),
                                categoryTag = categoryTag.ifBlank { "Study" }
                            )
                        )
                        showAddChannelDialog = false
                    }
                }) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { showAddChannelDialog = false }) { Text("Cancel") }
            }
        )
    }
}

private fun buildChannelUrl(channel: StudyChannelEntity): String {
    return when {
        channel.handle.isNotBlank() -> "https://m.youtube.com/${channel.handle.trim()}/videos"
        channel.channelId.isNotBlank() -> "https://m.youtube.com/channel/${channel.channelId.trim()}/videos"
        else -> "https://m.youtube.com/results?search_query=${URLEncoder.encode(channel.name, "UTF-8")}"
    }
}

internal fun isYouTubeStudyUrlAllowed(
    url: String,
    allowlistedChannels: List<StudyChannelEntity>,
    studyModeEnabled: Boolean
): Boolean {
    val lower = url.lowercase()
    if (!lower.contains("youtube.com") && !lower.contains("youtu.be") && !lower.contains("googlevideo.com")) {
        return false
    }
    if (lower.contains("/shorts/") || lower.endsWith("/shorts")) {
        return false
    }
    if (!studyModeEnabled) return true

    if (lower.contains("/watch") || lower.contains("youtu.be/") || lower.contains("/results?search_query=")) {
        return true
    }
    if (lower.contains("/feed/trending") || lower.contains("/feed/explore") || lower == "https://m.youtube.com/" || lower == "https://www.youtube.com/") {
        return false
    }
    return allowlistedChannels.any { ch ->
        (ch.handle.isNotBlank() && lower.contains(ch.handle.lowercase())) ||
            (ch.channelId.isNotBlank() && lower.contains(ch.channelId.lowercase()))
    }
}

/**
 * Evaluates whether a single creator or co-published collaborative video title/channel attribution
 * matches at least one channel in Krishna's study allowlist.
 */
internal fun matchesCollaborativeAllowlist(
    creators: List<String>,
    allowlistedChannels: List<StudyChannelEntity>
): Boolean {
    return creators.any { creator ->
        allowlistedChannels.any { ch ->
            creator.equals(ch.name, ignoreCase = true) ||
                (ch.handle.isNotBlank() && creator.equals(ch.handle, ignoreCase = true)) ||
                (ch.channelId.isNotBlank() && creator.equals(ch.channelId, ignoreCase = true))
        }
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun StudyYouTubeWebView(
    initialUrl: String,
    allowlistedChannels: List<StudyChannelEntity>,
    studyModeEnabled: Boolean,
    onWebViewReady: (WebView) -> Unit,
    onBlocked: (String) -> Unit
) {
    val stripFeedJs = """
        (function() {
            var styleId = 'regain-yt-study-style';
            if (!document.getElementById(styleId)) {
                var style = document.createElement('style');
                style.id = styleId;
                style.innerHTML = '#shorts-container, ytm-reel-shelf-renderer, ytd-reel-shelf-renderer, ytm-comments-entry-point-header-renderer, #comments, ytm-item-section-renderer[section-identifier="related-items"], ytm-pivot-bar-item-renderer:nth-child(2) { display: none !important; }';
                document.head.appendChild(style);
            }
            var toggles = document.querySelectorAll('.ytp-autonext-toggle-button[aria-checked="true"]');
            toggles.forEach(function(el) { el.click(); });
        })();
    """.trimIndent()

    val localWebView = remember { mutableStateOf<WebView?>(null) }
    DisposableEffect(Unit) {
        onDispose {
            localWebView.value?.stopLoading()
            localWebView.value?.destroy()
            localWebView.value = null
        }
    }

    AndroidView(
        factory = { ctx ->
            WebView(ctx).apply {
                settings.javaScriptEnabled = true
                settings.domStorageEnabled = true
                settings.mediaPlaybackRequiresUserGesture = false
                webViewClient = object : WebViewClient() {
                    override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
                        val url = request?.url?.toString() ?: return false
                        if (!isYouTubeStudyUrlAllowed(url, allowlistedChannels, studyModeEnabled)) {
                            onBlocked("Blocked distraction path in YouTube Study Mode: Shorts & home feeds stay hidden.")
                            return true
                        }
                        return false
                    }

                    override fun onPageFinished(view: WebView?, url: String?) {
                        super.onPageFinished(view, url)
                        view?.evaluateJavascript(stripFeedJs, null)
                    }
                }
                loadUrl(initialUrl)
                localWebView.value = this
                onWebViewReady(this)
            }
        },
        modifier = Modifier.fillMaxSize()
    )
}
