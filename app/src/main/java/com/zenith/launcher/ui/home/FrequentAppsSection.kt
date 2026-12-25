package com.zenith.launcher.ui.home

import android.graphics.Rect
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Search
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
 * Unified Liquid Glass Bottom Dock matching Figma Frame 1 ("Home Screen v2.4"):
 * Combines the optional FREQUENTLY USED 5-app strip and the Search + Voice Mic +
 * Control Center (`CC`) + App Drawer grid bar inside a single SUBTLE Liquid Glass
 * container — saving ~60dp of vertical space for the Home & Secondary grids.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun UnifiedHomeGlassDock(
    frequentApps: List<AppInfo>,
    showFrequentApps: Boolean,
    showIcons: Boolean,
    showVoiceMic: Boolean,
    liquidGlassEnabled: Boolean,
    glassIconStyle: GlassIconStyle,
    unreadCounts: Map<String, Int>,
    loadAppIcon: suspend (AppInfo) -> LoadedAppIcon?,
    onAppClick: (AppInfo, Rect?) -> Unit,
    onAppLongClick: (AppInfo) -> Unit,
    onOpenSearch: () -> Unit,
    onVoiceSearchClick: () -> Unit,
    onOpenControlCenter: () -> Unit,
    onOpenAppSwitcher: () -> Unit,
    onOpenDrawer: () -> Unit,
    modifier: Modifier = Modifier,
    labelFontSize: AppLabelFontSize = AppLabelFontSize.MEDIUM,
) {
    val haptics = LocalHapticFeedback.current
    val showFreqStrip = showFrequentApps && frequentApps.isNotEmpty()
    val displayedFreq = remember(frequentApps) { frequentApps.take(5) }
    val compact = displayedFreq.size >= 5

    val searchInteraction = remember { MutableInteractionSource() }
    val micInteraction = remember { MutableInteractionSource() }
    val ccInteraction = remember { MutableInteractionSource() }
    val drawerInteraction = remember { MutableInteractionSource() }

    LiquidGlassSurface(
        shape = RoundedCornerShape(26.dp),
        prominence = LiquidGlassProminence.SUBTLE,
        enabled = liquidGlassEnabled,
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp),
        ) {
            if (showFreqStrip) {
                Text(
                    text = "FREQUENTLY USED",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 9.sp,
                        lineHeight = 10.sp,
                        letterSpacing = 1.2.sp,
                        fontWeight = FontWeight.SemiBold,
                        shadow = Shadow(
                            color = Color.Black.copy(alpha = 0.65f),
                            offset = Offset(0f, 1f),
                            blurRadius = 4f,
                        ),
                    ),
                    color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.68f),
                    modifier = Modifier.padding(start = 4.dp, bottom = 4.dp),
                )

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    displayedFreq.forEach { app ->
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
                                .padding(horizontal = 1.dp, vertical = 1.dp),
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
                                Spacer(modifier = Modifier.height(2.dp))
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
                                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.96f),
                                textAlign = TextAlign.Center,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(7.dp))
            }

            // Integrated Search + Mic + CC (Control Center) + App Drawer Grid row
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(7.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                LiquidGlassSurface(
                    shape = RoundedCornerShape(999.dp),
                    prominence = LiquidGlassProminence.CLEAR,
                    enabled = liquidGlassEnabled,
                    interactive = true,
                    interactionSource = searchInteraction,
                    contentAlignment = Alignment.CenterStart,
                    modifier = Modifier
                        .weight(1f)
                        .height(38.dp)
                        .clickable(
                            interactionSource = searchInteraction,
                            indication = null,
                            onClick = onOpenSearch,
                        ),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 13.dp, end = 4.dp),
                    ) {
                        androidx.compose.material3.Icon(
                            imageVector = androidx.compose.material.icons.Icons.Rounded.Search,
                            contentDescription = "Search apps",
                            tint = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.68f),
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Search apps, math…",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.62f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        if (showVoiceMic) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(30.dp)
                                    .clip(androidx.compose.foundation.shape.CircleShape)
                                    .springPressScale(micInteraction, pressedScale = 0.88f)
                                    .clickable(
                                        interactionSource = micInteraction,
                                        indication = null,
                                        onClick = onVoiceSearchClick,
                                    ),
                            ) {
                                androidx.compose.material3.Icon(
                                    imageVector = androidx.compose.material.icons.Icons.Rounded.Mic,
                                    contentDescription = "Voice search",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(17.dp),
                                )
                            }
                        }
                    }
                }

                // CC (Control Center) pill — tap for Control Center, long-press for App Switcher
                LiquidGlassSurface(
                    shape = androidx.compose.foundation.shape.CircleShape,
                    prominence = LiquidGlassProminence.CLEAR,
                    enabled = liquidGlassEnabled,
                    interactive = true,
                    interactionSource = ccInteraction,
                    modifier = Modifier
                        .size(38.dp)
                        .combinedClickable(
                            interactionSource = ccInteraction,
                            indication = null,
                            onClick = onOpenControlCenter,
                            onLongClick = {
                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                onOpenAppSwitcher()
                            },
                        ),
                ) {
                    Text(
                        text = "CC",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.2.sp,
                        ),
                        color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.90f),
                    )
                }

                // 4-square App Drawer Grid button — tap for App Drawer, long-press for App Switcher
                LiquidGlassSurface(
                    shape = androidx.compose.foundation.shape.CircleShape,
                    prominence = LiquidGlassProminence.CLEAR,
                    enabled = liquidGlassEnabled,
                    interactive = true,
                    interactionSource = drawerInteraction,
                    modifier = Modifier
                        .size(38.dp)
                        .combinedClickable(
                            interactionSource = drawerInteraction,
                            indication = null,
                            onClick = onOpenDrawer,
                            onLongClick = {
                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                onOpenAppSwitcher()
                            },
                        ),
                ) {
                    androidx.compose.material3.Icon(
                        imageVector = androidx.compose.material.icons.Icons.Rounded.Apps,
                        contentDescription = "Open App Drawer",
                        tint = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.88f),
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }
    }
}

