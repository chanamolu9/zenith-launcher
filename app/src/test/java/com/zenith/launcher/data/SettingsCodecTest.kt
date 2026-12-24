package com.zenith.launcher.data

import com.zenith.launcher.model.QuickNote
import org.junit.Assert.assertEquals
import org.junit.Test

class SettingsCodecTest {

    @Test
    fun listRoundTripPreservesOrderAndSpecialCharacters() {
        val input = listOf(
            "com.example.a/Main",
            "com.example.b/Sub\\Activity",
            "com.example.c/With\u001ESeparator",
        )
        val encoded = SettingsCodec.encodeList(input)
        val decoded = SettingsCodec.decodeList(encoded)
        assertEquals(input, decoded)
    }

    @Test
    fun mapRoundTripHandlesEscapesAndUnicode() {
        val input = mapOf(
            "com.chat/Main" to "Messages 💬",
            "com.work/Mail" to "Work\\Inbox",
            "com.special/App" to "A\u001FB\u001EC",
        )
        val encoded = SettingsCodec.encodeMap(input)
        val decoded = SettingsCodec.decodeMap(encoded)
        assertEquals(input, decoded)
    }

    @Test
    fun notesRoundTripPreservesCompletionAndTimestamps() {
        val notes = listOf(
            QuickNote(id = "n1", text = "Call dentist at 3pm", completed = false, createdAtMillis = 1000L),
            QuickNote(id = "n2", text = "Ship v1.0 \\ celebrate!", completed = true, createdAtMillis = 2000L),
        )
        val encoded = SettingsCodec.encodeNotes(notes)
        val decoded = SettingsCodec.decodeNotes(encoded)
        assertEquals(notes, decoded)
    }

    @Test
    fun emptyAndNullInputsDecodeCleanly() {
        assertEquals(emptyList<String>(), SettingsCodec.decodeList(null))
        assertEquals(emptyList<String>(), SettingsCodec.decodeList(""))
        assertEquals(emptyMap<String, String>(), SettingsCodec.decodeMap(null))
        assertEquals(emptyList<QuickNote>(), SettingsCodec.decodeNotes(null))
    }
}
