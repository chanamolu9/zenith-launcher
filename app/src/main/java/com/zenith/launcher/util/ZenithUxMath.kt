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
     * True Niagara-style Gaussian wave arc:
     * the letter directly under the thumb is the outermost peak (farthest left & largest),
     * while flanking letters smoothly taper back along a wide bell curve so the thumb
     * never obscures the active letter.
     */
    fun prominentWaveFactor(distance: Float): Float {
        if (distance < 0f) return 0f
        return exp(-(distance * distance) / 6.5f)
    }

    fun prominentWaveScale(distance: Float, isCenter: Boolean): Float {
        val wave = prominentWaveFactor(distance)
        return if (isCenter) 2.15f else 1f + wave * 0.85f
    }

    fun prominentWaveShiftPx(distance: Float, maxShiftPx: Float = 180f, isCenter: Boolean = false): Float {
        val wave = if (isCenter) 1f else prominentWaveFactor(distance)
        return -wave * maxShiftPx
    }

    /** Dynamic font size (sp) so alphabet labels never overlap vertically when the keyboard is open. */
    fun niagaraLetterFontSp(availableHeightDp: Float, sectionCount: Int): Float {
        if (sectionCount <= 0) return 11.5f
        val perLetterDp = availableHeightDp / sectionCount.toFloat()
        return when {
            perLetterDp < 9.5f -> 7.5f
            perLetterDp < 12f -> 8.5f
            perLetterDp < 15f -> 9.5f
            perLetterDp < 18f -> 10.5f
            else -> 11.5f
        }
    }

    /**
     * Stride for visually displaying alphabet labels when compressed by the keyboard.
     * Touch dragging always maps continuously across the FULL `sections` list.
     */
    fun niagaraDisplayStep(availableHeightDp: Float, sectionCount: Int): Int {
        if (sectionCount <= 0 || availableHeightDp <= 0f) return 1
        val minSlotDp = 11.5f
        val maxVisible = (availableHeightDp / minSlotDp).toInt().coerceAtLeast(6)
        if (sectionCount <= maxVisible) return 1
        return ((sectionCount + maxVisible - 1) / maxVisible).coerceAtLeast(2)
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
