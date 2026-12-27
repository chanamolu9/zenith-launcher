package com.zenith.launcher.ui.home

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.LocalIndication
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
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.zenith.launcher.model.QuickNote
import com.zenith.launcher.ui.components.LiquidGlassProminence
import com.zenith.launcher.ui.components.LiquidGlassSurface
import com.zenith.launcher.ui.components.springPressScale
import com.zenith.launcher.ui.notes.QuickNoteSwipeToComplete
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
    val activeNotes = remember(notes) { notes.filterNot { it.completed } }
    val openCount = activeNotes.size
    val previewNotes = remember(activeNotes) {
        activeNotes.sortedWith(
            compareByDescending<QuickNote> { it.pinned }.thenByDescending { it.createdAtMillis },
        ).take(3)
    }
    val cardInteraction = remember { MutableInteractionSource() }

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
                        val stamp = remember(note.createdAtMillis, use24HourClock) {
                            formatQuickNoteTimestamp(note.createdAtMillis, use24HourClock)
                        }
                        val rowInteraction = remember { MutableInteractionSource() }
                        val toggleNote = {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onToggleNote(note.id)
                        }

                        QuickNoteSwipeToComplete(
                            onComplete = toggleNote,
                            modifier = Modifier.testTag("home_quick_note_swipe_${note.id}"),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .springPressScale(rowInteraction, pressedScale = 0.98f)
                                    .toggleable(
                                        value = false,
                                        role = Role.Checkbox,
                                        interactionSource = rowInteraction,
                                        indication = LocalIndication.current,
                                        onValueChange = { toggleNote() },
                                    )
                                    .padding(vertical = 6.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.RadioButtonUnchecked,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.52f),
                                    modifier = Modifier.size(16.dp),
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = if (note.pinned) "★ ${note.text}" else note.text,
                                        style = MaterialTheme.typography.bodyMedium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.90f),
                                    )
                                    if (stamp.isNotEmpty()) {
                                        Text(
                                            text = stamp,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.72f),
                                            maxLines = 1,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
                if (activeNotes.size > 3) {
                    Text(
                        text = "+${activeNotes.size - 3} more",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.88f),
                    )
                }
            }
        }
    }
}
