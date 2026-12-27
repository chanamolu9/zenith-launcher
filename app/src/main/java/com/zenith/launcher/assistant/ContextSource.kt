package com.zenith.launcher.assistant

import androidx.compose.runtime.Immutable

enum class ContextSourceType(val label: String) {
    SHARE_OCR("Screenshot / Share"),
    NOTIFICATION_LISTENER("Notifications"),
    ACCESSIBILITY_LIVE("Live Chat"),
    MANUAL_COMPOSER("Manual"),
}

/**
 * Normalized in-memory conversation thread produced by any [ContextSource].
 * Never persisted to disk or written to logs.
 */
@Immutable
data class ConversationThread(
    val packageName: String,
    val threadKey: String,
    val title: String,
    val messages: List<ChatMessage>,
    val isGroupChat: Boolean,
    val sourceType: ContextSourceType,
)

/**
 * Pluggable Android-safe context capture source.
 * Implementations read conversation snippets strictly in memory from allow-listed apps.
 */
interface ContextSource {
    val sourceType: ContextSourceType
    fun captureRecentThreads(maxMessages: Int = 5): List<ConversationThread>
}

/**
 * Reads rolling in-memory messaging threads captured by [com.zenith.launcher.service.ZenithNotificationListenerService].
 */
class NotificationContextSource(
    private val buffer: NotificationThreadBuffer,
    private val settingsProvider: () -> AssistantSettings,
) : ContextSource {

    override val sourceType: ContextSourceType = ContextSourceType.NOTIFICATION_LISTENER

    override fun captureRecentThreads(maxMessages: Int): List<ConversationThread> {
        val settings = settingsProvider()
        return buffer.snapshotThreads(maxMessages)
            .filter { (pkg, _, _) ->
                AssistantPrivacyGuard.shouldAllowPackage(pkg, settings.allowedPackages, settings.enabled)
            }
            .map { (pkg, convKey, messages) ->
                val distinctOtherSpeakers = messages
                    .filter { it.sender != MessageSender.SELF }
                    .mapNotNull { it.senderName?.trim()?.takeIf { n -> n.isNotEmpty() } }
                    .distinct()
                val title = convKey
                    .substringAfterLast('|')
                    .takeIf { it.isNotBlank() && !it.startsWith("0|") }
                    ?: distinctOtherSpeakers.firstOrNull()
                    ?: pkg.substringAfterLast('.').replaceFirstChar { it.uppercase() }
                ConversationThread(
                    packageName = pkg,
                    threadKey = convKey,
                    title = title,
                    messages = messages,
                    isGroupChat = distinctOtherSpeakers.size >= 2,
                    sourceType = ContextSourceType.NOTIFICATION_LISTENER,
                )
            }
    }
}

/**
 * Wraps the active in-memory live chat snapshot from [ConversationAssistantCoordinator] (opt-in Accessibility).
 */
class AccessibilityContextSource(
    private val snapshotProvider: () -> Pair<String?, List<ChatMessage>>,
    private val settingsProvider: () -> AssistantSettings,
) : ContextSource {

    override val sourceType: ContextSourceType = ContextSourceType.ACCESSIBILITY_LIVE

    override fun captureRecentThreads(maxMessages: Int): List<ConversationThread> {
        val settings = settingsProvider()
        val (pkg, msgs) = snapshotProvider()
        if (pkg.isNullOrBlank() || msgs.isEmpty()) return emptyList()
        if (!AssistantPrivacyGuard.shouldAllowPackage(pkg, settings.allowedPackages, settings.enabled)) {
            return emptyList()
        }
        val clipped = msgs.takeLast(maxMessages.coerceIn(1, 10))
        val speakers = clipped.mapNotNull { it.senderName?.takeIf { n -> n.isNotBlank() } }.distinct()
        return listOf(
            ConversationThread(
                packageName = pkg,
                threadKey = "live|$pkg",
                title = pkg.substringAfterLast('.').replaceFirstChar { it.uppercase() },
                messages = clipped,
                isGroupChat = speakers.size >= 2,
                sourceType = ContextSourceType.ACCESSIBILITY_LIVE,
            ),
        )
    }
}

/**
 * Coordinates multiple [ContextSource] implementations in priority order without persisting chat data.
 */
class ContextSourcePipeline(
    private val sources: List<ContextSource>,
) {
    fun captureAllThreads(maxMessages: Int = 5): List<ConversationThread> {
        val seen = LinkedHashSet<String>()
        val result = mutableListOf<ConversationThread>()
        sources.forEach { source ->
            source.captureRecentThreads(maxMessages).forEach { thread ->
                val dedupKey = "${thread.packageName}|${thread.threadKey}"
                if (seen.add(dedupKey)) {
                    result += thread
                }
            }
        }
        return result
    }
}
