package com.zenith.launcher.ui

import android.content.Context
import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.zenith.launcher.assistant.AssistantPrivacyGuard
import com.zenith.launcher.assistant.AssistantSettings
import com.zenith.launcher.assistant.ChatMessage
import com.zenith.launcher.assistant.ConversationAssistantCoordinator
import com.zenith.launcher.assistant.MessageAssistantEngine
import com.zenith.launcher.assistant.MessageSender
import com.zenith.launcher.assistant.SecureAssistantStore
import com.zenith.launcher.assistant.SharedAssistantContext
import com.zenith.launcher.data.AppRepository
import com.zenith.launcher.data.BluetoothDeviceBattery
import com.zenith.launcher.data.DeviceStatusMonitor
import com.zenith.launcher.data.InstalledIconPack
import com.zenith.launcher.data.LauncherBackupCodec
import com.zenith.launcher.data.NextCalendarEvent
import com.zenith.launcher.data.SettingsRepository
import com.zenith.launcher.data.SmartCardsRepository
import com.zenith.launcher.data.SpotlightContact
import com.zenith.launcher.data.WeatherRepository
import com.zenith.launcher.health.hydration.HealthConnectHydrationAdapter
import com.zenith.launcher.health.hydration.HydrationReminderManager
import com.zenith.launcher.health.hydration.HydrationRepository
import com.zenith.launcher.health.hydration.HydrationScheduler
import com.zenith.launcher.health.hydration.HydrationUiSnapshot
import com.zenith.launcher.health.hydration.LifestyleModifier
import com.zenith.launcher.health.hydration.UserHydrationProfile
import com.zenith.launcher.model.AppIconShape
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
import com.zenith.launcher.model.QuickNote
import com.zenith.launcher.model.ResolvedFolder
import com.zenith.launcher.model.ThemeMode
import com.zenith.launcher.model.WeatherBackdropMode
import com.zenith.launcher.model.WeatherState
import com.zenith.launcher.service.ActiveNotificationItem
import com.zenith.launcher.service.MediaPlaybackState
import com.zenith.launcher.service.NotificationPreview
import com.zenith.launcher.service.SocialMediaTimerCoordinator
import com.zenith.launcher.service.ZenithAccessibilityService
import com.zenith.launcher.service.ZenithNotificationListenerService
import com.zenith.launcher.util.AppCategorizer
import com.zenith.launcher.util.AutoFocusScheduler
import com.zenith.launcher.util.FuzzyMatchResult
import com.zenith.launcher.util.FuzzyMatcher
import com.zenith.launcher.util.LauncherStateProjector
import com.zenith.launcher.util.SocialMediaTimerEngine
import com.zenith.launcher.util.SpotlightAnswer
import com.zenith.launcher.util.SpotlightEngine
import com.zenith.launcher.util.SpotlightSettingShortcut
import com.zenith.launcher.util.SuggestedFolder
import com.zenith.launcher.util.VoiceCommand
import com.zenith.launcher.util.VoiceCommandRouter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Calendar

enum class ActiveOverlay {
    HOME,
    APP_DRAWER,
    CONTROL_CENTER,
    APP_SWITCHER,
    SETTINGS,
    QUICK_NOTES,
}

@Immutable
data class FolderCreationSession(
    val seedApps: List<AppInfo> = emptyList(),
    val suggestedName: String = "",
    val onHomePage: Boolean = true,
    val fromDragMerge: Boolean = false,
)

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
    val spotlightContacts: List<SpotlightContact> = emptyList(),
    val spotlightNotes: List<QuickNote> = emptyList(),
    val spotlightSettings: List<SpotlightSettingShortcut> = emptyList(),
    val alphabetSections: List<Char> = emptyList(),
    val sectionStartIndex: Map<Char, Int> = emptyMap(),
    val focusHiddenCount: Int = 0,
    val hasWorkProfileApps: Boolean = false,
    val unreadCounts: Map<String, Int> = emptyMap(),
    val notificationPreviews: Map<String, NotificationPreview> = emptyMap(),
    val activeNotifications: List<ActiveNotificationItem> = emptyList(),
    val nowPlaying: MediaPlaybackState? = null,
    val isNotificationAccessGranted: Boolean = false,
    val nextCalendarEvent: NextCalendarEvent? = null,
    val bluetoothBattery: BluetoothDeviceBattery? = null,
    val socialDailyUsageSeconds: Long = 0L,
    val installedIconPacks: List<InstalledIconPack> = emptyList(),
    val isDefaultLauncher: Boolean = false,
    val contactBirthdays: List<com.zenith.launcher.util.ContactBirthday> = emptyList(),
    val todaysBirthdays: List<com.zenith.launcher.util.ContactBirthday> = emptyList(),
    val birthdayMessagingApps: List<com.zenith.launcher.data.BirthdayMessagingApp> = emptyList(),
    val hasContactsPermission: Boolean = false,
    val hasSmsPermission: Boolean = false,
    val canScheduleExactAlarms: Boolean = true,
    val selectedBirthdayForWish: com.zenith.launcher.util.ContactBirthday? = null,
    val showOwnerBirthdayCelebration: Boolean = false,
    val isBirthdayBannerDismissedToday: Boolean = false,
    val searchQuery: String = "",
    val searchQueryExternalRevision: Long = 0L,
    val activeOverlay: ActiveOverlay = ActiveOverlay.HOME,
    val requestedSettingsSubmenu: String? = null,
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
    val createFolderSession: FolderCreationSession? = null,
    val pendingBreathPauseApp: AppInfo? = null,
    val sharedAssistantContext: SharedAssistantContext? = null,
    val assistantSettings: AssistantSettings = AssistantSettings(),
    val hydrationSnapshot: HydrationUiSnapshot = HydrationUiSnapshot(),
    val showHydrationCheckIn: Boolean = false,
    val isLoadingApps: Boolean = true,
)

sealed interface LauncherEffect {
    data class ShowMessage(val message: String) : LauncherEffect
    data object PromptAccessibilityService : LauncherEffect
}

internal fun shouldScheduleSearchAutoLaunch(
    autoLaunchEnabled: Boolean,
    activeOverlay: ActiveOverlay,
    isComposing: Boolean,
    query: String,
    spotlightAnswer: SpotlightAnswer?,
    spotlightSettings: List<SpotlightSettingShortcut>,
    spotlightNotes: List<QuickNote>,
    spotlightContacts: List<SpotlightContact>,
): Boolean = autoLaunchEnabled &&
    activeOverlay == ActiveOverlay.APP_DRAWER &&
    !isComposing &&
    query.trim().length >= 2 &&
    spotlightAnswer == null &&
    spotlightSettings.isEmpty() &&
    spotlightNotes.isEmpty() &&
    spotlightContacts.isEmpty()

