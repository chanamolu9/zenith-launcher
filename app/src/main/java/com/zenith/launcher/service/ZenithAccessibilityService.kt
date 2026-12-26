package com.zenith.launcher.service

import android.accessibilityservice.AccessibilityService
import android.os.Build
import android.view.accessibility.AccessibilityEvent
import java.lang.ref.WeakReference

/**
 * Privacy-preserving accessibility service used exclusively for home screen gestures
 * (double-tap to lock screen, swipe down to expand notification shade).
 */
class ZenithAccessibilityService : AccessibilityService() {

    override fun onServiceConnected() {
        super.onServiceConnected()
        instanceRef = WeakReference(this)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event?.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) {
            SocialMediaTimerCoordinator.onForegroundPackageChanged(
                service = this,
                rawPackage = event.packageName?.toString(),
            )
        }
        // Strictly opt-in & allow-listed: ConversationAssistantCoordinator immediately returns
        // unless the user explicitly enabled it and is inside an allow-listed messaging app.
        com.zenith.launcher.assistant.ConversationAssistantCoordinator.onAccessibilityEvent(
            service = this,
            event = event,
        )
    }

    override fun onInterrupt() {
        // No ongoing speech or feedback to interrupt.
    }

    override fun onDestroy() {
        SocialMediaTimerCoordinator.clearActiveSession(this)
        com.zenith.launcher.assistant.ConversationAssistantCoordinator.clearSession()
        if (instanceRef?.get() === this) {
            instanceRef = null
        }
        super.onDestroy()
    }

    companion object {
        @Volatile
        private var instanceRef: WeakReference<ZenithAccessibilityService>? = null

        val isRunning: Boolean
            get() = instanceRef?.get() != null

        fun lockScreen(): Boolean {
            val service = instanceRef?.get() ?: return false
            return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                service.performGlobalAction(GLOBAL_ACTION_LOCK_SCREEN)
            } else {
                false
            }
        }

        fun expandNotifications(): Boolean {
            val service = instanceRef?.get() ?: return false
            return service.performGlobalAction(GLOBAL_ACTION_NOTIFICATIONS)
        }

        fun openRecents(): Boolean {
            val service = instanceRef?.get() ?: return false
            return service.performGlobalAction(GLOBAL_ACTION_RECENTS)
        }

        fun openPowerDialog(): Boolean {
            val service = instanceRef?.get() ?: return false
            return service.performGlobalAction(GLOBAL_ACTION_POWER_DIALOG)
        }
    }
}
