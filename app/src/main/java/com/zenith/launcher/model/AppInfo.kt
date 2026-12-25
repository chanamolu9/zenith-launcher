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
    val isWorkProfile: Boolean = false,
    val userSerialNumber: Long = 0L,
) {
    /** Stable key uniquely identifying a launchable component (distinguishes Personal vs Work profile). */
    val componentKey: String
        get() = if (isWorkProfile) {
            "work:$userSerialNumber/$packageName/$activityName"
        } else {
            "$packageName/$activityName"
        }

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
    val pinned: Boolean = false,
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
