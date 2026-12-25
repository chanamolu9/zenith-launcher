package com.zenith.launcher.data

import com.zenith.launcher.model.AppFolder
import com.zenith.launcher.model.QuickNote

/**
 * Lightweight, pure-Kotlin escape-safe serialization helpers for DataStore preferences.
 * Avoids Android-only org.json stubs so serialization can be verified directly in JVM unit tests.
 */
object SettingsCodec {
    private const val FIELD_SEP = '\u001F'
    private const val RECORD_SEP = '\u001E'
    private const val SUB_SEP = '\u001D'
    private const val ESCAPE_CHAR = '\\'

    fun encodeList(items: List<String>): String =
        items.joinToString(RECORD_SEP.toString()) { escape(it) }

    fun decodeList(encoded: String?): List<String> {
        if (encoded.isNullOrEmpty()) return emptyList()
        return splitUnescaped(encoded, RECORD_SEP).map { unescape(it) }.filter { it.isNotEmpty() }
    }

    fun encodeMap(map: Map<String, String>): String =
        map.entries.joinToString(RECORD_SEP.toString()) { (k, v) ->
            "${escape(k)}$FIELD_SEP${escape(v)}"
        }

    fun decodeMap(encoded: String?): Map<String, String> {
        if (encoded.isNullOrEmpty()) return emptyMap()
        val result = linkedMapOf<String, String>()
        for (record in splitUnescaped(encoded, RECORD_SEP)) {
            val parts = splitUnescaped(record, FIELD_SEP)
            if (parts.size == 2) {
                val key = unescape(parts[0])
                val value = unescape(parts[1])
                if (key.isNotEmpty()) {
                    result[key] = value
                }
            }
        }
        return result
    }

    fun encodeIntMap(map: Map<String, Int>): String =
        encodeMap(map.mapValues { (_, v) -> v.toString() })

    fun decodeIntMap(encoded: String?): Map<String, Int> =
        decodeMap(encoded).mapNotNull { (k, v) ->
            val count = v.toIntOrNull()
            if (count != null && count > 0) k to count else null
        }.toMap()

    fun encodeNotes(notes: List<QuickNote>): String =
        notes.joinToString(RECORD_SEP.toString()) { note ->
            listOf(
                escape(note.id),
                if (note.completed) "1" else "0",
                note.createdAtMillis.toString(),
                escape(note.text),
                if (note.pinned) "1" else "0",
            ).joinToString(FIELD_SEP.toString())
        }

    fun decodeNotes(encoded: String?): List<QuickNote> {
        if (encoded.isNullOrEmpty()) return emptyList()
        val notes = mutableListOf<QuickNote>()
        for (record in splitUnescaped(encoded, RECORD_SEP)) {
            val parts = splitUnescaped(record, FIELD_SEP)
            if (parts.size >= 4) {
                val id = unescape(parts[0])
                val completed = parts[1] == "1"
                val createdAt = parts[2].toLongOrNull() ?: 0L
                val text = unescape(parts[3])
                val pinned = parts.getOrNull(4) == "1"
                if (id.isNotEmpty() && text.isNotEmpty()) {
                    notes += QuickNote(
                        id = id,
                        text = text,
                        completed = completed,
                        createdAtMillis = createdAt,
                        pinned = pinned,
                    )
                }
            }
        }
        return notes
    }

    fun encodeFolders(folders: List<AppFolder>): String =
        folders.joinToString(RECORD_SEP.toString()) { folder ->
            val keysEncoded = folder.appKeys.joinToString(SUB_SEP.toString()) { escape(it) }
            listOf(
                escape(folder.id),
                escape(folder.name),
                if (folder.onHomePage) "1" else "0",
                keysEncoded,
            ).joinToString(FIELD_SEP.toString())
        }

    fun decodeFolders(encoded: String?): List<AppFolder> {
        if (encoded.isNullOrEmpty()) return emptyList()
        val folders = mutableListOf<AppFolder>()
        for (record in splitUnescaped(encoded, RECORD_SEP)) {
            val parts = splitUnescaped(record, FIELD_SEP)
            if (parts.size == 4) {
                val id = unescape(parts[0])
                val name = unescape(parts[1])
                val onHomePage = parts[2] == "1"
                val appKeys = if (parts[3].isEmpty()) {
                    emptyList()
                } else {
                    splitUnescaped(parts[3], SUB_SEP).map { unescape(it) }.filter { it.isNotEmpty() }
                }
                if (id.isNotEmpty() && name.isNotEmpty()) {
                    folders += AppFolder(
                        id = id,
                        name = name,
                        appKeys = appKeys,
                        onHomePage = onHomePage,
                    )
                }
            }
        }
        return folders
    }

    private fun escape(input: String): String {
        val sb = StringBuilder(input.length)
        for (ch in input) {
            when (ch) {
                ESCAPE_CHAR -> sb.append("\\\\")
                FIELD_SEP -> sb.append("\\f")
                RECORD_SEP -> sb.append("\\r")
                SUB_SEP -> sb.append("\\s")
                else -> sb.append(ch)
            }
        }
        return sb.toString()
    }

    private fun unescape(input: String): String {
        val sb = StringBuilder(input.length)
        var i = 0
        while (i < input.length) {
            val ch = input[i]
            if (ch == ESCAPE_CHAR && i + 1 < input.length) {
                when (input[i + 1]) {
                    ESCAPE_CHAR -> sb.append(ESCAPE_CHAR)
                    'f' -> sb.append(FIELD_SEP)
                    'r' -> sb.append(RECORD_SEP)
                    's' -> sb.append(SUB_SEP)
                    else -> {
                        sb.append(ch)
                        sb.append(input[i + 1])
                    }
                }
                i += 2
            } else {
                sb.append(ch)
                i++
            }
        }
        return sb.toString()
    }

    private fun splitUnescaped(input: String, delimiter: Char): List<String> {
        val result = mutableListOf<String>()
        val current = StringBuilder()
        var i = 0
        while (i < input.length) {
            val ch = input[i]
            if (ch == ESCAPE_CHAR && i + 1 < input.length) {
                current.append(ch)
                current.append(input[i + 1])
                i += 2
            } else if (ch == delimiter) {
                result += current.toString()
                current.clear()
                i++
            } else {
                current.append(ch)
                i++
            }
        }
        result += current.toString()
        return result
    }
}
