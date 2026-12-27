package com.zenith.launcher.assistant

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NativeUsPromptBuilderTest {

    @Test
    fun `prompt includes style directive tone and intent preserve guard`() {
        val prompt = NativeUsPromptBuilder.buildAnalysisPrompt(
            conversationContext = listOf(ChatMessage(MessageSender.OTHER, "you coming?", senderName = "Alex")),
            draftText = "yes i am coming",
            tone = ReplyTone.MATCH_CHAT,
            style = UsEnglishStyle.WORKPLACE_POLISHED,
            refineAction = RefineAction.REGENERATE,
        )
        assertTrue(prompt.contains("Workplace") || prompt.contains("professional US business English"))
        assertTrue(prompt.contains("Intent Preserve Guard"))
        assertTrue(prompt.contains("Alex"))
        assertTrue(prompt.contains("grammarFixed"))
        assertTrue(prompt.contains("whyThisWorks"))
    }

    @Test
    fun `refine actions emit distinct task directives`() {
        val base = listOf(ChatMessage(MessageSender.OTHER, "hi", senderName = null))
        val shorter = NativeUsPromptBuilder.buildAnalysisPrompt(base, "a draft", ReplyTone.MATCH_CHAT, UsEnglishStyle.EVERYDAY_CASUAL, RefineAction.SHORTER)
        val formal = NativeUsPromptBuilder.buildAnalysisPrompt(base, "a draft", ReplyTone.MATCH_CHAT, UsEnglishStyle.EVERYDAY_CASUAL, RefineAction.MORE_FORMAL)
        assertTrue(shorter.contains("shorter"))
        assertTrue(formal.contains("formal"))
        assertTrue(shorter != formal)
    }

    @Test
    fun `parseResult extracts extended fields and gates idiom tip`() {
        val json = """
            {
              "grammarFixed": "Yes, I'm coming.",
              "polishedSuggestions": ["Yes, I'm on my way.", "Count me in!"],
              "shorterAlternative": "Coming!",
              "whyThisWorks": "Fixed the missing apostrophe and capitalization.",
              "idiomTip": true
            }
        """.trimIndent()
        val res = NativeUsPromptBuilder.parseResult(
            rawText = json,
            originalDraft = "yes im coming",
            tone = ReplyTone.MATCH_CHAT,
            style = UsEnglishStyle.EVERYDAY_CASUAL,
            showIdiomTip = true,
            providerName = "Test",
        )
        assertNotNull(res)
        res!!
        assertEquals("Coming!", res.shorterAlternative)
        assertEquals("Fixed the missing apostrophe and capitalization.", res.whyThisWorks)
        assertEquals(UsEnglishStyle.EVERYDAY_CASUAL, res.usEnglishStyle)
        assertTrue(res.showIdiomTip)

        val gated = NativeUsPromptBuilder.parseResult(
            rawText = json,
            originalDraft = "yes im coming",
            tone = ReplyTone.MATCH_CHAT,
            style = UsEnglishStyle.EVERYDAY_CASUAL,
            showIdiomTip = false,
            providerName = "Test",
        )
        assertEquals(false, gated?.showIdiomTip)
    }

    @Test
    fun `mock engine honors refine actions and populates new result fields`() {
        val engine: MessageAssistantEngine = MockMessageAssistantEngine()
        val ctx = listOf(ChatMessage(MessageSender.OTHER, "are you free tomorrow?", senderName = "Sam"))

        val shorter = runBlocking {
            engine.analyzeDraft(
                ctx, "I just wanted to let you know that I think I might be able to make it tomorrow if that works for you",
                ReplyTone.MATCH_CHAT, UsEnglishStyle.EVERYDAY_CASUAL, RefineAction.SHORTER,
            )
        }
        val shortened = shorter.polishedSuggestions.single()
        assertTrue(shortened.length < shorter.grammarFixed.length)
        assertTrue(!shortened.contains("just wanted", ignoreCase = true))

        val formal = runBlocking {
            engine.analyzeDraft(
                ctx, "yeah sounds good to me",
                ReplyTone.FRIENDLY_CASUAL, UsEnglishStyle.EVERYDAY_CASUAL, RefineAction.MORE_FORMAL,
            )
        }
        assertEquals(ReplyTone.PROFESSIONAL, formal.tone)

        val workplace = runBlocking {
            engine.analyzeDraft(
                ctx, "sounds good",
                ReplyTone.MATCH_CHAT, UsEnglishStyle.WORKPLACE_POLISHED, RefineAction.REGENERATE,
            )
        }
        assertEquals(ReplyTone.PROFESSIONAL, workplace.tone)
        assertEquals(UsEnglishStyle.WORKPLACE_POLISHED, workplace.usEnglishStyle)

        val casual = runBlocking {
            engine.analyzeDraft(
                ctx, "I will attend the meeting",
                ReplyTone.PROFESSIONAL, UsEnglishStyle.EVERYDAY_CASUAL, RefineAction.MORE_CASUAL,
            )
        }
        assertEquals(ReplyTone.FRIENDLY_CASUAL, casual.tone)
        assertNull(casual.shorterAlternative?.takeIf { it == casual.grammarFixed })
    }

    @Test
    fun `funny tone keeps the message and its punctuation`() = runBlocking {
        val engine: MessageAssistantEngine = MockMessageAssistantEngine()
        val question = engine.analyzeDraft(emptyList(), "Are you coming tonight?", ReplyTone.FUNNY_LIGHT)
        assertEquals(listOf("Are you coming tonight?", "Haha — Are you coming tonight?"), question.polishedSuggestions)
        val statement = engine.analyzeDraft(emptyList(), "I will be there.", ReplyTone.FUNNY_LIGHT)
        assertEquals("I will be there!", statement.polishedSuggestions.first())
    }

    @Test
    fun `idiom tip only appears for regional phrasing`() = runBlocking {
        val engine: MessageAssistantEngine = MockMessageAssistantEngine()
        assertTrue(engine.analyzeDraft(emptyList(), "please prepone the meeting", ReplyTone.MATCH_CHAT).showIdiomTip)
        assertEquals(false, engine.analyzeDraft(emptyList(), "i cant recieve it", ReplyTone.MATCH_CHAT).showIdiomTip)
    }

    @Test
    fun `native prompt keeps the full regional rule set`() {
        val prompt = NativeUsPromptBuilder.buildAnalysisPrompt(
            emptyList(), "hi", ReplyTone.MATCH_CHAT, UsEnglishStyle.EVERYDAY_CASUAL, RefineAction.REGENERATE,
        )
        assertTrue(prompt.contains("revert back"))
        assertTrue(prompt.contains("happy belated"))
    }
}