/**
 * Signature 4-pointed Google Gemini AI sparkle icon drawn crisply in Compose Canvas
 * with Gemini's vibrant blue-indigo-violet-cyan gradient.
 */
@Composable
fun GeminiSparkleIcon(
    modifier: Modifier = Modifier,
) {
    androidx.compose.foundation.Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val cx = w * 0.5f
        val cy = h * 0.5f
        val path = androidx.compose.ui.graphics.Path().apply {
            moveTo(cx, 0f)
            quadraticTo(cx, cy, w, cy)
            quadraticTo(cx, cy, cx, h)
            quadraticTo(cx, cy, 0f, cy)
            quadraticTo(cx, cy, cx, 0f)
            close()
        }
        drawPath(
            path = path,
            brush = androidx.compose.ui.graphics.Brush.linearGradient(
                colors = listOf(
                    Color(0xFF38BDF8), // Sky cyan
                    Color(0xFF4285F4), // Google Blue
                    Color(0xFF9B72CB), // Gemini Violet
                    Color(0xFFD96570), // Gemini Rose
                ),
                start = Offset(0f, 0f),
                end = Offset(w, h),
            ),
        )
    }
}

/**
 * Standalone Bottom Search & Action Bar Row matching Figma Frame 1:
 * Search pill (`Search apps, math…`) + Gemini AI icon + Google Voice Mic + `CC` (Control Center) + App Drawer grid orb,
 * cleanly separated beneath the Frequently Used section with zero overlap.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun HomeSearchActionBar(
    showVoiceMic: Boolean,
    liquidGlassEnabled: Boolean,
    onOpenSearch: () -> Unit,
    onGeminiClick: () -> Unit = {},
    onVoiceSearchClick: () -> Unit,
    onOpenControlCenter: () -> Unit,
    onOpenAppSwitcher: () -> Unit,
    onOpenDrawer: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptics = LocalHapticFeedback.current
    val searchInteraction = remember { MutableInteractionSource() }
    val geminiInteraction = remember { MutableInteractionSource() }
    val micInteraction = remember { MutableInteractionSource() }
    val ccInteraction = remember { MutableInteractionSource() }
    val drawerInteraction = remember { MutableInteractionSource() }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = modifier.fillMaxWidth(),
    ) {
        LiquidGlassSurface(
            shape = RoundedCornerShape(999.dp),
            prominence = LiquidGlassProminence.SUBTLE,
            enabled = liquidGlassEnabled,
            interactive = true,
            interactionSource = searchInteraction,
            contentAlignment = Alignment.CenterStart,
            modifier = Modifier
                .weight(1f)
                .height(42.dp)
                .clickable(
                    interactionSource = searchInteraction,
                    indication = null,
                    onClick = onOpenSearch,
                ),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 15.dp, end = 6.dp),
            ) {
                androidx.compose.material3.Icon(
                    imageVector = Icons.Rounded.Search,
                    contentDescription = "Search apps",
                    tint = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.72f),
                    modifier = Modifier.size(17.dp),
                )
                Spacer(modifier = Modifier.width(9.dp))
                Text(
                    text = "Search apps, math…",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.66f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                // Gemini AI icon right before Google Mic icon
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(32.dp)
                        .clip(androidx.compose.foundation.shape.CircleShape)
                        .springPressScale(geminiInteraction, pressedScale = 0.88f)
                        .clickable(
                            interactionSource = geminiInteraction,
                            indication = null,
                            onClick = onGeminiClick,
                        ),
                ) {
                    GeminiSparkleIcon(modifier = Modifier.size(18.dp))
                }
                if (showVoiceMic) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(32.dp)
                            .clip(androidx.compose.foundation.shape.CircleShape)
                            .springPressScale(micInteraction, pressedScale = 0.88f)
                            .clickable(
                                interactionSource = micInteraction,
                                indication = null,
                                onClick = onVoiceSearchClick,
                            ),
                    ) {
                        androidx.compose.material3.Icon(
                            imageVector = Icons.Rounded.Mic,
                            contentDescription = "Voice search",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }
        }

        // CC (Control Center) orb — tap for Control Center, long-press for App Switcher
        LiquidGlassSurface(
            shape = androidx.compose.foundation.shape.CircleShape,
            prominence = LiquidGlassProminence.SUBTLE,
            enabled = liquidGlassEnabled,
            interactive = true,
            interactionSource = ccInteraction,
            modifier = Modifier
                .size(42.dp)
                .combinedClickable(
                    interactionSource = ccInteraction,
                    indication = null,
                    onClick = onOpenControlCenter,
                    onLongClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        onOpenAppSwitcher()
                    },
                ),
        ) {
            Text(
                text = "CC",
                style = MaterialTheme.typography.labelMedium.copy(
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.2.sp,
                ),
                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.92f),
            )
        }

        // 4-square App Drawer Grid orb — tap for App Drawer, long-press for App Switcher
        LiquidGlassSurface(
            shape = androidx.compose.foundation.shape.CircleShape,
            prominence = LiquidGlassProminence.SUBTLE,
            enabled = liquidGlassEnabled,
            interactive = true,
            interactionSource = drawerInteraction,
            modifier = Modifier
                .size(42.dp)
                .combinedClickable(
                    interactionSource = drawerInteraction,
                    indication = null,
                    onClick = onOpenDrawer,
                    onLongClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        onOpenAppSwitcher()
                    },
                ),
        ) {
            androidx.compose.material3.Icon(
                imageVector = Icons.Rounded.Apps,
                contentDescription = "Open App Drawer",
                tint = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.90f),
                modifier = Modifier.size(19.dp),
            )
        }
    }
}

/**
 * Dedicated Liquid Glass section positioned cleanly above the Search bar row across all pages,
 * displaying the user's most frequently used apps with zero overlap onto the dock bar below.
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
    val displayed = remember(apps) { apps.take(5) }
    val compact = displayed.size >= 5

    LiquidGlassSurface(
        shape = RoundedCornerShape(24.dp),
        prominence = LiquidGlassProminence.SUBTLE,
        enabled = liquidGlassEnabled,
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp),
        ) {
            Text(
                text = "FREQUENTLY USED",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 9.sp,
                    lineHeight = 10.sp,
                    letterSpacing = 1.2.sp,
                    fontWeight = FontWeight.SemiBold,
                    shadow = Shadow(
                        color = Color.Black.copy(alpha = 0.65f),
                        offset = Offset(0f, 1f),
                        blurRadius = 4f,
                    ),
                ),
                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.72f),
                modifier = Modifier.padding(start = 4.dp, bottom = 5.dp),
            )

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                displayed.forEach { app ->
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
