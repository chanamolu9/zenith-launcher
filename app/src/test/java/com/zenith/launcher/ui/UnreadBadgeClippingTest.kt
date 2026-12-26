package com.zenith.launcher.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import com.zenith.launcher.model.AppInfo
import com.zenith.launcher.model.GlassIconStyle
import com.zenith.launcher.model.HomeGridItem
import com.zenith.launcher.model.LauncherSettings
import com.zenith.launcher.ui.components.LocalShowUnreadBadgeCount
import com.zenith.launcher.ui.home.DraggableHomeGrid
import com.zenith.launcher.ui.theme.ZenithTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w412dp-h915dp-420dpi")
class UnreadBadgeClippingTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun sampleApp(id: Int, label: String, pkg: String = "com.test.app$id") = AppInfo(
        packageName = pkg,
        activityName = "$pkg.Main",
        originalLabel = label,
    )

    private fun assertBadgeUnclipped(label: String) {
        composeRule.waitForIdle()
        val badge = composeRule.onNodeWithTag("unread_badge", useUnmergedTree = true)
        val clipped = badge.getBoundsInRoot()
        val unclipped = badge.getUnclippedBoundsInRoot()

        assertEquals(
            "$label top edge should not be clipped (clipped=$clipped, unclipped=$unclipped)",
            unclipped.top.value,
            clipped.top.value,
            0.5f,
        )
        assertEquals(
            "$label bottom edge should not be clipped (clipped=$clipped, unclipped=$unclipped)",
            unclipped.bottom.value,
            clipped.bottom.value,
            0.5f,
        )
        assertEquals(
            "$label left edge should not be clipped (clipped=$clipped, unclipped=$unclipped)",
            unclipped.left.value,
            clipped.left.value,
            0.5f,
        )
        assertEquals(
            "$label right edge should not be clipped (clipped=$clipped, unclipped=$unclipped)",
            unclipped.right.value,
            clipped.right.value,
            0.5f,
        )
    }

    @Test
    fun numberedBadgeInGridCellIsNotClipped() {
        val apps = listOf(
            sampleApp(1, "Files"),
            sampleApp(2, "Find Hub"),
            sampleApp(3, "Forest"),
            sampleApp(4, "Gmail", pkg = "com.google.android.gm"),
            sampleApp(5, "Google"),
            sampleApp(6, "Google Fi"),
        )

        composeRule.setContent {
            ZenithTheme(themeMode = LauncherSettings().themeMode, useDynamicColor = false) {
                CompositionLocalProvider(LocalShowUnreadBadgeCount provides true) {
                    Box(modifier = Modifier.width(376.dp).height(700.dp)) {
                        DraggableHomeGrid(
                            items = apps.map { HomeGridItem.App(it) },
                            columns = 3,
                            showIcons = true,
                            glassEnabled = true,
                            glassIconStyle = GlassIconStyle.STANDARD,
                            targetRows = 7,
                            verticalSpacingDp = 6,
                            unreadCounts = mapOf("com.google.android.gm" to 1),
                            loadAppIcon = { null },
                            onAppClick = { _, _ -> },
                            onAppLongClick = {},
                            onFolderClick = {},
                            onFolderLongClick = {},
                            onOrderCommitted = {},
                            onDraggingStateChanged = {},
                        )
                    }
                }
            }
        }

        assertBadgeUnclipped("Row-1 numbered badge")
    }

    @Test
    fun numberedBadgeInFirstRowIsNotClippedByViewport() {
        val apps = listOf(
            sampleApp(1, "Gmail", pkg = "com.google.android.gm"),
            sampleApp(2, "Find Hub"),
            sampleApp(3, "Forest"),
        )

        composeRule.setContent {
            ZenithTheme(themeMode = LauncherSettings().themeMode, useDynamicColor = false) {
                CompositionLocalProvider(LocalShowUnreadBadgeCount provides true) {
                    Box(modifier = Modifier.width(376.dp).height(700.dp)) {
                        DraggableHomeGrid(
                            items = apps.map { HomeGridItem.App(it) },
                            columns = 3,
                            showIcons = true,
                            glassEnabled = true,
                            glassIconStyle = GlassIconStyle.STANDARD,
                            targetRows = 7,
                            verticalSpacingDp = 6,
                            unreadCounts = mapOf("com.google.android.gm" to 120),
                            loadAppIcon = { null },
                            onAppClick = { _, _ -> },
                            onAppLongClick = {},
                            onFolderClick = {},
                            onFolderLongClick = {},
                            onOrderCommitted = {},
                            onDraggingStateChanged = {},
                        )
                    }
                }
            }
        }

        assertBadgeUnclipped("First-row 99+ badge")
    }

    @Test
    fun dotBadgeInGridCellIsNotClipped() {
        val apps = listOf(
            sampleApp(1, "Files"),
            sampleApp(2, "Find Hub"),
            sampleApp(3, "Forest"),
            sampleApp(4, "Gmail", pkg = "com.google.android.gm"),
        )

        composeRule.setContent {
            ZenithTheme(themeMode = LauncherSettings().themeMode, useDynamicColor = false) {
                CompositionLocalProvider(LocalShowUnreadBadgeCount provides false) {
                    Box(modifier = Modifier.width(376.dp).height(700.dp)) {
                        DraggableHomeGrid(
                            items = apps.map { HomeGridItem.App(it) },
                            columns = 3,
                            showIcons = true,
                            glassEnabled = true,
                            glassIconStyle = GlassIconStyle.STANDARD,
                            targetRows = 7,
                            verticalSpacingDp = 6,
                            unreadCounts = mapOf("com.google.android.gm" to 3),
                            loadAppIcon = { null },
                            onAppClick = { _, _ -> },
                            onAppLongClick = {},
                            onFolderClick = {},
                            onFolderLongClick = {},
                            onOrderCommitted = {},
                            onDraggingStateChanged = {},
                        )
                    }
                }
            }
        }

        assertBadgeUnclipped("Row-1 dot badge")
    }
}
