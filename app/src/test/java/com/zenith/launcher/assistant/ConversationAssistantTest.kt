package com.zenith.launcher.assistant

import android.text.InputType
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.atomic.AtomicInteger

class ConversationAssistantTest {

    @Test
    fun `prompt builder includes tone directive clipped context and draft JSON schema`() {
        val context = (1..8).map { i ->
            ChatMessage(
                sender = if (i % 2 == 0) MessageSender.SELF else MessageSender.OTHER,
                text = "Message number $i",
            )
        }
        val prompt = AssistantPromptBuilder.buildAnalysisPrompt(
            conversationContext = context,
            draftText = "i cant make it tommorow sorry",
            tone = ReplyTone.PROFESSIONAL,
            maxContextMessages = 3,
        )

        assertTrue(prompt.contains("professional", ignoreCase = true))
        assertFalse(prompt.contains("Message number 1"))
        assertTrue(prompt.contains("Message number 6"))
        assertTrue(prompt.contains("Message number 8"))
        assertTrue(prompt.contains("grammarFixed"))
        assertTrue(prompt.contains("polishedSuggestions"))
    }

    @Test
    fun `prompt builder switches to smartReplies schema when draft is blank`() {
        val prompt = AssistantPromptBuilder.buildAnalysisPrompt(
            conversationContext = listOf(ChatMessage(MessageSender.OTHER, "Are we still on for lunch?")),
            draftText = "   ",
            tone = ReplyTone.FRIENDLY_CASUAL,
        )

        assertTrue(prompt.contains("smartReplies"))
        assertFalse(prompt.contains("grammarFixed"))
    }

    @Test
    fun `response parser handles markdown fenced JSON and escaped quotes`() {
        val raw = """
            ```json
            {
              "grammarFixed": "I can't make it tomorrow, sorry!",
              "polishedSuggestions": [
                "Apologies, I won't be able to attend tomorrow. Could we reschedule?",
                "Sorry — tomorrow doesn't work for me, let's pick another time."
              ],
              "smartReplies": ["Sounds good!"]
            }
            ```
        """.trimIndent()

        val parsed = AssistantPromptBuilder.parseStructuredResponse(
            rawText = raw,
            originalDraft = "i cant make it tommorow sorry",
            tone = ReplyTone.PROFESSIONAL,
            providerName = "Gemini",
        )

        assertNotNull(parsed)
        assertEquals("I can't make it tomorrow, sorry!", parsed!!.grammarFixed)
        assertTrue(parsed.hasGrammarIssues)
        assertEquals(2, parsed.polishedSuggestions.size)
        assertEquals("Gemini", parsed.providerName)
        assertTrue(parsed.diffTokens.any { it.kind == DiffKind.ADDED })
    }

    @Test
    fun `response parser returns null on invalid payload`() {
        assertNull(
            AssistantPromptBuilder.parseStructuredResponse(
                rawText = "No JSON object here",
                originalDraft = "hello",
                tone = ReplyTone.MATCH_CHAT,
            )
        )
    }

    @Test
    fun `privacy guard blocks password fields banking apps and non-allow-listed packages`() {
        val allowed = setOf("com.whatsapp", "com.chase.sig.android")

        // Master switch off -> always blocked
        assertFalse(AssistantPrivacyGuard.shouldAllowPackage("com.whatsapp", allowed, assistantEnabled = false))
        // Allow-listed messaging app -> allowed
        assertTrue(AssistantPrivacyGuard.shouldAllowPackage("com.whatsapp", allowed, assistantEnabled = true))
        // Banking app -> hard-blocked EVEN if somehow in allowedPackages!
        assertFalse(AssistantPrivacyGuard.shouldAllowPackage("com.chase.sig.android", allowed, assistantEnabled = true))
        assertTrue(AssistantPrivacyGuard.isBankingOrAuthPackage("com.paypal.android.p2pmobile"))
        assertTrue(AssistantPrivacyGuard.isBankingOrAuthPackage("com.x8bit.bitwarden"))
        assertTrue(AssistantPrivacyGuard.isBankingOrAuthPackage("com.google.android.apps.authenticator2"))
        // Unlisted app -> blocked
        assertFalse(AssistantPrivacyGuard.shouldAllowPackage("com.example.notes", allowed, assistantEnabled = true))

        // Password / OTP / PIN node exclusion
        assertTrue(AssistantPrivacyGuard.isSensitiveNode(isPassword = true))
        assertTrue(
            AssistantPrivacyGuard.isSensitiveNode(
                isPassword = false,
                inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD,
            )
        )
        assertTrue(
            AssistantPrivacyGuard.isSensitiveNode(
                isPassword = false,
                viewIdResourceName = "com.app:id/otp_code_input",
            )
        )
        assertTrue(
            AssistantPrivacyGuard.isSensitiveNode(
                isPassword = false,
                hintText = "Enter 6-digit PIN",
            )
        )
        assertFalse(
            AssistantPrivacyGuard.isSensitiveNode(
                isPassword = false,
                inputType = InputType.TYPE_CLASS_TEXT,
                viewIdResourceName = "com.whatsapp:id/entry",
                hintText = "Message",
            )
        )
    }

