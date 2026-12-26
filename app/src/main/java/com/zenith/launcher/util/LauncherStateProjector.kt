package com.zenith.launcher.util

import com.zenith.launcher.model.AppInfo
import com.zenith.launcher.model.FocusMode
import com.zenith.launcher.model.HomeGridItem
import com.zenith.launcher.model.LauncherSettings
import com.zenith.launcher.model.ResolvedFolder

/**
 * Pure projection of installed apps combined with user settings, Focus Mode,
 * folders, multi-page layout, and active search query.
 */
data class ProjectedApps(
    val enrichedAllApps: List<AppInfo>,
    val favoriteApps: List<AppInfo>,
    val recentApps: List<AppInfo>,
    val frequentApps: List<AppInfo>,
    val visibleApps: List<AppInfo>,
    val hiddenApps: List<AppInfo>,
    val renamedApps: List<AppInfo>,
    val folders: List<ResolvedFolder>,
    val homePageItems: List<HomeGridItem>,
    val secondaryPages: List<List<HomeGridItem>>,
    val suggestedFolders: List<SuggestedFolder>,
    val drawerResults: List<FuzzyMatchResult>,
    val alphabetSections: List<Char>,
    val sectionStartIndex: Map<Char, Int>,
    val focusHiddenCount: Int = 0,
    val hasWorkProfileApps: Boolean = false,
)

object LauncherStateProjector {

