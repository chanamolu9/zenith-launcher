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
    tertiary = Color(0xFF2B7A78),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFCDEEEB),
    onTertiaryContainer = Color(0xFF0A2F2D),
    background = Color(0xFFF6F7FA),
    onBackground = Color(0xFF10131A),
    surface = Color(0xFFF6F7FA),
    onSurface = Color(0xFF10131A),
    surfaceVariant = Color(0xFFE6EAF2),
    onSurfaceVariant = Color(0xFF3A4252),
    outline = Color(0xFFBCC3D0),
    outlineVariant = Color(0xFFDCE0EA),
)

private val ZenithDarkColorScheme = darkColorScheme(
    primary = Color(0xFF9AC5FF),
    onPrimary = Color(0xFF06234D),
    primaryContainer = Color(0xFF1C3B6B),
    onPrimaryContainer = Color(0xFFE4EEFF),
    secondary = Color(0xFFC4CEE0),
    onSecondary = Color(0xFF1F2938),
    secondaryContainer = Color(0xFF252B36),
    onSecondaryContainer = Color(0xFFE6ECF6),
    tertiary = Color(0xFF7DD3C8),
    onTertiary = Color(0xFF072B27),
    tertiaryContainer = Color(0xFF144741),
    onTertiaryContainer = Color(0xFFCFF5F0),
    background = Color(0xFF0E1117),
    onBackground = Color(0xFFFAFBFD),
    surface = Color(0xFF0E1117),
    onSurface = Color(0xFFFAFBFD),
    surfaceVariant = Color(0xFF1C212B),
    onSurfaceVariant = Color(0xFFC4CCD9),
    outline = Color(0xFF4A5263),
    outlineVariant = Color(0xFF2B313F),
)

private val ZenithAmoledColorScheme = ZenithDarkColorScheme.copy(
    background = Color(0xFF000000),
    surface = Color(0xFF000000),
    surfaceContainerLowest = Color(0xFF000000),
    surfaceContainerLow = Color(0xFF0B0D12),
    surfaceContainer = Color(0xFF13161E),
    surfaceContainerHigh = Color(0xFF1B1F29),
    surfaceContainerHighest = Color(0xFF242936),
    surfaceVariant = Color(0xFF161A24),
)

val ZenithTypography = Typography(
    displayLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Light,
        fontSize = 58.sp,
        lineHeight = 62.sp,
        letterSpacing = (-1.2).sp,
    ),
    displaySmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Light,
        fontSize = 36.sp,
        lineHeight = 42.sp,
        letterSpacing = (-0.5).sp,
    ),
    headlineMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 24.sp,
        lineHeight = 31.sp,
        letterSpacing = (-0.2).sp,
    ),
    titleLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 20.sp,
        lineHeight = 27.sp,
        letterSpacing = 0.sp,
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.5.sp,
        lineHeight = 23.sp,
        letterSpacing = 0.1.sp,
    ),
    bodyLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 16.sp,
        lineHeight = 23.sp,
        letterSpacing = 0.15.sp,
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 14.5.sp,
        lineHeight = 21.sp,
        letterSpacing = 0.15.sp,
    ),
    bodySmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 12.5.sp,
        lineHeight = 18.sp,
        letterSpacing = 0.2.sp,
    ),
    labelLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        lineHeight = 19.sp,
        letterSpacing = 0.15.sp,
    ),
    labelMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 12.5.sp,
        lineHeight = 17.sp,
        letterSpacing = 0.25.sp,
    ),
    labelSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        lineHeight = 15.sp,
        letterSpacing = 0.35.sp,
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
    ) {
        androidx.compose.runtime.CompositionLocalProvider(
            androidx.compose.material3.LocalContentColor provides colorScheme.onBackground,
            content = content,
        )
    }
}
