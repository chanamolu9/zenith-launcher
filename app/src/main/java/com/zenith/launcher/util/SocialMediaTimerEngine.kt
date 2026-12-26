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

    /** Extracts the Android package name from either `"pkg/cls"` or `"work:10/pkg/cls"`. */
    fun extractPackageName(componentKey: String): String {
        val trimmed = componentKey.trim()
        if (trimmed.isEmpty()) return ""
        val withoutWorkPrefix = if (trimmed.startsWith("work:")) {
            trimmed.substringAfter('/', missingDelimiterValue = "")
        } else {
            trimmed
        }
        return withoutWorkPrefix.substringBefore('/').trim()
    }

    /** Returns true when a daily limit is enabled and this monitored app is locked out. */
    fun isAppBlockedByDailyCap(
        packageName: String,
        dailyUsedSeconds: Long,
        dailyCapMinutes: Int,
        customPackages: Set<String>,
        explicitlyEmpty: Boolean = false,
        installedPackages: Set<String> = emptySet(),
    ): Boolean {
        if (!isDailyCapReached(dailyUsedSeconds, dailyCapMinutes)) return false
        if (installedPackages.isNotEmpty() && packageName !in installedPackages) return false
        return isMonitoredApp(packageName, customPackages, explicitlyEmpty)
    }

    /**
     * Single source of truth for packages whose notifications must be blocked & hidden:
     * - All hidden apps (from `hiddenKeys`)
     * - All monitored limited apps once the daily cap is reached
     */
    fun resolveSuppressedNotificationPackages(
        hiddenKeys: Set<String>,
        dailyUsedSeconds: Long,
        dailyCapMinutes: Int,
        monitoredPackages: Set<String>,
        explicitlyEmpty: Boolean = false,
        knownAppPackages: Set<String> = emptySet(),
        socialTimerEnabled: Boolean = true,
    ): Set<String> {
        val suppressed = mutableSetOf<String>()
        for (key in hiddenKeys) {
            val pkg = extractPackageName(key)
            if (pkg.isNotEmpty()) suppressed += pkg
        }
        if (socialTimerEnabled && isDailyCapReached(dailyUsedSeconds, dailyCapMinutes)) {
            if (monitoredPackages.isNotEmpty()) {
                suppressed.addAll(monitoredPackages.map { it.trim() }.filter { it.isNotEmpty() })
            } else if (!explicitlyEmpty) {
                suppressed.addAll(defaultSocialPackages)
                for (pkg in knownAppPackages) {
                    if (isDefaultSocialMediaApp(pkg)) suppressed += pkg
                }
            }
        }
        return suppressed
    }

    /**
     * Prevents wall-clock rollback loopholes: returns the effective day stamp so rolling
     * the system date backwards cannot wipe today's accumulated usage.
     */
    fun shouldResetUsageForNewDay(currentDayStamp: Int, storedDayStamp: Int): Boolean {
        return storedDayStamp > 0 && currentDayStamp > storedDayStamp
    }

    fun shouldSendLockoutNotice(nowMs: Long, lastNoticeMs: Long, cooldownMs: Long = 30_000L): Boolean {
        return lastNoticeMs <= 0L || (nowMs - lastNoticeMs) >= cooldownMs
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
