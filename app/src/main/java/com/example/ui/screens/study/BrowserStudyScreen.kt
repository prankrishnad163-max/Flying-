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
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Refresh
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
import com.example.domain.AdultFilterCatalog
import com.example.domain.ShortFeedRules
import com.example.ui.theme.CoralRose
import com.example.ui.theme.ObsidianHairline
import com.example.ui.theme.SageEmerald
import com.example.ui.viewmodel.RegainViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BrowserStudyScreen(
    viewModel: RegainViewModel,
    onBack: () -> Unit
) {
    val userPrefs by viewModel.userPrefs.collectAsStateWithLifecycle()
    val allowlisted by viewModel.allowlistedDomains.collectAsStateWithLifecycle()
    val blocked by viewModel.blockedDomains.collectAsStateWithLifecycle()

    var selectedTab by remember { mutableIntStateOf(0) }
    var urlInput by remember { mutableStateOf("https://en.wikipedia.org") }
    var domainInput by remember { mutableStateOf("") }
    var labelInput by remember { mutableStateOf("") }
    var blockedBanner by remember { mutableStateOf<String?>(null) }
    var webViewRef by remember { mutableStateOf<WebView?>(null) }

    fun evaluateAndLoad(rawUrl: String) {
        val normalized = if (rawUrl.startsWith("http://") || rawUrl.startsWith("https://")) {
            rawUrl.trim()
        } else {
            "https://${rawUrl.trim()}"
        }
        val host = ShortFeedRules.extractDomain(normalized)
        if (userPrefs.adultFilterEnabled && AdultFilterCatalog.matchesAdultContent(normalized)) {
            blockedBanner = "Blocked by on-device Adult Content Filter ($host)."
            return
        }
        if (blocked.any { ShortFeedRules.isDomainMatched(host, it.domain) }) {
            blockedBanner = "$host is on your Blocked Websites list."
            return
        }
        if (userPrefs.browserStudyModeEnabled) {
            val ok = allowlisted.any { ShortFeedRules.isDomainMatched(host, it.domain) }
            if (!ok) {
                blockedBanner = "Browser Study Mode active: '$host' is not on your Study Allowlist."
                return
            }
        }
        blockedBanner = null
        urlInput = normalized
        webViewRef?.loadUrl(normalized)
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Browser Study Mode") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    Switch(
                        checked = userPrefs.browserStudyModeEnabled,
                        onCheckedChange = { viewModel.setBlockingToggles(browserStudyMode = it) },
                        modifier = Modifier.padding(end = 12.dp).testTag("browser_study_mode_switch")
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
                Tab(selected = selectedTab == 0, onClick = { selectedTab = 0 }, text = { Text("Study Browser") })
                Tab(selected = selectedTab == 1, onClick = { selectedTab = 1 }, text = { Text("Allowlisted Sites") })
            }

            if (selectedTab == 0) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // Quick-launch chips for allowlisted study domains
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        allowlisted.forEach { site ->
                            FilterChip(
                                selected = ShortFeedRules.isDomainMatched(urlInput, site.domain),
                                onClick = { evaluateAndLoad("https://${site.domain}") },
                                label = { Text(site.label) }
                            )
                        }
                    }

                    // Address Bar & Controls
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = { if (webViewRef?.canGoBack() == true) webViewRef?.goBack() }) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Browser Back")
                        }
                        IconButton(onClick = { if (webViewRef?.canGoForward() == true) webViewRef?.goForward() }) {
                            Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = "Browser Forward")
                        }
                        OutlinedTextField(
                            value = urlInput,
                            onValueChange = { urlInput = it },
                            label = { Text("Study URL or domain") },
                            singleLine = true,
                            modifier = Modifier.weight(1f).testTag("study_browser_url_input")
                        )
                        Button(
                            onClick = { evaluateAndLoad(urlInput) },
                            modifier = Modifier.height(52.dp).testTag("study_browser_go_button")
                        ) { Text("Go") }
                        IconButton(onClick = { webViewRef?.reload() }) {
                            Icon(Icons.Default.Refresh, contentDescription = "Reload Page")
                        }
                    }

                    blockedBanner?.let { banner ->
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
                                    text = banner,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                    modifier = Modifier.weight(1f)
                                )
                                TextButton(onClick = { blockedBanner = null }) { Text("OK") }
                            }
                        }
                    }

                    Card(
                        border = BorderStroke(1.dp, ObsidianHairline),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                    ) {
                        StudyWebView(
                            initialUrl = urlInput,
                            allowlistedDomains = allowlisted.map { it.domain },
                            blockedDomains = blocked.map { it.domain },
                            adultFilterEnabled = userPrefs.adultFilterEnabled,
                            studyModeEnabled = userPrefs.browserStudyModeEnabled,
                            onWebViewReady = { webViewRef = it },
                            onUrlChanged = { urlInput = it },
                            onBlocked = { blockedBanner = it }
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
                        Text(
                            text = "When Browser Study Mode is ON, both this study browser and supported mobile browsers (Chrome, Brave, Edge, Firefox) allow only the study domains below during focus sessions.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    item {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, ObsidianHairline)
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(
                                    value = domainInput,
                                    onValueChange = { domainInput = it },
                                    label = { Text("Domain (e.g. arxiv.org)") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth().testTag("allowlist_domain_input")
                                )
                                OutlinedTextField(
                                    value = labelInput,
                                    onValueChange = { labelInput = it },
                                    label = { Text("Label (e.g. arXiv Papers)") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Button(
                                    onClick = {
                                        if (domainInput.isNotBlank()) {
                                            viewModel.addAllowlistedDomain(domainInput, labelInput)
                                            domainInput = ""
                                            labelInput = ""
                                        }
                                    },
                                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("add_allowlist_domain_button")
                                ) {
                                    Icon(Icons.Default.Add, contentDescription = null)
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Add Allowlisted Domain")
                                }
                            }
                        }
                    }

                    items(allowlisted, key = { it.domain }) { site ->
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
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Default.Language, contentDescription = null, tint = SageEmerald)
                                    Column {
                                        Text(site.label, style = MaterialTheme.typography.titleSmall)
                                        Text(site.domain, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                                IconButton(onClick = { viewModel.removeAllowlistedDomain(site.domain) }) {
                                    Icon(Icons.Default.Delete, contentDescription = "Remove ${site.domain}", tint = CoralRose)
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

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun StudyWebView(
    initialUrl: String,
    allowlistedDomains: List<String>,
    blockedDomains: List<String>,
    adultFilterEnabled: Boolean,
    studyModeEnabled: Boolean,
    onWebViewReady: (WebView) -> Unit,
    onUrlChanged: (String) -> Unit,
    onBlocked: (String) -> Unit
) {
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
                webViewClient = object : WebViewClient() {
                    override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
                        val target = request?.url?.toString() ?: return false
                        val host = ShortFeedRules.extractDomain(target)
                        if (adultFilterEnabled && AdultFilterCatalog.matchesAdultContent(target)) {
                            onBlocked("Blocked by on-device Adult Content Filter.")
                            return true
                        }
                        if (blockedDomains.any { ShortFeedRules.isDomainMatched(host, it) }) {
                            onBlocked("$host is on your Blocked Websites list.")
                            return true
                        }
                        if (studyModeEnabled && allowlistedDomains.none { ShortFeedRules.isDomainMatched(host, it) }) {
                            onBlocked("Browser Study Mode: '$host' is outside your allowlist.")
                            return true
                        }
                        onUrlChanged(target)
                        return false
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
