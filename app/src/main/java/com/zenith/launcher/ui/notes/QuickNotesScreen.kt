package com.zenith.launcher.ui.notes

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.zenith.launcher.model.QuickNote
import com.zenith.launcher.ui.components.LiquidGlassDialog
import com.zenith.launcher.ui.components.LiquidGlassDialogButton
import com.zenith.launcher.ui.components.LiquidGlassProminence
import com.zenith.launcher.ui.components.LiquidGlassSurface
import com.zenith.launcher.ui.components.LiquidGlassTextField
import com.zenith.launcher.ui.components.ZenithMotionIconButton
import com.zenith.launcher.ui.components.zenithClickable
import com.zenith.launcher.ui.home.formatQuickNoteTimestamp
import kotlinx.coroutines.launch

/**
 * Liquid Glass Quick Notes 2.0 screen:
 * - Translucent over the animated live Weather backdrop
 * - Every note displays its formatted creation date & time stamp
 * - Supports Voice-to-Note mic button, Pin-to-Home star, inline Edit, and Undo snackbar
 */
@Composable
fun QuickNotesScreen(
    notes: List<QuickNote>,
    liquidGlassEnabled: Boolean,
    use24HourClock: Boolean,
    onAddNote: (String) -> Unit,
    onToggleNote: (String) -> Unit,
    onEditNote: (String, String) -> Unit,
    onTogglePinNote: (String) -> Unit,
    onDeleteNote: (String) -> Unit,
    onClearCompleted: () -> Unit,
    onRestoreNotes: (List<QuickNote>) -> Unit,
    onVoiceNoteClick: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptics = LocalHapticFeedback.current
    val keyboard = LocalSoftwareKeyboardController.current
    val focusManager = androidx.compose.ui.platform.LocalFocusManager.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    val draftFocusRequester = remember { FocusRequester() }
    var draftHasFocus by remember { mutableStateOf(false) }

    androidx.compose.runtime.DisposableEffect(Unit) {
        onDispose {
            if (draftHasFocus) {
                focusManager.clearFocus(force = true)
                keyboard?.hide()
            }
        }
    }

    var draft by rememberSaveable { mutableStateOf("") }
    var editingNote by remember { mutableStateOf<QuickNote?>(null) }

    var showCompleted by rememberSaveable { mutableStateOf(false) }
    val activeNotes = remember(notes) {
        notes.filterNot { it.completed }.sortedWith(
            compareByDescending<QuickNote> { it.pinned }.thenByDescending { it.createdAtMillis },
        )
    }
    val completedNotes = remember(notes) {
        notes.filter { it.completed }.sortedByDescending { it.createdAtMillis }
    }

    fun submitDraft() {
        val trimmed = draft.trim()
        if (trimmed.isNotEmpty()) {
            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            onAddNote(trimmed)
            draft = ""
        }
    }

    fun showUndoSnackbar(message: String, snapshotBefore: List<QuickNote>) {
        scope.launch {
            snackbarHostState.currentSnackbarData?.dismiss()
            val result = snackbarHostState.showSnackbar(
                message = message,
                actionLabel = "Undo",
                duration = SnackbarDuration.Short,
            )
            if (result == SnackbarResult.ActionPerformed) {
                onRestoreNotes(snapshotBefore)
            }
        }
    }

    Surface(
        color = MaterialTheme.colorScheme.background.copy(alpha = if (liquidGlassEnabled) 0.72f else 0.94f),
        contentColor = MaterialTheme.colorScheme.onBackground,
        modifier = modifier.fillMaxSize(),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding(),
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Header
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 10.dp),
                ) {
                    ZenithMotionIconButton(
                        onClick = {
                            keyboard?.hide()
                            onBack()
                        },
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back",
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Quick Notes",
                            style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Light),
                        )
                        if (notes.isNotEmpty()) {
                            Text(
                                text = "${activeNotes.size} open",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.56f),
                            )
                        }
                    }
                    if (completedNotes.isNotEmpty() || showCompleted) {
                        TextButton(onClick = { showCompleted = !showCompleted }) {
                            Text(if (showCompleted) "Active notes" else "Completed (${completedNotes.size})")
                        }
                    }
                }

                // Liquid Glass Input Bar + Voice Mic + Add Button
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp),
                ) {
                    LiquidGlassSurface(
                        shape = RoundedCornerShape(22.dp),
                        prominence = LiquidGlassProminence.REGULAR,
                        enabled = liquidGlassEnabled,
                        contentAlignment = Alignment.CenterStart,
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 16.dp, end = 6.dp),
                        ) {
                            Box(
                                contentAlignment = Alignment.CenterStart,
                                modifier = Modifier
                                    .weight(1f)
                                    .clickable {
                                        runCatching { draftFocusRequester.requestFocus() }
                                        keyboard?.show()
                                    },
                            ) {
                                if (draft.isEmpty()) {
                                    Text(
                                        text = "Add a focus task or note…",
                                        style = MaterialTheme.typography.bodyLarge,
                                        color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.46f),
                                    )
                                }
                                BasicTextField(
                                    value = draft,
                                    onValueChange = { draft = it },
                                    singleLine = true,
                                    textStyle = MaterialTheme.typography.bodyLarge.copy(
                                        color = MaterialTheme.colorScheme.onBackground,
                                    ),
                                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                                    keyboardActions = KeyboardActions(onDone = { submitDraft() }),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .focusRequester(draftFocusRequester)
                                        .onFocusChanged { draftHasFocus = it.isFocused }
                                        .testTag("quick_note_draft_field")
                                        .semantics { contentDescription = "Quick note input" }
                                        .padding(vertical = 10.dp),
                                )
                            }
                            ZenithMotionIconButton(
                                onClick = {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onVoiceNoteClick()
                                },
                                modifier = Modifier.size(38.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Mic,
                                    contentDescription = "Dictate note by voice",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }
                    }

                    val canSubmit = draft.isNotBlank()
                    val submitColor by animateColorAsState(
                        targetValue = if (canSubmit) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onBackground.copy(alpha = 0.10f)
                        },
                        label = "noteSubmitColor",
                    )
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(50.dp)
                            .clip(CircleShape)
                            .zenithClickable(enabled = canSubmit, role = Role.Button) { submitDraft() }
                            .background(submitColor),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = "Add note",
                            tint = if (canSubmit) {
                                MaterialTheme.colorScheme.onPrimary
                            } else {
                                MaterialTheme.colorScheme.onBackground.copy(alpha = 0.35f)
                            },
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                AnimatedContent(
                    targetState = showCompleted,
                    modifier = Modifier.weight(1f),
                    transitionSpec = { fadeIn(tween(150)) togetherWith fadeOut(tween(110)) },
                    label = "quickNotesArchive",
                ) { archive ->
                    val displayedNotes = if (archive) completedNotes else activeNotes
                    Box(modifier = Modifier.fillMaxSize()) {
                        LazyColumn(
                            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 72.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxSize(),
                        ) {
                            if (archive && displayedNotes.isNotEmpty()) {
                                item(key = "clear-completed") {
                                    Row(
                                        horizontalArrangement = Arrangement.End,
                                        modifier = Modifier.fillMaxWidth(),
                                    ) {
                                        TextButton(
                                            onClick = {
                                                onClearCompleted()
                                                showUndoSnackbar("Cleared completed notes", displayedNotes)
                                            },
                                        ) {
                                            Text("Clear done")
                                        }
                                    }
                                }
                            }

                            items(
                                items = displayedNotes,
                                key = { it.id },
                                contentType = { "quick_note" },
                            ) { note ->
                                val checkColor by animateColorAsState(
                                    targetValue = if (note.completed) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.onBackground.copy(alpha = 0.48f)
                                    },
                                    label = "quickNoteCheck",
                                )
                                val textColor by animateColorAsState(
                                    targetValue = MaterialTheme.colorScheme.onBackground.copy(
                                        alpha = if (note.completed) 0.42f else 0.94f,
                                    ),
                                    label = "quickNoteText",
                                )
                                val timestampLabel = remember(note.createdAtMillis, use24HourClock) {
                                    formatQuickNoteTimestamp(note.createdAtMillis, use24HourClock)
                                }
                                val rowInteraction = remember(note.id) { MutableInteractionSource() }
                                val toggleNote = {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onToggleNote(note.id)
                                }
                                val itemPlacementSpec = spring<IntOffset>(
                                    dampingRatio = Spring.DampingRatioNoBouncy,
                                    stiffness = Spring.StiffnessMediumLow,
                                )
                                val noteContent: @Composable () -> Unit = {
                                    LiquidGlassSurface(
                                        shape = RoundedCornerShape(18.dp),
                                        prominence = if (note.pinned && !note.completed) {
                                            LiquidGlassProminence.REGULAR
                                        } else {
                                            LiquidGlassProminence.SUBTLE
                                        },
                                        tint = if (note.pinned && !note.completed) MaterialTheme.colorScheme.primary else null,
                                        enabled = liquidGlassEnabled,
                                        interactive = true,
                                        interactionSource = rowInteraction,
                                        contentAlignment = Alignment.CenterStart,
                                        modifier = Modifier.fillMaxWidth(),
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .heightIn(min = 52.dp)
                                                .padding(start = 6.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
                                        ) {
                                            Box(
                                                contentAlignment = Alignment.Center,
                                                modifier = Modifier
                                                    .size(40.dp)
                                                    .clip(CircleShape)
                                                    .semantics {
                                                        contentDescription = if (note.completed) {
                                                            "Mark ${note.text} incomplete"
                                                        } else {
                                                            "Mark ${note.text} complete"
                                                        }
                                                    }
                                                    .toggleable(
                                                        value = note.completed,
                                                        role = Role.Checkbox,
                                                        onValueChange = { toggleNote() },
                                                    ),
                                            ) {
                                                Icon(
                                                    imageVector = if (note.completed) {
                                                        Icons.Rounded.CheckCircle
                                                    } else {
                                                        Icons.Rounded.RadioButtonUnchecked
                                                    },
                                                    contentDescription = null,
                                                    tint = checkColor,
                                                    modifier = Modifier.size(22.dp),
                                                )
                                            }

                                            Column(
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .clip(RoundedCornerShape(10.dp))
                                                    .clickable { editingNote = note }
                                                    .padding(horizontal = 6.dp, vertical = 2.dp),
                                            ) {
                                                Text(
                                                    text = note.text,
                                                    style = MaterialTheme.typography.bodyLarge,
                                                    fontWeight = if (note.pinned && !note.completed) FontWeight.Medium else FontWeight.Normal,
                                                    textDecoration = if (note.completed) TextDecoration.LineThrough else null,
                                                    color = textColor,
                                                )
                                                if (timestampLabel.isNotEmpty()) {
                                                    Spacer(modifier = Modifier.height(2.dp))
                                                    Text(
                                                        text = if (note.pinned && !note.completed) {
                                                            "Pinned · $timestampLabel"
                                                        } else {
                                                            timestampLabel
                                                        },
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = if (note.pinned && !note.completed) {
                                                            MaterialTheme.colorScheme.primary.copy(alpha = 0.90f)
                                                        } else {
                                                            MaterialTheme.colorScheme.onBackground.copy(alpha = 0.72f)
                                                        },
                                                    )
                                                }
                                            }

                                            ZenithMotionIconButton(
                                                onClick = {
                                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                    onTogglePinNote(note.id)
                                                },
                                                modifier = Modifier.size(38.dp),
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.PushPin,
                                                    contentDescription = if (note.pinned) "Unpin note" else "Pin note to top",
                                                    tint = if (note.pinned) {
                                                        MaterialTheme.colorScheme.primary
                                                    } else {
                                                        MaterialTheme.colorScheme.onBackground.copy(alpha = 0.38f)
                                                    },
                                                    modifier = Modifier.size(18.dp),
                                                )
                                            }

                                            ZenithMotionIconButton(
                                                onClick = {
                                                    onDeleteNote(note.id)
                                                    showUndoSnackbar("Note deleted", listOf(note))
                                                },
                                                modifier = Modifier.size(38.dp),
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.Close,
                                                    contentDescription = "Delete note",
                                                    tint = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.48f),
                                                    modifier = Modifier.size(18.dp),
                                                )
                                            }
                                        }
                                    }
                                }

                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .animateItem(placementSpec = itemPlacementSpec),
                                ) {
                                    if (archive) {
                                        noteContent()
                                    } else {
                                        QuickNoteSwipeToComplete(
                                            onComplete = toggleNote,
                                            modifier = Modifier.testTag("quick_note_swipe_${note.id}"),
                                            content = noteContent,
                                        )
                                    }
                                }
                            }
                        }

                        if (displayedNotes.isEmpty()) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center,
                                modifier = Modifier
                                    .align(Alignment.Center)
                                    .fillMaxWidth()
                                    .padding(32.dp),
                            ) {
                                Text(
                                    text = if (archive) "No completed notes" else "Your scratchpad is clear",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.80f),
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = if (archive) {
                                        "Swipe an active note to complete it."
                                    } else {
                                        "Swipe a note to complete it. Pinned notes stay at the top of your Home card."
                                    },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.54f),
                                )
                            }
                        }
                    }
                }
            }

            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(horizontal = 16.dp, vertical = 12.dp),
            )
        }
    }

    editingNote?.let { target ->
        var editedText by remember(target.id) { mutableStateOf(target.text) }
        LiquidGlassDialog(
            title = "Edit Note",
            subtitle = formatQuickNoteTimestamp(target.createdAtMillis, use24HourClock)
                .takeIf { it.isNotEmpty() }
                ?.let { "Created $it" },
            icon = Icons.Rounded.Edit,
            liquidGlassEnabled = liquidGlassEnabled,
            onDismissRequest = { editingNote = null },
            actions = {
                LiquidGlassDialogButton(label = "Cancel", onClick = { editingNote = null })
                LiquidGlassDialogButton(
                    label = "Save",
                    primary = true,
                    enabled = editedText.isNotBlank(),
                    onClick = {
                        onEditNote(target.id, editedText.trim())
                        editingNote = null
                    },
                )
            },
        ) {
            LiquidGlassTextField(
                value = editedText,
                onValueChange = { editedText = it },
                label = "Note",
                singleLine = false,
                modifier = Modifier.testTag("quick_note_edit_field"),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(
                    onDone = {
                        if (editedText.isNotBlank()) {
                            onEditNote(target.id, editedText.trim())
                            editingNote = null
                        }
                    },
                ),
            )
        }
    }
}
