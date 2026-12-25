package com.zenith.launcher.assistant

import android.accessibilityservice.AccessibilityService
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.Color
import android.graphics.PixelFormat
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
 * Coordinates the opt-in Live Chat Accessibility reader + draggable SYSTEM_ALERT_WINDOW
 * floating bubble & compact Assistant Bottom Card.
 *
 * Privacy guarantees:
 * - Processes visible chat context purely in volatile RAM for the active request.
 * - Zero disk persistence or logging of other people's chat messages.
 * - Immediately tears down overlay when leaving an allow-listed app or focusing a password field.
 */
object ConversationAssistantCoordinator {

    private val mainHandler = Handler(Looper.getMainLooper())
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val debouncer = AssistantDebounceController(scope = scope, debounceMillis = 950L)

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
        // WhatsApp or Google Messages never kills the floating Reply Assistant bubble!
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

        val appRoot = findActiveAppRoot(service, pkg) ?: return
        val sourceEditable = ev.source?.takeIf { it.isEditable && (it.isFocused || it.isVisibleToUser) }
        val focusedInput = sourceEditable ?: findFocusedEditableNode(appRoot)
        if (focusedInput == null) {
            if (ev.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) {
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
        val draft = focusedInput.text?.toString().orEmpty()
        val effectiveDraft = if (draft == hintText) "" else draft
        currentDraftText = effectiveDraft
        currentContextMessages = extractRecentMessages(appRoot, focusedInput, settings.contextDepth)
        if (lastResult == null) {
            currentTone = settings.defaultTone
        }

        if (settings.floatingBubbleEnabled && canDrawOverlays(service)) {
            mainHandler.post { showOrUpdateBubble(service, hasIssues = lastResult?.hasGrammarIssues == true) }
        }

        if (settings.autoDetectGrammar || settings.contextAlignedPolish) {
            val capturedContext = currentContextMessages
            val capturedDraft = effectiveDraft
            val capturedTone = currentTone
            debouncer.submit {
                val res = getEngine(service).analyzeDraft(capturedContext, capturedDraft, capturedTone)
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
            if (win.type == android.view.accessibility.AccessibilityWindowInfo.TYPE_APPLICATION) {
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
        if (focused != null && focused.isEditable) return focused
        // Fallback DFS for first focused editable node, or visible composer field
        val stack = ArrayDeque<AccessibilityNodeInfo>()
        stack.add(root)
        var visited = 0
        var firstVisibleEditable: AccessibilityNodeInfo? = null
        while (stack.isNotEmpty() && visited < 150) {
            val node = stack.removeLast()
            visited++
            if (node.isEditable) {
                if (node.isFocused) return node
                if (firstVisibleEditable == null && node.isVisibleToUser && !node.isPassword) {
                    firstVisibleEditable = node
                }
            }
            val count = node.childCount.coerceAtMost(24)
            for (i in 0 until count) {
                node.getChild(i)?.let { stack.add(it) }
            }
        }
        return firstVisibleEditable
    }

    private fun extractRecentMessages(
        root: AccessibilityNodeInfo,
        inputNode: AccessibilityNodeInfo,
        maxCount: Int,
    ): List<ChatMessage> {
        val collected = mutableListOf<ChatMessage>()
        val screenWidth = runCatching {
            activeServiceRef?.get()?.resources?.displayMetrics?.widthPixels ?: 1080
        }.getOrDefault(1080)
        val rect = android.graphics.Rect()
        val stack = ArrayDeque<AccessibilityNodeInfo>()
        stack.add(root)
        var visited = 0
        while (stack.isNotEmpty() && visited < 180) {
            val node = stack.removeFirst()
            visited++
            if (node == inputNode || node.isPassword || node.isEditable) continue
            val text = node.text?.toString()?.trim().orEmpty()
            if (text.length in 2..400 && !isChromeNoise(text)) {
                node.getBoundsInScreen(rect)
                val centerX = (rect.left + rect.right) / 2
                val sender = when {
                    rect.width() <= 0 -> MessageSender.UNKNOWN
                    centerX > (screenWidth * 0.56f) -> MessageSender.SELF
                    centerX < (screenWidth * 0.44f) -> MessageSender.OTHER
                    else -> MessageSender.UNKNOWN
                }
                if (collected.lastOrNull()?.text != text) {
                    collected += ChatMessage(sender = sender, text = text)
                }
            }
            val childCount = node.childCount.coerceAtMost(24)
            for (i in 0 until childCount) {
                node.getChild(i)?.let { stack.add(it) }
            }
        }
        return collected.takeLast(maxCount.coerceIn(1, 10))
    }

    private fun isChromeNoise(text: String): Boolean {
        val lower = text.lowercase()
        return lower in setOf("send", "type a message", "message", "reply", "search", "delivered", "read", "today", "yesterday") ||
            text.matches(Regex("^\\d{1,2}:\\d{2}(\\s?[ap]m)?$", RegexOption.IGNORE_CASE))
    }

    private fun showOrUpdateBubble(service: AccessibilityService, hasIssues: Boolean) {
        if (bubbleViewRef?.get() != null) {
            updateBubbleIndicator(hasIssues)
            return
        }
        val wm = service.getSystemService(Context.WINDOW_SERVICE) as? WindowManager ?: return
        windowManagerRef = WeakReference(wm)
        val sizePx = dp(service, 46)
        val overlayType = WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY

        val params = WindowManager.LayoutParams(
            sizePx,
            sizePx,
            overlayType,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.END or Gravity.CENTER_VERTICAL
            x = dp(service, 10)
            y = dp(service, 40)
        }

        val bubble = object : TextView(service) {
            override fun performClick(): Boolean {
                super.performClick()
                toggleCard(service)
                return true
            }
        }.apply {
            text = "✦"
            textSize = 18f
            gravity = Gravity.CENTER
            setTextColor(Color.WHITE)
            background = createBubbleDrawable(hasIssues)
            elevation = dp(service, 8).toFloat()
            contentDescription = "Zenith Writing Assistant"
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
                    params.y = startY + dy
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

        runCatching {
            wm.addView(bubble, params)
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
            setColor(if (hasIssues) Color.parseColor("#E6D97706") else Color.parseColor("#E61D4ED8"))
            setStroke(3, if (hasIssues) Color.parseColor("#FDE68A") else Color.parseColor("#93C5FD"))
        }
    }

    private fun toggleCard(service: AccessibilityService) {
        if (cardViewRef?.get() != null) {
            hideCard()
            return
        }
        val existing = lastResult
        if (existing != null) {
            showCard(service, existing)
        } else {
            scope.launch {
                val res = getEngine(service).analyzeDraft(currentContextMessages, currentDraftText, currentTone)
                lastResult = res
                withContext(Dispatchers.Main) { showCard(service, res) }
            }
        }
    }

    private fun showCard(service: AccessibilityService, result: AssistantResult) {
        val wm = windowManagerRef?.get() ?: (service.getSystemService(Context.WINDOW_SERVICE) as? WindowManager) ?: return
        windowManagerRef = WeakReference(wm)
        hideCard()

        val overlayType = WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            overlayType,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.BOTTOM
            y = dp(service, 16)
        }

        val container = LinearLayout(service).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(service, 16), dp(service, 14), dp(service, 16), dp(service, 14))
            background = GradientDrawable().apply {
                cornerRadius = dp(service, 24).toFloat()
                setColor(Color.parseColor("#F00C1528"))
                setStroke(2, Color.parseColor("#5593C5FD"))
            }
        }

        val outer = LinearLayout(service).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(service, 14), 0, dp(service, 14), 0)
            addView(container)
        }

        cardViewRef = WeakReference(outer)
        renderCardContent(service, result)
        runCatching { wm.addView(outer, params) }
    }

