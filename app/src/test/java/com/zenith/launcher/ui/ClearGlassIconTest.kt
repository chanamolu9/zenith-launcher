package com.zenith.launcher.ui

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.view.View
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import com.zenith.launcher.data.LauncherBackupCodec
import com.zenith.launcher.data.SettingsRepository
import com.zenith.launcher.data.ZenithIconMemoryCache
import com.zenith.launcher.model.AppInfo
import com.zenith.launcher.model.GlassIconStyle
import com.zenith.launcher.model.LauncherSettings
import com.zenith.launcher.model.ThemeMode
import com.zenith.launcher.ui.components.AppIconView
import com.zenith.launcher.ui.components.LocalGlassTiltState
import com.zenith.launcher.ui.settings.GlassIconStyleChipRow
import com.zenith.launcher.ui.theme.ZenithTheme
import com.zenith.launcher.util.IconContour
import com.zenith.launcher.util.LoadedAppIcon
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.io.FileOutputStream
import java.util.UUID
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w412dp-h915dp-xxhdpi")
class ClearGlassIconTest {

    @get:Rule
    val composeRule = createComposeRule()

    private enum class AuditShape(val contour: IconContour) {
        SQUARE(IconContour.SQUIRCLE),
        CIRCLE(IconContour.CIRCLE),
        FREEFORM(IconContour.FREEFORM),
    }

    private data class CellSpec(
        val darkTheme: Boolean,
        val shape: AuditShape,
        val tilted: Boolean,
        val style: GlassIconStyle,
    )

    private val styles = listOf(
        GlassIconStyle.STANDARD,
        GlassIconStyle.CRYSTAL_LENS,
        GlassIconStyle.FROSTED_GLASS,
        GlassIconStyle.CLEAR_GLASS,
    )
    private val shapes = AuditShape.entries
    private val darkSky = Color(0xFF174A86)
    private val lightSky = Color(0xFFC8E4FA)
    private val translucencyBlue = Color(0xFF1558B8)
    private val translucencyGold = Color(0xFFE7B64A)

    @Test
    fun clearGlassEnumSettingsRepositoryAndBackupRoundTrip() = runTest {
        assertEquals("Clear Glass", GlassIconStyle.CLEAR_GLASS.label)
        assertEquals(GlassIconStyle.CRYSTAL_LENS, LauncherSettings().glassIconStyle)

        val backup = LauncherBackupCodec.exportToJson(
            LauncherSettings(glassIconStyle = GlassIconStyle.CLEAR_GLASS),
        )
        assertTrue(backup.contains("\"glassIconStyle\": \"CLEAR_GLASS\""))
        assertEquals(
            GlassIconStyle.CLEAR_GLASS,
            LauncherBackupCodec.importFromJson(backup)?.glassIconStyle,
        )

        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val dir = File(System.getProperty("java.io.tmpdir"), "zenith-clear-glass-${UUID.randomUUID()}")
        try {
            val dataStore = PreferenceDataStoreFactory.create(scope = scope) {
                File(dir, "settings.preferences_pb")
            }
            val repository = SettingsRepository(dataStore)
            repository.setGlassIconStyle(GlassIconStyle.CLEAR_GLASS)
            assertEquals(GlassIconStyle.CLEAR_GLASS, repository.settingsFlow.first().glassIconStyle)
        } finally {
            scope.cancel()
            dir.deleteRecursively()
        }
    }

    @Test
    fun clearGlassSettingsChipIsRenderedAndSelectable() {
        var selected: GlassIconStyle? = null
        composeRule.setContent {
            ZenithTheme(themeMode = ThemeMode.DARK, useDynamicColor = false) {
                GlassIconStyleChipRow(
                    selectedStyle = GlassIconStyle.CRYSTAL_LENS,
                    onStyleSelected = { selected = it },
                )
            }
        }

        composeRule.onNodeWithText("Clear").assertExists().performClick()
        composeRule.runOnIdle {
            assertEquals(GlassIconStyle.CLEAR_GLASS, selected)
        }
    }