    @Test
    fun `debounce controller coalesces rapid keystrokes into a single execution`() = runBlocking {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        try {
            val controller = AssistantDebounceController(scope = scope, debounceMillis = 120L)
            val invocations = AtomicInteger(0)
            var lastText = ""

            listOf("h", "he", "hel", "hell", "hello").forEach { draft ->
                controller.submit {
                    invocations.incrementAndGet()
                    lastText = draft
                }
                delay(25L)
            }
            delay(220L)

            assertEquals(1, invocations.get())
            assertEquals("hello", lastText)
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun `mock engine fixes common spelling grammar and generates contextual smart replies`() = runBlocking {
        val engine = MockMessageAssistantEngine()
        val ctx = listOf(ChatMessage(MessageSender.OTHER, "Can we move our call to 3pm?"))

        val analysis = engine.analyzeDraft(
            conversationContext = ctx,
            draftText = "i cant recieve the invite tommorow becuase im busy",
            tone = ReplyTone.PROFESSIONAL,
        )
        assertTrue(analysis.hasGrammarIssues)
        assertTrue(analysis.grammarFixed.contains("receive"))
        assertTrue(analysis.grammarFixed.contains("tomorrow"))
        assertTrue(analysis.grammarFixed.contains("because"))
        assertTrue(analysis.polishedSuggestions.isNotEmpty())

        val replies = engine.suggestReplies(ctx, ReplyTone.FRIENDLY_CASUAL)
        assertTrue(replies.size >= 2)
    }

    @Test
    fun `simple word diff marks unchanged added and removed words accurately`() {
        val tokens = SimpleWordDiff.compute("i cant go tommorow", "I can't go tomorrow")
        assertTrue(tokens.any { it.kind == DiffKind.UNCHANGED && it.text == "go" })
        assertTrue(tokens.any { it.kind == DiffKind.REMOVED && it.text == "tommorow" })
        assertTrue(tokens.any { it.kind == DiffKind.ADDED && it.text == "tomorrow" })
    }

    @Test
    fun `default allow list includes WhatsApp Messages Instagram Telegram and social chat apps`() {
        val defaults = AssistantSettings.DEFAULT_MESSAGING_PACKAGES
        assertTrue(AssistantPrivacyGuard.shouldAllowPackage("com.whatsapp", defaults, assistantEnabled = true))
        assertTrue(AssistantPrivacyGuard.shouldAllowPackage("com.google.android.apps.messaging", defaults, assistantEnabled = true))
        assertTrue(AssistantPrivacyGuard.shouldAllowPackage("com.instagram.android", defaults, assistantEnabled = true))
        assertTrue(AssistantPrivacyGuard.shouldAllowPackage("org.telegram.messenger", defaults, assistantEnabled = true))
        assertTrue(AssistantPrivacyGuard.shouldAllowPackage("com.snapchat.android", defaults, assistantEnabled = true))
        // Banking remains blocked even if mistakenly passed
        assertFalse(AssistantPrivacyGuard.shouldAllowPackage("com.chase.sig.android", defaults + "com.chase.sig.android", assistantEnabled = true))
    }

    @Test
    fun `mock engine fixes phrase grammar errors and polishes scheduling replies contextually`() = runBlocking {
        val engine = MockMessageAssistantEngine()
        val ctx = listOf(
            ChatMessage(MessageSender.OTHER, "Hey! Can we meet tomorrow afternoon?"),
        )
        val res = engine.analyzeDraft(
            conversationContext = ctx,
            draftText = "sry we was busy and i cant make it tmrw bcuz of a email i should of sent",
            tone = ReplyTone.MATCH_CHAT,
        )
        assertTrue(res.hasGrammarIssues)
        assertTrue(res.grammarFixed.contains("Sorry", ignoreCase = true))
        assertTrue(res.grammarFixed.contains("we were", ignoreCase = true))
        assertTrue(res.grammarFixed.contains("can't"))
        assertTrue(res.grammarFixed.contains("tomorrow"))
        assertTrue(res.grammarFixed.contains("because"))
        assertTrue(res.grammarFixed.contains("an email"))
        assertTrue(res.grammarFixed.contains("should have"))
        assertTrue(res.polishedSuggestions.any { it.contains("another time", ignoreCase = true) || it.contains("delay", ignoreCase = true) })
    }
}
