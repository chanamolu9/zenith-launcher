package com.zenith.launcher.ui.drawer

import android.graphics.Rect
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.ViewCarousel
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zenith.launcher.model.AppInfo
import com.zenith.launcher.service.ZenithNotificationListenerService
import com.zenith.launcher.ui.LauncherUiState
import com.zenith.launcher.ui.components.AppIconView
import com.zenith.launcher.ui.components.reactiveGlassTouch
import com.zenith.launcher.ui.components.springPressScale
import com.zenith.launcher.ui.components.toAndroidRect
import com.zenith.launcher.util.FuzzyMatchResult
import com.zenith.launcher.util.FuzzyMatcher
import com.zenith.launcher.util.ZenithUxMath
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.exp

@Composable
fun AppDrawerScreen(
    uiState: LauncherUiState,
    hasWeatherBackdrop: Boolean = false,
    loadAppIcon: suspend (AppInfo) -> com.zenith.launcher.util.LoadedAppIcon?,
    onSearchQueryChange: (String) -> Unit,
    onLaunchTopMatch: () -> Unit,
    onAppClick: (AppInfo, Rect?) -> Unit,
    onAppLongClick: (AppInfo) -> Unit,
    onWebSearch: (String) -> Unit,
    onPlayStoreSearch: (String) -> Unit,
    onCopySpotlightAnswer: (String) -> Unit,
    onClearFocusMode: () -> Unit,
    onGeminiClick: () -> Unit = {},
    onVoiceSearchClick: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenAppSwitcher: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val listState = rememberLazyListState()
    val coroutineScope = rememberCoroutineScope()
    val focusRequester = remember { FocusRequester() }
    val keyboardController = LocalSoftwareKeyboardController.current
    val haptics = LocalHapticFeedback.current
    val clipboardManager = androidx.compose.ui.platform.LocalClipboardManager.current
    val dismissThresholdPx = with(LocalDensity.current) { 72.dp.toPx() }

    var scrubbingIndex by remember { mutableIntStateOf(-1) }
    var scrubbingLetter by remember { mutableStateOf<Char?>(null) }
    var headerDragY by remember { mutableFloatStateOf(0f) }
    var showNotifInbox by remember { mutableStateOf(false) }

    val showNotifPill = uiState.searchQuery.isBlank() && uiState.activeNotifications.isNotEmpty()
    val showFocusBanner = uiState.searchQuery.isBlank() &&
        uiState.settings.activeFocusMode != com.zenith.launcher.model.FocusMode.STANDARD
    val showRecentsStrip = uiState.searchQuery.isBlank() &&
        uiState.settings.showRecentAppsInDrawer &&
        uiState.recentApps.isNotEmpty()
    val showSpotlightCard = uiState.spotlightAnswer != null
    val headerItemsOffset = (if (showNotifPill) 1 else 0) +
        (if (showFocusBanner) 1 else 0) +
        (if (showRecentsStrip) 1 else 0) +
        (if (showSpotlightCard) 1 else 0)

    LaunchedEffect(uiState.focusSearchOnDrawerOpen) {
        if (uiState.focusSearchOnDrawerOpen) {
            focusRequester.requestFocus()
            keyboardController?.show()
        }
    }

    val drawerScrimAlpha = if (hasWeatherBackdrop) 0.34f else 0.94f
    Surface(
        color = MaterialTheme.colorScheme.background.copy(alpha = drawerScrimAlpha),
        contentColor = MaterialTheme.colorScheme.onBackground,
        modifier = modifier.fillMaxSize(),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding(),
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Interactive pull-down handle to dismiss drawer smoothly
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .pointerInput(Unit) {
                            detectVerticalDragGestures(
                                onDragStart = { headerDragY = 0f },
                                onVerticalDrag = { _, dragAmount ->
                                    if (dragAmount > 0) headerDragY += dragAmount
                                },
                                onDragEnd = {
                                    if (headerDragY >= dismissThresholdPx) {
                                        keyboardController?.hide()
                                        onDismiss()
                                    }
                                    headerDragY = 0f
                                },
                                onDragCancel = { headerDragY = 0f },
                            )
                        }
                        .padding(top = 10.dp, bottom = 4.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .width(34.dp)
                            .height(3.5.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .background(MaterialTheme.colorScheme.onBackground.copy(alpha = 0.2f)),
                    )
                }

                // Clean Liquid Glass search bar + Gemini AI + Voice Mic + Settings button
                DrawerSearchBar(
                    query = uiState.searchQuery,
                    resultCount = uiState.drawerResults.size,
                    liquidGlassEnabled = uiState.settings.liquidGlassEnabled,
                    focusRequester = focusRequester,
                    onQueryChange = onSearchQueryChange,
                    onSubmit = onLaunchTopMatch,
                    onGeminiClick = {
                        keyboardController?.hide()
                        onGeminiClick()
                    },
                    onVoiceSearchClick = {
                        keyboardController?.hide()
                        onVoiceSearchClick()
                    },
                    onOpenSettings = {
                        keyboardController?.hide()
                        onOpenSettings()
                    },
                    onBack = {
                        keyboardController?.hide()
                        onDismiss()
                    },
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp),
                )

                // App list + Spotlight Instant Answer + Web/Play Store fallback + Wave A-Z Scrubber
                Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    val hasAnyContent = uiState.drawerResults.isNotEmpty() ||
                        uiState.spotlightAnswer != null ||
                        uiState.searchQuery.isNotBlank()

                    if (!hasAnyContent) {
                        EmptySearchState(
                            query = uiState.searchQuery,
                            isLoading = uiState.isLoadingApps,
                            modifier = Modifier.align(Alignment.Center),
                        )
                    } else {
                        LazyColumn(
                            state = listState,
                            contentPadding = PaddingValues(
                                start = 18.dp,
                                end = if (uiState.alphabetSections.isNotEmpty()) 44.dp else 18.dp,
                                top = 4.dp,
                                bottom = 36.dp,
                            ),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                            modifier = Modifier.fillMaxSize(),
                        ) {
                            if (showNotifPill) {
                                item(key = "notif_inbox_pill") {
                                    com.zenith.launcher.ui.components.LiquidGlassSurface(
                                        shape = RoundedCornerShape(16.dp),
                                        prominence = com.zenith.launcher.ui.components.LiquidGlassProminence.SUBTLE,
                                        tint = MaterialTheme.colorScheme.primary,
                                        enabled = uiState.settings.liquidGlassEnabled,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(bottom = 10.dp)
                                            .clip(RoundedCornerShape(16.dp))
                                            .reactiveGlassTouch(pressedScale = 0.97f, glowColor = MaterialTheme.colorScheme.primary)
                                            .clickable { showNotifInbox = true },
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 14.dp, vertical = 10.dp),
                                        ) {
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Icon(
                                                    imageVector = Icons.Rounded.NotificationsActive,
                                                    contentDescription = null,
                                                    tint = MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier.size(16.dp),
                                                )
                                                Spacer(modifier = Modifier.width(8.dp))
                                                Text(
                                                    text = "${uiState.activeNotifications.size} unread notification${if (uiState.activeNotifications.size == 1) "" else "s"}",
                                                    style = MaterialTheme.typography.labelLarge,
                                                    color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.94f),
                                                )
                                            }
                                            Text(
                                                text = "View ›",
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.SemiBold,
                                                color = MaterialTheme.colorScheme.primary,
                                            )
                                        }
                                    }
                                }
                            }

                            if (showFocusBanner) {
                                item(key = "focus_banner") {
                                    com.zenith.launcher.ui.components.LiquidGlassSurface(
                                        shape = RoundedCornerShape(16.dp),
                                        prominence = com.zenith.launcher.ui.components.LiquidGlassProminence.SUBTLE,
                                        tint = MaterialTheme.colorScheme.primary,
                                        enabled = uiState.settings.liquidGlassEnabled,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(bottom = 10.dp)
                                            .clickable(onClick = onClearFocusMode),
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 14.dp, vertical = 10.dp),
                                        ) {
                                            Text(
                                                text = "${uiState.settings.activeFocusMode.label} · ${uiState.focusHiddenCount} apps muted",
                                                style = MaterialTheme.typography.labelLarge,
                                                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.90f),
                                            )
                                            Text(
                                                text = "Turn Off",
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.SemiBold,
                                                color = MaterialTheme.colorScheme.primary,
                                            )
                                        }
                                    }
                                }
                            }

                            if (uiState.spotlightAnswer != null) {
                                item(key = "spotlight_answer") {
                                    SpotlightAnswerCard(
                                        answer = uiState.spotlightAnswer,
                                        liquidGlassEnabled = uiState.settings.liquidGlassEnabled,
                                        onClick = {
                                            clipboardManager.setText(
                                                androidx.compose.ui.text.AnnotatedString(uiState.spotlightAnswer.copyText)
                                            )
                                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            onCopySpotlightAnswer(uiState.spotlightAnswer.copyText)
                                        },
                                        modifier = Modifier.padding(bottom = 10.dp),
                                    )
                                }
                            }

                            if (showRecentsStrip) {
                                item(key = "recents_strip") {
                                    RecentAppsSwitcherStrip(
                                        recentApps = uiState.recentApps,
                                        liquidGlassEnabled = uiState.settings.liquidGlassEnabled,
                                        loadAppIcon = loadAppIcon,
                                        onAppClick = { app, bounds ->
                                            keyboardController?.hide()
                                            onAppClick(app, bounds)
                                        },
                                        onAppLongClick = { app ->
                                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                            keyboardController?.hide()
                                            onAppLongClick(app)
                                        },
                                        onOpenAppSwitcher = {
                                            keyboardController?.hide()
                                            onOpenAppSwitcher()
                                        },
                                        modifier = Modifier.padding(bottom = 14.dp),
                                    )
                                }
                            }

                            itemsIndexed(
                                items = uiState.drawerResults,
                                key = { _, result -> result.app.componentKey },
                            ) { index, match ->
                                val showSectionHeader = uiState.searchQuery.isBlank() &&
                                    (index == 0 || FuzzyMatcher.sectionForLabel(match.app.displayLabel) !=
                                        FuzzyMatcher.sectionForLabel(uiState.drawerResults[index - 1].app.displayLabel))

                                Column(
                                    modifier = Modifier.animateItem(
                                        placementSpec = spring(
                                            dampingRatio = Spring.DampingRatioNoBouncy,
                                            stiffness = Spring.StiffnessMediumLow,
                                        ),
                                    ),
                                ) {
                                    if (showSectionHeader) {
                                        Text(
                                            text = FuzzyMatcher.sectionForLabel(match.app.displayLabel).toString(),
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.88f),
                                            modifier = Modifier.padding(
                                                start = 10.dp,
                                                top = if (index == 0) 4.dp else 16.dp,
                                                bottom = 4.dp,
                                            ),
                                        )
                                    }

                                    DrawerAppRow(
                                        match = match,
                                        showIcon = uiState.settings.showDrawerIcons,
                                        liquidGlassEnabled = uiState.settings.liquidGlassEnabled,
                                        labelFontSize = uiState.settings.appLabelFontSize,
                                        unreadCount = uiState.unreadCounts[match.app.packageName] ?: 0,
                                        loadAppIcon = loadAppIcon,
                                        onClick = { bounds ->
                                            keyboardController?.hide()
                                            onAppClick(match.app, bounds)
                                        },
                                        onLongClick = {
                                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                            keyboardController?.hide()
                                            onAppLongClick(match.app)
                                        },
                                    )
                                }
                            }

                            // Universal Spotlight fallback actions: Search Web & Search Play Store
                            if (uiState.searchQuery.isNotBlank()) {
                                item(key = "spotlight_web_actions") {
                                    SpotlightFallbackActions(
                                        query = uiState.searchQuery.trim(),
                                        liquidGlassEnabled = uiState.settings.liquidGlassEnabled,
                                        onWebSearch = {
                                            keyboardController?.hide()
                                            onWebSearch(uiState.searchQuery.trim())
                                        },
                                        onPlayStoreSearch = {
                                            keyboardController?.hide()
                                            onPlayStoreSearch(uiState.searchQuery.trim())
                                        },
                                        modifier = Modifier.padding(top = 12.dp),
                                    )
                                }
                            }
                        }

                        // Niagara-inspired Wave Alphabet Fast-Scroller
                        if (uiState.alphabetSections.size > 3) {
                            WaveAlphabetScroller(
                                sections = uiState.alphabetSections,
                                activeIndex = scrubbingIndex,
                                onSelectIndex = { idx ->
                                    if (idx != scrubbingIndex) {
                                        scrubbingIndex = idx
                                        val letter = uiState.alphabetSections[idx]
                                        scrubbingLetter = letter
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        val targetIndex = uiState.sectionStartIndex[letter]
                                        if (targetIndex != null) {
                                            coroutineScope.launch {
                                                listState.scrollToItem(targetIndex + headerItemsOffset)
                                            }
                                        }
                                    }
                                },
                                onRelease = {
                                    scrubbingIndex = -1
                                    scrubbingLetter = null
                                },
                                modifier = Modifier
                                    .align(Alignment.CenterEnd)
                                    .padding(end = 6.dp, top = 8.dp, bottom = 16.dp),
                            )
                        }
                    }

                    // Floating letter preview bubble with Liquid Glass specular pop
                    androidx.compose.animation.AnimatedVisibility(
                        visible = scrubbingLetter != null,
                        enter = fadeIn(spring(stiffness = Spring.StiffnessMedium)) +
                            scaleIn(initialScale = 0.78f, animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy)),
                        exit = fadeOut() + scaleOut(targetScale = 0.8f),
                        modifier = Modifier.align(Alignment.Center),
                    ) {
                        com.zenith.launcher.ui.components.LiquidGlassSurface(
                            shape = CircleShape,
                            prominence = com.zenith.launcher.ui.components.LiquidGlassProminence.PROMINENT,
                            tint = MaterialTheme.colorScheme.primary,
                            enabled = uiState.settings.liquidGlassEnabled,
                            modifier = Modifier.size(80.dp),
                        ) {
                            Text(
                                text = scrubbingLetter?.toString().orEmpty(),
                                fontSize = 32.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onBackground,
                            )
                        }
                    }
                }
            }
        }
    }

    if (showNotifInbox) {
        NotificationInboxSheet(
            notifications = uiState.activeNotifications,
            onOpen = { item -> ZenithNotificationListenerService.openNotification(item.key) },
            onDismissItem = { key -> ZenithNotificationListenerService.dismissNotification(key) },
            onClearAll = { ZenithNotificationListenerService.clearAllNotifications() },
            onDismissSheet = { showNotifInbox = false },
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun RecentAppsSwitcherStrip(
    recentApps: List<AppInfo>,
    liquidGlassEnabled: Boolean,
    loadAppIcon: suspend (AppInfo) -> com.zenith.launcher.util.LoadedAppIcon?,
    onAppClick: (AppInfo, Rect?) -> Unit,
    onAppLongClick: (AppInfo) -> Unit,
    onOpenAppSwitcher: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 4.dp),
        ) {
            Text(
                text = "Recent",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.54f),
            )
            val switcherInteraction = remember { MutableInteractionSource() }
            com.zenith.launcher.ui.components.LiquidGlassSurface(
                shape = RoundedCornerShape(999.dp),
                prominence = com.zenith.launcher.ui.components.LiquidGlassProminence.SUBTLE,
                tint = MaterialTheme.colorScheme.primary,
                enabled = liquidGlassEnabled,
                interactive = true,
                interactionSource = switcherInteraction,
                modifier = Modifier.clickable(
                    interactionSource = switcherInteraction,
                    indication = null,
                    onClick = onOpenAppSwitcher,
                ),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ViewCarousel,
                        contentDescription = "Open App Switcher",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(14.dp),
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(
                        text = "App Switcher",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.90f),
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(horizontal = 4.dp),
        ) {
            items(recentApps, key = { "recent_${it.componentKey}" }) { app ->
                val interactionSource = remember { MutableInteractionSource() }
                var bounds by remember { mutableStateOf<Rect?>(null) }

                com.zenith.launcher.ui.components.LiquidGlassSurface(
                    shape = RoundedCornerShape(16.dp),
                    prominence = com.zenith.launcher.ui.components.LiquidGlassProminence.SUBTLE,
                    enabled = liquidGlassEnabled,
                    interactive = true,
                    interactionSource = interactionSource,
                    modifier = Modifier
                        .onGloballyPositioned { coords -> bounds = coords.toAndroidRect() }
                        .combinedClickable(
                            interactionSource = interactionSource,
                            indication = null,
                            onClick = { onAppClick(app, bounds) },
                            onLongClick = { onAppLongClick(app) },
                        ),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 11.dp, vertical = 8.dp),
                    ) {
                        AppIconView(
                            app = app,
                            loadIcon = loadAppIcon,
                            size = 22.dp,
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = app.displayLabel,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.90f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DrawerSearchBar(
    query: String,
    resultCount: Int,
    liquidGlassEnabled: Boolean,
    focusRequester: FocusRequester,
    onQueryChange: (String) -> Unit,
    onSubmit: () -> Unit,
    onGeminiClick: () -> Unit = {},
    onVoiceSearchClick: () -> Unit,
    onOpenSettings: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    com.zenith.launcher.ui.components.LiquidGlassSurface(
        shape = RoundedCornerShape(999.dp),
        prominence = com.zenith.launcher.ui.components.LiquidGlassProminence.REGULAR,
        enabled = liquidGlassEnabled,
        modifier = modifier.fillMaxWidth(),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
        ) {
            IconButton(onClick = onBack) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Back to home",
                    tint = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.78f),
                    modifier = Modifier.size(20.dp),
                )
            }

            Box(
                contentAlignment = Alignment.CenterStart,
                modifier = Modifier.weight(1f),
            ) {
                if (query.isEmpty()) {
                    Text(
                        text = "Search $resultCount apps, math, units…",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.48f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                BasicTextField(
                    value = query,
                    onValueChange = onQueryChange,
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyLarge.copy(
                        color = MaterialTheme.colorScheme.onBackground,
                    ),
                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                    keyboardActions = KeyboardActions(onGo = { onSubmit() }),
                    modifier = Modifier
                        .fillMaxWidth()
                        .focusRequester(focusRequester),
                )
            }

            // Gemini AI shortcut right before Google Voice Mic
            IconButton(onClick = onGeminiClick) {
                com.zenith.launcher.ui.home.GeminiSparkleIcon(
                    modifier = Modifier.size(19.dp),
                )
            }

            IconButton(onClick = onVoiceSearchClick) {
                Icon(
                    imageVector = Icons.Rounded.Mic,
                    contentDescription = "Voice search",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp),
                )
            }

            if (query.isNotEmpty()) {
                IconButton(onClick = { onQueryChange("") }) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Clear search",
                        tint = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.78f),
                        modifier = Modifier.size(20.dp),
                    )
                }
            } else {
                IconButton(onClick = onOpenSettings) {
                    Icon(
                        imageVector = Icons.Rounded.Settings,
                        contentDescription = "Launcher settings",
                        tint = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.65f),
                        modifier = Modifier.size(19.dp),
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun DrawerAppRow(
    match: FuzzyMatchResult,
    showIcon: Boolean,
    liquidGlassEnabled: Boolean,
    labelFontSize: com.zenith.launcher.model.AppLabelFontSize,
    unreadCount: Int = 0,
    loadAppIcon: suspend (AppInfo) -> com.zenith.launcher.util.LoadedAppIcon?,
    onClick: (Rect?) -> Unit,
    onLongClick: () -> Unit,
) {
    val app = match.app
    val interactionSource = remember { MutableInteractionSource() }
    var itemBounds by remember { mutableStateOf<Rect?>(null) }
    val highlightColor = MaterialTheme.colorScheme.primary

    val annotatedLabel = remember(app.displayLabel, match.matchedIndices, highlightColor) {
        if (match.matchedIndices.isEmpty()) {
            buildAnnotatedString { append(app.displayLabel) }
        } else {
            val matchedSet = match.matchedIndices.toSet()
            buildAnnotatedString {
                app.displayLabel.forEachIndexed { idx, ch ->
                    if (idx in matchedSet) {
                        withStyle(
                            SpanStyle(
                                color = highlightColor,
                                fontWeight = FontWeight.SemiBold,
                            ),
                        ) {
                            append(ch)
                        }
                    } else {
                        append(ch)
                    }
                }
            }
        }
    }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .onGloballyPositioned { coords -> itemBounds = coords.toAndroidRect() }
            .springPressScale(interactionSource, pressedScale = 0.97f)
            .clip(RoundedCornerShape(16.dp))
            .combinedClickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = { onClick(itemBounds) },
                onLongClick = onLongClick,
            )
            .padding(horizontal = 10.dp, vertical = 9.dp),
    ) {
        if (showIcon) {
            AppIconView(
                app = app,
                loadIcon = loadAppIcon,
                size = 34.dp,
                glassStyle = if (liquidGlassEnabled) {
                    com.zenith.launcher.model.GlassIconStyle.CRYSTAL_LENS
                } else {
                    com.zenith.launcher.model.GlassIconStyle.STANDARD
                },
            )
            Spacer(modifier = Modifier.width(14.dp))
        }

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = annotatedLabel,
                style = MaterialTheme.typography.bodyLarge.copy(
                    fontSize = labelFontSize.drawerSp.sp,
                    lineHeight = (labelFontSize.drawerSp + labelFontSize.lineHeightExtraSp + 2f).sp,
                    fontWeight = FontWeight.Medium,
                    shadow = androidx.compose.ui.graphics.Shadow(
                        color = androidx.compose.ui.graphics.Color.Black.copy(alpha = 0.60f),
                        offset = androidx.compose.ui.geometry.Offset(0f, 1.5f),
                        blurRadius = 5f,
                    ),
                ),
                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.98f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (app.isRenamed) {
                Text(
                    text = app.originalLabel,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.62f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        if (unreadCount > 0) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .padding(end = 8.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.22f))
                    .padding(horizontal = 7.dp, vertical = 2.dp),
            ) {
                Text(
                    text = unreadCount.toString(),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }

        if (app.isFavorite) {
            Icon(
                imageVector = Icons.Rounded.PushPin,
                contentDescription = "Pinned on home",
                tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.72f),
                modifier = Modifier.size(14.dp),
            )
        }
    }
}

@Composable
private fun WaveAlphabetScroller(
    sections: List<Char>,
    activeIndex: Int,
    onSelectIndex: (Int) -> Unit,
    onRelease: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var heightPx by remember { mutableIntStateOf(1) }

    fun indexForY(y: Float): Int {
        val fraction = (y / heightPx.coerceAtLeast(1)).coerceIn(0f, 0.9999f)
        return (fraction * sections.size).toInt().coerceIn(0, sections.lastIndex)
    }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceEvenly,
        modifier = modifier
            .fillMaxHeight(0.80f)
            .width(30.dp)
            .onSizeChanged { heightPx = it.height }
            .pointerInput(sections) {
                detectTapGestures(
                    onPress = { offset ->
                        onSelectIndex(indexForY(offset.y))
                        tryAwaitRelease()
                        onRelease()
                    },
                )
            }
            .pointerInput(sections) {
                detectVerticalDragGestures(
                    onDragStart = { offset -> onSelectIndex(indexForY(offset.y)) },
                    onVerticalDrag = { change, _ ->
                        change.consume()
                        onSelectIndex(indexForY(change.position.y))
                    },
                    onDragEnd = onRelease,
                    onDragCancel = onRelease,
                )
            }
            .padding(vertical = 6.dp),
    ) {
        sections.forEachIndexed { idx, letter ->
            val distance = if (activeIndex >= 0) abs(idx - activeIndex).toFloat() else 99f
            val isActive = idx == activeIndex
            // Prominent Niagara-style wave: keep active letter centered & bold while sweeping
            // neighboring letters dramatically further outward so the wave silhouette pops!
            val targetScale = if (activeIndex >= 0) ZenithUxMath.prominentWaveScale(distance, isActive) else 1f
            val targetShiftX = if (activeIndex >= 0) ZenithUxMath.prominentWaveShiftPx(distance, maxShiftPx = 112f, isCenter = isActive) else 0f
            val wave = if (activeIndex >= 0) ZenithUxMath.prominentWaveFactor(distance) else 0f

            val animatedScale by animateFloatAsState(
                targetValue = targetScale,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessMedium,
                ),
                label = "waveScale_$idx",
            )
            val animatedShiftX by animateFloatAsState(
                targetValue = targetShiftX,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessMedium,
                ),
                label = "waveShift_$idx",
            )

            Text(
                text = letter.toString(),
                fontSize = 11.5.sp,
                fontWeight = if (isActive) FontWeight.Bold else FontWeight.Medium,
                color = if (isActive) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onBackground.copy(alpha = 0.48f + wave * 0.48f)
                },
                modifier = Modifier.graphicsLayer {
                    scaleX = animatedScale
                    scaleY = animatedScale
                    translationX = animatedShiftX
                },
            )
        }
    }
}

