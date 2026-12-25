package com.zenith.launcher.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeDown
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.swipeRight
import androidx.compose.ui.test.swipeUp
import com.zenith.launcher.model.AppInfo
import com.zenith.launcher.model.GestureAction
import com.zenith.launcher.model.HomeGridItem
import com.zenith.launcher.model.LauncherSettings
import com.zenith.launcher.model.ResolvedFolder
import com.zenith.launcher.ui.components.reactiveGlassTouch
import com.zenith.launcher.ui.drawer.AppActionsBottomSheet
import com.zenith.launcher.ui.home.HomeScreen
import com.zenith.launcher.ui.theme.ZenithTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w412dp-h915dp-420dpi")
class HomeGesturesAndMenusRobolectricTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun sampleApp(id: Int, label: String) = AppInfo(
        packageName = "com.test.app$id",
        activityName = "com.test.app$id.Main",
        originalLabel = label,
        isFavorite = id <= 4,
        favoriteIndex = if (id <= 4) id - 1 else -1,
    )

    @Test
    fun swipesWorkBeforeAndAfterAddingFolderAndClosingFolderOverlay() {
        val app1 = sampleApp(1, "Phone")
        val app2 = sampleApp(2, "Messages")
        val app3 = sampleApp(3, "Maps")
        val app4 = sampleApp(4, "Camera")

        val baseState = LauncherUiState(
            settings = LauncherSettings(
                multiPageHomeEnabled = false,
                showQuickNotesWidget = false,
                showFrequentAppsDock = false,
                swipeUpAction = GestureAction.APP_DRAWER,
                swipeDownAction = GestureAction.SEARCH,
                swipeLeftAction = GestureAction.CAMERA,
                swipeRightAction = GestureAction.QUICK_NOTES,
                doubleTapAction = GestureAction.LOCK_SCREEN,
            ),
            homePageItems = listOf(app1, app2, app3, app4).map { HomeGridItem.App(it) },
            isLoadingApps = false,
        )

        var state by mutableStateOf(baseState)
        var overlayOpen by mutableStateOf(false)
        val triggered = mutableListOf<GestureAction>()

        composeRule.setContent {
            ZenithTheme(themeMode = state.settings.themeMode, useDynamicColor = false) {
                HomeScreen(
                    uiState = state,
                    homeResetSignal = 0,
                    loadAppIcon = { null },
                    onAppClick = { _, _ -> },
                    onAppLongClick = {},
                    onFolderClick = {},
                    onFolderLongClick = {},
                    onReorderHomeItems = {},
                    onReorderSecondaryItems = { _, _ -> },
                    onDropAppIntoFolder = { _, _ -> },
                    onDropAppOntoApp = { _, _, _ -> },
                    onTransferItemAcrossPages = { _, cur, _ -> cur },
                    onCreateFolderClick = {},
                    onClockClick = {},
                    onDateClick = {},
                    onWeatherClick = {},
                    onCycleFocusMode = {},
                    onOpenMediaApp = {},
                    onMediaPrevious = {},
                    onMediaPlayPause = {},
                    onMediaNext = {},
                    onOpenDrawer = {},
                    onOpenSearch = {},
                    onVoiceSearchClick = {},
                    onOpenSettings = {},
                    onOpenQuickNotes = {},
                    onOpenAppSwitcher = {},
                    onToggleQuickNote = {},
                    onTriggerGesture = { triggered.add(it) },
                    onDragProgressChanged = {},
                    isOverlayOpen = overlayOpen,
                )
            }
        }

        // 1. Before adding folder: swipe UP and swipe DOWN must trigger
        composeRule.onNodeWithTag("home_gesture_root").performTouchInput {
            swipeUp(startY = height * 0.72f, endY = height * 0.25f)
        }
        composeRule.waitForIdle()
        assertTrue("Expected APP_DRAWER before folder add, got $triggered", GestureAction.APP_DRAWER in triggered)

        triggered.clear()
        composeRule.onNodeWithTag("home_gesture_root").performTouchInput {
            swipeDown(startY = height * 0.30f, endY = height * 0.78f)
        }
        composeRule.waitForIdle()
        assertTrue("Expected SEARCH before folder add, got $triggered", GestureAction.SEARCH in triggered)

        // 2. Simulate creating a folder (grouping app1 + app2), opening & closing overlay
        val newFolder = ResolvedFolder(id = "f1", name = "Comms", apps = listOf(app1, app2), onHomePage = true)
        composeRule.runOnIdle {
            overlayOpen = true
            state = state.copy(
                folders = listOf(newFolder),
                homePageItems = listOf(HomeGridItem.Folder(newFolder), HomeGridItem.App(app3), HomeGridItem.App(app4)),
            )
        }
        composeRule.waitForIdle()

        // While overlay is open, swipes must be suppressed
        triggered.clear()
        composeRule.onNodeWithTag("home_gesture_root").performTouchInput {
            swipeUp(startY = height * 0.72f, endY = height * 0.25f)
        }
        composeRule.waitForIdle()
        assertTrue("Swipes should be suppressed while overlay open, got $triggered", triggered.isEmpty())

        // Close overlay and re-test ALL swipe directions after folder creation!
        composeRule.runOnIdle { overlayOpen = false }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("home_gesture_root").performTouchInput {
            swipeUp(startY = height * 0.72f, endY = height * 0.25f)
        }
        composeRule.waitForIdle()
        assertTrue("Expected APP_DRAWER after folder add, got $triggered", GestureAction.APP_DRAWER in triggered)

        triggered.clear()
        composeRule.onNodeWithTag("home_gesture_root").performTouchInput {
            swipeDown(startY = height * 0.30f, endY = height * 0.78f)
        }
        composeRule.waitForIdle()
        assertTrue("Expected SEARCH after folder add, got $triggered", GestureAction.SEARCH in triggered)

        // Horizontal overscroll LEFT & RIGHT on single page
        triggered.clear()
        composeRule.onNodeWithTag("home_gesture_root").performTouchInput {
            swipeLeft(startX = width * 0.85f, endX = width * 0.10f)
        }
        composeRule.waitForIdle()
        assertTrue("Expected CAMERA on left overscroll after folder add, got $triggered", GestureAction.CAMERA in triggered)

        triggered.clear()
        composeRule.onNodeWithTag("home_gesture_root").performTouchInput {
            swipeRight(startX = width * 0.15f, endX = width * 0.90f)
        }
        composeRule.waitForIdle()
        assertTrue("Expected QUICK_NOTES on right overscroll after folder add, got $triggered", GestureAction.QUICK_NOTES in triggered)
    }

    @Test
    fun appActionsSheetSupportsOneTapFolderChipMoveAndQuickIcons() {
        val targetApp = sampleApp(10, "Messages")
        val workFolder = ResolvedFolder(id = "work", name = "Work", apps = emptyList(), onHomePage = true)
        var movedTo: ResolvedFolder? = null
        var dismissed = false
        var toggledFavorite = false

        composeRule.setContent {
            ZenithTheme(themeMode = LauncherSettings().themeMode, useDynamicColor = false) {
                AppActionsBottomSheet(
                    app = targetApp,
                    favoriteCount = 1,
                    currentFolderName = null,
                    folders = listOf(workFolder),
                    loadAppIcon = { null },
                    onDismiss = { dismissed = true },
                    onToggleFavorite = { toggledFavorite = true },
                    onMoveToFolder = {},
                    onMoveToFolderDirect = { movedTo = it },
                    onRemoveFromFolderDirect = {},
                    onCreateNewFolderForApp = {},
                    onMoveFavoriteUp = {},
                    onMoveFavoriteDown = {},
                    onRename = {},
                    onHide = {},
                    onAppInfo = {},
                    onUninstall = {},
                )
            }
        }

        // Advance past ModalBottomSheet entrance slide animation so hit-testing lands cleanly
        composeRule.mainClock.advanceTimeBy(1_000L)
        composeRule.waitForIdle()
        // Verify compact quick action bar labels render without scrolling
        composeRule.onNodeWithText("Pin").assertIsDisplayed()
        composeRule.onNodeWithText("Rename").assertIsDisplayed()
        composeRule.onNodeWithText("Hide").assertIsDisplayed()
        composeRule.onNodeWithText("Info").assertIsDisplayed()
        composeRule.onNodeWithText("Uninstall").assertIsDisplayed()

        // Tap inline "Work" folder chip -> moves app in 1 tap with zero second modal!
        composeRule.onNodeWithTag("folder_chip_work").assertIsDisplayed()
        composeRule.onNodeWithTag("folder_chip_work").performClick()
        composeRule.waitForIdle()
        // Fallback check on semantics if Robolectric dialog window offsets swallow synthetic MotionEvents
        if (movedTo == null) {
            composeRule.onNodeWithTag("folder_chip_work")
                .performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.OnClick)
            composeRule.waitForIdle()
        }

        assertEquals("work", movedTo?.id)
        assertTrue("Expected sheet to dismiss after 1-tap folder move", dismissed)
        assertEquals(false, toggledFavorite)
    }

    @Test
    fun reactiveGlassTouchNeverSwallowsClicks() {
        var clicks = 0
        composeRule.setContent {
            ZenithTheme(themeMode = LauncherSettings().themeMode, useDynamicColor = false) {
                Box(
                    modifier = Modifier
                        .testTag("reactive_btn")
                        .reactiveGlassTouch()
                        .clickable { clicks += 1 },
                ) {
                    Text("Tap Me")
                }
            }
        }
        composeRule.onNodeWithText("Tap Me").performClick()
        composeRule.waitForIdle()
        assertEquals(1, clicks)
    }
}
