package com.zenith.launcher.util

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin

/**
 * Pure-Kotlin helpers backing Zenith v3 UX upgrades so media fallback logic,
 * prominent Niagara wave displacement math, and OLED burn-in pixel shifting are
 * deterministic and fully unit-tested.
 */
object ZenithUxMath {

    /**
     * Resolves a human-readable track title from MediaMetadata keys, falling back cleanly
     * when players omit METADATA_KEY_TITLE (e.g., YouTube/Chrome/ads/podcasts).
     */
    fun resolveMediaTitle(
        title: String?,
        displayTitle: String?,
        packageName: String?,
    ): String {
        val primary = title?.trim().orEmpty()
        if (primary.isNotEmpty()) return primary
        val fallback = displayTitle?.trim().orEmpty()
        if (fallback.isNotEmpty()) return fallback
        val segments = packageName
            ?.split('.')
            ?.map { it.trim() }
            ?.filter { it.isNotEmpty() }
            .orEmpty()
        val generic = setOf("com", "org", "net", "io", "app", "android", "google", "music", "mobile", "client")
        val meaningful = segments.lastOrNull { it.lowercase() !in generic } ?: segments.lastOrNull().orEmpty()
        return if (meaningful.isNotEmpty()) {
            meaningful.replaceFirstChar { it.uppercaseChar() }
        } else {
            "Playing audio"
        }
    }

    /** Computes normalized playback progress (0f..1f) safely from elapsed position. */
    fun computePlaybackProgress(
        positionMs: Long,
        durationMs: Long,
        updatedAtMs: Long,
        nowMs: Long,
        isPlaying: Boolean,
    ): Float {
        if (durationMs <= 0L) return 0f
        val elapsed = if (isPlaying && updatedAtMs > 0L && nowMs > updatedAtMs) {
            (nowMs - updatedAtMs).coerceAtMost(durationMs)
        } else {
            0L
        }
        return ((positionMs.coerceAtLeast(0L) + elapsed).toFloat() / durationMs.toFloat())
            .coerceIn(0f, 1f)
    }

    /**
     * Prominent Niagara-style Gaussian wave displacement:
     * keeps the touched letter centered inside the thumb's focal arc while pushing
     * neighboring letters dramatically further left so the wave silhouette pops clearly.
     */
    fun prominentWaveFactor(distance: Float): Float {
        if (distance < 0f) return 0f
        return exp(-(distance * distance) / 5.2f)
    }

    fun prominentWaveScale(distance: Float, isCenter: Boolean): Float {
        val wave = prominentWaveFactor(distance)
        return if (isCenter) 2.05f else 1f + wave * 0.72f
    }

    fun prominentWaveShiftPx(distance: Float, maxShiftPx: Float = 96f, isCenter: Boolean = false): Float {
        if (isCenter) return -maxShiftPx * 0.30f
        val wave = prominentWaveFactor(distance)
        // Push flanking letters further outward than the centered active letter
        return -wave * maxShiftPx
    }

    /**
     * Gentle Lissajous pixel-shift offset (in dp) for OLED Always-On / Charging StandBy
     * displays so clock & ring pixels never burn in during overnight charging.
     */
    fun oledBurnInShiftDp(stepIndex: Int, maxOffsetDp: Float = 10f): Pair<Float, Float> {
        val t = stepIndex * (2.0 * PI / 16.0)
        val dx = (sin(t) * maxOffsetDp).toFloat()
        val dy = (cos(t * 0.5) * (maxOffsetDp * 0.75f)).toFloat()
        return dx to dy
    }
}
