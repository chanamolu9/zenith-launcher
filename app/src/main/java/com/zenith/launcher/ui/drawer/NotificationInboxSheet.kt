package com.zenith.launcher.ui.drawer

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.zenith.launcher.service.ActiveNotificationItem
import com.zenith.launcher.ui.components.LiquidGlassProminence
import com.zenith.launcher.ui.components.LiquidGlassSurface

/**
 * Clean inline Liquid Glass Notification Inbox giving 1-tap Open, Dismiss,
 * relative timestamps, and Clear All without pulling down the stock shade.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NotificationInboxSheet(
    notifications: List<ActiveNotificationItem>,
    liquidGlassEnabled: Boolean = true,
    onOpen: (ActiveNotificationItem) -> Unit,
    onDismissItem: (String) -> Unit,
    onClearAll: () -> Unit,
    onDismissSheet: () -> Unit,
    canDraftReply: (ActiveNotificationItem) -> Boolean = { false },
    onDraftReply: (ActiveNotificationItem) -> Unit = {},
) {
    val haptics = LocalHapticFeedback.current
    val sheetDark = MaterialTheme.colorScheme.background.luminance() < 0.45f
    val nowMs = remember(notifications) { System.currentTimeMillis() }

    ModalBottomSheet(
        onDismissRequest = onDismissSheet,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        containerColor = com.zenith.launcher.ui.theme.ZenithTokens.glassFill(
            colorScheme = MaterialTheme.colorScheme,
            isDark = sheetDark,
            alpha = if (sheetDark) 0.92f else 0.96f,
        ),
        contentColor = MaterialTheme.colorScheme.onBackground,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 4.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 10.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.NotificationsActive,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Notifications (${notifications.size})",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
                if (notifications.isNotEmpty()) {
                    TextButton(onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onClearAll()
                        onDismissSheet()
                    }) {
                        Text("Clear All")
                    }
                }
            }

            if (notifications.isEmpty()) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(120.dp),
                ) {
                    Text(
                        text = "All caught up",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 420.dp),
                ) {
                    items(
                        items = notifications,
                        key = { it.key },
                        contentType = { "notif_row" },
                    ) { item ->
                        val interaction = remember(item.key) { MutableInteractionSource() }
                        val relTime = remember(item.postTimeMs, nowMs) {
                            formatRelativeNotificationTime(item.postTimeMs, nowMs)
                        }
                        val appLabel = remember(item.packageName) {
                            item.packageName.substringAfterLast('.')
                                .replaceFirstChar { it.uppercase() }
                        }

                        LiquidGlassSurface(
                            shape = RoundedCornerShape(18.dp),
                            prominence = LiquidGlassProminence.SUBTLE,
                            enabled = liquidGlassEnabled,
                            interactive = true,
                            interactionSource = interaction,
                            contentAlignment = Alignment.CenterStart,
                            modifier = Modifier
                                .fillMaxWidth()
                                .animateItem(
                                    placementSpec = spring(
                                        dampingRatio = Spring.DampingRatioNoBouncy,
                                        stiffness = Spring.StiffnessMediumLow,
                                    ),
                                )
                                .clickable(
                                    interactionSource = interaction,
                                    indication = null,
                                ) {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onOpen(item)
                                    onDismissSheet()
                                },
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 14.dp, end = 6.dp, top = 10.dp, bottom = 10.dp),
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        modifier = Modifier.fillMaxWidth(),
                                    ) {
                                        Text(
                                            text = item.title.ifEmpty { appLabel },
                                            style = MaterialTheme.typography.bodyLarge,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f),
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = relTime,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    if (item.text.isNotEmpty()) {
                                        Spacer(modifier = Modifier.height(2.dp))
                                        Text(
                                            text = item.text,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        if (canDraftReply(item)) {
                                            TextButton(onClick = {
                                                onDraftReply(item)
                                                onDismissSheet()
                                            }) {
                                                Text("Draft reply")
                                            }
                                        }
                                    }
                                }
                                IconButton(
                                    onClick = { onDismissItem(item.key) },
                                    modifier = Modifier.size(38.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = "Dismiss notification",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

private fun formatRelativeNotificationTime(postTimeMs: Long, nowMs: Long): String {
    val diffSec = ((nowMs - postTimeMs) / 1000L).coerceAtLeast(0L)
    return when {
        diffSec < 60L -> "now"
        diffSec < 3600L -> "${diffSec / 60L}m ago"
        diffSec < 86_400L -> "${diffSec / 3600L}h ago"
        else -> "${diffSec / 86_400L}d ago"
    }
}
