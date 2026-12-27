package com.zenith.launcher.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt
import com.zenith.launcher.model.AppInfo
import com.zenith.launcher.model.AppFolder
import com.zenith.launcher.model.FolderAppearance
import com.zenith.launcher.model.FolderStyle
import com.zenith.launcher.model.GlassIconStyle
import com.zenith.launcher.model.HomeGridItem
import com.zenith.launcher.model.LauncherSettings
import com.zenith.launcher.model.ResolvedFolder
import com.zenith.launcher.ui.home.DraggableHomeGrid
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
class GridLongPressTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun sampleApp(id: String, label: String) = AppInfo(
        packageName = "com.zenith.grid.$id",
        activityName = "com.zenith.grid.$id.MainActivity",
        originalLabel = label,
    )

    private val apps = listOf(
        sampleApp("calculator", "Calculator"),
        sampleApp("calendar", "Calendar"),
        sampleApp("camera", "Camera"),
        sampleApp("messages", "Messages"),
        sampleApp("music", "Music"),
        sampleApp("maps", "Maps"),
    )

    @Composable
    private fun GridHarness(
        items: List<HomeGridItem>,
        onAppLongClick: (AppInfo) -> Unit,
        onFolderLongClick: (ResolvedFolder) -> Unit,
        onAppClick: (AppInfo) -> Unit = {},
    ) {
        ZenithTheme(themeMode = LauncherSettings().themeMode, useDynamicColor = false) {
            Box(modifier = Modifier.width(376.dp).height(700.dp)) {
                DraggableHomeGrid(
                    items = items,
                    columns = 3,
                    showIcons = true,
                    glassEnabled = false,
                    glassIconStyle = GlassIconStyle.STANDARD,
                    targetRows = 6,
                    verticalSpacingDp = 6,
                    loadAppIcon = { null },
                    onAppClick = { app, _ -> onAppClick(app) },
                    onAppLongClick = onAppLongClick,
                    onFolderClick = {},
                    onFolderLongClick = onFolderLongClick,
                    onOrderCommitted = {},
                    onDraggingStateChanged = {},
                )
            }
        }
    }

    @Test
    fun stationaryLongPressOnGridAppFiresLongClick() {
        var longClicked: AppInfo? = null
        var clicked: AppInfo? = null
        composeRule.setContent {
            GridHarness(
                items = apps.map { HomeGridItem.App(it) },
                onAppLongClick = { longClicked = it },
                onFolderLongClick = {},
                onAppClick = { clicked = it },
            )
        }

        composeRule.onNodeWithText("Calculator").performTouchInput { longClick() }
        composeRule.mainClock.advanceTimeBy(300)
        composeRule.waitForIdle()

        assertEquals("com.zenith.grid.calculator", longClicked?.packageName)
        assertTrue("stationary long-press must not also fire a normal click", clicked == null)
    }

    @Test
    fun stationaryLongPressOnCompactFolderFiresFolderLongClick() {
        val folder = ResolvedFolder(
            id = "f1",
            name = "Social",
            apps = apps.take(3),
            onHomePage = true,
            appearance = FolderAppearance(style = FolderStyle.COMPACT_2X2),
        )
        var folderLongClicked = false
        composeRule.setContent {
            GridHarness(
                items = listOf(HomeGridItem.Folder(folder)) + apps.drop(3).map { HomeGridItem.App(it) },
                onAppLongClick = {},
                onFolderLongClick = { folderLongClicked = true },
            )
        }

        composeRule.onNodeWithText("Social").performTouchInput { longClick() }
        composeRule.mainClock.advanceTimeBy(300)
        composeRule.waitForIdle()

        assertTrue("stationary long-press on folder should open folder actions", folderLongClicked)
    }

    @Test
    fun stationaryLongPressOnExpandedFolderFiresFolderLongClick() {
        val folder = ResolvedFolder(
            id = "f2",
            name = "Media",
            apps = apps,
            onHomePage = true,
            appearance = FolderAppearance(style = FolderStyle.LARGE_2X2),
        )
        var folderLongClicked = false
        composeRule.setContent {
            GridHarness(
                items = listOf(HomeGridItem.Folder(folder)),
                onAppLongClick = {},
                onFolderLongClick = { folderLongClicked = true },
            )
        }

        composeRule.onNodeWithText("Media").performTouchInput { longClick() }
        composeRule.mainClock.advanceTimeBy(300)
        composeRule.waitForIdle()

        assertTrue("stationary long-press on expanded folder should open folder actions", folderLongClicked)
    }

    @Test
    fun longHoldThenReleaseOpensAppActions() {
        var longClicked = false
        composeRule.setContent {
            ZenithTheme(themeMode = LauncherSettings().themeMode, useDynamicColor = false) {
                Box(modifier = Modifier.width(376.dp).height(700.dp)) {
                    DraggableHomeGrid(
                        items = listOf(HomeGridItem.App(sampleApp("held", "Held"))),
                        columns = 4,
                        showIcons = true,
                        glassEnabled = false,
                        glassIconStyle = GlassIconStyle.STANDARD,
                        targetRows = 6,
                        verticalSpacingDp = 6,
                        loadAppIcon = { null },
                        onAppClick = { _, _ -> },
                        onAppLongClick = { longClicked = true },
                        onFolderClick = {},
                        onFolderLongClick = {},
                        onOrderCommitted = {},
                        onDraggingStateChanged = {},
                    )
                }
            }
        }
        val cell = composeRule.onNodeWithText("Held")
        cell.performTouchInput { down(center) }
        composeRule.mainClock.advanceTimeBy(1500)
        composeRule.waitForIdle()
        cell.performTouchInput { up() }
        composeRule.mainClock.advanceTimeBy(500)
        composeRule.waitForIdle()
        assertTrue("holding well past the timeout must still open actions on release", longClicked)
    }

    @Test
    fun longPressFollowedByDragStillStartsGridDrag() {
        var draggingStates = mutableListOf<Boolean>()
        var longClicked = false
        var committedOrder: List<String>? = null
        val manyApps = (1..12).map { sampleApp("app$it", "App $it") }
        composeRule.setContent {
            ZenithTheme(themeMode = LauncherSettings().themeMode, useDynamicColor = false) {
                Box(modifier = Modifier.width(376.dp).height(700.dp)) {
                    DraggableHomeGrid(
                        items = manyApps.map { HomeGridItem.App(it) },
                        columns = 3,
                        showIcons = true,
                        glassEnabled = false,
                        glassIconStyle = GlassIconStyle.STANDARD,
                        targetRows = 6,
                        verticalSpacingDp = 6,
                        loadAppIcon = { null },
                        onAppClick = { _, _ -> },
                        onAppLongClick = { longClicked = true },
                        onFolderClick = {},
                        onFolderLongClick = {},
                        onOrderCommitted = { committedOrder = it },
                        onDraggingStateChanged = { draggingStates += it },
                    )
                }
            }
        }

        val cell = composeRule.onNodeWithText("App 1")
        cell.performTouchInput {
            down(center)
            advanceEventTime(600) // past long-press timeout
            moveBy(androidx.compose.ui.geometry.Offset(60f, 0f))
            advanceEventTime(50)
            moveBy(androidx.compose.ui.geometry.Offset(0f, 160f))
            up()
        }
        composeRule.mainClock.advanceTimeBy(400)
        composeRule.waitForIdle()

        assertTrue(
            "drag after long-press should enter dragging state",
            draggingStates.any { it },
        )
        assertTrue(
            "long-press followed by drag must not open the actions menu",
            !longClicked,
        )
        assertTrue(
            "drag after long-press should reorder and commit the new order",
            committedOrder != null,
        )
    }
}
