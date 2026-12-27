package com.zenith.launcher.assistant

import android.content.Context
import android.net.Uri
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlin.coroutines.resume

/**
 * Lightweight, platform-independent OCR text block used for deterministic JVM unit testing
 * of left/right chat bubble sender classification and group-chat speaker extraction.
 */
data class OcrTextBlock(
    val text: String,
    val left: Int,
    val top: Int,
    val right: Int,
    val bottom: Int,
)

/**
 * On-device ML Kit Text Recognition extractor for shared chat screenshots (`ACTION_SEND` /
 * `ACTION_SEND_MULTIPLE` or Photo Picker inside the Composer).
 *
 * Processes pixels and recognized text strictly in volatile RAM; never writes screenshots
 * or extracted chat text to disk or logs.
 */
object ScreenshotOcrExtractor {

    private val NOISE_EXACT = setOf(
        "type a message", "message", "message...", "send", "reply", "search",
        "delivered", "read", "seen", "sent", "today", "yesterday", "online",
        "typing...", "typing…", "last seen", "active now", "gif", "sticker",
        "emoji", "camera", "voice message", "back", "call", "video",
        "123", "qwerty", "space", "return", "done", "go", "next",
    )

    private val TIME_ONLY_REGEX = Regex("^\\d{1,2}:\\d{2}(\\s?[ap]m)?$", RegexOption.IGNORE_CASE)
    private val BATTERY_OR_SIGNAL_REGEX = Regex("^\\d{1,3}%$|^5g$|^4g$|^lte$|^wi-?fi$", RegexOption.IGNORE_CASE)
    private val KEYBOARD_ROW_REGEX = Regex("^[qwertyuiopasdfghjklzxcvbnm\\s]{6,}$", RegexOption.IGNORE_CASE)

    /**
     * Pure-Kotlin layout parser converting OCR bounding boxes into ordered [ChatMessage]s:
     * - Strips top status-bar/app-bar chrome (< 10% height) and bottom composer/keyboard chrome (> 90% height).
     * - Classifies right-aligned bubbles (`centerX > 54%` width) as [MessageSender.SELF] and
     *   left-aligned bubbles (`centerX < 46%` width) as [MessageSender.OTHER].
     * - Detects group-chat speaker labels (e.g., `"Alex\nAre you free at 4?"` or `"Alex: Are you free?"`).
     */
    fun parseOcrBlocksToChatMessages(
        blocks: List<OcrTextBlock>,
        imageWidth: Int,
        imageHeight: Int,
        maxMessages: Int = 10,
    ): List<ChatMessage> {
        if (blocks.isEmpty() || imageWidth <= 0 || imageHeight <= 0) return emptyList()

        val topCutoff = (imageHeight * 0.09f).toInt()
        val bottomCutoff = (imageHeight * 0.91f).toInt()

        val ordered = blocks
            .filter { b ->
                val cleaned = b.text.trim()
                cleaned.length in 2..500 &&
                    b.bottom > topCutoff &&
                    b.top < bottomCutoff &&
                    !isChromeNoise(cleaned)
            }
            .sortedWith(compareBy<OcrTextBlock> { it.top }.thenBy { it.left })

        val messages = mutableListOf<ChatMessage>()
        ordered.forEach { block ->
            val centerX = (block.left + block.right) / 2f
            val sender = when {
                centerX > imageWidth * 0.54f -> MessageSender.SELF
                centerX < imageWidth * 0.46f -> MessageSender.OTHER
                else -> MessageSender.UNKNOWN
            }

            val rawLines = block.text
                .lines()
                .map { it.trim() }
                .filter { it.isNotEmpty() && !isChromeNoise(it) }
            if (rawLines.isEmpty()) return@forEach

            var speakerName: String? = null
            val bodyLines = if (sender == MessageSender.OTHER && rawLines.size >= 2 && isLikelySpeakerHeader(rawLines.first())) {
                speakerName = rawLines.first().removeSuffix(":").trim()
                rawLines.drop(1)
            } else {
                rawLines
            }

            var body = bodyLines.joinToString(" ").replace(Regex("\\s+"), " ").trim()
            // Inline "Speaker: message" pattern for left-aligned group messages
            if (speakerName == null && sender == MessageSender.OTHER) {
                val colonIdx = body.indexOf(':')
                if (colonIdx in 2..22) {
                    val candidateName = body.substring(0, colonIdx).trim()
                    val rest = body.substring(colonIdx + 1).trim()
                    if (rest.length >= 2 && isLikelySpeakerHeader(candidateName)) {
                        speakerName = candidateName
                        body = rest
                    }
                }
            }

            if (body.length >= 2 && messages.lastOrNull()?.text != body) {
                messages += ChatMessage(
                    sender = sender,
                    text = body,
                    senderName = speakerName,
                )
            }
        }

        return messages.takeLast(maxMessages.coerceIn(1, 15))
    }

