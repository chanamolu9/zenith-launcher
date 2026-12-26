package com.zenith.launcher.assistant

import android.text.InputType
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL

/**
 * Pluggable AI / NLP engine contract for grammar correction, context-aligned polishing,
 * and smart reply generation.
 */
interface MessageAssistantEngine {
    suspend fun analyzeDraft(
        conversationContext: List<ChatMessage>,
        draftText: String,
        tone: ReplyTone,
    ): AssistantResult

    suspend fun suggestReplies(
        conversationContext: List<ChatMessage>,
        tone: ReplyTone,
    ): List<String>
}

/**
 * Strict privacy guardrails:
 * - Never activates outside the user's explicit allow-list.
 * - Hard-blocks banking, payment, wallet, password-manager, and 2FA authenticator apps.
 * - Never reads password, OTP, PIN, or security-sensitive input fields.
 */
object AssistantPrivacyGuard {

    private val BLOCKED_PACKAGE_TOKENS = listOf(
        "bank", "chase", "wellsfargo", "bofa", "citi", "capitalone", "amex",
        "paypal", "venmo", "cashapp", "square.cash", "zelle", "wallet", "pay",
        "robinhood", "coinbase", "schwab", "fidelity", "vanguard", "stripe",
        "authenticator", "authy", "duo.mobile", "1password", "bitwarden",
        "lastpass", "dashlane", "keepass", "keychain", "settings", "packageinstaller",
    )

    private val SENSITIVE_FIELD_TOKENS = listOf(
        "password", "passwd", "passcode", "pin", "otp", "totp", "2fa",
        "cvv", "cvc", "ssn", "credit_card", "card_number", "routing", "account_number",
    )

    fun isBankingOrAuthPackage(packageName: String?): Boolean {
        val pkg = packageName?.trim()?.lowercase().orEmpty()
        if (pkg.isEmpty()) return true
        return BLOCKED_PACKAGE_TOKENS.any { token -> pkg.contains(token) }
    }

    fun shouldAllowPackage(
        packageName: String?,
        allowedPackages: Set<String>,
        assistantEnabled: Boolean,
    ): Boolean {
        if (!assistantEnabled) return false
        val pkg = packageName?.trim().orEmpty()
        if (pkg.isEmpty()) return false
        if (isBankingOrAuthPackage(pkg)) return false
        return pkg in allowedPackages
    }

    fun isSensitiveNode(
        isPassword: Boolean,
        inputType: Int = 0,
        viewIdResourceName: String? = null,
        hintText: String? = null,
    ): Boolean {
        if (isPassword) return true
        val variation = inputType and InputType.TYPE_MASK_VARIATION
        val cls = inputType and InputType.TYPE_MASK_CLASS
        if (cls == InputType.TYPE_CLASS_TEXT && (
                variation == InputType.TYPE_TEXT_VARIATION_PASSWORD ||
                    variation == InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD ||
                    variation == InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD
                )
        ) {
            return true
        }
        if (cls == InputType.TYPE_CLASS_NUMBER && variation == InputType.TYPE_NUMBER_VARIATION_PASSWORD) {
            return true
        }
        val combinedMeta = "${viewIdResourceName.orEmpty()} ${hintText.orEmpty()}".lowercase()
        return SENSITIVE_FIELD_TOKENS.any { combinedMeta.contains(it) }
    }
}

/**
 * Debounces rapid draft text edits (default 950ms) so the assistant never fires on every keystroke.
 */
class AssistantDebounceController(
    private val scope: CoroutineScope,
    private val debounceMillis: Long = 950L,
) {
    private var pendingJob: Job? = null

    fun submit(block: suspend () -> Unit) {
        pendingJob?.cancel()
        pendingJob = scope.launch {
            delay(debounceMillis)
            block()
        }
    }

    fun cancel() {
        pendingJob?.cancel()
        pendingJob = null
    }
}

/**
 * Deterministic word-level diff helper highlighting grammar/spelling changes cleanly.
 */
