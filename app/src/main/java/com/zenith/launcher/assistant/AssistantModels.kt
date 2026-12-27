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
    val senderName: String? = null,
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
    SHORT_AND_CASUAL(
        label = "Short & Casual",
        directive = "Be very brief and relaxed — a few casual words, no formality.",
    ),
    FUNNY_LIGHT(
        label = "Funny / Light",
        directive = "Add a light, playful, good-natured touch without being sarcastic or over the top.",
    ),
}

/**
 * Post-generation refinement actions offered as chips under an assistant result.
 */
enum class RefineAction(val label: String) {
    REGENERATE("Regenerate"),
    SHORTER("Shorter"),
    MORE_CASUAL("More Casual"),
    MORE_FORMAL("More Formal"),
}

/**
 * Native US English register applied on top of the chosen reply tone.
 */
enum class UsEnglishStyle(
    val label: String,
    val promptDirective: String,
) {
    EVERYDAY_CASUAL(
        label = "Everyday Casual",
        promptDirective = "Use natural, warm, everyday American English — contractions welcome, no stiff phrasing.",
    ),
    WORKPLACE_POLISHED(
        label = "Workplace Polished",
        promptDirective = "Use clear, polished, professional US business English suitable for work email and Slack.",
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
    val shorterAlternative: String? = null,
    val whyThisWorks: String? = null,
    val usEnglishStyle: UsEnglishStyle = UsEnglishStyle.EVERYDAY_CASUAL,
    val showIdiomTip: Boolean = false,
)

@Immutable
data class AssistantSettings(
    val enabled: Boolean = false,
    val autoDetectGrammar: Boolean = true,
    val contextAlignedPolish: Boolean = true,
    val floatingBubbleEnabled: Boolean = true,
    val defaultTone: ReplyTone = ReplyTone.MATCH_CHAT,
    val usEnglishStyle: UsEnglishStyle = UsEnglishStyle.EVERYDAY_CASUAL,
    val showIdiomTip: Boolean = true,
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
 * In-memory share payload when the user shares copied chat text or screenshot(s) to Zenith.
 * Never persisted to disk.
 */
@Immutable
data class SharedAssistantContext(
    val conversationLines: List<ChatMessage> = emptyList(),
    val initialDraft: String = "",
    val screenshotUriString: String? = null,
    val screenshotUris: List<String> = emptyList(),
    val sourceLabel: String = "Manual Draft",
) {
    val allScreenshotUris: List<String>
        get() = (listOfNotNull(screenshotUriString?.takeIf { it.isNotBlank() }) + screenshotUris)
            .distinct()
}

typealias DraftAnalysisResult = AssistantResult
typealias WritingAssistantEngine = MessageAssistantEngine
typealias MockWritingAssistantEngine = MockMessageAssistantEngine
