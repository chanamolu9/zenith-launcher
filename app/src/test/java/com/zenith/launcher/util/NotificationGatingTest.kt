package com.zenith.launcher.util

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NotificationGatingTest {

    @Test
    fun `breath pause approval token validates matching package inside window only`() {
        assertTrue(
            SocialMediaTimerEngine.isBreathPauseApprovalValid(
                approvedPackage = "com.instagram.android",
                approvedAtElapsedMs = 10_000L,
                targetPackage = "com.instagram.android",
                nowElapsedMs = 14_000L,
            ),
        )
        // Wrong package must never bypass the breather
        assertFalse(
            SocialMediaTimerEngine.isBreathPauseApprovalValid(
                approvedPackage = "com.instagram.android",
                approvedAtElapsedMs = 10_000L,
                targetPackage = "com.zhiliaoapp.musically",
                nowElapsedMs = 11_000L,
            ),
        )
        // Expired token must re-prompt the breather
        assertFalse(
            SocialMediaTimerEngine.isBreathPauseApprovalValid(
                approvedPackage = "com.instagram.android",
                approvedAtElapsedMs = 10_000L,
                targetPackage = "com.instagram.android",
                nowElapsedMs = 30_000L,
            ),
        )
        // Missing / clock-skewed token rejected
        assertFalse(
            SocialMediaTimerEngine.isBreathPauseApprovalValid(
                approvedPackage = null,
                approvedAtElapsedMs = 10_000L,
                targetPackage = "com.instagram.android",
                nowElapsedMs = 11_000L,
            ),
        )
        assertFalse(
            SocialMediaTimerEngine.isBreathPauseApprovalValid(
                approvedPackage = "com.instagram.android",
                approvedAtElapsedMs = 20_000L,
                targetPackage = "com.instagram.android",
                nowElapsedMs = 10_000L,
            ),
        )
    }

    @Test
    fun `daily cap blocks monitored notifications while preserving critical apps`() {
        val monitored = setOf("com.instagram.android", "com.zhiliaoapp.musically")
        assertTrue(
            SocialMediaTimerEngine.isAppBlockedByDailyCap(
                packageName = "com.instagram.android",
                dailyUsedSeconds = 1800L,
                dailyCapMinutes = 30,
                customPackages = monitored,
            ),
        )
        val suppressed = SocialMediaTimerEngine.resolveSuppressedNotificationPackages(
            hiddenKeys = emptySet(),
            dailyUsedSeconds = 1800L,
            dailyCapMinutes = 30,
            monitoredPackages = monitored,
            socialTimerEnabled = true,
        )
        assertTrue("com.instagram.android" in suppressed)
        assertTrue("com.zhiliaoapp.musically" in suppressed)
        assertFalse("com.google.android.apps.messaging" in suppressed)
        assertFalse("com.google.android.dialer" in suppressed)
    }
}