object SimpleWordDiff {
    fun compute(original: String, revised: String): List<TextDiffToken> {
        val origWords = original.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
        val revWords = revised.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
        if (origWords.isEmpty() && revWords.isEmpty()) return emptyList()
        if (origWords == revWords) {
            return origWords.map { TextDiffToken(it, DiffKind.UNCHANGED) }
        }

        // LCS DP table for concise chat messages (typically < 80 words)
        val n = origWords.size
        val m = revWords.size
        val dp = Array(n + 1) { IntArray(m + 1) }
        for (i in n - 1 downTo 0) {
            for (j in m - 1 downTo 0) {
                dp[i][j] = if (origWords[i] == revWords[j]) {
                    dp[i + 1][j + 1] + 1
                } else {
                    maxOf(dp[i + 1][j], dp[i][j + 1])
                }
            }
        }

        val tokens = mutableListOf<TextDiffToken>()
        var i = 0
        var j = 0
        while (i < n || j < m) {
            when {
                i < n && j < m && origWords[i] == revWords[j] -> {
                    tokens += TextDiffToken(origWords[i], DiffKind.UNCHANGED)
                    i++
                    j++
                }
                j < m && (i == n || dp[i][j + 1] >= dp[i + 1][j]) -> {
                    tokens += TextDiffToken(revWords[j], DiffKind.ADDED)
                    j++
                }
                else -> {
                    tokens += TextDiffToken(origWords[i], DiffKind.REMOVED)
                    i++
                }
            }
        }
        return tokens
    }
}

/**
 * Builds structured, provider-agnostic prompts and parses JSON responses safely without external deps.
 */
object AssistantPromptBuilder {

    fun buildAnalysisPrompt(
        conversationContext: List<ChatMessage>,
        draftText: String,
        tone: ReplyTone,
        maxContextMessages: Int = 5,
    ): String {
        val clippedContext = conversationContext
            .filter { it.text.isNotBlank() }
            .takeLast(maxContextMessages.coerceIn(1, 10))

        return buildString {
            appendLine("You are a concise, privacy-first mobile messaging assistant.")
            appendLine("Tone directive: ${tone.directive}")
            if (clippedContext.isNotEmpty()) {
                appendLine("Recent conversation context (oldest to newest):")
                clippedContext.forEach { msg ->
                    appendLine("- ${msg.sender.promptLabel}: ${msg.text.trim()}")
                }
            } else {
                appendLine("Recent conversation context: (none provided)")
            }
            if (draftText.isNotBlank()) {
                appendLine("User's current draft: \"${draftText.trim()}\"")
                appendLine(
                    "Return strict JSON with keys: " +
                        "\"grammarFixed\" (string fixing spelling/grammar while keeping original intent), " +
                        "\"polishedSuggestions\" (array of 2 context-aligned rewrites matching the tone).",
                )
            } else {
                appendLine("User has not typed a draft yet.")
                appendLine(
                    "Return strict JSON with key: " +
                        "\"smartReplies\" (array of 3 natural, ready-to-send replies aligned to the last message).",
                )
            }
        }.trim()
    }

    fun parseStructuredResponse(
        rawText: String,
        originalDraft: String,
        tone: ReplyTone,
        providerName: String = "AI Provider",
    ): AssistantResult? {
        val cleaned = rawText
            .trim()
            .removePrefix("```json")
            .removePrefix("```")
            .removeSuffix("```")
            .trim()
        val startIdx = cleaned.indexOf('{')
        val endIdx = cleaned.lastIndexOf('}')
        if (startIdx < 0 || endIdx <= startIdx) return null
        val jsonBody = cleaned.substring(startIdx, endIdx + 1)

        val grammarFixed = extractJsonString(jsonBody, "grammarFixed") ?: originalDraft.trim()
        val polished = extractJsonStringArray(jsonBody, "polishedSuggestions")
        val replies = extractJsonStringArray(jsonBody, "smartReplies")

        if (grammarFixed.isBlank() && polished.isEmpty() && replies.isEmpty()) return null

        val trimmedOriginal = originalDraft.trim()
        val effectiveFixed = grammarFixed.ifBlank { trimmedOriginal }
        val hasIssues = trimmedOriginal.isNotEmpty() && effectiveFixed != trimmedOriginal
        return AssistantResult(
            originalText = trimmedOriginal,
            grammarFixed = effectiveFixed,
            hasGrammarIssues = hasIssues,
            polishedSuggestions = polished,
            smartReplies = replies,
            tone = tone,
            diffTokens = SimpleWordDiff.compute(trimmedOriginal, effectiveFixed),
            providerName = providerName,
        )
    }

