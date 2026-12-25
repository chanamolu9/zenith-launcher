package com.zenith.launcher.ui

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.zenith.launcher.data.AppRepository
import com.zenith.launcher.data.DeviceStatusMonitor
import com.zenith.launcher.data.LauncherBackupCodec
import com.zenith.launcher.data.SettingsRepository
import com.zenith.launcher.data.WeatherRepository
import com.zenith.launcher.model.AppInfo
import com.zenith.launcher.model.AppLabelFontSize
import com.zenith.launcher.model.ClockStyle
import com.zenith.launcher.model.DeviceStatus
import com.zenith.launcher.model.FocusMode
import com.zenith.launcher.model.GestureAction
import com.zenith.launcher.model.GlassIconStyle
import com.zenith.launcher.model.HomeAlignment
import com.zenith.launcher.model.HomeGridItem
import com.zenith.launcher.model.HomeLayoutMode
import com.zenith.launcher.model.LauncherSettings
import com.zenith.launcher.model.ResolvedFolder
import com.zenith.launcher.model.ThemeMode
import com.zenith.launcher.model.WeatherBackdropMode
import com.zenith.launcher.model.WeatherState
import com.zenith.launcher.service.ActiveNotificationItem
import com.zenith.launcher.service.MediaPlaybackState
import com.zenith.launcher.service.NotificationPreview
import com.zenith.launcher.service.ZenithAccessibilityService
import com.zenith.launcher.service.ZenithNotificationListenerService
import com.zenith.launcher.util.AppCategorizer
import com.zenith.launcher.util.FuzzyMatchResult
import com.zenith.launcher.util.LauncherStateProjector
import com.zenith.launcher.util.SpotlightAnswer
import com.zenith.launcher.util.SpotlightEngine
import com.zenith.launcher.util.SuggestedFolder
import com.zenith.launcher.util.VoiceCommand
import com.zenith.launcher.util.VoiceCommandRouter
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class ActiveOverlay {
    HOME,
    APP_DRAWER,
    CONTROL_CENTER,
    APP_SWITCHER,
    SETTINGS,
    QUICK_NOTES,
}

@Immutable
data class LauncherUiState(
    val settings: LauncherSettings = LauncherSettings(),
    val deviceStatus: DeviceStatus = DeviceStatus(),
    val weatherState: WeatherState = WeatherState(),
    val favoriteApps: List<AppInfo> = emptyList(),
    val recentApps: List<AppInfo> = emptyList(),
    val frequentApps: List<AppInfo> = emptyList(),
    val visibleApps: List<AppInfo> = emptyList(),
    val hiddenApps: List<AppInfo> = emptyList(),
    val renamedApps: List<AppInfo> = emptyList(),
    val folders: List<ResolvedFolder> = emptyList(),
    val homePageItems: List<HomeGridItem> = emptyList(),
    val secondaryPages: List<List<HomeGridItem>> = emptyList(),
    val suggestedFolders: List<SuggestedFolder> = emptyList(),
    val drawerResults: List<FuzzyMatchResult> = emptyList(),
    val spotlightAnswer: SpotlightAnswer? = null,
    val alphabetSections: List<Char> = emptyList(),
    val sectionStartIndex: Map<Char, Int> = emptyMap(),
    val focusHiddenCount: Int = 0,
    val unreadCounts: Map<String, Int> = emptyMap(),
    val notificationPreviews: Map<String, NotificationPreview> = emptyMap(),
    val activeNotifications: List<ActiveNotificationItem> = emptyList(),
    val nowPlaying: MediaPlaybackState? = null,
    val isNotificationAccessGranted: Boolean = false,
    val contactBirthdays: List<com.zenith.launcher.util.ContactBirthday> = emptyList(),
    val todaysBirthdays: List<com.zenith.launcher.util.ContactBirthday> = emptyList(),
    val hasContactsPermission: Boolean = false,
    val hasSmsPermission: Boolean = false,
    val canScheduleExactAlarms: Boolean = true,
    val selectedBirthdayForWish: com.zenith.launcher.util.ContactBirthday? = null,
    val showOwnerBirthdayCelebration: Boolean = false,
    val searchQuery: String = "",
    val activeOverlay: ActiveOverlay = ActiveOverlay.HOME,
    val showWeatherSheet: Boolean = false,
    val showChargingPreview: Boolean = false,
    val focusSearchOnDrawerOpen: Boolean = false,
    val selectedAppForSheet: AppInfo? = null,
    val renameDialogApp: AppInfo? = null,
    val openFolder: ResolvedFolder? = null,
    val folderPickerApp: AppInfo? = null,
    val editingFolder: ResolvedFolder? = null,
    val createFolderSeedApp: AppInfo? = null,
    val showCreateFolderDialog: Boolean = false,
    val isLoadingApps: Boolean = true,
)

sealed interface LauncherEffect {
    data class ShowMessage(val message: String) : LauncherEffect
    data object PromptAccessibilityService : LauncherEffect
}

