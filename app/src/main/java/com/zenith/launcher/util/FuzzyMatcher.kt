package com.zenith.launcher.util

import com.zenith.launcher.model.AppInfo

/**
 * Scored fuzzy search match for an app, including matched character positions inside [AppInfo.displayLabel].
 */
data class FuzzyMatchResult(
    val app: AppInfo,
    val score: Int,
    val matchedIndices: List<Int> = emptyList(),
)

/**
 * Fast, pure-Kotlin fuzzy matcher optimized for instant app launching.
 *
 * Scoring hierarchy (highest to lowest):
 * 1. Exact label match
 * 2. Prefix match on display label
 * 3. Word-boundary / acronym match (e.g., "gm" -> "Google Maps", "yt" -> "YouTube")
 * 4. Contiguous substring match
 * 5. Ordered subsequence fuzzy match with consecutive-character bonus
 * 6. Fallback match against original (unrenamed) label or package name
 */
object FuzzyMatcher {

    fun filterAndRank(apps: List<AppInfo>, rawQuery: String): List<FuzzyMatchResult> {
        val query = rawQuery.trim()
        if (query.isEmpty()) {
            return apps
                .sortedBy { it.displayLabel.lowercase() }
                .map { FuzzyMatchResult(app = it, score = 0) }
        }

        val normalizedQuery = query.lowercase()
        val results = mutableListOf<FuzzyMatchResult>()

        for (app in apps) {
            val match = scoreApp(app, normalizedQuery)
            if (match != null) {
                results += match
            }
        }

        return results.sortedWith(
            compareByDescending<FuzzyMatchResult> { it.score }
                .thenBy { it.app.displayLabel.length }
                .thenBy { it.app.displayLabel.lowercase() }
        )
    }

    internal fun scoreApp(app: AppInfo, normalizedQuery: String): FuzzyMatchResult? {
        val displayResult = scoreText(app.displayLabel, normalizedQuery, baseBonus = 100)
        val originalResult = if (app.isRenamed) {
            scoreText(app.originalLabel, normalizedQuery, baseBonus = 40)?.copy(matchedIndices = emptyList())
        } else {
            null
        }
        val packageSegment = app.packageName.substringAfterLast('.')
        val packageResult = scoreText(packageSegment, normalizedQuery, baseBonus = 0)
            ?.copy(matchedIndices = emptyList())

        val best = listOfNotNull(displayResult, originalResult, packageResult)
            .maxByOrNull { it.score }
            ?: return null

        val favoriteBoost = if (app.isFavorite) 15 else 0
        return FuzzyMatchResult(
            app = app,
            score = best.score + favoriteBoost,
            matchedIndices = best.matchedIndices,
        )
    }

    private data class TextScore(val score: Int, val matchedIndices: List<Int>)

    private fun scoreText(target: String, normalizedQuery: String, baseBonus: Int): TextScore? {
        if (target.isEmpty() || normalizedQuery.isEmpty()) return null
        val lowerTarget = target.lowercase()

        // 1. Exact match
        if (lowerTarget == normalizedQuery) {
            return TextScore(
                score = 1000 + baseBonus,
                matchedIndices = target.indices.toList(),
            )
        }

        // 2. Prefix match
        if (lowerTarget.startsWith(normalizedQuery)) {
            return TextScore(
                score = 850 + baseBonus - (target.length - normalizedQuery.length).coerceAtMost(50),
                matchedIndices = (0 until normalizedQuery.length).toList(),
            )
        }

        // 3. Acronym / CamelCase initial match (e.g., "yt" -> "YouTube", "gm" -> "Google Maps")
        val acronymIndices = matchWordInitials(target, lowerTarget, normalizedQuery)
        if (acronymIndices != null) {
            return TextScore(
                score = 720 + baseBonus - acronymIndices.first() * 2,
                matchedIndices = acronymIndices,
            )
        }

        // 4. Contiguous substring match
        val substringIndex = lowerTarget.indexOf(normalizedQuery)
        if (substringIndex >= 0) {
            val wordBoundaryBonus = if (isWordBoundary(target, substringIndex)) 90 else 0
            return TextScore(
                score = 600 + baseBonus + wordBoundaryBonus - substringIndex * 4,
                matchedIndices = (substringIndex until substringIndex + normalizedQuery.length).toList(),
            )
        }

        // 5. Subsequence fuzzy match
        val subseq = matchSubsequence(target, lowerTarget, normalizedQuery) ?: return null
        return TextScore(
            score = subseq.score + baseBonus,
            matchedIndices = subseq.matchedIndices,
        )
    }

    private fun matchWordInitials(target: String, lowerTarget: String, query: String): List<Int>? {
        val boundaryIndices = mutableListOf<Int>()
        for (i in target.indices) {
            if (isWordBoundary(target, i) && target[i].isLetterOrDigit()) {
                boundaryIndices += i
            }
        }
        if (boundaryIndices.size < query.length) return null

        val matched = mutableListOf<Int>()
        var qIdx = 0
        for (bIdx in boundaryIndices) {
            if (lowerTarget[bIdx] == query[qIdx]) {
                matched += bIdx
                qIdx++
                if (qIdx == query.length) return matched
            }
        }
        return null
    }

    private fun matchSubsequence(target: String, lowerTarget: String, query: String): TextScore? {
        val indices = mutableListOf<Int>()
        var qIdx = 0
        for (tIdx in lowerTarget.indices) {
            if (lowerTarget[tIdx] == query[qIdx]) {
                indices += tIdx
                qIdx++
                if (qIdx == query.length) break
            }
        }
        if (qIdx < query.length) return null

        var score = 320
        var consecutiveRun = 0
        for (i in indices.indices) {
            val pos = indices[i]
            if (isWordBoundary(target, pos)) {
                score += 35
            }
            if (i > 0) {
                val gap = pos - indices[i - 1] - 1
                if (gap == 0) {
                    consecutiveRun++
                    score += 30 + consecutiveRun * 8
                } else {
                    consecutiveRun = 0
                    score -= (gap * 6).coerceAtMost(40)
                }
            }
        }
        // Prefer matches that start earlier and have shorter total span
        val span = indices.last() - indices.first() + 1
        score -= (indices.first() * 4).coerceAtMost(60)
        score -= ((span - query.length) * 3).coerceAtMost(60)

        return if (score > 120) TextScore(score, indices) else null
    }

    private fun isWordBoundary(text: String, index: Int): Boolean {
        if (index == 0) return true
        val prev = text[index - 1]
        val curr = text[index]
        if (!prev.isLetterOrDigit()) return true
        // CamelCase boundary: lowercase followed by uppercase (e.g., YouTube -> Y, T)
        return prev.isLowerCase() && curr.isUpperCase()
    }

    /**
     * Groups apps into alphabetical sections (`A`..`Z` and `#` for symbols/numbers).
     */
    fun sectionForLabel(label: String): Char {
        val first = label.trim().firstOrNull()?.uppercaseChar() ?: '#'
        return if (first in 'A'..'Z') first else '#'
    }
}