    private fun renderCardContent(service: AccessibilityService, result: AssistantResult) {
        val outer = cardViewRef?.get() as? LinearLayout ?: return
        val container = outer.getChildAt(0) as? LinearLayout ?: return
        container.removeAllViews()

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
        val closeBtn = TextView(service).apply {
            text = "✕"
            setTextColor(Color.parseColor("#CBD5E1"))
            textSize = 16f
            setPadding(dp(service, 10), dp(service, 4), dp(service, 4), dp(service, 4))
            setOnClickListener { hideCard() }
        }
        header.addView(title)
        header.addView(closeBtn)
        container.addView(header)

        // Tone selector chips
        val toneScroll = HorizontalScrollView(service).apply {
            isHorizontalScrollBarEnabled = false
            setPadding(0, dp(service, 8), 0, dp(service, 8))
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
                    scope.launch {
                        val updated = getEngine(service).analyzeDraft(currentContextMessages, currentDraftText, tone)
                        lastResult = updated
                        withContext(Dispatchers.Main) { renderCardContent(service, updated) }
                    }
                }
            }
            toneRow.addView(chip)
        }
        toneScroll.addView(toneRow)
        container.addView(toneScroll)

        // Scrollable suggestions list
        val scroll = ScrollView(service).apply {
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT,
            )
        }
        val list = LinearLayout(service).apply { orientation = LinearLayout.VERTICAL }

        if (result.originalText.isNotBlank() && result.hasGrammarIssues) {
            list.addView(
                buildSuggestionBlock(
                    service = service,
                    heading = "GRAMMAR & SPELLING FIX",
                    body = result.grammarFixed,
                    accent = Color.parseColor("#F59E0B"),
                ),
            )
        }

        val suggestions = if (result.originalText.isNotBlank()) {
            result.polishedSuggestions
        } else {
            result.smartReplies
        }

        suggestions.take(3).forEachIndexed { idx, suggestion ->
            val heading = if (result.originalText.isNotBlank()) {
                "POLISHED (${currentTone.label.uppercase()}) #${idx + 1}"
            } else {
                "SMART REPLY #${idx + 1}"
            }
            list.addView(
                buildSuggestionBlock(
                    service = service,
                    heading = heading,
                    body = suggestion,
                    accent = Color.parseColor("#60A5FA"),
                ),
            )
        }

        scroll.addView(list)
        container.addView(scroll)
    }

    private fun buildSuggestionBlock(
        service: AccessibilityService,
        heading: String,
        body: String,
        accent: Int,
    ): View {
        val block = LinearLayout(service).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(service, 12), dp(service, 10), dp(service, 12), dp(service, 10))
            background = GradientDrawable().apply {
                cornerRadius = dp(service, 16).toFloat()
                setColor(Color.parseColor("#1AFFFFFF"))
                setStroke(1, Color.parseColor("#30FFFFFF"))
            }
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT,
            ).apply { bottomMargin = dp(service, 8) }
        }

        block.addView(
            TextView(service).apply {
                text = heading
                textSize = 10f
                setTextColor(accent)
            },
        )
        block.addView(
            TextView(service).apply {
                text = body
                textSize = 13.5f
                setTextColor(Color.WHITE)
                setPadding(0, dp(service, 4), 0, dp(service, 8))
            },
        )

        val actionRow = LinearLayout(service).apply { orientation = LinearLayout.HORIZONTAL }
        actionRow.addView(
            buildActionPill(service, "Replace Text", primary = true) {
                val replaced = replaceActiveInputText(body)
                if (!replaced) {
                    copyToClipboard(service, body)
                    Toast.makeText(service, "Copied to clipboard (paste into field)", Toast.LENGTH_SHORT).show()
                }
                hideCard()
            },
        )
        actionRow.addView(
            buildActionPill(service, "Copy", primary = false) {
                copyToClipboard(service, body)
                Toast.makeText(service, "Copied suggestion", Toast.LENGTH_SHORT).show()
                hideCard()
            },
        )
        block.addView(actionRow)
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
            setPadding(dp(context, 12), dp(context, 6), dp(context, 12), dp(context, 6))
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
        val candidate = activeInputNode?.takeIf { runCatching { it.refresh() }.getOrDefault(false) }
            ?: activeServiceRef?.get()?.let { svc ->
                findActiveAppRoot(svc, currentPackage)?.let { findFocusedEditableNode(it) }
            }
            ?: return false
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
