package com.zenith.launcher.model

import androidx.compose.runtime.Immutable

/**
 * Visual layout & grid footprint style for a folder on Home and secondary pages.
 * Large styles match OnePlus-style enlarged direct-launch folders.
 */
@Immutable
enum class FolderStyle(
    val spanX: Int,
    val spanY: Int,
    val label: String,
    val subtitle: String,
) {
    COMPACT_2X2(1, 1, "Compact 2×2", "Classic 1×1 icon slot"),
    LARGE_2X2(2, 2, "Large 2×2", "4 direct-tap icons"),
    LARGE_3X3(2, 2, "Large 3×3", "Up to 9 direct-tap icons"),
    FEATURED_1_PLUS_4(2, 2, "Featured 1+4", "1 hero app + 4 quick slots"),
    HORIZONTAL_PILL(2, 1, "Horizontal Pill", "Wide 2×1 bar, quick launch");

    val isExpanded: Boolean get() = spanX > 1 || spanY > 1
}

/**
 * Corner silhouette mapped strictly to Zenith's unified shape token scale.
 */
@Immutable
enum class FolderShape(val label: String, val cornerDp: Int) {
    ROW("Rounded", 18),
    CARD("Card", 24),
    SHEET("Soft", 28),
    PILL("Pill", 999),
}

/**
 * Single-layer background surface tier for a folder container.
 * Nested icons inside folders always render flat (no glass-on-glass).
 */
@Immutable
enum class FolderGlassTier(val label: String) {
    FLAT("Flat"),
    CLEAR("Clear"),
    SUBTLE("Subtle"),
    REGULAR("Regular"),
    PROMINENT("Prominent"),
}

/**
 * Per-folder customization metadata stored in a downgrade-safe sidecar preference.
 */
@Immutable
data class FolderAppearance(
    val style: FolderStyle = FolderStyle.COMPACT_2X2,
    val shape: FolderShape = FolderShape.CARD,
    val glassTier: FolderGlassTier = FolderGlassTier.REGULAR,
    val tintArgb: Int? = null,
    val showLabel: Boolean = true,
    val showUnreadBadge: Boolean = true,
    val directLaunchEnabled: Boolean = false,
)

/**
 * A user-created folder grouping related apps (e.g., Banking, Fitness, Social).
 */
@Immutable
data class AppFolder(
    val id: String,
    val name: String,
    val appKeys: List<String> = emptyList(),
    val onHomePage: Boolean = true,
    val appearance: FolderAppearance = FolderAppearance(),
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
    val appearance: FolderAppearance = FolderAppearance(),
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