class LauncherViewModel(
    private val appRepository: AppRepository,
    private val settingsRepository: SettingsRepository,
    private val weatherRepository: WeatherRepository,
    private val birthdayRepository: com.zenith.launcher.data.BirthdayRepository,
    private val appUpdateRepository: com.zenith.launcher.data.AppUpdateRepository,
    deviceStatusMonitor: DeviceStatusMonitor,
) : ViewModel() {

    private val rawApps = MutableStateFlow<List<AppInfo>>(emptyList())
    private val isLoadingApps = MutableStateFlow(true)
    private val searchQuery = MutableStateFlow("")
    private val activeOverlay = MutableStateFlow(ActiveOverlay.HOME)
    private val showWeatherSheet = MutableStateFlow(false)
    private val showChargingPreview = MutableStateFlow(false)
    private val focusSearchOnDrawerOpen = MutableStateFlow(false)
    private val selectedAppForSheet = MutableStateFlow<AppInfo?>(null)
    private val renameDialogApp = MutableStateFlow<AppInfo?>(null)
    private val openFolderId = MutableStateFlow<String?>(null)
    private val folderPickerApp = MutableStateFlow<AppInfo?>(null)
    private val editingFolderId = MutableStateFlow<String?>(null)
    private val createFolderState = MutableStateFlow<Pair<Boolean, AppInfo?>>(false to null)

    private val contactBirthdaysFlow = MutableStateFlow<List<com.zenith.launcher.util.ContactBirthday>>(emptyList())
    private val hasContactsPermissionFlow = MutableStateFlow(birthdayRepository.hasContactsPermission())
    private val hasSmsPermissionFlow = MutableStateFlow(birthdayRepository.hasSmsPermission())
    private val canScheduleExactAlarmsFlow = MutableStateFlow(birthdayRepository.canScheduleExactAlarms())
    private val selectedBirthdayForWishFlow = MutableStateFlow<com.zenith.launcher.util.ContactBirthday?>(null)
    private val showOwnerBirthdayCelebrationFlow = MutableStateFlow(false)

    val updateStatus: StateFlow<com.zenith.launcher.data.AppUpdateStatus> = appUpdateRepository.status
    private val _showUpdateDialog = MutableStateFlow(false)
    val showUpdateDialog: StateFlow<Boolean> = _showUpdateDialog
    private val _dismissedUpdateVersion = MutableStateFlow("")
    val dismissedUpdateVersion: StateFlow<String> = _dismissedUpdateVersion

    private val _effects = MutableSharedFlow<LauncherEffect>(extraBufferCapacity = 8)
    val effects: SharedFlow<LauncherEffect> = _effects.asSharedFlow()

    private val folderDialogState = combine(
        openFolderId,
        folderPickerApp,
        editingFolderId,
        createFolderState,
        showWeatherSheet,
    ) { openId, pickerApp, editId, createState, weatherSheet ->
        FolderDialogSnapshot(openId, pickerApp, editId, createState.first, createState.second, weatherSheet)
    }

    private val navState = combine(
        activeOverlay,
        focusSearchOnDrawerOpen,
        selectedAppForSheet,
        renameDialogApp,
        isLoadingApps,
    ) { overlay, focusSearch, sheetApp, renameApp, loading ->
        NavSnapshot(overlay, focusSearch, sheetApp, renameApp, loading)
    }

    private val liveSignalsState = combine(
        ZenithNotificationListenerService.unreadCounts,
        ZenithNotificationListenerService.latestPreviews,
        ZenithNotificationListenerService.activeNotificationsList,
        ZenithNotificationListenerService.nowPlaying,
        ZenithNotificationListenerService.isConnected,
    ) { counts, previews, activeList, media, connected ->
        LiveSignalsSnapshot(counts, previews, activeList, media, connected)
    }

    // Memoized projection flow: battery %, time ticks, and incoming notifications NEVER
    // trigger an expensive full-app re-sort or folder rebuild!
    private val projectedFlow = combine(
        rawApps,
        settingsRepository.settingsFlow,
        searchQuery,
    ) { apps, settings, query ->
        Triple(settings, query, LauncherStateProjector.project(apps, settings, query))
    }

    private val birthdayPermsFlow = combine(
        hasContactsPermissionFlow,
        hasSmsPermissionFlow,
        canScheduleExactAlarmsFlow,
    ) { contacts, sms, exact -> Triple(contacts, sms, exact) }

    private val birthdayState = combine(
        contactBirthdaysFlow,
        birthdayPermsFlow,
        selectedBirthdayForWishFlow,
        showOwnerBirthdayCelebrationFlow,
    ) { contacts, (hasContacts, hasSms, exactAlarms), selectedWish, showCelebration ->
        BirthdaySnapshot(contacts, hasContacts, hasSms, exactAlarms, selectedWish, showCelebration)
    }

    private val envState = combine(
        deviceStatusMonitor.observeStatus(),
        weatherRepository.weatherState,
        folderDialogState,
        liveSignalsState,
        combine(birthdayState, showChargingPreview) { birthdays, chargingPreview -> birthdays to chargingPreview },
    ) { status, weather, folderDlg, signals, (birthdays, chargingPreview) ->
        EnvSnapshot(status, weather, folderDlg, signals, birthdays, chargingPreview)
    }

    val uiState: StateFlow<LauncherUiState> = combine(
        projectedFlow,
        envState,
        navState,
    ) { (settings, query, projected), env, nav ->
        val spotlight = SpotlightEngine.evaluate(query)
        val folderDlg = env.folderDlg

        val refreshedSheetApp = nav.selectedAppForSheet?.let { current ->
            projected.enrichedAllApps.firstOrNull { it.componentKey == current.componentKey }
        }
        val refreshedRenameApp = nav.renameDialogApp?.let { current ->
            projected.enrichedAllApps.firstOrNull { it.componentKey == current.componentKey }
        }
        val refreshedPickerApp = folderDlg.folderPickerApp?.let { current ->
            projected.enrichedAllApps.firstOrNull { it.componentKey == current.componentKey }
        }
        val resolvedOpenFolder = folderDlg.openFolderId?.let { id ->
            projected.folders.firstOrNull { it.id == id }
        }
        val resolvedEditingFolder = folderDlg.editingFolderId?.let { id ->
            projected.folders.firstOrNull { it.id == id }
        }

        val enrichedBirthdays = env.birthdays.contacts.map { c ->
            val customPair = com.zenith.launcher.data.BirthdayRepository.parseHourMinute(
                settings.contactBirthdayWishTimes[c.contactId]
            )
            val customMsg = settings.contactBirthdayMessages[c.contactId]?.takeIf { it.isNotBlank() }
            val sentYear = maxOf(c.lastSentYear, settings.birthdayWishSentYears[c.contactId] ?: 0)
            c.copy(
                customWishHour = customPair?.first,
                customWishMinute = customPair?.second,
                customWishMessage = customMsg,
                lastSentYear = sentYear,
            )
        }
        val refreshedSelectedBirthday = env.birthdays.selectedForWish?.let { selected ->
            enrichedBirthdays.firstOrNull { it.contactId == selected.contactId } ?: selected
        }

        LauncherUiState(
            settings = settings,
            deviceStatus = env.status,
            weatherState = env.weather,
            favoriteApps = projected.favoriteApps,
            recentApps = projected.recentApps,
            frequentApps = projected.frequentApps,
            visibleApps = projected.visibleApps,
            hiddenApps = projected.hiddenApps,
            renamedApps = projected.renamedApps,
            folders = projected.folders,
            homePageItems = projected.homePageItems,
            secondaryPages = projected.secondaryPages,
            suggestedFolders = projected.suggestedFolders,
            drawerResults = projected.drawerResults,
            spotlightAnswer = spotlight,
            alphabetSections = projected.alphabetSections,
            sectionStartIndex = projected.sectionStartIndex,
            focusHiddenCount = projected.focusHiddenCount,
            unreadCounts = if (settings.showNotificationDots) env.signals.unreadCounts else emptyMap(),
            notificationPreviews = if (settings.showNotificationPreviews) env.signals.previews else emptyMap(),
            activeNotifications = env.signals.activeList,
            nowPlaying = if (settings.showNowPlayingPill) env.signals.nowPlaying else null,
            isNotificationAccessGranted = env.signals.isConnected,
            contactBirthdays = enrichedBirthdays,
            todaysBirthdays = if (settings.contactBirthdaysEnabled) {
                enrichedBirthdays.filter { it.isToday }
            } else {
                emptyList()
            },
            hasContactsPermission = env.birthdays.hasContactsPermission,
            hasSmsPermission = env.birthdays.hasSmsPermission,
            canScheduleExactAlarms = env.birthdays.canScheduleExactAlarms,
            selectedBirthdayForWish = refreshedSelectedBirthday,
            showOwnerBirthdayCelebration = env.birthdays.showOwnerCelebration,
            searchQuery = query,
            activeOverlay = nav.activeOverlay,
            showWeatherSheet = folderDlg.showWeatherSheet,
            showChargingPreview = env.showChargingPreview,
            focusSearchOnDrawerOpen = nav.focusSearchOnDrawerOpen,
            selectedAppForSheet = refreshedSheetApp,
            renameDialogApp = refreshedRenameApp,
            openFolder = resolvedOpenFolder,
            folderPickerApp = refreshedPickerApp,
            editingFolder = resolvedEditingFolder,
            createFolderSeedApp = folderDlg.createFolderSeedApp,
            showCreateFolderDialog = folderDlg.showCreateFolderDialog,
            isLoadingApps = nav.isLoadingApps,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = LauncherUiState(),
    )

    init {
        viewModelScope.launch {
            appRepository.packageChangesFlow().collect {
                refreshApps()
            }
        }
        viewModelScope.launch {
            com.zenith.launcher.service.BirthdayReminderManager.smsStatusEvents.collect { event ->
                if (event.success) {
                    settingsRepository.markBirthdayWishSentYear(event.contactId, event.year)
                    val prefix = if (event.autoSent) "Auto-sent" else "Sent"
                    _effects.tryEmit(
                        LauncherEffect.ShowMessage("\uD83C\uDF82 $prefix Birthday SMS to ${event.contactName}!")
                    )
                } else {
                    settingsRepository.clearBirthdayWishSentYear(event.contactId)
                    _effects.tryEmit(
                        LauncherEffect.ShowMessage("SMS couldn't be sent to ${event.contactName} — tap to retry")
                    )
                }
            }
        }
        refreshWeather(force = false)
        refreshBirthdays()
    }

    fun refreshWeather(force: Boolean = false) {
        viewModelScope.launch {
            weatherRepository.refreshWeather(force = force)
        }
    }

    fun openWeatherSheet() {
        showWeatherSheet.value = true
        refreshWeather(force = false)
    }

    fun closeWeatherSheet() {
        showWeatherSheet.value = false
    }

    fun openChargingPreview() {
        showChargingPreview.value = true
    }

    fun closeChargingPreview() {
        showChargingPreview.value = false
    }

    fun refreshApps() {
        viewModelScope.launch {
            val loaded = appRepository.loadInstalledApps()
            rawApps.value = loaded
            isLoadingApps.value = false
            // Pre-warm icons for Home + initial App Pages in background so horizontal swipes render on Frame 0
            launch(kotlinx.coroutines.Dispatchers.IO) {
                loaded.take(56).forEach { app ->
                    appRepository.loadAppIcon(app)
                }
            }
        }
    }

    suspend fun loadAppIcon(app: AppInfo): com.zenith.launcher.util.LoadedAppIcon? =
        appRepository.loadAppIcon(app)

    suspend fun loadAppShortcuts(app: AppInfo): List<AppRepository.AppShortcutItem> =
        appRepository.loadAppShortcuts(app)

    fun launchAppShortcut(shortcut: AppRepository.AppShortcutItem) {
        if (appRepository.launchAppShortcut(shortcut)) {
            openHome()
        } else {
            _effects.tryEmit(LauncherEffect.ShowMessage("Unable to open shortcut"))
        }
    }

    fun openHome() {
        activeOverlay.value = ActiveOverlay.HOME
        showWeatherSheet.value = false
        searchQuery.value = ""
        focusSearchOnDrawerOpen.value = false
        selectedAppForSheet.value = null
    }

    fun openDrawer(focusSearch: Boolean? = null) {
        val shouldFocus = focusSearch ?: uiState.value.settings.autoOpenKeyboardInDrawer
        showWeatherSheet.value = false
        searchQuery.value = ""
        focusSearchOnDrawerOpen.value = shouldFocus
        activeOverlay.value = ActiveOverlay.APP_DRAWER
    }

    fun openSettings() {
        selectedAppForSheet.value = null
        showWeatherSheet.value = false
        activeOverlay.value = ActiveOverlay.SETTINGS
    }

    fun openQuickNotes() {
        selectedAppForSheet.value = null
        showWeatherSheet.value = false
        activeOverlay.value = ActiveOverlay.QUICK_NOTES
    }

    fun openControlCenter() {
        selectedAppForSheet.value = null
        showWeatherSheet.value = false
        activeOverlay.value = ActiveOverlay.CONTROL_CENTER
    }

    fun openAppSwitcherOverlay() {
        selectedAppForSheet.value = null
        showWeatherSheet.value = false
        activeOverlay.value = ActiveOverlay.APP_SWITCHER
    }

    fun openSystemRecentsFallback() {
        if (!ZenithAccessibilityService.openRecents()) {
            _effects.tryEmit(LauncherEffect.PromptAccessibilityService)
        }
    }

    fun launchPackage(packageName: String) {
        if (appRepository.launchPackage(packageName)) {
            openHome()
        }
    }

    fun dismissNotification(key: String) {
        ZenithNotificationListenerService.dismissNotification(key)
    }

    fun clearAllNotifications() {
        ZenithNotificationListenerService.clearAllNotifications()
    }

    fun removeRecentApp(componentKey: String) {
        viewModelScope.launch {
            settingsRepository.removeRecentApp(componentKey)
        }
    }

    fun clearRecentApps() {
        viewModelScope.launch {
            settingsRepository.clearRecentApps()
            _effects.tryEmit(LauncherEffect.ShowMessage("Cleared recent apps"))
        }
    }

    fun onSearchQueryChange(newQuery: String) {
        searchQuery.value = newQuery
        val state = uiState.value
        if (state.settings.autoLaunchSingleResult &&
            newQuery.trim().length >= 2 &&
            SpotlightEngine.evaluate(newQuery) == null
        ) {
            val projected = LauncherStateProjector.project(rawApps.value, state.settings, newQuery)
            if (projected.drawerResults.size == 1) {
                launchApp(projected.drawerResults.first().app)
            }
        }
    }

    fun launchTopSearchMatch() {
        val top = uiState.value.drawerResults.firstOrNull()?.app
        if (top != null) {
            launchApp(top)
        } else {
            val q = uiState.value.searchQuery.trim()
            if (q.isNotEmpty() && uiState.value.spotlightAnswer == null) {
                openWebSearch(q)
            }
        }
    }

    fun openWebSearch(query: String) {
        appRepository.openWebSearch(query)
        openHome()
    }

    fun openPlayStoreSearch(query: String) {
        appRepository.openPlayStoreSearch(query)
        openHome()
    }

    fun handleVoiceSpeechResult(spokenText: String) {
        val cleaned = spokenText.trim()
        if (cleaned.isEmpty()) return
        when (val cmd = VoiceCommandRouter.route(cleaned, uiState.value.visibleApps)) {
            is VoiceCommand.OpenApp -> launchApp(cmd.app)
            is VoiceCommand.PlayMusic -> {
                appRepository.playMusicQuery(cmd.query)
                openHome()
            }
            is VoiceCommand.PlayVideo -> {
                appRepository.openVideoSearch(cmd.query)
                openHome()
            }
            is VoiceCommand.OpenMaps -> {
                appRepository.openMapsQuery(cmd.query, navigate = cmd.navigate)
                openHome()
            }
            is VoiceCommand.WebSearch -> openWebSearch(cmd.query)
            is VoiceCommand.PopulateSearch -> {
                openDrawer(focusSearch = false)
                searchQuery.value = cmd.query
            }
        }
    }

    fun openVoiceAssistantFallback() {
        appRepository.openVoiceAssistantFallback()
    }

    fun openGeminiAssistant() {
        appRepository.openGeminiAssistant()
    }

    fun openPowerMenuNow() {
        if (!ZenithAccessibilityService.openPowerDialog()) {
            _effects.tryEmit(LauncherEffect.PromptAccessibilityService)
        }
    }

    fun showToastMessage(message: String) {
        _effects.tryEmit(LauncherEffect.ShowMessage(message))
    }

    fun launchApp(
        app: AppInfo,
        sourceBounds: android.graphics.Rect? = null,
        hostView: android.view.View? = null,
    ) {
        val launched = appRepository.launchApp(app, sourceBounds, hostView)
        if (launched) {
            viewModelScope.launch {
                settingsRepository.recordAppLaunch(app.componentKey)
            }
            openHome()
        } else {
            _effects.tryEmit(LauncherEffect.ShowMessage("Unable to open ${app.displayLabel}"))
        }
    }

    fun openMediaApp() {
        val pkg = uiState.value.nowPlaying?.packageName ?: return
        appRepository.launchPackage(pkg)
    }

    fun mediaTogglePlayPause() = ZenithNotificationListenerService.togglePlayPause()
    fun mediaSkipNext() = ZenithNotificationListenerService.skipNext()
    fun mediaSkipPrevious() = ZenithNotificationListenerService.skipPrevious()

    fun showAppActions(app: AppInfo) {
        selectedAppForSheet.value = app
    }

    fun dismissAppActions() {
        selectedAppForSheet.value = null
    }

    fun openRenameDialog(app: AppInfo) {
        selectedAppForSheet.value = null
        renameDialogApp.value = app
    }

    fun dismissRenameDialog() {
        renameDialogApp.value = null
    }

    fun toggleFavorite(app: AppInfo) {
        viewModelScope.launch {
            settingsRepository.toggleFavorite(app.componentKey)
        }
    }

    fun moveFavoriteUp(app: AppInfo) {
        viewModelScope.launch {
            settingsRepository.moveFavorite(app.componentKey, -1)
        }
    }

    fun moveFavoriteDown(app: AppInfo) {
        viewModelScope.launch {
            settingsRepository.moveFavorite(app.componentKey, +1)
        }
    }

    fun hideApp(app: AppInfo) {
        selectedAppForSheet.value = null
        viewModelScope.launch {
            settingsRepository.hideApp(app.componentKey)
            _effects.tryEmit(LauncherEffect.ShowMessage("Hidden ${app.displayLabel}"))
        }
    }

    fun unhideApp(app: AppInfo) {
        viewModelScope.launch {
            settingsRepository.unhideApp(app.componentKey)
        }
    }

    fun renameApp(app: AppInfo, newName: String?) {
        renameDialogApp.value = null
        viewModelScope.launch {
            settingsRepository.renameApp(app.componentKey, newName)
        }
    }

    fun openAppInfo(app: AppInfo) {
        selectedAppForSheet.value = null
        appRepository.openAppInfo(app.packageName)
    }

    fun uninstallApp(app: AppInfo) {
        selectedAppForSheet.value = null
        appRepository.uninstallApp(app.packageName)
    }

    fun openClock() = appRepository.openClockApp()
    fun openCalendar() = appRepository.openCalendarApp()
    fun openDefaultLauncherSettings() = appRepository.openDefaultLauncherSettings()
    fun openAccessibilitySettings() = appRepository.openAccessibilitySettings()
    fun openNotificationListenerSettings() = appRepository.openNotificationListenerSettings()
    fun openPrivacyPolicy() = appRepository.openPrivacyPolicy()

    fun requestAccessibilityDisclosure() {
        if (ZenithAccessibilityService.isRunning) {
            openAccessibilitySettings()
        } else {
            _effects.tryEmit(LauncherEffect.PromptAccessibilityService)
        }
    }

    fun triggerGesture(action: GestureAction) {
        when (action) {
            GestureAction.APP_DRAWER -> openDrawer(focusSearch = uiState.value.settings.autoOpenKeyboardInDrawer)
            GestureAction.SEARCH -> openDrawer(focusSearch = true)
            GestureAction.CONTROL_CENTER -> {
                if (uiState.value.settings.controlCenterEnabled) {
                    openControlCenter()
                } else if (!ZenithAccessibilityService.expandNotifications()) {
                    _effects.tryEmit(LauncherEffect.PromptAccessibilityService)
                }
            }
            GestureAction.APP_SWITCHER -> {
                if (uiState.value.settings.customAppSwitcherEnabled) {
                    openAppSwitcherOverlay()
                } else if (!ZenithAccessibilityService.openRecents()) {
                    _effects.tryEmit(LauncherEffect.PromptAccessibilityService)
                }
            }
            GestureAction.QUICK_NOTES -> openQuickNotes()
            GestureAction.FOCUS_MODE -> cycleFocusMode()
            GestureAction.SETTINGS -> openSettings()
            GestureAction.CAMERA -> appRepository.openCameraApp()
            GestureAction.DIAL -> appRepository.openDialerApp()
            GestureAction.LOCK_SCREEN -> {
                if (!ZenithAccessibilityService.lockScreen()) {
                    _effects.tryEmit(LauncherEffect.PromptAccessibilityService)
                }
            }
            GestureAction.NOTIFICATIONS -> {
                if (!ZenithAccessibilityService.expandNotifications()) {
                    _effects.tryEmit(LauncherEffect.PromptAccessibilityService)
                }
            }
            GestureAction.NONE -> Unit
        }
    }

    fun cycleFocusMode() {
        val entries = FocusMode.entries
        val currentIdx = entries.indexOf(uiState.value.settings.activeFocusMode)
        val next = entries[(currentIdx + 1) % entries.size]
        setActiveFocusMode(next)
        _effects.tryEmit(LauncherEffect.ShowMessage("Focus Mode: ${next.label}"))
    }

    // Quick Notes
    fun addQuickNote(text: String) = viewModelScope.launch { settingsRepository.addQuickNote(text) }
    fun toggleQuickNote(id: String) = viewModelScope.launch { settingsRepository.toggleQuickNote(id) }
    fun deleteQuickNote(id: String) = viewModelScope.launch { settingsRepository.deleteQuickNote(id) }
    fun clearCompletedNotes() = viewModelScope.launch { settingsRepository.clearCompletedNotes() }

    // Folders & Pro Drag-and-Drop
    fun openFolder(folder: ResolvedFolder) {
        openFolderId.value = folder.id
    }

    fun closeFolder() {
        openFolderId.value = null
    }

    fun openFolderPickerForApp(app: AppInfo) {
        selectedAppForSheet.value = null
        folderPickerApp.value = app
    }

    fun dismissFolderPicker() {
        folderPickerApp.value = null
    }

    fun openCreateFolderDialog(seedApp: AppInfo? = null) {
        selectedAppForSheet.value = null
        folderPickerApp.value = null
        createFolderState.value = true to seedApp
    }

    fun dismissCreateFolderDialog() {
        createFolderState.value = false to null
    }

    fun openEditFolderApps(folder: ResolvedFolder) {
        editingFolderId.value = folder.id
    }

    fun dismissEditFolderApps() {
        editingFolderId.value = null
    }

    fun createFolder(name: String, appKeys: List<String>, onHomePage: Boolean = true) {
        createFolderState.value = false to null
        viewModelScope.launch {
            settingsRepository.createFolder(name, appKeys, onHomePage)
            _effects.tryEmit(LauncherEffect.ShowMessage("Created folder \"$name\""))
        }
    }

    fun groupTwoAppsIntoFolder(draggedApp: AppInfo, targetApp: AppInfo, onHomePage: Boolean) {
        val suggestedName = AppCategorizer.suggestNameForPair(targetApp, draggedApp)
        viewModelScope.launch {
            val newId = settingsRepository.createFolder(
                name = suggestedName,
                appKeys = listOf(targetApp.componentKey, draggedApp.componentKey),
                onHomePage = onHomePage,
            )
            if (newId != null) {
                openFolderId.value = newId
                _effects.tryEmit(LauncherEffect.ShowMessage("Grouped into \"$suggestedName\""))
            }
        }
    }

    fun moveAppToFolder(app: AppInfo, folder: ResolvedFolder) {
        folderPickerApp.value = null
        selectedAppForSheet.value = null
        viewModelScope.launch {
            settingsRepository.moveAppToFolder(app.componentKey, folder.id)
            _effects.tryEmit(LauncherEffect.ShowMessage("Moved ${app.displayLabel} to ${folder.name}"))
        }
    }

    fun removeAppFromFolder(app: AppInfo) {
        folderPickerApp.value = null
        selectedAppForSheet.value = null
        viewModelScope.launch {
            settingsRepository.removeAppFromFolders(app.componentKey)
            _effects.tryEmit(LauncherEffect.ShowMessage("Removed ${app.displayLabel} from folder"))
        }
    }

    fun updateFolderApps(folderId: String, appKeys: List<String>) {
        editingFolderId.value = null
        viewModelScope.launch {
            settingsRepository.updateFolderApps(folderId, appKeys)
        }
    }

    fun renameFolder(folderId: String, newName: String) {
        viewModelScope.launch {
            settingsRepository.renameFolder(folderId, newName)
        }
    }

    fun setFolderOnHomePage(folderId: String, onHomePage: Boolean) {
        viewModelScope.launch {
            settingsRepository.setFolderOnHomePage(folderId, onHomePage)
        }
    }

    fun deleteFolder(folder: ResolvedFolder) {
        if (openFolderId.value == folder.id) openFolderId.value = null
        if (editingFolderId.value == folder.id) editingFolderId.value = null
        viewModelScope.launch {
            settingsRepository.deleteFolder(folder.id)
            _effects.tryEmit(LauncherEffect.ShowMessage("Ungrouped \"${folder.name}\""))
        }
    }

    fun reorderHomePageItems(orderedStableKeys: List<String>) {
        viewModelScope.launch {
            settingsRepository.setHomeOrderKeys(orderedStableKeys)
        }
    }

    fun reorderSecondaryPageItems(pageIndex: Int, orderedPageStableKeys: List<String>) {
        val pages = uiState.value.secondaryPages
        if (pageIndex !in pages.indices) return
        val combined = mutableListOf<String>()
        pages.forEachIndexed { idx, items ->
            if (idx == pageIndex) {
                combined += orderedPageStableKeys
            } else {
                combined += items.map { it.stableKey }
            }
        }
        viewModelScope.launch {
            settingsRepository.setSecondaryOrderKeys(combined)
        }
    }

    /**
     * Moves a dragged app or folder across pages (Main Home <-> Secondary App Pages,
     * or between adjacent Secondary Pages) and returns the destination page index.
     */
    fun transferItemAcrossPages(
        item: HomeGridItem,
        fromPageIndex: Int,
        direction: Int,
    ): Int {
        val targetPage = fromPageIndex + direction
        val totalPages = 1 + uiState.value.secondaryPages.size
        if (targetPage !in 0 until totalPages) return fromPageIndex

        viewModelScope.launch {
            when {
                // Main Home (0) -> Secondary Page 1
                fromPageIndex == 0 && targetPage >= 1 -> {
                    when (item) {
                        is HomeGridItem.App -> {
                            settingsRepository.setFavorite(item.app.componentKey, pinned = false)
                            val existingSecondary = uiState.value.secondaryPages.flatten().map { it.stableKey }
                            settingsRepository.setSecondaryOrderKeys(listOf(item.stableKey) + existingSecondary)
                            _effects.tryEmit(LauncherEffect.ShowMessage("Moved ${item.app.displayLabel} to App Pages"))
                        }
                        is HomeGridItem.Folder -> {
                            settingsRepository.setFolderOnHomePage(item.folder.id, onHomePage = false)
                            val existingSecondary = uiState.value.secondaryPages.flatten().map { it.stableKey }
                            settingsRepository.setSecondaryOrderKeys(listOf(item.stableKey) + existingSecondary)
                            _effects.tryEmit(LauncherEffect.ShowMessage("Moved \"${item.folder.name}\" to App Pages"))
                        }
                    }
                }
                // Secondary Page (1) -> Main Home (0)
                fromPageIndex == 1 && targetPage == 0 -> {
                    when (item) {
                        is HomeGridItem.App -> {
                            settingsRepository.setFavorite(item.app.componentKey, pinned = true)
                            val existingHome = uiState.value.homePageItems.map { it.stableKey }
                            settingsRepository.setHomeOrderKeys(existingHome + item.stableKey)
                            _effects.tryEmit(LauncherEffect.ShowMessage("Pinned ${item.app.displayLabel} to Main Home"))
                        }
                        is HomeGridItem.Folder -> {
                            settingsRepository.setFolderOnHomePage(item.folder.id, onHomePage = true)
                            val existingHome = uiState.value.homePageItems.map { it.stableKey }
                            settingsRepository.setHomeOrderKeys(existingHome + item.stableKey)
                            _effects.tryEmit(LauncherEffect.ShowMessage("Moved \"${item.folder.name}\" to Main Home"))
                        }
                    }
                }
                // Between Secondary Pages (e.g. Page 2 <-> Page 3)
                fromPageIndex >= 1 && targetPage >= 1 -> {
                    val pages = uiState.value.secondaryPages
                    val fromSec = fromPageIndex - 1
                    val toSec = targetPage - 1
                    if (fromSec in pages.indices && toSec in pages.indices) {
                        val mutablePages = pages.map { p -> p.map { it.stableKey }.toMutableList() }
                        if (mutablePages[fromSec].remove(item.stableKey)) {
                            if (direction > 0) {
                                mutablePages[toSec].add(0, item.stableKey)
                            } else {
                                mutablePages[toSec].add(item.stableKey)
                            }
                            settingsRepository.setSecondaryOrderKeys(mutablePages.flatten())
                        }
                    }
                }
            }
        }
        return targetPage
    }

    // Backup & Restore
    fun exportBackupJson(): String = LauncherBackupCodec.exportToJson(uiState.value.settings)

    fun importBackupJson(json: String) {
        val parsed = LauncherBackupCodec.importFromJson(json)
        if (parsed == null) {
            _effects.tryEmit(LauncherEffect.ShowMessage("Invalid Zenith backup file"))
            return
        }
        viewModelScope.launch {
            settingsRepository.restoreFromBackup(parsed)
            _effects.tryEmit(LauncherEffect.ShowMessage("Restored Zenith layout & settings"))
        }
    }

    // Settings updates
    fun setThemeMode(mode: ThemeMode) = viewModelScope.launch { settingsRepository.setThemeMode(mode) }
    fun setUseDynamicColor(enabled: Boolean) = viewModelScope.launch { settingsRepository.setUseDynamicColor(enabled) }
    fun setLiquidGlassEnabled(enabled: Boolean) = viewModelScope.launch { settingsRepository.setLiquidGlassEnabled(enabled) }
    fun setGlassIconStyle(style: GlassIconStyle) = viewModelScope.launch { settingsRepository.setGlassIconStyle(style) }
    fun setTiltEffectsEnabled(enabled: Boolean) = viewModelScope.launch { settingsRepository.setTiltEffectsEnabled(enabled) }
    fun setMultiPageHomeEnabled(enabled: Boolean) = viewModelScope.launch { settingsRepository.setMultiPageHomeEnabled(enabled) }
    fun setWeatherBackdropMode(mode: WeatherBackdropMode) = viewModelScope.launch {
        settingsRepository.setWeatherBackdropMode(mode)
        if (mode == WeatherBackdropMode.LIVE) {
            weatherRepository.refreshWeather(force = false)
        }
    }
    fun setUseFahrenheit(enabled: Boolean) = viewModelScope.launch { settingsRepository.setUseFahrenheit(enabled) }
    fun setShowWallpaper(enabled: Boolean) = viewModelScope.launch { settingsRepository.setShowWallpaper(enabled) }
    fun setWallpaperScrimAlpha(alpha: Float) = viewModelScope.launch { settingsRepository.setWallpaperScrimAlpha(alpha) }
    fun setClockStyle(style: ClockStyle) = viewModelScope.launch { settingsRepository.setClockStyle(style) }
    fun setUse24HourClock(enabled: Boolean) = viewModelScope.launch { settingsRepository.setUse24HourClock(enabled) }
    fun setShowDate(enabled: Boolean) = viewModelScope.launch { settingsRepository.setShowDate(enabled) }
    fun setShowBatteryWidget(enabled: Boolean) = viewModelScope.launch { settingsRepository.setShowBatteryWidget(enabled) }
    fun setShowQuickNotesWidget(enabled: Boolean) = viewModelScope.launch { settingsRepository.setShowQuickNotesWidget(enabled) }
    fun setShowFrequentAppsDock(enabled: Boolean) = viewModelScope.launch { settingsRepository.setShowFrequentAppsDock(enabled) }
    fun setShowNowPlayingPill(enabled: Boolean) = viewModelScope.launch { settingsRepository.setShowNowPlayingPill(enabled) }
    fun setShowNotificationDots(enabled: Boolean) = viewModelScope.launch { settingsRepository.setShowNotificationDots(enabled) }
    fun setShowNotificationPreviews(enabled: Boolean) = viewModelScope.launch { settingsRepository.setShowNotificationPreviews(enabled) }
    fun setShowRecentAppsInDrawer(enabled: Boolean) = viewModelScope.launch { settingsRepository.setShowRecentAppsInDrawer(enabled) }
    fun setShowVoiceMicOnDock(enabled: Boolean) = viewModelScope.launch { settingsRepository.setShowVoiceMicOnDock(enabled) }
    fun setShowHomeIcons(enabled: Boolean) = viewModelScope.launch { settingsRepository.setShowHomeIcons(enabled) }
    fun setHomeLayoutMode(mode: HomeLayoutMode) = viewModelScope.launch { settingsRepository.setHomeLayoutMode(mode) }
    fun setHomeGridColumns(columns: Int) = viewModelScope.launch { settingsRepository.setHomeGridColumns(columns) }
    fun setHomeGridRows(rows: Int) = viewModelScope.launch { settingsRepository.setHomeGridRows(rows) }
    fun setSecondaryGridRows(rows: Int) = viewModelScope.launch { settingsRepository.setSecondaryGridRows(rows) }
    fun setAppLabelFontSize(size: AppLabelFontSize) = viewModelScope.launch { settingsRepository.setAppLabelFontSize(size) }
    fun setShowDrawerIcons(enabled: Boolean) = viewModelScope.launch { settingsRepository.setShowDrawerIcons(enabled) }
    fun setHomeAlignment(alignment: HomeAlignment) = viewModelScope.launch { settingsRepository.setHomeAlignment(alignment) }
    fun setAutoOpenKeyboard(enabled: Boolean) = viewModelScope.launch { settingsRepository.setAutoOpenKeyboard(enabled) }
    fun setAutoLaunchSingleResult(enabled: Boolean) = viewModelScope.launch { settingsRepository.setAutoLaunchSingleResult(enabled) }
    fun setActiveFocusMode(mode: FocusMode) = viewModelScope.launch { settingsRepository.setActiveFocusMode(mode) }
    fun setControlCenterEnabled(enabled: Boolean) = viewModelScope.launch { settingsRepository.setControlCenterEnabled(enabled) }
    fun setCustomAppSwitcherEnabled(enabled: Boolean) = viewModelScope.launch { settingsRepository.setCustomAppSwitcherEnabled(enabled) }
    fun setGestureHapticsEnabled(enabled: Boolean) = viewModelScope.launch { settingsRepository.setGestureHapticsEnabled(enabled) }
    fun setDailyRebootEnabled(enabled: Boolean) = viewModelScope.launch {
        settingsRepository.setDailyRebootEnabled(enabled)
        _effects.tryEmit(
            LauncherEffect.ShowMessage(
                if (enabled) "Daily reboot prompt scheduled" else "Daily reboot schedule turned off"
            )
        )
    }
    fun setDailyRebootTime(hour: Int, minute: Int) = viewModelScope.launch {
        settingsRepository.setDailyRebootTime(hour, minute)
    }
    fun setSocialTimerEnabled(enabled: Boolean) = viewModelScope.launch {
        settingsRepository.setSocialTimerEnabled(enabled)
        if (enabled && !ZenithAccessibilityService.isRunning) {
            _effects.tryEmit(LauncherEffect.PromptAccessibilityService)
        } else {
            _effects.tryEmit(
                LauncherEffect.ShowMessage(
                    if (enabled) "Social media viewing timer enabled" else "Social media viewing timer turned off"
                )
            )
        }
    }
    fun setSocialTimerLimitMinutes(minutes: Int) = viewModelScope.launch {
        settingsRepository.setSocialTimerLimitMinutes(minutes)
    }
    fun setSocialTimerPackages(packages: Set<String>) = viewModelScope.launch {
        settingsRepository.setSocialTimerPackages(packages)
    }

    // Birthdays: Contact Wishes, Automatic SMS & Owner First-Unlock Celebration
    fun refreshBirthdays() {
        viewModelScope.launch {
            val contactsGranted = birthdayRepository.hasContactsPermission()
            hasContactsPermissionFlow.value = contactsGranted
            hasSmsPermissionFlow.value = birthdayRepository.hasSmsPermission()
            canScheduleExactAlarmsFlow.value = birthdayRepository.canScheduleExactAlarms()

            if (!contactsGranted) {
                contactBirthdaysFlow.value = emptyList()
                return@launch
            }
            val currentSettings = uiState.value.settings
            // Sync any wishes sent by background AlarmManager while launcher wasn't active
            val mirrorSentYears = birthdayRepository.readMirrorSentYears()
            mirrorSentYears.forEach { (id, yr) ->
                if ((currentSettings.birthdayWishSentYears[id] ?: 0) < yr) {
                    settingsRepository.markBirthdayWishSentYear(id, yr)
                }
            }
            val mergedSentYears = currentSettings.birthdayWishSentYears.toMutableMap().apply {
                mirrorSentYears.forEach { (id, yr) ->
                    if ((this[id] ?: 0) < yr) this[id] = yr
                }
            }

            val contacts = birthdayRepository.loadContactBirthdays(
                customWishTimes = currentSettings.contactBirthdayWishTimes,
                customWishMessages = currentSettings.contactBirthdayMessages,
                sentYearsByContact = mergedSentYears,
            )
            contactBirthdaysFlow.value = contacts

            // Auto-detect owner's own birthday from Android's "Me" profile if not manually set yet
            if (currentSettings.ownerBirthdayMonth == 0) {
                birthdayRepository.readOwnerProfileBirthday()?.let { (profileName, md) ->
                    settingsRepository.setOwnerBirthday(md.month, md.day)
                    if (!profileName.isNullOrBlank() && currentSettings.ownerName.isBlank()) {
                        settingsRepository.setOwnerName(profileName)
                    }
                }
            }
        }
    }

    fun refreshBirthdayPermissions() {
        hasContactsPermissionFlow.value = birthdayRepository.hasContactsPermission()
        hasSmsPermissionFlow.value = birthdayRepository.hasSmsPermission()
        canScheduleExactAlarmsFlow.value = birthdayRepository.canScheduleExactAlarms()
    }

    fun openExactAlarmSettings() {
        birthdayRepository.openExactAlarmSettings()
    }

    fun checkOwnerBirthdayOnUnlock() {
        viewModelScope.launch {
            val settings = uiState.value.settings
            if (com.zenith.launcher.util.BirthdayEngine.shouldTriggerOwnerCelebration(
                    ownerMonth = settings.ownerBirthdayMonth,
                    ownerDay = settings.ownerBirthdayDay,
                    lastCelebratedYear = settings.lastOwnerBirthdayCelebratedYear,
                )
            ) {
                val thisYear = com.zenith.launcher.util.BirthdayEngine.currentYear()
                settingsRepository.setLastOwnerBirthdayCelebratedYear(thisYear)
                showOwnerBirthdayCelebrationFlow.value = true
            }
        }
    }

    fun previewOwnerBirthdayCelebration() {
        openHome()
        showOwnerBirthdayCelebrationFlow.value = true
    }

    fun dismissOwnerBirthdayCelebration() {
        showOwnerBirthdayCelebrationFlow.value = false
    }

    fun openBirthdayWishDialog(contact: com.zenith.launcher.util.ContactBirthday) {
        refreshBirthdayPermissions()
        selectedBirthdayForWishFlow.value = contact
    }

    fun openBirthdayWishById(contactId: String, fallbackName: String) {
        viewModelScope.launch {
            refreshBirthdayPermissions()
            if (contactBirthdaysFlow.value.isEmpty() && birthdayRepository.hasContactsPermission()) {
                val s = uiState.value.settings
                contactBirthdaysFlow.value = birthdayRepository.loadContactBirthdays(
                    customWishTimes = s.contactBirthdayWishTimes,
                    customWishMessages = s.contactBirthdayMessages,
                    sentYearsByContact = s.birthdayWishSentYears,
                )
            }
            val match = uiState.value.contactBirthdays.firstOrNull { it.contactId == contactId }
                ?: com.zenith.launcher.util.ContactBirthday(
                    contactId = contactId,
                    displayName = fallbackName.ifBlank { "Friend" },
                    month = 1,
                    day = 1,
                    daysUntil = 0,
                )
            openHome()
            selectedBirthdayForWishFlow.value = match
        }
    }

    fun dismissBirthdayWishDialog() {
        selectedBirthdayForWishFlow.value = null
    }

    /**
     * Sends the Birthday SMS immediately via Android SmsManager when SEND_SMS is granted
     * (no external Messages window needed!). Falls back to the Messages composer only when
     * SMS permission is not granted.
     */
    fun sendBirthdaySms(contact: com.zenith.launcher.util.ContactBirthday, message: String) {
        val trimmed = message.trim()
        if (trimmed.isEmpty()) return
        selectedBirthdayForWishFlow.value = null

        val phone = contact.phoneNumber
        if (phone.isNullOrBlank()) {
            birthdayRepository.shareWish(trimmed)
            return
        }

        if (birthdayRepository.hasSmsPermission()) {
            val sent = birthdayRepository.sendSmsDirect(
                contactId = contact.contactId,
                contactName = contact.displayName,
                phoneNumber = phone,
                message = trimmed,
                allowResendSameYear = true,
            )
            if (sent) {
                viewModelScope.launch {
                    settingsRepository.markBirthdayWishSentYear(
                        contact.contactId,
                        com.zenith.launcher.util.BirthdayEngine.currentYear(),
                    )
                }
                _effects.tryEmit(
                    LauncherEffect.ShowMessage("Sending Birthday SMS to ${contact.displayName}…")
                )
                return
            }
        }
        birthdayRepository.sendSmsWish(phone, trimmed)
        viewModelScope.launch {
            settingsRepository.markBirthdayWishSentYear(
                contact.contactId,
                com.zenith.launcher.util.BirthdayEngine.currentYear(),
            )
        }
    }

    fun sendBirthdayWhatsApp(contact: com.zenith.launcher.util.ContactBirthday, message: String) {
        selectedBirthdayForWishFlow.value = null
        birthdayRepository.sendWhatsAppWish(contact.phoneNumber, message)
        viewModelScope.launch {
            settingsRepository.markBirthdayWishSentYear(
                contact.contactId,
                com.zenith.launcher.util.BirthdayEngine.currentYear(),
            )
        }
    }

    fun shareBirthdayWish(
        message: String,
        contact: com.zenith.launcher.util.ContactBirthday? = null,
    ) {
        selectedBirthdayForWishFlow.value = null
        birthdayRepository.shareWish(message)
        if (contact != null) {
            viewModelScope.launch {
                settingsRepository.markBirthdayWishSentYear(
                    contact.contactId,
                    com.zenith.launcher.util.BirthdayEngine.currentYear(),
                )
            }
        }
    }

    fun callBirthdayContact(contact: com.zenith.launcher.util.ContactBirthday) {
        val phone = contact.phoneNumber ?: return
        selectedBirthdayForWishFlow.value = null
        birthdayRepository.callContact(phone)
        viewModelScope.launch {
            settingsRepository.markBirthdayWishSentYear(
                contact.contactId,
                com.zenith.launcher.util.BirthdayEngine.currentYear(),
            )
        }
    }

    fun dismissTodaysBirthdayBanner() = viewModelScope.launch {
        val thisYear = com.zenith.launcher.util.BirthdayEngine.currentYear()
        uiState.value.todaysBirthdays.forEach { contact ->
            settingsRepository.markBirthdayWishSentYear(contact.contactId, thisYear)
        }
    }

    fun setContactBirthdaysEnabled(enabled: Boolean) = viewModelScope.launch {
        settingsRepository.setContactBirthdaysEnabled(enabled)
        if (enabled) refreshBirthdays()
    }

    fun setBirthdayAutoSendSms(enabled: Boolean) = viewModelScope.launch {
        settingsRepository.setBirthdayAutoSendSms(enabled)
        _effects.tryEmit(
            LauncherEffect.ShowMessage(
                if (enabled) "Automatic Birthday SMS enabled" else "Switched to Birthday reminders only"
            )
        )
    }

    fun setContactCustomWishMessage(contactId: String, message: String) = viewModelScope.launch {
        settingsRepository.setContactCustomWishMessage(contactId, message)
        _effects.tryEmit(LauncherEffect.ShowMessage("Saved Birthday message for auto-send"))
    }

    fun markBirthdayWishSentYear(contactId: String, year: Int) = viewModelScope.launch {
        settingsRepository.markBirthdayWishSentYear(contactId, year)
    }

    fun setBirthdayWishTime(hour: Int, minute: Int) = viewModelScope.launch {
        settingsRepository.setBirthdayWishTime(hour, minute)
        val formatted = com.zenith.launcher.service.ScheduledRebootManager.formatScheduleTime(
            hour = hour,
            minute = minute,
            use24Hour = uiState.value.settings.use24HourClock,
        )
        val mode = if (uiState.value.settings.birthdayAutoSendSms && birthdayRepository.hasSmsPermission()) {
            "auto-send"
        } else {
            "reminder"
        }
        _effects.tryEmit(LauncherEffect.ShowMessage("Default Birthday $mode time set for $formatted"))
    }

    fun setContactCustomWishTime(contactId: String, hour: Int, minute: Int) = viewModelScope.launch {
        settingsRepository.setContactCustomWishTime(contactId, hour, minute)
        val formatted = com.zenith.launcher.service.ScheduledRebootManager.formatScheduleTime(
            hour = hour,
            minute = minute,
            use24Hour = uiState.value.settings.use24HourClock,
        )
        val mode = if (uiState.value.settings.birthdayAutoSendSms && birthdayRepository.hasSmsPermission()) {
            "auto-send"
        } else {
            "reminder"
        }
        _effects.tryEmit(LauncherEffect.ShowMessage("Scheduled Birthday $mode for $formatted"))
    }

    fun clearContactCustomWishTime(contactId: String) = viewModelScope.launch {
        settingsRepository.clearContactCustomWishTime(contactId)
    }

    fun setOwnerBirthday(month: Int, day: Int) = viewModelScope.launch {
        settingsRepository.setOwnerBirthday(month, day)
        // Reset celebration marker if user updates their birthday so it can celebrate on the newly chosen date
        settingsRepository.setLastOwnerBirthdayCelebratedYear(0)
        val label = if (month in 1..12 && day in 1..31) {
            "Your Birthday saved: ${com.zenith.launcher.util.BirthdayEngine.formatMonthDay(month, day)}"
        } else {
            "Your Birthday cleared"
        }
        _effects.tryEmit(LauncherEffect.ShowMessage(label))
    }

    fun setOwnerName(name: String) = viewModelScope.launch {
        settingsRepository.setOwnerName(name)
    }

    // OTA App Updates
    fun setAutoCheckUpdates(enabled: Boolean) = viewModelScope.launch {
        settingsRepository.setAutoCheckUpdates(enabled)
    }

    fun checkForUpdates(force: Boolean = true, openDialogOnManual: Boolean = force) {
        if (openDialogOnManual) {
            _showUpdateDialog.value = true
        }
        if (force) {
            _dismissedUpdateVersion.value = ""
        }
        viewModelScope.launch {
            appUpdateRepository.checkForUpdates(force = force)
        }
    }

    fun openUpdateDialog() {
        _showUpdateDialog.value = true
    }

    fun dismissUpdateDialog() {
        _showUpdateDialog.value = false
    }

    fun dismissUpdateBanner(versionName: String) {
        _dismissedUpdateVersion.value = versionName
    }

    fun downloadUpdate(release: com.zenith.launcher.util.AppUpdateRelease) {
        _showUpdateDialog.value = true
        viewModelScope.launch {
            appUpdateRepository.downloadUpdate(release)
        }
    }

    fun installDownloadedUpdate(apkPath: String) {
        if (!appUpdateRepository.canRequestPackageInstalls()) {
            appUpdateRepository.openInstallUnknownAppsSettings()
            return
        }
        if (!appUpdateRepository.launchApkInstaller(apkPath)) {
            _effects.tryEmit(LauncherEffect.ShowMessage("Unable to launch Android installer. Try Open in Browser."))
        }
    }

    fun canRequestPackageInstalls(): Boolean = appUpdateRepository.canRequestPackageInstalls()

    fun openInstallUnknownAppsSettings() = appUpdateRepository.openInstallUnknownAppsSettings()

    fun openUpdateUrl(url: String) = appUpdateRepository.openUrlInBrowser(url)

    fun openPlayStoreForUpdate() = appUpdateRepository.openPlayStoreListing()

    fun setSwipeUpAction(action: GestureAction) = viewModelScope.launch { settingsRepository.setSwipeUpAction(action) }
    fun setSwipeDownAction(action: GestureAction) = viewModelScope.launch { settingsRepository.setSwipeDownAction(action) }
    fun setSwipeLeftAction(action: GestureAction) = viewModelScope.launch { settingsRepository.setSwipeLeftAction(action) }
    fun setSwipeRightAction(action: GestureAction) = viewModelScope.launch { settingsRepository.setSwipeRightAction(action) }
    fun setDoubleTapAction(action: GestureAction) = viewModelScope.launch { settingsRepository.setDoubleTapAction(action) }

    private data class FolderDialogSnapshot(
        val openFolderId: String?,
        val folderPickerApp: AppInfo?,
        val editingFolderId: String?,
        val showCreateFolderDialog: Boolean,
        val createFolderSeedApp: AppInfo?,
        val showWeatherSheet: Boolean,
    )

    private data class NavSnapshot(
        val activeOverlay: ActiveOverlay,
        val focusSearchOnDrawerOpen: Boolean,
        val selectedAppForSheet: AppInfo?,
        val renameDialogApp: AppInfo?,
        val isLoadingApps: Boolean,
    )

    private data class LiveSignalsSnapshot(
        val unreadCounts: Map<String, Int>,
        val previews: Map<String, NotificationPreview>,
        val activeList: List<ActiveNotificationItem>,
        val nowPlaying: MediaPlaybackState?,
        val isConnected: Boolean,
    )

    private data class BirthdaySnapshot(
        val contacts: List<com.zenith.launcher.util.ContactBirthday>,
        val hasContactsPermission: Boolean,
        val hasSmsPermission: Boolean,
        val canScheduleExactAlarms: Boolean,
        val selectedForWish: com.zenith.launcher.util.ContactBirthday?,
        val showOwnerCelebration: Boolean,
    )

    private data class EnvSnapshot(
        val status: DeviceStatus,
        val weather: WeatherState,
        val folderDlg: FolderDialogSnapshot,
        val signals: LiveSignalsSnapshot,
        val birthdays: BirthdaySnapshot,
        val showChargingPreview: Boolean,
    )

    class Factory(
        private val appRepository: AppRepository,
        private val settingsRepository: SettingsRepository,
        private val weatherRepository: WeatherRepository,
        private val birthdayRepository: com.zenith.launcher.data.BirthdayRepository,
        private val appUpdateRepository: com.zenith.launcher.data.AppUpdateRepository,
        private val deviceStatusMonitor: DeviceStatusMonitor,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return LauncherViewModel(
                appRepository = appRepository,
                settingsRepository = settingsRepository,
                weatherRepository = weatherRepository,
                birthdayRepository = birthdayRepository,
                appUpdateRepository = appUpdateRepository,
                deviceStatusMonitor = deviceStatusMonitor,
            ) as T
        }
    }
}
