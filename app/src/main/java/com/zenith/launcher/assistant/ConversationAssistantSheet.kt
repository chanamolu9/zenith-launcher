package com.zenith.launcher.assistant

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Share
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.zenith.launcher.ui.theme.ZenithShapes
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.zenith.launcher.ui.components.LiquidGlassDialog
import com.zenith.launcher.ui.components.LiquidGlassDialogButton
import com.zenith.launcher.ui.components.LiquidGlassTextField
import kotlinx.coroutines.delay

/**
 * In-launcher Liquid Glass Native US English Composer & Polisher sheet:
 * - Launched from the Drawer quick tile OR when the user shares chat text/screenshots via ACTION_SEND / ACTION_SEND_MULTIPLE.
 * - Supports on-device ML Kit screenshot OCR, 1-tap recent notification threads, inline grammar diff,
 *   US English polished rewrites, shorter alternatives, "Why this works" tips, and smart replies.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ConversationAssistantDialog(
    initialContext: SharedAssistantContext,
    defaultTone: ReplyTone,
    engine: MessageAssistantEngine,
    liquidGlassEnabled: Boolean,
    onDismiss: () -> Unit,
    style: UsEnglishStyle = UsEnglishStyle.EVERYDAY_CASUAL,
    recentThreads: List<ConversationThread> = emptyList(),
) {
    val context = LocalContext.current
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f

    var contextInput by remember(initialContext) {
        mutableStateOf(
            initialContext.conversationLines.joinToString("\n") { msg ->
                "${msg.senderName ?: msg.sender.promptLabel}: ${msg.text}"
            },
        )
    }
    var draftText by remember(initialContext) { mutableStateOf(initialContext.initialDraft) }
    var selectedTone by remember(defaultTone) { mutableStateOf(defaultTone) }
    var participantNames by remember(initialContext) {
        mutableStateOf(initialContext.conversationLines.mapNotNull { it.senderName }.toSet())
    }
    var pendingOcrUris by remember(initialContext) {
        mutableStateOf(initialContext.allScreenshotUris)
    }
    var ocrStatusText by remember(initialContext) { mutableStateOf<String?>(null) }
    var refineAction by remember(draftText, selectedTone) { mutableStateOf(RefineAction.REGENERATE) }
    var regenerateTick by remember { mutableIntStateOf(0) }
    var result by remember { mutableStateOf<AssistantResult?>(null) }
    var copiedNotice by remember { mutableStateOf<String?>(null) }

    val screenshotPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetMultipleContents(),
    ) { uris ->
        if (uris.isNotEmpty()) {
            pendingOcrUris = uris.map { it.toString() }
        }
    }

    // On-device ML Kit OCR extraction for shared or picked chat screenshots (stays 100% in RAM)
    LaunchedEffect(pendingOcrUris) {
        if (pendingOcrUris.isEmpty()) return@LaunchedEffect
        ocrStatusText = "Reading screenshot text on device…"
        val parsedUris = pendingOcrUris.mapNotNull { runCatching { Uri.parse(it) }.getOrNull() }
        val extracted = ScreenshotOcrExtractor.extractFromUris(
            context = context,
            uris = parsedUris,
            maxMessages = 10,
        )
        if (extracted.isNotEmpty()) {
            participantNames = participantNames + extracted.mapNotNull { it.senderName }
            contextInput = extracted.joinToString("\n") { msg ->
                "${msg.senderName ?: msg.sender.promptLabel}: ${msg.text}"
            }
            ocrStatusText = "Extracted ${extracted.size} message${if (extracted.size == 1) "" else "s"} on device (RAM only)"
        } else {
            ocrStatusText = "Couldn't read text from screenshot — you can paste the message below."
        }
        pendingOcrUris = emptyList()
    }

    // Debounced live analysis — never fire unsolicited generic replies when both fields are blank
    LaunchedEffect(contextInput, draftText, selectedTone, style, refineAction, regenerateTick) {
        if (contextInput.isBlank() && draftText.isBlank() && regenerateTick == 0) {
            result = null
            return@LaunchedEffect
        }
        delay(350L)
        val parsedContext = contextInput
            .lines()
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .map { line ->
                when {
                    line.startsWith("You:", ignoreCase = true) ->
                        ChatMessage(MessageSender.SELF, line.substringAfter(':').trim())
                    line.startsWith("Other:", ignoreCase = true) ->
                        ChatMessage(MessageSender.OTHER, line.substringAfter(':').trim())
                    line.substringBefore(':') in participantNames -> ChatMessage(
                        sender = MessageSender.OTHER,
                        text = line.substringAfter(':').trim(),
                        senderName = line.substringBefore(':'),
                    )
                    else -> ChatMessage(MessageSender.OTHER, line)
                }
            }
        result = engine.analyzeDraft(parsedContext, draftText, selectedTone, style, refineAction)
    }

    LaunchedEffect(copiedNotice) {
        if (copiedNotice != null) {
            delay(2000L)
            copiedNotice = null
        }
    }

    LiquidGlassDialog(
        title = "Native US Reply & Polisher",
        subtitle = initialContext.sourceLabel,
        icon = Icons.Rounded.AutoFixHigh,
        liquidGlassEnabled = liquidGlassEnabled,
        onDismissRequest = onDismiss,
        actions = {
            LiquidGlassDialogButton(
                label = "Regenerate",
                onClick = { regenerateTick++ },
            )
            LiquidGlassDialogButton(
                label = "Done",
                primary = true,
                onClick = onDismiss,
            )
        },
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            ocrStatusText?.let { status ->
                Text(
                    text = status,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary,
                )
            }

            // Recent in-memory notification threads (1-tap load without leaving Zenith)
            if (recentThreads.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "RECENT NOTIFICATION THREADS",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                    ) {
                        recentThreads.take(5).forEach { thread ->
                            val badge = if (thread.isGroupChat) "Group" else "${thread.messages.size}"
                            MiniAssistantChip(
                                label = "${thread.title} ($badge)",
                                icon = Icons.Rounded.AutoFixHigh,
                                primary = false,
                                onClick = {
                                    participantNames = participantNames + thread.messages.mapNotNull { it.senderName }
                                    contextInput = thread.messages.joinToString("\n") { msg ->
                                        "${msg.senderName ?: msg.sender.promptLabel}: ${msg.text}"
                                    }
                                },
                            )
                        }
                    }
                }
            }

            LiquidGlassTextField(
                value = contextInput,
                onValueChange = { contextInput = it },
                label = "Recent chat context (paste, pick screenshot, or tap thread)",
                placeholder = "Paste the conversation or tap Screenshot below…",
                singleLine = false,
                modifier = Modifier.testTag("assistant_context_field"),
            )

            LiquidGlassTextField(
                value = draftText,
                onValueChange = { draftText = it },
                label = "Your rough idea or draft (leave empty for Auto-Draft)",
                placeholder = "Type your rough idea to polish into native US English…",
                singleLine = false,
                modifier = Modifier.testTag("assistant_draft_field"),
            )

            // Quick 1-tap clipboard, screenshot OCR & clear chips
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                MiniAssistantChip(
                    label = "Screenshot OCR",
                    icon = Icons.Rounded.Image,
                    primary = false,
                    onClick = { screenshotPicker.launch("image/*") },
                )
                MiniAssistantChip(
                    label = "Paste draft",
                    icon = Icons.Rounded.ContentPaste,
                    primary = false,
                    onClick = {
                        val pasted = readClipboardText(context)
                        if (!pasted.isNullOrBlank()) draftText = pasted
                    },
                )
                MiniAssistantChip(
                    label = "Paste chat",
                    icon = Icons.Rounded.ContentPaste,
                    primary = false,
                    onClick = {
                        val pasted = readClipboardText(context)
                        if (!pasted.isNullOrBlank()) contextInput = pasted
                    },
                )
                if (draftText.isNotEmpty()) {
                    MiniAssistantChip(
                        label = "Clear",
                        icon = Icons.Rounded.Close,
                        primary = false,
                        onClick = { draftText = "" },
                    )
                }
            }

            // Tone Selector Chips
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
            ) {
                ReplyTone.entries.forEach { tone ->
                    val selected = tone == selectedTone
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(
                                if (selected) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.onBackground.copy(alpha = 0.08f),
                            )
                            .border(
                                1.dp,
                                if (selected) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.onBackground.copy(alpha = 0.14f),
                                RoundedCornerShape(999.dp),
                            )
                            .clickable { selectedTone = tone }
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                    ) {
                        Text(
                            text = tone.label,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                            color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onBackground,
                        )
                    }
                }
            }

            copiedNotice?.let { msg ->
                Text(
                    text = msg,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = if (isDark) Color(0xFF6EE7B7) else Color(0xFF047857),
                )
            }

            result?.let { res ->
                // Grammar Diff Card (or clean "All good" confirmation)
                if (res.originalText.isNotEmpty() && !res.hasGrammarIssues) {
                    val okColor = if (isDark) Color(0xFF6EE7B7) else Color(0xFF047857)
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(ZenithShapes.CardCompact)
                            .background(okColor.copy(alpha = 0.12f))
                            .padding(horizontal = 12.dp, vertical = 9.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = null,
                            tint = okColor,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = "All good — phrasing looks natural",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = okColor,
                        )
                    }
                } else if (res.originalText.isNotEmpty() && res.hasGrammarIssues) {
                    val addedColor = if (isDark) Color(0xFF6EE7B7) else Color(0xFF047857)
                    val removedColor = if (isDark) Color(0xFFFCA5A5) else Color(0xFFB91C1C)
                    Column(
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(ZenithShapes.CardCompact)
                            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.10f))
                            .padding(12.dp),
                    ) {
                        Text(
                            text = "NATURAL PHRASING & GRAMMAR",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        Text(
                            text = buildAnnotatedString {
                                res.diffTokens.forEachIndexed { index, token ->
                                    if (index > 0) append(" ")
                                    when (token.kind) {
                                        DiffKind.UNCHANGED -> append(token.text)
                                        DiffKind.REMOVED -> withStyle(
                                            SpanStyle(
                                                color = removedColor,
                                                textDecoration = TextDecoration.LineThrough,
                                            ),
                                        ) { append(token.text) }
                                        DiffKind.ADDED -> withStyle(
                                            SpanStyle(
                                                color = addedColor,
                                                fontWeight = FontWeight.SemiBold,
                                            ),
                                        ) { append(token.text) }
                                    }
                                }
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onBackground,
                            modifier = Modifier.semantics {
                                contentDescription = "Suggested fix: ${res.grammarFixed}"
                            },
                        )
                        val tip = if (res.showIdiomTip) "Regional phrasing updated to everyday US English." else res.whyThisWorks
                        if (tip != null) {
                            Text(
                                text = tip,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        SuggestionActionRow(
                            applyLabel = "Use in draft",
                            onApply = { draftText = res.grammarFixed },
                            onCopy = {
                                copyText(context, res.grammarFixed)
                                copiedNotice = "Copied fixed message"
                            },
                            onShare = { shareText(context, res.grammarFixed) },
                        )
                    }
                }

                // Polished Suggestions OR Smart Replies
                val items = if (res.originalText.isNotEmpty()) (res.polishedSuggestions + listOfNotNull(res.shorterAlternative)).distinct() else res.smartReplies
                val headerLabel = if (res.originalText.isNotEmpty()) {
                    "POLISHED (${res.tone.label.uppercase()}) · ${res.providerName}"
                } else {
                    "SMART REPLIES · ${res.providerName}"
                }

                if (res.originalText.isNotEmpty()) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        listOf(RefineAction.SHORTER, RefineAction.MORE_CASUAL, RefineAction.MORE_FORMAL).forEach { action ->
                            MiniAssistantChip(
                                label = action.label,
                                icon = Icons.Rounded.AutoFixHigh,
                                primary = refineAction == action,
                                onClick = {
                                    refineAction = if (refineAction == action) RefineAction.REGENERATE else action
                                },
                            )
                        }
                    }
                }

                if (items.isNotEmpty()) {
                    Text(
                        text = headerLabel,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    items.forEach { suggestion ->
                        Column(
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(ZenithShapes.CardCompact)
                                .background(MaterialTheme.colorScheme.onBackground.copy(alpha = 0.06f))
                                .border(
                                    1.dp,
                                    MaterialTheme.colorScheme.onBackground.copy(alpha = 0.12f),
                                    ZenithShapes.CardCompact,
                                )
                                .padding(12.dp),
                        ) {
                            Text(
                                text = suggestion,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onBackground,
                            )
                            SuggestionActionRow(
                                onApply = { draftText = suggestion },
                                onCopy = {
                                    copyText(context, suggestion)
                                    copiedNotice = "Copied to clipboard"
                                },
                                onShare = { shareText(context, suggestion) },
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SuggestionActionRow(
    onApply: () -> Unit,
    onCopy: () -> Unit,
    onShare: () -> Unit,
    applyLabel: String = "Use in draft",
) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        MiniAssistantChip(
            label = "Copy",
            icon = Icons.Rounded.ContentCopy,
            primary = true,
            onClick = onCopy,
        )
        MiniAssistantChip(
            label = applyLabel,
            icon = Icons.Rounded.Refresh,
            primary = false,
            onClick = onApply,
        )
        MiniAssistantChip(
            label = "Share",
            icon = Icons.Rounded.Share,
            primary = false,
            onClick = onShare,
        )
    }
}

@Composable
private fun MiniAssistantChip(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    primary: Boolean,
    onClick: () -> Unit,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .background(
                if (primary) MaterialTheme.colorScheme.primary.copy(alpha = 0.20f)
                else MaterialTheme.colorScheme.onBackground.copy(alpha = 0.09f),
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 11.dp, vertical = 6.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (primary) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onBackground.copy(alpha = 0.8f),
            modifier = Modifier.size(14.dp),
        )
        Spacer(modifier = Modifier.width(5.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = if (primary) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onBackground,
        )
    }
}

private fun readClipboardText(context: Context): String? {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return null
    val item = cm.primaryClip?.takeIf { it.itemCount > 0 }?.getItemAt(0) ?: return null
    return item.coerceToText(context)?.toString()
}

private fun copyText(context: Context, text: String) {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
    cm.setPrimaryClip(ClipData.newPlainText("Zenith Reply", text))
}

private fun shareText(context: Context, text: String) {
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, text)
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    runCatching {
        context.startActivity(Intent.createChooser(intent, "Send polished message").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}
