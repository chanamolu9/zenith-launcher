package com.zenith.launcher.assistant

/**
 * In-memory rolling buffer of recent messaging-style notification messages, keyed by
 * "packageName|conversationKey". Bounded per thread; never persisted to disk and only
 * fed from packages already on the user's assistant allow-list.
 */
class NotificationThreadBuffer(
    private val maxDepthPerThread: Int = 10,
    private val maxThreads: Int = 8,
) {
    private val threads = LinkedHashMap<String, ArrayDeque<ChatMessage>>(16, 0.75f, true)

    @Synchronized
    fun append(
        packageName: String,
        conversationKey: String,
        sender: MessageSender,
        text: String,
        timestampMillis: Long = 0L,
        senderName: String? = null,
    ) {
        val clean = text.trim()
        if (clean.isEmpty()) return
        val key = "$packageName|$conversationKey"
        val deque = threads.getOrPut(key) { ArrayDeque() }
        val message = ChatMessage(sender, clean, timestampMillis, senderName)
        // MessagingStyle notifications re-post their whole history on every update.
        if (timestampMillis > 0L && message in deque) return
        deque.addLast(message)
        while (deque.size > maxDepthPerThread) deque.removeFirst()
        // Evict oldest threads beyond the cap (access-order map: first key is LRU).
        while (threads.size > maxThreads) {
            val eldest = threads.keys.firstOrNull { it != key } ?: break
            threads.remove(eldest)
        }
    }

    @Synchronized
    fun threadFor(packageName: String, conversationKey: String, maxMessages: Int): List<ChatMessage> {
        val deque = threads["$packageName|$conversationKey"] ?: return emptyList()
        return deque.takeLast(maxMessages.coerceAtLeast(1)).toList()
    }

    @Synchronized
    fun remove(packageName: String, conversationKey: String) {
        threads.remove("$packageName|$conversationKey")
    }

    /** Drops every buffered thread the current [settings] no longer permit. */
    @Synchronized
    fun retainAllowed(settings: AssistantSettings) {
        threads.keys.removeAll { key ->
            !AssistantPrivacyGuard.shouldAllowPackage(
                key.substringBefore('|'), settings.allowedPackages, settings.enabled,
            )
        }
    }

    @Synchronized
    fun clear() {
        threads.clear()
    }

    /**
     * Returns most-recently-active in-memory threads as (packageName, conversationKey, messages),
     * newest thread first. Strictly volatile RAM — never persisted to disk.
     */
    @Synchronized
    fun snapshotThreads(maxMessagesPerThread: Int = 10): List<Triple<String, String, List<ChatMessage>>> {
        val cap = maxMessagesPerThread.coerceAtLeast(1)
        return threads.entries.toList().asReversed().mapNotNull { (compositeKey, deque) ->
            if (deque.isEmpty()) return@mapNotNull null
            val pkg = compositeKey.substringBefore('|')
            val convKey = compositeKey.substringAfter('|', "")
            Triple(pkg, convKey, deque.takeLast(cap).toList())
        }
    }

    @Synchronized
    fun size(): Int = threads.values.sumOf { it.size }
}
