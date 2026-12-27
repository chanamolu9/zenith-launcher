package com.zenith.launcher.assistant

import android.accessibilityservice.AccessibilityService
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Rect
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.view.accessibility.AccessibilityWindowInfo
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.lang.ref.WeakReference
import kotlin.math.abs

/**
 * Coordinates the opt-in Live Chat Accessibility reader + draggable floating
 * bubble & compact Assistant Card inside user-selected messaging and social apps.
 *
 * Uses [WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY] directly from the
 * AccessibilityService (falling back to [WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY]
 * if needed), so the floating assistant bubble appears reliably over WhatsApp, Google Messages,
 * Instagram, Telegram, Slack, Teams, and other allow-listed apps even above the soft keyboard.
 *
 * Privacy guarantees:
 * - Processes visible chat context purely in volatile RAM for the active request.
 * - Zero disk persistence or logging of other people's chat messages.
 * - Immediately tears down overlay when leaving an allow-listed app or focusing a password field.
 */
object ConversationAssistantCoordinator {

    private const val MAX_TRAVERSAL_NODES = 650

    private val SEARCH_BAR_TOKENS = listOf(
        "search_src_text",
        "search_bar",
        "search_box",
        "search_plate",
        "search_edit_text",
        "search_input",
        "action_bar_search",
    )

    private val mainHandler = Handler(Looper.getMainLooper())
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val debouncer = AssistantDebounceController(scope = scope, debounceMillis = 750L)

    @Volatile
    private var storeRef: SecureAssistantStore? = null

    @Volatile
    private var engineRef: MessageAssistantEngine? = null

    private var activeServiceRef: WeakReference<AccessibilityService>? = null
    private var activeInputNode: AccessibilityNodeInfo? = null
    private var currentPackage: String? = null
    private var currentContextMessages: List<ChatMessage> = emptyList()
    private var currentDraftText: String = ""
    private var currentTone: ReplyTone = ReplyTone.MATCH_CHAT
    private var lastResult: AssistantResult? = null

    private var bubbleViewRef: WeakReference<View>? = null
    private var bubbleParams: WindowManager.LayoutParams? = null
    private var cardViewRef: WeakReference<View>? = null
    private var windowManagerRef: WeakReference<WindowManager>? = null

    fun ensureInitialized(context: Context): SecureAssistantStore {
        val existing = storeRef
        if (existing != null) return existing
        val created = SecureAssistantStore(context.applicationContext)
        storeRef = created
        engineRef = GeminiMessageAssistantEngine(
            apiKeyProvider = { created.getDecryptedApiKey() },
            modelProvider = { created.currentSettings.modelName },
            endpointProvider = { created.currentSettings.customEndpoint },
            settingsProvider = { created.currentSettings },
        )
        return created
    }

    fun getEngine(context: Context): MessageAssistantEngine {
        ensureInitialized(context)
        return engineRef ?: MockMessageAssistantEngine()
    }

