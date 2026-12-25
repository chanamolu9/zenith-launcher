package com.zenith.launcher.util

import java.util.Locale

/**
 * Pure-Kotlin rules engine for Zenith's Social Media Viewing Timer.
 * Identifies major social media & short-video apps, ignores transient OS overlays
 * (keyboard, volume panel, permission dialogs) so active timers don't reset,
 * and formats user-friendly duration labels.
 */
object SocialMediaTimerEngine {

    val presetLimitMinutes: List<Int> = listOf(5, 10, 15, 20, 30, 45, 60)

    val defaultSocialPackages: Set<String> = setOf(
        "com.instagram.android",
        "com.instagram.barcelona", // Threads
        "com.zhiliaoapp.musically", // TikTok
        "com.ss.android.ugc.trill", // TikTok (region variant)
        "com.facebook.katana",
        "com.facebook.lite",
        "com.twitter.android", // X
        "com.snapchat.android",
        "com.reddit.frontpage",
        "com.pinterest",
        "com.linkedin.android",
        "com.discord",
        "tv.twitch.android.app",
        "xyz.blueskyweb.app",
        "com.tumblr",
        "com.google.android.youtube",
    )

    private val transientSystemPackages: Set<String> = setOf(
        "com.android.systemui",
        "com.google.android.inputmethod.latin",
        "com.samsung.android.honeyboard",
        "com.swiftkey.swiftkeyconfigurator",
        "com.touchtype.swiftkey",
        "com.android.permissioncontroller",
        "com.google.android.permissioncontroller",
        "com.google.android.gms",
        "android",
    )

    fun isDefaultSocialMediaApp(packageName: String): Boolean {
        val pkg = packageName.trim().lowercase(Locale.US)
        if (pkg.isEmpty()) return false
        if (pkg in defaultSocialPackages) return true
        return pkg.contains("instagram") ||
            pkg.contains("tiktok") ||
            pkg.contains("snapchat") ||
            pkg.contains("reddit") ||
            pkg.contains("twitter") ||
            pkg.contains("facebook.katana") ||
            pkg.contains("facebook.lite") ||
            pkg.contains("pinterest") ||
            pkg.contains("bluesky")
    }

    fun isMonitoredApp(
        packageName: String,
        customPackages: Set<String>,
        explicitlyEmpty: Boolean = false,
    ): Boolean {
        val pkg = packageName.trim()
        if (pkg.isEmpty()) return false
        return when {
            customPackages.isNotEmpty() -> pkg in customPackages
            explicitlyEmpty -> false
            else -> isDefaultSocialMediaApp(pkg)
        }
    }

    fun isTransientOverlayPackage(packageName: String): Boolean {
        val pkg = packageName.trim().lowercase(Locale.US)
        if (pkg.isEmpty()) return true
        return pkg in transientSystemPackages ||
            pkg.contains("inputmethod") ||
            pkg.contains("keyboard")
    }

    fun isDailyCapReached(dailyUsedSeconds: Long, dailyCapMinutes: Int): Boolean {
        if (dailyCapMinutes <= 0) return false
        return dailyUsedSeconds >= dailyCapMinutes * 60L
    }

    fun remainingDailySeconds(dailyUsedSeconds: Long, dailyCapMinutes: Int): Long {
        if (dailyCapMinutes <= 0) return Long.MAX_VALUE
        return (dailyCapMinutes * 60L - dailyUsedSeconds).coerceAtLeast(0L)
    }

    fun formatLimitLabel(minutes: Int): String {
        val safe = minutes.coerceIn(1, 360)
        return when {
            safe < 60 -> "$safe min"
            safe % 60 == 0 -> {
                val hrs = safe / 60
                if (hrs == 1) "1 hr" else "$hrs hrs"
            }
            else -> "${safe / 60} hr ${safe % 60} min"
        }
    }

    fun formatUsageDuration(totalSeconds: Long): String {
        val safe = totalSeconds.coerceAtLeast(0L)
        val totalMinutes = (safe / 60L).toInt()
        return when {
            safe < 60L -> "${safe}s"
            totalMinutes < 60 -> "${totalMinutes}m"
            else -> {
                val h = totalMinutes / 60
                val m = totalMinutes % 60
                if (m == 0) "${h}h" else "${h}h ${m}m"
            }
        }
    }
}
