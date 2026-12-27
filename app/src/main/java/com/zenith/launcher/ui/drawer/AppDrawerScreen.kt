package com.zenith.launcher.ui.drawer

import androidx.compose.ui.graphics.luminance

import android.graphics.Rect
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentSize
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
import androidx.compose.material.icons.automirrored.rounded.Chat
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Shop
import androidx.compose.material.icons.rounded.Sms
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.ViewCarousel
import androidx.compose.material.icons.rounded.WorkOutline
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zenith.launcher.data.SpotlightContact
import androidx.compose.ui.zIndex
import com.zenith.launcher.model.AppInfo
import com.zenith.launcher.model.GlassIconStyle
import com.zenith.launcher.model.QuickNote
import com.zenith.launcher.service.ActiveNotificationItem
import com.zenith.launcher.service.ZenithNotificationListenerService
import com.zenith.launcher.ui.LauncherUiState
import com.zenith.launcher.ui.components.AppIconView
import com.zenith.launcher.ui.components.LiquidGlassProminence
import com.zenith.launcher.ui.components.LiquidGlassSurface
import com.zenith.launcher.ui.components.ZenithMotionIconButton
import com.zenith.launcher.ui.components.reactiveGlassTouch
import com.zenith.launcher.ui.components.springPressScale
import com.zenith.launcher.ui.components.toAndroidRect
import com.zenith.launcher.util.FuzzyMatchResult
import com.zenith.launcher.util.FuzzyMatcher
import com.zenith.launcher.util.SpotlightSettingShortcut
import com.zenith.launcher.util.ZenithUxMath
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