    fun onAccessibilityEvent(service: AccessibilityService, event: AccessibilityEvent?) {
        val ev = event ?: return
        val store = ensureInitialized(service)
        val settings = store.currentSettings
        val pkg = ev.packageName?.toString()

        // Ignore transient IME keyboard & SystemUI events so opening Gboard/keyboard in
        // WhatsApp, Messages, Instagram, or Telegram never kills the floating Reply Assistant bubble!
        if (isTransientOverlayOrImePackage(pkg, service.packageName)) {
            return
        }

        if (!AssistantPrivacyGuard.shouldAllowPackage(pkg, settings.allowedPackages, settings.enabled)) {
            if (ev.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) {
                clearSession()
            }
            return
        }

        activeServiceRef = WeakReference(service)
        currentPackage = pkg

        val appRoot = findActiveAppRoot(service, pkg)
        val focusedInput = resolveActiveComposerNode(service, appRoot, ev)
        if (focusedInput == null) {
            if (ev.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) {
                activeInputNode = null
                hideCard()
                hideBubble()
            }
            return
        }

        // Strict password & sensitive-field exclusion
        val hintText = focusedInput.hintText?.toString()
        if (AssistantPrivacyGuard.isSensitiveNode(
                isPassword = focusedInput.isPassword,
                inputType = focusedInput.inputType,
                viewIdResourceName = focusedInput.viewIdResourceName,
                hintText = hintText,
            )
        ) {
            clearSession()
            return
        }

        activeInputNode = focusedInput
        val effectiveDraft = readCleanDraftText(focusedInput)
        currentDraftText = effectiveDraft
        if (appRoot != null) {
            currentContextMessages = extractRecentMessages(service, appRoot, focusedInput, settings.contextDepth)
        }
        if (lastResult == null) {
            currentTone = settings.defaultTone
        }

        if (settings.floatingBubbleEnabled) {
            mainHandler.post { showOrUpdateBubble(service, hasIssues = lastResult?.hasGrammarIssues == true) }
        }

        if (settings.autoDetectGrammar || settings.contextAlignedPolish) {
            val capturedContext = currentContextMessages
            val capturedDraft = effectiveDraft
            val capturedTone = currentTone
            debouncer.submit {
                val res = getEngine(service).analyzeDraft(capturedContext, capturedDraft, capturedTone, ensureInitialized(service).currentSettings.usEnglishStyle)
                lastResult = res
                mainHandler.post {
                    if (bubbleViewRef?.get() != null) {
                        updateBubbleIndicator(res.hasGrammarIssues)
                    }
                    if (cardViewRef?.get() != null) {
                        renderCardContent(service, res)
                    }
                }
            }
        }
    }

    private fun readCleanDraftText(node: AccessibilityNodeInfo): String {
        val raw = node.text?.toString().orEmpty()
        val hint = node.hintText?.toString()
        return if (raw == hint) "" else raw
    }

    private fun resolveActiveComposerNode(
        service: AccessibilityService,
        appRoot: AccessibilityNodeInfo?,
        event: AccessibilityEvent?,
    ): AccessibilityNodeInfo? {
        val sourceCandidate = event?.source?.takeIf { isEligibleChatComposer(it) }
        if (sourceCandidate != null) return sourceCandidate

        val globalFocused = runCatching { service.findFocus(AccessibilityNodeInfo.FOCUS_INPUT) }
            .getOrNull()
            ?.takeIf { isEligibleChatComposer(it) }
        if (globalFocused != null) return globalFocused

        if (appRoot != null) {
            return findFocusedEditableNode(appRoot)
        }
        return null
    }

    private fun isEligibleChatComposer(node: AccessibilityNodeInfo): Boolean {
        if (node.isPassword) return false
        val className = node.className?.toString().orEmpty()
        val supportsSetText = node.actionList.any { it.id == AccessibilityNodeInfo.ACTION_SET_TEXT }
        val editableLike = node.isEditable ||
            className.contains("EditText", ignoreCase = true) ||
            supportsSetText
        if (!editableLike) return false
        if (!node.isFocused || !node.isVisibleToUser) return false

        val viewId = node.viewIdResourceName?.lowercase().orEmpty()
        val hint = node.hintText?.toString()?.lowercase().orEmpty()
        if (SEARCH_BAR_TOKENS.any { viewId.contains(it) }) return false
        if (hint.startsWith("search") || hint == "ask meta ai or search") return false
        return true
    }

    private fun isTransientOverlayOrImePackage(pkg: String?, selfPkg: String): Boolean {
        if (pkg.isNullOrBlank()) return true
        if (pkg == selfPkg) return true
        val lower = pkg.lowercase()
        return lower == "com.android.systemui" ||
            lower == "android" ||
            lower.contains("inputmethod") ||
            lower.contains("keyboard") ||
            lower.contains("gboard") ||
            lower.contains("swiftkey") ||
            lower.contains("honeyboard") ||
            lower.contains("fleksy") ||
            lower.contains("anysoftkeyboard")
    }

    private fun findActiveAppRoot(service: AccessibilityService, targetPkg: String?): AccessibilityNodeInfo? {
        val directRoot = runCatching { service.rootInActiveWindow }.getOrNull()
        if (directRoot != null && (targetPkg == null || directRoot.packageName?.toString() == targetPkg)) {
            return directRoot
        }
        val windows = runCatching { service.windows }.getOrNull().orEmpty()
        for (win in windows) {
            if (win.type == AccessibilityWindowInfo.TYPE_APPLICATION) {
                val winRoot = runCatching { win.root }.getOrNull() ?: continue
                if (targetPkg == null || winRoot.packageName?.toString() == targetPkg) {
                    return winRoot
                }
            }
        }
        return directRoot
    }

