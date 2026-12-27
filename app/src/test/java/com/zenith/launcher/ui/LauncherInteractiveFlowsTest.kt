package com.zenith.launcher.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.ComposeContentTestRule
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.unit.dp
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import com.zenith.launcher.assistant.ConversationAssistantDialog
import com.zenith.launcher.shouldClearKeyboardFocus
import com.zenith.launcher.assistant.MockMessageAssistantEngine
import com.zenith.launcher.assistant.ReplyTone
import com.zenith.launcher.assistant.SharedAssistantContext
import com.zenith.launcher.data.AppUpdateStatus
import com.zenith.launcher.data.SettingsRepository
import com.zenith.launcher.model.AppInfo
import com.zenith.launcher.model.FolderStyle
import com.zenith.launcher.model.LauncherSettings
import com.zenith.launcher.model.QuickNote
import com.zenith.launcher.model.ThemeMode
import com.zenith.launcher.ui.drawer.AppDrawerScreen
import com.zenith.launcher.ui.home.FolderSetupWizard
import com.zenith.launcher.ui.home.QuickNotesHomeCard
import com.zenith.launcher.ui.notes.QuickNotesScreen
import com.zenith.launcher.ui.settings.SettingsHubContent
import com.zenith.launcher.ui.settings.SettingsSubmenu
import com.zenith.launcher.ui.theme.ZenithTheme
import com.zenith.launcher.util.FuzzyMatchResult
import com.zenith.launcher.util.FuzzyMatcher
import com.zenith.launcher.util.SpotlightEngine
import java.io.File
import java.util.UUID
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w412dp-h915dp-420dpi")
class LauncherInteractiveFlowsTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun sampleApp(id: String, label: String) = AppInfo(
        packageName = "com.zenith.flow.$id",
        activityName = "com.zenith.flow.$id.MainActivity",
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
    ) = LauncherUiState(
        settings = LauncherSettings(showRecentAppsInDrawer = false),
        visibleApps = apps,
        drawerResults = results,
        searchQuery = query,
        spotlightAnswer = SpotlightEngine.evaluate(query),
        spotlightNotes = emptyList(),
        spotlightSettings = SpotlightEngine.searchSettings(query),
        activeOverlay = ActiveOverlay.APP_DRAWER,
        isLoadingApps = false,
    )

    private fun ComposeContentTestRule.setDrawer(
        state: () -> LauncherUiState,
        onQueryChange: (String) -> Unit = {},
        onAppClick: (AppInfo) -> Unit = {},
        onWebSearch: (String) -> Unit = {},
        onDismiss: () -> Unit = {},
    ) {
        setContent {
            ZenithTheme(themeMode = ThemeMode.DARK, useDynamicColor = false) {
                AppDrawerScreen(
                    uiState = state(),
                    loadAppIcon = { null },
                    onSearchQueryChange = onQueryChange,
                    onLaunchTopMatch = {},
                    onAppClick = { app, _ -> onAppClick(app) },
                    onAppLongClick = {},
                    onWebSearch = onWebSearch,
                    onPlayStoreSearch = {},
                    onCopySpotlightAnswer = {},
                    onClearFocusMode = {},
                    onVoiceSearchClick = {},
                    onOpenSettings = {},
                    onOpenAppSwitcher = {},
                    onDismiss = onDismiss,
                )
            }
        }
    }

    private fun SemanticsNodeInteraction.assertEditableTextEquals(expected: String) {
        val config = fetchSemanticsNode().config
        val editable = if (config.contains(SemanticsProperties.EditableText)) {
            config[SemanticsProperties.EditableText]
        } else {
            null
        }
        assertEquals(expected, editable?.text)
    }

    private fun clickSemanticText(label: String) {
        composeRule.onNode(hasText(label) and hasClickAction()).performSemanticsAction(SemanticsActions.OnClick)
        composeRule.waitForIdle()
    }

    private fun typeEachCharacter(tag: String, text: String) {
        text.forEach { ch ->
            composeRule.onNodeWithTag(tag).performTextInput(ch.toString())
        }
    }

    @Test
    fun homeDrawerQuickNotesAndSettingsTransitionsRemainInteractive() {
        var overlay by mutableStateOf(ActiveOverlay.HOME)
        var drawerUiState by mutableStateOf(drawerState())
        var settingsQuery by mutableStateOf("")
        var notes by mutableStateOf(emptyList<QuickNote>())
        var openedSubmenu: SettingsSubmenu? = null

        composeRule.setContent {
            ZenithTheme(themeMode = ThemeMode.DARK, useDynamicColor = false) {
                when (overlay) {
                    ActiveOverlay.HOME -> Column {
                        Text("Zenith Home")
                        TextButton(onClick = { overlay = ActiveOverlay.APP_DRAWER }) { Text("Open drawer") }
                        TextButton(onClick = { overlay = ActiveOverlay.QUICK_NOTES }) { Text("Open notes") }
                        TextButton(onClick = { overlay = ActiveOverlay.SETTINGS }) { Text("Open settings") }
                    }
                    ActiveOverlay.APP_DRAWER -> AppDrawerScreen(
                        uiState = drawerUiState,
                        loadAppIcon = { null },
                        onSearchQueryChange = { query ->
                            drawerUiState = drawerUiState.copy(
                                searchQuery = query,
                                drawerResults = FuzzyMatcher.filterAndRank(apps, query),
                                spotlightAnswer = SpotlightEngine.evaluate(query),
                                spotlightSettings = SpotlightEngine.searchSettings(query),
                            )
                        },
                        onLaunchTopMatch = {},
                        onAppClick = { _, _ -> },
                        onAppLongClick = {},
                        onWebSearch = {},
                        onPlayStoreSearch = {},
                        onCopySpotlightAnswer = {},
                        onClearFocusMode = {},
                        onVoiceSearchClick = {},
                        onOpenSettings = {},
                        onOpenAppSwitcher = {},
                        onDismiss = { overlay = ActiveOverlay.HOME },
                    )
                    ActiveOverlay.QUICK_NOTES -> QuickNotesScreen(
                        notes = notes,
                        liquidGlassEnabled = true,
                        use24HourClock = false,
                        onAddNote = { text ->
                            notes = notes + QuickNote(id = "n${notes.size + 1}", text = text)
                        },
                        onToggleNote = {},
                        onEditNote = { _, _ -> },
                        onTogglePinNote = {},
                        onDeleteNote = {},
                        onClearCompleted = {},
                        onRestoreNotes = {},
                        onVoiceNoteClick = {},
                        onBack = { overlay = ActiveOverlay.HOME },
                    )
                    ActiveOverlay.SETTINGS -> SettingsHubContent(
                        uiState = LauncherUiState(isLoadingApps = false),
                        updateStatus = AppUpdateStatus.Idle,
                        searchQuery = settingsQuery,
                        onSearchQueryChange = { settingsQuery = it },
                        onOpenDefaultLauncher = {},
                        onOpenSubmenu = { openedSubmenu = it },
                    )
                    else -> Text("Unsupported test overlay")
                }
            }
        }

        composeRule.onNodeWithText("Open drawer").performClick()
        typeEachCharacter("drawer_search_field", "calc")
        composeRule.onNodeWithTag("drawer_search_field").assertTextEquals("calc")
        composeRule.onNodeWithContentDescription("Back to home").performClick()
        composeRule.onNodeWithText("Zenith Home").assertIsDisplayed()

        composeRule.onNodeWithText("Open notes").performClick()
        typeEachCharacter("quick_note_draft_field", "remember water")
        composeRule.onNodeWithTag("quick_note_draft_field").assertTextEquals("remember water")
        composeRule.onNodeWithContentDescription("Back").performClick()
        composeRule.onNodeWithText("Zenith Home").assertIsDisplayed()

        composeRule.onNodeWithText("Open settings").performClick()
        typeEachCharacter("settings_search_field", "hydration")
        composeRule.onNodeWithText("Health & Hydration").assertIsDisplayed()
        composeRule.onNodeWithText("Health & Hydration").performClick()
        assertEquals(SettingsSubmenu.HYDRATION_HEALTH, openedSubmenu)
        composeRule.onNodeWithContentDescription("Clear search").performClick()
        composeRule.onNodeWithTag("settings_search_field").assertTextEquals("")
        typeEachCharacter("settings_search_field", "gestures")
        composeRule.onNodeWithText("Gestures & System").assertIsDisplayed()
    }

    @Test
    fun drawerTypingFiltersAppsAndClickingResultLaunchesIt() {
        var state by mutableStateOf(drawerState())
        var launched: AppInfo? = null
        composeRule.setDrawer(
            state = { state },
            onQueryChange = { query ->
                state = state.copy(
                    searchQuery = query,
                    drawerResults = FuzzyMatcher.filterAndRank(apps, query),
                    spotlightAnswer = SpotlightEngine.evaluate(query),
                    spotlightSettings = SpotlightEngine.searchSettings(query),
                )
            },
            onAppClick = { launched = it },
        )

        typeEachCharacter("drawer_search_field", "calc")
        composeRule.onNodeWithText("Calculator").assertIsDisplayed()
        composeRule.onNodeWithText("Calculator").performClick()
        assertEquals("com.zenith.flow.calculator", launched?.packageName)
    }

    @Test
    fun drawerShowsMathAnswerAndWebFallbackForInteractiveQueries() {
        var state by mutableStateOf(drawerState())
        var webQuery: String? = null
        composeRule.setDrawer(
            state = { state },
            onQueryChange = { query ->
                state = state.copy(
                    searchQuery = query,
                    drawerResults = FuzzyMatcher.filterAndRank(apps, query),
                    spotlightAnswer = SpotlightEngine.evaluate(query),
                    spotlightSettings = SpotlightEngine.searchSettings(query),
                )
            },
            onWebSearch = { webQuery = it },
        )

        typeEachCharacter("drawer_search_field", "2+2")
        composeRule.onNodeWithText("= 4").assertIsDisplayed()

        composeRule.onNodeWithTag("drawer_search_field").performTextReplacement("no-such-app")
        composeRule.onNodeWithText("Search web for \"no-such-app\"").assertIsDisplayed()
        composeRule.onNodeWithText("Search web for \"no-such-app\"").performClick()
        assertEquals("no-such-app", webQuery)
    }

    @Test
    fun quickNotesDoneEditDeleteAndUndoFlowStaysInteractive() {
        var notes by mutableStateOf(emptyList<QuickNote>())
        composeRule.setContent {
            ZenithTheme(themeMode = ThemeMode.DARK, useDynamicColor = false) {
                QuickNotesScreen(
                    notes = notes,
                    liquidGlassEnabled = true,
                    use24HourClock = false,
                    onAddNote = { text ->
                        notes = notes + QuickNote(id = "note-${notes.size + 1}", text = text)
                    },
                    onToggleNote = {},
                    onEditNote = { id, text ->
                        notes = notes.map { if (it.id == id) it.copy(text = text) else it }
                    },
                    onTogglePinNote = {},
                    onDeleteNote = { id ->
                        notes = notes.filterNot { it.id == id }
                    },
                    onClearCompleted = {},
                    onRestoreNotes = { restored ->
                        val existingIds = notes.mapTo(mutableSetOf()) { it.id }
                        notes = notes + restored.filter { existingIds.add(it.id) }
                    },
                    onVoiceNoteClick = {},
                    onBack = {},
                )
            }
        }

        typeEachCharacter("quick_note_draft_field", "buy milk")
        composeRule.onNodeWithTag("quick_note_draft_field").performImeAction()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("quick_note_draft_field").assertTextEquals("")
        composeRule.onNodeWithText("buy milk").assertIsDisplayed()

        composeRule.onNodeWithText("buy milk").performClick()
        composeRule.onNodeWithTag("quick_note_edit_field").performTextReplacement("buy oat milk")
        composeRule.onNodeWithText("Save").performClick()
        composeRule.onNodeWithText("buy oat milk").assertIsDisplayed()

        composeRule.onNodeWithContentDescription("Delete note").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("buy oat milk").assertDoesNotExist()
        composeRule.onNodeWithText("Undo").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("buy oat milk").assertIsDisplayed()
    }

    @Test
    fun quickNotesCompletedArchiveHidesRestoresAndKeepsExplicitActions() {
        val active = QuickNote(id = "active-milk", text = "active archive milk", createdAtMillis = 100L)
        val done = QuickNote(id = "done-eggs", text = "done archive eggs", completed = true, createdAtMillis = 200L)
        var notes by mutableStateOf(listOf(active, done))
        composeRule.setContent {
            ZenithTheme(themeMode = ThemeMode.DARK, useDynamicColor = false) {
                QuickNotesScreen(
                    notes = notes,
                    liquidGlassEnabled = true,
                    use24HourClock = false,
                    onAddNote = {},
                    onToggleNote = { id ->
                        notes = notes.map { if (it.id == id) it.copy(completed = !it.completed) else it }
                    },
                    onEditNote = { _, _ -> },
                    onTogglePinNote = {},
                    onDeleteNote = {},
                    onClearCompleted = {},
                    onRestoreNotes = {},
                    onVoiceNoteClick = {},
                    onBack = {},
                )
            }
        }

        composeRule.onNodeWithText(active.text).assertIsDisplayed()
        composeRule.onNodeWithText(done.text).assertDoesNotExist()

        composeRule.onNodeWithContentDescription("Mark ${active.text} complete").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText(active.text).assertDoesNotExist()
        assertTrue(notes.first { it.id == active.id }.completed)

        composeRule.onNodeWithText("Completed (2)").performClick()
        composeRule.mainClock.advanceTimeBy(300L)
        composeRule.waitForIdle()
        composeRule.onNodeWithText(active.text).assertIsDisplayed()
        composeRule.onNodeWithText(done.text).assertIsDisplayed()

        composeRule.onNodeWithContentDescription("Mark ${active.text} incomplete").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText(active.text).assertDoesNotExist()

        composeRule.onNodeWithText("Active notes").performClick()
        composeRule.mainClock.advanceTimeBy(300L)
        composeRule.waitForIdle()
        composeRule.onNodeWithText(active.text).assertIsDisplayed()
        composeRule.onNodeWithText(done.text).assertDoesNotExist()
    }

    @Test
    fun quickNotesSwipeCompletesOnceButPartialSwipeDoesNot() {
        val note = QuickNote(id = "swipe-note", text = "swipe archive milk", createdAtMillis = 100L)
        var notes by mutableStateOf(listOf(note))
        var toggleCount = 0
        composeRule.setContent {
            ZenithTheme(themeMode = ThemeMode.DARK, useDynamicColor = false) {
                QuickNotesScreen(
                    notes = notes,
                    liquidGlassEnabled = true,
                    use24HourClock = false,
                    onAddNote = {},
                    onToggleNote = { id ->
                        toggleCount++
                        notes = notes.map { if (it.id == id) it.copy(completed = !it.completed) else it }
                    },
                    onEditNote = { _, _ -> },
                    onTogglePinNote = {},
                    onDeleteNote = {},
                    onClearCompleted = {},
                    onRestoreNotes = {},
                    onVoiceNoteClick = {},
                    onBack = {},
                )
            }
        }

        composeRule.onNodeWithTag("quick_note_swipe_${note.id}").performTouchInput {
            down(centerRight)
            moveTo(Offset(centerRight.x - width * 0.05f, centerY), delayMillis = 2000L)
            up()
        }
        composeRule.mainClock.advanceTimeBy(500L)
        composeRule.waitForIdle()
        assertEquals(0, toggleCount)
        composeRule.onNodeWithText(note.text).assertIsDisplayed()

        composeRule.onNodeWithTag("quick_note_swipe_${note.id}").performTouchInput { swipeLeft() }
        composeRule.mainClock.advanceTimeBy(1000L)
        composeRule.waitForIdle()
        assertEquals(1, toggleCount)
        assertTrue(notes.first { it.id == note.id }.completed)
        composeRule.onNodeWithText(note.text).assertDoesNotExist()
    }

    @OptIn(ExperimentalFoundationApi::class)
    @Test
    fun homeQuickNotesPreviewHidesCompletedAndSwipeTogglesOnce() {
        val active = QuickNote(id = "home-active", text = "home active milk", createdAtMillis = 100L)
        val done = QuickNote(id = "home-done", text = "home done milk", completed = true, createdAtMillis = 200L)
        var notes by mutableStateOf(listOf(active, done))
        var toggleCount = 0
        composeRule.setContent {
            ZenithTheme(themeMode = ThemeMode.DARK, useDynamicColor = false) {
                val pagerState = rememberPagerState { 2 }
                HorizontalPager(state = pagerState) { page ->
                    if (page == 0) {
                        Column {
                            QuickNotesHomeCard(
                                notes = notes,
                                liquidGlassEnabled = true,
                                onToggleNote = { id ->
                                    toggleCount++
                                    notes = notes.map { if (it.id == id) it.copy(completed = !it.completed) else it }
                                },
                                onOpenNotes = {},
                            )
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(100.dp)
                                    .testTag("home_page_swipe_target"),
                            )
                        }
                    } else {
                        Text("Next home page")
                    }
                }
            }
        }

        composeRule.onNodeWithText(active.text).assertIsDisplayed()
        composeRule.onNodeWithText(done.text).assertDoesNotExist()
        composeRule.onNodeWithTag("home_quick_note_swipe_${active.id}", useUnmergedTree = true)
            .performTouchInput { swipeLeft() }
        composeRule.mainClock.advanceTimeBy(1000L)
        composeRule.waitForIdle()
        assertEquals(1, toggleCount)
        assertTrue(notes.first { it.id == active.id }.completed)
        composeRule.onNodeWithText(active.text).assertDoesNotExist()
        composeRule.onNodeWithText("Next home page").assertDoesNotExist()

        composeRule.onNodeWithTag("home_page_swipe_target").performTouchInput { swipeLeft() }
        composeRule.mainClock.advanceTimeBy(1000L)
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Next home page").assertIsDisplayed()
    }

    @Test
    fun quickNoteRestoreMergesPendingAdditionsAndEdits() = runTest {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val dir = File(System.getProperty("java.io.tmpdir"), "zenith-notes-${UUID.randomUUID()}")
        try {
            val dataStore = PreferenceDataStoreFactory.create(scope = scope) {
                File(dir, "settings.preferences_pb")
            }
            val repository = SettingsRepository(dataStore)
            repository.addQuickNote("deleted undo milk")
            repository.addQuickNote("edited undo milk")
            val seeded = repository.settingsFlow.first().quickNotes
            val deleted = seeded.first { it.text == "deleted undo milk" }
            val edited = seeded.first { it.text == "edited undo milk" }

            repository.deleteQuickNote(deleted.id)
            repository.updateQuickNoteText(edited.id, "edited undo oat milk")
            repository.addQuickNote("new pending milk")
            repository.restoreQuickNotes(listOf(deleted))

            val merged = repository.settingsFlow.first().quickNotes
            assertTrue(merged.any { it.id == deleted.id })
            assertTrue(merged.any { it.id == edited.id && it.text == "edited undo oat milk" })
            assertTrue(merged.any { it.text == "new pending milk" })
        } finally {
            scope.cancel()
            dir.deleteRecursively()
        }
    }

    @Test
    fun folderWizardAcceptsTypedNameAndCompletesThreeStepSave() {
        var savedName: String? = null
        var savedKeys: List<String> = emptyList()
        var savedStyle: FolderStyle? = null
        composeRule.setContent {
            ZenithTheme(themeMode = ThemeMode.DARK, useDynamicColor = false) {
                FolderSetupWizard(
                    title = "Create Folder",
                    initialName = "",
                    initialSelectedKeys = apps.take(2).map { it.componentKey },
                    initialOnHomePage = true,
                    allVisibleApps = apps,
                    loadAppIcon = { null },
                    onSave = { name, keys, _, appearance ->
                        savedName = name
                        savedKeys = keys
                        savedStyle = appearance.style
                    },
                    onDismiss = {},
                )
            }
        }

        typeEachCharacter("folder_wizard_name_field", "Essentials")
        composeRule.onNodeWithTag("folder_wizard_name_field").assertEditableTextEquals("Essentials")
        clickSemanticText("Next")
        composeRule.mainClock.advanceTimeBy(500L)
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Compact 2×2").performClick()
        clickSemanticText("Next")
        composeRule.mainClock.advanceTimeBy(500L)
        composeRule.waitForIdle()
        clickSemanticText("Create (2)")

        assertEquals("Essentials", savedName)
        assertEquals(apps.take(2).map { it.componentKey }, savedKeys)
        assertEquals(FolderStyle.COMPACT_2X2, savedStyle)
    }

    @Test
    fun conversationAssistantCorrectsBirthdayPhraseAndAppliesFix() {
        composeRule.setContent {
            ZenithTheme(themeMode = ThemeMode.DARK, useDynamicColor = false) {
                ConversationAssistantDialog(
                    initialContext = SharedAssistantContext(sourceLabel = "Test chat"),
                    defaultTone = ReplyTone.FRIENDLY_CASUAL,
                    engine = MockMessageAssistantEngine(),
                    liquidGlassEnabled = true,
                    onDismiss = {},
                )
            }
        }

        composeRule.onNodeWithTag("assistant_draft_field").performTextInput("many many happy wishes")
        composeRule.mainClock.advanceTimeBy(450L)
        composeRule.waitForIdle()
        composeRule.onNodeWithText("NATURAL PHRASING & GRAMMAR").assertIsDisplayed()
        composeRule.onAllNodesWithText("Use in draft")[0].performClick()
        composeRule.onNodeWithTag("assistant_draft_field").assertEditableTextEquals("Happy birthday!")
    }

    @Test
    fun keyboardFocusGuardClearsOnlyForRealSurfaceChangesModalsOrWindowLoss() {
        assertFalse(
            shouldClearKeyboardFocus(
                previousOverlay = ActiveOverlay.HOME,
                currentOverlay = ActiveOverlay.SETTINGS,
                previousModalKey = null,
                currentModalKey = null,
                isWindowFocused = true,
            ),
        )
        assertFalse(
            shouldClearKeyboardFocus(
                previousOverlay = ActiveOverlay.SETTINGS,
                currentOverlay = ActiveOverlay.SETTINGS,
                previousModalKey = "dialog",
                currentModalKey = "dialog",
                isWindowFocused = true,
            ),
        )
        assertTrue(
            shouldClearKeyboardFocus(
                previousOverlay = ActiveOverlay.APP_DRAWER,
                currentOverlay = ActiveOverlay.HOME,
                previousModalKey = null,
                currentModalKey = null,
                isWindowFocused = true,
            ),
        )
        assertTrue(
            shouldClearKeyboardFocus(
                previousOverlay = ActiveOverlay.SETTINGS,
                currentOverlay = ActiveOverlay.SETTINGS,
                previousModalKey = null,
                currentModalKey = "create-folder",
                isWindowFocused = true,
            ),
        )
        assertTrue(
            shouldClearKeyboardFocus(
                previousOverlay = ActiveOverlay.QUICK_NOTES,
                currentOverlay = ActiveOverlay.QUICK_NOTES,
                previousModalKey = null,
                currentModalKey = null,
                isWindowFocused = false,
            ),
        )
    }
}
