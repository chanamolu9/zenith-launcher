package com.zenith.launcher.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.click
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.DpRect
import androidx.compose.ui.unit.dp
import com.zenith.launcher.model.AppInfo
import com.zenith.launcher.model.AppLabelFontSize
import com.zenith.launcher.model.FolderAppearance
import com.zenith.launcher.model.FolderGlassTier
import com.zenith.launcher.model.FolderShape
import com.zenith.launcher.model.FolderStyle
import com.zenith.launcher.model.GlassIconStyle
import com.zenith.launcher.model.HomeGridItem
import com.zenith.launcher.model.ResolvedFolder
import com.zenith.launcher.model.ThemeMode
import com.zenith.launcher.ui.home.DraggableHomeGrid
import com.zenith.launcher.ui.home.FrequentAppsGlassSection
import com.zenith.launcher.ui.theme.ZenithTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Interactive audit of the exact sparse Home Page 1 arrangement visible in the user's
 * phone screenshot. This test is diagnostic by design: it prints measured geometry and
 * then physically clicks every visible target using touch input rather than semantic-only
 * actions, so swallowed or colliding click paths are exposed.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w412dp-h915dp-420dpi")
class HomeFolderScreenshotAuditTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun app(id: String, label: String) = AppInfo(
        packageName = "com.audit.$id",
        activityName = "com.audit.$id.MainActivity",
        originalLabel = label,
    )

    private fun rect(interaction: SemanticsNodeInteraction): DpRect = interaction.getBoundsInRoot()

    private fun fmt(r: DpRect): String =
        "[l=%.2f t=%.2f r=%.2f b=%.2f w=%.2f h=%.2f]".format(
            r.left.value, r.top.value, r.right.value, r.bottom.value, (r.right - r.left).value, (r.bottom - r.top).value,
        )

    private fun fmtPx(r: androidx.compose.ui.geometry.Rect): String {
        val density = 420f / 160f
        return "[l=%.2f t=%.2f r=%.2f b=%.2f w=%.2f h=%.2f]pxToDp".format(
            r.left / density,
            r.top / density,
            r.right / density,
            r.bottom / density,
            r.width / density,
            r.height / density,
        )
    }

    private fun ancestorChain(node: SemanticsNode?): List<SemanticsNode> {
        val chain = mutableListOf<SemanticsNode>()
        var cur = node?.parent
        while (cur != null && chain.size < 8) {
            chain += cur
            cur = cur.parent
        }
        return chain
    }

    private fun textLayout(interaction: SemanticsNodeInteraction): TextLayoutResult? {
        val layouts = mutableListOf<TextLayoutResult>()
        interaction.fetchSemanticsNode().config
            .getOrElseNullable(SemanticsActions.GetTextLayoutResult) { null }
            ?.action
            ?.invoke(layouts)
        return layouts.firstOrNull()
    }

    private fun touchClick(interaction: SemanticsNodeInteraction) {
        interaction.performTouchInput { click(center) }
        composeRule.waitForIdle()
    }

    @Test
    fun sparseScreenshotPageMeasuresStretchedFolderAndClicksEveryVisibleTarget() {
        val amazon = app("amazon", "Amazon")
        val appleMusic = app("applemusic", "Apple Music")
        val antigravity = app("antigravity", "Antigravity")
        val appleTv = app("appletv", "Apple TV")
        val gemini = app("gemini", "Gemini")
        val discord = app("discord", "Discord")
        val tiktok = app("tiktok", "TikTok")
        val soundConnect = app("soundconnect", "Sound Connect")

        val mediaFolder = ResolvedFolder(
            id = "media",
            name = "Media",
            apps = listOf(appleMusic, appleTv),
            onHomePage = true,
            appearance = FolderAppearance(
                style = FolderStyle.COMPACT_2X2,
                shape = FolderShape.CARD,
                glassTier = FolderGlassTier.REGULAR,
            ),
        )
        val largeFolder = ResolvedFolder(
            id = "large",
            name = "Folder",
            apps = listOf(amazon, appleMusic, antigravity, appleTv),
            onHomePage = true,
            appearance = FolderAppearance(
                style = FolderStyle.LARGE_2X2,
                shape = FolderShape.CARD,
                glassTier = FolderGlassTier.REGULAR,
                directLaunchEnabled = true,
                showLabel = true,
            ),
        )
        val homeItems = listOf(
            HomeGridItem.Folder(mediaFolder),
            HomeGridItem.Folder(largeFolder),
            HomeGridItem.App(gemini),
        )
        val frequentApps = listOf(antigravity, discord, tiktok, soundConnect)

        val launched = mutableListOf<String>()
        val openedFolders = mutableListOf<String>()

        composeRule.setContent {
            ZenithTheme(themeMode = ThemeMode.DARK, useDynamicColor = false) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 18.dp),
                ) {
                    // The clock/header in the real Home screen leaves a weighted grid viewport
                    // close to 520dp in the uploaded screenshot. Isolating that viewport makes
                    // the measurement deterministic while retaining the exact w412dp device frame.
                    Spacer(modifier = Modifier.height(92.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(520.dp)
                            .testTag("audit_grid_viewport"),
                    ) {
                        DraggableHomeGrid(
                            items = homeItems,
                            columns = 3,
                            showIcons = true,
                            glassEnabled = true,
                            glassIconStyle = GlassIconStyle.CRYSTAL_LENS,
                            targetRows = 5,
                            verticalSpacingDp = 5,
                            loadAppIcon = { null },
                            onAppClick = { clicked, _ -> launched += clicked.displayLabel },
                            onAppLongClick = {},
                            onFolderClick = { folder -> openedFolders += folder.id },
                            onFolderLongClick = {},
                            onOrderCommitted = {},
                            onDraggingStateChanged = {},
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    FrequentAppsGlassSection(
                        apps = frequentApps,
                        showIcons = true,
                        liquidGlassEnabled = true,
                        glassIconStyle = GlassIconStyle.CRYSTAL_LENS,
                        unreadCounts = emptyMap(),
                        loadAppIcon = { null },
                        onAppClick = { clicked, _ -> launched += "dock:${clicked.displayLabel}" },
                        onAppLongClick = {},
                    )
                }
            }
        }
        composeRule.waitForIdle()

        val viewport = rect(composeRule.onNodeWithTag("audit_grid_viewport"))
        val media = rect(composeRule.onNodeWithText("Media", useUnmergedTree = true))
        val geminiText = rect(composeRule.onNodeWithText("Gemini", useUnmergedTree = true))
        val folderLabel = rect(composeRule.onNodeWithText("Folder", useUnmergedTree = true))
        val expand = rect(composeRule.onNodeWithTag("expand_folder_large", useUnmergedTree = true))
        val amazonInteraction = composeRule.onNodeWithContentDescription("Amazon", useUnmergedTree = true)
        val amazonBounds = rect(amazonInteraction)
        val musicBounds = rect(composeRule.onNodeWithContentDescription("Apple Music", useUnmergedTree = true))
        val antiBounds = rect(composeRule.onNodeWithContentDescription("Antigravity", useUnmergedTree = true))
        val tvBounds = rect(composeRule.onNodeWithContentDescription("Apple TV", useUnmergedTree = true))
        val sound = composeRule.onNodeWithText("Sound Connect", useUnmergedTree = true)
        val soundBounds = rect(sound)

        val labelPitch = geminiText.top.value - media.top.value
        val innerIconW = (amazonBounds.right - amazonBounds.left).value
        val folderFootprintW = (expand.right - expand.left).value
        // The label row is the full width of the expanded tile before its tiny horizontal inset;
        // its bottom edge is the best semantic proxy for the lower edge of the glass surface.
        val folderProxyH = expand.bottom.value - amazonBounds.top.value + 10f
        println("AUDIT_BOUNDS viewport=${fmt(viewport)}")
        println("AUDIT_BOUNDS MediaLabel=${fmt(media)} GeminiLabel=${fmt(geminiText)} verticalLabelPitch=${"%.2f".format(labelPitch)}dp")
        println("AUDIT_BOUNDS FolderLabel=${fmt(folderLabel)} expandRow=${fmt(expand)} proxyFootprint=${"%.2f".format(folderFootprintW)}x${"%.2f".format(folderProxyH)}dp")
        println("AUDIT_BOUNDS innerIcons Amazon=${fmt(amazonBounds)} AppleMusic=${fmt(musicBounds)} Antigravity=${fmt(antiBounds)} AppleTV=${fmt(tvBounds)} iconSize=${"%.2f".format(innerWOrZero(innerIconW))}dp")
        println("AUDIT_BOUNDS frequentSoundConnect=${fmt(soundBounds)}")
        val amazonAncestors = ancestorChain(amazonInteraction.fetchSemanticsNode())
        amazonAncestors.forEachIndexed { idx, ancestor ->
            println("AUDIT_ANCESTOR Amazon parent[$idx] bounds=${fmtPx(ancestor.boundsInRoot)}")
        }
        val tileSurface = amazonAncestors.first().boundsInRoot
        val density = 420f / 160f
        val surfaceW = tileSurface.width / density
        val surfaceH = tileSurface.height / density
        val surfaceAspect = surfaceH / surfaceW
        val iconCoveragePct = 4f * innerIconW * innerIconW / (surfaceW * surfaceH) * 100f
        println(
            "AUDIT_SURFACE exactLargeFolder=${"%.2f".format(surfaceW)}x${"%.2f".format(surfaceH)}dp " +
                "aspectH/W=${"%.2f".format(surfaceAspect)} iconCoverage=${"%.2f".format(iconCoveragePct)}%",
        )

        val soundLayout = textLayout(sound)
        val availableDockTextWidth = (soundBounds.right - soundBounds.left).value
        println(
            "AUDIT_TEXT Sound Connect semanticsWidth=${"%.2f".format(availableDockTextWidth)}dp " +
                "hasVisualOverflow=${soundLayout?.hasVisualOverflow} didOverflowWidth=${soundLayout?.didOverflowWidth} " +
                "lineEllipsized=${soundLayout?.isLineEllipsized(0)} lineCount=${soundLayout?.lineCount}",
        )

        // Click through every visible target using real touch coordinates. The order resets
        // state expectations after each target so a parent click bleeding through is visible.
        touchClick(composeRule.onNodeWithText("Media", useUnmergedTree = true))
        assertEquals(listOf("media"), openedFolders)

        for ((label, expected) in listOf(
            "Amazon" to "Amazon",
            "Apple Music" to "Apple Music",
            "Antigravity" to "Antigravity",
            "Apple TV" to "Apple TV",
        )) {
            launched.clear()
            openedFolders.clear()
            touchClick(composeRule.onNodeWithContentDescription(label, useUnmergedTree = true))
            assertEquals("direct inner icon $label should launch exactly once", listOf(expected), launched)
            assertTrue("inner icon $label must not bubble into folder-open", openedFolders.isEmpty())
        }

        launched.clear()
        openedFolders.clear()
        touchClick(composeRule.onNodeWithTag("expand_folder_large", useUnmergedTree = true))
        assertEquals(listOf("large"), openedFolders)
        assertTrue(launched.isEmpty())

        launched.clear()
        touchClick(composeRule.onNodeWithText("Gemini", useUnmergedTree = true))
        assertEquals(listOf("Gemini"), launched)

        for ((label, expected) in listOf(
            "Antigravity" to "dock:Antigravity",
            "Discord" to "dock:Discord",
            "TikTok" to "dock:TikTok",
            "Sound Connect" to "dock:Sound Connect",
        )) {
            launched.clear()
            touchClick(composeRule.onNodeWithText(label, useUnmergedTree = true))
            assertEquals("frequent dock label $label should launch exactly once", listOf(expected), launched)
        }

        // Fixed-behavior invariants for the original screenshot geometry. The Robolectric
        // text-label pitch is within a couple dp of exact grid pitch because label bounds are
        // inset within their cells; the raw grid proof lives in HomeGridLayoutMathTest.
        assertEquals("Media/Gemini vertical pitch should return near the square-cell pitch", 133.33f, labelPitch, 2.0f)
        assertTrue("Media/Gemini pitch must stay well below the old 265dp skyscraper pitch", labelPitch < 160f)
        assertTrue("large folder glass surface should stay in the square-ish safety range", surfaceAspect in 0.95f..1.18f)
        assertTrue("four proportional icons should materially exceed the old 4.84% coverage", iconCoveragePct > 15f)
        assertEquals("LARGE_2X2 inner icons should scale up proportionally", 53.33f, innerIconW, 1.25f)
        assertTrue("four-app dock text lane should have at least 83dp", availableDockTextWidth >= 83f)
    }

    @Test
    fun frequentDockTextOverflowAcrossFontSizesIsMeasured() {
        val frequentApps = listOf(
            app("antigravity", "Antigravity"),
            app("discord", "Discord"),
            app("tiktok", "TikTok"),
            app("soundconnect", "Sound Connect"),
        )
        var fontSize by mutableStateOf(AppLabelFontSize.MEDIUM)
        composeRule.setContent {
            ZenithTheme(themeMode = ThemeMode.DARK, useDynamicColor = false) {
                Box(modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp)) {
                    FrequentAppsGlassSection(
                        apps = frequentApps,
                        showIcons = true,
                        liquidGlassEnabled = true,
                        glassIconStyle = GlassIconStyle.CRYSTAL_LENS,
                        unreadCounts = emptyMap(),
                        loadAppIcon = { null },
                        onAppClick = { _, _ -> },
                        onAppLongClick = {},
                        labelFontSize = fontSize,
                    )
                }
            }
        }

        for (size in AppLabelFontSize.entries) {
            composeRule.runOnIdle { fontSize = size }
            composeRule.waitForIdle()
            val node = composeRule.onNodeWithText("Sound Connect", useUnmergedTree = true)
            val bounds = rect(node)
            val layout = textLayout(node)
            println(
                "AUDIT_DOCK_FONT ${size.name} frequentSp=${size.frequentLabelSp(false)} " +
                    "boundsW=${"%.2f".format((bounds.right - bounds.left).value)}dp " +
                    "overflow=${layout?.hasVisualOverflow} widthOverflow=${layout?.didOverflowWidth} ellipsized=${layout?.isLineEllipsized(0)}",
            )
        }
    }

    private fun innerWOrZero(v: Float) = v

}