    private fun extractJsonString(json: String, key: String): String? {
        val regex = Regex("\"$key\"\\s*:\\s*\"((?:[^\"\\\\]|\\\\.)*)\"")
        val match = regex.find(json) ?: return null
        return unescapeJson(match.groupValues[1])
    }

    private fun extractJsonStringArray(json: String, key: String): List<String> {
        val arrayRegex = Regex("\"$key\"\\s*:\\s*\\[(.*?)]", setOf(RegexOption.DOT_MATCHES_ALL))
        val body = arrayRegex.find(json)?.groupValues?.get(1) ?: return emptyList()
        val itemRegex = Regex("\"((?:[^\"\\\\]|\\\\.)*)\"")
        return itemRegex.findAll(body)
            .map { unescapeJson(it.groupValues[1]).trim() }
            .filter { it.isNotEmpty() }
            .distinct()
            .toList()
    }

    private fun unescapeJson(raw: String): String {
        val sb = StringBuilder(raw.length)
        var i = 0
        while (i < raw.length) {
            val c = raw[i]
            if (c == '\\' && i + 1 < raw.length) {
                when (val next = raw[i + 1]) {
                    '"' -> sb.append('"')
                    '\\' -> sb.append('\\')
                    'n' -> sb.append('\n')
                    'r' -> sb.append('\r')
                    't' -> sb.append('\t')
                    else -> sb.append(next)
                }
                i += 2
            } else {
                sb.append(c)
                i++
            }
        }
        return sb.toString()
    }
}

/**
 * Fast, deterministic offline grammar/spelling checker, tone polisher, and smart reply generator.
 * Works immediately with zero network latency and powers offline testing & unit tests.
 */
class MockMessageAssistantEngine : MessageAssistantEngine {

    private val typoMap = mapOf(
        "teh" to "the",
        "hte" to "the",
        "adn" to "and",
        "taht" to "that",
        "waht" to "what",
        "jsut" to "just",
        "knwo" to "know",
        "tiem" to "time",
        "wich" to "which",
        "thier" to "their",
        "peice" to "piece",
        "wierd" to "weird",
        "suprise" to "surprise",
        "neccessary" to "necessary",
        "accomodate" to "accommodate",
        "recomend" to "recommend",
        "enviroment" to "environment",
        "goverment" to "government",
        "calender" to "calendar",
        "availble" to "available",
        "writting" to "writing",
        "runing" to "running",
        "comming" to "coming",
        "adress" to "address",
        "freind" to "friend",
        "beleive" to "believe",
        "recieve" to "receive",
        "recieved" to "received",
        "definately" to "definitely",
        "seperate" to "separate",
        "occured" to "occurred",
        "untill" to "until",
        "tommorow" to "tomorrow",
        "tomorow" to "tomorrow",
        "tmrw" to "tomorrow",
        "becuase" to "because",
        "bcuz" to "because",
        "bcz" to "because",
        "coz" to "because",
        "cuz" to "because",
        "alot" to "a lot",
        "im" to "I'm",
        "i'm" to "I'm",
        "ive" to "I've",
        "id" to "I'd",
        "dont" to "don't",
        "doesnt" to "doesn't",
        "cant" to "can't",
        "wont" to "won't",
        "didnt" to "didn't",
        "isnt" to "isn't",
        "arent" to "aren't",
        "wasnt" to "wasn't",
        "werent" to "weren't",
        "hasnt" to "hasn't",
        "havent" to "haven't",
        "couldnt" to "couldn't",
        "wouldnt" to "wouldn't",
        "shouldnt" to "shouldn't",
        "thats" to "that's",
        "whats" to "what's",
        "youre" to "you're",
        "theyre" to "they're",
        "hes" to "he's",
        "shes" to "she's",
        "lets" to "let's",
        "u" to "you",
        "ur" to "your",
        "wat" to "what",
        "wht" to "what",
        "hav" to "have",
        "hve" to "have",
        "cld" to "could",
        "shld" to "should",
        "wld" to "would",
        "msg" to "message",
        "abt" to "about",
        "sry" to "sorry",
        "pls" to "please",
        "plz" to "please",
        "thx" to "thanks",
        "thnx" to "thanks",
        "thanx" to "thanks",
        "ty" to "thank you",
        "tysm" to "thank you so much",
        "rn" to "right now",
        "btw" to "by the way",
        "idk" to "I don't know",
        "lmk" to "let me know",
        "omw" to "on my way",
        "nvm" to "never mind",
        "tbh" to "to be honest",
        "asap" to "as soon as possible",
        "gonna" to "going to",
        "wanna" to "want to",
        "kinda" to "kind of",
        "lemme" to "let me",
        "gimme" to "give me",
    )

