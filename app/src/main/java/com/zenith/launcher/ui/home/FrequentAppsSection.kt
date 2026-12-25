package com.zenith.launcher.ui.home

import android.graphics.Rect
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zenith.launcher.model.AppInfo
import com.zenith.launcher.model.AppLabelFontSize
import com.zenith.launcher.model.GlassIconStyle
import com.zenith.launcher.ui.components.AppIconView
import com.zenith.launcher.ui.components.LiquidGlassProminence
import com.zenith.launcher.ui.components.LiquidGlassSurface
import com.zenith.launcher.ui.components.springPressScale
import com.zenith.launcher.ui.components.toAndroidRect
import com.zenith.launcher.util.LoadedAppIcon

/**
 * Dedicated Liquid Glass section pinned beneath the Home & Secondary page grids,
 * displaying the user's most frequently used apps across all page layouts.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun FrequentAppsGlassSection(
    apps: List<AppInfo>,
    showIcons: Boolean,
    liquidGlassEnabled: Boolean,
    glassIconStyle: GlassIconStyle,
    unreadCounts: Map<String, Int>,
    loadAppIcon: suspend (AppInfo) -> LoadedAppIcon?,
    onAppClick: (AppInfo, Rect?) -> Unit,
    onAppLongClick: (AppInfo) -> Unit,
    modifier: Modifier = Modifier,
    labelFontSize: AppLabelFontSize = AppLabelFontSize.MEDIUM,
) {
    if (apps.isEmpty()) return
    val haptics = LocalHapticFeedback.current
    val compact = apps.size >= 5

    LiquidGlassSurface(
        shape = RoundedCornerShape(24.dp),
        prominence = LiquidGlassProminence.SUBTLE,
        enabled = liquidGlassEnabled,
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
        ) {
            Text(
                text = "FREQUENTLY USED",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 9.5.sp,
                    lineHeight = 11.sp,
                    letterSpacing = 1.2.sp,
                    fontWeight = FontWeight.SemiBold,
                    shadow = Shadow(
                        color = Color.Black.copy(alpha = 0.65f),
                        offset = Offset(0f, 1f),
                        blurRadius = 4f,
                    ),
                ),
                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.78f),
            )

            Spacer(modifier = Modifier.height(8.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                apps.forEach { app ->
                    val interactionSource = remember(app.componentKey) { MutableInteractionSource() }
                    var bounds by remember(app.componentKey) { mutableStateOf<Rect?>(null) }
                    val unread = unreadCounts[app.packageName] ?: 0

                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                        modifier = Modifier
                            .weight(1f)
                            .onGloballyPositioned { coords -> bounds = coords.toAndroidRect() }
                            .springPressScale(interactionSource, pressedScale = 0.91f)
                            .clip(RoundedCornerShape(14.dp))
                            .combinedClickable(
                                interactionSource = interactionSource,
                                indication = null,
                                onClick = { onAppClick(app, bounds) },
                                onLongClick = {
                                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                    onAppLongClick(app)
                                },
                            )
                            .padding(horizontal = 4.dp, vertical = 4.dp),
                    ) {
                        if (showIcons) {
                            Box {
                                AppIconView(
                                    app = app,
                                    loadIcon = loadAppIcon,
                                    size = labelFontSize.frequentIconSizeDp(compact).dp,
                                    glassStyle = glassIconStyle,
                                )
                                if (unread > 0) {
                                    UnreadGlassDot(
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .offset(x = 2.dp, y = (-2).dp),
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(5.dp))
                        }

                        Text(
                            text = app.displayLabel,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = labelFontSize.frequentLabelSp(compact).sp,
                                lineHeight = labelFontSize.frequentLineHeightSp(compact).sp,
                                fontWeight = FontWeight.SemiBold,
                                shadow = Shadow(
                                    color = Color.Black.copy(alpha = 0.78f),
                                    offset = Offset(0f, 1.4f),
                                    blurRadius = 5f,
                                ),
                            ),
                            color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.98f),
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }
        }
    }
}
