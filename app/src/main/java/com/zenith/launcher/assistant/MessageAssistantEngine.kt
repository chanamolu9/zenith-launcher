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
        style: UsEnglishStyle = UsEnglishStyle.EVERYDAY_CASUAL,
        refineAction: RefineAction = RefineAction.REGENERATE,
    ): AssistantResult

    suspend fun suggestReplies(
        conversationContext: List<ChatMessage>,
        tone: ReplyTone,
        style: UsEnglishStyle = UsEnglishStyle.EVERYDAY_CASUAL,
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
 * Debounces rapid draft text edits (default 900ms) so the assistant never fires on every keystroke.
 */
class AssistantDebounceController(
    private val scope: CoroutineScope,
    private val debounceMillis: Long = 900L,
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

    internal fun StringBuilder.appendRegionalEnglishRules() {
        appendLine("The user may write Indian English, South Asian office English, or informal texting.")
        appendLine("Treat these as valid regional or informal English, never as ignorance. Quietly recast regional phrasing into warm, natural global English while preserving intent, warmth, names, honorifics (ji, dear, bro, sis), emojis, and appropriate exclamation.")
        appendLine("Normalize high-frequency phrasing naturally: prepone -> move earlier; revert/revert back -> reply/get back; do the needful -> take the next step; pass out of/from college -> graduate from; good name -> name; out of station -> out of town; cousin brother/sister -> cousin; I have a doubt -> I have a question; kindly -> please; years/months/days back -> ago; today morning -> this morning; yesterday night -> last night; cope up with -> cope with; discuss about -> discuss; reply/return back -> reply/return; repeat again -> repeat; more better -> better; didn't got/went -> didn't get/go; congrats for -> congrats on; order for a coffee -> order a coffee; marry with -> marry / married to; explain me X -> explain X to me; tell to me -> tell me; reach to -> reach / reach out to; entered into a room -> entered the room; pls/plz/u/ur/r/btw/tmrw -> contextual natural English.")
        appendLine("Birthday and wish rules: \"many many happy wishes\" -> \"Happy birthday!\"; \"many happy wishes\" -> \"Happy birthday!\"; \"many many happy returns of the day\" -> \"Happy birthday! Wishing you many more wonderful years ahead.\"; \"happy belated\" -> \"Happy belated birthday!\"; \"hbd dear\" -> \"Happy birthday, dear!\". Do not mark valid traditional \"many happy returns of the day\" as wrong — only modernize it in polishedSuggestions.")
        appendLine("Never strip exclamation or warmth from birthday wishes or congratulations even when tone is professional.")
    }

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
            appendLine("You are editing a personal chat message, not grading the writer.")
            appendRegionalEnglishRules()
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
                        "\"grammarFixed\" (minimally corrected natural version keeping intent & warmth), " +
                        "\"polishedSuggestions\" (array of exactly 2 send-ready rewrites matching the tone).",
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

    internal fun extractJsonString(json: String, key: String): String? {
        val regex = Regex("\"$key\"\\s*:\\s*\"((?:[^\"\\\\]|\\\\.)*)\"")
        val match = regex.find(json) ?: return null
        return unescapeJson(match.groupValues[1])
    }

    internal fun extractJsonStringArray(json: String, key: String): List<String> {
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
        // American English spelling normalization
        "colour" to "color",
        "colours" to "colors",
        "favourite" to "favorite",
        "favourites" to "favorites",
        "organise" to "organize",
        "organised" to "organized",
        "organising" to "organizing",
        "realise" to "realize",
        "realised" to "realized",
        "realising" to "realizing",
        "cancelled" to "canceled",
        "travelling" to "traveling",
        "traveller" to "traveler",
        "behaviour" to "behavior",
        "honour" to "honor",
        "centre" to "center",
        "apologise" to "apologize",
        "apologised" to "apologized",
        "recognise" to "recognize",
        "neighbour" to "neighbor",
        "neighbours" to "neighbors",
        "programme" to "program",
        // Common typos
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
        "u" to "you",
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
        "bday" to "birthday",
        "cya" to "see you",
        "l8r" to "later",
        "gr8" to "great",
        "w8" to "wait",
    )

    // Words where intentional repetition should NEVER be auto-collapsed
    private val protectedDuplicates = setOf("very", "bye", "ha", "so", "many", "no", "yes", "yeah", "well", "ok", "okay", "long", "far", "dear", "chomp", "knock")

    // Stage 1: Exact whole-message birthday & wish normalizations (run BEFORE duplicate collapse)
    private val wholeMessageWishRules: List<Pair<Regex, (MatchResult) -> String>> = listOf(
        Regex("^\\s*many\\s+many\\s+happy\\s+wishes(?:\\s+to\\s+you)?[.!\\s]*$", RegexOption.IGNORE_CASE) to { "Happy birthday!" },
        Regex("^\\s*many\\s+happy\\s+wishes(?:\\s+to\\s+you)?[.!\\s]*$", RegexOption.IGNORE_CASE) to { "Happy birthday!" },
        Regex("^\\s*many\\s+many\\s+happy\\s+birthday(?:\\s+to\\s+you)?[.!\\s]*$", RegexOption.IGNORE_CASE) to { "Happy birthday!" },
        Regex("^\\s*(?:wishing\\s+you\\s+)?many\\s+many\\s+happy\\s+returns\\s+of\\s+the\\s+day[.!\\s]*$", RegexOption.IGNORE_CASE) to {
            "Happy birthday! Wishing you many more wonderful years ahead."
        },
        Regex("^\\s*happy\\s+belated[.!\\s]*$", RegexOption.IGNORE_CASE) to { "Happy belated birthday!" },
        Regex("^\\s*belated\\s+happy\\s+birthday[.!\\s]*$", RegexOption.IGNORE_CASE) to { "Happy belated birthday!" },
        Regex("^\\s*hbd[.!\\s]*$", RegexOption.IGNORE_CASE) to { "Happy birthday!" },
        Regex("^\\s*hbd\\s+dear[.!\\s]*$", RegexOption.IGNORE_CASE) to { "Happy birthday, dear!" },
        Regex("^\\s*hbd\\s+([a-zA-Z][\\p{L}'-]*)[.!\\s]*$", RegexOption.IGNORE_CASE) to { m ->
            val name = m.groupValues[1].replaceFirstChar { it.uppercase() }
            "Happy birthday, $name!"
        },
        Regex("^\\s*happy\\s+bday[.!\\s]*$", RegexOption.IGNORE_CASE) to { "Happy birthday!" },
        Regex("^\\s*gm[.!\\s]*$", RegexOption.IGNORE_CASE) to { "Good morning!" },
        Regex("^\\s*gn[.!\\s]*$", RegexOption.IGNORE_CASE) to { "Good night!" },
        Regex("^\\s*tc[.!\\s]*$", RegexOption.IGNORE_CASE) to { "Take care!" },
    )

    // Stage 2: Contextual Indian-English / South Asian phrasing -> natural global English
    private val regionalPhraseRules: List<Pair<Regex, (MatchResult) -> String>> = listOf(
        Regex("\\bmany\\s+many\\s+happy\\s+wishes\\b", RegexOption.IGNORE_CASE) to { "happy birthday" },
        Regex("\\bmany\\s+happy\\s+wishes\\b", RegexOption.IGNORE_CASE) to { "happy birthday" },
        Regex("\\bmany\\s+many\\s+happy\\s+returns\\s+of\\s+the\\s+day\\b", RegexOption.IGNORE_CASE) to {
            "Happy birthday! Wishing you many more wonderful years ahead"
        },
        Regex("\\bbelated\\s+happy\\s+birthday\\b", RegexOption.IGNORE_CASE) to { "happy belated birthday" },
        Regex("\\bprepone\\s+((?:the|our|this|that|my)\\s+\\w+)\\b", RegexOption.IGNORE_CASE) to { m -> "move ${m.groupValues[1]} earlier" },
        Regex("\\bpreponed\\b", RegexOption.IGNORE_CASE) to { "moved earlier" },
        Regex("\\b(?:please|kindly)\\s+do\\s+the\\s+needful\\s+and\\s+revert(?:\\s+back)?\\b", RegexOption.IGNORE_CASE) to {
            "please take the next step and reply when done"
        },
        Regex("\\b(?:please|kindly)\\s+do\\s+the\\s+needful\\b", RegexOption.IGNORE_CASE) to { "please take the next step" },
        Regex("\\b(?:please|kindly)\\s+revert\\s+at\\s+the\\s+earliest\\b", RegexOption.IGNORE_CASE) to { "please reply as soon as you can" },
        Regex("\\brevert\\s+back\\s+to\\s+(me|you|him|her|them|us)\\b", RegexOption.IGNORE_CASE) to { m -> "get back to ${m.groupValues[1]}" },
        Regex("\\b(?:please|kindly)\\s+revert(?:\\s+back)?\\b", RegexOption.IGNORE_CASE) to { "please reply" },
        Regex("\\bpassed\\s+out\\s+(?:from|of)\\s+(?!the\\s+heat\\b)((?:[A-Z][\\p{L}&.'-]*\\s+){0,3}(?:university|college|school|institute|academy|polytechnic)|[A-Z][\\p{L}&.'-]+(?:\\s+[A-Z][\\p{L}&.'-]+){1,3})\\b", RegexOption.IGNORE_CASE) to { m ->
            "graduated from ${m.groupValues[1]}"
        },
        Regex("\\bwhat\\s+is\\s+your\\s+good\\s+name\\b", RegexOption.IGNORE_CASE) to { "what's your name" },
        Regex("\\bwhat's\\s+your\\s+good\\s+name\\b", RegexOption.IGNORE_CASE) to { "what's your name" },
        Regex("\\bcousin\\s+(?:brother|sister)\\b", RegexOption.IGNORE_CASE) to { "cousin" },
        Regex("\\bout\\s+of\\s+station\\b", RegexOption.IGNORE_CASE) to { "out of town" },
        Regex("\\bnative\\s+place\\b", RegexOption.IGNORE_CASE) to { "hometown" },
        Regex("\\bcent\\s+percent\\b", RegexOption.IGNORE_CASE) to { "completely" },
        Regex("\\btry\\s+my\\s+level\\s+best\\b", RegexOption.IGNORE_CASE) to { "do my best" },
        Regex("\\bi\\s+(?:am\\s+having|have)\\s+a\\s+doubt\\b", RegexOption.IGNORE_CASE) to { "I have a question" },
        Regex("\\bi\\s+am\\s+having\\s+((?:a|an|the|my)\\s+(?:car|bike|phone|laptop|house|flat|dog|cat|account|ticket|question|meeting|problem|idea))\\b", RegexOption.IGNORE_CASE) to { m ->
            "I have ${m.groupValues[1]}"
        },
        Regex("\\b(years|months|weeks|days)\\s+back\\b", RegexOption.IGNORE_CASE) to { m -> "${m.groupValues[1]} ago" },
        Regex("\\bsince\\s+(\\d+|two|three|four|five|six|seven|eight|nine|ten|several|many|a\\s+few)\\s+(years|months|weeks|days|hours)\\b", RegexOption.IGNORE_CASE) to { m ->
            "for ${m.groupValues[1]} ${m.groupValues[2]}"
        },
        Regex("\\btoday\\s+morning\\b", RegexOption.IGNORE_CASE) to { "this morning" },
        Regex("\\byesterday\\s+night\\b", RegexOption.IGNORE_CASE) to { "last night" },
        Regex("\\bby\\s+today\\s+itself\\b", RegexOption.IGNORE_CASE) to { "by the end of today" },
        Regex("\\bkindly\\s+(?=send|share|check|confirm|reply|update|let|help|call|review|forward|provide|note|find)\\b", RegexOption.IGNORE_CASE) to { "please " },
        Regex("^\\s*kindly\\s+", RegexOption.IGNORE_CASE) to { "Please " },
    )

    // Stage 3: Objective grammar, redundancy, missing-verb & article/plural fixes (with guards)
    private val phraseGrammarFixes: List<Pair<Regex, (MatchResult) -> String>> = listOf(
        // Missing verb "have" in holiday/wish drafts (e.g. "Hope you all a great holidays" -> "Hope you all have a great holiday season")
        Regex(
            "\\bhope\\s+you\\s+(all|guys|both|everyone|folks)\\s+a\\s+(\\w+)\\s+holidays\\b",
            RegexOption.IGNORE_CASE,
        ) to { m -> "hope you ${m.groupValues[1]} have a ${m.groupValues[2]} holiday season" },
        Regex(
            "\\bhope\\s+you\\s+a\\s+(\\w+)\\s+holidays\\b",
            RegexOption.IGNORE_CASE,
        ) to { m -> "hope you have a ${m.groupValues[1]} holiday season" },
        Regex(
            "\\bhope\\s+you\\s+(all|guys|both|everyone|folks)\\s+a\\s+(\\w+)\\s+(day|week|weekend|time|trip|vacation|evening|night|morning|christmas|new\\s+year|thanksgiving|year|holiday)\\b",
            RegexOption.IGNORE_CASE,
        ) to { m -> "hope you ${m.groupValues[1]} have a ${m.groupValues[2]} ${m.groupValues[3]}" },
        Regex(
            "\\bhope\\s+you\\s+a\\s+(\\w+)\\s+(day|week|weekend|time|trip|vacation|evening|night|morning|christmas|new\\s+year|thanksgiving|year|holiday)\\b",
            RegexOption.IGNORE_CASE,
        ) to { m -> "hope you have a ${m.groupValues[1]} ${m.groupValues[2]}" },
        Regex(
            "\\b(wish|wishing)\\s+you\\s+(all|guys|both|everyone)\\s+a\\s+(\\w+)\\s+holidays\\b",
            RegexOption.IGNORE_CASE,
        ) to { m -> "${m.groupValues[1]} you ${m.groupValues[2]} a ${m.groupValues[3]} holiday season" },
        Regex(
            "\\ba\\s+(great|wonderful|happy|amazing|good|nice|safe|fun|lovely|fantastic|awesome|merry)\\s+holidays\\b",
            RegexOption.IGNORE_CASE,
        ) to { m -> "a ${m.groupValues[1]} holiday season" },
        Regex(
            "\\bhope\\s+you\\s+(all|guys|everyone)\\s+doing\\s+(good|well|great|fine)\\b",
            RegexOption.IGNORE_CASE,
        ) to { m -> "hope you ${m.groupValues[1]} are doing ${m.groupValues[2]}" },
        Regex(
            "\\bhope\\s+you\\s+doing\\s+(good|well|great|fine)\\b",
            RegexOption.IGNORE_CASE,
        ) to { m -> "hope you're doing ${m.groupValues[1]}" },
        Regex(
            "\\bhope\\s+(everything|all)\\s+(good|well|great|fine)\\b",
            RegexOption.IGNORE_CASE,
        ) to { m -> "hope ${m.groupValues[1]} is going ${m.groupValues[2]}" },
        Regex("\\bhow\\s+(?:u|you)\\s+doing\\b", RegexOption.IGNORE_CASE) to { "how are you doing" },
        Regex("\\bwhat\\s+(?:u|you)\\s+doing\\b", RegexOption.IGNORE_CASE) to { "what are you up to" },
        Regex("\\bwhere\\s+(?:u|you)\\s+at\\b", RegexOption.IGNORE_CASE) to { "where are you" },
        Regex("\\bi\\s+am\\s+agree\\b", RegexOption.IGNORE_CASE) to { "I agree" },
        Regex("\\bthanks\\s+you\\b", RegexOption.IGNORE_CASE) to { "thank you" },
        Regex("\\bi am writing to inform you(?:\\s+that)?\\b", RegexOption.IGNORE_CASE) to { "Just wanted to let you know" },
        Regex("\\bthis is to inform you(?:\\s+that)?\\b", RegexOption.IGNORE_CASE) to { "Quick heads-up" },
        Regex("\\bplease find attached\\b", RegexOption.IGNORE_CASE) to { "I've attached" },
        Regex("\\bcould of\\b", RegexOption.IGNORE_CASE) to { "could have" },
        Regex("\\bshould of\\b", RegexOption.IGNORE_CASE) to { "should have" },
        Regex("\\bwould of\\b", RegexOption.IGNORE_CASE) to { "would have" },
        Regex("\\bmust of\\b", RegexOption.IGNORE_CASE) to { "must have" },
        Regex("\\b(where|when|what|how|why)\\s+r\\s+u\\b", RegexOption.IGNORE_CASE) to { m -> "${m.groupValues[1]} are you" },
        Regex("\\bu r\\b", RegexOption.IGNORE_CASE) to { "you are" },
        Regex("\\br u\\b", RegexOption.IGNORE_CASE) to { "are you" },
        Regex("\\br (we|they)\\b", RegexOption.IGNORE_CASE) to { m -> "are ${m.groupValues[1]}" },
        // Contextual "ur" -> "you're" before verbs/adjectives/locations vs "your" before nouns/pronouns
        Regex("\\bur\\s+(coming|going|ready|there|here|busy|late|free|doing|right|wrong|welcome|awesome|great|sure|able|good|fine|not|still|all|the\\s+best)\\b", RegexOption.IGNORE_CASE) to { m ->
            "you're ${m.groupValues[1]}"
        },
        Regex("\\bur\\s+(phone|number|name|house|home|car|bike|bag|id|message|msg|mom|dad|brother|sister|friend|turn|place|link|email|address|photo|pic|video|time|work|office|team|order|flight|ticket|room|desk|account|password|plan|trip|birthday|family)\\b", RegexOption.IGNORE_CASE) to { m ->
            "your ${m.groupValues[1]}"
        },
        // Contextual "lets" -> "let's" only in imperative constructions
        Regex("\\blets\\s+(go|do|meet|talk|check|try|see|get|make|start|plan|head|eat|grab|catch|call|chat|have|take|keep|move|work|play|watch|leave|begin|fix|finish|discuss|order|reschedule)\\b", RegexOption.IGNORE_CASE) to { m ->
            "let's ${m.groupValues[1]}"
        },
        Regex("\\bhe dont\\b", RegexOption.IGNORE_CASE) to { "he doesn't" },
        Regex("\\bshe dont\\b", RegexOption.IGNORE_CASE) to { "she doesn't" },
        Regex("\\bit dont\\b", RegexOption.IGNORE_CASE) to { "it doesn't" },
        Regex("\\bwe was\\b", RegexOption.IGNORE_CASE) to { "we were" },
        Regex("\\bthey was\\b", RegexOption.IGNORE_CASE) to { "they were" },
        Regex("\\byou was\\b", RegexOption.IGNORE_CASE) to { "you were" },
        Regex("\\b(discuss(?:ed|ing|es)?)\\s+about\\b", RegexOption.IGNORE_CASE) to { m -> m.groupValues[1] },
        Regex("\\b(reply(?:ied|ing|s)?|replied)\\s+back\\b", RegexOption.IGNORE_CASE) to { m -> m.groupValues[1] },
        Regex("\\b(return(?:ed|ing|s)?)\\s+back\\b", RegexOption.IGNORE_CASE) to { m -> m.groupValues[1] },
        Regex("\\b(repeat(?:ed|ing|s)?)\\s+again\\b", RegexOption.IGNORE_CASE) to { m -> m.groupValues[1] },
        Regex("\\bcope\\s+up\\s+with\\b", RegexOption.IGNORE_CASE) to { "cope with" },
        Regex("\\bmore\\s+better\\b", RegexOption.IGNORE_CASE) to { "better" },
        Regex("\\bmore\\s+easier\\b", RegexOption.IGNORE_CASE) to { "easier" },
        Regex("\\b(didn't|did\\s+not)\\s+got\\b", RegexOption.IGNORE_CASE) to { m -> "${m.groupValues[1]} get" },
        Regex("\\b(didn't|did\\s+not)\\s+went\\b", RegexOption.IGNORE_CASE) to { m -> "${m.groupValues[1]} go" },
        Regex("\\b(didn't|did\\s+not)\\s+came\\b", RegexOption.IGNORE_CASE) to { m -> "${m.groupValues[1]} come" },
        Regex("\\b(didn't|did\\s+not)\\s+ate\\b", RegexOption.IGNORE_CASE) to { m -> "${m.groupValues[1]} eat" },
        Regex("\\b(didn't|did\\s+not)\\s+took\\b", RegexOption.IGNORE_CASE) to { m -> "${m.groupValues[1]} take" },
        Regex("\\b(didn't|did\\s+not)\\s+knew\\b", RegexOption.IGNORE_CASE) to { m -> "${m.groupValues[1]} know" },
        Regex("\\b(didn't|did\\s+not)\\s+saw\\b", RegexOption.IGNORE_CASE) to { m -> "${m.groupValues[1]} see" },
        Regex("\\b(didn't|did\\s+not)\\s+did\\b", RegexOption.IGNORE_CASE) to { m -> "${m.groupValues[1]} do" },
        Regex("\\b(congrats|congratulations)\\s+for\\b", RegexOption.IGNORE_CASE) to { m -> "${m.groupValues[1]} on" },
        Regex("\\b(order(?:ed|ing)?)\\s+for\\s+(a|an|the)\\b", RegexOption.IGNORE_CASE) to { m -> "${m.groupValues[1]} ${m.groupValues[2]}" },
        Regex("\\bmarry\\s+with\\b", RegexOption.IGNORE_CASE) to { "marry" },
        Regex("\\bmarried\\s+with\\s+(?!children\\b|kids\\b)(him|her|them|me|you|a\\s+\\w+|my\\s+\\w+|[A-Z][\\p{L}'-]*)\\b", RegexOption.IGNORE_CASE) to { m ->
            "married to ${m.groupValues[1]}"
        },
        Regex("\\btell\\s+to\\s+me\\b", RegexOption.IGNORE_CASE) to { "tell me" },
        Regex("\\bexplain\\s+me\\s+([^,.!?]+)", RegexOption.IGNORE_CASE) to { m -> "explain ${m.groupValues[1].trim()} to me" },
        Regex("\\breach\\s+to\\s+(me|him|her|them|us)\\b", RegexOption.IGNORE_CASE) to { m -> "reach out to ${m.groupValues[1]}" },
        Regex("\\breach\\s+to\\s+(the|a|an|my|your|our|their)\\b", RegexOption.IGNORE_CASE) to { m -> "reach ${m.groupValues[1]}" },
        Regex("\\bentered\\s+into\\s+((?:the|a|an)\\s+(?:room|house|building|office|car|city|hall|store|shop|class|classroom))\\b", RegexOption.IGNORE_CASE) to { m ->
            "entered ${m.groupValues[1]}"
        },
        Regex("\\bis\\s+comprised\\s+of\\b", RegexOption.IGNORE_CASE) to { "consists of" },
        Regex("\\ba (apple|email|update|hour|issue|option|idea|event|office|answer)\\b", RegexOption.IGNORE_CASE) to { m -> "an ${m.groupValues[1]}" },
    )

    override suspend fun analyzeDraft(
        conversationContext: List<ChatMessage>,
        draftText: String,
        tone: ReplyTone,
        style: UsEnglishStyle,
        refineAction: RefineAction,
    ): AssistantResult {
        val original = draftText.trim()
        // Refine actions remap the effective tone for this pass only; the
        // Workplace Polished US style floors the register at Professional.
        val refinedTone = when (refineAction) {
            RefineAction.REGENERATE -> tone
            RefineAction.SHORTER -> ReplyTone.CONCISE
            RefineAction.MORE_CASUAL -> ReplyTone.FRIENDLY_CASUAL
            RefineAction.MORE_FORMAL -> ReplyTone.PROFESSIONAL
        }
        val effectiveTone = if (style == UsEnglishStyle.WORKPLACE_POLISHED &&
            refineAction == RefineAction.REGENERATE
        ) ReplyTone.PROFESSIONAL else refinedTone
        if (original.isEmpty()) {
            val replies = suggestReplies(conversationContext, tone, style)
            return AssistantResult(
                originalText = "",
                grammarFixed = "",
                hasGrammarIssues = false,
                polishedSuggestions = emptyList(),
                smartReplies = replies,
                tone = tone,
                diffTokens = emptyList(),
                providerName = "On-Device",
                usEnglishStyle = style,
            )
        }

        val fixed = fixGrammarAndSpelling(original)
        val hasIssues = fixed != original
        var polished = buildPolishedRewrites(fixed, conversationContext, effectiveTone)

        if (refineAction == RefineAction.SHORTER) polished = listOf(shortenText(fixed))

        val shorterAlt = shortenText(fixed).takeIf { it != fixed }
        return AssistantResult(
            originalText = original,
            grammarFixed = fixed,
            hasGrammarIssues = hasIssues,
            polishedSuggestions = polished,
            smartReplies = emptyList(),
            tone = effectiveTone,
            diffTokens = SimpleWordDiff.compute(original, fixed),
            providerName = "On-Device",
            shorterAlternative = shorterAlt,
            whyThisWorks = if (hasIssues) "Fixed grammar and word choice while keeping your meaning." else null,
            usEnglishStyle = style,
            showIdiomTip = regionalPhraseRules.any { (pattern, _) -> pattern.containsMatchIn(original) },
        )
    }

    override suspend fun suggestReplies(
        conversationContext: List<ChatMessage>,
        tone: ReplyTone,
        style: UsEnglishStyle,
    ): List<String> {
        val lastIncoming = conversationContext
            .lastOrNull { it.sender != MessageSender.SELF && it.text.isNotBlank() }
            ?.text
            ?.trim()
            ?: conversationContext.lastOrNull { it.text.isNotBlank() }?.text?.trim().orEmpty()
        val lower = lastIncoming.lowercase()

        val base = when {
            lower.contains("merry christmas") || lower.contains("xmas") -> listOf(
                "Merry Christmas, everyone! Hope you all have a wonderful holiday!",
                "Merry Christmas! Wishing you and your family an amazing holiday season!",
                "Merry Christmas! Hope you're all having a great one!",
            )
            lower.contains("happy new year") || lower.contains("new year") -> listOf(
                "Happy New Year! Wishing you all an amazing year ahead!",
                "Happy New Year, everyone! Cheers to a great year!",
                "Wishing you a healthy, happy, and exciting New Year!",
            )
            lower.contains("happy holiday") || lower.contains("holidays") || lower.contains("thanksgiving") -> listOf(
                "Happy holidays, everyone! Hope you all have a wonderful break!",
                "Wishing you all a relaxing and joyful holiday season!",
                "Happy holidays! Hope you're having a great time!",
            )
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

        // Stage 1: Exact whole-message birthday/wish idioms (before duplicate collapsing)
        for ((pattern, transform) in wholeMessageWishRules) {
            val match = pattern.find(working)
            if (match != null) return transform(match)
        }

        // Preserve valid traditional idiom "many happy returns (of the day)" verbatim in grammarFixed
        if (Regex("^\\s*many\\s+happy\\s+returns(?:\\s+of\\s+the\\s+day)?[.!\\s]*$", RegexOption.IGNORE_CASE).matches(working)) {
            return working
        }

        // Stage 2: Contextual Indian-English / South Asian phrasing -> natural global English
        regionalPhraseRules.forEach { (pattern, transform) ->
            working = pattern.replace(working, transform)
        }

        // Stage 3: Objective grammar, redundancy, missing-verb & preposition fixes
        phraseGrammarFixes.forEach { (pattern, transform) ->
            working = pattern.replace(working, transform)
        }

        // Stage 4: Safe duplicate-word collapse (never collapses intentional emphasis like "very very")
        working = Regex("\\b(\\w+)\\s+\\1\\b", RegexOption.IGNORE_CASE).replace(working) { match ->
            val word = match.groupValues[1]
            if (word.lowercase() in protectedDuplicates) match.value else word
        }

        // Stage 5: Token-level typo expansion & capitalization
        val tokens = working.split(" ")
        val corrected = tokens.mapIndexed { idx, rawToken ->
            val leadingPunct = rawToken.takeWhile { !it.isLetterOrDigit() && it != '\'' }
            val trailingPunct = rawToken.takeLastWhile { !it.isLetterOrDigit() && it != '\'' }
            val coreEnd = (rawToken.length - trailingPunct.length).coerceAtLeast(leadingPunct.length)
            val core = rawToken.substring(leadingPunct.length, coreEnd)
            val lowerCore = core.lowercase()

            val mapped = when {
                lowerCore == "i" -> "I"
                lowerCore == "u" && core == "u" -> "you" // preserve uppercase label "U"
                lowerCore != "u" && typoMap.containsKey(lowerCore) -> {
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
            val lower = corrected.lowercase()
            val isQuestion = lower.startsWith("can ") || lower.startsWith("could ") || lower.startsWith("would ") ||
                lower.startsWith("do ") || lower.startsWith("did ") || lower.startsWith("are ") ||
                lower.startsWith("is ") || lower.startsWith("what ") || lower.startsWith("when ") ||
                lower.startsWith("where ") || lower.startsWith("why ") || lower.startsWith("how ")
            val isWish = lower.startsWith("happy ") || lower.startsWith("merry ") ||
                lower.startsWith("congrat") || lower.startsWith("wishing ") ||
                (lower.startsWith("hope you") && (lower.contains("holiday") || lower.contains("christmas") || lower.contains("birthday") || lower.contains("weekend")))
            corrected + when {
                isQuestion -> "?"
                isWish -> "!"
                else -> "."
            }
        } else {
            corrected
        }
    }

    private fun buildPolishedRewrites(
        fixed: String,
        context: List<ChatMessage>,
        tone: ReplyTone,
    ): List<String> {
        val recentText = context.takeLast(5).joinToString(" ") { it.text }.lowercase()
        val lastOther = context.lastOrNull { it.sender == MessageSender.OTHER }?.text
            ?: context.lastOrNull { it.text.isNotBlank() }?.text.orEmpty()
        val otherLower = lastOther.lowercase()
        val draftLower = fixed.lowercase()
        val bodyNoEnd = fixed.trimEnd('.', '!')
        val lowerLead = fixed.replaceFirstChar { it.lowercase() }

        val isHolidayOrGreeting = draftLower.contains("holiday") ||
            draftLower.contains("christmas") ||
            draftLower.contains("new year") ||
            draftLower.contains("thanksgiving") ||
            draftLower.contains("birthday") ||
            draftLower.contains("congrat") ||
            draftLower.startsWith("hope you") ||
            draftLower.startsWith("wishing you")

        val primary = applyToneStyling(fixed, tone)
        val contextAware = when {
            Regex("many\\s+happy\\s+returns", RegexOption.IGNORE_CASE).containsMatchIn(fixed) ->
                "Happy birthday! Wishing you many more wonderful years ahead."
            isHolidayOrGreeting && (recentText.contains("merry christmas") || recentText.contains("christmas")) ->
                if (draftLower.contains("christmas")) {
                    "Wishing you all a warm and joyful Christmas!"
                } else {
                    "Merry Christmas, everyone! $bodyNoEnd!"
                }
            isHolidayOrGreeting && recentText.contains("new year") ->
                "Happy New Year, everyone! $bodyNoEnd!"
            isHolidayOrGreeting -> when (tone) {
                ReplyTone.PROFESSIONAL -> "Wishing you all a wonderful and restful holiday season."
                ReplyTone.CONCISE, ReplyTone.SHORT_AND_CASUAL -> "Happy holidays, everyone!"
                ReplyTone.FUNNY_LIGHT -> "$bodyNoEnd — enjoy every bit of it!"
                else -> "Wishing you all a wonderful holiday season!"
            }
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
                ReplyTone.CONCISE, ReplyTone.SHORT_AND_CASUAL -> shortenText(fixed)
                ReplyTone.POLITE_FIRM -> "Thanks for reaching out — $lowerLead"
                ReplyTone.FUNNY_LIGHT -> "Haha — $fixed"
                ReplyTone.MATCH_CHAT -> "Sure — $lowerLead"
            }
            else -> when (tone) {
                ReplyTone.PROFESSIONAL -> "Thanks for the message. $bodyNoEnd. Please let me know if that works for you."
                ReplyTone.FRIENDLY_CASUAL -> "$bodyNoEnd! Let me know what you think."
                ReplyTone.CONCISE, ReplyTone.SHORT_AND_CASUAL -> shortenText(fixed)
                ReplyTone.POLITE_FIRM -> "I appreciate you checking in, however $lowerLead"
                ReplyTone.FUNNY_LIGHT -> "Haha — $fixed"
                ReplyTone.MATCH_CHAT -> "$bodyNoEnd — let me know what you think!"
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
            ReplyTone.PROFESSIONAL -> {
                val base = clean
                    .replace(Regex("\\bHey\\b", RegexOption.IGNORE_CASE), "Hello")
                    .replace(Regex("\\bthanks\\b", RegexOption.IGNORE_CASE), "thank you")
                val isWarmWish = Regex("happy\\s+birthday|congrat", RegexOption.IGNORE_CASE).containsMatchIn(base)
                if (isWarmWish) base else base.replace("!", ".")
            }
            ReplyTone.FRIENDLY_CASUAL -> if (clean.endsWith(".")) {
                clean.dropLast(1) + "!"
            } else {
                clean
            }
            ReplyTone.CONCISE, ReplyTone.SHORT_AND_CASUAL -> shortenText(clean)
            ReplyTone.FUNNY_LIGHT -> {
                val base = shortenText(clean)
                if (base.endsWith(".")) base.dropLast(1) + "!" else base
            }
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
    private val settingsProvider: () -> AssistantSettings? = { null },
) : MessageAssistantEngine {

    override suspend fun analyzeDraft(
        conversationContext: List<ChatMessage>,
        draftText: String,
        tone: ReplyTone,
        style: UsEnglishStyle,
        refineAction: RefineAction,
    ): AssistantResult {
        val apiKey = apiKeyProvider()?.trim().orEmpty()
        if (apiKey.isEmpty()) {
            return analyzeOffline(conversationContext, draftText, tone, style, refineAction)
        }
        val prompt = NativeUsPromptBuilder.buildAnalysisPrompt(
            conversationContext = conversationContext,
            draftText = draftText,
            tone = tone,
            style = style,
            refineAction = refineAction,
            maxContextMessages = settingsProvider()?.contextDepth ?: 5,
        )
        val raw = callGeminiApi(apiKey, prompt)
        if (raw != null) {
            NativeUsPromptBuilder.parseResult(
                rawText = raw,
                originalDraft = draftText,
                tone = tone,
                style = style,
                showIdiomTip = settingsProvider()?.showIdiomTip ?: true,
                providerName = modelProvider().ifBlank { "Gemini" },
            )?.let { return it }
        }
        return analyzeOffline(conversationContext, draftText, tone, style, refineAction)
    }

    private suspend fun analyzeOffline(
        conversationContext: List<ChatMessage>,
        draftText: String,
        tone: ReplyTone,
        style: UsEnglishStyle,
        refineAction: RefineAction,
    ): AssistantResult {
        val result = fallbackEngine.analyzeDraft(conversationContext, draftText, tone, style, refineAction)
        return result.copy(showIdiomTip = result.showIdiomTip && settingsProvider()?.showIdiomTip != false)
    }

    override suspend fun suggestReplies(
        conversationContext: List<ChatMessage>,
        tone: ReplyTone,
        style: UsEnglishStyle,
    ): List<String> {
        val result = analyzeDraft(conversationContext, "", tone, style)
        return result.smartReplies.ifEmpty { fallbackEngine.suggestReplies(conversationContext, tone, style) }
    }

    private suspend fun callGeminiApi(apiKey: String, prompt: String): String? = withContext(ioDispatcher) {
        runCatching {
            val model = modelProvider().trim().ifEmpty { "gemini-2.5-flash" }
            val customBase = endpointProvider().trim()
            val urlString = if (customBase.startsWith("https://")) {
                customBase
            } else {
                "https://generativelanguage.googleapis.com/v1beta/models/$model:generateContent"
            }
            val conn = (URL(urlString).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 7_000
                readTimeout = 10_000
                doOutput = true
                setRequestProperty("Content-Type", "application/json")
                setRequestProperty("x-goog-api-key", apiKey)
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