    private val phraseGrammarFixes: List<Pair<Regex, String>> = listOf(
        Regex("\\bcould of\\b", RegexOption.IGNORE_CASE) to "could have",
        Regex("\\bshould of\\b", RegexOption.IGNORE_CASE) to "should have",
        Regex("\\bwould of\\b", RegexOption.IGNORE_CASE) to "would have",
        Regex("\\bmust of\\b", RegexOption.IGNORE_CASE) to "must have",
        Regex("\\bu r\\b", RegexOption.IGNORE_CASE) to "you are",
        Regex("\\br u\\b", RegexOption.IGNORE_CASE) to "are you",
        Regex("\\bhe dont\\b", RegexOption.IGNORE_CASE) to "he doesn't",
        Regex("\\bshe dont\\b", RegexOption.IGNORE_CASE) to "she doesn't",
        Regex("\\bit dont\\b", RegexOption.IGNORE_CASE) to "it doesn't",
        Regex("\\bwe was\\b", RegexOption.IGNORE_CASE) to "we were",
        Regex("\\bthey was\\b", RegexOption.IGNORE_CASE) to "they were",
        Regex("\\byou was\\b", RegexOption.IGNORE_CASE) to "you were",
        Regex("\\ba (apple|email|update|hour|issue|option|idea|event|office|answer)\\b", RegexOption.IGNORE_CASE) to "an $1",
        Regex("\\b(\\w+)\\s+\\1\\b", RegexOption.IGNORE_CASE) to "$1",
    )

    override suspend fun analyzeDraft(
        conversationContext: List<ChatMessage>,
        draftText: String,
        tone: ReplyTone,
    ): AssistantResult {
        val original = draftText.trim()
        if (original.isEmpty()) {
            val replies = suggestReplies(conversationContext, tone)
            return AssistantResult(
                originalText = "",
                grammarFixed = "",
                hasGrammarIssues = false,
                polishedSuggestions = emptyList(),
                smartReplies = replies,
                tone = tone,
                diffTokens = emptyList(),
                providerName = "On-Device",
            )
        }

        val fixed = fixGrammarAndSpelling(original)
        val hasIssues = fixed != original
        val polished = buildPolishedRewrites(fixed, conversationContext, tone)

        return AssistantResult(
            originalText = original,
            grammarFixed = fixed,
            hasGrammarIssues = hasIssues,
            polishedSuggestions = polished,
            smartReplies = emptyList(),
            tone = tone,
            diffTokens = SimpleWordDiff.compute(original, fixed),
            providerName = "On-Device",
        )
    }