    fun clearSession() {
        debouncer.cancel()
        activeInputNode = null
        currentContextMessages = emptyList()
        currentDraftText = ""
        lastResult = null
        mainHandler.post {
            hideCard()
            hideBubble()
        }
    }

    fun canDrawOverlays(context: Context): Boolean = runCatching {
        Settings.canDrawOverlays(context)
    }.getOrDefault(false)

    private fun findFocusedEditableNode(root: AccessibilityNodeInfo): AccessibilityNodeInfo? {
        val focused = runCatching { root.findFocus(AccessibilityNodeInfo.FOCUS_INPUT) }.getOrNull()
        if (focused != null && isEligibleChatComposer(focused)) return focused

        // BFS up to MAX_TRAVERSAL_NODES; prefer focused composer, else lowest (bottom-most)
        // visible chat composer on screen so deep chat histories never hide the reply box.
        val queue = ArrayDeque<AccessibilityNodeInfo>()
        queue.add(root)
        var visited = 0
        var bestCandidate: AccessibilityNodeInfo? = null
        var bestBottomY = -1
        val rect = Rect()

        while (queue.isNotEmpty() && visited < MAX_TRAVERSAL_NODES) {
            val node = queue.removeFirst()
            visited++
            if (isEligibleChatComposer(node)) {
                if (node.isFocused) return node
                node.getBoundsInScreen(rect)
                if (rect.bottom > bestBottomY) {
                    bestBottomY = rect.bottom
                    bestCandidate = node
                }
            }
            val count = node.childCount.coerceAtMost(32)
            for (i in 0 until count) {
                node.getChild(i)?.let { queue.add(it) }
            }
        }
        return bestCandidate
    }

    private fun extractRecentMessages(
        service: AccessibilityService,
        root: AccessibilityNodeInfo,
        inputNode: AccessibilityNodeInfo,
        maxCount: Int,
    ): List<ChatMessage> {
        val dm = service.resources.displayMetrics
        val screenWidth = dm.widthPixels.coerceAtLeast(1)
        val screenHeight = dm.heightPixels.coerceAtLeast(1)
        val headerCutoffY = (screenHeight * 0.11f).toInt()

        val inputRect = Rect()
        inputNode.getBoundsInScreen(inputRect)
        val composerCutoffY = if (inputRect.top > headerCutoffY) inputRect.top else screenHeight

        data class PositionedMessage(val topY: Int, val msg: ChatMessage)

        val collected = mutableListOf<PositionedMessage>()
        val rect = Rect()
        val queue = ArrayDeque<AccessibilityNodeInfo>()
        queue.add(root)
        var visited = 0

        while (queue.isNotEmpty() && visited < MAX_TRAVERSAL_NODES) {
            val node = queue.removeFirst()
            visited++
            if (node == inputNode || node.isPassword || node.isEditable) continue

            val text = node.text?.toString()?.trim().orEmpty()
            val isQuickReplyChip = node.isClickable && text.length <= 24 &&
                node.className?.toString()?.contains("Button", ignoreCase = true) == true
            if (text.length in 2..400 && !isQuickReplyChip && !isChromeNoise(text)) {
                node.getBoundsInScreen(rect)
                val inChatBody = rect.width() > 0 &&
                    rect.height() > 0 &&
                    rect.bottom > headerCutoffY &&
                    rect.top < composerCutoffY
                if (inChatBody) {
                    val centerX = (rect.left + rect.right) / 2
                    val sender = when {
                        centerX > (screenWidth * 0.55f) -> MessageSender.SELF
                        centerX < (screenWidth * 0.45f) -> MessageSender.OTHER
                        else -> MessageSender.UNKNOWN
                    }
                    collected += PositionedMessage(
                        topY = rect.top,
                        msg = ChatMessage(sender = sender, text = text),
                    )
                }
            }

            val childCount = node.childCount.coerceAtMost(32)
            for (i in 0 until childCount) {
                node.getChild(i)?.let { queue.add(it) }
            }
        }

        // Order top-to-bottom (oldest to newest), deduplicate consecutive identical lines
        val ordered = mutableListOf<ChatMessage>()
        collected.sortedBy { it.topY }.forEach { entry ->
            if (ordered.lastOrNull()?.text != entry.msg.text) {
                ordered += entry.msg
            }
        }
        return ordered.takeLast(maxCount.coerceIn(1, 10))
    }

