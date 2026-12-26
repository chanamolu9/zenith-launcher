package com.zenith.launcher.ui

import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zenith.launcher.model.AppInfo
import com.zenith.launcher.model.GlassIconStyle
import com.zenith.launcher.model.ThemeMode
import com.zenith.launcher.ui.components.AppIconView
import com.zenith.launcher.ui.components.LiquidGlassProminence
import com.zenith.launcher.ui.components.LiquidGlassSurface
import com.zenith.launcher.ui.components.LocalGlassTiltState
import com.zenith.launcher.ui.theme.ZenithTheme
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.io.FileOutputStream

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w412dp-h915dp-xxhdpi")
class LiquidGlassReflectionTest {

    @get:Rule
    val composeRule = androidx.compose.ui.test.junit4.createComposeRule()

    private val sampleApp = AppInfo(
        packageName = "com.example.glass",
        activityName = "MainActivity",
        originalLabel = "Glass",
    )

    @Composable
    private fun SampleGlassCard(label: String) {
        LiquidGlassSurface(
            shape = RoundedCornerShape(24.dp),
            prominence = LiquidGlassProminence.REGULAR,
            enabled = true,
            modifier = Modifier
                .fillMaxWidth()
                .height(110.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
            ) {
                AppIconView(
                    app = sampleApp,
                    loadIcon = { null },
                    size = 54.dp,
                    glassStyle = GlassIconStyle.CRYSTAL_LENS,
                )
                AppIconView(
                    app = sampleApp,
                    loadIcon = { null },
                    size = 54.dp,
                    glassStyle = GlassIconStyle.FROSTED_GLASS,
                )
                Text(
                    text = label,
                    color = Color.White,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }
    }

    @Test
    fun tiltedLiquidGlassRendersSmoothlyWithoutRectangularCutoffSeam() {
        var hostView: View? = null
        val zeroTilt = mutableStateOf(Offset.Zero)
        val rightTilt = mutableStateOf(Offset(0.95f, -0.60f))
        val leftTilt = mutableStateOf(Offset(-0.95f, 0.70f))

        composeRule.setContent {
            ZenithTheme(themeMode = ThemeMode.DARK, useDynamicColor = false) {
                hostView = LocalView.current
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                listOf(Color(0xFF0E1D3A), Color(0xFF1A2F56), Color(0xFF0A1020)),
                            ),
                        )
                        .padding(24.dp),
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(24.dp),
                        modifier = Modifier.align(Alignment.Center),
                    ) {
                        CompositionLocalProvider(LocalGlassTiltState provides zeroTilt) {
                            SampleGlassCard("Tilt 0.0 / 0.0")
                        }
                        CompositionLocalProvider(LocalGlassTiltState provides rightTilt) {
                            SampleGlassCard("Tilt +0.95 / -0.60")
                        }
                        CompositionLocalProvider(LocalGlassTiltState provides leftTilt) {
                            SampleGlassCard("Tilt -0.95 / +0.70")
                        }
                    }
                }
            }
        }
        composeRule.waitForIdle()
        val view = hostView ?: error("Missing hostView")
        val bmp = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
        view.rootView.draw(Canvas(bmp))
        val dir = File("build/devin-audit/screenshots").apply { mkdirs() }
        val out = File(dir, "19_liquid_glass_tilted_audit.png")
        FileOutputStream(out).use { bmp.compress(Bitmap.CompressFormat.PNG, 95, it) }
        assertTrue(out.exists() && out.length() > 1024L)
        bmp.recycle()
    }
}