    override suspend fun suggestReplies(
        conversationContext: List<ChatMessage>,
        tone: ReplyTone,
    ): List<String> {
        val lastIncoming = conversationContext
            .lastOrNull { it.sender != MessageSender.SELF && it.text.isNotBlank() }
            ?.text
            ?.trim()
            ?: conversationContext.lastOrNull { it.text.isNotBlank() }?.text?.trim().orEmpty()
        val lower = lastIncoming.lowercase()

        val base = when {
            lower.contains("time") || lower.contains("meet") || lower.contains("call") || lower.contains("schedule") -> listOf(
                "That works for me — let's lock it in.",
                "Could we push it by 30 minutes? Otherwise I'm free.",
                "Sounds good! Send over the invite when you're ready.",
            )
            lower.contains("where") || lower.contains("eta") || lower.contains("on your way") || lower.contains("here yet") -> listOf(
                "On my way now — should be there in about 10 minutes!",
                "Just heading out now, I'll let you know once I'm close.",
                "Running a few minutes behind, almost there!",
            )
            lower.contains("lunch") || lower.contains("dinner") || lower.contains("coffee") || lower.contains("free") || lower.contains("weekend") || lower.contains("tonight") -> listOf(
                "I'd love to! What time works best for you?",
                "Count me in — just let me know the place and time.",
                "Let me check my schedule and confirm shortly.",
            )
            lower.contains("how are") || lower.contains("how's it") || lower.contains("what's up") || lower.contains("whats up") || lower.contains("doing") -> listOf(
                "Doing great, thanks for asking! How have you been?",
                "All good on my end! What's new with you?",
                "Pretty busy today, but hanging in there — how about you?",
            )
            lower.contains("update") || lower.contains("status") || lower.contains("ready") || lower.contains("send") || lower.contains("check") -> listOf(
                "I'm working on it now and will send an update shortly.",
                "Just wrapped it up — sending it over to you now.",
                "Let me review the details and get right back to you.",
            )
            lower.contains("thank") || lower.contains("appreciate") -> listOf(
                "You're very welcome! Happy to help anytime.",
                "Anytime — let me know if you need anything else.",
                "Glad I could help!",
            )
            lower.contains("sorry") || lower.contains("apolog") || lower.contains("late") -> listOf(
                "No worries at all — take your time!",
                "Totally fine, thanks for letting me know.",
                "All good! Just ping me when you're ready.",
            )
            lower.contains("?") -> listOf(
                "Yes, that sounds great to me.",
                "Let me double-check and get right back to you.",
                "I'll take a look shortly and confirm.",
            )
            lower.isNotEmpty() -> listOf(
                "Sounds good, thanks for the update!",
                "Got it — I'll follow up shortly.",
                "Appreciate the heads-up!",
            )
            else -> listOf(
                "Hey! Just checking in — how's everything going?",
                "Thanks for reaching out! Let me get back to you shortly.",
                "Sounds great, let's connect soon.",
            )
        }

        return base.map { applyToneStyling(it, tone) }.distinct()
    }

    internal fun fixGrammarAndSpelling(input: String): String {
        var working = input.trim().replace(Regex("\\s+"), " ")
        if (working.isEmpty()) return ""

        // Apply multi-word phrase grammar fixes before word-level correction
        phraseGrammarFixes.forEach { (pattern, replacement) ->
            working = working.replace(pattern, replacement)
        }

        val tokens = working.split(" ")
        val corrected = tokens.mapIndexed { idx, rawToken ->
            val leadingPunct = rawToken.takeWhile { !it.isLetterOrDigit() && it != '\'' }
            val trailingPunct = rawToken.takeLastWhile { !it.isLetterOrDigit() && it != '\'' }
            val coreEnd = (rawToken.length - trailingPunct.length).coerceAtLeast(leadingPunct.length)
            val core = rawToken.substring(leadingPunct.length, coreEnd)
            val lowerCore = core.lowercase()

            val mapped = when {
                lowerCore == "i" -> "I"
                typoMap.containsKey(lowerCore) -> {
                    val repl = typoMap.getValue(lowerCore)
                    if (core.firstOrNull()?.isUpperCase() == true) {
                        repl.replaceFirstChar { it.uppercase() }
                    } else {
                        repl
                    }
                }
                else -> core
            }

            val withSentenceCase = if (idx == 0 && mapped.isNotEmpty()) {
                mapped.replaceFirstChar { it.uppercase() }
            } else {
                mapped
            }
            "$leadingPunct$withSentenceCase$trailingPunct"
        }.joinToString(" ")
            .replace(Regex("\\s+([,.!?])"), "$1")

        // Ensure sensible terminal punctuation for multi-word sentences
        val lastChar = corrected.last()
        return if (tokens.size >= 3 && lastChar !in setOf('.', '!', '?', '…')) {
            val isQuestion = corrected.lowercase().let {
                it.startsWith("can ") || it.startsWith("could ") || it.startsWith("would ") ||
                    it.startsWith("do ") || it.startsWith("did ") || it.startsWith("are ") ||
                    it.startsWith("is ") || it.startsWith("what ") || it.startsWith("when ") ||
                    it.startsWith("where ") || it.startsWith("why ") || it.startsWith("how ")
            }
            corrected + if (isQuestion) "?" else "."
        } else {
            corrected
        }
    }

