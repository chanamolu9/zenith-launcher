package com.zenith.launcher.ui.home

import android.graphics.Rect
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zenith.launcher.data.AppRepository
import com.zenith.launcher.model.AppInfo
import com.zenith.launcher.model.GlassIconStyle
import com.zenith.launcher.service.ActiveNotificationItem
import com.zenith.launcher.ui.LauncherUiState
import com.zenith.launcher.ui.components.AppIconView
import com.zenith.launcher.ui.components.LiquidGlassProminence
import com.zenith.launcher.ui.components.LiquidGlassSurface
import com.zenith.launcher.ui.components.springPressScale
import com.zenith.launcher.util.LoadedAppIcon
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val SwitcherBadgeBlue = Color(0xFF284B8C)
private val SwitcherCrimsonBg = Color(0xFF2B141A)
private val SwitcherCrimsonText = Color(0xFFEF4444)

/**
 * Custom Liquid Glass App Switcher Overlay matching Figma Frame 3:
 * - Header: "Recent Apps" + soft-crimson "Clear All" pill
 * - Peeking HorizontalPager carousel of recent app cards showing:
 *     - App icon, title, and glowing "N unread" badge
 *     - Live notification/message preview rows (or native Android Quick Shortcuts)
 *     - Bottom card actions: Split (system recents), Info, Close (crimson)
 * - Bottom "1-TAP QUICK JUMP" dock with 5 circular shortcuts + "Jump to any app… Search" bar
 */