    @Test
    fun clearGlassPixelsAreMonochromeTranslucentClippedAndTiltReactive() {
        val neutralTilt = mutableStateOf(Offset.Zero)
        val shiftedTilt = mutableStateOf(Offset(0.8f, -0.5f))
        seedIconCache()

        var hostView: View? = null
        composeRule.setContent {
            hostView = LocalView.current
            AuditScene(neutralTilt = neutralTilt, shiftedTilt = shiftedTilt)
        }
        composeRule.waitForIdle()

        val view = hostView ?: error("Missing host view")
        val root = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
        view.rootView.draw(Canvas(root))

        val crops = mutableMapOf<CellSpec, Bitmap>()
        for (dark in listOf(true, false)) {
            for (shape in shapes) {
                for (tilted in listOf(false, true)) {
                    for (style in styles) {
                        val spec = CellSpec(dark, shape, tilted, style)
                        crops[spec] = cropNode(root, tag(spec))
                    }
                }
            }
        }
        val transBlue = cropNode(root, "translucency_blue")
        val transGold = cropNode(root, "translucency_gold")

        // Zero halo overflow: exact corner pixels outside circle/squircle geometry retain the sky.
        val clearCircle = crops.getValue(CellSpec(true, AuditShape.CIRCLE, false, GlassIconStyle.CLEAR_GLASS))
        assertCornersRemain(clearCircle, darkSky, "dark clear circle")
        val clearSquareLight = crops.getValue(CellSpec(false, AuditShape.SQUARE, false, GlassIconStyle.CLEAR_GLASS))
        assertCornersRemain(clearSquareLight, lightSky, "light clear squircle")
        val clearFreeform = crops.getValue(CellSpec(true, AuditShape.FREEFORM, false, GlassIconStyle.CLEAR_GLASS))
        assertCornersRemain(clearFreeform, darkSky, "dark clear freeform")

        // Clear mode collapses saturated RGB into a luminance-preserving low-chroma glyph.
        for (dark in listOf(true, false)) {
            val standard = crops.getValue(CellSpec(dark, AuditShape.SQUARE, false, GlassIconStyle.STANDARD))
            val clear = crops.getValue(CellSpec(dark, AuditShape.SQUARE, false, GlassIconStyle.CLEAR_GLASS))
            val standardChroma = chroma(sampleFraction(standard, 0.25f, 0.50f))
            val clearChroma = chroma(sampleFraction(clear, 0.25f, 0.50f))
            assertTrue(
                "clear chroma $clearChroma should be dramatically below standard chroma $standardChroma (dark=$dark)",
                clearChroma < standardChroma * 0.25f && clearChroma < 42f,
            )
        }

        // The translucent plate/glyph composite is affected by the sky behind it.
        val blueInterior = sampleFraction(transBlue, 0.25f, 0.50f)
        val goldInterior = sampleFraction(transGold, 0.25f, 0.50f)
        assertTrue(
            "clear interior should change with backing sky: blue=${hex(blueInterior)} gold=${hex(goldInterior)}",
            colorDistance(blueInterior, goldInterior) > 18f,
        )

        // Sensor tilt changes the cached specular matrix in the draw phase.
        val neutral = crops.getValue(CellSpec(true, AuditShape.SQUARE, false, GlassIconStyle.CLEAR_GLASS))
        val shifted = crops.getValue(CellSpec(true, AuditShape.SQUARE, true, GlassIconStyle.CLEAR_GLASS))
        assertTrue(
            "tilted clear glass should alter the specular pixels",
            countMeaningfullyDifferentPixels(neutral, shifted, threshold = 5) >= 4,
        )

        val audit = writeAuditPng(crops)
        assertTrue("audit image should exist at ${audit.absolutePath}", audit.exists() && audit.length() > 10_000L)
    }

    private fun seedIconCache() {
        for (dark in listOf(true, false)) {
            for (shape in shapes) {
                for (tilted in listOf(false, true)) {
                    for (style in styles) {
                        val spec = CellSpec(dark, shape, tilted, style)
                        val app = app(spec)
                        ZenithIconMemoryCache.cache.put(app.componentKey, loadedIcon(shape))
                    }
                }
            }
        }
        for (key in listOf("translucency_blue", "translucency_gold")) {
            val app = AppInfo(
                packageName = "com.zenith.audit.$key",
                activityName = "MainActivity",
                originalLabel = key,
            )
            ZenithIconMemoryCache.cache.put(app.componentKey, loadedIcon(AuditShape.SQUARE))
        }
    }