private enum class DrawerProfileFilter(val label: String) {
    ALL("All"),
    PERSONAL("Personal"),
    WORK("Work"),
}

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
    onCallContact: (String) -> Unit = {},
    onSmsContact: (String) -> Unit = {},
    onWhatsAppContact: (String) -> Unit = {},
    onOpenQuickNotes: () -> Unit = {},
    onOpenSettingsSubmenu: (String) -> Unit = {},
    onOpenReplyAssistant: () -> Unit = {},
    onOpenNotification: (ActiveNotificationItem) -> Unit = {},
    canDraftReply: (ActiveNotificationItem) -> Boolean = { false },
    onDraftReply: (ActiveNotificationItem) -> Unit = {},
    onClearFocusMode: () -> Unit,
    onGeminiClick: () -> Unit = {},
    onVoiceSearchClick: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenAppSwitcher: () -> Unit,
    onDismiss: () -> Unit,
    onConsumeFocusSearch: () -> Unit = {},
    onSearchCompositionChange: (Boolean) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val listState = rememberLazyListState()
    val coroutineScope = rememberCoroutineScope()
    val focusRequester = remember { FocusRequester() }
    val focusManager = androidx.compose.ui.platform.LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val haptics = LocalHapticFeedback.current
    @Suppress("DEPRECATION")
    val clipboardManager = LocalClipboardManager.current
    val dismissThresholdPx = with(LocalDensity.current) { 72.dp.toPx() }
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f

    var scrubbingIndex by remember { mutableIntStateOf(-1) }
    var scrubbingLetter by remember { mutableStateOf<Char?>(null) }
    var headerDragY by remember { mutableFloatStateOf(0f) }
    var showNotifInbox by remember { mutableStateOf(false) }
    var profileFilter by remember { mutableStateOf(DrawerProfileFilter.ALL) }
    var searchHasFocus by remember { mutableStateOf(false) }

    val showProfileFilterRow = uiState.searchQuery.isBlank() &&
        uiState.hasWorkProfileApps &&
        uiState.settings.showWorkProfileApps

    val filteredDrawerResults = remember(uiState.drawerResults, profileFilter, showProfileFilterRow) {
        if (!showProfileFilterRow || profileFilter == DrawerProfileFilter.ALL) {
            uiState.drawerResults
        } else if (profileFilter == DrawerProfileFilter.WORK) {
            uiState.drawerResults.filter { it.app.isWorkProfile }
        } else {
            uiState.drawerResults.filterNot { it.app.isWorkProfile }
        }
    }

    val effectiveSections = remember(filteredDrawerResults, uiState.searchQuery) {
        if (uiState.searchQuery.isNotBlank()) {
            emptyList<Char>() to emptyMap<Char, Int>()
        } else {
            val map = linkedMapOf<Char, Int>()
            filteredDrawerResults.forEachIndexed { idx, m ->
                val sec = FuzzyMatcher.sectionForLabel(m.app.displayLabel)
                if (sec !in map) map[sec] = idx
            }
            map.keys.toList() to map
        }
    }

    val showNotifPill = uiState.searchQuery.isBlank() && uiState.activeNotifications.isNotEmpty()
    val showAssistantTile = uiState.searchQuery.isBlank()
    val showFocusBanner = uiState.searchQuery.isBlank() &&
        uiState.settings.activeFocusMode != com.zenith.launcher.model.FocusMode.STANDARD
    val showRecentsStrip = uiState.searchQuery.isBlank() &&
        uiState.settings.showRecentAppsInDrawer &&
        uiState.recentApps.isNotEmpty()
    val showSpotlightCard = uiState.spotlightAnswer != null
    val headerItemsOffset = (if (showNotifPill) 1 else 0) +
        (if (showAssistantTile) 1 else 0) +
        (if (showProfileFilterRow) 1 else 0) +
        (if (showFocusBanner) 1 else 0) +
        (if (showSpotlightCard) 1 else 0) +
        (if (showRecentsStrip) 1 else 0)

    LaunchedEffect(uiState.focusSearchOnDrawerOpen, uiState.activeOverlay) {
        if (uiState.activeOverlay == com.zenith.launcher.ui.ActiveOverlay.APP_DRAWER && uiState.focusSearchOnDrawerOpen) {
            kotlinx.coroutines.delay(16L)
            if (uiState.activeOverlay == com.zenith.launcher.ui.ActiveOverlay.APP_DRAWER) {
                runCatching { focusRequester.requestFocus() }
                keyboardController?.show()
            }
            onConsumeFocusSearch()
        } else if (uiState.activeOverlay != com.zenith.launcher.ui.ActiveOverlay.APP_DRAWER && searchHasFocus) {
            focusManager.clearFocus(force = true)
            keyboardController?.hide()
        }
    }

    androidx.compose.runtime.DisposableEffect(Unit) {
        onDispose {
            if (searchHasFocus) {
                focusManager.clearFocus(force = true)
                keyboardController?.hide()
            }
        }
    }

    val effectiveIconStyle = if (uiState.settings.liquidGlassEnabled) {
        uiState.settings.glassIconStyle
    } else {
        GlassIconStyle.STANDARD
    }

    val drawerScrimAlpha = com.zenith.launcher.ui.theme.ZenithTokens.scrimAlphaBrowse(
        isDark = isDark,
        hasBackdrop = hasWeatherBackdrop,
    )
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

                // Liquid Glass Universal Spotlight Search Bar + Gemini + Voice Mic + Settings
                key(uiState.activeOverlay) {
                    DrawerSearchBar(
                        query = uiState.searchQuery,
                        externalQueryRevision = uiState.searchQueryExternalRevision,
                        resultCount = filteredDrawerResults.size,
                        liquidGlassEnabled = uiState.settings.liquidGlassEnabled,
                        focusRequester = focusRequester,
                        onQueryChange = onSearchQueryChange,
                        onCompositionChange = onSearchCompositionChange,
                        onSearchFocusChanged = { searchHasFocus = it },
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
                }

                // App list + Universal Spotlight Results + Wave A-Z Scrubber
                Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    val hasAnySearchHit = filteredDrawerResults.isNotEmpty() ||
                        uiState.spotlightAnswer != null ||
                        uiState.spotlightContacts.isNotEmpty() ||
                        uiState.spotlightNotes.isNotEmpty() ||
                        uiState.spotlightSettings.isNotEmpty()

                    if (!hasAnySearchHit && uiState.searchQuery.isBlank()) {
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
                                end = if (effectiveSections.first.size > 3) 44.dp else 18.dp,
                                top = 4.dp,
                                bottom = 36.dp,
                            ),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                            modifier = Modifier.fillMaxSize(),
                        ) {
                            if (showNotifPill) {
                                item(key = "notif_inbox_pill") {
                                    val unreadCount = uiState.activeNotifications.size
                                    val badgeText = if (unreadCount > 99) "99+" else unreadCount.toString()
                                    LiquidGlassSurface(
                                        shape = com.zenith.launcher.ui.theme.ZenithShapes.Pill,
                                        prominence = LiquidGlassProminence.REGULAR,
                                        tint = MaterialTheme.colorScheme.primary,
                                        enabled = uiState.settings.liquidGlassEnabled,
                                        modifier = Modifier
                                            .animateItem()
                                            .fillMaxWidth()
                                            .padding(bottom = 10.dp)
                                            .heightIn(min = 40.dp)
                                            .clip(com.zenith.launcher.ui.theme.ZenithShapes.Pill)
                                            .reactiveGlassTouch(pressedScale = 0.97f, glowColor = MaterialTheme.colorScheme.primary)
                                            .clickable {
                                                keyboardController?.hide()
                                                if (!com.zenith.launcher.service.ZenithAccessibilityService.expandNotifications()) {
                                                    showNotifInbox = true
                                                }
                                            },
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 14.dp, vertical = 8.dp),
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
                                                    text = if (unreadCount == 1) "Unread notification" else "Unread notifications",
                                                    style = MaterialTheme.typography.labelLarge.copy(
                                                        fontSize = 13.sp,
                                                        lineHeight = 16.sp,
                                                    ),
                                                    color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.94f),
                                                )
                                                Spacer(modifier = Modifier.width(8.dp))
                                                Box(
                                                    contentAlignment = Alignment.Center,
                                                    modifier = Modifier
                                                        .height(16.dp)
                                                        .widthIn(min = 16.dp, max = 34.dp)
                                                        .clip(com.zenith.launcher.ui.theme.ZenithShapes.Pill)
                                                        .background(MaterialTheme.colorScheme.primaryContainer)
                                                        .padding(horizontal = 4.dp),
                                                ) {
                                                    Text(
                                                        text = badgeText,
                                                        style = MaterialTheme.typography.labelSmall.copy(
                                                            fontSize = 10.sp,
                                                            lineHeight = 12.sp,
                                                        ),
                                                        fontWeight = FontWeight.SemiBold,
                                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                                        maxLines = 1,
                                                    )
                                                }
                                            }
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Text(
                                                    text = "View",
                                                    style = MaterialTheme.typography.labelMedium,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = MaterialTheme.colorScheme.primary,
                                                )
                                                Icon(
                                                    imageVector = Icons.Rounded.ChevronRight,
                                                    contentDescription = null,
                                                    tint = MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier.size(17.dp),
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            // 1-tap "Polish / Draft from Screenshot or Text" shortcut tile
                            if (showAssistantTile) {
                                item(key = "polish_assistant_tile") {
                                    LiquidGlassSurface(
                                        shape = RoundedCornerShape(18.dp),
                                        prominence = LiquidGlassProminence.SUBTLE,
                                        enabled = uiState.settings.liquidGlassEnabled,
                                        modifier = Modifier
                                            .animateItem()
                                            .fillMaxWidth()
                                            .padding(bottom = 8.dp)
                                            .clip(RoundedCornerShape(18.dp))
                                            .reactiveGlassTouch(pressedScale = 0.97f, glowColor = MaterialTheme.colorScheme.primary)
                                            .clickable {
                                                keyboardController?.hide()
                                                onOpenReplyAssistant()
                                            },
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 14.dp, vertical = 9.dp),
                                        ) {
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Icon(
                                                    imageVector = Icons.Rounded.AutoFixHigh,
                                                    contentDescription = null,
                                                    tint = MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier.size(16.dp),
                                                )
                                                Spacer(modifier = Modifier.width(8.dp))
                                                Text(
                                                    text = "Polish / Draft Reply Assistant",
                                                    style = MaterialTheme.typography.labelLarge,
                                                    color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.90f),
                                                )
                                            }
                                            Text(
                                                text = "Open ›",
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.SemiBold,
                                                color = MaterialTheme.colorScheme.primary,
                                            )
                                        }
                                    }
                                }
                            }

                            // Personal / Work Profile switcher chips (shown automatically when Work Profile apps exist)
                            if (showProfileFilterRow) {
                                item(key = "work_profile_filter") {
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier
                                            .animateItem()
                                            .fillMaxWidth()
                                            .padding(bottom = 8.dp),
                                    ) {
                                        DrawerProfileFilter.entries.forEach { tab ->
                                            FilterChip(
                                                selected = profileFilter == tab,
                                                onClick = { profileFilter = tab },
                                                label = { Text(tab.label) },
                                                leadingIcon = if (tab == DrawerProfileFilter.WORK) {
                                                    {
                                                        Icon(
                                                            imageVector = Icons.Rounded.WorkOutline,
                                                            contentDescription = null,
                                                            modifier = Modifier.size(15.dp),
                                                        )
                                                    }
                                                } else null,
                                            )
                                        }
                                    }
                                }
                            }

                            if (showFocusBanner) {
                                item(key = "focus_banner") {
                                    LiquidGlassSurface(
                                        shape = RoundedCornerShape(18.dp),
                                        prominence = LiquidGlassProminence.SUBTLE,
                                        tint = MaterialTheme.colorScheme.primary,
                                        enabled = uiState.settings.liquidGlassEnabled,
                                        modifier = Modifier
                                            .animateItem()
                                            .fillMaxWidth()
                                            .padding(bottom = 10.dp)
                                            .clip(RoundedCornerShape(18.dp))
                                            .reactiveGlassTouch(pressedScale = 0.97f, glowColor = MaterialTheme.colorScheme.primary)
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
                                            clipboardManager.setText(AnnotatedString(uiState.spotlightAnswer.copyText))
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
                                        glassIconStyle = effectiveIconStyle,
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

                            // Universal Spotlight 2.0: Contacts Hits (1-tap Call / SMS / WhatsApp)
                            if (uiState.spotlightContacts.isNotEmpty()) {
                                item(key = "spotlight_contacts_hdr") {
                                    Text(
                                        text = "CONTACTS",
                                        style = MaterialTheme.typography.labelSmall,
                                        letterSpacing = 1.sp,
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.padding(start = 6.dp, top = 6.dp, bottom = 4.dp),
                                    )
                                }
                                items(
                                    items = uiState.spotlightContacts,
                                    key = { "contact_${it.id}" },
                                    contentType = { "spotlight_contact" },
                                ) { contact ->
                                    SpotlightContactRow(
                                        contact = contact,
                                        liquidGlassEnabled = uiState.settings.liquidGlassEnabled,
                                        onCall = {
                                            keyboardController?.hide()
                                            onCallContact(contact.phoneNumber)
                                        },
                                        onSms = {
                                            keyboardController?.hide()
                                            onSmsContact(contact.phoneNumber)
                                        },
                                        onWhatsApp = {
                                            keyboardController?.hide()
                                            onWhatsAppContact(contact.phoneNumber)
                                        },
                                    )
                                }
                            }

                            // Universal Spotlight 2.0: Quick Notes Hits
                            if (uiState.spotlightNotes.isNotEmpty()) {
                                item(key = "spotlight_notes_hdr") {
                                    Text(
                                        text = "QUICK NOTES",
                                        style = MaterialTheme.typography.labelSmall,
                                        letterSpacing = 1.sp,
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.padding(start = 6.dp, top = 8.dp, bottom = 4.dp),
                                    )
                                }
                                items(
                                    items = uiState.spotlightNotes,
                                    key = { "note_hit_${it.id}" },
                                    contentType = { "spotlight_note" },
                                ) { note ->
                                    SpotlightNoteRow(
                                        note = note,
                                        liquidGlassEnabled = uiState.settings.liquidGlassEnabled,
                                        onClick = {
                                            keyboardController?.hide()
                                            onOpenQuickNotes()
                                        },
                                    )
                                }
                            }

                            // Universal Spotlight 2.0: Settings Shortcuts
                            if (uiState.spotlightSettings.isNotEmpty()) {
                                item(key = "spotlight_settings_hdr") {
                                    Text(
                                        text = "SETTINGS SHORTCUTS",
                                        style = MaterialTheme.typography.labelSmall,
                                        letterSpacing = 1.sp,
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.padding(start = 6.dp, top = 8.dp, bottom = 4.dp),
                                    )
                                }
                                items(
                                    items = uiState.spotlightSettings,
                                    key = { "setting_hit_${it.submenuKey}" },
                                    contentType = { "spotlight_setting" },
                                ) { shortcut ->
                                    SpotlightSettingRow(
                                        shortcut = shortcut,
                                        liquidGlassEnabled = uiState.settings.liquidGlassEnabled,
                                        onClick = {
                                            keyboardController?.hide()
                                            onOpenSettingsSubmenu(shortcut.submenuKey)
                                        },
                                    )
                                }
                            }

                            // App Results
                            itemsIndexed(
                                items = filteredDrawerResults,
                                key = { _, result -> result.app.componentKey },
                                contentType = { _, _ -> "drawer_app" },
                            ) { index, match ->
                                val showSectionHeader = uiState.searchQuery.isBlank() &&
                                    (index == 0 || FuzzyMatcher.sectionForLabel(match.app.displayLabel) !=
                                        FuzzyMatcher.sectionForLabel(filteredDrawerResults[index - 1].app.displayLabel))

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
                                        isDark = isDark,
                                        glassIconStyle = effectiveIconStyle,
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

                            // Inline empty hint when query yielded zero local hits
                            if (uiState.searchQuery.isNotBlank() && !hasAnySearchHit) {
                                item(key = "no_local_matches") {
                                    EmptySearchState(
                                        query = uiState.searchQuery.trim(),
                                        isLoading = uiState.isLoadingApps,
                                        modifier = Modifier.fillMaxWidth(),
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

                        // Niagara-inspired Wave Alphabet Fast-Scroller (unified pointer handler, zero idle animations)
                        if (effectiveSections.first.size > 3) {
                            WaveAlphabetScroller(
                                sections = effectiveSections.first,
                                activeIndex = scrubbingIndex,
                                onSelectIndex = { idx ->
                                    if (idx != scrubbingIndex && idx in effectiveSections.first.indices) {
                                        scrubbingIndex = idx
                                        val letter = effectiveSections.first[idx]
                                        scrubbingLetter = letter
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        val targetIndex = effectiveSections.second[letter]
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
                                    .zIndex(4f)
                                    .padding(end = 6.dp, top = 4.dp, bottom = 8.dp),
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
                        LiquidGlassSurface(
                            shape = CircleShape,
                            prominence = LiquidGlassProminence.PROMINENT,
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
            liquidGlassEnabled = uiState.settings.liquidGlassEnabled,
            onOpen = onOpenNotification,
            onDismissItem = { key -> ZenithNotificationListenerService.dismissNotification(key) },
            onClearAll = { ZenithNotificationListenerService.clearAllNotifications() },
            onDismissSheet = { showNotifInbox = false },
            canDraftReply = canDraftReply,
            onDraftReply = onDraftReply,
        )
    }
}

@Composable
private fun SpotlightContactRow(
    contact: SpotlightContact,
    liquidGlassEnabled: Boolean,
    onCall: () -> Unit,
    onSms: () -> Unit,
    onWhatsApp: () -> Unit,
) {
    LiquidGlassSurface(
        shape = RoundedCornerShape(18.dp),
        prominence = LiquidGlassProminence.SUBTLE,
        enabled = liquidGlassEnabled,
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Person,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp),
                )
            }
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = contact.displayName,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = contact.phoneNumber,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )
            }
            ZenithMotionIconButton(onClick = onCall, modifier = Modifier.size(36.dp)) {
                Icon(
                    imageVector = Icons.Rounded.Call,
                    contentDescription = "Call ${contact.displayName}",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp),
                )
            }
            ZenithMotionIconButton(onClick = onSms, modifier = Modifier.size(36.dp)) {
                Icon(
                    imageVector = Icons.Rounded.Sms,
                    contentDescription = "Text ${contact.displayName}",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp),
                )
            }
            ZenithMotionIconButton(onClick = onWhatsApp, modifier = Modifier.size(36.dp)) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.Chat,
                    contentDescription = "WhatsApp ${contact.displayName}",
                    tint = Color(0xFF22C55E),
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}

@Composable
private fun SpotlightNoteRow(
    note: QuickNote,
    liquidGlassEnabled: Boolean,
    onClick: () -> Unit,
) {
    LiquidGlassSurface(
        shape = RoundedCornerShape(18.dp),
        prominence = LiquidGlassProminence.SUBTLE,
        enabled = liquidGlassEnabled,
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp)
            .clickable(onClick = onClick),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.EditNote,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(10.dp))
            Text(
                text = note.text,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun SpotlightSettingRow(
    shortcut: SpotlightSettingShortcut,
    liquidGlassEnabled: Boolean,
    onClick: () -> Unit,
) {
    LiquidGlassSurface(
        shape = RoundedCornerShape(18.dp),
        prominence = LiquidGlassProminence.SUBTLE,
        enabled = liquidGlassEnabled,
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp)
            .clickable(onClick = onClick),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.Tune,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = shortcut.title,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = shortcut.subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )
            }
            Text(
                text = "Open ›",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.primary,
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun RecentAppsSwitcherStrip(
    recentApps: List<AppInfo>,
    liquidGlassEnabled: Boolean,
    glassIconStyle: GlassIconStyle,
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
            LiquidGlassSurface(
                shape = RoundedCornerShape(999.dp),
                prominence = LiquidGlassProminence.SUBTLE,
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
                        contentDescription = "Open Recents",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(14.dp),
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(
                        text = "Recents",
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
                val interactionSource = remember(app.componentKey) { MutableInteractionSource() }
                val latestCoords = remember(app.componentKey) {
                    arrayOfNulls<androidx.compose.ui.layout.LayoutCoordinates>(1)
                }

                LiquidGlassSurface(
                    shape = RoundedCornerShape(18.dp),
                    prominence = LiquidGlassProminence.SUBTLE,
                    enabled = liquidGlassEnabled,
                    interactive = true,
                    interactionSource = interactionSource,
                    modifier = Modifier
                        .onGloballyPositioned { coords -> latestCoords[0] = coords }
                        .combinedClickable(
                            interactionSource = interactionSource,
                            indication = null,
                            onClick = { onAppClick(app, latestCoords[0]?.takeIf { it.isAttached }?.toAndroidRect()) },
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
                            glassStyle = GlassIconStyle.STANDARD, // Avoid glass-on-glass inside recent chip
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
    externalQueryRevision: Long,
    resultCount: Int,
    liquidGlassEnabled: Boolean,
    focusRequester: FocusRequester,
    onQueryChange: (String) -> Unit,
    onCompositionChange: (Boolean) -> Unit,
    onSearchFocusChanged: (Boolean) -> Unit,
    onSubmit: () -> Unit,
    onGeminiClick: () -> Unit = {},
    onVoiceSearchClick: () -> Unit,
    onOpenSettings: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val keyboardController = LocalSoftwareKeyboardController.current
    var textValue by remember {
        mutableStateOf(TextFieldValue(text = query, selection = TextRange(query.length)))
    }
    var appliedExternalRevision by remember { mutableLongStateOf(externalQueryRevision) }
    var compositionActive by remember { mutableStateOf(false) }

    LaunchedEffect(externalQueryRevision) {
        if (externalQueryRevision != appliedExternalRevision) {
            appliedExternalRevision = externalQueryRevision
            compositionActive = false
            textValue = TextFieldValue(text = query, selection = TextRange(query.length))
        }
    }

    LiquidGlassSurface(
        shape = RoundedCornerShape(999.dp),
        prominence = LiquidGlassProminence.REGULAR,
        enabled = liquidGlassEnabled,
        modifier = modifier.fillMaxWidth(),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
        ) {
            ZenithMotionIconButton(onClick = onBack) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Back to home",
                    tint = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.78f),
                    modifier = Modifier.size(20.dp),
                )
            }

            Box(
                contentAlignment = Alignment.CenterStart,
                modifier = Modifier
                    .weight(1f)
                    .clickable {
                        runCatching { focusRequester.requestFocus() }
                        keyboardController?.show()
                    },
            ) {
                if (textValue.text.isEmpty()) {
                    Text(
                        text = "Search $resultCount apps, contacts, math…",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.48f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                BasicTextField(
                    value = textValue,
                    onValueChange = { newValue ->
                        val previousText = textValue.text
                        textValue = newValue
                        val composing = newValue.composition != null
                        if (composing != compositionActive) {
                            compositionActive = composing
                            onCompositionChange(composing)
                        }
                        if (newValue.text != previousText) {
                            onQueryChange(newValue.text)
                        }
                    },
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyLarge.copy(
                        color = MaterialTheme.colorScheme.onBackground,
                    ),
                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                    keyboardActions = KeyboardActions(onGo = { onSubmit() }),
                    modifier = Modifier
                        .fillMaxWidth()
                        .focusRequester(focusRequester)
                        .onFocusChanged { onSearchFocusChanged(it.isFocused) }
                        .testTag("drawer_search_field")
                        .semantics { contentDescription = "Search apps" }
                        .padding(vertical = 10.dp),
                )
            }

            ZenithMotionIconButton(
                onClick = onGeminiClick,
                modifier = Modifier.semantics { contentDescription = "Open Gemini AI" },
            ) {
                com.zenith.launcher.ui.home.GeminiSparkleIcon(
                    modifier = Modifier.size(19.dp),
                )
            }

            ZenithMotionIconButton(onClick = onVoiceSearchClick) {
                Icon(
                    imageVector = Icons.Rounded.Mic,
                    contentDescription = "Voice search",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp),
                )
            }

            if (textValue.text.isNotEmpty()) {
                ZenithMotionIconButton(
                    onClick = {
                        textValue = TextFieldValue("")
                        if (compositionActive) {
                            compositionActive = false
                            onCompositionChange(false)
                        }
                        onQueryChange("")
                        runCatching { focusRequester.requestFocus() }
                        keyboardController?.show()
                    },
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Clear search",
                        tint = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.78f),
                        modifier = Modifier.size(20.dp),
                    )
                }
            } else {
                ZenithMotionIconButton(onClick = onOpenSettings) {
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
    isDark: Boolean,
    glassIconStyle: GlassIconStyle,
    labelFontSize: com.zenith.launcher.model.AppLabelFontSize,
    unreadCount: Int = 0,
    loadAppIcon: suspend (AppInfo) -> com.zenith.launcher.util.LoadedAppIcon?,
    onClick: (Rect?) -> Unit,
    onLongClick: () -> Unit,
) {
    val app = match.app
    val interactionSource = remember(app.componentKey) { MutableInteractionSource() }
    val latestCoords = remember(app.componentKey) {
        arrayOfNulls<androidx.compose.ui.layout.LayoutCoordinates>(1)
    }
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
            .heightIn(min = 56.dp)
            .onGloballyPositioned { coords -> latestCoords[0] = coords }
            .springPressScale(interactionSource, pressedScale = 0.97f)
            .clip(com.zenith.launcher.ui.theme.ZenithShapes.CardCompact)
            .combinedClickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = { onClick(latestCoords[0]?.takeIf { it.isAttached }?.toAndroidRect()) },
                onLongClick = onLongClick,
            )
            .padding(horizontal = 10.dp, vertical = 10.dp),
    ) {
        if (showIcon) {
            AppIconView(
                app = app,
                loadIcon = loadAppIcon,
                size = 34.dp,
                glassStyle = glassIconStyle,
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
                    shadow = if (isDark) {
                        Shadow(
                            color = Color.Black.copy(alpha = 0.60f),
                            offset = Offset(0f, 1.5f),
                            blurRadius = 5f,
                        )
                    } else {
                        Shadow.None
                    },
                ),
                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.98f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (app.isRenamed || app.isWorkProfile) {
                val sub = buildString {
                    if (app.isWorkProfile) append("Work Profile")
                    if (app.isWorkProfile && app.isRenamed) append(" · ")
                    if (app.isRenamed) append(app.originalLabel)
                }
                Text(
                    text = sub,
                    style = MaterialTheme.typography.labelSmall,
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
                    .height(16.dp)
                    .widthIn(min = 16.dp, max = 34.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(MaterialTheme.colorScheme.primaryContainer)
                    .padding(horizontal = 4.dp),
            ) {
                Text(
                    text = if (unreadCount > 99) "99+" else unreadCount.toString(),
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 10.sp,
                        lineHeight = 12.sp,
                    ),
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    maxLines = 1,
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
internal fun WaveAlphabetScroller(
    sections: List<Char>,
    activeIndex: Int,
    onSelectIndex: (Int) -> Unit,
    onRelease: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var activeFloatIndex by remember { mutableFloatStateOf(-1f) }
    val latestOnSelect by androidx.compose.runtime.rememberUpdatedState(onSelectIndex)
    val latestOnRelease by androidx.compose.runtime.rememberUpdatedState(onRelease)

    val config = androidx.compose.ui.platform.LocalConfiguration.current
    val density = androidx.compose.ui.platform.LocalDensity.current
    val waveMaxShiftPx = remember(config.screenWidthDp, density.density) {
        (config.screenWidthDp * density.density * 0.42f).coerceIn(180f, 520f)
    }

    BoxWithConstraints(
        contentAlignment = Alignment.CenterEnd,
        modifier = modifier
            .fillMaxHeight(0.92f)
            .width(38.dp)
            .pointerInput(sections) {
                fun select(y: Float) {
                    val index = (y / size.height.coerceAtLeast(1) * sections.size - 0.5f)
                        .coerceIn(0f, sections.lastIndex.toFloat())
                    activeFloatIndex = index
                    latestOnSelect(index.roundToInt())
                }
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    down.consume()
                    try {
                        select(down.position.y)
                        while (true) {
                            val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id }
                            if (change == null || !change.pressed) break
                            change.consume()
                            select(change.position.y)
                        }
                    } finally {
                        activeFloatIndex = -1f
                        latestOnRelease()
                    }
                }
            },
    ) {
        val availableHeightDp = maxHeight.value
        val compact = availableHeightDp < 360f
        val isScrubbing = activeFloatIndex >= 0f
        val displayStep = ZenithUxMath.niagaraDisplayStep(availableHeightDp, sections.size)
        val fade = spring<Float>(stiffness = Spring.StiffnessMediumLow)

        // Letters rest as calm dots while the keyboard compresses the rail. Both are always
        // composed in fixed slots and crossfade, so nothing jumps on touch, release or IME resize.
        val dotProgress by animateFloatAsState(
            targetValue = if (compact && !isScrubbing) 1f else 0f,
            animationSpec = fade,
            label = "railDots",
        )
        val restScale by animateFloatAsState(
            targetValue = ZenithUxMath.niagaraLetterFontSp(availableHeightDp, sections.size) / RAIL_LETTER_SP,
            animationSpec = fade,
            label = "railLetterSize",
        )

        Column(modifier = Modifier.fillMaxHeight().width(34.dp)) {
            sections.forEachIndexed { idx, letter ->
                val distance = if (isScrubbing) abs(idx - activeFloatIndex) else 99f
                val isActive = isScrubbing && idx == activeIndex
                val isLabelled = !compact || idx == 0 || idx == sections.lastIndex || idx % displayStep == 0
                val wave = if (isScrubbing) ZenithUxMath.prominentWaveFactor(distance) else 0f

                val waveScale by animateFloatAsState(
                    targetValue = if (isScrubbing) ZenithUxMath.prominentWaveScale(distance, isActive) else 1f,
                    animationSpec = spring(stiffness = Spring.StiffnessMedium),
                    label = "waveScale",
                )
                val waveShiftX = animateFloatAsState(
                    targetValue = if (isScrubbing) {
                        ZenithUxMath.prominentWaveShiftPx(distance, maxShiftPx = waveMaxShiftPx, isCenter = isActive)
                    } else {
                        0f
                    },
                    animationSpec = fade,
                    label = "waveShift",
                )
                val labelAlpha by animateFloatAsState(
                    targetValue = if (isLabelled || isActive) 1f else 0f,
                    animationSpec = fade,
                    label = "railLabel",
                )

                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                ) {
                    if (isLabelled) {
                        Box(
                            modifier = Modifier
                                .graphicsLayer { alpha = dotProgress }
                                .size(4.5.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.onBackground.copy(alpha = 0.36f)),
                        )
                    }
                    Text(
                        text = letter.toString(),
                        fontSize = RAIL_LETTER_SP.sp,
                        lineHeight = (RAIL_LETTER_SP + 1f).sp,
                        fontWeight = if (isActive) FontWeight.Bold else FontWeight.Medium,
                        color = if (isActive) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onBackground.copy(alpha = 0.48f + wave * 0.48f)
                        },
                        modifier = Modifier
                            .wrapContentSize(unbounded = true)
                            .graphicsLayer {
                                alpha = labelAlpha * (1f - dotProgress)
                                scaleX = waveScale * restScale
                                scaleY = waveScale * restScale
                                translationX = waveShiftX.value
                            },
                    )
                }
            }
        }
    }
}

private const val RAIL_LETTER_SP = 11.5f

@Composable
private fun EmptySearchState(
    query: String,
    isLoading: Boolean,
    modifier: Modifier = Modifier,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier.padding(24.dp),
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
                text = "Try initials (e.g. \"yt\"), math/tip/currency, or search below",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.52f),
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
    LiquidGlassSurface(
        shape = RoundedCornerShape(22.dp),
        prominence = LiquidGlassProminence.PROMINENT,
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
        LiquidGlassSurface(
            shape = RoundedCornerShape(18.dp),
            prominence = LiquidGlassProminence.SUBTLE,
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
                Icon(
                    imageVector = Icons.Rounded.Public,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp),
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

        LiquidGlassSurface(
            shape = RoundedCornerShape(18.dp),
            prominence = LiquidGlassProminence.SUBTLE,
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
                Icon(
                    imageVector = Icons.Rounded.Shop,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp),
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
