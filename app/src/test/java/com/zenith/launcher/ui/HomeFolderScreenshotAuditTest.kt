package com.zenith.launcher.ui

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.view.View
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalView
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
import androidx.compose.ui.unit.Dp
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
import com.zenith.launcher.ui.home.ExpandedFolderTile
import com.zenith.launcher.ui.home.FrequentAppsGlassSection
import com.zenith.launcher.ui.home.HomeGridFolderItem
import com.zenith.launcher.ui.home.LiquidGlassFolderOverlay
import com.zenith.launcher.ui.theme.ZenithTheme
import com.zenith.launcher.util.IconContour
import com.zenith.launcher.util.LoadedAppIcon
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.io.FileOutputStream
import kotlin.math.roundToInt
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Interactive audit of the exact sparse Home Page 1 arrangement visible in the user's
 * phone screenshot. This test is diagnostic by design: it prints measured geometry and
 * then physically clicks every visible target using touch input rather than semantic-only
 * actions, so swallowed or colliding click paths are exposed.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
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
        val horizontalIconGap = musicBounds.left.value - amazonBounds.right.value
        val verticalIconGap = antiBounds.top.value - amazonBounds.bottom.value
        val expandClearance = expand.top.value - tvBounds.bottom.value
        println(
            "AUDIT_CLEARANCE horizontalIconGap=${"%.2f".format(horizontalIconGap)}dp " +
                "verticalIconGap=${"%.2f".format(verticalIconGap)}dp expandClearance=${"%.2f".format(expandClearance)}dp",
        )
        assertTrue("large folder glass surface should stay in the square-ish safety range", surfaceAspect in 0.95f..1.18f)
        assertTrue("four dense icons must exceed the required 38% glass coverage floor", iconCoveragePct >= 38f)
        assertEquals("LARGE_2X2 inner icons should use the dense OxygenOS-style proportional size", 82.29f, innerIconW, 1.25f)
        assertTrue("adjacent LARGE_2X2 icons must retain a crisp horizontal gap", horizontalIconGap in 7.5f..10.5f)
        assertTrue("adjacent LARGE_2X2 icons must retain a crisp vertical gap", verticalIconGap in 7.5f..10.5f)
        assertTrue("expand affordance must remain clear of the lowest inner icons", expandClearance >= 8f)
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

    private enum class DeadspaceScene(val title: String) {
        LARGE_2X2("LARGE_2X2 · 4 apps"),
        LARGE_3X3("LARGE_3X3 · 9 apps"),
        FEATURED_1_PLUS_4("FEATURED_1_PLUS_4 · 5 apps"),
        HORIZONTAL_PILL("HORIZONTAL_PILL · 4 apps"),
        COMPACT_FOLDER("Compact folder · 4 apps"),
        OVERLAY_3("Overlay · 3 apps"),
        OVERLAY_8("Overlay · 8 apps");

        val isOverlay: Boolean get() = this == OVERLAY_3 || this == OVERLAY_8
    }

    private fun deadspaceFolder(id: String, style: FolderStyle, count: Int, showLabel: Boolean = true): ResolvedFolder {
        val labels = listOf(
            "Amazon", "Apple Music", "Antigravity", "Apple TV", "Gemini",
            "Discord", "TikTok", "Sound Connect", "Photos", "Calendar",
        )
        return ResolvedFolder(
            id = id,
            name = when (style) {
                FolderStyle.LARGE_3X3 -> "Nine Grid"
                FolderStyle.FEATURED_1_PLUS_4 -> "Featured"
                FolderStyle.HORIZONTAL_PILL -> "Quick Pill"
                else -> "Media"
            },
            apps = (0 until count).map { index -> app("${id}_$index", labels[index % labels.size]) },
            onHomePage = true,
            appearance = FolderAppearance(
                style = style,
                shape = FolderShape.CARD,
                glassTier = FolderGlassTier.REGULAR,
                directLaunchEnabled = true,
                showLabel = showLabel,
            ),
        )
    }

    private fun makeAuditIcon(app: AppInfo): LoadedAppIcon {
        val seed = app.componentKey.fold(0) { acc, c -> ((acc * 31) + c.code).and(0x7fffffff) }
        val hue = (seed % 360).toFloat()
        val bmp = Bitmap.createBitmap(96, 96, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.HSVToColor(floatArrayOf(hue, 0.68f, 0.92f))
        }
        canvas.drawRoundRect(RectF(0f, 0f, 96f, 96f), 26f, 26f, fill)
        val glyph = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.WHITE
            textSize = 42f
            textAlign = Paint.Align.CENTER
            typeface = android.graphics.Typeface.DEFAULT_BOLD
        }
        val baseline = 48f - (glyph.ascent() + glyph.descent()) / 2f
        canvas.drawText((app.displayLabel.firstOrNull()?.uppercaseChar() ?: 'A').toString(), 48f, baseline, glyph)
        return LoadedAppIcon(
            bitmap = bmp.asImageBitmap(),
            contour = IconContour.SQUIRCLE,
            cornerRadiusFraction = 0.28f,
        )
    }

    private fun auditIconLoader(): suspend (AppInfo) -> LoadedAppIcon? {
        val cache = mutableMapOf<String, LoadedAppIcon>()
        return { appInfo -> cache.getOrPut(appInfo.componentKey) { makeAuditIcon(appInfo) } }
    }

    @Composable
    private fun DeadspaceCaptureFrame(
        width: Dp,
        height: Dp,
        content: @Composable BoxScope.() -> Unit,
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(width = width, height = height)
                .testTag("deadspace_capture"),
            content = content,
        )
    }

    @Composable
    private fun DeadspaceAuditScene(
        scene: DeadspaceScene,
        loadAppIcon: suspend (AppInfo) -> LoadedAppIcon?,
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(Color(0xFF071629), Color(0xFF174A86)),
                    ),
                ),
        ) {
            when (scene) {
                DeadspaceScene.LARGE_2X2 -> DeadspaceCaptureFrame(width = 244.dp, height = 256.dp) {
                    ExpandedFolderTile(
                        folder = deadspaceFolder("large2", FolderStyle.LARGE_2X2, count = 4),
                        liquidGlassEnabled = true,
                        loadAppIcon = loadAppIcon,
                        unreadCount = 0,
                        onOpenFolder = {},
                        onAppClick = { _, _ -> },
                        onLongClick = {},
                        modifier = Modifier.fillMaxSize(),
                    )
                }
                DeadspaceScene.LARGE_3X3 -> DeadspaceCaptureFrame(width = 244.dp, height = 256.dp) {
                    ExpandedFolderTile(
                        folder = deadspaceFolder("large3", FolderStyle.LARGE_3X3, count = 9),
                        liquidGlassEnabled = true,
                        loadAppIcon = loadAppIcon,
                        unreadCount = 0,
                        onOpenFolder = {},
                        onAppClick = { _, _ -> },
                        onLongClick = {},
                        modifier = Modifier.fillMaxSize(),
                    )
                }
                DeadspaceScene.FEATURED_1_PLUS_4 -> DeadspaceCaptureFrame(width = 244.dp, height = 256.dp) {
                    ExpandedFolderTile(
                        folder = deadspaceFolder("featured", FolderStyle.FEATURED_1_PLUS_4, count = 5),
                        liquidGlassEnabled = true,
                        loadAppIcon = loadAppIcon,
                        unreadCount = 0,
                        onOpenFolder = {},
                        onAppClick = { _, _ -> },
                        onLongClick = {},
                        modifier = Modifier.fillMaxSize(),
                    )
                }
                DeadspaceScene.HORIZONTAL_PILL -> DeadspaceCaptureFrame(width = 250.dp, height = 96.dp) {
                    ExpandedFolderTile(
                        folder = deadspaceFolder("pill", FolderStyle.HORIZONTAL_PILL, count = 4),
                        liquidGlassEnabled = true,
                        loadAppIcon = loadAppIcon,
                        unreadCount = 0,
                        onOpenFolder = {},
                        onAppClick = { _, _ -> },
                        onLongClick = {},
                        modifier = Modifier.fillMaxSize(),
                    )
                }
                DeadspaceScene.COMPACT_FOLDER -> DeadspaceCaptureFrame(width = 110.dp, height = 100.dp) {
                    HomeGridFolderItem(
                        folder = deadspaceFolder("compact", FolderStyle.COMPACT_2X2, count = 4),
                        liquidGlassEnabled = true,
                        glassIconStyle = GlassIconStyle.STANDARD,
                        compact = false,
                        loadAppIcon = loadAppIcon,
                        onClick = {},
                        onLongClick = {},
                        iconSizeOverrideDp = 52f,
                    )
                }
                DeadspaceScene.OVERLAY_3, DeadspaceScene.OVERLAY_8 -> {
                    val count = if (scene == DeadspaceScene.OVERLAY_3) 3 else 8
                    Box(
                        modifier = Modifier
                            .size(width = 360.dp, height = 430.dp)
                            .testTag("deadspace_capture"),
                    ) {
                        LiquidGlassFolderOverlay(
                            folder = deadspaceFolder("overlay$count", FolderStyle.COMPACT_2X2, count = count),
                            liquidGlassEnabled = true,
                            glassIconStyle = GlassIconStyle.STANDARD,
                            loadAppIcon = loadAppIcon,
                            onAppClick = { _, _ -> },
                            onAppLongClick = {},
                            onRenameFolder = {},
                            onEditApps = {},
                            onToggleHomePage = {},
                            onDeleteFolder = {},
                            onDismiss = {},
                        )
                    }
                }
            }
        }
    }

    private fun cropNode(root: Bitmap, nodeTag: String): Bitmap {
        val bounds = composeRule.onNodeWithTag(nodeTag, useUnmergedTree = true).getBoundsInRoot()
        val density = composeRule.density.density
        val left = (bounds.left.value * density).roundToInt().coerceIn(0, root.width - 1)
        val top = (bounds.top.value * density).roundToInt().coerceIn(0, root.height - 1)
        val width = ((bounds.right - bounds.left).value * density).roundToInt().coerceAtLeast(1)
        val height = ((bounds.bottom - bounds.top).value * density).roundToInt().coerceAtLeast(1)
        require(left + width <= root.width && top + height <= root.height) {
            "crop $nodeTag outside root: left=$left top=$top size=${width}x$height root=${root.width}x${root.height}"
        }
        return Bitmap.createBitmap(root, left, top, width, height)
    }

    private fun sampledColorCount(bitmap: Bitmap): Int {
        val colors = mutableSetOf<Int>()
        val stepX = (bitmap.width / 24).coerceAtLeast(1)
        val stepY = (bitmap.height / 24).coerceAtLeast(1)
        var y = 0
        while (y < bitmap.height) {
            var x = 0
            while (x < bitmap.width) {
                colors += bitmap.getPixel(x, y)
                x += stepX
            }
            y += stepY
        }
        return colors.size
    }

    private fun stitchDir(): File = when {
        File("settings.gradle.kts").exists() -> File(".stitch")
        File("../settings.gradle.kts").exists() -> File("../.stitch")
        else -> File(".stitch")
    }

    private fun writeFolderDeadspaceAuditPng(crops: Map<DeadspaceScene, Bitmap>): File {
        data class Panel(val bitmap: Bitmap, val width: Int, val height: Int)

        val ordered = DeadspaceScene.entries.toList()
        val maxCellW = 560
        val panels = ordered.associateWith { spec ->
            val bitmap = crops.getValue(spec)
            val scale = minOf(1f, maxCellW / bitmap.width.toFloat())
            Panel(
                bitmap = bitmap,
                width = (bitmap.width * scale).roundToInt().coerceAtLeast(1),
                height = (bitmap.height * scale).roundToInt().coerceAtLeast(1),
            )
        }
        val rows = ordered.chunked(2)
        val rowHeights = rows.map { row -> row.maxOf { panels.getValue(it).height } }
        val gap = 18
        val headerH = 66
        val labelH = 28
        val cellW = maxCellW
        val outW = cellW * 2 + gap * 3
        val outH = headerH + gap + rowHeights.sum() + rows.size * (labelH + gap) + gap
        val out = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        canvas.drawColor(0xFF071223.toInt())
        val title = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFEAF2FF.toInt()
            textSize = 24f
            typeface = android.graphics.Typeface.DEFAULT_BOLD
        }
        val small = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFAFC3E8.toInt()
            textSize = 15f
        }
        val border = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFF45688F.toInt()
            style = Paint.Style.STROKE
            strokeWidth = 2f
        }
        canvas.drawText("Zenith folder dead-space audit — dense tuned layouts", 18f, 28f, title)
        canvas.drawText("Dark sky · expanded tiles, compact folder, and sparse/dense popup overlays", 18f, 52f, small)

        var y = headerH + gap
        rows.forEachIndexed { rowIndex, row ->
            val rowH = rowHeights[rowIndex]
            row.forEachIndexed { col, spec ->
                val panel = panels.getValue(spec)
                val x = gap + col * (cellW + gap) + (cellW - panel.width) / 2
                canvas.drawText("${spec.title} · ${panel.bitmap.width}×${panel.bitmap.height}px", (gap + col * (cellW + gap)).toFloat(), y + 18f, small)
                val bitmapTop = y + labelH + (rowH - panel.height) / 2
                val dest = RectF(
                    x.toFloat(),
                    bitmapTop.toFloat(),
                    (x + panel.width).toFloat(),
                    (bitmapTop + panel.height).toFloat(),
                )
                canvas.drawBitmap(panel.bitmap, null, dest, null)
                canvas.drawRect(dest, border)
            }
            y += labelH + rowH + gap
        }

        val dir = stitchDir().apply { mkdirs() }
        val file = File(dir, "folder_deadspace_audit.png")
        FileOutputStream(file).use { out.compress(Bitmap.CompressFormat.PNG, 100, it) }
        out.recycle()
        return file
    }

    @Test
    fun folderDeadspaceVisualAuditGeneratesSideBySidePngAndVerifiesOverlayHeights() {
        var scene by mutableStateOf(DeadspaceScene.LARGE_2X2)
        var hostView: View? = null
        val loadAppIcon = auditIconLoader()

        composeRule.setContent {
            hostView = LocalView.current
            ZenithTheme(themeMode = ThemeMode.DARK, useDynamicColor = false) {
                DeadspaceAuditScene(scene = scene, loadAppIcon = loadAppIcon)
            }
        }
        composeRule.waitForIdle()

        val crops = linkedMapOf<DeadspaceScene, Bitmap>()
        for (target in DeadspaceScene.entries) {
            composeRule.runOnIdle { scene = target }
            composeRule.waitForIdle()
            val view = hostView ?: error("Missing host view")
            val root = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
            view.rootView.draw(Canvas(root))
            val tag = if (target.isOverlay) "folder_overlay_surface" else "deadspace_capture"
            val crop = cropNode(root, tag)
            crops[target] = crop
            println(
                "DEADSPACE_PNG ${target.name} crop=${crop.width}x${crop.height}px sampledColors=${sampledColorCount(crop)}",
            )
            assertTrue("${target.name} should render a nonblank glass scene", sampledColorCount(crop) > 8)
        }

        val overlay3Height = crops.getValue(DeadspaceScene.OVERLAY_3).height
        val overlay8Height = crops.getValue(DeadspaceScene.OVERLAY_8).height
        println("DEADSPACE_OVERLAY_HEIGHTS 3apps=${overlay3Height}px 8apps=${overlay8Height}px")
        assertTrue("the 3-app overlay should hug one grid row instead of using the old hollow floor", overlay3Height < overlay8Height)

        val audit = writeFolderDeadspaceAuditPng(crops)
        println("DEADSPACE_PNG_OUTPUT ${audit.absolutePath} bytes=${audit.length()}")
        assertTrue("folder dead-space audit PNG should exist at ${audit.absolutePath}", audit.exists() && audit.length() > 20_000L)
    }

    private fun innerWOrZero(v: Float) = v

}