    fun project(
        rawApps: List<AppInfo>,
        settings: LauncherSettings,
        searchQuery: String,
        protectedPackages: Set<String> = emptySet(),
    ): ProjectedApps {
        val hasAnyWorkProfile = rawApps.any { it.isWorkProfile }
        val profileFilteredApps = if (settings.showWorkProfileApps) {
            rawApps
        } else {
            rawApps.filterNot { it.isWorkProfile }
        }
        val favoriteIndexMap = settings.favoriteKeys
            .withIndex()
            .associate { (idx, key) -> key to idx }

        val enriched = profileFilteredApps.map { app ->
            val favIdx = favoriteIndexMap[app.componentKey] ?: -1
            val isHidden = app.componentKey in settings.hiddenKeys &&
                !SocialMediaTimerEngine.isCriticalPackage(app.packageName, protectedPackages)
            app.copy(
                customLabel = settings.customLabels[app.componentKey],
                isHidden = isHidden,
                isFavorite = favIdx >= 0,
                favoriteIndex = favIdx,
            )
        }

        val enrichedByKey = enriched.associateBy { it.componentKey }

        // Focus Mode: temporarily mute distracting app categories from Home, Secondary Pages, and default Drawer
        val hiddenCategories = settings.activeFocusMode.hiddenCategories
        val focusSuppressedKeys = if (settings.activeFocusMode == FocusMode.STANDARD || hiddenCategories.isEmpty()) {
            emptySet()
        } else {
            enriched
                .filterNot { it.isHidden }
                .filter { app -> AppCategorizer.categoryForApp(app) in hiddenCategories }
                .map { it.componentKey }
                .toSet()
        }

        val favorites = enriched
            .filter { it.isFavorite && !it.isHidden && it.componentKey !in focusSuppressedKeys }
            .sortedBy { it.favoriteIndex }

        val recents = settings.recentKeys
            .mapNotNull { enrichedByKey[it] }
            .filterNot { it.isHidden || it.componentKey in focusSuppressedKeys }
            .take(5)

        val visibleAll = enriched
            .filterNot { it.isHidden }
            .sortedBy { it.displayLabel.lowercase() }

        val visibleFocused = visibleAll.filterNot { it.componentKey in focusSuppressedKeys }

        // Most Frequently Used apps: ranked by descending launch count, tie-broken by recency,
        // with graceful cold-start backfill from recents -> favorites -> visible apps.
        val cols = settings.homeGridColumns.coerceIn(3, 5)
        val frequentLimit = cols.coerceIn(4, 5)
        val recentRankMap = settings.recentKeys.withIndex().associate { (idx, k) -> k to idx }
        val frequentApps = buildList {
            val addedKeys = mutableSetOf<String>()
            val rankedByUsage = visibleFocused
                .filter { (settings.launchCounts[it.componentKey] ?: 0) > 0 }
                .sortedWith(
                    compareByDescending<AppInfo> { settings.launchCounts[it.componentKey] ?: 0 }
                        .thenBy { recentRankMap[it.componentKey] ?: Int.MAX_VALUE }
                        .thenBy { it.displayLabel.lowercase() }
                )
            for (app in rankedByUsage) {
                if (size >= frequentLimit) break
                if (addedKeys.add(app.componentKey)) add(app)
            }
            for (app in recents) {
                if (size >= frequentLimit) break
                if (addedKeys.add(app.componentKey)) add(app)
            }
            for (app in favorites) {
                if (size >= frequentLimit) break
                if (addedKeys.add(app.componentKey)) add(app)
            }
            for (app in visibleFocused) {
                if (size >= frequentLimit) break
                if (addedKeys.add(app.componentKey)) add(app)
            }
        }

        val hidden = enriched
            .filter { it.isHidden }
            .sortedBy { it.displayLabel.lowercase() }

        val renamed = enriched
            .filter { it.isRenamed }
            .sortedBy { it.displayLabel.lowercase() }

        // Resolve folders with live visible (and focus-allowed) apps
        val resolvedFolders = settings.folders.mapNotNull { folder ->
            val folderApps = folder.appKeys
                .mapNotNull { enrichedByKey[it] }
                .filterNot { it.isHidden || it.componentKey in focusSuppressedKeys }
            if (folderApps.isEmpty()) {
                null
            } else {
                ResolvedFolder(
                    id = folder.id,
                    name = folder.name,
                    apps = folderApps,
                    onHomePage = folder.onHomePage,
                    appearance = folder.appearance,
                )
            }
        }

        val appKeysInFolders = resolvedFolders
            .flatMap { it.apps }
            .map { it.componentKey }
            .toSet()

        // Page 0: home-pinned folders + pinned favorites that are not already grouped inside a folder
        val homeFolders = resolvedFolders.filter { it.onHomePage }.map { HomeGridItem.Folder(it) }
        val homeStandaloneFavorites = favorites
            .filterNot { it.componentKey in appKeysInFolders }
            .map { HomeGridItem.App(it) }
        val orderedHomeItems = applyCustomOrder(
            items = homeFolders + homeStandaloneFavorites,
            orderKeys = settings.homeOrderKeys,
        )

        val homeRows = settings.homeGridRows.coerceIn(4, 8)
        val shouldSplitHomeOverflow = settings.multiPageHomeEnabled &&
            settings.homeLayoutMode == com.zenith.launcher.model.HomeLayoutMode.GRID &&
            orderedHomeItems.isNotEmpty()
        val homePageItems: List<HomeGridItem>
        val homeOverflowItems: List<HomeGridItem>
        if (shouldSplitHomeOverflow) {
            val packed = HomeGridPlacementEngine.packSinglePage(
                items = orderedHomeItems,
                columns = cols,
                rows = homeRows,
            )
            homePageItems = packed.placements.map { it.item }
            homeOverflowItems = packed.overflow
        } else {
            homePageItems = orderedHomeItems
            homeOverflowItems = emptyList()
        }

        // Secondary pages (Pages 1..N): any overflow from Main Home + non-home folders + remaining focus-visible apps
        val favoriteKeySet = favorites.map { it.componentKey }.toSet()
        val secondaryFolders = resolvedFolders.filterNot { it.onHomePage }.map { HomeGridItem.Folder(it) }
        val overflowApps = visibleFocused
            .filterNot { it.componentKey in favoriteKeySet || it.componentKey in appKeysInFolders }
            .map { HomeGridItem.App(it) }
        val allSecondaryItems = homeOverflowItems + applyCustomOrder(
            items = secondaryFolders + overflowApps,
            orderKeys = settings.secondaryOrderKeys,
        )
        val secondaryRows = settings.secondaryGridRows.coerceIn(5, 9)
        val secondaryPages = if (settings.multiPageHomeEnabled && allSecondaryItems.isNotEmpty()) {
            HomeGridPlacementEngine.paginate(
                items = allSecondaryItems,
                columns = cols,
                rows = secondaryRows,
            )
        } else {
            emptyList()
        }

        val suggestedFolders = AppCategorizer.suggestFolders(
            visibleApps = visibleAll,
            alreadyInFolderKeys = appKeysInFolders,
        )

        // While browsing with an empty query, respect Focus Mode; when actively searching, allow finding any visible app
        val drawerPool = if (searchQuery.isBlank()) visibleFocused else visibleAll
        val drawerResults = FuzzyMatcher.filterAndRank(drawerPool, searchQuery)

        val sectionStartIndex = linkedMapOf<Char, Int>()
        if (searchQuery.isBlank()) {
            drawerResults.forEachIndexed { index, match ->
                val section = FuzzyMatcher.sectionForLabel(match.app.displayLabel)
                if (section !in sectionStartIndex) {
                    sectionStartIndex[section] = index
                }
            }
        }

        return ProjectedApps(
            enrichedAllApps = enriched,
            favoriteApps = favorites,
            recentApps = recents,
            frequentApps = frequentApps,
            visibleApps = visibleAll,
            hiddenApps = hidden,
            renamedApps = renamed,
            folders = resolvedFolders,
            homePageItems = homePageItems,
            secondaryPages = secondaryPages,
            suggestedFolders = suggestedFolders,
            drawerResults = drawerResults,
            alphabetSections = sectionStartIndex.keys.toList(),
            sectionStartIndex = sectionStartIndex,
            focusHiddenCount = focusSuppressedKeys.size,
            hasWorkProfileApps = hasAnyWorkProfile,
        )
    }

    fun withSearchResults(projected: ProjectedApps, searchQuery: String): ProjectedApps {
        if (searchQuery.isBlank()) return projected
        return projected.copy(
            drawerResults = FuzzyMatcher.filterAndRank(projected.visibleApps, searchQuery),
            alphabetSections = emptyList(),
            sectionStartIndex = emptyMap(),
        )
    }

    private fun applyCustomOrder(
        items: List<HomeGridItem>,
        orderKeys: List<String>,
    ): List<HomeGridItem> {
        if (orderKeys.isEmpty() || items.size <= 1) return items
        val rank = orderKeys.withIndex().associate { (i, key) -> key to i }
        return items.withIndex()
            .sortedWith(
                compareBy<IndexedValue<HomeGridItem>> { rank[it.value.stableKey] ?: Int.MAX_VALUE }
                    .thenBy { it.index }
            )
            .map { it.value }
    }
}