    private fun isChromeNoise(text: String): Boolean {
        val trimmed = text.trim()
        // Skip emoji-only or symbol-only quick-reaction chips (e.g. "😊", "👍")
        if (trimmed.none { it.isLetterOrDigit() }) return true
        val lower = trimmed.lowercase()
        return lower in setOf(
            "send", "type a message", "message", "message...", "reply", "search",
            "delivered", "read", "seen", "sent", "today", "yesterday", "online",
            "typing...", "typing…", "last seen", "active now", "like", "comment",
            "share", "emoji", "attach", "camera", "voice message", "gif",
            "text message", "rcs message", "sms", "mms",
        ) ||
            trimmed.matches(Regex("^\\d{1,2}:\\d{2}(\\s?[ap]m)?$", RegexOption.IGNORE_CASE))
    }

    private fun addOverlayViewWithFallback(
        wm: WindowManager,
        view: View,
        params: WindowManager.LayoutParams,
        service: AccessibilityService,
    ): Boolean {
        // Primary: TYPE_ACCESSIBILITY_OVERLAY works natively from AccessibilityService
        // without requiring SYSTEM_ALERT_WINDOW and stays cleanly above the soft keyboard.
        params.type = WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY
        val addedPrimary = runCatching {
            wm.addView(view, params)
            true
        }.getOrDefault(false)
        if (addedPrimary) return true

        // Fallback: TYPE_APPLICATION_OVERLAY if user granted Display Over Other Apps.
        if (canDrawOverlays(service)) {
            params.type = WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
            return runCatching {
                wm.addView(view, params)
                true
            }.getOrDefault(false)
        }
        return false
    }

