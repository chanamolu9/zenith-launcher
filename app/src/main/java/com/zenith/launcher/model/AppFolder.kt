package com.zenith.launcher.model

import androidx.compose.runtime.Immutable

/**
 * A user-created folder grouping related apps (e.g., Banking, Fitness, Social).
 */
@Immutable
data class AppFolder(
    val id: String,
    val name: String,
    val appKeys: List<String> = emptyList(),
    val onHomePage: Boolean = true,
)

/**
 * Resolved folder containing live [AppInfo] entries ready for UI rendering.
 */
@Immutable
data class ResolvedFolder(
    val id: String,
    val name: String,
    val apps: List<AppInfo>,
    val onHomePage: Boolean,
)

/**
 * Represents a single item on a Home or secondary launcher page (either an app or a folder).
 */
@Immutable
sealed interface HomeGridItem {
    val stableKey: String

    @Immutable
    data class App(val app: AppInfo) : HomeGridItem {
        override val stableKey: String get() = "app:${app.componentKey}"
    }

    @Immutable
    data class Folder(val folder: ResolvedFolder) : HomeGridItem {
        override val stableKey: String get() = "folder:${folder.id}"
    }
}
