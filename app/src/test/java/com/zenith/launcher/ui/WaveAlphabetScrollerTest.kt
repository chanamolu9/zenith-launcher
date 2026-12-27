package com.zenith.launcher.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import com.zenith.launcher.ui.drawer.WaveAlphabetScroller
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w400dp-h800dp")
class WaveAlphabetScrollerTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val letters = ('A'..'Z').toList()
    private var active by mutableIntStateOf(-1)
    private var railHeight by mutableStateOf(280.dp)

    private fun setRail() = composeRule.setContent {
        Box(Modifier.width(300.dp).height(railHeight)) {
            WaveAlphabetScroller(
                sections = letters,
                activeIndex = active,
                onSelectIndex = { active = it },
                onRelease = { active = -1 },
                modifier = Modifier.testTag("rail"),
            )
        }
    }

    private fun top(letter: Char) =
        composeRule.onNodeWithText(letter.toString(), useUnmergedTree = true).getUnclippedBoundsInRoot().top.value

    @Test
    fun lettersKeepTheirSlotsThroughScrubAndRelease() {
        setRail()
        val resting = listOf('A', 'H', 'Z').associateWith { top(it) }
        val rail = composeRule.onNodeWithTag("rail")
        rail.performTouchInput { down(Offset(centerX, height * 0.5f)) }
        composeRule.waitForIdle()
        assertTrue("middle of the rail selects M or N", active in 12..13)
        resting.forEach { (letter, y) -> assertEquals("$letter while scrubbing", y, top(letter), 6f) }
        rail.performTouchInput { up() }
        composeRule.waitForIdle()
        assertEquals(-1, active)
        resting.forEach { (letter, y) -> assertEquals("$letter after release", y, top(letter), 0.5f) }
    }

    @Test
    fun touchingALetterSelectsThatLetter() {
        setRail()
        for (index in letters.indices) {
            composeRule.onNodeWithTag("rail").performTouchInput {
                down(Offset(centerX, height * (index + 0.5f) / letters.size))
            }
            composeRule.waitForIdle()
            assertEquals(index, active)
            composeRule.onNodeWithTag("rail").performTouchInput { up() }
        }
    }
}
