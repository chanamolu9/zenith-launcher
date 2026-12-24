package com.zenith.launcher.util

import com.zenith.launcher.model.AppInfo
import java.util.Locale

/**
 * Interpreted action from spoken voice input in Zenith's Search bar.
 */
sealed interface VoiceCommand {
    data class OpenApp(val app: AppInfo) : VoiceCommand
    data class PlayMusic(val query: String) : VoiceCommand
    data class PlayVideo(val query: String) : VoiceCommand
    data class OpenMaps(val query: String, val navigate: Boolean) : VoiceCommand
    data class WebSearch(val query: String) : VoiceCommand
    data class PopulateSearch(val query: String) : VoiceCommand
}

/**
 * Pure-Kotlin natural voice command router supporting:
 * - Opening any installed app ("open WhatsApp", "launch Gmail", or saying an app name directly)
 * - Playing songs/music ("play song Blinding Lights", "play music jazz", "listen to ...")
 * - Playing/searching videos ("watch Interstellar trailer", "play video ...", "YouTube ...")
 * - Opening Maps / Directions ("maps Starbucks", "navigate to Atlanta airport", "directions to ...")
 * - Direct Web Search ("search for ...", "google ...") or Spotlight drawer fallback
 */
object VoiceCommandRouter {

    private val openAppPrefixes = listOf("open ", "launch ", "start ", "run ")
    private val navigatePrefixes = listOf(
        "navigate to ",
        "directions to ",
        "take me to ",
        "drive to ",
        "route to ",
        "how do i get to ",
    )
    private val mapsPrefixes = listOf(
        "open maps for ",
        "open maps to ",
        "open maps ",
        "maps for ",
        "maps ",
        "map of ",
        "map ",
        "find on maps ",
        "where is ",
        "locate ",
    )
    private val videoPrefixes = listOf(
        "play video ",
        "play a video of ",
        "play videos of ",
        "watch video ",
        "watch ",
        "youtube ",
        "search youtube for ",
        "search youtube ",
        "open youtube for ",
        "show video of ",
        "show me a video of ",
    )
    private val musicPrefixes = listOf(
        "play song ",
        "play the song ",
        "play music ",
        "listen to ",
        "play track ",
        "play album ",
        "play ",
    )
    private val webSearchPrefixes = listOf(
        "search for ",
        "search google for ",
        "google ",
        "search ",
    )

    fun route(rawSpeech: String, installedApps: List<AppInfo>): VoiceCommand {
        val cleaned = rawSpeech.trim()
        if (cleaned.isEmpty()) return VoiceCommand.PopulateSearch("")
        val lower = cleaned.lowercase(Locale.US)

        // 1. Maps / Navigation commands
        for (prefix in navigatePrefixes) {
            if (lower.startsWith(prefix)) {
                val dest = cleaned.substring(prefix.length).trim()
                if (dest.isNotEmpty()) return VoiceCommand.OpenMaps(query = dest, navigate = true)
            }
        }
        for (prefix in mapsPrefixes) {
            if (lower.startsWith(prefix)) {
                val place = cleaned.substring(prefix.length).trim()
                if (place.isNotEmpty()) return VoiceCommand.OpenMaps(query = place, navigate = false)
            }
        }
        if (lower.endsWith(" on maps") || lower.endsWith(" in maps")) {
            val place = cleaned.substring(0, cleaned.length - 8).trim()
                .removePrefix("open ").removePrefix("find ").removePrefix("show ").trim()
            if (place.isNotEmpty()) return VoiceCommand.OpenMaps(query = place, navigate = false)
        }

        // 2. Explicit "open/launch/start <app>"
        for (prefix in openAppPrefixes) {
            if (lower.startsWith(prefix)) {
                val target = cleaned.substring(prefix.length).trim()
                if (target.isNotEmpty()) {
                    findBestAppMatch(target, installedApps)?.let {
                        return VoiceCommand.OpenApp(it)
                    }
                    // If user said "open maps" or "open youtube" without installed match, handle gracefully
                    if (target.equals("maps", ignoreCase = true)) {
                        return VoiceCommand.OpenMaps(query = "", navigate = false)
                    }
                    return VoiceCommand.PopulateSearch(target)
                }
            }
        }

        // 3. Video / YouTube requests
        for (prefix in videoPrefixes) {
            if (lower.startsWith(prefix)) {
                val query = cleaned.substring(prefix.length).trim()
                if (query.isNotEmpty()) return VoiceCommand.PlayVideo(query)
            }
        }
        if (lower.endsWith(" on youtube") || lower.endsWith(" video") || lower.endsWith(" videos")) {
            val query = cleaned
                .replace(Regex("(?i)\\s+on\\s+youtube$"), "")
                .replace(Regex("(?i)^play\\s+"), "")
                .trim()
            if (query.isNotEmpty()) return VoiceCommand.PlayVideo(query)
        }

        // 4. Song / Music requests ("play <song>")
        for (prefix in musicPrefixes) {
            if (lower.startsWith(prefix)) {
                val query = cleaned.substring(prefix.length).trim()
                if (query.isNotEmpty()) {
                    return if (query.lowercase(Locale.US).contains("video")) {
                        VoiceCommand.PlayVideo(query)
                    } else {
                        VoiceCommand.PlayMusic(query)
                    }
                }
            }
        }

        // 5. Explicit web search
        for (prefix in webSearchPrefixes) {
            if (lower.startsWith(prefix)) {
                val query = cleaned.substring(prefix.length).trim()
                if (query.isNotEmpty()) return VoiceCommand.WebSearch(query)
            }
        }

        // 6. Direct spoken app name (e.g. "WhatsApp", "Chrome", "Gmail")
        findBestAppMatch(cleaned, installedApps, requireStrongMatch = true)?.let {
            return VoiceCommand.OpenApp(it)
        }

        // 7. Otherwise populate Spotlight Search (handles math, unit conversions, apps, & web fallback)
        return VoiceCommand.PopulateSearch(cleaned)
    }

    private fun findBestAppMatch(
        query: String,
        apps: List<AppInfo>,
        requireStrongMatch: Boolean = false,
    ): AppInfo? {
        if (apps.isEmpty()) return null
        val qLower = query.trim().lowercase(Locale.US)
        if (qLower.isEmpty()) return null

        // Exact display/original label match first
        apps.firstOrNull {
            it.displayLabel.equals(qLower, ignoreCase = true) ||
                it.originalLabel.equals(qLower, ignoreCase = true)
        }?.let { return it }

        // Starts-with match
        apps.firstOrNull {
            it.displayLabel.lowercase(Locale.US).startsWith(qLower) ||
                it.originalLabel.lowercase(Locale.US).startsWith(qLower)
        }?.let { return it }

        if (requireStrongMatch) return null

        // Fuzzy match fallback for explicit "open <app>" commands
        return FuzzyMatcher.filterAndRank(apps, query).firstOrNull()?.app
    }
}
