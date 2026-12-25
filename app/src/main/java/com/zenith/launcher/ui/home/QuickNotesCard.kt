package com.zenith.launcher.ui.home

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.zenith.launcher.model.QuickNote
import com.zenith.launcher.ui.components.LiquidGlassProminence
import com.zenith.launcher.ui.components.LiquidGlassSurface
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Formats a Quick Note creation timestamp as concise date + time (e.g. "Dec 25 · 2:15 PM").
 */
fun formatQuickNoteTimestamp(createdAtMillis: Long, use24HourClock: Boolean = false): String {
    if (createdAtMillis <= 0L) return ""
    val pattern = if (use24HourClock) "MMM d · HH:mm" else "MMM d · h:mm a"
    return SimpleDateFormat(pattern, Locale.getDefault()).format(Date(createdAtMillis))
}

/**
 * Compact Quick Note pill designed to align cleanly in the same horizontal row
 * as the multi-page dots indicator on the Home screen.
 */
@Composable
fun QuickNoteCompactPill(
    openCount: Int,
    liquidGlassEnabled: Boolean,
    onOpenNotes: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val pillInteraction = remember { MutableInteractionSource() }
    LiquidGlassSurface(
        shape = RoundedCornerShape(999.dp),
        prominence = LiquidGlassProminence.SUBTLE,
        enabled = liquidGlassEnabled,
        interactive = true,
        interactionSource = pillInteraction,
        modifier = modifier.clickable(
            interactionSource = pillInteraction,
            indication = null,
            onClick = onOpenNotes,
        ),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.Add,
                contentDescription = "Quick note",
                tint = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.76f),
                modifier = Modifier.size(13.dp),
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = if (openCount > 0) "Notes · $openCount" else "Quick note",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = androidx.compose.ui.text.font.FontWeight.Medium,
                ),
                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.82f),
                maxLines = 1,
            )
        }
    }
}

@Composable
fun QuickNotesHomeCard(
    notes: List<QuickNote>,
    liquidGlassEnabled: Boolean,
    onToggleNote: (String) -> Unit,
    onOpenNotes: () -> Unit,
    modifier: Modifier = Modifier,
    use24HourClock: Boolean = false,
) {
    val haptics = LocalHapticFeedback.current
    val openCount = remember(notes) { notes.count { !it.completed } }
    val previewNotes = remember(notes) {
        notes.sortedWith(
            compareBy<QuickNote> { it.completed }
                .thenByDescending { it.pinned }
                .thenByDescending { it.createdAtMillis }
        ).take(3)
    }
    val cardInteraction = remember { MutableInteractionSource() }

    if (previewNotes.isEmpty()) {
        QuickNoteCompactPill(
            openCount = 0,
            liquidGlassEnabled = liquidGlassEnabled,
            onOpenNotes = onOpenNotes,
            modifier = modifier,
        )
        return
    }

    LiquidGlassSurface(
        shape = RoundedCornerShape(22.dp),
        prominence = LiquidGlassProminence.REGULAR,
        enabled = liquidGlassEnabled,
        interactive = true,
        interactionSource = cardInteraction,
        contentAlignment = Alignment.CenterStart,
        modifier = modifier
            .fillMaxWidth()
            .animateContentSize(
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioNoBouncy,
                    stiffness = Spring.StiffnessMediumLow,
                ),
            )
            .clickable(
                interactionSource = cardInteraction,
                indication = null,
                onClick = onOpenNotes,
            ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 13.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = if (openCount > 0) "Notes · $openCount" else "Notes",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.58f),
                )
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = "Add quick note",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(16.dp),
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                previewNotes.forEach { note ->
                    androidx.compose.runtime.key(note.id) {
                        val checkColor by animateColorAsState(
                            targetValue = if (note.completed) {
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.8f)
                            } else {
                                MaterialTheme.colorScheme.onBackground.copy(alpha = 0.52f)
                            },
                            label = "noteCheckColor",
                        )
                        val textColor by animateColorAsState(
                            targetValue = MaterialTheme.colorScheme.onBackground.copy(
                                alpha = if (note.completed) 0.42f else 0.90f,
                            ),
                            label = "noteTextColor",
                        )
                        val stamp = remember(note.createdAtMillis, use24HourClock) {
                            formatQuickNoteTimestamp(note.createdAtMillis, use24HourClock)
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .clickable {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onToggleNote(note.id)
                                }
                                .padding(vertical = 2.dp),
                        ) {
                            Icon(
                                imageVector = if (note.completed) {
                                    Icons.Rounded.CheckCircle
                                } else {
                                    Icons.Rounded.RadioButtonUnchecked
                                },
                                contentDescription = null,
                                tint = checkColor,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (note.pinned && !note.completed) "★ ${note.text}" else note.text,
                                    style = MaterialTheme.typography.bodyMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    textDecoration = if (note.completed) TextDecoration.LineThrough else null,
                                    color = textColor,
                                )
                                if (stamp.isNotEmpty()) {
                                    Text(
                                        text = stamp,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.48f),
                                        maxLines = 1,
                                    )
                                }
                            }
                        }
                    }
                }
                if (notes.size > 3) {
                    Text(
                        text = "+${notes.size - 3} more",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.88f),
                    )
                }
            }
        }
    }
}
