package com.zenith.launcher.assistant

import android.os.Process
import android.service.notification.StatusBarNotification
import androidx.core.app.NotificationCompat
import androidx.core.app.Person
import com.zenith.launcher.service.ZenithNotificationListenerService
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class NotificationIngestionTest {

    private val enabled = AssistantSettings(enabled = true)
    private val buffer = NotificationThreadBuffer()

    private fun chat(id: Int, person: String, vararg messages: Pair<String, Boolean>): StatusBarNotification {
        val other = Person.Builder().setName(person).build()
        val style = NotificationCompat.MessagingStyle(Person.Builder().setName("Me").build())
        messages.forEachIndexed { i, (text, fromSelf) ->
            style.addMessage(text, 1_000L + i, if (fromSelf) null else other)
        }
        val notification = NotificationCompat.Builder(RuntimeEnvironment.getApplication(), "c")
            .setSmallIcon(android.R.drawable.ic_dialog_info).setStyle(style).build()
        return StatusBarNotification(
            "com.whatsapp", "com.whatsapp", id, null, 1, 1, 0, notification, Process.myUserHandle(), 0L,
        )
    }

    private fun post(sbn: StatusBarNotification, settings: AssistantSettings = enabled) =
        ZenithNotificationListenerService.bufferMessagingNotification(sbn, settings, buffer)

    @Test
    fun `reposted history is not duplicated and senders are resolved`() {
        post(chat(1, "Alex", "hey" to false))
        val updated = chat(1, "Alex", "hey" to false, "hi" to true)
        post(updated)
        val thread = buffer.threadFor("com.whatsapp", updated.key, 10)
        assertEquals(listOf("hey", "hi"), thread.map { it.text })
        assertEquals(listOf(MessageSender.OTHER, MessageSender.SELF), thread.map { it.sender })
        assertEquals("Alex", thread.first().senderName)
    }

    @Test
    fun `one to one chats without a title stay separate`() {
        val alex = chat(1, "Alex", "from alex" to false)
        post(alex)
        post(chat(2, "Sam", "from sam" to false))
        assertEquals(listOf("from alex"), buffer.threadFor("com.whatsapp", alex.key, 10).map { it.text })
    }

    @Test
    fun `disabling the assistant stops capture and purges the buffer`() {
        post(chat(1, "Alex", "hey" to false))
        buffer.retainAllowed(enabled)
        assertEquals(1, buffer.size())
        val disabled = enabled.copy(enabled = false)
        buffer.retainAllowed(disabled)
        post(chat(1, "Alex", "hey" to false), disabled)
        assertEquals(0, buffer.size())
    }
}
