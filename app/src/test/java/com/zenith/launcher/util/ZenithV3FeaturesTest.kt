package com.zenith.launcher.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class ZenithV3FeaturesTest {

    @Test
    fun mediaTitleFallsBackCleanlyWhenPlayersOmitPrimaryTitle() {
        assertEquals(
            "Blinding Lights",
            ZenithUxMath.resolveMediaTitle("Blinding Lights", "Ignored", "com.spotify.music"),
        )
        assertEquals(
            "Interstellar Trailer",
            ZenithUxMath.resolveMediaTitle("", "Interstellar Trailer", "com.google.android.youtube"),
        )
        assertEquals(
            "Spotify",
            ZenithUxMath.resolveMediaTitle(null, "   ", "com.spotify.music"),
        )
        assertEquals(
            "Playing audio",
            ZenithUxMath.resolveMediaTitle(null, null, null),
        )
    }

    @Test
    fun playbackProgressComputesAndClampsAccurately() {
        assertEquals(0f, ZenithUxMath.computePlaybackProgress(0L, 0L, 0L, 1000L, true), 0.0001f)
        assertEquals(
            0.5f,
            ZenithUxMath.computePlaybackProgress(positionMs = 40_000L, durationMs = 100_000L, updatedAtMs = 10_000L, nowMs = 20_000L, isPlaying = true),
            0.001f,
        )
        // Paused track must NOT advance with wall clock
        assertEquals(
            0.4f,
            ZenithUxMath.computePlaybackProgress(positionMs = 40_000L, durationMs = 100_000L, updatedAtMs = 10_000L, nowMs = 50_000L, isPlaying = false),
            0.001f,
        )
        // Overrun clamps cleanly to 1.0f
        assertEquals(
            1.0f,
            ZenithUxMath.computePlaybackProgress(positionMs = 95_000L, durationMs = 100_000L, updatedAtMs = 10_000L, nowMs = 90_000L, isPlaying = true),
            0.0001f,
        )
    }

    @Test
    fun prominentNiagaraWaveKeepsCenterAndPushesNeighborsFurtherOut() {
        val centerScale = ZenithUxMath.prominentWaveScale(distance = 0f, isCenter = true)
        val neighborScale = ZenithUxMath.prominentWaveScale(distance = 1f, isCenter = false)
        assertTrue("Center letter should be prominently larger", centerScale > neighborScale && centerScale >= 2.0f)

        val centerShift = ZenithUxMath.prominentWaveShiftPx(distance = 0f, maxShiftPx = 100f, isCenter = true)
        val neighborShift = ZenithUxMath.prominentWaveShiftPx(distance = 1f, maxShiftPx = 100f, isCenter = false)
        val farShift = ZenithUxMath.prominentWaveShiftPx(distance = 5f, maxShiftPx = 100f, isCenter = false)
        // Neighbors must sweep dramatically further left than the centered active letter!
        assertTrue("Neighbor shift ($neighborShift) should extend further out than center ($centerShift)", neighborShift < centerShift)
        assertTrue("Wave should decay cleanly at distance", abs(farShift) < abs(neighborShift))
    }

    @Test
    fun oledBurnInShiftStaysStrictlyBoundedAndMovesAcrossSteps() {
        val shifts = (0 until 16).map { ZenithUxMath.oledBurnInShiftDp(it, maxOffsetDp = 10f) }
        shifts.forEach { (dx, dy) ->
            assertTrue("dx=$dx out of bounds", abs(dx) <= 10.01f)
            assertTrue("dy=$dy out of bounds", abs(dy) <= 7.51f)
        }
        assertTrue("Pixel shift must vary across steps to protect OLED pixels", shifts.distinct().size > 8)
    }
}
