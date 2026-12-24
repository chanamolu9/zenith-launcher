package com.zenith.launcher.service

import android.Manifest
import android.accessibilityservice.AccessibilityService
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.zenith.launcher.R
import com.zenith.launcher.util.SocialMediaTimerEngine
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow

/**
 * Coordinates continuous foreground viewing timers for monitored social media apps.
 * Runs inside [ZenithAccessibilityService] using package-name window-state changes only
 * (zero screen-content reading) and exits to Home when the user's chosen limit expires.
 */
object SocialMediaTimerCoordinator {

    private const val PREFS_NAME = "zenith_social_timer_mirror"
    private const val KEY_ENABLED = "enabled"
    private const val KEY_LIMIT_MINUTES = "limit_minutes"
    private const val KEY_PACKAGES = "packages"
    private const val CHANNEL_ID = "zenith_social_timer"
    private const val WARNING_NOTIFICATION_ID = 4220
    private const val CLOSED_NOTIFICATION_ID = 4221

    private val mainHandler = Handler(Looper.getMainLooper())
    private var activePackage: String? = null
    private var activeWarningRunnable: Runnable? = null
    private var activeExpireRunnable: Runnable? = null

    private val _closedEvents = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val closedEvents: SharedFlow<String> = _closedEvents.asSharedFlow()

    fun syncSettings(
        context: Context,
        enabled: Boolean,
        limitMinutes: Int,
        customPackages: Set<String>,
    ) {
        val appCtx = context.applicationContext
        val safeMinutes = limitMinutes.coerceIn(1, 240)
        appCtx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_ENABLED, enabled)
            .putInt(KEY_LIMIT_MINUTES, safeMinutes)
            .putStringSet(KEY_PACKAGES, customPackages.toSet())
            .apply()

        if (!enabled) {
            clearActiveSession()
        }
    }

    internal fun onForegroundPackageChanged(service: AccessibilityService, rawPackage: String?) {
        val pkg = rawPackage?.trim().orEmpty()
        if (pkg.isEmpty() || SocialMediaTimerEngine.isTransientOverlayPackage(pkg)) {
            return
        }

        val prefs = service.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val enabled = prefs.getBoolean(KEY_ENABLED, false)
        if (!enabled) {
            clearActiveSession()
            return
        }

        val limitMinutes = prefs.getInt(KEY_LIMIT_MINUTES, 15).coerceIn(1, 240)
        val customPackages = prefs.getStringSet(KEY_PACKAGES, emptySet()).orEmpty()

        // Leaving a social app (e.g. returning to Zenith or opening another app) resets the session
        if (pkg == service.packageName || !SocialMediaTimerEngine.isMonitoredApp(pkg, customPackages)) {
            clearActiveSession()
            return
        }

        // Still inside the same social media app: keep existing countdown running
        if (pkg == activePackage && activeExpireRunnable != null) {
            return
        }

        clearActiveSession()
        activePackage = pkg

        val appLabel = resolveAppLabel(service, pkg)
        val limitMs = limitMinutes * 60_000L

        if (limitMinutes >= 3) {
            val warningRunnable = Runnable {
                if (activePackage == pkg) {
                    postNotification(
                        context = service,
                        notificationId = WARNING_NOTIFICATION_ID,
                        title = "1 minute left in $appLabel",
                        body = "Zenith will close $appLabel in 1 minute (${SocialMediaTimerEngine.formatLimitLabel(limitMinutes)} limit).",
                    )
                }
            }
            activeWarningRunnable = warningRunnable
            mainHandler.postDelayed(warningRunnable, limitMs - 60_000L)
        }

        val expireRunnable = Runnable {
            if (activePackage == pkg) {
                clearActiveSession()
                service.performGlobalAction(AccessibilityService.GLOBAL_ACTION_HOME)
                val limitText = SocialMediaTimerEngine.formatLimitLabel(limitMinutes)
                val message = "Time's up — closed $appLabel ($limitText limit)"
                _closedEvents.tryEmit(message)
                postNotification(
                    context = service,
                    notificationId = CLOSED_NOTIFICATION_ID,
                    title = "Social Media Limit Reached",
                    body = "Closed $appLabel after $limitText. Take a quick break!",
                )
            }
        }
        activeExpireRunnable = expireRunnable
        mainHandler.postDelayed(expireRunnable, limitMs)
    }

    internal fun clearActiveSession() {
        activeWarningRunnable?.let { mainHandler.removeCallbacks(it) }
        activeExpireRunnable?.let { mainHandler.removeCallbacks(it) }
        activeWarningRunnable = null
        activeExpireRunnable = null
        activePackage = null
    }

    private fun resolveAppLabel(context: Context, packageName: String): String {
        return runCatching {
            val info = context.packageManager.getApplicationInfo(packageName, 0)
            context.packageManager.getApplicationLabel(info).toString().trim()
        }.getOrNull()?.takeIf { it.isNotEmpty() } ?: packageName.substringAfterLast('.')
    }

    private fun postNotification(
        context: Context,
        notificationId: Int,
        title: String,
        body: String,
    ) {
        ensureChannel(context)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            return
        }
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(body)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .build()
        runCatching {
            NotificationManagerCompat.from(context).notify(notificationId, notification)
        }
    }

    private fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Social Media Timer",
                NotificationManager.IMPORTANCE_HIGH,
            ).apply {
                description = "Alerts when a monitored social media app approaches or reaches its viewing limit."
            }
            nm.createNotificationChannel(channel)
        }
    }
}