    private fun buildPolishedRewrites(
        fixed: String,
        context: List<ChatMessage>,
        tone: ReplyTone,
    ): List<String> {
        val lastOther = context.lastOrNull { it.sender == MessageSender.OTHER }?.text
            ?: context.lastOrNull { it.text.isNotBlank() }?.text.orEmpty()
        val otherLower = lastOther.lowercase()
        val draftLower = fixed.lowercase()
        val bodyNoEnd = fixed.trimEnd('.', '!')
        val lowerLead = fixed.replaceFirstChar { it.lowercase() }

        val primary = applyToneStyling(fixed, tone)
        val contextAware = when {
            (otherLower.contains("time") || otherLower.contains("meet") || otherLower.contains("call") || otherLower.contains("schedule")) &&
                (draftLower.contains("can't") || draftLower.contains("busy") || draftLower.contains("not free") || draftLower.contains("reschedule")) ->
                "Thanks for checking in — $lowerLead Could we find another time that works?"
            (otherLower.contains("time") || otherLower.contains("meet") || otherLower.contains("call")) &&
                (draftLower.contains("yes") || draftLower.contains("sure") || draftLower.contains("works") || draftLower.contains("ok") || draftLower.contains("good")) ->
                "Sounds great — $lowerLead Looking forward to it!"
            draftLower.contains("sorry") || draftLower.contains("late") || draftLower.contains("delay") ->
                "Apologies for the delay — $lowerLead Thanks for your patience!"
            otherLower.contains("?") -> when (tone) {
                ReplyTone.PROFESSIONAL -> "Thank you for asking. $bodyNoEnd. Please let me know if you need any further details."
                ReplyTone.FRIENDLY_CASUAL -> "Sure thing! $bodyNoEnd — let me know what you think."
                ReplyTone.CONCISE -> shortenText(fixed)
                ReplyTone.POLITE_FIRM -> "Thanks for reaching out — $lowerLead"
                ReplyTone.MATCH_CHAT -> "Sure — $lowerLead"
            }
            else -> when (tone) {
                ReplyTone.PROFESSIONAL -> "Thanks for the message. $bodyNoEnd. Please let me know if that works for you."
                ReplyTone.FRIENDLY_CASUAL -> "$bodyNoEnd! Let me know what you think."
                ReplyTone.CONCISE -> shortenText(fixed)
                ReplyTone.POLITE_FIRM -> "I appreciate you checking in, however $lowerLead"
                ReplyTone.MATCH_CHAT -> "Sounds good! $fixed"
            }
        }
        return listOf(primary, applyToneStyling(contextAware, tone))
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
    }

    private fun applyToneStyling(text: String, tone: ReplyTone): String {
        val clean = text.trim()
        return when (tone) {
            ReplyTone.MATCH_CHAT -> clean
            ReplyTone.PROFESSIONAL -> clean
                .replace(Regex("\\bHey\\b", RegexOption.IGNORE_CASE), "Hello")
                .replace(Regex("\\bthanks\\b", RegexOption.IGNORE_CASE), "thank you")
                .replace("!", ".")
            ReplyTone.FRIENDLY_CASUAL -> if (clean.endsWith(".")) {
                clean.dropLast(1) + "!"
            } else {
                clean
            }
            ReplyTone.CONCISE -> shortenText(clean)
            ReplyTone.POLITE_FIRM -> if (clean.lowercase().startsWith("thank") || clean.lowercase().startsWith("i appreciate")) {
                clean
            } else {
                "Thanks for understanding — ${clean.replaceFirstChar { it.lowercase() }}"
            }
        }
    }