    @Composable
    private fun AuditScene(
        neutralTilt: androidx.compose.runtime.State<Offset>,
        shiftedTilt: androidx.compose.runtime.State<Offset>,
    ) {
        Column(modifier = Modifier.fillMaxSize().background(Color(0xFF0B1020)).padding(8.dp)) {
            for (dark in listOf(true, false)) {
                ZenithTheme(
                    themeMode = if (dark) ThemeMode.DARK else ThemeMode.LIGHT,
                    useDynamicColor = false,
                ) {
                    Text(if (dark) "Dark sky" else "Light sky", color = Color.White)
                    for (shape in shapes) {
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            for (tilted in listOf(false, true)) {
                                for (style in styles) {
                                    val spec = CellSpec(dark, shape, tilted, style)
                                    CompositionLocalProvider(
                                        LocalGlassTiltState provides if (tilted) shiftedTilt else neutralTilt,
                                    ) {
                                        AuditCell(
                                            spec = spec,
                                            sky = if (dark) darkSky else lightSky,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                TranslucencyCell(tag = "translucency_blue", sky = translucencyBlue)
                TranslucencyCell(tag = "translucency_gold", sky = translucencyGold)
            }
        }
    }

    @Composable
    private fun AuditCell(spec: CellSpec, sky: Color) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(36.dp)
                .background(sky)
                .testTag(tag(spec)),
        ) {
            AppIconView(
                app = app(spec),
                loadIcon = { loadedIcon(spec.shape) },
                size = 36.dp,
                glassStyle = spec.style,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }

    @Composable
    private fun TranslucencyCell(tag: String, sky: Color) {
        ZenithTheme(themeMode = ThemeMode.LIGHT, useDynamicColor = false) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(36.dp)
                    .background(sky)
                    .testTag(tag),
            ) {
                val app = AppInfo(
                    packageName = "com.zenith.audit.$tag",
                    activityName = "MainActivity",
                    originalLabel = tag,
                )
                AppIconView(
                    app = app,
                    loadIcon = { loadedIcon(AuditShape.SQUARE) },
                    size = 36.dp,
                    glassStyle = GlassIconStyle.CLEAR_GLASS,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
    }

    private fun tag(spec: CellSpec): String =
        "cell_${spec.darkTheme}_${spec.shape}_${spec.tilted}_${spec.style}"

    private fun app(spec: CellSpec): AppInfo = AppInfo(
        packageName = "com.zenith.audit.${spec.darkTheme}.${spec.shape}.${spec.tilted}.${spec.style}",
        activityName = "MainActivity",
        originalLabel = "${spec.shape} ${spec.style}",
    )

    private fun loadedIcon(shape: AuditShape): LoadedAppIcon {
        val bitmap = when (shape) {
            AuditShape.SQUARE -> syntheticSquareBitmap()
            AuditShape.CIRCLE -> syntheticCircleBitmap()
            AuditShape.FREEFORM -> syntheticFreeformBitmap()
        }
        return LoadedAppIcon(
            bitmap = bitmap.asImageBitmap(),
            contour = shape.contour,
            cornerRadiusFraction = if (shape == AuditShape.SQUARE) 0.28f else 0.5f,
        )
    }

    private fun syntheticSquareBitmap(): Bitmap {
        val bmp = Bitmap.createBitmap(96, 96, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        paint.color = 0xFFE71935.toInt()
        canvas.drawRect(0f, 0f, 48f, 48f, paint)
        paint.color = 0xFF25D84F.toInt()
        canvas.drawRect(48f, 0f, 96f, 48f, paint)
        paint.color = 0xFF2455FF.toInt()
        canvas.drawRect(0f, 48f, 48f, 96f, paint)
        paint.color = 0xFFFFD326.toInt()
        canvas.drawRect(48f, 48f, 96f, 96f, paint)
        paint.color = 0xFFFFFFFF.toInt()
        canvas.drawCircle(48f, 48f, 17f, paint)
        return bmp
    }

    private fun syntheticCircleBitmap(): Bitmap {
        val bmp = Bitmap.createBitmap(96, 96, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        paint.color = 0xFFFF2E9A.toInt()
        canvas.drawCircle(48f, 48f, 46f, paint)
        paint.color = 0xFF00C8FF.toInt()
        canvas.drawCircle(61f, 42f, 27f, paint)
        paint.color = 0xFFFFF176.toInt()
        canvas.drawCircle(38f, 58f, 14f, paint)
        return bmp
    }

    private fun syntheticFreeformBitmap(): Bitmap {
        val bmp = Bitmap.createBitmap(96, 96, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        paint.color = 0xFFFF6A00.toInt()
        val path = Path().apply {
            moveTo(48f, 5f)
            lineTo(62f, 34f)
            lineTo(92f, 36f)
            lineTo(68f, 55f)
            lineTo(76f, 88f)
            lineTo(48f, 70f)
            lineTo(20f, 88f)
            lineTo(28f, 55f)
            lineTo(4f, 36f)
            lineTo(34f, 34f)
            close()
        }
        canvas.drawPath(path, paint)
        paint.color = 0xFF7C4DFF.toInt()
        canvas.drawCircle(48f, 48f, 15f, paint)
        return bmp
    }

    private fun cropNode(root: Bitmap, nodeTag: String): Bitmap {
        val bounds = composeRule.onNodeWithTag(nodeTag).getBoundsInRoot()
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

    private fun sampleFraction(bitmap: Bitmap, fx: Float, fy: Float): Int = bitmap.getPixel(
        ((bitmap.width - 1) * fx).roundToInt(),
        ((bitmap.height - 1) * fy).roundToInt(),
    )

    private fun chroma(pixel: Int): Float {
        val r = (pixel shr 16) and 0xFF
        val g = (pixel shr 8) and 0xFF
        val b = pixel and 0xFF
        return (max(max(r, g), b) - min(min(r, g), b)).toFloat()
    }

    private fun colorDistance(a: Int, b: Int): Float {
        val dr = ((a shr 16) and 0xFF) - ((b shr 16) and 0xFF)
        val dg = ((a shr 8) and 0xFF) - ((b shr 8) and 0xFF)
        val db = (a and 0xFF) - (b and 0xFF)
        return kotlin.math.sqrt((dr * dr + dg * dg + db * db).toFloat())
    }

    private fun hex(pixel: Int): String = Integer.toHexString(pixel)

    private fun assertCornersRemain(bitmap: Bitmap, expected: Color, label: String) {
        val expectedArgb = android.graphics.Color.argb(
            (expected.alpha * 255f).roundToInt(),
            (expected.red * 255f).roundToInt(),
            (expected.green * 255f).roundToInt(),
            (expected.blue * 255f).roundToInt(),
        )
        val pts = listOf(
            1 to 1,
            bitmap.width - 2 to 1,
            1 to bitmap.height - 2,
            bitmap.width - 2 to bitmap.height - 2,
        )
        for ((x, y) in pts) {
            val actual = bitmap.getPixel(x, y)
            assertTrue(
                "$label halo overflow at $x,$y: expected=${hex(expectedArgb)} actual=${hex(actual)}",
                colorDistance(actual, expectedArgb) <= 3f,
            )
        }
    }

    private fun countMeaningfullyDifferentPixels(a: Bitmap, b: Bitmap, threshold: Int): Int {
        var count = 0
        for (y in 0 until min(a.height, b.height)) {
            for (x in 0 until min(a.width, b.width)) {
                if (colorDistance(a.getPixel(x, y), b.getPixel(x, y)) >= threshold) count++
            }
        }
        return count
    }

    private fun writeAuditPng(crops: Map<CellSpec, Bitmap>): File {
        val first = crops.values.first()
        val cellW = first.width
        val cellH = first.height
        val gap = 8
        val labelW = 118
        val headerH = 58
        val columns = 8
        val rows = 6
        val outW = labelW + columns * cellW + (columns + 1) * gap
        val outH = headerH + rows * cellH + (rows + 1) * gap
        val out = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        canvas.drawColor(0xFF101622.toInt())
        val text = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFEAF2FF.toInt()
            textSize = 17f
        }
        val small = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFAFC3E8.toInt()
            textSize = 12.5f
        }
        canvas.drawText("Zenith Clear Glass audit — columns: neutral then tilted; each group Standard / Crystal / Frosted / Clear", 10f, 21f, text)
        canvas.drawText("Rows: dark square/circle/freeform, then light square/circle/freeform", 10f, 42f, small)

        val rowSpecs = mutableListOf<Pair<Boolean, AuditShape>>()
        for (dark in listOf(true, false)) for (shape in shapes) rowSpecs += dark to shape
        val columnSpecs = mutableListOf<Pair<Boolean, GlassIconStyle>>()
        for (tilted in listOf(false, true)) for (style in styles) columnSpecs += tilted to style

        columnSpecs.forEachIndexed { col, (tilted, style) ->
            val x = labelW + gap + col * (cellW + gap)
            canvas.drawText(if (tilted) "T ${shortStyle(style)}" else "N ${shortStyle(style)}", x.toFloat(), 54f, small)
        }
        rowSpecs.forEachIndexed { row, (dark, shape) ->
            val y = headerH + gap + row * (cellH + gap)
            canvas.drawText(if (dark) "dark" else "light", 10f, y + cellH * 0.42f, small)
            canvas.drawText(shape.name.lowercase(), 10f, y + cellH * 0.68f, small)
            columnSpecs.forEachIndexed { col, (tilted, style) ->
                val spec = CellSpec(dark, shape, tilted, style)
                val x = labelW + gap + col * (cellW + gap)
                canvas.drawBitmap(crops.getValue(spec), x.toFloat(), y.toFloat(), null)
            }
        }

        val dir = stitchDir().apply { mkdirs() }
        val file = File(dir, "clear_glass_icons_audit.png")
        FileOutputStream(file).use { out.compress(Bitmap.CompressFormat.PNG, 100, it) }
        out.recycle()
        return file
    }

    private fun shortStyle(style: GlassIconStyle): String = when (style) {
        GlassIconStyle.STANDARD -> "Std"
        GlassIconStyle.CRYSTAL_LENS -> "Crystal"
        GlassIconStyle.FROSTED_GLASS -> "Frost"
        GlassIconStyle.CLEAR_GLASS -> "Clear"
    }

    private fun stitchDir(): File = when {
        File("settings.gradle.kts").exists() -> File(".stitch")
        File("../settings.gradle.kts").exists() -> File("../.stitch")
        else -> File(".stitch")
    }
}
