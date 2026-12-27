package com.zenith.launcher.assistant

/**
 * Builds prompts for the "Native US English" assistant mode: a US-English style
 * layer (Everyday Casual / Workplace Polished) on top of the reply tone, an
 * Intent Preserve Guard, sender names, and a refine-action directive. Parses the
 * extended JSON schema (shorterAlternative, whyThisWorks, idiomTip).
 */
object NativeUsPromptBuilder {

    fun buildAnalysisPrompt(
        conversationContext: List<ChatMessage>,
        draftText: String,
        tone: ReplyTone,
        style: UsEnglishStyle,
        refineAction: RefineAction,
        maxContextMessages: Int = 5,
    ): String {
        val clippedContext = conversationContext
            .filter { it.text.isNotBlank() }
            .takeLast(maxContextMessages.coerceIn(1, 10))

        return buildString {
            appendLine("You are a Native US English writing assistant editing a personal chat message, not grading the writer.")
            appendLine("US English style: ${style.promptDirective}")
            appendLine(
                "US English mechanics: Always use American spelling (color, favorite, organize, realize, canceled, traveling) " +
                    "and natural US contractions/idioms (I'm, don't, sounds good, I'll circle back). Avoid stiff or textbook phrasing.",
            )
            appendLine("Tone directive: ${tone.directive}")
            appendLine(
                "Intent Preserve Guard: never invent facts, dates, or commitments the user didn't approve, and never change the meaning, " +
                    "names, numbers, or decisions in the user's draft. Only fix grammar, word choice, and phrasing. Keep emojis, honorifics " +
                    "(ji, dear, bro, sis), and warmth unless the tone directive says otherwise.",
            )
            with(AssistantPromptBuilder) { appendRegionalEnglishRules() }
            when (refineAction) {
                RefineAction.REGENERATE -> appendLine("Task: regenerate the polished rewrite of the draft below.")
                RefineAction.SHORTER -> appendLine("Task: make the draft significantly shorter while keeping its intent.")
                RefineAction.MORE_CASUAL -> appendLine("Task: rewrite the draft in a more casual, relaxed register.")
                RefineAction.MORE_FORMAL -> appendLine("Task: rewrite the draft in a more formal, polished register.")
            }
            if (clippedContext.isNotEmpty()) {
                val distinctSpeakers = clippedContext.mapNotNull { it.senderName?.takeIf { n -> n.isNotBlank() } }.distinct()
                if (distinctSpeakers.size >= 2) {
                    appendLine("Group chat detected (${distinctSpeakers.joinToString(", ")}) — keep track of who said what so your reply addresses the right person/topic.")
                }
                appendLine("Recent conversation context (oldest to newest):")
                clippedContext.forEach { msg ->
                    val who = msg.senderName ?: msg.sender.promptLabel
                    appendLine("- $who: ${msg.text.trim()}")
                }
            } else {
                appendLine("Recent conversation context: (none provided)")
            }
            if (draftText.isNotBlank()) {
                appendLine("User's current draft: \"${draftText.trim()}\"")
                appendLine(
                    "Return strict JSON with keys: " +
                        "\"grammarFixed\" (minimally corrected natural version keeping intent & warmth), " +
                        "\"polishedSuggestions\" (array of exactly 2 send-ready rewrites matching the tone), " +
                        "\"shorterAlternative\" (one much shorter version or empty string), " +
                        "\"whyThisWorks\" (one short sentence explaining the key improvement, or empty string), " +
                        "\"idiomTip\" (true only if a regional/idiomatic phrase was modernized, else false).",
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

    fun parseResult(
        rawText: String,
        originalDraft: String,
        tone: ReplyTone,
        style: UsEnglishStyle,
        showIdiomTip: Boolean,
        providerName: String = "AI Provider",
    ): AssistantResult? {
        val base = AssistantPromptBuilder.parseStructuredResponse(
            rawText = rawText,
            originalDraft = originalDraft,
            tone = tone,
            providerName = providerName,
        ) ?: return null

        val cleaned = rawText
            .trim()
            .removePrefix("```json")
            .removePrefix("```")
            .removeSuffix("```")
            .trim()
        val startIdx = cleaned.indexOf('{')
        val endIdx = cleaned.lastIndexOf('}')
        if (startIdx < 0 || endIdx <= startIdx) return base
        val jsonBody = cleaned.substring(startIdx, endIdx + 1)

        val shorter = AssistantPromptBuilder.extractJsonString(jsonBody, "shorterAlternative")
            ?.trim()?.takeIf { it.isNotEmpty() }
        val why = AssistantPromptBuilder.extractJsonString(jsonBody, "whyThisWorks")
            ?.trim()?.takeIf { it.isNotEmpty() }
        val idiomRaw = AssistantPromptBuilder.extractJsonString(jsonBody, "idiomTip")
            ?: Regex("\"idiomTip\"\\s*:\\s*(true|false)", RegexOption.IGNORE_CASE)
                .find(jsonBody)?.groupValues?.get(1)
        val idiomTip = idiomRaw.equals("true", ignoreCase = true) || idiomRaw == "1"

        return base.copy(
            shorterAlternative = shorter,
            whyThisWorks = why,
            usEnglishStyle = style,
            showIdiomTip = showIdiomTip && idiomTip,
        )
    }
}
