package com.zenith.launcher.ui.theme

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Single source of truth for Zenith's unified cross-screen shape scale,
 * scrim opacities, theme-aware Liquid Glass fills, and overlay headers.
 */
object ZenithShapes {
    val Pill = RoundedCornerShape(999.dp)
    val CardCompact = RoundedCornerShape(18.dp)
    val Section = RoundedCornerShape(24.dp)
    val Dialog = RoundedCornerShape(28.dp)
}

object ZenithTokens {
    /** Browse overlay scrim (App Drawer) — keeps the live sky/wallpaper vibrant while readable. */
    fun scrimAlphaBrowse(isDark: Boolean, hasBackdrop: Boolean): Float = when {
        !hasBackdrop -> 0.94f
        isDark -> 0.42f
        else -> 0.78f
    }

    /** Work overlay scrim (Settings & Quick Notes) — calm smoked glass; opens up on Look & Weather preview. */
    fun scrimAlphaWork(
        isDark: Boolean,
        hasBackdrop: Boolean = true,
        showcaseBackdrop: Boolean = false,
    ): Float = when {
        !hasBackdrop -> 0.96f
        !isDark -> if (showcaseBackdrop) 0.72f else 0.86f
        showcaseBackdrop -> 0.44f
        else -> 0.58f
    }

    /** Theme-aware frosted backdrop fill used by LiquidGlassSurface across every screen. */
    fun glassFill(colorScheme: ColorScheme, isDark: Boolean, alpha: Float): Color {
        val base = if (isDark) colorScheme.surfaceContainerLowest else colorScheme.surface
        return base.copy(alpha = alpha)
    }

    /** Luminous frosted top-to-bottom sheen brush layered over glass fills so dark/AMOLED stays frosty. */
    fun glassFrostSheenBrush(isDark: Boolean, sheer: Boolean = false): androidx.compose.ui.graphics.Brush {
        val topAlpha = if (isDark) (if (sheer) 0.11f else 0.14f) else (if (sheer) 0.34f else 0.46f)
        val bottomAlpha = if (isDark) (if (sheer) 0.03f else 0.05f) else (if (sheer) 0.14f else 0.22f)
        return androidx.compose.ui.graphics.Brush.verticalGradient(
            colors = listOf(
                Color.White.copy(alpha = topAlpha),
                Color.White.copy(alpha = bottomAlpha),
            ),
        )
    }

    /** Specular rim border brush (bright top lip tapering to subtle bottom edge). */
    fun glassRimBrush(isDark: Boolean): androidx.compose.ui.graphics.Brush =
        androidx.compose.ui.graphics.Brush.verticalGradient(
            colors = if (isDark) {
                listOf(
                    Color.White.copy(alpha = 0.28f),
                    Color.White.copy(alpha = 0.10f),
                )
            } else {
                listOf(
                    Color.White.copy(alpha = 0.78f),
                    Color.Black.copy(alpha = 0.12f),
                )
            },
        )
}

/** Consistent header shared across overlay screens (Settings, Quick Notes, submenus). */
@Composable
fun ZenithOverlayHeader(
    title: String,
    backContentDescription: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    trailing: @Composable RowScope.() -> Unit = {},
) {
    val contentColor = MaterialTheme.colorScheme.onBackground
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 10.dp),
    ) {
        IconButton(onClick = onBack) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                contentDescription = backContentDescription,
                tint = contentColor,
            )
        }
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge.copy(
                fontWeight = FontWeight.SemiBold,
                letterSpacing = (-0.25).sp,
            ),
            color = contentColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        trailing()
    }
}
