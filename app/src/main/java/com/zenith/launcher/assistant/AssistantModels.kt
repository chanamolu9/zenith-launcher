package com.zenith.launcher.assistant

import androidx.compose.runtime.Immutable

enum class MessageSender(val promptLabel: String) {
    SELF("You"),
    OTHER("Other"),
    UNKNOWN("Participant"),
}

@Immutable
data class ChatMessage(
    val sender: MessageSender,
    val text: String,
    val timestampMillis: Long = 0L,
)

enum class ReplyTone(
    val label: String,
    val directive: String,
) {
    MATCH_CHAT(
        label = "Match Chat",
        directive = "Match the tone, formality, and rhythm of the recent conversation naturally.",
    ),
    PROFESSIONAL(
        label = "Professional",
        directive = "Use clear, polished, professional business language.",
    ),
    FRIENDLY_CASUAL(
        label = "Friendly",
        directive = "Use warm, friendly, conversational language.",
    ),
    CONCISE(
        label = "Concise",
        directive = "Be brief, direct, and easy to scan in as few words as possible.",
    ),
    POLITE_FIRM(
        label = "Polite & Firm",
        directive = "Be respectful and courteous while setting a clear, firm boundary.",
    ),
}

enum class DiffKind {
    UNCHANGED,
    REMOVED,
    ADDED,
}

@Immutable
data class TextDiffToken(
    val text: String,
    val kind: DiffKind,
)

@Immutable
data class AssistantResult(
    val originalText: String,
    val grammarFixed: String,
    val hasGrammarIssues: Boolean,
    val polishedSuggestions: List<String>,
    val smartReplies: List<String>,
    val tone: ReplyTone,
    val diffTokens: List<TextDiffToken>,
    val providerName: String = "On-Device",
)

@Immutable
data class AssistantSettings(
    val enabled: Boolean = false,
    val autoDetectGrammar: Boolean = true,
    val contextAlignedPolish: Boolean = true,
    val floatingBubbleEnabled: Boolean = true,
    val defaultTone: ReplyTone = ReplyTone.MATCH_CHAT,
    val contextDepth: Int = 5,
    val allowedPackages: Set<String> = DEFAULT_MESSAGING_PACKAGES,
    val customEndpoint: String = "",
    val modelName: String = "gemini-2.5-flash",
    val hasApiKeyConfigured: Boolean = false,
) {
    companion object {
        val DEFAULT_MESSAGING_PACKAGES: Set<String> = setOf(
            "com.whatsapp",
            "com.whatsapp.w4b",
            "com.google.android.apps.messaging",
            "com.samsung.android.messaging",
            "com.android.mms",
            "com.oneplus.mms",
            "com.motorola.messaging",
            "com.instagram.android",
            "org.telegram.messenger",
            "org.telegram.messenger.web",
            "org.thunderdog.challegram",
            "com.facebook.orca",
            "com.facebook.mlite",
            "org.thoughtcrime.securesms",
            "com.snapchat.android",
            "com.viber.voip",
            "com.discord",
            "com.Slack",
            "com.microsoft.teams",
            "com.google.android.gm",
            "com.microsoft.office.outlook",
            "com.linkedin.android",
            "com.twitter.android",
            "com.instagram.barcelona",
            "com.reddit.frontpage",
        )
    }
}

/**
 * In-memory share payload when the user shares copied chat text or a screenshot to Zenith.
 * Never persisted to disk.
 */
@Immutable
data class SharedAssistantContext(
    val conversationLines: List<ChatMessage> = emptyList(),
    val initialDraft: String = "",
    val screenshotUriString: String? = null,
    val sourceLabel: String = "Manual Draft",
)
