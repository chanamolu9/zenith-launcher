package com.zenith.launcher.model

import androidx.compose.runtime.Immutable

/**
 * Represents a launchable Android application entry managed by Zenith Launcher.
 */
@Immutable
data class AppInfo(
    val packageName: String,
    val activityName: String,
    val originalLabel: String,
    val customLabel: String? = null,
    val isHidden: Boolean = false,
    val isFavorite: Boolean = false,
    val favoriteIndex: Int = -1,
    val isSystemApp: Boolean = false,
) {
    /** Stable key uniquely identifying a launchable component. */
    val componentKey: String
        get() = "$packageName/$activityName"

    /** User-visible label, preferring a custom rename when present. */
    val displayLabel: String
        get() = customLabel?.takeIf { it.isNotBlank() } ?: originalLabel

    /** Whether the user has overridden this app's default label. */
    val isRenamed: Boolean
        get() = !customLabel.isNullOrBlank() && customLabel != originalLabel
}

/**
 * A lightweight home-screen note or checklist item.
 */
@Immutable
data class QuickNote(
    val id: String,
    val text: String,
    val completed: Boolean = false,
    val createdAtMillis: Long = System.currentTimeMillis(),
)

/**
 * Live clock, calendar date, and battery telemetry shown on the home screen.
 */
@Immutable
data class DeviceStatus(
    val currentTimeMillis: Long = System.currentTimeMillis(),
    val batteryPercent: Int = 100,
    val isCharging: Boolean = false,
)