    private fun isLikelySpeakerHeader(line: String): Boolean {
        val clean = line.removeSuffix(":").trim()
        if (clean.length !in 2..24) return false
        if (clean.any { it in ".?!,;()" }) return false
        val words = clean.split(Regex("\\s+"))
        if (words.size > 3) return false
        return clean.first().isUpperCase() && words.all { w -> w.all { it.isLetter() || it == '\'' || it == '-' } }
    }

    private fun isChromeNoise(text: String): Boolean {
        val lower = text.trim().lowercase()
        if (lower in NOISE_EXACT) return true
        if (TIME_ONLY_REGEX.matches(lower)) return true
        if (BATTERY_OR_SIGNAL_REGEX.matches(lower)) return true
        // Strip single-character or keyboard-key rows
        if (lower.length <= 1) return true
        if (lower.contains("q w e r t y") || lower.contains("a s d f g")) return true
        if (KEYBOARD_ROW_REGEX.matches(lower) && lower.replace(" ", "").length >= 8 &&
            (lower.replace(" ", "").startsWith("qwerty") || lower.replace(" ", "").startsWith("asdfg"))
        ) {
            return true
        }
        return false
    }

    /**
     * Runs on-device ML Kit Latin text recognition across one or more shared screenshot URIs.
     */
    suspend fun extractFromUris(
        context: Context,
        uris: List<Uri>,
        maxMessages: Int = 10,
    ): List<ChatMessage> = withContext(Dispatchers.IO) {
        if (uris.isEmpty()) return@withContext emptyList()
        val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
        val combined = mutableListOf<ChatMessage>()
        try {
            uris.take(4).forEach { uri ->
                val image = runCatching { InputImage.fromFilePath(context, uri) }.getOrNull() ?: return@forEach
                val visionText = suspendCancellableCoroutine<com.google.mlkit.vision.text.Text?> { cont ->
                    recognizer.process(image)
                        .addOnSuccessListener { result ->
                            if (cont.isActive) cont.resume(result)
                        }
                        .addOnFailureListener {
                            if (cont.isActive) cont.resume(null)
                        }
                } ?: return@forEach

                val blocks = visionText.textBlocks.mapNotNull { block ->
                    val box = block.boundingBox ?: return@mapNotNull null
                    OcrTextBlock(
                        text = block.text,
                        left = box.left,
                        top = box.top,
                        right = box.right,
                        bottom = box.bottom,
                    )
                }
                val parsed = parseOcrBlocksToChatMessages(
                    blocks = blocks,
                    imageWidth = image.width,
                    imageHeight = image.height,
                    maxMessages = maxMessages,
                )
                parsed.forEach { msg ->
                    if (combined.lastOrNull()?.text != msg.text) {
                        combined += msg
                    }
                }
            }
        } finally {
            runCatching { recognizer.close() }
        }
        combined.takeLast(maxMessages.coerceIn(1, 15))
    }
}
