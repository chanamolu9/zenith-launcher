package com.zenith.launcher.util

import com.zenith.launcher.model.AppInfo

/**
 * Lightweight on-device heuristic categorizer used to suggest smart folders
 * (e.g., Banking, Fitness, Social, Work, Media, Shopping) from installed apps.
 */
data class SuggestedFolder(
    val name: String,
    val apps: List<AppInfo>,
)

object AppCategorizer {

    private data class CategoryRule(
        val name: String,
        val keywords: List<String>,
    )

    private val rules = listOf(
        CategoryRule(
            name = "Banking",
            keywords = listOf(
                "bank", "bofa", "chase", "wells", "citi", "amex", "capitalone", "capital one",
                "discover", "robinhood", "fidelity", "schwab", "vanguard", "venmo", "paypal",
                "cashapp", "cash app", "zelle", "wallet", "finance", "credit", "mint", "sofi",
                "ally", "usbank", "pnc", "coinbase", "wise", "revolut",
            ),
        ),
        CategoryRule(
            name = "Fitness",
            keywords = listOf(
                "whoop", "sugarwod", "hotworx", "inbody", "strava", "fitness", "workout",
                "health", "fitbit", "garmin", "peloton", "nike", "myfitnesspal", "alltrails",
                "run", "gym", "yoga", "oura",
            ),
        ),
        CategoryRule(
            name = "Social",
            keywords = listOf(
                "whatsapp", "instagram", "messages", "messenger", "telegram", "signal",
                "discord", "snapchat", "facebook", "reddit", "threads", "tiktok", "twitter",
                "linkedin", "slack", "teams", "zoom", "meet",
            ),
        ),
        CategoryRule(
            name = "Mail & Work",
            keywords = listOf(
                "gmail", "outlook", "proton", "mail", "authenticator", "calendar", "docs",
                "sheets", "slides", "drive", "notion", "obsidian", "trello", "jira", "office",
                "notes", "keep", "tasks",
            ),
        ),
        CategoryRule(
            name = "Media",
            keywords = listOf(
                "youtube", "plex", "spotify", "music", "netflix", "disney", "hulu", "prime video",
                "podcast", "audible", "twitch", "soundcloud", "photos", "gallery", "camera",
            ),
        ),
        CategoryRule(
            name = "Shopping",
            keywords = listOf(
                "amazon", "shopping", "target", "walmart", "ebay", "etsy", "costco",
                "instacart", "doordash", "ubereats", "uber eats", "grubhub", "best buy",
                "nike", "shop", "ikea",
            ),
        ),
    )

    fun categoryForApp(app: AppInfo): String? {
        val haystack = "${app.displayLabel} ${app.originalLabel} ${app.packageName}".lowercase()
        return rules.firstOrNull { rule ->
            rule.keywords.any { kw -> haystack.contains(kw) }
        }?.name
    }

    fun suggestNameForPair(first: AppInfo, second: AppInfo): String {
        val c1 = categoryForApp(first)
        val c2 = categoryForApp(second)
        return when {
            c1 != null && c1 == c2 -> c1
            c1 != null -> c1
            c2 != null -> c2
            else -> "Folder"
        }
    }

    fun suggestFolders(
        visibleApps: List<AppInfo>,
        alreadyInFolderKeys: Set<String> = emptySet(),
    ): List<SuggestedFolder> {
        val candidates = visibleApps.filterNot { it.componentKey in alreadyInFolderKeys }
        val result = mutableListOf<SuggestedFolder>()
        val assigned = mutableSetOf<String>()

        for (rule in rules) {
            val matched = candidates.filter { app ->
                if (app.componentKey in assigned) return@filter false
                val haystack = "${app.displayLabel} ${app.originalLabel} ${app.packageName}".lowercase()
                rule.keywords.any { kw -> haystack.contains(kw) }
            }
            if (matched.size >= 2) {
                matched.forEach { assigned += it.componentKey }
                result += SuggestedFolder(name = rule.name, apps = matched)
            }
        }
        return result
    }
}