    private fun shortenText(text: String): String {
        return text
            .replace(Regex("\\bjust wanted to let you know that\\b", RegexOption.IGNORE_CASE), "")
            .replace(Regex("\\bI think that\\b", RegexOption.IGNORE_CASE), "")
            .replace(Regex("\\bplease let me know if\\b", RegexOption.IGNORE_CASE), "LMK if")
            .replace(Regex("\\s+"), " ")
            .trim()
            .replaceFirstChar { it.uppercase() }
    }
}

/**
 * Pluggable remote Gemini API adapter backed by the user's Keystore-encrypted API key.
 * Falls back cleanly to [fallbackEngine] whenever offline, unconfigured, or rate-limited.
 */
class GeminiMessageAssistantEngine(
    private val apiKeyProvider: () -> String?,
    private val modelProvider: () -> String,
    private val endpointProvider: () -> String,
    private val fallbackEngine: MessageAssistantEngine = MockMessageAssistantEngine(),
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) : MessageAssistantEngine {

    override suspend fun analyzeDraft(
        conversationContext: List<ChatMessage>,
        draftText: String,
        tone: ReplyTone,
    ): AssistantResult {
        val apiKey = apiKeyProvider()?.trim().orEmpty()
        if (apiKey.isEmpty()) {
            return fallbackEngine.analyzeDraft(conversationContext, draftText, tone)
        }
        val prompt = AssistantPromptBuilder.buildAnalysisPrompt(
            conversationContext = conversationContext,
            draftText = draftText,
            tone = tone,
        )
        val raw = callGeminiApi(apiKey, prompt)
        if (raw != null) {
            AssistantPromptBuilder.parseStructuredResponse(
                rawText = raw,
                originalDraft = draftText,
                tone = tone,
                providerName = modelProvider().ifBlank { "Gemini" },
            )?.let { return it }
        }
        return fallbackEngine.analyzeDraft(conversationContext, draftText, tone)
    }

    override suspend fun suggestReplies(
        conversationContext: List<ChatMessage>,
        tone: ReplyTone,
    ): List<String> {
        val result = analyzeDraft(conversationContext, "", tone)
        return result.smartReplies.ifEmpty { fallbackEngine.suggestReplies(conversationContext, tone) }
    }

    private suspend fun callGeminiApi(apiKey: String, prompt: String): String? = withContext(ioDispatcher) {
        runCatching {
            val model = modelProvider().trim().ifEmpty { "gemini-2.5-flash" }
            val customBase = endpointProvider().trim()
            val urlString = if (customBase.startsWith("https://")) {
                customBase
            } else {
                "https://generativelanguage.googleapis.com/v1beta/models/$model:generateContent?key=$apiKey"
            }
            val conn = (URL(urlString).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 7_000
                readTimeout = 10_000
                doOutput = true
                setRequestProperty("Content-Type", "application/json")
                if (customBase.startsWith("https://")) {
                    setRequestProperty("x-goog-api-key", apiKey)
                }
            }
            val escapedPrompt = prompt
                .replace("\\", "\\\\")
                .replace("\"", "\\\"")
                .replace("\n", "\\n")
            val payload = """
                {
                  "contents": [{"parts": [{"text": "$escapedPrompt"}]}],
                  "generationConfig": {"temperature": 0.35, "responseMimeType": "application/json"}
                }
            """.trimIndent()
            OutputStreamWriter(conn.outputStream, Charsets.UTF_8).use { it.write(payload) }
            if (conn.responseCode !in 200..299) return@runCatching null
            val body = BufferedReader(InputStreamReader(conn.inputStream, Charsets.UTF_8)).use { it.readText() }
            // Extract text field from Gemini response JSON
            val textRegex = Regex("\"text\"\\s*:\\s*\"((?:[^\"\\\\]|\\\\.)*)\"")
            val rawCandidate = textRegex.find(body)?.groupValues?.get(1) ?: return@runCatching null
            rawCandidate
                .replace("\\n", "\n")
                .replace("\\\"", "\"")
                .replace("\\\\", "\\")
        }.getOrNull()
    }
}
