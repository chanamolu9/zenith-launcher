package com.zenith.launcher.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.zenith.launcher.model.ThemeMode

private val ZenithLightColorScheme = lightColorScheme(
    primary = Color(0xFF28559A),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFD8E4F8),
    onPrimaryContainer = Color(0xFF0A244D),
    secondary = Color(0xFF535E70),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFE5EAF2),
    onSecondaryContainer = Color(0xFF1B2432),
    background = Color(0xFFF7F7F9),
    onBackground = Color(0xFF141519),
    surface = Color(0xFFF7F7F9),
    onSurface = Color(0xFF141519),
    surfaceVariant = Color(0xFFE9ECF2),
    onSurfaceVariant = Color(0xFF4B5160),
    outline = Color(0xFFCBCFD8),
    outlineVariant = Color(0xFFE1E4EC),
)

private val ZenithDarkColorScheme = darkColorScheme(
    primary = Color(0xFF9AC0FF),
    onPrimary = Color(0xFF092854),
    primaryContainer = Color(0xFF1C3B6B),
    onPrimaryContainer = Color(0xFFDCE8FF),
    secondary = Color(0xFFBCC6D8),
    onSecondary = Color(0xFF242E3E),
    secondaryContainer = Color(0xFF252A34),
    onSecondaryContainer = Color(0xFFDDE3EE),
    background = Color(0xFF101216),
    onBackground = Color(0xFFF2F3F7),
    surface = Color(0xFF101216),
    onSurface = Color(0xFFF2F3F7),
    surfaceVariant = Color(0xFF1C2028),
    onSurfaceVariant = Color(0xFFA7AFBE),
    outline = Color(0xFF3A404D),
    outlineVariant = Color(0xFF232833),
)

private val ZenithAmoledColorScheme = ZenithDarkColorScheme.copy(
    background = Color(0xFF000000),
    surface = Color(0xFF000000),
    surfaceContainerLowest = Color(0xFF000000),
    surfaceContainerLow = Color(0xFF090A0D),
    surfaceContainer = Color(0xFF111318),
    surfaceContainerHigh = Color(0xFF181B22),
    surfaceContainerHighest = Color(0xFF21252E),
    surfaceVariant = Color(0xFF14171E),
)

val ZenithTypography = Typography(
    displayLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Light,
        fontSize = 60.sp,
        lineHeight = 64.sp,
        letterSpacing = (-1.5).sp,
    ),
    headlineMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 24.sp,
        lineHeight = 30.sp,
        letterSpacing = (-0.3).sp,
    ),
    titleLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 21.sp,
        lineHeight = 28.sp,
        letterSpacing = 0.sp,
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 16.sp,
        lineHeight = 22.sp,
        letterSpacing = 0.1.sp,
    ),
    bodyLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 16.sp,
        lineHeight = 22.sp,
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp,
    ),
    labelMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.4.sp,
    ),
)

@Composable
fun isThemeDark(themeMode: ThemeMode): Boolean = when (themeMode) {
    ThemeMode.LIGHT -> false
    ThemeMode.DARK, ThemeMode.AMOLED -> true
    ThemeMode.SYSTEM -> isSystemInDarkTheme()
}

@Composable
fun ZenithTheme(
    themeMode: ThemeMode,
    useDynamicColor: Boolean,
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val darkTheme = isThemeDark(themeMode)
    val supportsDynamic = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

    val colorScheme = when {
        useDynamicColor && supportsDynamic -> {
            val base = if (darkTheme) {
                dynamicDarkColorScheme(context)
            } else {
                dynamicLightColorScheme(context)
            }
            if (themeMode == ThemeMode.AMOLED) {
                base.copy(
                    background = Color.Black,
                    surface = Color.Black,
                    surfaceContainerLowest = Color.Black,
                    surfaceContainerLow = Color(0xFF0A0A0C),
                    surfaceContainer = Color(0xFF121316),
                )
            } else {
                base
            }
        }
        themeMode == ThemeMode.AMOLED -> ZenithAmoledColorScheme
        darkTheme -> ZenithDarkColorScheme
        else -> ZenithLightColorScheme
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = ZenithTypography,
        content = content,
    )
}
