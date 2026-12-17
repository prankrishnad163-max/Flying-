package com.example.domain

/**
 * Centralized Accessibility node & package rules for short-video feed detection,
 * major mobile browser URL-bar inspection, and essential system-package exclusions.
 * Keeping patterns in one config object makes it simple to update if social apps
 * rename view IDs in future releases.
 */
object ShortFeedRules {

    enum class ShortFeedPlatform {
        INSTAGRAM_REELS,
        YOUTUBE_SHORTS,
        SNAPCHAT_SPOTLIGHT,
        FACEBOOK_REELS
    }

    data class PlatformRule(
        val platform: ShortFeedPlatform,
        val packageNames: Set<String>,
        val viewIdSubstrings: Set<String>,
        val contentDescKeywords: Set<String>,
        val bannerMessage: String
    )

    val emergencyAndSystemAllowlist: Set<String> = setOf(
        "com.android.dialer",
        "com.google.android.dialer",
        "com.samsung.android.dialer",
        "com.android.phone",
        "com.android.emergency",
        "com.android.systemui",
        "com.android.settings",
        "com.google.android.packageinstaller",
        "com.android.permissioncontroller"
    )

    val launcherPackages: Set<String> = setOf(
        "com.google.android.apps.nexuslauncher",
        "com.android.launcher",
        "com.android.launcher3",
        "com.sec.android.app.launcher",
        "com.miui.home",
        "com.oneplus.launcher",
        "com.oppo.launcher"
    )

    val instagramRule = PlatformRule(
        platform = ShortFeedPlatform.INSTAGRAM_REELS,
        packageNames = setOf("com.instagram.android"),
        viewIdSubstrings = setOf(
            "clips_viewer",
            "clips_video_container",
            "reel_viewer",
            "clips_media_info",
            "clips_swipe_refresh_container"
        ),
        contentDescKeywords = setOf(
            "reels viewer",
            "reel by",
            "swipe up for next reel"
        ),
        bannerMessage = "Instagram Reels blocked — DMs & search stay open, Krishna."
    )

    val youtubeShortsRule = PlatformRule(
        platform = ShortFeedPlatform.YOUTUBE_SHORTS,
        packageNames = setOf("com.google.android.youtube", "app.revanced.android.youtube"),
        viewIdSubstrings = setOf(
            "reel_watch_fragment",
            "reel_player_page_container",
            "reel_recycler",
            "shorts_player",
            "reel_pivot_button"
        ),
        contentDescKeywords = setOf(
            "shorts player",
            "remix this short",
            "subscribe to shorts"
        ),
        bannerMessage = "YouTube Shorts blocked — stay locked on lectures, Krishna."
    )

    val snapchatSpotlightRule = PlatformRule(
        platform = ShortFeedPlatform.SNAPCHAT_SPOTLIGHT,
        packageNames = setOf("com.snapchat.android"),
        viewIdSubstrings = setOf(
            "spotlight_feed",
            "spotlight_card",
            "discover_feed_spotlight",
            "opera_page_view_spotlight"
        ),
        contentDescKeywords = setOf(
            "spotlight",
            "trending spotlight"
        ),
        bannerMessage = "Snapchat Spotlight blocked — chats remain accessible."
    )

    val facebookReelsRule = PlatformRule(
        platform = ShortFeedPlatform.FACEBOOK_REELS,
        packageNames = setOf("com.facebook.katana", "com.facebook.lite"),
        viewIdSubstrings = setOf(
            "fb_shorts_viewer",
            "reels_viewer_container",
            "short_form_video_viewer"
        ),
        contentDescKeywords = setOf(
            "facebook reels",
            "reels video"
        ),
        bannerMessage = "Facebook Reels blocked — stay focused, Krishna."
    )

    val browserUrlBarIds: Map<String, List<String>> = mapOf(
        "com.android.chrome" to listOf("com.android.chrome:id/url_bar", "com.android.chrome:id/search_box_text"),
        "com.chrome.beta" to listOf("com.chrome.beta:id/url_bar"),
        "com.brave.browser" to listOf("com.brave.browser:id/url_bar"),
        "com.microsoft.emmx" to listOf("com.microsoft.emmx:id/url_bar"),
        "org.mozilla.firefox" to listOf("org.mozilla.firefox:id/mozac_browser_toolbar_url_view", "org.mozilla.firefox:id/url_bar_title"),
        "com.sec.android.app.sbrowser" to listOf("com.sec.android.app.sbrowser:id/location_bar_edit_text")
    )

    fun extractDomain(rawUrl: String): String {
        val cleaned = rawUrl.trim().lowercase()
            .removePrefix("https://")
            .removePrefix("http://")
            .removePrefix("www.")
        val slashIndex = cleaned.indexOf('/')
        val host = if (slashIndex >= 0) cleaned.substring(0, slashIndex) else cleaned
        val queryIndex = host.indexOf('?')
        return (if (queryIndex >= 0) host.substring(0, queryIndex) else host).trim()
    }

    fun isDomainMatched(candidateHost: String, targetDomain: String): Boolean {
        val host = extractDomain(candidateHost)
        val target = extractDomain(targetDomain)
        if (host.isBlank() || target.isBlank()) return false
        return host == target || host.endsWith(".$target")
    }
}