@Composable
private fun EmptySearchState(
    query: String,
    isLoading: Boolean,
    modifier: Modifier = Modifier,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier.padding(32.dp),
    ) {
        Text(
            text = when {
                isLoading -> "Loading apps…"
                query.isNotBlank() -> "No matches for \"$query\""
                else -> "No visible apps"
            },
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.78f),
        )
        if (!isLoading && query.isNotBlank()) {
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Try initials (e.g. \"yt\") or check Hidden Apps in Settings",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.48f),
            )
        }
    }
}

@Composable
private fun SpotlightAnswerCard(
    answer: com.zenith.launcher.util.SpotlightAnswer,
    liquidGlassEnabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interactionSource = remember { MutableInteractionSource() }
    com.zenith.launcher.ui.components.LiquidGlassSurface(
        shape = RoundedCornerShape(22.dp),
        prominence = com.zenith.launcher.ui.components.LiquidGlassProminence.PROMINENT,
        tint = MaterialTheme.colorScheme.primary,
        enabled = liquidGlassEnabled,
        interactive = true,
        interactionSource = interactionSource,
        modifier = modifier
            .fillMaxWidth()
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick,
            ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 14.dp),
        ) {
            Text(
                text = answer.title.uppercase(),
                style = MaterialTheme.typography.labelSmall,
                letterSpacing = 1.sp,
                color = MaterialTheme.colorScheme.primary,
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = answer.value,
                style = MaterialTheme.typography.headlineMedium.copy(
                    fontWeight = FontWeight.SemiBold,
                ),
                color = MaterialTheme.colorScheme.onBackground,
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = answer.subtitle,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.65f),
            )
        }
    }
}

