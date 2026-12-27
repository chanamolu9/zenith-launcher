package com.zenith.launcher.assistant

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class NotificationThreadBufferTest {

    @Test
    fun `append keeps chronological order and bounds depth per thread`() {
        val buffer = NotificationThreadBuffer(maxDepthPerThread = 3, maxThreads = 4)
        repeat(5) { i ->
            buffer.append("com.whatsapp", "chat1", MessageSender.OTHER, "msg$i")
        }
        val thread = buffer.threadFor("com.whatsapp", "chat1", maxMessages = 10)
        assertEquals(3, thread.size)
        assertEquals("msg2", thread.first().text)
        assertEquals("msg4", thread.last().text)
    }

    @Test
    fun `threads are isolated by package and conversation key`() {
        val buffer = NotificationThreadBuffer()
        buffer.append("com.whatsapp", "alice", MessageSender.OTHER, "hi alice")
        buffer.append("com.whatsapp", "bob", MessageSender.OTHER, "hi bob")
        buffer.append("org.telegram.messenger", "alice", MessageSender.OTHER, "tg hi")

        assertEquals(listOf("hi alice"), buffer.threadFor("com.whatsapp", "alice", 5).map { it.text })
        assertEquals(listOf("hi bob"), buffer.threadFor("com.whatsapp", "bob", 5).map { it.text })
        assertEquals(listOf("tg hi"), buffer.threadFor("org.telegram.messenger", "alice", 5).map { it.text })
        assertTrue(buffer.threadFor("com.whatsapp", "carol", 5).isEmpty())
    }

    @Test
    fun `maxMessages truncates to the most recent tail`() {
        val buffer = NotificationThreadBuffer(maxDepthPerThread = 10)
        repeat(6) { i -> buffer.append("p", "c", MessageSender.SELF, "m$i") }
        val thread = buffer.threadFor("p", "c", maxMessages = 3)
        assertEquals(listOf("m3", "m4", "m5"), thread.map { it.text })
    }

    @Test
    fun `blank messages and empty sender text are ignored`() {
        val buffer = NotificationThreadBuffer()
        buffer.append("p", "c", MessageSender.OTHER, "   ")
        assertEquals(0, buffer.size())
    }

    @Test
    fun `thread cap evicts least recently used conversations`() {
        val buffer = NotificationThreadBuffer(maxDepthPerThread = 5, maxThreads = 2)
        buffer.append("p", "a", MessageSender.OTHER, "a1")
        buffer.append("p", "b", MessageSender.OTHER, "b1")
        buffer.append("p", "a", MessageSender.OTHER, "a2") // touch 'a' -> 'b' becomes LRU
        buffer.append("p", "c", MessageSender.OTHER, "c1") // evicts 'b'

        assertTrue(buffer.threadFor("p", "b", 5).isEmpty())
        // 'a' kept both messages, 'c' has one -> 3 total across surviving threads.
        assertEquals(3, buffer.threadFor("p", "a", 5).size + buffer.threadFor("p", "c", 5).size)
    }
}
