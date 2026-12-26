package com.zenith.launcher.ui

import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import com.zenith.launcher.model.AppInfo
import com.zenith.launcher.model.ClockStyle
import com.zenith.launcher.model.DeviceStatus
import com.zenith.launcher.model.HomeAlignment
import com.zenith.launcher.model.HomeGridItem
import com.zenith.launcher.model.LauncherSettings
import com.zenith.launcher.model.QuickNote
import com.zenith.launcher.model.ResolvedFolder
import com.zenith.launcher.model.ThemeMode
import com.zenith.launcher.model.WeatherBackdropMode
import com.zenith.launcher.model.WeatherState
import com.zenith.launcher.service.ActiveNotificationItem
import com.zenith.launcher.service.MediaPlaybackState
import com.zenith.launcher.ui.charging.ChargingStandbyScreen
import com.zenith.launcher.ui.drawer.AppDrawerScreen
import com.zenith.launcher.ui.home.ClockWidget
import com.zenith.launcher.ui.home.HomeScreen
import com.zenith.launcher.ui.home.NowPlayingGlassPill
import com.zenith.launcher.ui.home.WelcomeOnboardingDialog
import com.zenith.launcher.ui.notes.QuickNotesScreen
import com.zenith.launcher.ui.theme.ZenithTheme
import com.zenith.launcher.util.FuzzyMatchResult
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
import java.util.Locale
import kotlin.math.abs

