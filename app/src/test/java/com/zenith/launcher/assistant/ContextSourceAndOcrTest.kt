package com.zenith.launcher.assistant

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ContextSourceAndOcrTest {

    @Test
    fun `screenshot OCR parser distinguishes left receiver vs right self bubbles and group speakers`() {
        val blocks = listOf(
            // Status bar chrome at top (< 9% height) -> should be stripped
            OcrTextBlock("9:41", left = 40, top = 20, right = 140, bottom = 70),
            OcrTextBlock("85%", left = 920, top = 20, right = 1040, bottom = 70),
            // Left-aligned group message with speaker header
            OcrTextBlock("Alex\nAre we still on for lunch?", left = 60, top = 300, right = 620, bottom = 440),
            // Timestamp noise
            OcrTextBlock("12:04 PM", left = 440, top = 460, right = 640, bottom = 500),
            // Right-aligned self message
            OcrTextBlock("Yes! Running 5 mins late.", left = 420, top = 540, right = 1020, bottom = 640),
            // Left-aligned inline speaker: text
            OcrTextBlock("Maya: Sounds good, I'll grab a table.", left = 60, top = 700, right = 700, bottom = 820),
            // Bottom composer chrome (> 91% height) -> should be stripped
            OcrTextBlock("Type a message", left = 80, top = 2220, right = 700, bottom = 2320),
        )

        val messages = ScreenshotOcrExtractor.parseOcrBlocksToChatMessages(
            blocks = blocks,
            imageWidth = 1080,
            imageHeight = 2400,
        )

        assertEquals(3, messages.size)
        assertEquals(MessageSender.OTHER, messages[0].sender)
        assertEquals("Alex", messages[0].senderName)
        assertEquals("Are we still on for lunch?", messages[0].text)

        assertEquals(MessageSender.SELF, messages[1].sender)
        assertEquals("Yes! Running 5 mins late.", messages[1].text)

        assertEquals(MessageSender.OTHER, messages[2].sender)
        assertEquals("Maya", messages[2].senderName)
        assertEquals("Sounds good, I'll grab a table.", messages[2].text)
    }

    @Test
    fun `notification context source and pipeline respect allow-list and detect group chats`() {
        val buffer = NotificationThreadBuffer()
        buffer.append("com.whatsapp", "weekend_crew", MessageSender.OTHER, "Who's bringing snacks?", 1000L, "Sam")
        buffer.append("com.whatsapp", "weekend_crew", MessageSender.OTHER, "I can grab chips!", 2000L, "Jordan")
        buffer.append("com.chase.sig.android", "bank_otp", MessageSender.OTHER, "Your code is 123456", 3000L, "Chase")

        val settings = AssistantSettings(enabled = true)
        val notifSource = NotificationContextSource(buffer = buffer, settingsProvider = { settings })
        val liveSource = AccessibilityContextSource(
            snapshotProvider = {
                "org.telegram.messenger" to listOf(
                    ChatMessage(MessageSender.OTHER, "Did you see the update?", senderName = "Priya"),
                )
            },
            settingsProvider = { settings },
        )
        val pipeline = ContextSourcePipeline(listOf(notifSource, liveSource))
        val threads = pipeline.captureAllThreads(maxMessages = 5)

        // Banking notification MUST be excluded; WhatsApp group + Telegram live thread included
        assertEquals(2, threads.size)
        assertFalse(threads.any { it.packageName.contains("chase") })

        val waThread = threads.first { it.packageName == "com.whatsapp" }
        assertTrue(waThread.isGroupChat)
        assertEquals(2, waThread.messages.size)
        assertEquals(ContextSourceType.NOTIFICATION_LISTENER, waThread.sourceType)
    }

    @Test
    fun `mock writing assistant engine normalizes US English spelling and stiff phrasing`() = runBlocking {
        val engine: WritingAssistantEngine = MockWritingAssistantEngine()
        val ctx = listOf(
            ChatMessage(MessageSender.OTHER, "Hey, did we finalize the schedule?", senderName = "Taylor"),
            ChatMessage(MessageSender.OTHER, "Let us know if anything changed!", senderName = "Chris"),
        )
        val res: DraftAnalysisResult = engine.analyzeDraft(
            conversationContext = ctx,
            draftText = "I am writing to inform you that our favourite colour option was cancelled while travelling",
            tone = ReplyTone.MATCH_CHAT,
            style = UsEnglishStyle.EVERYDAY_CASUAL,
            refineAction = RefineAction.REGENERATE,
        )
        assertTrue(res.hasGrammarIssues)
        assertTrue(res.grammarFixed.contains("Just wanted to let you know", ignoreCase = true))
        assertTrue(res.grammarFixed.contains("favorite"))
        assertTrue(res.grammarFixed.contains("color"))
        assertTrue(res.grammarFixed.contains("canceled"))
        assertTrue(res.grammarFixed.contains("traveling"))
        assertTrue(res.polishedSuggestions.isNotEmpty())
    }

    @Test
    fun `native US prompt builder includes American spelling mechanics and group chat awareness`() {
        val groupCtx = listOf(
            ChatMessage(MessageSender.OTHER, "Can we move Friday's sync?", senderName = "Alex"),
            ChatMessage(MessageSender.OTHER, "Thursday afternoon works for me.", senderName = "Maya"),
        )
        val prompt = NativeUsPromptBuilder.buildAnalysisPrompt(
            conversationContext = groupCtx,
            draftText = "",
            tone = ReplyTone.MATCH_CHAT,
            style = UsEnglishStyle.WORKPLACE_POLISHED,
            refineAction = RefineAction.REGENERATE,
        )
        assertTrue(prompt.contains("American spelling"))
        assertTrue(prompt.contains("Group chat detected"))
        assertTrue(prompt.contains("Alex"))
        assertTrue(prompt.contains("Maya"))
        assertTrue(prompt.contains("smartReplies"))
    }

    @Test
    fun `mock engine fixes missing verb and plural in holiday draft and matches Merry Christmas context`() = runBlocking {
        val engine: WritingAssistantEngine = MockWritingAssistantEngine()
        val groupCtx = listOf(
            ChatMessage(MessageSender.OTHER, "Merry Christmas yall!!!", senderName = "Oly"),
            ChatMessage(MessageSender.OTHER, "Merry Christmas", senderName = "Eric"),
        )
        val res = engine.analyzeDraft(
            conversationContext = groupCtx,
            draftText = "Hope you all  a great holidays",
            tone = ReplyTone.MATCH_CHAT,
            style = UsEnglishStyle.EVERYDAY_CASUAL,
            refineAction = RefineAction.REGENERATE,
        )
        assertTrue(res.hasGrammarIssues)
        assertEquals("Hope you all have a great holiday season!", res.grammarFixed)
        assertTrue(res.polishedSuggestions.any { it.contains("Merry Christmas", ignoreCase = true) })
        assertFalse(res.polishedSuggestions.any { it.startsWith("Sounds good!", ignoreCase = true) })
    }

    @Test
    fun `mock engine suggests natural US holiday replies when draft is empty`() = runBlocking {
        val engine: WritingAssistantEngine = MockWritingAssistantEngine()
        val groupCtx = listOf(
            ChatMessage(MessageSender.OTHER, "Merry Christmas yall!!!", senderName = "Oly"),
        )
        val replies = engine.suggestReplies(
            conversationContext = groupCtx,
            tone = ReplyTone.MATCH_CHAT,
            style = UsEnglishStyle.EVERYDAY_CASUAL,
        )
        assertEquals(3, replies.size)
        assertTrue(replies.any { it.contains("Merry Christmas", ignoreCase = true) })
    }
}

