package com.zenith.launcher.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.ComposeContentTestRule
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performKeyPress
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextInputSelection
import androidx.compose.ui.text.TextRange
import com.zenith.launcher.model.AppInfo
import com.zenith.launcher.model.DeviceStatus
import com.zenith.launcher.model.LauncherSettings
import com.zenith.launcher.model.ThemeMode
import com.zenith.launcher.ui.drawer.AppDrawerScreen
import com.zenith.launcher.ui.theme.ZenithTheme
import com.zenith.launcher.util.FuzzyMatchResult
import com.zenith.launcher.util.FuzzyMatcher
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w412dp-h915dp-420dpi")
class AppDrawerSearchTypingTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun sampleApp(id: String, label: String) = AppInfo(
        packageName = "com.zenith.test.$id",
        activityName = "com.zenith.test.$id.MainActivity",
        originalLabel = label,
    )

    private val apps = listOf(
        sampleApp("calculator", "Calculator"),
        sampleApp("calendar", "Calendar"),
        sampleApp("camera", "Camera"),
        sampleApp("messages", "Messages"),
    )

    private fun drawerState(
        query: String = "",
        results: List<FuzzyMatchResult> = apps.map { FuzzyMatchResult(it, 0) },
        activeOverlay: ActiveOverlay = ActiveOverlay.APP_DRAWER,
        externalRevision: Long = 0L,
    ) = LauncherUiState(
        settings = LauncherSettings(showRecentAppsInDrawer = false),
        visibleApps = apps,
        drawerResults = results,
        searchQuery = query,
        searchQueryExternalRevision = externalRevision,
        activeOverlay = activeOverlay,
        isLoadingApps = false,
    )

    private fun ComposeContentTestRule.setDrawer(
        state: () -> LauncherUiState,
        onQueryChange: (String) -> Unit = {},
        onSubmit: () -> Unit = {},
        onCompositionChange: (Boolean) -> Unit = {},
    ) {
        setContent {
            ZenithTheme(themeMode = ThemeMode.DARK, useDynamicColor = false) {
                AppDrawerScreen(
                    uiState = state(),
                    loadAppIcon = { null },
                    onSearchQueryChange = onQueryChange,
                    onLaunchTopMatch = onSubmit,
                    onAppClick = { _, _ -> },
                    onAppLongClick = {},
                    onWebSearch = {},
                    onPlayStoreSearch = {},
                    onCopySpotlightAnswer = {},
                    onClearFocusMode = {},
                    onVoiceSearchClick = {},
                    onOpenSettings = {},
                    onOpenAppSwitcher = {},
                    onDismiss = {},
                    onSearchCompositionChange = onCompositionChange,
                )
            }
        }
    }

    private fun typeEachCharacter(text: String) {
        text.forEach { ch ->
            composeRule.onNodeWithTag("drawer_search_field").performTextInput(ch.toString())
        }
    }

    @Test
    fun rapidTypingWithoutImmediateQueryEchoDoesNotDropOrReorderCharacters() {
        var state by mutableStateOf(drawerState())
        val emissions = mutableListOf<String>()
        composeRule.setDrawer(state = { state }, onQueryChange = { emissions += it })

        val typed = "calculator"
        typeEachCharacter(typed)

        val expected = (1..typed.length).map { typed.take(it) }
        assertEquals(expected, emissions)
        composeRule.onNodeWithTag("drawer_search_field").assertTextEquals(typed)

        composeRule.runOnIdle {
            state = state.copy(deviceStatus = DeviceStatus(batteryPercent = 41))
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("drawer_search_field").assertTextEquals(typed)
    }


    @Test
    fun typingAndDeletingBeforeParentEchoStillEmitsBlankReset() {
        var state by mutableStateOf(drawerState())
        val emissions = mutableListOf<String>()
        composeRule.setDrawer(state = { state }, onQueryChange = { emissions += it })
        val field = composeRule.onNodeWithTag("drawer_search_field")
        val down = KeyEvent(android.view.KeyEvent(android.view.KeyEvent.ACTION_DOWN, android.view.KeyEvent.KEYCODE_DEL))
        val up = KeyEvent(android.view.KeyEvent(android.view.KeyEvent.ACTION_UP, android.view.KeyEvent.KEYCODE_DEL))

        field.performTextInput("a")
        field.performKeyPress(down)
        field.performKeyPress(up)

        field.assertTextEquals("")
        assertEquals(listOf("a", ""), emissions)
    }

    @Test
    fun midStringInsertionAndBackspaceDoNotJumpCursorToEnd() {
        var state by mutableStateOf(drawerState())
        composeRule.setDrawer(state = { state })
        val field = composeRule.onNodeWithTag("drawer_search_field")

        typeEachCharacter("calc")
        field.performTextInputSelection(TextRange(2))
        field.performTextInput("X")
        field.assertTextEquals("caXlc")

        val down = KeyEvent(android.view.KeyEvent(android.view.KeyEvent.ACTION_DOWN, android.view.KeyEvent.KEYCODE_DEL))
        val up = KeyEvent(android.view.KeyEvent(android.view.KeyEvent.ACTION_UP, android.view.KeyEvent.KEYCODE_DEL))
        field.performKeyPress(down)
        field.performKeyPress(up)
        field.assertTextEquals("calc")

        field.performTextInputSelection(TextRange(2))
        field.performKeyPress(down)
        field.performKeyPress(up)
        field.assertTextEquals("clc")

        composeRule.runOnIdle {
            state = state.copy(deviceStatus = DeviceStatus(batteryPercent = 68))
        }
        composeRule.waitForIdle()
        field.assertTextEquals("clc")
    }

    @Test
    fun unrelatedUiStateEmissionPreservesCursorPositionForNextInsertion() {
        var state by mutableStateOf(drawerState())
        composeRule.setDrawer(state = { state })
        val field = composeRule.onNodeWithTag("drawer_search_field")

        typeEachCharacter("abcd")
        field.performTextInputSelection(TextRange(1))
        composeRule.runOnIdle {
            state = state.copy(deviceStatus = DeviceStatus(batteryPercent = 17))
        }
        composeRule.waitForIdle()
        field.performTextInput("Z")
        field.assertTextEquals("aZbcd")
    }

    @Test
    fun clearSearchResetsTextAndAllowsImmediateRetyping() {
        var state by mutableStateOf(drawerState())
        val emissions = mutableListOf<String>()
        composeRule.setDrawer(
            state = { state },
            onQueryChange = {
                emissions += it
                state = state.copy(searchQuery = it, drawerResults = FuzzyMatcher.filterAndRank(apps, it))
            },
        )
        val field = composeRule.onNodeWithTag("drawer_search_field")

        typeEachCharacter("abc")
        composeRule.onNodeWithContentDescription("Clear search").performClick()
        composeRule.waitForIdle()
        field.assertTextEquals("")

        typeEachCharacter("xyz")
        field.assertTextEquals("xyz")
        assertEquals("xyz", emissions.last())
    }

    @Test
    fun externalVoiceQueryRevisionReplacesTextWithoutPreventingFurtherTyping() {
        var state by mutableStateOf(drawerState())
        composeRule.setDrawer(state = { state })
        val field = composeRule.onNodeWithTag("drawer_search_field")

        typeEachCharacter("abc")
        composeRule.runOnIdle {
            state = state.copy(
                searchQuery = "open calendar",
                searchQueryExternalRevision = 7L,
                drawerResults = FuzzyMatcher.filterAndRank(apps, "open calendar"),
            )
        }
        composeRule.waitForIdle()
        field.assertTextEquals("open calendar")

        field.performTextInput("!")
        field.assertTextEquals("open calendar!")
    }

    @Test
    fun leavingAndReopeningDrawerResetsStaleLocalText() {
        var state by mutableStateOf(drawerState())
        composeRule.setDrawer(state = { state })
        val field = composeRule.onNodeWithTag("drawer_search_field")

        typeEachCharacter("abc")
        field.assertTextEquals("abc")
        composeRule.runOnIdle {
            state = state.copy(activeOverlay = ActiveOverlay.HOME, searchQuery = "")
        }
        composeRule.waitForIdle()
        composeRule.runOnIdle {
            state = state.copy(activeOverlay = ActiveOverlay.APP_DRAWER)
        }
        composeRule.waitForIdle()
        field.assertTextEquals("")
    }


    @Test
    fun closeAndReopenInSameFrameStillClearsThroughExternalRevision() {
        var state by mutableStateOf(drawerState())
        composeRule.setDrawer(state = { state })
        val field = composeRule.onNodeWithTag("drawer_search_field")

        typeEachCharacter("abc")
        composeRule.runOnIdle {
            state = state.copy(activeOverlay = ActiveOverlay.HOME, searchQuery = "", searchQueryExternalRevision = 1L)
            state = state.copy(activeOverlay = ActiveOverlay.APP_DRAWER)
        }
        composeRule.waitForIdle()

        field.assertTextEquals("")
    }

    @Test
    fun imeGoSubmitsTopMatchAfterInteractiveFiltering() {
        var state by mutableStateOf(drawerState())
        var submitCount = 0
        val compositionEvents = mutableListOf<Boolean>()
        composeRule.setDrawer(
            state = { state },
            onQueryChange = { query ->
                state = state.copy(
                    searchQuery = query,
                    drawerResults = FuzzyMatcher.filterAndRank(apps, query),
                )
            },
            onSubmit = { submitCount++ },
            onCompositionChange = { compositionEvents += it },
        )

        typeEachCharacter("calc")
        composeRule.onNodeWithTag("drawer_search_field").performImeAction()
        composeRule.waitForIdle()

        assertEquals(1, submitCount)
        composeRule.onNodeWithTag("drawer_search_field").assertTextEquals("calc")
        assertEquals(emptyList<Boolean>(), compositionEvents.filter { it })
    }
}
