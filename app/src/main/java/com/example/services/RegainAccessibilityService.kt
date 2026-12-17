package com.example.services

import android.accessibilityservice.AccessibilityService
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.view.accessibility.AccessibilityWindowInfo
import androidx.core.app.NotificationCompat
import com.example.MainActivity
import com.example.R
import com.example.data.local.ActiveTimerSnapshot
import com.example.data.local.AppRuleEntity
import com.example.data.local.RegainDatabase
import com.example.data.local.RegainPreferences
import com.example.data.local.UserPrefsState
import com.example.domain.AdultFilterCatalog
import com.example.domain.ShortFeedRules
import com.example.domain.TimeUtils
import com.example.ui.lock.FocusLockActivity
import com.example.ui.lock.MindfulPromptActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

/**
 * Strictly on-device Accessibility Service.
 * Zero screen content, URLs, or UI trees ever leave the device.
 */
class RegainAccessibilityService : AccessibilityService() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private lateinit var prefs: RegainPreferences
    private lateinit var db: RegainDatabase

    @Volatile private var userPrefs = UserPrefsState()
    @Volatile private var activeTimer = ActiveTimerSnapshot()
    @Volatile private var appRulesMap: Map<String, AppRuleEntity> = emptyMap()
    @Volatile private var blockedDomains: Set<String> = emptySet()
    @Volatile private var allowlistedDomains: Set<String> = emptySet()
    @Volatile private var lastBackActionMs = 0L
    @Volatile private var lastRedirectMs = 0L
    @Volatile private var lastPromptedPkg = ""
    @Volatile private var lastPromptedMs = 0L

    override fun onCreate() {
        super.onCreate()
        prefs = RegainPreferences(this)
        db = RegainDatabase.getInstance(this)

        serviceScope.launch { prefs.userPrefsFlow.collectLatest { userPrefs = it } }
        serviceScope.launch { prefs.activeTimerFlow.collectLatest { activeTimer = it } }
        serviceScope.launch {
            db.appRuleDao().observeAll().collectLatest { list ->
                appRulesMap = list.associateBy { it.packageName }
            }
        }
        serviceScope.launch {
            db.blockedDomainDao().observeAll().collectLatest { list ->
                blockedDomains = list.map { it.domain }.toSet()
            }
        }
        serviceScope.launch {
            db.allowlistedDomainDao().observeAll().collectLatest { list ->
                allowlistedDomains = list.map { it.domain }.toSet()
            }
        }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        val ev = event ?: return
        val pkg = ev.packageName?.toString()?.takeIf { it.isNotBlank() } ?: return

        // Never block ourselves or essential phone/emergency/system UI
        if (pkg == packageName || pkg in ShortFeedRules.emergencyAndSystemAllowlist) {
            return
        }

        val now = System.currentTimeMillis()
        val isFocusing = activeTimer.isRunning && !activeTimer.isPaused
        val isStrictActive = isFocusing && activeTimer.isStrict

        // 1. Hide Home Screen during Strict Focus
        if (isStrictActive && activeTimer.hideHomeScreen && pkg in ShortFeedRules.launcherPackages) {
            redirectToFocusLock(now)
            return
        }

        // 2. Anti-Bypass: Split-Screen & Floating / Secondary Window detection
        if (isFocusing && (activeTimer.blockProtection || isStrictActive)) {
            if (detectRestrictedSecondaryWindows()) {
                performBackDebounced(now, "Split-screen & floating windows blocked during Focus.")
                return
            }
        }

        // 3. App Blocker & Exceeded Daily Limit Check
        val rule = appRulesMap[pkg]
        if (rule != null) {
            val today = TimeUtils.currentEpochDay()
            val usedTodayMin = if (rule.lastResetEpochDay == today) (rule.usedTodayMillis / 60_000L).toInt() else 0
            val limitExceeded = rule.dailyLimitMinutes > 0 && usedTodayMin >= rule.dailyLimitMinutes
            val strictLimitLocked = userPrefs.strictAppLimitLockEpochDay == today || isStrictActive

            // Exceeded-Limit Loophole Fix: when Strict Mode / strict limit is active and limit exceeded,
            // keep app blocked continuously both during and outside focus transitions.
            if (limitExceeded && strictLimitLocked) {
                if (now - lastRedirectMs > 1200L) {
                    lastRedirectMs = now
                    performGlobalAction(GLOBAL_ACTION_HOME)
                    launchMindfulPrompt(pkg, rule.appName, limitExceeded = true)
                }
                return
            }

            if (isFocusing && rule.isBlockedInFocus) {
                if (isStrictActive && activeTimer.hideHomeScreen) {
                    redirectToFocusLock(now)
                } else if (now - lastRedirectMs > 1200L) {
                    lastRedirectMs = now
                    performGlobalAction(GLOBAL_ACTION_HOME)
                    showLocalReminderBanner("${rule.appName} is blocked while your focus timer is running.")
                }
                return
            }

            // Outside focus: Mindful Time-Check Pop-Up for limited apps
            if (!isFocusing && rule.dailyLimitMinutes > 0 && rule.tempUnlockUntilEpochMs < now) {
                if (pkg != lastPromptedPkg || now - lastPromptedMs > 4000L) {
                    lastPromptedPkg = pkg
                    lastPromptedMs = now
                    launchMindfulPrompt(pkg, rule.appName, limitExceeded = limitExceeded)
                }
                return
            }
        }

        // 4. Outside-App YouTube Study Mode feed suppression during active focus
        if (isFocusing && userPrefs.youtubeStudyModeEnabled && pkg in ShortFeedRules.youtubeShortsRule.packageNames) {
            performBackDebounced(now, "Use FLYING's YouTube Study Mode browser during focus sessions.")
            return
        }

        // 5. Reels, Shorts & Spotlight Blocker (keeps DMs, profiles, search, comments usable)
        val root = rootInActiveWindow ?: return
        checkShortFormFeeds(pkg, root, now)

        // 6. Browser URL Inspection for Website Blocker, Adult Filter & Browser Study Mode
        if (pkg in ShortFeedRules.browserUrlBarIds.keys) {
            inspectBrowserUrlBar(pkg, root, isFocusing, now)
        }
    }

    private fun detectRestrictedSecondaryWindows(): Boolean {
        val windowList = windows ?: return false
        var activeAppWindows = 0
        for (win in windowList) {
            if (win.type == AccessibilityWindowInfo.TYPE_APPLICATION) {
                activeAppWindows++
                val rootPkg = win.root?.packageName?.toString()
                if (rootPkg != null && rootPkg != packageName) {
                    val rule = appRulesMap[rootPkg]
                    if (rule?.isBlockedInFocus == true) {
                        return true
                    }
                }
            }
        }
        return activeAppWindows > 1
    }

    private fun checkShortFormFeeds(pkg: String, root: AccessibilityNodeInfo, now: Long) {
        val activeRules = buildList {
            if (userPrefs.blockInstagramReels) add(ShortFeedRules.instagramRule)
            if (userPrefs.blockYoutubeShorts) add(ShortFeedRules.youtubeShortsRule)
            if (userPrefs.blockSnapchatSpotlight) add(ShortFeedRules.snapchatSpotlightRule)
            if (userPrefs.blockFacebookReels) add(ShortFeedRules.facebookReelsRule)
        }

        for (rule in activeRules) {
            if (pkg !in rule.packageNames) continue
            if (matchesShortFeedNode(root, rule, depth = 0)) {
                performBackDebounced(now, rule.bannerMessage)
                return
            }
        }
    }

    private fun matchesShortFeedNode(
        node: AccessibilityNodeInfo?,
        rule: ShortFeedRules.PlatformRule,
        depth: Int
    ): Boolean {
        if (node == null || depth > 14) return false
        val viewId = node.viewIdResourceName?.lowercase().orEmpty()
        if (viewId.isNotEmpty() && rule.viewIdSubstrings.any { viewId.contains(it) }) {
            return true
        }
        val desc = node.contentDescription?.toString()?.lowercase().orEmpty()
        if (desc.isNotEmpty() && rule.contentDescKeywords.any { desc.contains(it) }) {
            return true
        }
        for (i in 0 until node.childCount) {
            if (matchesShortFeedNode(node.getChild(i), rule, depth + 1)) return true
        }
        return false
    }

    private fun inspectBrowserUrlBar(
        pkg: String,
        root: AccessibilityNodeInfo,
        isFocusing: Boolean,
        now: Long
    ) {
        val urlBarIds = ShortFeedRules.browserUrlBarIds[pkg] ?: return
        var extractedUrl: String? = null
        for (id in urlBarIds) {
            val nodes = root.findAccessibilityNodeInfosByViewId(id)
            val txt = nodes?.firstOrNull()?.text?.toString()
            if (!txt.isNullOrBlank()) {
                extractedUrl = txt
                break
            }
        }
        val url = extractedUrl ?: return
        val host = ShortFeedRules.extractDomain(url)
        if (host.isBlank() || !host.contains(".")) return

        if (userPrefs.adultFilterEnabled && AdultFilterCatalog.matchesAdultContent(url)) {
            performBackDebounced(now, "Adult content blocked on-device by FLYING.")
            return
        }

        if (blockedDomains.any { ShortFeedRules.isDomainMatched(host, it) }) {
            performBackDebounced(now, "$host is on your blocked websites list.")
            return
        }

        if (isFocusing && userPrefs.browserStudyModeEnabled) {
            val allowed = allowlistedDomains.any { ShortFeedRules.isDomainMatched(host, it) }
            if (!allowed) {
                performBackDebounced(now, "Browser Study Mode: only study allowlisted sites are open.")
            }
        }
    }

    private fun performBackDebounced(now: Long, bannerMessage: String) {
        if (now - lastBackActionMs < 1300L) return
        lastBackActionMs = now
        performGlobalAction(GLOBAL_ACTION_BACK)
        showLocalReminderBanner(bannerMessage)
    }

    private fun redirectToFocusLock(now: Long) {
        if (now - lastRedirectMs < 1200L) return
        lastRedirectMs = now
        startActivity(
            Intent(this, FocusLockActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
        )
    }

    private fun launchMindfulPrompt(pkg: String, appName: String, limitExceeded: Boolean) {
        startActivity(
            Intent(this, MindfulPromptActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra(MindfulPromptActivity.EXTRA_PACKAGE_NAME, pkg)
                putExtra(MindfulPromptActivity.EXTRA_APP_NAME, appName)
                putExtra(MindfulPromptActivity.EXTRA_LIMIT_EXCEEDED, limitExceeded)
            }
        )
    }

    private fun showLocalReminderBanner(message: String) {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            nm.createNotificationChannel(
                NotificationChannel(
                    CHANNEL_BLOCKER,
                    "FLYING Blocker Reminders",
                    NotificationManager.IMPORTANCE_HIGH
                )
            )
        }
        val notif = NotificationCompat.Builder(this, CHANNEL_BLOCKER)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("Distraction Blocked")
            .setContentText(message)
            .setAutoCancel(true)
            .setTimeoutAfter(4000L)
            .build()
        nm.notify(2002, notif)
    }

    override fun onInterrupt() {
        // No-op
    }

    override fun onDestroy() {
        serviceScope.cancel()
        super.onDestroy()
    }

    companion object {
        private const val CHANNEL_BLOCKER = "regain_blocker_banner"
    }
}