class LauncherViewModel(
    private val appContext: Context,
    private val appRepository: AppRepository,
    private val settingsRepository: SettingsRepository,
    private val weatherRepository: WeatherRepository,
    private val birthdayRepository: com.zenith.launcher.data.BirthdayRepository,
    private val appUpdateRepository: com.zenith.launcher.data.AppUpdateRepository,
    private val smartCardsRepository: SmartCardsRepository,
    private val assistantStore: SecureAssistantStore,
    private val hydrationRepository: HydrationRepository,
    private val healthConnectAdapter: HealthConnectHydrationAdapter,
    deviceStatusMonitor: DeviceStatusMonitor,
) : ViewModel() {

    private val rawApps = MutableStateFlow<List<AppInfo>>(emptyList())
    private val isLoadingApps = MutableStateFlow(true)
    private val searchQuery = MutableStateFlow("")
    private val searchInputState = MutableStateFlow("" to 0L)
    val searchQueryState: StateFlow<String> = searchQuery.asStateFlow()
    private var autoLaunchJob: Job? = null
    private var searchImeComposing = false
    private val activeOverlay = MutableStateFlow(ActiveOverlay.HOME)
    private val requestedSettingsSubmenu = MutableStateFlow<String?>(null)
    private val showWeatherSheet = MutableStateFlow(false)
    private val showChargingPreview = MutableStateFlow(false)
    private val focusSearchOnDrawerOpen = MutableStateFlow(false)
    private val selectedAppForSheet = MutableStateFlow<AppInfo?>(null)
    private val renameDialogApp = MutableStateFlow<AppInfo?>(null)
    private val openFolderId = MutableStateFlow<String?>(null)
    private val folderPickerApp = MutableStateFlow<AppInfo?>(null)
    private val editingFolderId = MutableStateFlow<String?>(null)
    private val createFolderState = MutableStateFlow<FolderCreationSession?>(null)

    private val contactBirthdaysFlow = MutableStateFlow<List<com.zenith.launcher.util.ContactBirthday>>(emptyList())
    private val birthdayMessagingAppsFlow = MutableStateFlow<List<com.zenith.launcher.data.BirthdayMessagingApp>>(emptyList())
    private val hasContactsPermissionFlow = MutableStateFlow(birthdayRepository.hasContactsPermission())
    private val hasSmsPermissionFlow = MutableStateFlow(birthdayRepository.hasSmsPermission())
    private val canScheduleExactAlarmsFlow = MutableStateFlow(birthdayRepository.canScheduleExactAlarms())
    private val selectedBirthdayForWishFlow = MutableStateFlow<com.zenith.launcher.util.ContactBirthday?>(null)
    private val showOwnerBirthdayCelebrationFlow = MutableStateFlow(false)
    private val dismissedBirthdayBannerDayKeyFlow = MutableStateFlow("")

    // v3.0.0 feature flows
    private val nextCalendarEventFlow = MutableStateFlow<NextCalendarEvent?>(null)
    private val bluetoothBatteryFlow = MutableStateFlow<BluetoothDeviceBattery?>(null)
    private val spotlightContactsFlow = MutableStateFlow<List<SpotlightContact>>(emptyList())
    private val installedIconPacksFlow = MutableStateFlow<List<InstalledIconPack>>(emptyList())
    private val isDefaultLauncherFlow = MutableStateFlow(appRepository.isDefaultLauncher())
    private val pendingBreathPauseAppFlow = MutableStateFlow<AppInfo?>(null)
    private val _blockedLimitApp = MutableStateFlow<AppInfo?>(null)
    val blockedLimitApp: StateFlow<AppInfo?> = _blockedLimitApp
    private val sharedAssistantContextFlow = MutableStateFlow<SharedAssistantContext?>(null)
    private val showHydrationCheckInFlow = MutableStateFlow(false)
    private val hydrationTickFlow = MutableStateFlow(0)

    private var cachedSearchableContacts: List<SpotlightContact> = emptyList()
    private var contactsSearchJob: Job? = null
    private var pendingBreathPauseBounds: android.graphics.Rect? = null
    private var pendingBreathPauseHostViewRef: java.lang.ref.WeakReference<android.view.View>? = null
    private var pendingBreathPauseNotificationKey: String? = null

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
    ) { openId, pickerApp, editId, createSession, weatherSheet ->
        FolderDialogSnapshot(
            openId,
            pickerApp,
            editId,
            createSession != null,
            createSession?.seedApps?.firstOrNull(),
            weatherSheet,
            createSession,
        )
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

    private val baseProjectedFlow = combine(
        rawApps,
        settingsRepository.settingsFlow,
    ) { apps, settings ->
        appRepository.setActiveIconPack(settings.iconPackPackage)
        settings to LauncherStateProjector.project(apps, settings, "", protectedCriticalPackages())
    }.flowOn(Dispatchers.Default)

    private val projectedFlow = combine(
        baseProjectedFlow,
        searchQuery,
    ) { (settings, baseProjection), query ->
        Triple(
            settings,
            query,
            LauncherStateProjector.withSearchResults(baseProjection, query),
        )
    }.flowOn(Dispatchers.Default)

    private val birthdayPermsFlow = combine(
        hasContactsPermissionFlow,
        hasSmsPermissionFlow,
        canScheduleExactAlarmsFlow,
    ) { contacts, sms, exact -> Triple(contacts, sms, exact) }

    private val birthdayUiFlagsFlow = combine(
        showOwnerBirthdayCelebrationFlow,
        dismissedBirthdayBannerDayKeyFlow,
    ) { showCelebration, dismissedDay -> showCelebration to dismissedDay }

    private val birthdayState = combine(
        contactBirthdaysFlow,
        birthdayMessagingAppsFlow,
        birthdayPermsFlow,
        selectedBirthdayForWishFlow,
        birthdayUiFlagsFlow,
    ) { contacts, messagingApps, (hasContacts, hasSms, exactAlarms), selectedWish, (showCelebration, dismissedDay) ->
        BirthdaySnapshot(
            contacts = contacts,
            messagingApps = messagingApps,
            hasContactsPermission = hasContacts,
            hasSmsPermission = hasSms,
            canScheduleExactAlarms = exactAlarms,
            selectedForWish = selectedWish,
            showOwnerCelebration = showCelebration,
            isBannerDismissedToday = dismissedDay == currentDayKey(),
        )
    }

    private val smartCardsSnapshotFlow = combine(
        nextCalendarEventFlow,
        bluetoothBatteryFlow,
        SocialMediaTimerCoordinator.dailyUsageSeconds,
        spotlightContactsFlow,
        combine(installedIconPacksFlow, isDefaultLauncherFlow) { packs, def -> packs to def },
    ) { calEvent, btDevices, socialSec, contacts, (packs, isDef) ->
        SmartCardsSnapshot(calEvent, btDevices, socialSec, contacts, packs, isDef)
    }

    private val hydrationSnapshotFlow = combine(
        hydrationRepository.profileFlow,
        hydrationRepository.todayLogsFlow,
        weatherRepository.weatherState,
        hydrationTickFlow,
        showHydrationCheckInFlow,
    ) { profile, logs, weather, _, showCheckIn ->
        val cal = Calendar.getInstance()
        val nowMin = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
        val consumed = logs.sumOf { it.amountMl }
        val lastLog = logs.maxByOrNull { it.timestampMillis }
        val lastAgoMin = lastLog?.let {
            ((System.currentTimeMillis() - it.timestampMillis) / 60_000L).toInt().coerceAtLeast(0)
        }
        val workoutMin = healthConnectAdapter.readTodayWorkoutMinutesSafe(profile.healthConnectSyncEnabled)
        val skippedToday = hydrationRepository.skippedCountToday()
        val baselineDone = hydrationRepository.isBaselineCompletedToday()
        val justSkipped = hydrationRepository.wasSkippedRecently()
        val plan = HydrationScheduler.buildPlan(
            profile = profile,
            consumedMl = consumed,
            nowMinuteOfDay = nowMin,
            lastDrinkMinutesAgo = lastAgoMin,
            lastDrinkAmountMl = lastLog?.amountMl ?: 0,
            temperatureC = weather.temperatureC,
            humidityPercent = weather.humidityPercent,
            workoutMinutes = workoutMin,
            skippedCountToday = skippedToday,
            justSkipped = justSkipped,
            baselineCheckInCompletedToday = baselineDone,
        )
        val history = hydrationRepository.loadRecentHistory(plan.breakdown.totalTargetMl)
        val snapshot = HydrationUiSnapshot(
            profile = profile,
            todayLogs = logs,
            plan = plan,
            recentHistory = history,
            streakDays = hydrationRepository.computeStreakDays(history),
            correlationInsight = hydrationRepository.computeCorrelationInsight(history),
            healthConnectAvailable = healthConnectAdapter.isAvailable(),
            skippedCountToday = skippedToday,
            baselineCheckInCompletedToday = baselineDone,
        )
        snapshot to showCheckIn
    }

    private val extrasState = combine(
        smartCardsSnapshotFlow,
        hydrationSnapshotFlow,
        assistantStore.settingsFlow,
        combine(pendingBreathPauseAppFlow, sharedAssistantContextFlow, requestedSettingsSubmenu) { breath, shared, sub ->
            Triple(breath, shared, sub)
        },
    ) { smart, (hydration, showCheckIn), assistSettings, (breathApp, sharedCtx, submenu) ->
        ExtrasSnapshot(smart, hydration, showCheckIn, assistSettings, breathApp, sharedCtx, submenu)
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
        searchInputState,
        envState,
        navState,
        extrasState,
    ) { (settings, _, projected), (query, queryExternalRevision), env, nav, extras ->
        val spotlight = SpotlightEngine.evaluate(query)
        val spotlightNotes = SpotlightEngine.searchNotes(query, settings.quickNotes)
        val spotlightSettings = SpotlightEngine.searchSettings(query)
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
            val customChan = settings.contactBirthdayChannels[c.contactId]?.takeIf { it.isNotBlank() }
            val sentYear = settings.birthdayWishSentYears[c.contactId] ?: 0
            c.copy(
                customWishHour = customPair?.first,
                customWishMinute = customPair?.second,
                customWishMessage = customMsg,
                preferredChannel = customChan,
                lastSentYear = sentYear,
            )
        }
        val refreshedSelectedBirthday = env.birthdays.selectedForWish?.let { selected ->
            enrichedBirthdays.firstOrNull { it.contactId == selected.contactId } ?: selected
        }

        val suppressedPackages = SocialMediaTimerEngine.resolveSuppressedNotificationPackages(
            hiddenKeys = settings.hiddenKeys,
            dailyUsedSeconds = extras.smart.socialDailyUsageSeconds,
            dailyCapMinutes = settings.socialTimerDailyCapMinutes,
            monitoredPackages = settings.socialTimerPackages,
            explicitlyEmpty = settings.socialTimerExplicitlyEmpty,
            knownAppPackages = projected.visibleApps.mapTo(mutableSetOf()) { it.packageName },
            socialTimerEnabled = settings.socialTimerEnabled,
            protectedPackages = protectedCriticalPackages(),
        )
        val filteredUnreadCounts = if (settings.showNotificationDots) {
            env.signals.unreadCounts.filterKeys { it !in suppressedPackages }
        } else {
            emptyMap()
        }
        val filteredPreviews = if (settings.showNotificationPreviews) {
            env.signals.previews.filterKeys { it !in suppressedPackages }
        } else {
            emptyMap()
        }
        val filteredActiveNotifs = env.signals.activeList.filter { it.packageName !in suppressedPackages }
        val filteredNowPlaying = if (settings.showNowPlayingPill) {
            env.signals.nowPlaying?.takeIf { it.packageName !in suppressedPackages }
        } else {
            null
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
            spotlightContacts = if (query.trim().length >= 2) extras.smart.spotlightContacts else emptyList(),
            spotlightNotes = spotlightNotes,
            spotlightSettings = spotlightSettings,
            alphabetSections = projected.alphabetSections,
            sectionStartIndex = projected.sectionStartIndex,
            focusHiddenCount = projected.focusHiddenCount,
            hasWorkProfileApps = projected.hasWorkProfileApps,
            unreadCounts = filteredUnreadCounts,
            notificationPreviews = filteredPreviews,
            activeNotifications = filteredActiveNotifs,
            nowPlaying = filteredNowPlaying,
            isNotificationAccessGranted = env.signals.isConnected,
            nextCalendarEvent = extras.smart.nextCalendarEvent,
            bluetoothBattery = extras.smart.bluetoothBattery,
            socialDailyUsageSeconds = extras.smart.socialDailyUsageSeconds,
            installedIconPacks = extras.smart.installedIconPacks,
            isDefaultLauncher = extras.smart.isDefaultLauncher,
            contactBirthdays = enrichedBirthdays,
            todaysBirthdays = if (settings.contactBirthdaysEnabled) {
                enrichedBirthdays.filter { it.isToday }
            } else {
                emptyList()
            },
            birthdayMessagingApps = env.birthdays.messagingApps,
            hasContactsPermission = env.birthdays.hasContactsPermission,
            hasSmsPermission = env.birthdays.hasSmsPermission,
            canScheduleExactAlarms = env.birthdays.canScheduleExactAlarms,
            selectedBirthdayForWish = refreshedSelectedBirthday,
            showOwnerBirthdayCelebration = env.birthdays.showOwnerCelebration,
            isBirthdayBannerDismissedToday = env.birthdays.isBannerDismissedToday,
            searchQuery = query,
            searchQueryExternalRevision = queryExternalRevision,
            activeOverlay = nav.activeOverlay,
            requestedSettingsSubmenu = extras.requestedSettingsSubmenu,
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
            createFolderSession = folderDlg.createFolderSession,
            pendingBreathPauseApp = extras.pendingBreathPauseApp,
            sharedAssistantContext = extras.sharedAssistantContext,
            assistantSettings = extras.assistantSettings,
            hydrationSnapshot = extras.hydration,
            showHydrationCheckIn = extras.showHydrationCheckIn,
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
                    if (!event.autoSent) {
                        _effects.tryEmit(
                            LauncherEffect.ShowMessage("\uD83C\uDF82 Sent Birthday SMS to ${event.contactName}!")
                        )
                    }
                } else {
                    settingsRepository.clearBirthdayWishSentYear(event.contactId)
                    if (!event.autoSent) {
                        val detail = event.errorReason?.let { " ($it)" }.orEmpty()
                        _effects.tryEmit(
                            LauncherEffect.ShowMessage("SMS couldn't be sent to ${event.contactName}$detail")
                        )
                    }
                }
            }
        }
        viewModelScope.launch {
            HydrationReminderManager.stateChangedEvents.collect {
                hydrationRepository.reloadFromDisk()
                hydrationTickFlow.value += 1
            }
        }
        refreshWeather(force = false)
        refreshBirthdays()
        refreshSmartCardsAndStatus()
    }

    fun refreshSmartCardsAndStatus() {
        viewModelScope.launch(Dispatchers.IO) {
            val isDef = appRepository.isDefaultLauncher()
            val packs = appRepository.discoverInstalledIconPacks()
            val nextEvent = smartCardsRepository.loadNextCalendarEvent()
            val btDevice = smartCardsRepository.loadConnectedBluetoothBattery()
            val contacts = smartCardsRepository.loadSearchableContacts()
            hydrationRepository.reloadFromDisk()

            isDefaultLauncherFlow.value = isDef
            installedIconPacksFlow.value = packs
            nextCalendarEventFlow.value = nextEvent
            bluetoothBatteryFlow.value = btDevice
            cachedSearchableContacts = contacts
            hydrationTickFlow.value += 1

            // Evaluate Auto-Scheduled Focus Modes (Work / Wind-Down)
            val s = uiState.value.settings
            if (s.autoFocusScheduleEnabled) {
                val scheduled = AutoFocusScheduler.scheduledModeFor(settings = s)
                if (scheduled != null && scheduled != s.activeFocusMode) {
                    settingsRepository.setActiveFocusMode(scheduled)
                }
            }
        }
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
            launch(Dispatchers.IO) {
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
        requestedSettingsSubmenu.value = null
        showWeatherSheet.value = false
        clearSearchQueryForSurfaceReset()
        focusSearchOnDrawerOpen.value = false
        selectedAppForSheet.value = null
    }

    fun openDrawer(focusSearch: Boolean? = null) {
        val shouldFocus = focusSearch ?: uiState.value.settings.autoOpenKeyboardInDrawer
        val wasAlreadyInDrawer = activeOverlay.value == ActiveOverlay.APP_DRAWER
        showWeatherSheet.value = false
        if (wasAlreadyInDrawer) {
            setExternalSearchQuery("")
        } else {
            clearSearchQueryForSurfaceReset()
        }
        focusSearchOnDrawerOpen.value = shouldFocus
        activeOverlay.value = ActiveOverlay.APP_DRAWER
    }

    fun consumeFocusSearchOnDrawerOpen() {
        focusSearchOnDrawerOpen.value = false
    }

    fun openSettings(submenuKey: String? = null) {
        selectedAppForSheet.value = null
        showWeatherSheet.value = false
        focusSearchOnDrawerOpen.value = false
        requestedSettingsSubmenu.value = submenuKey
        activeOverlay.value = ActiveOverlay.SETTINGS
        refreshSmartCardsAndStatus()
    }

    fun consumeRequestedSettingsSubmenu() {
        requestedSettingsSubmenu.value = null
    }

    fun openQuickNotes() {
        selectedAppForSheet.value = null
        showWeatherSheet.value = false
        focusSearchOnDrawerOpen.value = false
        activeOverlay.value = ActiveOverlay.QUICK_NOTES
    }

    fun openControlCenter() {
        selectedAppForSheet.value = null
        showWeatherSheet.value = false
        focusSearchOnDrawerOpen.value = false
        if (!ZenithAccessibilityService.expandNotifications()) {
            _effects.tryEmit(LauncherEffect.PromptAccessibilityService)
        }
    }

    fun openAppSwitcherOverlay() {
        selectedAppForSheet.value = null
        showWeatherSheet.value = false
        focusSearchOnDrawerOpen.value = false
        openSystemRecentsFallback()
    }

    fun openSystemRecentsFallback() {
        if (!ZenithAccessibilityService.openRecents()) {
            _effects.tryEmit(LauncherEffect.PromptAccessibilityService)
        }
    }

    private fun protectedCriticalPackages(): Set<String> =
        SocialMediaTimerCoordinator.resolveProtectedPackages(appContext)

    private fun currentSuppressedPackages(): Set<String> {
        val state = uiState.value
        val s = state.settings
        return SocialMediaTimerEngine.resolveSuppressedNotificationPackages(
            hiddenKeys = s.hiddenKeys,
            dailyUsedSeconds = state.socialDailyUsageSeconds,
            dailyCapMinutes = s.socialTimerDailyCapMinutes,
            monitoredPackages = s.socialTimerPackages,
            explicitlyEmpty = s.socialTimerExplicitlyEmpty,
            knownAppPackages = state.visibleApps.mapTo(mutableSetOf()) { it.packageName },
            socialTimerEnabled = s.socialTimerEnabled,
            protectedPackages = protectedCriticalPackages(),
        )
    }

    private fun isPackageBlockedByCap(packageName: String): Boolean {
        val state = uiState.value
        val s = state.settings
        return s.socialTimerEnabled && SocialMediaTimerEngine.isAppBlockedByDailyCap(
            packageName = packageName,
            dailyUsedSeconds = state.socialDailyUsageSeconds,
            dailyCapMinutes = s.socialTimerDailyCapMinutes,
            customPackages = s.socialTimerPackages,
            explicitlyEmpty = s.socialTimerExplicitlyEmpty,
            protectedPackages = protectedCriticalPackages(),
        )
    }

    private fun blockedAppPlaceholder(packageName: String): AppInfo {
        val state = uiState.value
        return state.visibleApps.firstOrNull { it.packageName == packageName }
            ?: state.hiddenApps.firstOrNull { it.packageName == packageName }
            ?: AppInfo(
                packageName = packageName,
                activityName = "",
                originalLabel = packageName.substringAfterLast('.').replaceFirstChar { it.uppercaseChar() },
            )
    }

    fun dismissTimeLimitDialog() {
        _blockedLimitApp.value = null
    }

    fun openSocialTimerSettings() {
        _blockedLimitApp.value = null
        openSettings("FOCUS_SOCIAL_TIMER")
    }

    fun openNotification(item: ActiveNotificationItem) {
        // Refresh daily usage first so stale cap state can never let a notification slip through.
        SocialMediaTimerCoordinator.refreshDailyUsage(appContext)
        if (isPackageBlockedByCap(item.packageName)) {
            ZenithNotificationListenerService.dismissNotification(item.key)
            _blockedLimitApp.value = blockedAppPlaceholder(item.packageName)
            return
        }
        if (item.packageName in currentSuppressedPackages()) {
            ZenithNotificationListenerService.dismissNotification(item.key)
            return
        }
        val s = uiState.value.settings
        if (s.socialTimerBreathPauseEnabled &&
            SocialMediaTimerEngine.isMonitoredApp(item.packageName, s.socialTimerPackages, s.socialTimerExplicitlyEmpty)
        ) {
            pendingBreathPauseBounds = null
            pendingBreathPauseHostViewRef = null
            pendingBreathPauseNotificationKey = item.key
            pendingBreathPauseAppFlow.value = blockedAppPlaceholder(item.packageName)
            return
        }
        val opened = ZenithNotificationListenerService.openNotification(item.key)
        if (!opened) {
            launchPackage(item.packageName)
            return
        }
        openHome()
    }

    fun launchPackage(packageName: String) {
        SocialMediaTimerCoordinator.refreshDailyUsage(appContext)
        if (isPackageBlockedByCap(packageName)) {
            _blockedLimitApp.value = blockedAppPlaceholder(packageName)
            return
        }
        if (packageName in currentSuppressedPackages()) {
            _effects.tryEmit(LauncherEffect.ShowMessage("App is hidden"))
            return
        }
        val s = uiState.value.settings
        if (s.socialTimerBreathPauseEnabled &&
            SocialMediaTimerEngine.isMonitoredApp(packageName, s.socialTimerPackages, s.socialTimerExplicitlyEmpty)
        ) {
            pendingBreathPauseBounds = null
            pendingBreathPauseHostViewRef = null
            pendingBreathPauseNotificationKey = null
            pendingBreathPauseAppFlow.value = blockedAppPlaceholder(packageName)
            return
        }
        if (appRepository.launchPackage(packageName)) {
            openHome()
        }
    }

    fun handleExternalBreathPause(packageName: String) {
        SocialMediaTimerCoordinator.refreshDailyUsage(appContext)
        if (isPackageBlockedByCap(packageName)) {
            _blockedLimitApp.value = blockedAppPlaceholder(packageName)
            return
        }
        pendingBreathPauseBounds = null
        pendingBreathPauseHostViewRef = null
        pendingBreathPauseNotificationKey = null
        pendingBreathPauseAppFlow.value = blockedAppPlaceholder(packageName)
    }

    fun handleExternalBlockedLimit(packageName: String) {
        SocialMediaTimerCoordinator.refreshDailyUsage(appContext)
        _blockedLimitApp.value = blockedAppPlaceholder(packageName)
    }

    fun dismissNotification(key: String) = ZenithNotificationListenerService.dismissNotification(key)
    fun clearAllNotifications() = ZenithNotificationListenerService.clearAllNotifications()

    fun removeRecentApp(componentKey: String) {
        viewModelScope.launch { settingsRepository.removeRecentApp(componentKey) }
    }

    fun clearRecentApps() {
        viewModelScope.launch {
            settingsRepository.clearRecentApps()
            _effects.tryEmit(LauncherEffect.ShowMessage("Cleared recent apps"))
        }
    }

    fun onSearchQueryChange(newQuery: String) {
        searchQuery.value = newQuery
        searchInputState.value = newQuery to searchInputState.value.second
        updateSearchDependentState(newQuery)
        scheduleAutoLaunchIfSettled(newQuery)
    }

    fun onSearchCompositionChange(composing: Boolean) {
        if (searchImeComposing == composing) return
        searchImeComposing = composing
        if (!composing) {
            scheduleAutoLaunchIfSettled(searchQuery.value)
        } else {
            autoLaunchJob?.cancel()
        }
    }

    private fun clearSearchQueryForSurfaceReset() {
        autoLaunchJob?.cancel()
        contactsSearchJob?.cancel()
        searchImeComposing = false
        searchQuery.value = ""
        searchInputState.value = "" to (searchInputState.value.second + 1L)
        spotlightContactsFlow.value = emptyList()
    }

    private fun setExternalSearchQuery(newQuery: String) {
        autoLaunchJob?.cancel()
        contactsSearchJob?.cancel()
        searchImeComposing = false
        searchQuery.value = newQuery
        searchInputState.value = newQuery to (searchInputState.value.second + 1L)
        if (newQuery.isBlank()) {
            spotlightContactsFlow.value = emptyList()
        }
    }

    private fun updateSearchDependentState(newQuery: String) {
        val trimmed = newQuery.trim()
        contactsSearchJob?.cancel()
        spotlightContactsFlow.value = emptyList()
        if (trimmed.length >= 2) {
            contactsSearchJob = viewModelScope.launch {
                delay(120L)
                val matches = withContext(Dispatchers.IO) {
                    val pool = cachedSearchableContacts.ifEmpty {
                        smartCardsRepository.loadSearchableContacts().also { cachedSearchableContacts = it }
                    }
                    SpotlightEngine.searchContacts(trimmed, pool, limit = 4)
                }
                spotlightContactsFlow.value = matches
            }
        } else {
            spotlightContactsFlow.value = emptyList()
        }
    }

    private fun scheduleAutoLaunchIfSettled(query: String) {
        autoLaunchJob?.cancel()
        val initialState = uiState.value
        if (!shouldScheduleSearchAutoLaunch(
                autoLaunchEnabled = initialState.settings.autoLaunchSingleResult,
                activeOverlay = initialState.activeOverlay,
                isComposing = searchImeComposing,
                query = query,
                spotlightAnswer = SpotlightEngine.evaluate(query),
                spotlightSettings = SpotlightEngine.searchSettings(query),
                spotlightNotes = SpotlightEngine.searchNotes(query, initialState.settings.quickNotes),
                spotlightContacts = spotlightContactsFlow.value,
            )
        ) {
            return
        }

        autoLaunchJob = viewModelScope.launch {
            delay(450L)
            if (searchImeComposing || searchQuery.value != query) return@launch
            val state = uiState.value
            if (!shouldScheduleSearchAutoLaunch(
                    autoLaunchEnabled = state.settings.autoLaunchSingleResult,
                    activeOverlay = state.activeOverlay,
                    isComposing = searchImeComposing,
                    query = query,
                    spotlightAnswer = SpotlightEngine.evaluate(query),
                    spotlightSettings = SpotlightEngine.searchSettings(query),
                    spotlightNotes = SpotlightEngine.searchNotes(query, state.settings.quickNotes),
                    spotlightContacts = state.spotlightContacts,
                )
            ) {
                return@launch
            }
            val matches = withContext(Dispatchers.Default) {
                FuzzyMatcher.filterAndRank(state.visibleApps, query)
            }
            if (!searchImeComposing && searchQuery.value == query && matches.size == 1) {
                launchApp(matches.first().app)
            }
        }
    }

    fun launchTopSearchMatch() {
        val submittedState = uiState.value
        val submittedQuery = searchQuery.value
        viewModelScope.launch {
            val top = if (submittedQuery.isBlank()) {
                submittedState.drawerResults.firstOrNull()?.app
            } else {
                withContext(Dispatchers.Default) {
                    FuzzyMatcher.filterAndRank(submittedState.visibleApps, submittedQuery).firstOrNull()?.app
                }
            }
            if (searchQuery.value != submittedQuery) return@launch
            if (top != null) {
                launchApp(top)
            } else {
                val q = submittedQuery.trim()
                if (q.isNotEmpty() && SpotlightEngine.evaluate(submittedQuery) == null) {
                    openWebSearch(q)
                }
            }
        }
    }

    fun callPhoneNumber(phone: String) {
        appRepository.callPhoneNumber(phone)
        openHome()
    }

    fun sendSmsToPhoneNumber(phone: String) {
        appRepository.sendSmsToPhoneNumber(phone)
        openHome()
    }

    fun openWhatsAppForPhoneNumber(phone: String) {
        appRepository.openWhatsAppForPhoneNumber(phone)
        openHome()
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
                setExternalSearchQuery(cmd.query)
                updateSearchDependentState(cmd.query)
            }
        }
    }

    fun openVoiceAssistantFallback() = appRepository.openVoiceAssistantFallback()
    fun openGeminiAssistant() = appRepository.openGeminiAssistant()

    fun openPowerMenuNow() {
        if (!ZenithAccessibilityService.openPowerDialog()) {
            _effects.tryEmit(LauncherEffect.PromptAccessibilityService)
        }
    }

    fun showToastMessage(message: String) {
        _effects.tryEmit(LauncherEffect.ShowMessage(message))
    }

    fun isAppBiometricallyLocked(app: AppInfo): Boolean {
        val locked = uiState.value.settings.lockedAppPackages
        return app.componentKey in locked || app.packageName in locked
    }

    fun launchApp(
        app: AppInfo,
        sourceBounds: android.graphics.Rect? = null,
        hostView: android.view.View? = null,
        bypassBreathPause: Boolean = false,
    ) {
        val s = uiState.value.settings
        if (isPackageBlockedByCap(app.packageName)) {
            ZenithNotificationListenerService.syncSuppressedPackages(currentSuppressedPackages())
            _blockedLimitApp.value = app
            return
        }
        if (!bypassBreathPause &&
            s.socialTimerBreathPauseEnabled &&
            SocialMediaTimerEngine.isMonitoredApp(app.packageName, s.socialTimerPackages, s.socialTimerExplicitlyEmpty)
        ) {
            pendingBreathPauseBounds = sourceBounds
            pendingBreathPauseHostViewRef = hostView?.let { java.lang.ref.WeakReference(it) }
            pendingBreathPauseAppFlow.value = app
            return
        }
        launchAppImmediate(app, sourceBounds, hostView)
    }

    fun confirmBreathPauseLaunch() {
        val app = pendingBreathPauseAppFlow.value ?: return
        val bounds = pendingBreathPauseBounds
        val host = pendingBreathPauseHostViewRef?.get()
        val notifKey = pendingBreathPauseNotificationKey
        dismissBreathPause()
        SocialMediaTimerCoordinator.refreshDailyUsage(appContext)
        if (isPackageBlockedByCap(app.packageName)) {
            ZenithNotificationListenerService.syncSuppressedPackages(currentSuppressedPackages())
            _blockedLimitApp.value = app
            return
        }
        SocialMediaTimerCoordinator.markBreathPauseApproved(app.packageName)
        if (notifKey != null) {
            if (ZenithNotificationListenerService.openNotification(notifKey)) {
                openHome()
                return
            }
        }
        launchAppImmediate(app, bounds, host)
    }

    fun dismissBreathPause() {
        pendingBreathPauseAppFlow.value = null
        pendingBreathPauseBounds = null
        pendingBreathPauseHostViewRef = null
        pendingBreathPauseNotificationKey = null
    }

    private fun launchAppImmediate(
        app: AppInfo,
        sourceBounds: android.graphics.Rect?,
        hostView: android.view.View?,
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
        launchPackage(pkg)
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

    fun toggleFavorite(app: AppInfo) = viewModelScope.launch {
        settingsRepository.toggleFavorite(app.componentKey)
    }

    fun toggleAppBiometricLock(app: AppInfo) = viewModelScope.launch {
        settingsRepository.toggleLockedAppPackage(app.componentKey)
        val nowLocked = !isAppBiometricallyLocked(app)
        _effects.tryEmit(
            LauncherEffect.ShowMessage(
                if (nowLocked) "Locked ${app.displayLabel} with biometrics" else "Unlocked ${app.displayLabel}"
            )
        )
    }

    fun moveFavoriteUp(app: AppInfo) = viewModelScope.launch {
        settingsRepository.moveFavorite(app.componentKey, -1)
    }

    fun moveFavoriteDown(app: AppInfo) = viewModelScope.launch {
        settingsRepository.moveFavorite(app.componentKey, +1)
    }

    fun hideApp(app: AppInfo) {
        selectedAppForSheet.value = null
        val protectedPkgs = protectedCriticalPackages()
        if (SocialMediaTimerEngine.isCriticalPackage(app.packageName, protectedPkgs)) {
            _effects.tryEmit(LauncherEffect.ShowMessage("${app.displayLabel} is protected and can't be hidden"))
            return
        }
        viewModelScope.launch {
            settingsRepository.hideApp(app.componentKey, protectedPkgs)
            _effects.tryEmit(LauncherEffect.ShowMessage("Hidden ${app.displayLabel}"))
        }
    }

    fun unhideApp(app: AppInfo) = viewModelScope.launch {
        settingsRepository.unhideApp(app.componentKey)
    }

    fun renameApp(app: AppInfo, newName: String?) {
        renameDialogApp.value = null
        viewModelScope.launch {
            settingsRepository.renameApp(app.componentKey, newName)
        }
    }

    fun openAppInfo(app: AppInfo) {
        selectedAppForSheet.value = null
        appRepository.openAppInfo(app)
    }

    fun uninstallApp(app: AppInfo) {
        selectedAppForSheet.value = null
        appRepository.uninstallApp(app)
    }

    fun openClock() = appRepository.openClockApp()
    fun openCalendar() = appRepository.openCalendarApp()
    fun openDefaultLauncherSettings() = appRepository.openDefaultLauncherSettings()
    fun openAccessibilitySettings() = appRepository.openAccessibilitySettings()
    fun openOverlaySettings() = appRepository.openOverlaySettings()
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
                if (!ZenithAccessibilityService.expandNotifications()) {
                    _effects.tryEmit(LauncherEffect.PromptAccessibilityService)
                }
            }
            GestureAction.APP_SWITCHER -> {
                openSystemRecentsFallback()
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

    private val _showSetupWalkthroughReplay = MutableStateFlow(false)
    val showSetupWalkthroughReplay: StateFlow<Boolean> = _showSetupWalkthroughReplay

    fun openSetupWalkthroughReplay() {
        _showSetupWalkthroughReplay.value = true
    }

    fun saveSetupProfileDraft(name: String, month: Int, day: Int, birthYear: Int) {
        viewModelScope.launch {
            if (name.isNotBlank()) settingsRepository.setOwnerName(name)
            if (month in 1..12 && day in 1..31) {
                settingsRepository.setOwnerBirthday(month, day)
                settingsRepository.setLastOwnerBirthdayCelebratedYear(0)
                hydrationRepository.seedDobFromOwnerBirthday(month, day, birthYear)
                hydrationTickFlow.value += 1
            }
        }
    }

    // First-Install Welcome Onboarding (Name & Birthday + optional Birth Year for Hydration)
    fun completeOnboarding(name: String, month: Int, day: Int, birthYear: Int) {
        viewModelScope.launch {
            if (name.isNotBlank()) settingsRepository.setOwnerName(name)
            if (month in 1..12 && day in 1..31) {
                settingsRepository.setOwnerBirthday(month, day)
                settingsRepository.setLastOwnerBirthdayCelebratedYear(0)
                hydrationRepository.seedDobFromOwnerBirthday(month, day, birthYear)
                hydrationTickFlow.value += 1
            }
            settingsRepository.setOnboardingCompleted(true)
            settingsRepository.setSetupWalkthroughVersion(CURRENT_SETUP_WALKTHROUGH_VERSION)
            _showSetupWalkthroughReplay.value = false
            _effects.tryEmit(
                LauncherEffect.ShowMessage(
                    if (name.isNotBlank()) "Welcome to Zenith, $name!" else "Welcome to Zenith Launcher!"
                )
            )
        }
    }

    fun skipOnboarding() {
        viewModelScope.launch {
            settingsRepository.setOnboardingCompleted(true)
            settingsRepository.setSetupWalkthroughVersion(CURRENT_SETUP_WALKTHROUGH_VERSION)
            _showSetupWalkthroughReplay.value = false
        }
    }

    fun completeSetupWalkthrough() {
        viewModelScope.launch {
            settingsRepository.setOnboardingCompleted(true)
            settingsRepository.setSetupWalkthroughVersion(CURRENT_SETUP_WALKTHROUGH_VERSION)
            _showSetupWalkthroughReplay.value = false
        }
    }

    companion object {
        const val CURRENT_SETUP_WALKTHROUGH_VERSION = 2
    }

    // Quick Notes 2.0 (timestamps, inline edit, pin-to-top, undo)
    fun addQuickNote(text: String) = viewModelScope.launch { settingsRepository.addQuickNote(text) }
    fun toggleQuickNote(id: String) = viewModelScope.launch { settingsRepository.toggleQuickNote(id) }
    fun editQuickNote(id: String, newText: String) = viewModelScope.launch { settingsRepository.updateQuickNoteText(id, newText) }
    fun togglePinQuickNote(id: String) = viewModelScope.launch { settingsRepository.togglePinQuickNote(id) }
    fun deleteQuickNote(id: String) = viewModelScope.launch { settingsRepository.deleteQuickNote(id) }
    fun clearCompletedNotes() = viewModelScope.launch { settingsRepository.clearCompletedNotes() }
    fun restoreQuickNotes(snapshot: List<QuickNote>) = viewModelScope.launch { settingsRepository.restoreQuickNotes(snapshot) }

    // Folders & Pro Drag-and-Drop
    fun openFolder(folder: ResolvedFolder) { openFolderId.value = folder.id }
    fun closeFolder() { openFolderId.value = null }
    fun openFolderPickerForApp(app: AppInfo) {
        selectedAppForSheet.value = null
        folderPickerApp.value = app
    }
    fun dismissFolderPicker() { folderPickerApp.value = null }
    fun openCreateFolderDialog(seedApp: AppInfo? = null, onHomePage: Boolean = true) {
        selectedAppForSheet.value = null
        folderPickerApp.value = null
        val seeds = if (seedApp != null) listOf(seedApp) else emptyList()
        val suggested = seedApp?.let { AppCategorizer.categoryForApp(it) } ?: ""
        createFolderState.value = FolderCreationSession(
            seedApps = seeds,
            suggestedName = suggested,
            onHomePage = onHomePage,
            fromDragMerge = false,
        )
    }
    fun dismissCreateFolderDialog() { createFolderState.value = null }
    fun openEditFolderApps(folder: ResolvedFolder) { editingFolderId.value = folder.id }
    fun dismissEditFolderApps() { editingFolderId.value = null }

    fun createFolder(
        name: String,
        appKeys: List<String>,
        onHomePage: Boolean = true,
        appearance: com.zenith.launcher.model.FolderAppearance = com.zenith.launcher.model.FolderAppearance(),
    ) {
        createFolderState.value = null
        viewModelScope.launch {
            settingsRepository.createFolder(name, appKeys, onHomePage, appearance)
            _effects.tryEmit(LauncherEffect.ShowMessage("Created folder \"$name\""))
        }
    }

    fun updateFolder(
        folderId: String,
        name: String,
        appKeys: List<String>,
        onHomePage: Boolean,
        appearance: com.zenith.launcher.model.FolderAppearance,
    ) {
        editingFolderId.value = null
        viewModelScope.launch {
            settingsRepository.updateFolder(folderId, name, appKeys, onHomePage, appearance)
            _effects.tryEmit(LauncherEffect.ShowMessage("Updated \"$name\""))
        }
    }

    fun groupTwoAppsIntoFolder(draggedApp: AppInfo, targetApp: AppInfo, onHomePage: Boolean) {
        val suggestedName = AppCategorizer.suggestNameForPair(targetApp, draggedApp)
        selectedAppForSheet.value = null
        folderPickerApp.value = null
        createFolderState.value = FolderCreationSession(
            seedApps = listOf(targetApp, draggedApp),
            suggestedName = suggestedName,
            onHomePage = onHomePage,
            fromDragMerge = true,
        )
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
        viewModelScope.launch { settingsRepository.updateFolderApps(folderId, appKeys) }
    }

    fun renameFolder(folderId: String, newName: String) = viewModelScope.launch {
        settingsRepository.renameFolder(folderId, newName)
    }

    fun setFolderOnHomePage(folderId: String, onHomePage: Boolean) = viewModelScope.launch {
        settingsRepository.setFolderOnHomePage(folderId, onHomePage)
    }

    fun deleteFolder(folder: ResolvedFolder) {
        if (openFolderId.value == folder.id) openFolderId.value = null
        if (editingFolderId.value == folder.id) editingFolderId.value = null
        viewModelScope.launch {
            settingsRepository.deleteFolder(folder.id)
            _effects.tryEmit(LauncherEffect.ShowMessage("Ungrouped \"${folder.name}\""))
        }
    }

    fun reorderHomePageItems(orderedStableKeys: List<String>) = viewModelScope.launch {
        settingsRepository.setHomeOrderKeys(orderedStableKeys)
    }

    fun reorderSecondaryPageItems(pageIndex: Int, orderedPageStableKeys: List<String>) {
        val pages = uiState.value.secondaryPages
        if (pageIndex !in pages.indices) return
        val combined = mutableListOf<String>()
        pages.forEachIndexed { idx, items ->
            if (idx == pageIndex) combined += orderedPageStableKeys
            else combined += items.map { it.stableKey }
        }
        viewModelScope.launch { settingsRepository.setSecondaryOrderKeys(combined) }
    }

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
                fromPageIndex >= 1 && targetPage >= 1 -> {
                    val pages = uiState.value.secondaryPages
                    val fromSec = fromPageIndex - 1
                    val toSec = targetPage - 1
                    if (fromSec in pages.indices && toSec in pages.indices) {
                        val mutablePages = pages.map { p -> p.map { it.stableKey }.toMutableList() }
                        if (mutablePages[fromSec].remove(item.stableKey)) {
                            if (direction > 0) mutablePages[toSec].add(0, item.stableKey)
                            else mutablePages[toSec].add(item.stableKey)
                            settingsRepository.setSecondaryOrderKeys(mutablePages.flatten())
                        }
                    }
                }
            }
        }
        return targetPage
    }

    // Conversation Assistant
    fun openConversationAssistant(context: SharedAssistantContext = SharedAssistantContext()) {
        sharedAssistantContextFlow.value = context
    }

    fun canDraftReply(item: ActiveNotificationItem): Boolean {
        val settings = assistantStore.currentSettings
        return AssistantPrivacyGuard.shouldAllowPackage(item.packageName, settings.allowedPackages, settings.enabled)
    }

    fun draftReply(item: ActiveNotificationItem) {
        if (!canDraftReply(item)) return
        val thread = ZenithNotificationListenerService.assistantThreadBuffer
            .threadFor(item.packageName, item.key, assistantStore.currentSettings.contextDepth)
            .ifEmpty { listOf(ChatMessage(MessageSender.OTHER, item.text, item.postTimeMs)) }
        openConversationAssistant(
            SharedAssistantContext(
                conversationLines = thread,
                sourceLabel = if (item.title.isNotEmpty()) "Reply to ${item.title}" else "Draft Reply",
            ),
        )
    }

    fun dismissConversationAssistant() {
        sharedAssistantContextFlow.value = null
    }

    fun updateAssistantSettings(transform: (AssistantSettings) -> AssistantSettings) {
        assistantStore.updateSettings(transform)
        val updated = assistantStore.currentSettings
        ZenithNotificationListenerService.assistantThreadBuffer.retainAllowed(updated)
        if (updated.enabled && !ZenithAccessibilityService.isRunning) {
            _effects.tryEmit(LauncherEffect.PromptAccessibilityService)
        }
    }

    fun saveAssistantApiKey(rawKey: String) {
        assistantStore.saveApiKey(rawKey)
        _effects.tryEmit(LauncherEffect.ShowMessage("API key encrypted in Android Keystore"))
    }

    fun clearAssistantApiKey() {
        assistantStore.clearApiKey()
        _effects.tryEmit(LauncherEffect.ShowMessage("Cleared saved API key"))
    }

    fun getAssistantEngine(): MessageAssistantEngine =
        ConversationAssistantCoordinator.getEngine(appContext)

    fun canDrawOverlays(): Boolean =
        ConversationAssistantCoordinator.canDrawOverlays(appContext)

    // Smart Adaptive Hydration Module
    fun updateHydrationProfile(transform: (UserHydrationProfile) -> UserHydrationProfile) {
        hydrationRepository.updateProfile(transform)
        hydrationTickFlow.value += 1
        syncHydrationAlarms()
    }

    fun logHydrationWater(amountMl: Int) {
        hydrationRepository.recordSlotDone(amountMl = amountMl)
        hydrationTickFlow.value += 1
        HydrationReminderManager.cancelGraceFallback(appContext)
        HydrationReminderManager.dismissNotifications(appContext)
        syncHydrationAlarms()
        val unit = hydrationRepository.currentProfile.unit
        _effects.tryEmit(
            LauncherEffect.ShowMessage("Logged ${com.zenith.launcher.health.hydration.HydrationCalculator.formatVolume(amountMl, unit)} of water")
        )
    }

    fun skipNextHydrationSlot() {
        val missedMl = uiState.value.hydrationSnapshot.plan.nextSuggestedMl
            ?: hydrationRepository.currentProfile.vesselSmallMl
        hydrationRepository.recordSlotSkipped(missedMl = missedMl)
        hydrationTickFlow.value += 1
        HydrationReminderManager.dismissNotifications(appContext)
        syncHydrationAlarms(justSkipped = true)
        _effects.tryEmit(LauncherEffect.ShowMessage("Skipped interval — safely recalculated remaining reminders"))
    }

    fun submitHydrationCheckIn(totalMl: Int, lastDrinkMinutesAgo: Int) {
        hydrationRepository.setTodayTotalFromCheckIn(totalMl, lastDrinkMinutesAgo)
        hydrationTickFlow.value += 1
        HydrationReminderManager.cancelGraceFallback(appContext)
        HydrationReminderManager.dismissNotifications(appContext)
        syncHydrationAlarms()
        _effects.tryEmit(LauncherEffect.ShowMessage("Updated today's sleep-safe hydration pace"))
    }

    fun toggleHydrationModifier(modifier: LifestyleModifier) {
        hydrationRepository.updateProfile { p ->
            val next = if (modifier in p.activeModifiers) p.activeModifiers - modifier else p.activeModifiers + modifier
            p.copy(activeModifiers = next)
        }
        hydrationTickFlow.value += 1
        syncHydrationAlarms()
    }

    fun removeHydrationLog(id: String) {
        hydrationRepository.removeLog(id)
        hydrationTickFlow.value += 1
        syncHydrationAlarms()
    }

    fun openHydrationCheckIn() {
        hydrationRepository.reloadFromDisk()
        hydrationTickFlow.value += 1
        showHydrationCheckInFlow.value = true
    }

    fun dismissHydrationCheckIn() {
        showHydrationCheckInFlow.value = false
    }

    private fun syncHydrationAlarms(justSkipped: Boolean = false) {
        val profile = hydrationRepository.currentProfile
        val logs = hydrationRepository.todayLogsFlow.value
        val cal = Calendar.getInstance()
        val nowMin = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
        val lastLog = logs.maxByOrNull { it.timestampMillis }
        val lastAgoMin = lastLog?.let {
            ((System.currentTimeMillis() - it.timestampMillis) / 60_000L).toInt().coerceAtLeast(0)
        }
        val weather = weatherRepository.weatherState.value
        val freshPlan = HydrationScheduler.buildPlan(
            profile = profile,
            consumedMl = logs.sumOf { it.amountMl },
            nowMinuteOfDay = nowMin,
            lastDrinkMinutesAgo = lastAgoMin,
            lastDrinkAmountMl = lastLog?.amountMl ?: 0,
            temperatureC = weather.temperatureC,
            humidityPercent = weather.humidityPercent,
            skippedCountToday = hydrationRepository.skippedCountToday(),
            justSkipped = justSkipped || hydrationRepository.wasSkippedRecently(),
            baselineCheckInCompletedToday = hydrationRepository.isBaselineCompletedToday(),
        )
        HydrationReminderManager.syncSchedules(appContext, profile, freshPlan)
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
            settingsRepository.restoreFromBackup(parsed, protectedCriticalPackages())
            _effects.tryEmit(LauncherEffect.ShowMessage("Restored Zenith layout & settings"))
        }
    }

    // Settings updates
    fun setThemeMode(mode: ThemeMode) = viewModelScope.launch { settingsRepository.setThemeMode(mode) }
    fun setUseDynamicColor(enabled: Boolean) = viewModelScope.launch { settingsRepository.setUseDynamicColor(enabled) }
    fun setLiquidGlassEnabled(enabled: Boolean) = viewModelScope.launch { settingsRepository.setLiquidGlassEnabled(enabled) }
    fun setGlassIconStyle(style: GlassIconStyle) = viewModelScope.launch { settingsRepository.setGlassIconStyle(style) }
    fun setAppIconShape(shape: AppIconShape) = viewModelScope.launch { settingsRepository.setAppIconShape(shape) }
    fun setGlassFrostLevel(level: Float) = viewModelScope.launch { settingsRepository.setGlassFrostLevel(level) }
    fun setDynamicSkyAccent(enabled: Boolean) = viewModelScope.launch { settingsRepository.setDynamicSkyAccent(enabled) }
    fun setIconPackPackage(packPackage: String) = viewModelScope.launch {
        appRepository.setActiveIconPack(packPackage)
        settingsRepository.setIconPackPackage(packPackage)
    }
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
    fun setShowSmartGlassCard(enabled: Boolean) = viewModelScope.launch { settingsRepository.setShowSmartGlassCard(enabled) }
    fun setShowWorkProfileApps(enabled: Boolean) = viewModelScope.launch { settingsRepository.setShowWorkProfileApps(enabled) }
    fun setShowHydrationHomeCard(enabled: Boolean) = viewModelScope.launch { settingsRepository.setShowHydrationHomeCard(enabled) }
    fun setShowQuickNotesWidget(enabled: Boolean) = viewModelScope.launch { settingsRepository.setShowQuickNotesWidget(enabled) }
    fun setShowFrequentAppsDock(enabled: Boolean) = viewModelScope.launch { settingsRepository.setShowFrequentAppsDock(enabled) }
    fun setShowNowPlayingPill(enabled: Boolean) = viewModelScope.launch { settingsRepository.setShowNowPlayingPill(enabled) }
    fun setShowNotificationDots(enabled: Boolean) = viewModelScope.launch { settingsRepository.setShowNotificationDots(enabled) }
    fun setShowUnreadBadgeCount(enabled: Boolean) = viewModelScope.launch { settingsRepository.setShowUnreadBadgeCount(enabled) }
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
    fun setAutoFocusScheduleEnabled(enabled: Boolean) = viewModelScope.launch {
        settingsRepository.setAutoFocusScheduleEnabled(enabled)
        if (enabled) refreshSmartCardsAndStatus()
    }
    fun setWorkFocusHours(startHour: Int, endHour: Int) = viewModelScope.launch {
        settingsRepository.setWorkFocusHours(startHour, endHour)
    }
    fun setWindDownHours(startHour: Int, endHour: Int) = viewModelScope.launch {
        settingsRepository.setWindDownHours(startHour, endHour)
    }
    fun setControlCenterEnabled(enabled: Boolean) = viewModelScope.launch { settingsRepository.setControlCenterEnabled(enabled) }
    fun setCustomAppSwitcherEnabled(enabled: Boolean) = viewModelScope.launch { settingsRepository.setCustomAppSwitcherEnabled(enabled) }
    fun setGestureHapticsEnabled(enabled: Boolean) = viewModelScope.launch { settingsRepository.setGestureHapticsEnabled(enabled) }
    fun setLockHiddenVault(enabled: Boolean) = viewModelScope.launch { settingsRepository.setLockHiddenVault(enabled) }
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
    fun setSocialTimerDailyCapMinutes(minutes: Int) = viewModelScope.launch {
        settingsRepository.setSocialTimerDailyCapMinutes(minutes)
    }
    fun setSocialTimerBreathPauseEnabled(enabled: Boolean) = viewModelScope.launch {
        settingsRepository.setSocialTimerBreathPauseEnabled(enabled)
    }
    fun setSocialTimerPackages(packages: Set<String>) = viewModelScope.launch {
        settingsRepository.setSocialTimerPackages(
            packages = packages,
            explicitlyEmpty = packages.isEmpty(),
            protectedPackages = protectedCriticalPackages(),
        )
    }

    // Birthdays: Contact Wishes, Automatic SMS & Owner First-Unlock Celebration
    fun refreshBirthdays() {
        viewModelScope.launch {
            birthdayMessagingAppsFlow.value = birthdayRepository.loadAvailableMessagingApps()
            val contactsGranted = birthdayRepository.hasContactsPermission()
            hasContactsPermissionFlow.value = contactsGranted
            hasSmsPermissionFlow.value = birthdayRepository.hasSmsPermission()
            canScheduleExactAlarmsFlow.value = birthdayRepository.canScheduleExactAlarms()

            if (!contactsGranted) {
                contactBirthdaysFlow.value = emptyList()
                return@launch
            }
            val currentSettings = uiState.value.settings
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
                customWishChannels = currentSettings.contactBirthdayChannels,
                sentYearsByContact = mergedSentYears,
            )
            contactBirthdaysFlow.value = contacts

            if (currentSettings.onboardingCompleted && currentSettings.ownerBirthdayMonth == 0) {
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

    fun openExactAlarmSettings() = birthdayRepository.openExactAlarmSettings()

    fun openZenithAppInfoSettings() {
        val intent = android.content.Intent(
            android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            android.net.Uri.parse("package:${appContext.packageName}"),
        ).apply {
            addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { appContext.startActivity(intent) }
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
        if (birthdayMessagingAppsFlow.value.isEmpty()) {
            viewModelScope.launch {
                birthdayMessagingAppsFlow.value = birthdayRepository.loadAvailableMessagingApps()
            }
        }
        selectedBirthdayForWishFlow.value = contact
    }

    fun openBirthdayWishById(
        contactId: String,
        fallbackName: String,
        directOpenApp: Boolean = false,
    ) {
        viewModelScope.launch {
            refreshBirthdayPermissions()
            if (birthdayMessagingAppsFlow.value.isEmpty()) {
                birthdayMessagingAppsFlow.value = birthdayRepository.loadAvailableMessagingApps()
            }
            if (contactBirthdaysFlow.value.isEmpty() && birthdayRepository.hasContactsPermission()) {
                val s = uiState.value.settings
                contactBirthdaysFlow.value = birthdayRepository.loadContactBirthdays(
                    customWishTimes = s.contactBirthdayWishTimes,
                    customWishMessages = s.contactBirthdayMessages,
                    customWishChannels = s.contactBirthdayChannels,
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
            if (directOpenApp) {
                val settings = uiState.value.settings
                val channelId = (match.preferredChannel ?: settings.birthdayDefaultChannel)
                    .ifBlank { com.zenith.launcher.util.BirthdayEngine.CHANNEL_SMS_AUTO }
                val draft = com.zenith.launcher.util.BirthdayEngine.resolveWishMessage(
                    contactName = match.displayName,
                    customMessage = match.customWishMessage,
                    contactKey = match.contactId,
                )
                val opened = birthdayRepository.sendWishViaApp(
                    contact = match,
                    message = draft,
                    channelId = channelId,
                )
                if (!opened) {
                    openHome()
                    selectedBirthdayForWishFlow.value = match
                }
            } else {
                openHome()
                selectedBirthdayForWishFlow.value = match
            }
        }
    }

    private val _pendingBirthdaySnooze = MutableStateFlow<Pair<String, String>?>(null)
    val pendingBirthdaySnooze: StateFlow<Pair<String, String>?> = _pendingBirthdaySnooze.asStateFlow()

    fun openBirthdaySnoozePicker(contactId: String, fallbackName: String) {
        val resolvedName = uiState.value.contactBirthdays
            .firstOrNull { it.contactId == contactId }?.displayName
            ?: fallbackName.ifBlank { "Friend" }
        openHome()
        _pendingBirthdaySnooze.value = contactId to resolvedName
    }

    fun dismissBirthdaySnoozePicker() {
        _pendingBirthdaySnooze.value = null
    }

    fun snoozeBirthdayReminder(contactId: String, contactName: String, minutes: Int) {
        _pendingBirthdaySnooze.value = null
        val triggerAtMillis = com.zenith.launcher.service.BirthdayReminderManager.scheduleSnoozeReminder(
            context = appContext,
            contactId = contactId,
            contactName = contactName,
            snoozeMinutes = minutes,
        )
        val cal = Calendar.getInstance().apply { timeInMillis = triggerAtMillis }
        val timeLabel = com.zenith.launcher.service.ScheduledRebootManager.formatScheduleTime(
            hour = cal.get(Calendar.HOUR_OF_DAY),
            minute = cal.get(Calendar.MINUTE),
            use24Hour = uiState.value.settings.use24HourClock,
        )
        _effects.tryEmit(
            LauncherEffect.ShowMessage("Snoozed $contactName's birthday reminder for $minutes min ($timeLabel)"),
        )
    }

    fun dismissBirthdayWishDialog() { selectedBirthdayForWishFlow.value = null }

    fun sendBirthdayViaChannel(
        contact: com.zenith.launcher.util.ContactBirthday,
        message: String,
        channelId: String,
    ) {
        val trimmed = message.trim()
        if (trimmed.isEmpty()) return
        val effective = channelId.ifBlank { com.zenith.launcher.util.BirthdayEngine.CHANNEL_SMS_AUTO }
        if (effective == com.zenith.launcher.util.BirthdayEngine.CHANNEL_SMS_AUTO) {
            sendBirthdaySms(contact, trimmed)
            return
        }
        selectedBirthdayForWishFlow.value = null
        val ok = birthdayRepository.sendWishViaApp(contact, trimmed, effective)
        val appLabel = birthdayRepository.resolveChannelLabel(effective, uiState.value.birthdayMessagingApps)
        if (ok) {
            _effects.tryEmit(
                LauncherEffect.ShowMessage("Opened $appLabel with ${contact.displayName}'s wish — tap Send inside $appLabel"),
            )
        } else {
            _effects.tryEmit(LauncherEffect.ShowMessage("Unable to open $appLabel"))
        }
    }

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
            val queued = birthdayRepository.sendSmsDirect(
                contactId = contact.contactId,
                contactName = contact.displayName,
                phoneNumber = phone,
                message = trimmed,
                allowResendSameYear = true,
            )
            if (queued) {
                // Do NOT mark Sent ✓ yet — BirthdayReminderManager.smsStatusEvents confirms Sent ✓
                // only when the carrier reports Activity.RESULT_OK!
                _effects.tryEmit(LauncherEffect.ShowMessage("Sending Birthday SMS to ${contact.displayName}…"))
                return
            }
        }
        birthdayRepository.sendSmsWish(phone, trimmed)
        _effects.tryEmit(LauncherEffect.ShowMessage("Opened Messages — tap Send to deliver"))
    }

    fun sendBirthdayWhatsApp(contact: com.zenith.launcher.util.ContactBirthday, message: String) {
        selectedBirthdayForWishFlow.value = null
        birthdayRepository.sendWhatsAppWish(contact.phoneNumber, message)
        _effects.tryEmit(LauncherEffect.ShowMessage("Opened WhatsApp — tap Send to deliver"))
    }

    fun shareBirthdayWish(message: String, contact: com.zenith.launcher.util.ContactBirthday? = null) {
        selectedBirthdayForWishFlow.value = null
        birthdayRepository.shareWish(message)
    }

    fun callBirthdayContact(contact: com.zenith.launcher.util.ContactBirthday) {
        val phone = contact.phoneNumber ?: return
        selectedBirthdayForWishFlow.value = null
        birthdayRepository.callContact(phone)
    }

    fun dismissTodaysBirthdayBanner() {
        dismissedBirthdayBannerDayKeyFlow.value = currentDayKey()
    }

    fun resetBirthdayWishSent(contactId: String) = viewModelScope.launch {
        settingsRepository.clearBirthdayWishSentYear(contactId)
        com.zenith.launcher.service.BirthdayReminderManager.clearSentYearForContact(appContext, contactId)
        dismissedBirthdayBannerDayKeyFlow.value = ""
        _effects.tryEmit(LauncherEffect.ShowMessage("Cleared Sent status — scheduled wish is armed again"))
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

    fun setBirthdayDefaultChannel(channelId: String) = viewModelScope.launch {
        settingsRepository.setBirthdayDefaultChannel(channelId)
        val label = birthdayRepository.resolveChannelLabel(channelId, uiState.value.birthdayMessagingApps)
        _effects.tryEmit(LauncherEffect.ShowMessage("Default Birthday app set to $label"))
    }

    fun setContactBirthdayChannel(contactId: String, channelId: String?) = viewModelScope.launch {
        settingsRepository.setContactBirthdayChannel(contactId, channelId)
        // Re-arm if the user explicitly switched messaging app for this contact
        settingsRepository.clearBirthdayWishSentYear(contactId)
        com.zenith.launcher.service.BirthdayReminderManager.clearSentYearForContact(appContext, contactId)
    }

    fun setContactBirthdayAutoSendEnabled(contactId: String, enabled: Boolean) = viewModelScope.launch {
        settingsRepository.setContactBirthdayAutoSendEnabled(contactId, enabled)
        if (enabled) {
            com.zenith.launcher.service.BirthdayReminderManager.clearSentYearForContact(appContext, contactId)
        } else {
            com.zenith.launcher.service.BirthdayReminderManager.cancelContactWishAlarm(appContext, contactId)
        }
    }

    fun setContactCustomWishMessage(contactId: String, message: String) = viewModelScope.launch {
        settingsRepository.setContactCustomWishMessage(contactId, message)
        _effects.tryEmit(LauncherEffect.ShowMessage("Saved Birthday message"))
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
        _effects.tryEmit(LauncherEffect.ShowMessage("Default Birthday notification time set for $formatted"))
    }

    fun setContactCustomWishTime(contactId: String, hour: Int, minute: Int) = viewModelScope.launch {
        settingsRepository.setContactCustomWishTime(contactId, hour, minute)
        // Re-arm today's notification whenever the user schedules a new time!
        settingsRepository.clearBirthdayWishSentYear(contactId)
        com.zenith.launcher.service.BirthdayReminderManager.clearSentYearForContact(appContext, contactId)
        dismissedBirthdayBannerDayKeyFlow.value = ""
        val formatted = com.zenith.launcher.service.ScheduledRebootManager.formatScheduleTime(
            hour = hour,
            minute = minute,
            use24Hour = uiState.value.settings.use24HourClock,
        )
        val isEnabled = contactId in uiState.value.settings.contactBirthdayAutoSendIds
        val msg = if (isEnabled) {
            "Scheduled Birthday notification for $formatted"
        } else {
            "Saved Birthday time ($formatted) — turn on the contact's toggle to get notified"
        }
        _effects.tryEmit(LauncherEffect.ShowMessage(msg))
    }

    private fun currentDayKey(): String {
        val cal = Calendar.getInstance()
        return "${cal.get(Calendar.YEAR)}-${cal.get(Calendar.MONTH) + 1}-${cal.get(Calendar.DAY_OF_MONTH)}"
    }

    fun clearContactCustomWishTime(contactId: String) = viewModelScope.launch {
        settingsRepository.clearContactCustomWishTime(contactId)
    }

    fun setOwnerBirthday(month: Int, day: Int) = viewModelScope.launch {
        settingsRepository.setOwnerBirthday(month, day)
        settingsRepository.setLastOwnerBirthdayCelebratedYear(0)
        if (month in 1..12 && day in 1..31) {
            hydrationRepository.seedDobFromOwnerBirthday(month, day)
            hydrationTickFlow.value += 1
        }
        val label = if (month in 1..12 && day in 1..31) {
            "Your Birthday saved: ${com.zenith.launcher.util.BirthdayEngine.formatMonthDay(month, day)}"
        } else {
            "Your Birthday cleared"
        }
        _effects.tryEmit(LauncherEffect.ShowMessage(label))
    }

    fun setOwnerName(name: String) = viewModelScope.launch { settingsRepository.setOwnerName(name) }

    // OTA App Updates
    fun setAutoCheckUpdates(enabled: Boolean) = viewModelScope.launch { settingsRepository.setAutoCheckUpdates(enabled) }

    fun checkForUpdates(force: Boolean = true, openDialogOnManual: Boolean = force) {
        if (openDialogOnManual) _showUpdateDialog.value = true
        if (force) _dismissedUpdateVersion.value = ""
        viewModelScope.launch { appUpdateRepository.checkForUpdates(force = force) }
    }

    fun openUpdateDialog() { _showUpdateDialog.value = true }
    fun dismissUpdateDialog() { _showUpdateDialog.value = false }
    fun dismissUpdateBanner(versionName: String) { _dismissedUpdateVersion.value = versionName }

    fun downloadUpdate(release: com.zenith.launcher.util.AppUpdateRelease) {
        _showUpdateDialog.value = true
        viewModelScope.launch { appUpdateRepository.downloadUpdate(release) }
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
        val createFolderSession: FolderCreationSession? = null,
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
        val messagingApps: List<com.zenith.launcher.data.BirthdayMessagingApp>,
        val hasContactsPermission: Boolean,
        val hasSmsPermission: Boolean,
        val canScheduleExactAlarms: Boolean,
        val selectedForWish: com.zenith.launcher.util.ContactBirthday?,
        val showOwnerCelebration: Boolean,
        val isBannerDismissedToday: Boolean,
    )

    private data class SmartCardsSnapshot(
        val nextCalendarEvent: NextCalendarEvent?,
        val bluetoothBattery: BluetoothDeviceBattery?,
        val socialDailyUsageSeconds: Long,
        val spotlightContacts: List<SpotlightContact>,
        val installedIconPacks: List<InstalledIconPack>,
        val isDefaultLauncher: Boolean,
    )

    private data class ExtrasSnapshot(
        val smart: SmartCardsSnapshot,
        val hydration: HydrationUiSnapshot,
        val showHydrationCheckIn: Boolean,
        val assistantSettings: AssistantSettings,
        val pendingBreathPauseApp: AppInfo?,
        val sharedAssistantContext: SharedAssistantContext?,
        val requestedSettingsSubmenu: String?,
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
        private val appContext: Context,
        private val appRepository: AppRepository,
        private val settingsRepository: SettingsRepository,
        private val weatherRepository: WeatherRepository,
        private val birthdayRepository: com.zenith.launcher.data.BirthdayRepository,
        private val appUpdateRepository: com.zenith.launcher.data.AppUpdateRepository,
        private val smartCardsRepository: SmartCardsRepository,
        private val assistantStore: SecureAssistantStore,
        private val hydrationRepository: HydrationRepository,
        private val healthConnectHydrationAdapter: HealthConnectHydrationAdapter,
        private val deviceStatusMonitor: DeviceStatusMonitor,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return LauncherViewModel(
                appContext = appContext,
                appRepository = appRepository,
                settingsRepository = settingsRepository,
                weatherRepository = weatherRepository,
                birthdayRepository = birthdayRepository,
                appUpdateRepository = appUpdateRepository,
                smartCardsRepository = smartCardsRepository,
                assistantStore = assistantStore,
                hydrationRepository = hydrationRepository,
                healthConnectAdapter = healthConnectHydrationAdapter,
                deviceStatusMonitor = deviceStatusMonitor,
            ) as T
        }
    }
}