@Composable
private fun SpotlightFallbackActions(
    query: String,
    liquidGlassEnabled: Boolean,
    onWebSearch: () -> Unit,
    onPlayStoreSearch: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val webInteraction = remember { MutableInteractionSource() }
    val storeInteraction = remember { MutableInteractionSource() }

    Column(
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = modifier.fillMaxWidth(),
    ) {
        com.zenith.launcher.ui.components.LiquidGlassSurface(
            shape = RoundedCornerShape(18.dp),
            prominence = com.zenith.launcher.ui.components.LiquidGlassProminence.SUBTLE,
            enabled = liquidGlassEnabled,
            interactive = true,
            interactionSource = webInteraction,
            modifier = Modifier
                .fillMaxWidth()
                .clickable(
                    interactionSource = webInteraction,
                    indication = null,
                    onClick = onWebSearch,
                ),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 12.dp),
            ) {
                Text(
                    text = "🌐",
                    fontSize = 16.sp,
                )
                Spacer(modifier = Modifier.width(12.dp))
                Text(
                    text = "Search web for \"$query\"",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.90f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        com.zenith.launcher.ui.components.LiquidGlassSurface(
            shape = RoundedCornerShape(18.dp),
            prominence = com.zenith.launcher.ui.components.LiquidGlassProminence.SUBTLE,
            enabled = liquidGlassEnabled,
            interactive = true,
            interactionSource = storeInteraction,
            modifier = Modifier
                .fillMaxWidth()
                .clickable(
                    interactionSource = storeInteraction,
                    indication = null,
                    onClick = onPlayStoreSearch,
                ),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 12.dp),
            ) {
                Text(
                    text = "▶",
                    fontSize = 14.sp,
                    color = MaterialTheme.colorScheme.primary,
                )
                Spacer(modifier = Modifier.width(12.dp))
                Text(
                    text = "Search Play Store for \"$query\"",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.90f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
