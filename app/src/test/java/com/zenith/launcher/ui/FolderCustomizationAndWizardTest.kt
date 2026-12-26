package com.zenith.launcher.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import com.zenith.launcher.model.AppInfo
import com.zenith.launcher.model.FolderAppearance
import com.zenith.launcher.model.FolderGlassTier
import com.zenith.launcher.model.FolderShape
import com.zenith.launcher.model.FolderStyle
import com.zenith.launcher.model.GlassIconStyle
import com.zenith.launcher.model.LauncherSettings
import com.zenith.launcher.model.ResolvedFolder
import com.zenith.launcher.model.ThemeMode
import com.zenith.launcher.ui.components.LocalShowUnreadBadgeCount
import com.zenith.launcher.ui.home.ExpandedFolderTile
import com.zenith.launcher.ui.home.FolderSetupWizard
import com.zenith.launcher.ui.home.HomeGridFolderItem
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
class FolderCustomizationAndWizardTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun sampleApp(id: String) = AppInfo(
        packageName = "com.zenith.sample.$id",
        activityName = "com.zenith.sample.$id.MainActivity",
        originalLabel = id.replaceFirstChar { it.uppercase() },
    )

    @Test
    fun compactFolderShowsOverflowCountAndUnclippedTileAnchoredBadge() {
        val apps = (1..6).map { sampleApp("app$it") }
        val folder = ResolvedFolder(
            id = "f1",
            name = "Work",
            apps = apps,
            onHomePage = true,
            appearance = FolderAppearance(style = FolderStyle.COMPACT_2X2, showUnreadBadge = true),
        )
        composeRule.setContent {
            ZenithTheme(themeMode = ThemeMode.DARK, useDynamicColor = false) {
                CompositionLocalProvider(LocalShowUnreadBadgeCount provides true) {
                    Box(modifier = Modifier.width(96.dp).height(96.dp)) {
                        HomeGridFolderItem(
                            folder = folder,
                            liquidGlassEnabled = true,
                            glassIconStyle = GlassIconStyle.CRYSTAL_LENS,
                            compact = false,
                            loadAppIcon = { null },
                            onClick = {},
                            onLongClick = {},
                            unreadCount = 120,
                        )
                    }
                }
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("+3", useUnmergedTree = true).assertExists()
        composeRule.onNodeWithText("99+", useUnmergedTree = true).assertExists()
        val badge = composeRule.onNodeWithTag("unread_badge", useUnmergedTree = true)
        val clipped = badge.getBoundsInRoot()
        val unclipped = badge.getUnclippedBoundsInRoot()
        assertEquals(unclipped.top.value, clipped.top.value, 0.5f)
        assertEquals(unclipped.right.value, clipped.right.value, 0.5f)
    }

    @Test
    fun expandedFolderDirectLaunchAndCornerExpandWorkSeparately() {
        val apps = listOf(sampleApp("mail"), sampleApp("slack"), sampleApp("docs"))
        var openedFolder = false
        var launchedApp: AppInfo? = null
        val folder = ResolvedFolder(
            id = "f-work",
            name = "Work",
            apps = apps,
            onHomePage = true,
            appearance = FolderAppearance(
                style = FolderStyle.FEATURED_1_PLUS_4,
                shape = FolderShape.CARD,
                glassTier = FolderGlassTier.REGULAR,
                directLaunchEnabled = true,
            ),
        )
        composeRule.setContent {
            ZenithTheme(themeMode = ThemeMode.DARK, useDynamicColor = false) {
                Box(modifier = Modifier.width(180.dp).height(180.dp)) {
                    ExpandedFolderTile(
                        folder = folder,
                        liquidGlassEnabled = true,
                        loadAppIcon = { null },
                        unreadCount = 4,
                        onOpenFolder = { openedFolder = true },
                        onAppClick = { app, _ -> launchedApp = app },
                        onLongClick = {},
                    )
                }
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithContentDescription("Mail", useUnmergedTree = true).performClick()
        assertEquals(apps[0], launchedApp)
        assertEquals(false, openedFolder)

        launchedApp = null
        composeRule.onNodeWithContentDescription("Expand Work", useUnmergedTree = true).performClick()
        assertTrue("Corner expand badge should open folder", openedFolder)
        assertEquals(null, launchedApp)
    }

    @Test
    fun wizardStepsThroughAppsStylePlacementAndEmitsAtomicSave() {
        val apps = listOf(sampleApp("mail"), sampleApp("slack"))
        var savedName = ""
        var savedKeys: List<String> = emptyList()
        var savedHome = true
        var savedAppearance: FolderAppearance? = null

        composeRule.setContent {
            ZenithTheme(themeMode = ThemeMode.DARK, useDynamicColor = false) {
                FolderSetupWizard(
                    title = "Create Folder",
                    initialName = "Work",
                    initialSelectedKeys = apps.map { it.componentKey },
                    initialOnHomePage = false,
                    allVisibleApps = apps,
                    loadAppIcon = { null },
                    onSave = { name, keys, onHome, appearance ->
                        savedName = name
                        savedKeys = keys
                        savedHome = onHome
                        savedAppearance = appearance
                    },
                    onDismiss = {},
                )
            }
        }

        // Step 1 -> Step 2 (Style & Material)
        composeRule.onNodeWithText("Next").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Featured 1+4").performClick()
        composeRule.onNodeWithText("Next").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Create (2)").performClick()

        assertEquals("Work", savedName)
        assertEquals(apps.map { it.componentKey }, savedKeys)
        assertEquals(false, savedHome)
        assertEquals(FolderStyle.FEATURED_1_PLUS_4, savedAppearance?.style)
        assertEquals(true, savedAppearance?.directLaunchEnabled)
    }
}