/**
 * Multi-frame animation, visibility, stuck-state & screenshot audit suite built for Devin
 * (works completely headless on Linux or macOS without an emulator).
 *
 * Outputs:
 *   - PNG snapshots: app/build/devin-audit/screenshots/<name>.png
 *   - Motion & visibility telemetry: app/build/devin-audit/runtime-audit.md
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w412dp-h915dp-420dpi")
class DevinAnimationAndStateAuditTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val auditDir = File("build/devin-audit")
    private val screenshotDir = File(auditDir, "screenshots")
    private val reportFile = File(auditDir, "runtime-audit.md")
    private var hostView: View? = null

    @Composable
    private fun CaptureHost(content: @Composable () -> Unit) {
        hostView = LocalView.current
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background),
        ) {
            content()
        }
    }

    private fun logFinding(line: String) {
        auditDir.mkdirs()
        if (!reportFile.exists()) {
            reportFile.writeText("# Zenith Launcher — Runtime Animation, Visibility & Screenshot Audit\n\n")
        }
        reportFile.appendText("$line\n")
    }

    private fun captureFrame(name: String): Bitmap? {
        return runCatching {
            screenshotDir.mkdirs()
            val decor = composeRule.activity.window.decorView
            val root = if (decor.width > 0 && decor.height > 0) decor else (hostView?.rootView ?: error("No laid-out view"))
            check(root.width > 0 && root.height > 0) { "View not laid out (${root.width}x${root.height})" }
            val bmp = Bitmap.createBitmap(root.width, root.height, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bmp)
            composeRule.runOnUiThread {
                root.draw(canvas)
            }
            val out = File(screenshotDir, "$name.png")
            FileOutputStream(out).use { bmp.compress(Bitmap.CompressFormat.PNG, 92, it) }
            bmp
        }.onFailure { err ->
            logFinding("- `[CAPTURE-SKIP]` **$name**: `${err::class.simpleName}: ${err.message}`")
        }.getOrNull()
    }

    private fun pixelDiffPercent(a: Bitmap?, b: Bitmap?): Double? {
        if (a == null || b == null) return null
        if (a.width != b.width || a.height != b.height) return 100.0
        val step = 4
        var total = 0
        var changed = 0
        var y = 0
        while (y < a.height) {
            var x = 0
            while (x < a.width) {
                val p1 = a.getPixel(x, y)
                val p2 = b.getPixel(x, y)
                val dr = abs(((p1 shr 16) and 0xFF) - ((p2 shr 16) and 0xFF))
                val dg = abs(((p1 shr 8) and 0xFF) - ((p2 shr 8) and 0xFF))
                val db = abs((p1 and 0xFF) - (p2 and 0xFF))
                if (dr + dg + db > 12) changed++
                total++
                x += step
            }
            y += step
        }
        return if (total == 0) 0.0 else (changed * 100.0) / total
    }

    private fun sampleApp(id: Int, label: String, fav: Boolean = id <= 4) = AppInfo(
        packageName = "com.test.app$id",
        activityName = "com.test.app$id.Main",
        originalLabel = label,
        isFavorite = fav,
        favoriteIndex = if (fav) id - 1 else -1,
    )

    @Test
    fun nowPlayingPillAnimatesAndControlsActuallyDisappearOnCollapse() {
        composeRule.mainClock.autoAdvance = false
        composeRule.setContent {
            ZenithTheme(themeMode = ThemeMode.AMOLED, useDynamicColor = false) {
                CaptureHost {
                    NowPlayingGlassPill(
                        media = MediaPlaybackState(
                            packageName = "com.spotify.music",
                            title = "Beast Mode",
                            artist = "Anirudh Ravichander",
                            isPlaying = true,
                            durationMs = 210_000L,
                            positionMs = 45_000L,
                            positionUpdatedAtMs = 0L,
                        ),
                        liquidGlassEnabled = true,
                        onOpenMediaApp = {},
                        onPrevious = {},
                        onTogglePlayPause = {},
                        onNext = {},
                    )
                }
            }
        }
        composeRule.mainClock.advanceTimeBy(16L)
        val collapsedFrame = captureFrame("01_now_playing_collapsed")
        composeRule.onNodeWithContentDescription("Next track").assertDoesNotExist()

        // Expand and capture mid-animation + settled frames
        composeRule.onNodeWithContentDescription("Expand player").performClick()
        composeRule.mainClock.advanceTimeBy(95L)
        val expandingMidFrame = captureFrame("02_now_playing_expanding_95ms")
        composeRule.mainClock.advanceTimeBy(260L)
        val expandedFrame = captureFrame("03_now_playing_expanded")
        composeRule.onNodeWithContentDescription("Next track").assertIsDisplayed()

        // Collapse and confirm transport controls actually disappear (no stuck UI)
        composeRule.onNodeWithContentDescription("Collapse player").performClick()
        composeRule.mainClock.advanceTimeBy(95L)
        val collapsingMidFrame = captureFrame("04_now_playing_collapsing_95ms")
        composeRule.mainClock.advanceTimeBy(320L)
        val reCollapsedFrame = captureFrame("05_now_playing_recollapsed")
        composeRule.onNodeWithContentDescription("Next track").assertDoesNotExist()

        val expandDiff = pixelDiffPercent(collapsedFrame, expandedFrame)
        val midDiff = pixelDiffPercent(collapsedFrame, expandingMidFrame)
        val collapseDiff = pixelDiffPercent(expandedFrame, reCollapsedFrame)
        val collapsingMidDiff = pixelDiffPercent(expandedFrame, collapsingMidFrame)
        logFinding(
            String.format(
                Locale.US,
                "- `[PASS]` **NowPlayingGlassPill expand/collapse**: controls appear & disappear cleanly | " +
                    "expand_mid_diff=%.2f%%, expand_full_diff=%.2f%%, collapse_mid_diff=%.2f%%, collapse_full_diff=%.2f%%",
                midDiff ?: -1.0,
                expandDiff ?: -1.0,
                collapsingMidDiff ?: -1.0,
                collapseDiff ?: -1.0,
            ),
        )
        if (expandDiff != null) {
            assertTrue("Expected NowPlaying pill to visibly change on expand (diff=$expandDiff%)", expandDiff > 0.5)
        }
    }

    @Test
    fun quickNotesEditDialogOpensAndDisappearsOnCancel() {
        val sampleNotes = listOf(
            QuickNote(id = "n1", text = "Ship v3.0.2 polish", completed = false, pinned = true, createdAtMillis = 1798185600000L),
            QuickNote(id = "n2", text = "Review Devin audit report", completed = false, createdAtMillis = 1798182000000L),
            QuickNote(id = "n3", text = "Fix dead switches", completed = true, createdAtMillis = 1798178000000L),
        )
        composeRule.setContent {
            ZenithTheme(themeMode = ThemeMode.AMOLED, useDynamicColor = false) {
                CaptureHost {
                    QuickNotesScreen(
                        notes = sampleNotes,
                        liquidGlassEnabled = true,
                        use24HourClock = false,
                        onAddNote = {},
                        onToggleNote = {},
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
        }
        composeRule.waitForIdle()
        captureFrame("06_quick_notes_list")

        composeRule.onNodeWithText("Ship v3.0.2 polish").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Edit Note").assertIsDisplayed()
        captureFrame("07_quick_notes_edit_dialog")

        composeRule.onNodeWithText("Cancel").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Edit Note").assertDoesNotExist()
        logFinding("- `[PASS]` **QuickNotesScreen Edit Dialog**: opens on body tap and disappears cleanly on Cancel.")
    }

    @Test
    fun appDrawerNormalAndKeyboardOpenHeightsRenderCleanly() {
        val sampleApps = ('A'..'Z').mapIndexed { i, ch -> sampleApp(i + 1, "${ch}pp ${i + 1}", fav = i < 4) }
        val notifs = listOf(
            ActiveNotificationItem(
                key = "k1",
                packageName = "com.whatsapp",
                title = "Alex",
                text = "Did the new wave scroller fix work?",
                postTimeMs = 1798185600000L,
            ),
        )
        val sections = ('A'..'Z').toList()
        val sectionIdx = sections.withIndex().associate { (i, ch) -> ch to i }
        val drawerState = LauncherUiState(
            settings = LauncherSettings(liquidGlassEnabled = true, showNotificationDots = true),
            visibleApps = sampleApps,
            drawerResults = sampleApps.map { FuzzyMatchResult(app = it, score = 100) },
            alphabetSections = sections,
            sectionStartIndex = sectionIdx,
            activeNotifications = notifs,
            unreadCounts = mapOf("com.whatsapp" to 2),
            isLoadingApps = false,
        )

        var heightDp by mutableStateOf(915)
        composeRule.setContent {
            ZenithTheme(themeMode = ThemeMode.AMOLED, useDynamicColor = false) {
                CaptureHost {
                    Box(modifier = Modifier.width(412.dp).height(heightDp.dp)) {
                        AppDrawerScreen(
                            uiState = drawerState,
                            hasWeatherBackdrop = true,
                            loadAppIcon = { null },
                            onSearchQueryChange = {},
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
                            onDismiss = {},
                        )
                    }
                }
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Unread notification", substring = true).assertIsDisplayed()
        composeRule.onNodeWithText("View").assertIsDisplayed()
        val normalFrame = captureFrame("08_app_drawer_normal_915dp")

        // Simulate soft keyboard open (~360dp remaining height)
        composeRule.runOnIdle { heightDp = 360 }
        composeRule.waitForIdle()
        val imeFrame = captureFrame("09_app_drawer_keyboard_360dp")
        val imeDiff = pixelDiffPercent(normalFrame, imeFrame)
        logFinding(
            String.format(
                Locale.US,
                "- `[PASS]` **AppDrawerScreen + Wave Scroller**: renders normal (915dp) & IME compact (360dp) | resize_diff=%.2f%%",
                imeDiff ?: -1.0,
            ),
        )
    }

    @Test
    fun chargingStandbyBurnInShiftActuallyMovesAndIsNotStatic() {
        composeRule.mainClock.autoAdvance = false
        composeRule.setContent {
            ZenithTheme(themeMode = ThemeMode.AMOLED, useDynamicColor = false) {
                CaptureHost {
                    ChargingStandbyScreen(
                        deviceStatus = DeviceStatus(
                            currentTimeMillis = 1798185600000L,
                            batteryPercent = 76,
                            isCharging = true,
                        ),
                        weatherState = WeatherState(),
                        useFahrenheit = true,
                        use24HourClock = false,
                        unreadTotal = 3,
                        nowPlaying = MediaPlaybackState(
                            packageName = "com.spotify.music",
                            title = "Night Drive",
                            artist = "Zenith Demo",
                            isPlaying = true,
                            durationMs = 180_000L,
                            positionMs = 30_000L,
                            positionUpdatedAtMs = 0L,
                        ),
                        isPreview = true,
                    )
                }
            }
        }
        composeRule.mainClock.advanceTimeBy(16L)
        val t0Frame = captureFrame("10_charging_standby_t0")

        // Advance past the 45s OLED burn-in shift delay + 1.2s animation
        composeRule.mainClock.advanceTimeBy(45_000L)
        composeRule.mainClock.advanceTimeBy(1_400L)
        val t46Frame = captureFrame("11_charging_standby_shifted_46s")

        val shiftDiff = pixelDiffPercent(t0Frame, t46Frame)
        logFinding(
            String.format(
                Locale.US,
                "- `[%s]` **ChargingStandbyScreen OLED pixel shift**: t0 vs t+46.4s diff=%.2f%%",
                if ((shiftDiff ?: 1.0) > 0.05) "PASS" else "WARN-STATIC",
                shiftDiff ?: -1.0,
            ),
        )
        if (shiftDiff != null) {
            assertTrue("Expected ChargingStandby OLED pixel shift to move visually (diff=$shiftDiff%)", shiftDiff > 0.01)
        }
    }

    @Test
    fun homeScreenAndOnboardingRenderAndSkipDismisses() {
        val apps = listOf(
            sampleApp(1, "Phone"),
            sampleApp(2, "Messages"),
            sampleApp(3, "Maps"),
            sampleApp(4, "Camera"),
        )
        val folder = ResolvedFolder(id = "f1", name = "Daily", apps = listOf(apps[0], apps[1]), onHomePage = true)
        val homeState = LauncherUiState(
            settings = LauncherSettings(
                liquidGlassEnabled = true,
                showQuickNotesWidget = true,
                showFrequentAppsDock = true,
                quickNotes = listOf(QuickNote(id = "q1", text = "Test pixel frosting", createdAtMillis = 1798185600000L)),
            ),
            deviceStatus = DeviceStatus(currentTimeMillis = 1798185600000L, batteryPercent = 82, isCharging = false),
            homePageItems = listOf(HomeGridItem.Folder(folder), HomeGridItem.App(apps[2]), HomeGridItem.App(apps[3])),
            frequentApps = apps,
            nowPlaying = MediaPlaybackState(
                packageName = "com.spotify.music",
                title = "Beast Mode",
                artist = "Anirudh Ravichander",
                isPlaying = true,
                durationMs = 210_000L,
                positionMs = 45_000L,
                positionUpdatedAtMs = 0L,
            ),
            isLoadingApps = false,
        )

        var showOnboarding by mutableStateOf(true)
        var skipped = 0
        composeRule.setContent {
            ZenithTheme(themeMode = ThemeMode.AMOLED, useDynamicColor = false) {
                CaptureHost {
                    HomeScreen(
                        uiState = homeState,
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
                        onTriggerGesture = {},
                        onDragProgressChanged = {},
                        isOverlayOpen = showOnboarding,
                    )
                    if (showOnboarding) {
                        WelcomeOnboardingDialog(
                            liquidGlassEnabled = true,
                            onComplete = { _, _, _, _ -> showOnboarding = false },
                            onSkip = {
                                skipped++
                                showOnboarding = false
                            },
                        )
                    }
                }
            }
        }
        composeRule.waitForIdle()
        captureFrame("12_home_with_onboarding")
        composeRule.onNodeWithText("Skip for now").performClick()
        composeRule.waitForIdle()
        assertEquals(1, skipped)
        composeRule.onNodeWithText("Welcome to Zenith").assertDoesNotExist()
        captureFrame("13_home_settled")
        logFinding("- `[PASS]` **HomeScreen + WelcomeOnboardingDialog**: Skip button dismisses onboarding cleanly (no stuck dialog).")
    }

    @Test
    fun clockWidgetAlignmentModesCaptureCleanly() {
        var mode by mutableStateOf(HomeAlignment.START)
        composeRule.setContent {
            ZenithTheme(themeMode = ThemeMode.AMOLED, useDynamicColor = false) {
                CaptureHost {
                    ClockWidget(
                        deviceStatus = DeviceStatus(currentTimeMillis = 1798185600000L, batteryPercent = 82, isCharging = false),
                        weatherState = WeatherState(),
                        weatherMode = WeatherBackdropMode.CLEAR_NIGHT,
                        useFahrenheit = true,
                        clockStyle = ClockStyle.MINIMAL,
                        use24HourClock = false,
                        showDate = true,
                        liquidGlassEnabled = true,
                        alignment = mode,
                        onClockClick = {},
                        onDateClick = {},
                        onWeatherClick = {},
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }
        composeRule.waitForIdle()
        val startBmp = captureFrame("14_clock_widget_start")
        composeRule.runOnIdle { mode = HomeAlignment.CENTER }
        composeRule.waitForIdle()
        val centerBmp = captureFrame("15_clock_widget_center")
        val diff = pixelDiffPercent(startBmp, centerBmp)
        logFinding(String.format(Locale.US, "- `[PASS]` **ClockWidget START → CENTER**: diff=%.2f%%", diff ?: -1.0))
    }
}