@Composable
fun AppSwitcherOverlay(
    uiState: LauncherUiState,
    loadAppIcon: suspend (AppInfo) -> LoadedAppIcon?,
    loadAppShortcuts: suspend (AppInfo) -> List<AppRepository.AppShortcutItem>,
    onAppClick: (AppInfo, Rect?) -> Unit,
    onShortcutClick: (AppRepository.AppShortcutItem) -> Unit,
    onSplitClick: () -> Unit,
    onAppInfoClick: (AppInfo) -> Unit,
    onCloseCard: (AppInfo) -> Unit,
    onClearAll: () -> Unit,
    onOpenSearch: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val glassEnabled = uiState.settings.liquidGlassEnabled
    val effectiveIconStyle = if (glassEnabled) uiState.settings.glassIconStyle else GlassIconStyle.STANDARD

    // Prefer recorded recent apps; fall back gracefully to frequent/favorite apps if recents are empty
    val cards = remember(uiState.recentApps, uiState.frequentApps, uiState.favoriteApps) {
        when {
            uiState.recentApps.isNotEmpty() -> uiState.recentApps
            uiState.frequentApps.isNotEmpty() -> uiState.frequentApps
            else -> uiState.favoriteApps.take(8)
        }
    }
    val quickJumpApps = remember(uiState.frequentApps, uiState.favoriteApps, uiState.visibleApps) {
        (uiState.frequentApps + uiState.favoriteApps + uiState.visibleApps)
            .distinctBy { it.componentKey }
            .take(5)
    }

    val notifsByPackage = remember(uiState.activeNotifications) {
        uiState.activeNotifications.groupBy { it.packageName }
    }

    Surface(
        color = Color(0xFF060C1A).copy(alpha = 0.62f),
        contentColor = MaterialTheme.colorScheme.onBackground,
        modifier = modifier
            .fillMaxSize()
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onDismiss,
            ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(vertical = 12.dp),
        ) {
            // Header: Recent Apps + Clear All
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
            ) {
                Text(
                    text = "Recent Apps",
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontWeight = FontWeight.Bold,
                        letterSpacing = (-0.3).sp,
                    ),
                    color = Color.White,
                )

                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(SwitcherCrimsonBg)
                        .border(1.dp, SwitcherCrimsonText.copy(alpha = 0.45f), RoundedCornerShape(999.dp))
                        .clickable {
                            onClearAll()
                            onDismiss()
                        }
                        .padding(horizontal = 14.dp, vertical = 6.dp),
                ) {
                    Text(
                        text = "Clear All",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = SwitcherCrimsonText,
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Carousel of Recent App Cards (peeking next card on the right)
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
            ) {
                if (cards.isEmpty()) {
                    LiquidGlassSurface(
                        shape = RoundedCornerShape(24.dp),
                        prominence = LiquidGlassProminence.REGULAR,
                        enabled = glassEnabled,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 28.dp),
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.padding(28.dp),
                        ) {
                            Text(
                                text = "No recent apps",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = Color.White,
                            )
                            Text(
                                text = "Apps you launch from Zenith will appear here with live unread previews and 1-tap actions.",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.68f),
                                textAlign = TextAlign.Center,
                            )
                        }
                    }
                } else {
                    val pagerState = rememberPagerState(pageCount = { cards.size })
                    HorizontalPager(
                        state = pagerState,
                        contentPadding = PaddingValues(horizontal = 36.dp),
                        pageSpacing = 16.dp,
                        modifier = Modifier.fillMaxSize(),
                    ) { index ->
                        val app = cards[index]
                        val unreadCount = uiState.unreadCounts[app.packageName] ?: 0
                        val appNotifs = notifsByPackage[app.packageName].orEmpty()

                        RecentAppCarouselCard(
                            app = app,
                            unreadCount = unreadCount,
                            notifications = appNotifs,
                            glassEnabled = glassEnabled,
                            glassIconStyle = effectiveIconStyle,
                            loadAppIcon = loadAppIcon,
                            loadAppShortcuts = loadAppShortcuts,
                            onLaunchApp = { onAppClick(app, null) },
                            onShortcutClick = onShortcutClick,
                            onSplitClick = onSplitClick,
                            onInfoClick = { onAppInfoClick(app) },
                            onCloseClick = { onCloseCard(app) },
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Bottom 1-TAP QUICK JUMP Dock + Search Bar
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp),
            ) {
                if (quickJumpApps.isNotEmpty()) {
                    LiquidGlassSurface(
                        shape = RoundedCornerShape(22.dp),
                        prominence = LiquidGlassProminence.REGULAR,
                        enabled = glassEnabled,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                        ) {
                            Text(
                                text = "1-TAP QUICK JUMP",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 9.5.sp,
                                    letterSpacing = 1.1.sp,
                                    fontWeight = FontWeight.SemiBold,
                                ),
                                color = Color.White.copy(alpha = 0.64f),
                                modifier = Modifier.padding(start = 4.dp, bottom = 8.dp),
                            )
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                quickJumpApps.forEach { app ->
                                    val interaction = remember(app.componentKey) { MutableInteractionSource() }
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        modifier = Modifier
                                            .weight(1f)
                                            .springPressScale(interaction, pressedScale = 0.91f)
                                            .clip(RoundedCornerShape(14.dp))
                                            .clickable(
                                                interactionSource = interaction,
                                                indication = null,
                                                onClick = { onAppClick(app, null) },
                                            )
                                            .padding(vertical = 2.dp),
                                    ) {
                                        AppIconView(
                                            app = app,
                                            loadIcon = loadAppIcon,
                                            size = 38.dp,
                                            glassStyle = effectiveIconStyle,
                                        )
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Text(
                                            text = app.displayLabel,
                                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                            color = Color.White.copy(alpha = 0.88f),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            textAlign = TextAlign.Center,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Jump to any app… Search pill
                LiquidGlassSurface(
                    shape = RoundedCornerShape(999.dp),
                    prominence = LiquidGlassProminence.REGULAR,
                    enabled = glassEnabled,
                    interactive = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(44.dp)
                        .clickable(onClick = onOpenSearch),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Search,
                            contentDescription = "Search",
                            tint = Color.White.copy(alpha = 0.65f),
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = "Jump to any app…",
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color.White.copy(alpha = 0.64f),
                            modifier = Modifier.weight(1f),
                        )
                        Text(
                            text = "Search",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = Color(0xFF60A5FA),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun RecentAppCarouselCard(
    app: AppInfo,
    unreadCount: Int,
    notifications: List<ActiveNotificationItem>,
    glassEnabled: Boolean,
    glassIconStyle: GlassIconStyle,
    loadAppIcon: suspend (AppInfo) -> LoadedAppIcon?,
    loadAppShortcuts: suspend (AppInfo) -> List<AppRepository.AppShortcutItem>,
    onLaunchApp: () -> Unit,
    onShortcutClick: (AppRepository.AppShortcutItem) -> Unit,
    onSplitClick: () -> Unit,
    onInfoClick: () -> Unit,
    onCloseClick: () -> Unit,
) {
    val shortcuts by produceState<List<AppRepository.AppShortcutItem>>(
        initialValue = emptyList(),
        key1 = app.componentKey,
    ) {
        value = loadAppShortcuts(app)
    }
    val timeFmt = remember { SimpleDateFormat("h:mm", Locale.getDefault()) }

    LiquidGlassSurface(
        shape = RoundedCornerShape(26.dp),
        prominence = LiquidGlassProminence.REGULAR,
        enabled = glassEnabled,
        modifier = Modifier
            .fillMaxSize()
            .clickable(onClick = onLaunchApp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
        ) {
            // Card Header: Icon + Name + Unread Badge
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                AppIconView(
                    app = app,
                    loadIcon = loadAppIcon,
                    size = 32.dp,
                    glassStyle = glassIconStyle,
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = app.displayLabel,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                if (unreadCount > 0) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(SwitcherBadgeBlue)
                            .border(1.dp, Color(0xFF60A5FA).copy(alpha = 0.55f), RoundedCornerShape(999.dp))
                            .padding(horizontal = 9.dp, vertical = 3.dp),
                    ) {
                        Text(
                            text = "$unreadCount unread",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = Color(0xFFDBEAFE),
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Inner Preview Panel (Live Notifications OR Native Quick Shortcuts)
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = Color(0xFF070E1E).copy(alpha = 0.78f),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.10f)),
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(12.dp),
                ) {
                    if (notifications.isNotEmpty()) {
                        notifications.take(4).forEach { notif ->
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(Color.White.copy(alpha = 0.05f))
                                    .padding(horizontal = 11.dp, vertical = 9.dp),
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Text(
                                        text = notif.title.ifBlank { app.displayLabel },
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = Color.White,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f),
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = timeFmt.format(Date(notif.postTimeMs)),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White.copy(alpha = 0.50f),
                                    )
                                }
                                if (notif.text.isNotBlank()) {
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = notif.text,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Color.White.copy(alpha = 0.76f),
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                    } else if (shortcuts.isNotEmpty()) {
                        Text(
                            text = "QUICK ACTIONS",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 9.5.sp,
                                letterSpacing = 1.sp,
                            ),
                            color = Color.White.copy(alpha = 0.56f),
                        )
                        shortcuts.take(4).forEach { sc ->
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(Color.White.copy(alpha = 0.06f))
                                    .clickable { onShortcutClick(sc) }
                                    .padding(horizontal = 11.dp, vertical = 10.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Bolt,
                                    contentDescription = null,
                                    tint = Color(0xFFF59E0B),
                                    modifier = Modifier.size(16.dp),
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = sc.label,
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Medium,
                                    color = Color.White.copy(alpha = 0.92f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    } else {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.fillMaxSize(),
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                AppIconView(
                                    app = app,
                                    loadIcon = loadAppIcon,
                                    size = 56.dp,
                                    glassStyle = glassIconStyle,
                                )
                                Text(
                                    text = "Tap card to resume ${app.displayLabel}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color.White.copy(alpha = 0.65f),
                                    textAlign = TextAlign.Center,
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Bottom Card Actions: Split · Info · Close (red)
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                SwitcherActionPill(
                    label = "Split",
                    destructive = false,
                    onClick = onSplitClick,
                    modifier = Modifier.weight(1f),
                )
                SwitcherActionPill(
                    label = "Info",
                    destructive = false,
                    onClick = onInfoClick,
                    modifier = Modifier.weight(1f),
                )
                SwitcherActionPill(
                    label = "Close",
                    destructive = true,
                    onClick = onCloseClick,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun SwitcherActionPill(
    label: String,
    destructive: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .clip(RoundedCornerShape(999.dp))
            .background(if (destructive) SwitcherCrimsonBg else Color.White.copy(alpha = 0.08f))
            .border(
                width = 1.dp,
                color = if (destructive) SwitcherCrimsonText.copy(alpha = 0.45f) else Color.White.copy(alpha = 0.14f),
                shape = RoundedCornerShape(999.dp),
            )
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = if (destructive) SwitcherCrimsonText else Color.White.copy(alpha = 0.88f),
        )
    }
}