    private fun showOrUpdateBubble(service: AccessibilityService, hasIssues: Boolean) {
        if (bubbleViewRef?.get() != null) {
            updateBubbleIndicator(hasIssues)
            return
        }
        val wm = service.getSystemService(Context.WINDOW_SERVICE) as? WindowManager ?: return
        windowManagerRef = WeakReference(wm)
        val sizePx = dp(service, 48)
        val screenHeight = service.resources.displayMetrics.heightPixels.coerceAtLeast(800)

        val params = WindowManager.LayoutParams(
            sizePx,
            sizePx,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT,
        ).apply {
            // Positioned on upper-middle right edge so it is ALWAYS visible above the keyboard
            gravity = Gravity.END or Gravity.TOP
            x = dp(service, 8)
            y = (screenHeight * 0.34f).toInt()
        }

        val bubble = object : TextView(service) {
            override fun performClick(): Boolean {
                super.performClick()
                toggleCard(service)
                return true
            }
        }.apply {
            text = "✦"
            textSize = 19f
            gravity = Gravity.CENTER
            setTextColor(Color.WHITE)
            background = createBubbleDrawable(hasIssues)
            elevation = dp(service, 10).toFloat()
            contentDescription = "Zenith Reply & Grammar Assistant"
        }

        var startX = 0
        var startY = 0
        var downRawX = 0f
        var downRawY = 0f
        var moved = false

        bubble.setOnTouchListener { v, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    startX = params.x
                    startY = params.y
                    downRawX = event.rawX
                    downRawY = event.rawY
                    moved = false
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = (downRawX - event.rawX).toInt()
                    val dy = (event.rawY - downRawY).toInt()
                    if (abs(dx) > 10 || abs(dy) > 10) moved = true
                    params.x = (startX + dx).coerceAtLeast(0)
                    params.y = (startY + dy).coerceIn(dp(service, 36), screenHeight - sizePx - dp(service, 36))
                    runCatching { wm.updateViewLayout(v, params) }
                    true
                }
                MotionEvent.ACTION_UP -> {
                    if (!moved) {
                        v.performClick()
                    }
                    true
                }
                else -> false
            }
        }

        if (addOverlayViewWithFallback(wm, bubble, params, service)) {
            bubbleViewRef = WeakReference(bubble)
            bubbleParams = params
        }
    }

    private fun updateBubbleIndicator(hasIssues: Boolean) {
        (bubbleViewRef?.get() as? TextView)?.background = createBubbleDrawable(hasIssues)
    }

    private fun createBubbleDrawable(hasIssues: Boolean): GradientDrawable {
        return GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(if (hasIssues) Color.parseColor("#F0D97706") else Color.parseColor("#F02563EB"))
            setStroke(3, if (hasIssues) Color.parseColor("#FDE68A") else Color.parseColor("#93C5FD"))
        }
    }

    private fun refreshLiveSnapshotFromScreen(service: AccessibilityService) {
        val store = ensureInitialized(service)
        val appRoot = findActiveAppRoot(service, currentPackage)
        val refreshedNode = activeInputNode?.takeIf { runCatching { it.refresh() }.getOrDefault(false) }
            ?: resolveActiveComposerNode(service, appRoot, null)
        if (refreshedNode != null && !refreshedNode.isPassword) {
            activeInputNode = refreshedNode
            currentDraftText = readCleanDraftText(refreshedNode)
            if (appRoot != null) {
                currentContextMessages = extractRecentMessages(
                    service = service,
                    root = appRoot,
                    inputNode = refreshedNode,
                    maxCount = store.currentSettings.contextDepth,
                )
            }
        }
    }

    private fun toggleCard(service: AccessibilityService) {
        if (cardViewRef?.get() != null) {
            hideCard()
            return
        }
        // Always re-read live draft & latest conversation messages when the user taps ✦
        refreshLiveSnapshotFromScreen(service)
        val capturedContext = currentContextMessages
        val capturedDraft = currentDraftText
        val capturedTone = currentTone

        scope.launch {
            val res = getEngine(service).analyzeDraft(capturedContext, capturedDraft, capturedTone, ensureInitialized(service).currentSettings.usEnglishStyle)
            lastResult = res
            withContext(Dispatchers.Main) {
                updateBubbleIndicator(res.hasGrammarIssues)
                showCard(service, res)
            }
        }
    }

    private fun showCard(service: AccessibilityService, result: AssistantResult) {
        val wm = windowManagerRef?.get() ?: (service.getSystemService(Context.WINDOW_SERVICE) as? WindowManager) ?: return
        windowManagerRef = WeakReference(wm)
        hideCard()

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
            PixelFormat.TRANSLUCENT,
        ).apply {
            // Top-anchored so the card NEVER hides behind the soft keyboard
            gravity = Gravity.TOP
            y = dp(service, 56)
        }

        val container = LinearLayout(service).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(service, 16), dp(service, 14), dp(service, 16), dp(service, 14))
            background = GradientDrawable().apply {
                cornerRadius = dp(service, 24).toFloat()
                setColor(Color.parseColor("#F50E1117"))
                setStroke(2, Color.parseColor("#6693C5FD"))
            }
        }

        val outer = LinearLayout(service).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(service, 12), 0, dp(service, 12), 0)
            addView(container)
        }

        cardViewRef = WeakReference(outer)
        renderCardContent(service, result)
        if (!addOverlayViewWithFallback(wm, outer, params, service)) {
            cardViewRef = null
        }
    }

    private fun renderCardContent(service: AccessibilityService, result: AssistantResult) {
        val outer = cardViewRef?.get() as? LinearLayout ?: return
        val container = outer.getChildAt(0) as? LinearLayout ?: return
        container.removeAllViews()

        val screenHeight = service.resources.displayMetrics.heightPixels.coerceAtLeast(800)

        // Header row
        val header = LinearLayout(service).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val title = TextView(service).apply {
            text = "✦ Zenith Reply Assistant · ${result.providerName}"
            setTextColor(Color.WHITE)
            textSize = 14f
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        val refreshBtn = TextView(service).apply {
            text = "↻"
            setTextColor(Color.parseColor("#93C5FD"))
            textSize = 17f
            setPadding(dp(service, 10), dp(service, 4), dp(service, 8), dp(service, 4))
            setOnClickListener {
                refreshLiveSnapshotFromScreen(service)
                val ctx = currentContextMessages
                val draft = currentDraftText
                val tone = currentTone
                scope.launch {
                    val updated = getEngine(service).analyzeDraft(ctx, draft, tone, ensureInitialized(service).currentSettings.usEnglishStyle)
                    lastResult = updated
                    withContext(Dispatchers.Main) {
                        updateBubbleIndicator(updated.hasGrammarIssues)
                        renderCardContent(service, updated)
                    }
                }
            }
        }
        val closeBtn = TextView(service).apply {
            text = "✕"
            setTextColor(Color.parseColor("#CBD5E1"))
            textSize = 16f
            setPadding(dp(service, 8), dp(service, 4), dp(service, 4), dp(service, 4))
            setOnClickListener { hideCard() }
        }
        header.addView(title)
        header.addView(refreshBtn)
        header.addView(closeBtn)
        container.addView(header)

        // Context summary strip so the user sees Zenith is reading the conversation
        val lastOtherMsg = currentContextMessages
            .lastOrNull { it.sender == MessageSender.OTHER }?.text
            ?: currentContextMessages.lastOrNull()?.text
        val contextInfoText = buildString {
            if (currentContextMessages.isNotEmpty()) {
                append("Read ${currentContextMessages.size} chat message")
                if (currentContextMessages.size != 1) append("s")
                if (!lastOtherMsg.isNullOrBlank()) {
                    val preview = if (lastOtherMsg.length > 44) "${lastOtherMsg.take(44)}…" else lastOtherMsg
                    append(" · \"$preview\"")
                }
            } else {
                append("Ready to polish your draft or suggest a quick reply")
            }
        }
        container.addView(
            TextView(service).apply {
                text = contextInfoText
                textSize = 11f
                setTextColor(Color.parseColor("#94A3B8"))
                setPadding(0, dp(service, 4), 0, dp(service, 2))
            },
        )

        // Tone selector chips
        val toneScroll = HorizontalScrollView(service).apply {
            isHorizontalScrollBarEnabled = false
            setPadding(0, dp(service, 6), 0, dp(service, 8))
        }
        val toneRow = LinearLayout(service).apply { orientation = LinearLayout.HORIZONTAL }
        ReplyTone.entries.forEach { tone ->
            val selected = tone == currentTone
            val chip = TextView(service).apply {
                text = tone.label
                textSize = 11.5f
                setTextColor(if (selected) Color.WHITE else Color.parseColor("#CBD5E1"))
                setPadding(dp(service, 11), dp(service, 5), dp(service, 11), dp(service, 5))
                background = GradientDrawable().apply {
                    cornerRadius = dp(service, 99).toFloat()
                    setColor(if (selected) Color.parseColor("#2563EB") else Color.parseColor("#22FFFFFF"))
                }
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                ).apply { marginEnd = dp(service, 6) }
                setOnClickListener {
                    currentTone = tone
                    refreshLiveSnapshotFromScreen(service)
                    val ctx = currentContextMessages
                    val draft = currentDraftText
                    scope.launch {
                        val updated = getEngine(service).analyzeDraft(ctx, draft, tone, ensureInitialized(service).currentSettings.usEnglishStyle)
                        lastResult = updated
                        withContext(Dispatchers.Main) { renderCardContent(service, updated) }
                    }
                }
            }
            toneRow.addView(chip)
        }
        toneScroll.addView(toneRow)
        container.addView(toneScroll)

        // Scrollable suggestions list (height-capped so it stays cleanly above the keyboard)
        val maxListHeight = (screenHeight * 0.36f).toInt().coerceAtLeast(dp(service, 180))
        val scroll = ScrollView(service).apply {
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT,
            )
            isVerticalScrollBarEnabled = true
        }
        val list = LinearLayout(service).apply { orientation = LinearLayout.VERTICAL }

        val shownBodies = linkedSetOf<String>()
        if (result.originalText.isNotBlank() && result.hasGrammarIssues) {
            shownBodies += result.grammarFixed.trim().lowercase()
            list.addView(
                buildSuggestionBlock(
                    service = service,
                    heading = "GRAMMAR & NATURAL US FIX · TAP TO REPLACE",
                    subtitle = result.whyThisWorks ?: "Original: \"${result.originalText}\"",
                    body = result.grammarFixed,
                    accent = Color.parseColor("#F59E0B"),
                ),
            )
        }

        val rawSuggestions = if (result.originalText.isNotBlank()) {
            result.polishedSuggestions.filter { it.trim().lowercase() !in shownBodies }
        } else {
            result.smartReplies
        }

        rawSuggestions.take(3).forEachIndexed { idx, suggestion ->
            val heading = if (result.originalText.isNotBlank()) {
                "POLISHED (${currentTone.label.uppercase()}) #${idx + 1} · TAP TO REPLACE"
            } else {
                "SMART REPLY #${idx + 1} · TAP TO INSERT"
            }
            list.addView(
                buildSuggestionBlock(
                    service = service,
                    heading = heading,
                    subtitle = null,
                    body = suggestion,
                    accent = Color.parseColor("#60A5FA"),
                ),
            )
        }

        // Quick 1-tap Refine row inside the floating card when a draft is present
        if (result.originalText.isNotBlank()) {
            val refineRow = LinearLayout(service).apply {
                orientation = LinearLayout.HORIZONTAL
                setPadding(0, dp(service, 2), 0, dp(service, 4))
            }
            listOf(RefineAction.SHORTER, RefineAction.MORE_CASUAL, RefineAction.MORE_FORMAL).forEach { action ->
                refineRow.addView(
                    TextView(service).apply {
                        text = action.label
                        textSize = 11f
                        setTextColor(Color.parseColor("#93C5FD"))
                        setPadding(dp(service, 10), dp(service, 5), dp(service, 10), dp(service, 5))
                        background = GradientDrawable().apply {
                            cornerRadius = dp(service, 99).toFloat()
                            setColor(Color.parseColor("#1A3B82F6"))
                            setStroke(1, Color.parseColor("#4460A5FA"))
                        }
                        layoutParams = LinearLayout.LayoutParams(
                            LinearLayout.LayoutParams.WRAP_CONTENT,
                            LinearLayout.LayoutParams.WRAP_CONTENT,
                        ).apply { marginEnd = dp(service, 6) }
                        setOnClickListener {
                            refreshLiveSnapshotFromScreen(service)
                            val ctx = currentContextMessages
                            val draft = currentDraftText
                            val style = ensureInitialized(service).currentSettings.usEnglishStyle
                            scope.launch {
                                val updated = getEngine(service).analyzeDraft(ctx, draft, currentTone, style, action)
                                lastResult = updated
                                withContext(Dispatchers.Main) { renderCardContent(service, updated) }
                            }
                        }
                    },
                )
            }
            list.addView(refineRow)
        }

        // Helpful subtle hint when running in offline On-Device mode (no Gemini key saved)
        if (!ensureInitialized(service).currentSettings.hasApiKeyConfigured) {
            list.addView(
                TextView(service).apply {
                    text = "Tip: Running offline mode · Add a free Gemini API key in Zenith Settings → Reply Assistant for full AI rewriting."
                    textSize = 10.5f
                    setTextColor(Color.parseColor("#94A3B8"))
                    setPadding(dp(service, 2), dp(service, 4), dp(service, 2), dp(service, 2))
                },
            )
        }

        scroll.addView(list)
        // Enforce upper bound on ScrollView height so card never overlaps the keyboard
        scroll.addOnLayoutChangeListener { v, _, _, _, _, _, _, _, _ ->
            if (v.height > maxListHeight) {
                v.layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    maxListHeight,
                )
            }
        }
        container.addView(scroll)
    }

    private fun buildSuggestionBlock(
        service: AccessibilityService,
        heading: String,
        subtitle: String?,
        body: String,
        accent: Int,
    ): View {
        val block = LinearLayout(service).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(service, 12), dp(service, 10), dp(service, 10), dp(service, 10))
            background = GradientDrawable().apply {
                cornerRadius = dp(service, 16).toFloat()
                setColor(Color.parseColor("#1EFFFFFF"))
                setStroke(1, Color.parseColor("#38FFFFFF"))
            }
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT,
            ).apply { bottomMargin = dp(service, 8) }
            // Entire card is 1-tap to replace text in the active chat box!
            setOnClickListener {
                val replaced = replaceActiveInputText(body)
                if (!replaced) {
                    copyToClipboard(service, body)
                    Toast.makeText(service, "Copied to clipboard (paste into field)", Toast.LENGTH_SHORT).show()
                }
                hideCard()
            }
        }

        val textColumn = LinearLayout(service).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                .apply { marginEnd = dp(service, 8) }
        }
        textColumn.addView(
            TextView(service).apply {
                text = heading
                textSize = 9.5f
                setTextColor(accent)
            },
        )
        textColumn.addView(
            TextView(service).apply {
                text = body
                textSize = 13.5f
                setTextColor(Color.WHITE)
                setPadding(0, dp(service, 3), 0, 0)
            },
        )
        if (!subtitle.isNullOrBlank()) {
            textColumn.addView(
                TextView(service).apply {
                    text = subtitle
                    textSize = 10.5f
                    setTextColor(Color.parseColor("#94A3B8"))
                    setPadding(0, dp(service, 3), 0, 0)
                },
            )
        }
        block.addView(textColumn)

        block.addView(
            buildActionPill(service, "Copy", primary = false) {
                copyToClipboard(service, body)
                Toast.makeText(service, "Copied suggestion", Toast.LENGTH_SHORT).show()
                hideCard()
            },
        )
        return block
    }

    private fun buildActionPill(
        context: Context,
        label: String,
        primary: Boolean,
        onClick: () -> Unit,
    ): TextView {
        return TextView(context).apply {
            text = label
            textSize = 12f
            setTextColor(Color.WHITE)
            setPadding(dp(context, 14), dp(context, 9), dp(context, 14), dp(context, 9))
            minHeight = dp(context, 40)
            background = GradientDrawable().apply {
                cornerRadius = dp(context, 99).toFloat()
                setColor(if (primary) Color.parseColor("#2563EB") else Color.parseColor("#28FFFFFF"))
            }
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT,
            ).apply { marginEnd = dp(context, 8) }
            setOnClickListener { onClick() }
        }
    }

    private fun replaceActiveInputText(newText: String): Boolean {
        val service = activeServiceRef?.get()
        // Always prefer the currently focused eligible input so text never lands in a stale field
        // after the user taps a different box (e.g. search bar, subject, or another chat).
        val liveFocused = service?.let { svc ->
            resolveActiveComposerNode(svc, findActiveAppRoot(svc, currentPackage), null)
        }
        val candidate = liveFocused ?: activeInputNode?.takeIf { node ->
            runCatching {
                node.refresh() &&
                    node.isFocused &&
                    node.isVisibleToUser &&
                    (currentPackage == null || node.packageName?.toString() == currentPackage) &&
                    isEligibleChatComposer(node)
            }.getOrDefault(false)
        } ?: return false
        // Guard against overwriting newer text typed after analysis started
        val analyzedDraft = lastResult?.originalText?.trim()
        if (!analyzedDraft.isNullOrEmpty()) {
            val liveText = readCleanDraftText(candidate).trim()
            if (liveText != analyzedDraft) {
                return false
            }
        }
        activeInputNode = candidate
        return runCatching {
            val args = Bundle().apply {
                putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, newText)
            }
            candidate.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args)
        }.getOrDefault(false)
    }

    private fun copyToClipboard(context: Context, text: String) {
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
        cm.setPrimaryClip(ClipData.newPlainText("Zenith Reply", text))
    }

    private fun hideCard() {
        val wm = windowManagerRef?.get()
            ?: (activeServiceRef?.get()?.getSystemService(Context.WINDOW_SERVICE) as? WindowManager)
        val view = cardViewRef?.get()
        cardViewRef = null
        if (wm != null && view != null) {
            runCatching { wm.removeView(view) }
        }
    }

    private fun hideBubble() {
        val wm = windowManagerRef?.get()
            ?: (activeServiceRef?.get()?.getSystemService(Context.WINDOW_SERVICE) as? WindowManager)
        val view = bubbleViewRef?.get()
        bubbleViewRef = null
        bubbleParams = null
        if (wm != null && view != null) {
            runCatching { wm.removeView(view) }
        }
    }

    private fun dp(context: Context, value: Int): Int {
        return TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP,
            value.toFloat(),
            context.resources.displayMetrics,
        ).toInt()
    }
}
