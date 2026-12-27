package com.zenith.launcher

import android.Manifest
import android.app.Activity
import android.app.KeyguardManager
import android.app.WallpaperManager
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.graphics.Color as AndroidColor
import android.hardware.biometrics.BiometricManager
import android.hardware.biometrics.BiometricPrompt
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.CancellationSignal
import android.speech.RecognizerIntent
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.zenith.launcher.assistant.ChatMessage
import com.zenith.launcher.assistant.ConversationAssistantDialog
import com.zenith.launcher.assistant.MessageSender
import com.zenith.launcher.assistant.SharedAssistantContext
import com.zenith.launcher.data.TiltSensorMonitor
import com.zenith.launcher.health.hydration.HydrationCheckInDialog
import com.zenith.launcher.health.hydration.HydrationHomeCard
import com.zenith.launcher.health.hydration.HydrationReminderManager
import com.zenith.launcher.model.FocusMode
import com.zenith.launcher.model.GestureAction
import com.zenith.launcher.model.WeatherBackdropMode
import com.zenith.launcher.model.WeatherCondition
import com.zenith.launcher.service.ScheduledRebootManager
import com.zenith.launcher.ui.ActiveOverlay
import com.zenith.launcher.ui.LauncherEffect
import com.zenith.launcher.ui.LauncherViewModel
import com.zenith.launcher.ui.components.AmbientLiquidBackdrop
import com.zenith.launcher.ui.components.LocalAppIconShape
import com.zenith.launcher.ui.components.LocalDynamicSkyAccent
import com.zenith.launcher.ui.components.LocalGlassFrostLevel
import com.zenith.launcher.ui.components.LocalGlassTiltState
import com.zenith.launcher.ui.components.LocalGlassWeatherCondition
import com.zenith.launcher.ui.components.LocalIconPackKey
import com.zenith.launcher.ui.components.LocalShowUnreadBadgeCount
import com.zenith.launcher.ui.components.WeatherBackdrop
import com.zenith.launcher.ui.components.resolveActiveWeatherCondition
import com.zenith.launcher.ui.drawer.AppActionsBottomSheet
import com.zenith.launcher.ui.drawer.AppDrawerScreen
import com.zenith.launcher.ui.drawer.RenameAppDialog
import com.zenith.launcher.ui.home.HomeScreen
import com.zenith.launcher.ui.home.LiquidGlassWeatherSheet
import com.zenith.launcher.ui.home.SocialBreathPauseDialog
import com.zenith.launcher.ui.home.TimeLimitReachedDialog
import com.zenith.launcher.ui.setup.FeatureSetupDialog
import com.zenith.launcher.ui.setup.SetupAccent
import com.zenith.launcher.ui.setup.SetupStepSpec
import com.zenith.launcher.ui.setup.SetupWalkthroughOverlay
import com.zenith.launcher.ui.notes.QuickNotesScreen
import com.zenith.launcher.ui.settings.SettingsScreen
import com.zenith.launcher.ui.theme.ZenithTheme
import com.zenith.launcher.ui.theme.isThemeDark
import kotlinx.coroutines.flow.MutableStateFlow
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : ComponentActivity() {

    private val viewModel: LauncherViewModel by viewModels {
        val app = application as ZenithApplication
        LauncherViewModel.Factory(
            appContext = applicationContext,
            appRepository = app.appRepository,
            settingsRepository = app.settingsRepository,
            weatherRepository = app.weatherRepository,
            birthdayRepository = app.birthdayRepository,
            appUpdateRepository = app.appUpdateRepository,
            smartCardsRepository = app.smartCardsRepository,
            assistantStore = app.assistantStore,
            hydrationRepository = app.hydrationRepository,
            healthConnectHydrationAdapter = app.healthConnectHydrationAdapter,
            deviceStatusMonitor = app.deviceStatusMonitor,
        )
    }

    private val tiltSensorMonitor: TiltSensorMonitor
        get() = (application as ZenithApplication).tiltSensorMonitor

    private val isWindowFocusedFlow = MutableStateFlow(true)
    private val homeResetSignalFlow = MutableStateFlow(0)
    private val wallpaperManager by lazy { WallpaperManager.getInstance(this) }
    private var pendingDeviceCredentialSuccess: (() -> Unit)? = null

    private val userPresentReceiver = object : android.content.BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action == Intent.ACTION_USER_PRESENT) {
                viewModel.refreshBirthdays()
                viewModel.checkOwnerBirthdayOnUnlock()
            }
        }
    }

    private val locationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        viewModel.refreshWeather(force = granted)
    }

    private val notificationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { _ -> }

    private val contactsPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        viewModel.refreshBirthdays()
        if (granted) {
            viewModel.showToastMessage("Contacts connected for Birthdays & Spotlight")
        }
    }

    private val showRestrictedSmsGuideFlow = MutableStateFlow(false)

    private val smsPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        viewModel.refreshBirthdays()
        if (granted) {
            showRestrictedSmsGuideFlow.value = false
            viewModel.showToastMessage("Auto-Send Birthday SMS enabled!")
        } else if (!shouldShowRequestPermissionRationale(Manifest.permission.SEND_SMS)) {
            showRestrictedSmsGuideFlow.value = true
        } else {
            viewModel.showToastMessage("SMS permission denied — Birthday reminders will still notify you")
        }
    }

    private val calendarPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) viewModel.refreshSmartCardsAndStatus()
    }

    private val bluetoothPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) viewModel.refreshSmartCardsAndStatus()
    }

    private val deviceCredentialFallbackLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        val callback = pendingDeviceCredentialSuccess
        pendingDeviceCredentialSuccess = null
        if (result.resultCode == Activity.RESULT_OK) {
            callback?.invoke()
        }
    }

    private val voiceSearchLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val matches = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
            val spoken = matches?.firstOrNull()?.trim().orEmpty()
            if (spoken.isNotEmpty()) {
                viewModel.handleVoiceSpeechResult(spoken)
            }
        }
    }

    private val voiceNoteLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val matches = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
            val spoken = matches?.firstOrNull()?.trim().orEmpty()
            if (spoken.isNotEmpty()) {
                viewModel.addQuickNote(spoken)
                viewModel.showToastMessage("Added note: $spoken")
            }
        }
    }

    private val exportBackupLauncher = registerForActivityResult(
        ActivityResultContracts.CreateDocument("application/json"),
    ) { uri ->
        if (uri == null) return@registerForActivityResult
        val json = viewModel.exportBackupJson()
        val ok = runCatching {
            contentResolver.openOutputStream(uri)?.use { stream ->
                stream.write(json.toByteArray(Charsets.UTF_8))
            }
            true
        }.getOrDefault(false)
        viewModel.showToastMessage(
            if (ok) "Exported Zenith backup successfully" else "Failed to write backup file"
        )
    }

    private val importBackupLauncher = registerForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri == null) return@registerForActivityResult
        val text = runCatching {
            contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
        }.getOrNull()
        if (text != null) {
            viewModel.importBackupJson(text)
        } else {
            viewModel.showToastMessage("Unable to read backup file")
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        enableHighRefreshRate()
        registerUserPresentReceiver()
        handleActionIntent(intent)

        setContent {
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()
            val isWindowFocused by isWindowFocusedFlow.collectAsStateWithLifecycle()
            val homeResetSignal by homeResetSignalFlow.collectAsStateWithLifecycle()
            val darkBars = isThemeDark(uiState.settings.themeMode)

            LaunchedEffect(
                uiState.settings.dailyRebootEnabled,
                uiState.settings.dailyRebootHour,
                uiState.settings.dailyRebootMinute,
            ) {
                ScheduledRebootManager.syncSchedule(
                    context = applicationContext,
                    enabled = uiState.settings.dailyRebootEnabled,
                    hour = uiState.settings.dailyRebootHour,
                    minute = uiState.settings.dailyRebootMinute,
                )
            }

            LaunchedEffect(
                uiState.settings.socialTimerEnabled,
                uiState.settings.socialTimerLimitMinutes,
                uiState.settings.socialTimerDailyCapMinutes,
                uiState.settings.socialTimerPackages,
                uiState.settings.socialTimerExplicitlyEmpty,
                uiState.settings.socialTimerBreathPauseEnabled,
                uiState.settings.hiddenKeys,
            ) {
                com.zenith.launcher.service.SocialMediaTimerCoordinator.syncSettings(
                    context = applicationContext,
                    enabled = uiState.settings.socialTimerEnabled,
                    limitMinutes = uiState.settings.socialTimerLimitMinutes,
                    customPackages = uiState.settings.socialTimerPackages,
                    dailyCapMinutes = uiState.settings.socialTimerDailyCapMinutes,
                    explicitlyEmpty = uiState.settings.socialTimerExplicitlyEmpty,
                    hiddenKeys = uiState.settings.hiddenKeys,
                    breathPauseEnabled = uiState.settings.socialTimerBreathPauseEnabled,
                )
            }

            LaunchedEffect(
                uiState.hydrationSnapshot.profile,
                uiState.hydrationSnapshot.plan.nextReminderMinute,
            ) {
                HydrationReminderManager.syncSchedules(
                    context = applicationContext,
                    profile = uiState.hydrationSnapshot.profile,
                    plan = uiState.hydrationSnapshot.plan,
                )
            }

            val showRestrictedSmsGuide by showRestrictedSmsGuideFlow.collectAsStateWithLifecycle()

            LaunchedEffect(
                uiState.settings.contactBirthdaysEnabled,
                uiState.settings.birthdayWishHour,
                uiState.settings.birthdayWishMinute,
                uiState.settings.contactBirthdayWishTimes,
                uiState.settings.contactBirthdayMessages,
                uiState.settings.birthdayDefaultChannel,
                uiState.settings.contactBirthdayChannels,
                uiState.settings.contactBirthdayAutoSendIds,
                uiState.settings.birthdayWishSentYears,
                uiState.contactBirthdays,
            ) {
                com.zenith.launcher.service.BirthdayReminderManager.syncSchedule(
                    context = applicationContext,
                    enabled = uiState.settings.contactBirthdaysEnabled,
                    defaultHour = uiState.settings.birthdayWishHour,
                    defaultMinute = uiState.settings.birthdayWishMinute,
                    customWishTimes = uiState.settings.contactBirthdayWishTimes,
                    customWishMessages = uiState.settings.contactBirthdayMessages,
                    defaultChannel = uiState.settings.birthdayDefaultChannel,
                    customWishChannels = uiState.settings.contactBirthdayChannels,
                    enabledContactIds = uiState.settings.contactBirthdayAutoSendIds,
                    sentYearsFromSettings = uiState.settings.birthdayWishSentYears,
                    contacts = uiState.contactBirthdays,
                )
                com.zenith.launcher.service.BirthdayReminderManager.dispatchDueBirthdayNotifications(
                    context = applicationContext,
                    contacts = uiState.contactBirthdays,
                    enabled = uiState.settings.contactBirthdaysEnabled,
                    defaultHour = uiState.settings.birthdayWishHour,
                    defaultMinute = uiState.settings.birthdayWishMinute,
                    customWishMessages = uiState.settings.contactBirthdayMessages,
                    defaultChannel = uiState.settings.birthdayDefaultChannel,
                    customWishChannels = uiState.settings.contactBirthdayChannels,
                    enabledContactIds = uiState.settings.contactBirthdayAutoSendIds,
                    sentYearsFromSettings = uiState.settings.birthdayWishSentYears,
                )
            }

            val tiltActive = isWindowFocused &&
                uiState.settings.tiltEffectsEnabled &&
                uiState.settings.liquidGlassEnabled
            val tiltState = remember(tiltActive) {
                tiltSensorMonitor.observeTilt(active = tiltActive)
            }.collectAsStateWithLifecycle(initialValue = Offset.Zero)

            SideEffect {
                val barStyle = if (darkBars) {
                    SystemBarStyle.dark(AndroidColor.TRANSPARENT)
                } else {
                    SystemBarStyle.light(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT)
                }
                enableEdgeToEdge(statusBarStyle = barStyle, navigationBarStyle = barStyle)
            }

            ZenithTheme(
                themeMode = uiState.settings.themeMode,
                useDynamicColor = uiState.settings.useDynamicColor,
            ) {
                ZenithLauncherRoot(
                    viewModel = viewModel,
                    isWindowFocused = isWindowFocused,
                    tiltState = tiltState,
                    homeResetSignal = homeResetSignal,
                    showRestrictedSmsGuide = showRestrictedSmsGuide,
                    onDismissRestrictedSmsGuide = { showRestrictedSmsGuideFlow.value = false },
                    onWallpaperZoomChanged = ::updateWallpaperZoom,
                    onWindowBlurChanged = ::updateWindowBackdropBlur,
                    onRequestLocationPermission = {
                        locationPermissionLauncher.launch(Manifest.permission.ACCESS_COARSE_LOCATION)
                    },
                    onRequestNotificationPermission = ::requestNotificationPermissionIfNeeded,
                    onRequestContactsPermission = {
                        contactsPermissionLauncher.launch(Manifest.permission.READ_CONTACTS)
                    },
                    onRequestSmsPermission = {
                        smsPermissionLauncher.launch(Manifest.permission.SEND_SMS)
                    },
                    onLaunchVoiceSearch = ::launchVoiceSearch,
                    onLaunchVoiceNote = ::launchVoiceNote,
                    onAuthenticateBiometrics = ::authenticateWithBiometrics,
                    onExportBackup = {
                        val stamp = SimpleDateFormat("yyyyMMdd-HHmm", Locale.US).format(Date())
                        exportBackupLauncher.launch("zenith-backup-$stamp.json")
                    },
                    onImportBackup = {
                        importBackupLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
                    },
                )
            }
        }
    }

    override fun onDestroy() {
        runCatching { unregisterReceiver(userPresentReceiver) }
        super.onDestroy()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        isWindowFocusedFlow.value = hasFocus
        if (hasFocus) {
            checkOwnerBirthdayIfUnlocked()
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (handleActionIntent(intent)) return
        if (intent.hasCategory(Intent.CATEGORY_HOME)) {
            viewModel.closeFolder()
            viewModel.closeWeatherSheet()
            viewModel.openHome()
            homeResetSignalFlow.value += 1
        }
    }

    private fun handleActionIntent(intent: Intent?): Boolean {
        if (intent == null) return false

        if (intent.getBooleanExtra(ScheduledRebootManager.EXTRA_OPEN_POWER_DIALOG, false)) {
            intent.removeExtra(ScheduledRebootManager.EXTRA_OPEN_POWER_DIALOG)
            viewModel.openPowerMenuNow()
            return true
        }
        if (intent.getBooleanExtra(HydrationReminderManager.EXTRA_OPEN_HYDRATION_CHECKIN, false)) {
            intent.removeExtra(HydrationReminderManager.EXTRA_OPEN_HYDRATION_CHECKIN)
            viewModel.openHydrationCheckIn()
            return true
        }
        val blockedLimitPkg = intent.getStringExtra(
            com.zenith.launcher.service.SocialMediaTimerCoordinator.EXTRA_BLOCKED_LIMIT_PKG,
        )
        if (!blockedLimitPkg.isNullOrBlank()) {
            intent.removeExtra(com.zenith.launcher.service.SocialMediaTimerCoordinator.EXTRA_BLOCKED_LIMIT_PKG)
            viewModel.handleExternalBlockedLimit(blockedLimitPkg)
            return true
        }
        val breathPausePkg = intent.getStringExtra(
            com.zenith.launcher.service.SocialMediaTimerCoordinator.EXTRA_BREATH_PAUSE_PKG,
        )
        if (!breathPausePkg.isNullOrBlank()) {
            intent.removeExtra(com.zenith.launcher.service.SocialMediaTimerCoordinator.EXTRA_BREATH_PAUSE_PKG)
            viewModel.handleExternalBreathPause(breathPausePkg)
            return true
        }
        val birthdayContactId = intent.getStringExtra(
            com.zenith.launcher.service.BirthdayReminderManager.EXTRA_CONTACT_ID
        )
        if (!birthdayContactId.isNullOrBlank()) {
            val fallbackName = intent.getStringExtra(
                com.zenith.launcher.service.BirthdayReminderManager.EXTRA_CONTACT_NAME
            ).orEmpty()
            val openSnoozePicker = intent.getBooleanExtra(
                com.zenith.launcher.service.BirthdayReminderManager.EXTRA_OPEN_SNOOZE_PICKER,
                false,
            )
            val directOpenApp = intent.getBooleanExtra(
                com.zenith.launcher.service.BirthdayReminderManager.EXTRA_DIRECT_OPEN_APP,
                false,
            )
            intent.removeExtra(com.zenith.launcher.service.BirthdayReminderManager.EXTRA_CONTACT_ID)
            intent.removeExtra(com.zenith.launcher.service.BirthdayReminderManager.EXTRA_CONTACT_NAME)
            intent.removeExtra(com.zenith.launcher.service.BirthdayReminderManager.EXTRA_OPEN_SNOOZE_PICKER)
            intent.removeExtra(com.zenith.launcher.service.BirthdayReminderManager.EXTRA_DIRECT_OPEN_APP)
            if (openSnoozePicker) {
                viewModel.openBirthdaySnoozePicker(
                    contactId = birthdayContactId,
                    fallbackName = fallbackName,
                )
            } else {
                viewModel.openBirthdayWishById(
                    contactId = birthdayContactId,
                    fallbackName = fallbackName,
                    directOpenApp = directOpenApp,
                )
            }
            return true
        }
        if (intent.action == Intent.ACTION_SEND) {
            val mime = intent.type.orEmpty()
            if (mime.startsWith("text/")) {
                val sharedText = intent.getStringExtra(Intent.EXTRA_TEXT)?.trim().orEmpty()
                if (sharedText.isNotEmpty()) {
                    val lines = sharedText.lines().map { it.trim() }.filter { it.isNotEmpty() }.takeLast(10)
                    val msgs = lines.map { ChatMessage(MessageSender.OTHER, it) }
                    viewModel.openConversationAssistant(
                        SharedAssistantContext(
                            conversationLines = msgs,
                            sourceLabel = "Shared Chat Text",
                        )
                    )
                    intent.action = null
                    return true
                }
            } else if (mime.startsWith("image/")) {
                val imageUri: Uri? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    intent.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)
                } else {
                    @Suppress("DEPRECATION")
                    intent.getParcelableExtra(Intent.EXTRA_STREAM)
                }
                viewModel.openConversationAssistant(
                    SharedAssistantContext(
                        screenshotUriString = imageUri?.toString(),
                        screenshotUris = listOfNotNull(imageUri?.toString()),
                        sourceLabel = "Shared Chat Screenshot (On-Device OCR)",
                    )
                )
                intent.action = null
                return true
            }
        }
        if (intent.action == Intent.ACTION_SEND_MULTIPLE && intent.type.orEmpty().startsWith("image/")) {
            val uris: List<Uri> = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                intent.getParcelableArrayListExtra(Intent.EXTRA_STREAM, Uri::class.java).orEmpty()
            } else {
                @Suppress("DEPRECATION")
                intent.getParcelableArrayListExtra<Uri>(Intent.EXTRA_STREAM).orEmpty()
            }
            if (uris.isNotEmpty()) {
                val uriStrings = uris.map { it.toString() }
                viewModel.openConversationAssistant(
                    SharedAssistantContext(
                        screenshotUriString = uriStrings.firstOrNull(),
                        screenshotUris = uriStrings,
                        sourceLabel = "Shared Screenshots (${uriStrings.size}) · On-Device OCR",
                    )
                )
                intent.action = null
                return true
            }
        }
        return false
    }

    private fun authenticateWithBiometrics(
        title: String,
        subtitle: String,
        onSuccess: () -> Unit,
    ) {
        val km = getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
        if (km?.isDeviceSecure != true) {
            onSuccess()
            return
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val ok = runCatching {
                val builder = BiometricPrompt.Builder(this)
                    .setTitle(title)
                    .setSubtitle(subtitle)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    builder.setAllowedAuthenticators(
                        BiometricManager.Authenticators.BIOMETRIC_STRONG or
                            BiometricManager.Authenticators.BIOMETRIC_WEAK or
                            BiometricManager.Authenticators.DEVICE_CREDENTIAL
                    )
                } else if (Build.VERSION.SDK_INT == Build.VERSION_CODES.Q) {
                    @Suppress("DEPRECATION")
                    builder.setDeviceCredentialAllowed(true)
                } else {
                    builder.setNegativeButton("Cancel", mainExecutor) { _, _ -> }
                }
                builder.build().authenticate(
                    CancellationSignal(),
                    mainExecutor,
                    object : BiometricPrompt.AuthenticationCallback() {
                        override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult?) {
                            onSuccess()
                        }
                    },
                )
                true
            }.getOrDefault(false)
            if (ok) return
        }
        @Suppress("DEPRECATION")
        val confirmIntent = km.createConfirmDeviceCredentialIntent(title, subtitle)
        if (confirmIntent != null) {
            pendingDeviceCredentialSuccess = onSuccess
            deviceCredentialFallbackLauncher.launch(confirmIntent)
        } else {
            onSuccess()
        }
    }

    private fun registerUserPresentReceiver() {
        val filter = android.content.IntentFilter(Intent.ACTION_USER_PRESENT)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(userPresentReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
        } else {
            registerReceiver(userPresentReceiver, filter)
        }
    }

    private fun checkOwnerBirthdayIfUnlocked() {
        val km = getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
        val isLocked = km?.isKeyguardLocked == true
        if (!isLocked) {
            viewModel.checkOwnerBirthdayOnUnlock()
        }
    }

    private fun launchVoiceSearch() {
        val voiceIntent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_PROMPT, "Open an app, play music, video, or maps…")
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
        }
        try {
            voiceSearchLauncher.launch(voiceIntent)
        } catch (_: ActivityNotFoundException) {
            viewModel.openVoiceAssistantFallback()
        }
    }

    private fun launchVoiceNote() {
        val voiceIntent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_PROMPT, "Speak a quick note to save…")
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
        }
        try {
            voiceNoteLauncher.launch(voiceIntent)
        } catch (_: ActivityNotFoundException) {
            viewModel.showToastMessage("Voice dictation unavailable on this device")
        }
    }

    private fun requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    override fun onResume() {
        super.onResume()
        isWindowFocusedFlow.value = true
        // packageChangesFlow() already updates installed apps on real add/remove/change events;
        // skipping redundant full app rescans here eliminates unlock/home lag spikes!
        viewModel.refreshWeather(force = false)
        viewModel.refreshBirthdays()
        viewModel.refreshSmartCardsAndStatus()
        com.zenith.launcher.service.SocialMediaTimerCoordinator.cancelNotifications(this)
        com.zenith.launcher.service.ZenithNotificationListenerService.requestRebindIfDisconnected(this)
        checkOwnerBirthdayIfUnlocked()
    }

    override fun onPause() {
        super.onPause()
        isWindowFocusedFlow.value = false
    }

    private var lastWallpaperZoom = -1f

    private fun updateWallpaperZoom(progress: Float) {
        val clamped = progress.coerceIn(0f, 1f)
        if (kotlin.math.abs(clamped - lastWallpaperZoom) < 0.008f) return
        lastWallpaperZoom = clamped
        val token = window?.decorView?.windowToken ?: return
        runCatching {
            wallpaperManager.setWallpaperOffsets(token, 0.5f + clamped * 0.08f, 0.5f)
        }
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        enableHighRefreshRate()
    }

    private fun enableHighRefreshRate() {
        runCatching {
            val activeDisplay = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                display
            } else {
                @Suppress("DEPRECATION")
                windowManager.defaultDisplay
            } ?: return

            val currentMode = activeDisplay.mode
            val supportedModes = activeDisplay.supportedModes
            val bestMode = supportedModes
                .filter {
                    it.physicalWidth == currentMode.physicalWidth &&
                        it.physicalHeight == currentMode.physicalHeight
                }
                .maxByOrNull { it.refreshRate }
                ?: supportedModes.maxByOrNull { it.refreshRate }
                ?: return

            val attrs = window.attributes
            if (attrs.preferredDisplayModeId != bestMode.modeId ||
                attrs.preferredRefreshRate != bestMode.refreshRate
            ) {
                attrs.preferredDisplayModeId = bestMode.modeId
                attrs.preferredRefreshRate = bestMode.refreshRate
                window.attributes = attrs
            }
        }
    }

    private fun updateWindowBackdropBlur(blurRadiusPx: Int) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            runCatching {
                window?.setBackgroundBlurRadius(blurRadiusPx.coerceAtLeast(0))
            }
        }
    }
}

internal fun shouldClearKeyboardFocus(
    previousOverlay: ActiveOverlay,
    currentOverlay: ActiveOverlay,
    previousModalKey: String?,
    currentModalKey: String?,
    isWindowFocused: Boolean,
): Boolean {
    val inputOverlays = setOf(
        ActiveOverlay.APP_DRAWER,
        ActiveOverlay.QUICK_NOTES,
        ActiveOverlay.SETTINGS,
    )
    val leavingInputSurface = previousOverlay != currentOverlay && previousOverlay in inputOverlays
    val blockingModalOpenedOrReplaced = currentModalKey != null && currentModalKey != previousModalKey
    return leavingInputSurface || blockingModalOpenedOrReplaced || !isWindowFocused
}

private fun skyAccentFor(condition: WeatherCondition?, isDay: Boolean): Color? = when (condition) {
    null -> null
    WeatherCondition.CLEAR_DAY -> Color(0xFF38BDF8)
    WeatherCondition.CLEAR_NIGHT -> Color(0xFF818CF8)
    WeatherCondition.PARTLY_CLOUDY -> if (isDay) Color(0xFF60A5FA) else Color(0xFF818CF8)
    WeatherCondition.CLOUDY -> Color(0xFF94A3B8)
    WeatherCondition.RAIN -> Color(0xFF38BDF8)
    WeatherCondition.SNOW -> Color(0xFFBAE6FD)
    WeatherCondition.THUNDERSTORM -> Color(0xFFA78BFA)
    WeatherCondition.FOG -> Color(0xFFCBD5E1)
}

@Composable
private fun ZenithLauncherRoot(
    viewModel: LauncherViewModel,
    isWindowFocused: Boolean,
    tiltState: androidx.compose.runtime.State<Offset>,
    homeResetSignal: Int,
    showRestrictedSmsGuide: Boolean,
    onDismissRestrictedSmsGuide: () -> Unit,
    onWallpaperZoomChanged: (Float) -> Unit,
    onWindowBlurChanged: (Int) -> Unit,
    onRequestLocationPermission: () -> Unit,
    onRequestNotificationPermission: () -> Unit,
    onRequestContactsPermission: () -> Unit,
    onRequestSmsPermission: () -> Unit,
    onLaunchVoiceSearch: () -> Unit,
    onLaunchVoiceNote: () -> Unit,
    onAuthenticateBiometrics: (title: String, subtitle: String, onSuccess: () -> Unit) -> Unit,
    onExportBackup: () -> Unit,
    onImportBackup: () -> Unit,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val updateStatus by viewModel.updateStatus.collectAsStateWithLifecycle()
    val showUpdateDialog by viewModel.showUpdateDialog.collectAsStateWithLifecycle()
    val dismissedUpdateVersion by viewModel.dismissedUpdateVersion.collectAsStateWithLifecycle()
    val hostView = LocalView.current
    val snackbarHostState = remember { SnackbarHostState() }
    var showAccessibilityDialog by remember { mutableStateOf(false) }
    var promptedLocationOnce by remember { mutableStateOf(false) }
    var promptedSmsOnce by remember { mutableStateOf(false) }

    var liveHomeDragProgress by remember { mutableFloatStateOf(0f) }
    var isPagerScrolling by remember { mutableStateOf(false) }

    val launchAppWithBiometricGate: (com.zenith.launcher.model.AppInfo, android.graphics.Rect?) -> Unit =
        { app, bounds ->
            if (viewModel.isAppBiometricallyLocked(app)) {
                onAuthenticateBiometrics(
                    "Unlock ${app.displayLabel}",
                    "Authenticate to open this protected app",
                ) {
                    viewModel.launchApp(app, bounds, hostView)
                }
            } else {
                viewModel.launchApp(app, bounds, hostView)
            }
        }

    LaunchedEffect(uiState.settings.autoCheckUpdates) {
        if (uiState.settings.autoCheckUpdates) {
            viewModel.checkForUpdates(force = false, openDialogOnManual = false)
        }
    }

    LaunchedEffect(uiState.settings.weatherBackdropMode, uiState.weatherState.hasLocationPermission) {
        if (uiState.settings.weatherBackdropMode == WeatherBackdropMode.LIVE &&
            !uiState.weatherState.hasLocationPermission &&
            !promptedLocationOnce
        ) {
            promptedLocationOnce = true
            onRequestLocationPermission()
        }
    }

    LaunchedEffect(
        uiState.settings.contactBirthdaysEnabled,
        uiState.settings.birthdayAutoSendSms,
        uiState.settings.contactBirthdayAutoSendIds,
        uiState.hasContactsPermission,
        uiState.hasSmsPermission,
        uiState.todaysBirthdays,
    ) {
        if (uiState.settings.contactBirthdaysEnabled &&
            uiState.settings.birthdayAutoSendSms &&
            uiState.hasContactsPermission &&
            !uiState.hasSmsPermission &&
            uiState.todaysBirthdays.any {
                it.contactId in uiState.settings.contactBirthdayAutoSendIds &&
                    !it.isSentInYear() &&
                    !it.phoneNumber.isNullOrBlank()
            } &&
            !promptedSmsOnce
        ) {
            promptedSmsOnce = true
            onRequestSmsPermission()
        }
    }

    LaunchedEffect(Unit) {
        viewModel.effects.collect { effect ->
            when (effect) {
                is LauncherEffect.ShowMessage -> {
                    snackbarHostState.showSnackbar(effect.message)
                }
                LauncherEffect.PromptAccessibilityService -> {
                    showAccessibilityDialog = true
                }
            }
        }
    }

    LaunchedEffect(Unit) {
        com.zenith.launcher.service.SocialMediaTimerCoordinator.closedEvents.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    BackHandler(enabled = true) {
        when {
            uiState.showOwnerBirthdayCelebration -> viewModel.dismissOwnerBirthdayCelebration()
            uiState.showChargingPreview -> viewModel.closeChargingPreview()
            uiState.showWeatherSheet -> viewModel.closeWeatherSheet()
            uiState.openFolder != null -> viewModel.closeFolder()
            uiState.activeOverlay != ActiveOverlay.HOME -> viewModel.openHome()
        }
    }

    val isOverlayOpen = uiState.activeOverlay != ActiveOverlay.HOME ||
        uiState.openFolder != null ||
        uiState.showWeatherSheet ||
        uiState.showChargingPreview ||
        uiState.showOwnerBirthdayCelebration
    val inRecentsOrUnfocused = !isWindowFocused && !isOverlayOpen
    val glassEnabled = uiState.settings.liquidGlassEnabled
    val isDark = isThemeDark(uiState.settings.themeMode)
    val activeWeather = resolveActiveWeatherCondition(
        mode = uiState.settings.weatherBackdropMode,
        liveState = uiState.weatherState,
    )
    val effectiveIsDay = when (uiState.settings.weatherBackdropMode) {
        WeatherBackdropMode.CLEAR_NIGHT -> false
        WeatherBackdropMode.CLEAR_DAY -> true
        else -> uiState.weatherState.isDay
    }
    val showWeatherBackdrop = activeWeather != null && !uiState.settings.showWallpaper
    val dynamicSkyAccent = if (uiState.settings.dynamicSkyAccent && showWeatherBackdrop) {
        skyAccentFor(activeWeather, effectiveIsDay)
    } else {
        null
    }

    val targetHomeScale = when {
        isOverlayOpen -> 0.96f
        inRecentsOrUnfocused -> 0.96f
        else -> 1f - (liveHomeDragProgress * 0.04f)
    }
    val targetHomeAlpha = when {
        uiState.openFolder != null || uiState.showWeatherSheet -> 0.48f
        uiState.activeOverlay != ActiveOverlay.HOME && showWeatherBackdrop -> 0f
        uiState.activeOverlay != ActiveOverlay.HOME -> 0.20f
        inRecentsOrUnfocused -> 0.68f
        else -> 1f - (liveHomeDragProgress * 0.24f)
    }
    val targetWallpaperZoom = when {
        isOverlayOpen -> 1f
        inRecentsOrUnfocused -> 0.72f
        else -> (liveHomeDragProgress * 0.55f).coerceIn(0f, 1f)
    }

    val homeScale by animateFloatAsState(
        targetValue = targetHomeScale,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = 620f,
        ),
        label = "homeScale",
    )
    val homeAlpha by animateFloatAsState(
        targetValue = targetHomeAlpha,
        animationSpec = tween(
            durationMillis = 210,
            easing = FastOutSlowInEasing,
        ),
        label = "homeAlpha",
    )
    val animatedWallpaperZoom by animateFloatAsState(
        targetValue = targetWallpaperZoom,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = 520f,
        ),
        label = "wallpaperZoom",
    )

    LaunchedEffect(animatedWallpaperZoom) {
        onWallpaperZoomChanged(animatedWallpaperZoom)
    }
    LaunchedEffect(uiState.settings.showWallpaper, glassEnabled, isOverlayOpen) {
        val blurPx = when {
            !uiState.settings.showWallpaper || !glassEnabled -> 0
            isOverlayOpen -> 64
            else -> 24
        }
        onWindowBlurChanged(blurPx)
    }

    val targetScrimAlpha = if (uiState.settings.showWallpaper) {
        val base = uiState.settings.wallpaperScrimAlpha
        when {
            isOverlayOpen -> (base + 0.28f).coerceAtMost(0.90f)
            inRecentsOrUnfocused -> (base * 0.75f).coerceAtLeast(0.15f)
            else -> (base + liveHomeDragProgress * 0.16f).coerceAtMost(0.88f)
        }
    } else if (showWeatherBackdrop) {
        0f
    } else {
        1f
    }
    val scrimAlpha by animateFloatAsState(
        targetValue = targetScrimAlpha,
        animationSpec = tween(durationMillis = 210, easing = FastOutSlowInEasing),
        label = "scrimAlpha",
    )

    val overlaySlideSpec = spring<IntOffset>(
        dampingRatio = Spring.DampingRatioNoBouncy,
        stiffness = 620f,
    )
    val overlayFadeSpec = tween<Float>(
        durationMillis = 210,
        easing = FastOutSlowInEasing,
    )

    val focusManager = androidx.compose.ui.platform.LocalFocusManager.current
    val keyboardController = androidx.compose.ui.platform.LocalSoftwareKeyboardController.current
    val blockingTextModalKey = when {
        uiState.renameDialogApp != null -> "rename:${uiState.renameDialogApp?.componentKey}"
        uiState.editingFolder != null -> "edit-folder:${uiState.editingFolder?.id}"
        uiState.showCreateFolderDialog -> "create-folder"
        uiState.folderPickerApp != null -> "folder-picker:${uiState.folderPickerApp?.componentKey}"
        uiState.selectedAppForSheet != null -> "app-sheet:${uiState.selectedAppForSheet?.componentKey}"
        uiState.openFolder != null -> "open-folder:${uiState.openFolder?.id}"
        uiState.sharedAssistantContext != null -> "conversation-assistant"
        uiState.selectedBirthdayForWish != null -> "birthday-wish:${uiState.selectedBirthdayForWish?.contactId}"
        uiState.showHydrationCheckIn -> "hydration-checkin"
        else -> null
    }
    var previousKeyboardOverlay by remember { mutableStateOf(uiState.activeOverlay) }
    var previousBlockingTextModalKey by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(
        uiState.activeOverlay,
        blockingTextModalKey,
        isWindowFocused,
    ) {
        val clearKeyboardFocus = shouldClearKeyboardFocus(
            previousOverlay = previousKeyboardOverlay,
            currentOverlay = uiState.activeOverlay,
            previousModalKey = previousBlockingTextModalKey,
            currentModalKey = blockingTextModalKey,
            isWindowFocused = isWindowFocused,
        )
        if (clearKeyboardFocus) {
            focusManager.clearFocus(force = true)
            keyboardController?.hide()
        }
        previousKeyboardOverlay = uiState.activeOverlay
        previousBlockingTextModalKey = blockingTextModalKey
    }

    CompositionLocalProvider(
        LocalGlassTiltState provides tiltState,
        LocalGlassWeatherCondition provides activeWeather,
        LocalGlassFrostLevel provides uiState.settings.glassFrostLevel,
        LocalDynamicSkyAccent provides dynamicSkyAccent,
        LocalAppIconShape provides uiState.settings.appIconShape,
        LocalIconPackKey provides uiState.settings.iconPackPackage,
        LocalShowUnreadBadgeCount provides uiState.settings.showUnreadBadgeCount,
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background.copy(alpha = scrimAlpha)),
        ) {
            // Live Location-Based Animated Weather Backdrop with zero-recomposition 3D tilt parallax
            if (showWeatherBackdrop) {
                WeatherBackdrop(
                    condition = activeWeather,
                    isDay = effectiveIsDay,
                    isDarkTheme = isDark,
                    animate = isWindowFocused && !uiState.showChargingPreview && !isPagerScrolling,
                    tiltState = tiltState,
                    modifier = Modifier.fillMaxSize(),
                )
            } else if (!uiState.settings.showWallpaper) {
                AmbientLiquidBackdrop(
                    enabled = glassEnabled,
                    modifier = Modifier.fillMaxSize(),
                )
            }

            // Multi-Page Home Screen layer with spatial depth
            val bannerUpdateRelease = when (val st = updateStatus) {
                is com.zenith.launcher.data.AppUpdateStatus.Available ->
                    st.release.takeIf { it.versionName != dismissedUpdateVersion }
                is com.zenith.launcher.data.AppUpdateStatus.ReadyToInstall ->
                    st.release.takeIf { it.versionName != dismissedUpdateVersion }
                else -> null
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        scaleX = homeScale
                        scaleY = homeScale
                        alpha = homeAlpha
                    },
            ) {
                HomeScreen(
                    uiState = uiState,
                    homeResetSignal = homeResetSignal,
                    loadAppIcon = viewModel::loadAppIcon,
                    onAppClick = launchAppWithBiometricGate,
                    onAppLongClick = viewModel::showAppActions,
                    onFolderClick = viewModel::openFolder,
                    onFolderLongClick = viewModel::openEditFolderApps,
                    onReorderHomeItems = viewModel::reorderHomePageItems,
                    onReorderSecondaryItems = viewModel::reorderSecondaryPageItems,
                    onDropAppIntoFolder = viewModel::moveAppToFolder,
                    onDropAppOntoApp = viewModel::groupTwoAppsIntoFolder,
                    onTransferItemAcrossPages = viewModel::transferItemAcrossPages,
                    onCreateFolderClick = { onHomePage -> viewModel.openCreateFolderDialog(seedApp = null, onHomePage = onHomePage) },
                    onClockClick = viewModel::openClock,
                    onDateClick = viewModel::openCalendar,
                    onWeatherClick = viewModel::openWeatherSheet,
                    onBirthdayBannerClick = {
                        val target = uiState.todaysBirthdays.firstOrNull { !it.isSentInYear() }
                            ?: uiState.todaysBirthdays.firstOrNull()
                        target?.let { viewModel.openBirthdayWishDialog(it) }
                    },
                    onDismissBirthdayBanner = viewModel::dismissTodaysBirthdayBanner,
                    availableUpdate = bannerUpdateRelease,
                    onOpenUpdateDialog = viewModel::openUpdateDialog,
                    onDismissUpdateBanner = viewModel::dismissUpdateBanner,
                    onCycleFocusMode = viewModel::cycleFocusMode,
                    onOpenMediaApp = viewModel::openMediaApp,
                    onMediaPrevious = viewModel::mediaSkipPrevious,
                    onMediaPlayPause = viewModel::mediaTogglePlayPause,
                    onMediaNext = viewModel::mediaSkipNext,
                    onOpenDrawer = { viewModel.openDrawer(focusSearch = false) },
                    onOpenSearch = { viewModel.openDrawer(focusSearch = true) },
                    onGeminiClick = viewModel::openGeminiAssistant,
                    onVoiceSearchClick = onLaunchVoiceSearch,
                    onOpenSettings = { viewModel.openSettings() },
                    onOpenQuickNotes = viewModel::openQuickNotes,
                    onOpenControlCenter = { viewModel.triggerGesture(GestureAction.NOTIFICATIONS) },
                    onOpenAppSwitcher = { viewModel.openSystemRecentsFallback() },
                    onToggleQuickNote = viewModel::toggleQuickNote,
                    onTriggerGesture = viewModel::triggerGesture,
                    onDragProgressChanged = { liveHomeDragProgress = it },
                    onPagerScrollingChanged = { isPagerScrolling = it },
                    onOpenSocialWellbeing = { viewModel.openSettings("FOCUS_SOCIAL_TIMER") },
                    hydrationWidgetSlot = if (uiState.settings.showHydrationHomeCard && uiState.hydrationSnapshot.profile.enabled) {
                        {
                            HydrationHomeCard(
                                snapshot = uiState.hydrationSnapshot,
                                use24HourClock = uiState.settings.use24HourClock,
                                liquidGlassEnabled = glassEnabled,
                                onQuickLog = viewModel::logHydrationWater,
                                onOpenCheckIn = viewModel::openHydrationCheckIn,
                            )
                        }
                    } else {
                        null
                    },
                    isOverlayOpen = isOverlayOpen,
                )
            }

            // Liquid Glass Weather Forecast Sheet Overlay (12h Hourly + 5-Day Outlook)
            AnimatedVisibility(
                visible = uiState.showWeatherSheet,
                enter = fadeIn(animationSpec = overlayFadeSpec) +
                    scaleIn(
                        initialScale = 0.90f,
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioMediumBouncy,
                            stiffness = Spring.StiffnessMedium,
                        ),
                    ),
                exit = fadeOut(animationSpec = overlayFadeSpec) +
                    scaleOut(targetScale = 0.90f),
            ) {
                LiquidGlassWeatherSheet(
                    weatherState = uiState.weatherState,
                    weatherMode = uiState.settings.weatherBackdropMode,
                    useFahrenheit = uiState.settings.useFahrenheit,
                    liquidGlassEnabled = glassEnabled,
                    onRefresh = { viewModel.refreshWeather(force = true) },
                    onRequestLocationPermission = onRequestLocationPermission,
                    onToggleUnit = viewModel::setUseFahrenheit,
                    onDismiss = viewModel::closeWeatherSheet,
                )
            }

            // Expanded Liquid Glass Folder Overlay
            AnimatedVisibility(
                visible = uiState.openFolder != null,
                enter = fadeIn(animationSpec = overlayFadeSpec) +
                    scaleIn(
                        initialScale = 0.94f,
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioNoBouncy,
                            stiffness = 620f,
                        ),
                    ),
                exit = fadeOut(animationSpec = overlayFadeSpec) +
                    scaleOut(animationSpec = overlayFadeSpec, targetScale = 0.94f),
            ) {
                uiState.openFolder?.let { folder ->
                    com.zenith.launcher.ui.home.LiquidGlassFolderOverlay(
                        folder = folder,
                        liquidGlassEnabled = glassEnabled,
                        glassIconStyle = uiState.settings.glassIconStyle,
                        labelFontSize = uiState.settings.appLabelFontSize,
                        loadAppIcon = viewModel::loadAppIcon,
                        onAppClick = { app, bounds ->
                            viewModel.closeFolder()
                            launchAppWithBiometricGate(app, bounds)
                        },
                        onAppLongClick = viewModel::showAppActions,
                        onRenameFolder = { newName -> viewModel.renameFolder(folder.id, newName) },
                        onEditApps = { viewModel.openEditFolderApps(folder) },
                        onToggleHomePage = { onHome -> viewModel.setFolderOnHomePage(folder.id, onHome) },
                        onDeleteFolder = { viewModel.deleteFolder(folder) },
                        onDismiss = viewModel::closeFolder,
                    )
                }
            }

            // Spotlight Universal Search & App Drawer overlay (Contacts, Notes, Settings, Work Profile, Polish Tile)
            AnimatedVisibility(
                visible = uiState.activeOverlay == ActiveOverlay.APP_DRAWER,
                enter = slideInVertically(animationSpec = overlaySlideSpec, initialOffsetY = { it / 14 }) +
                    fadeIn(animationSpec = overlayFadeSpec) +
                    scaleIn(animationSpec = overlayFadeSpec, initialScale = 0.98f),
                exit = slideOutVertically(animationSpec = overlaySlideSpec, targetOffsetY = { it / 14 }) +
                    fadeOut(animationSpec = overlayFadeSpec) +
                    scaleOut(animationSpec = overlayFadeSpec, targetScale = 0.98f),
            ) {
                AppDrawerScreen(
                    uiState = uiState,
                    hasWeatherBackdrop = showWeatherBackdrop,
                    loadAppIcon = viewModel::loadAppIcon,
                    onSearchQueryChange = viewModel::onSearchQueryChange,
                    onGeminiClick = viewModel::openGeminiAssistant,
                    onVoiceSearchClick = onLaunchVoiceSearch,
                    onLaunchTopMatch = viewModel::launchTopSearchMatch,
                    onAppClick = launchAppWithBiometricGate,
                    onAppLongClick = viewModel::showAppActions,
                    onWebSearch = viewModel::openWebSearch,
                    onPlayStoreSearch = viewModel::openPlayStoreSearch,
                    onCopySpotlightAnswer = { value -> viewModel.showToastMessage("Copied $value") },
                    onCallContact = viewModel::callPhoneNumber,
                    onSmsContact = viewModel::sendSmsToPhoneNumber,
                    onWhatsAppContact = viewModel::openWhatsAppForPhoneNumber,
                    onOpenQuickNotes = viewModel::openQuickNotes,
                    onOpenSettingsSubmenu = { key -> viewModel.openSettings(key) },
                    onOpenReplyAssistant = {
                        viewModel.openConversationAssistant(
                            SharedAssistantContext(sourceLabel = "Polish / Draft from Screenshot or Text")
                        )
                    },
                    onOpenNotification = viewModel::openNotification,
                    canDraftReply = viewModel::canDraftReply,
                    onDraftReply = viewModel::draftReply,
                    onClearFocusMode = { viewModel.setActiveFocusMode(FocusMode.STANDARD) },
                    onOpenSettings = { viewModel.openSettings() },
                    onOpenAppSwitcher = { viewModel.openSystemRecentsFallback() },
                    onDismiss = viewModel::openHome,
                    onConsumeFocusSearch = viewModel::consumeFocusSearchOnDrawerOpen,
                    onSearchCompositionChange = viewModel::onSearchCompositionChange,
                )
            }

            // Quick Notes 2.0 overlay (timestamps, voice-to-note, inline edit, pin-to-top, Undo)
            AnimatedVisibility(
                visible = uiState.activeOverlay == ActiveOverlay.QUICK_NOTES,
                enter = fadeIn(animationSpec = overlayFadeSpec) +
                    slideInVertically(animationSpec = overlaySlideSpec, initialOffsetY = { it / 16 }) +
                    scaleIn(animationSpec = overlayFadeSpec, initialScale = 0.985f),
                exit = fadeOut(animationSpec = overlayFadeSpec) +
                    slideOutVertically(animationSpec = overlaySlideSpec, targetOffsetY = { it / 16 }),
            ) {
                QuickNotesScreen(
                    notes = uiState.settings.quickNotes,
                    liquidGlassEnabled = glassEnabled,
                    use24HourClock = uiState.settings.use24HourClock,
                    onAddNote = viewModel::addQuickNote,
                    onToggleNote = viewModel::toggleQuickNote,
                    onEditNote = viewModel::editQuickNote,
                    onTogglePinNote = viewModel::togglePinQuickNote,
                    onDeleteNote = viewModel::deleteQuickNote,
                    onClearCompleted = viewModel::clearCompletedNotes,
                    onRestoreNotes = viewModel::restoreQuickNotes,
                    onVoiceNoteClick = onLaunchVoiceNote,
                    onBack = viewModel::openHome,
                )
            }

            // Settings overlay (2-Level Translucent Settings Hub & 10 Submenus)
            AnimatedVisibility(
                visible = uiState.activeOverlay == ActiveOverlay.SETTINGS,
                enter = fadeIn(animationSpec = overlayFadeSpec) +
                    slideInVertically(animationSpec = overlaySlideSpec, initialOffsetY = { it / 16 }) +
                    scaleIn(animationSpec = overlayFadeSpec, initialScale = 0.985f),
                exit = fadeOut(animationSpec = overlayFadeSpec) +
                    slideOutVertically(animationSpec = overlaySlideSpec, targetOffsetY = { it / 16 }),
            ) {
                SettingsScreen(
                    uiState = uiState,
                    updateStatus = updateStatus,
                    viewModel = viewModel,
                    hasWeatherBackdrop = showWeatherBackdrop || uiState.settings.showWallpaper,
                    onRequestLocationPermission = onRequestLocationPermission,
                    onRequestNotificationPermission = onRequestNotificationPermission,
                    onRequestContactsPermission = onRequestContactsPermission,
                    onRequestSmsPermission = onRequestSmsPermission,
                    onAuthenticateBiometrics = onAuthenticateBiometrics,
                    onExportBackup = onExportBackup,
                    onImportBackup = onImportBackup,
                    onBack = viewModel::openHome,
                )
            }

            // Full-screen Owner Birthday Celebration Animation (first unlock on/after 00:00 AM on birthday)
            AnimatedVisibility(
                visible = uiState.showOwnerBirthdayCelebration,
                enter = fadeIn(animationSpec = overlayFadeSpec),
                exit = fadeOut(animationSpec = overlayFadeSpec),
            ) {
                com.zenith.launcher.ui.home.OwnerBirthdayCelebrationOverlay(
                    ownerName = uiState.settings.ownerName,
                    liquidGlassEnabled = glassEnabled,
                    onDismiss = viewModel::dismissOwnerBirthdayCelebration,
                )
            }

            // OLED StandBy Charging Screen preview overlay
            AnimatedVisibility(
                visible = uiState.showChargingPreview,
                enter = fadeIn(animationSpec = overlayFadeSpec),
                exit = fadeOut(animationSpec = overlayFadeSpec),
            ) {
                com.zenith.launcher.ui.charging.ChargingStandbyScreen(
                    deviceStatus = uiState.deviceStatus,
                    weatherState = uiState.weatherState,
                    useFahrenheit = uiState.settings.useFahrenheit,
                    use24HourClock = uiState.settings.use24HourClock,
                    unreadTotal = uiState.unreadCounts.values.sum(),
                    nowPlaying = uiState.nowPlaying,
                    isPreview = true,
                    onDismiss = viewModel::closeChargingPreview,
                )
            }

            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(bottom = 16.dp),
            )
        }
    }

    // Isometric AMOLED Setup Walkthrough (runs on fresh install AND once for upgrading users,
    // preserving all existing preferences and showing live Already Enabled status per step).
    val showSetupReplay by viewModel.showSetupWalkthroughReplay.collectAsStateWithLifecycle()
    val shouldShowSetupWalkthrough = (
        uiState.settings.setupWalkthroughVersion < com.zenith.launcher.ui.LauncherViewModel.CURRENT_SETUP_WALKTHROUGH_VERSION ||
            showSetupReplay
        ) && !uiState.isLoadingApps
    if (shouldShowSetupWalkthrough) {
        val accRunning = remember(isWindowFocused) {
            com.zenith.launcher.service.ZenithAccessibilityService.isRunning
        }
        val setupSteps = remember(
            uiState.isDefaultLauncher,
            uiState.settings.socialTimerEnabled,
            uiState.settings.socialTimerBreathPauseEnabled,
            uiState.isNotificationAccessGranted,
            accRunning,
            uiState.weatherState.hasLocationPermission,
            uiState.hydrationSnapshot.profile.enabled,
            uiState.settings.contactBirthdaysEnabled,
            uiState.assistantSettings.enabled,
        ) {
            listOf(
                SetupStepSpec(
                    id = "home",
                    title = "Home,\nPerfected",
                    description = "Make Zenith your default home screen and personalize your name and date of birth without spoiling surprises.",
                    accent = SetupAccent.CYAN_BLUE,
                    heroResId = R.drawable.setup_hero_home,
                    isEnabled = uiState.isDefaultLauncher,
                    actionLabel = "Set Default Launcher",
                    onAction = viewModel::openDefaultLauncherSettings,
                    isProfileStep = true,
                ),
                SetupStepSpec(
                    id = "time",
                    title = "Time",
                    description = "Set calm daily app caps, a 5-second breathing pause, and automatic notification lockdown at your limit.",
                    accent = SetupAccent.LAVENDER_BLUE,
                    heroResId = R.drawable.setup_hero_time,
                    isEnabled = uiState.settings.socialTimerEnabled && uiState.settings.socialTimerBreathPauseEnabled,
                    actionLabel = "Enable Mindful Limits",
                    onAction = {
                        viewModel.setSocialTimerEnabled(true)
                        viewModel.setSocialTimerBreathPauseEnabled(true)
                        viewModel.openSocialTimerSettings()
                    },
                ),
                SetupStepSpec(
                    id = "notifications",
                    title = "Live\nNotifications",
                    description = "Show unread dots, 999+ badges, and live Now Playing while hiding alerts from hidden or capped apps.",
                    accent = SetupAccent.ELECTRIC_BLUE,
                    heroResId = R.drawable.setup_hero_notifications,
                    isEnabled = uiState.isNotificationAccessGranted,
                    actionLabel = "Allow Notification Access",
                    onAction = viewModel::openNotificationListenerSettings,
                ),
                SetupStepSpec(
                    id = "privacy",
                    title = "Privacy &\nGestures",
                    description = "Turn on optional Accessibility for lock/Recents gestures, app-limit closing, and on-device reply polish.",
                    accent = SetupAccent.CYAN_BLUE,
                    heroResId = R.drawable.setup_hero_privacy,
                    isEnabled = accRunning,
                    actionLabel = "Open Accessibility",
                    onAction = { showAccessibilityDialog = true },
                ),
                SetupStepSpec(
                    id = "weather",
                    title = "Live\nWeather Sky",
                    description = "Enable coarse location for the animated weather backdrop and hourly forecast behind your glass surfaces.",
                    accent = SetupAccent.LAVENDER_BLUE,
                    heroResId = R.drawable.setup_hero_weather,
                    isEnabled = uiState.weatherState.hasLocationPermission,
                    actionLabel = "Allow Location",
                    onAction = onRequestLocationPermission,
                ),
                SetupStepSpec(
                    id = "assistants",
                    title = "Smart\nAssistants",
                    description = buildString {
                        val ready = listOfNotNull(
                            "Hydration".takeIf { uiState.hydrationSnapshot.profile.enabled },
                            "Birthdays".takeIf { uiState.settings.contactBirthdaysEnabled },
                            "Reply Polish".takeIf { uiState.assistantSettings.enabled },
                        )
                        if (ready.isEmpty()) {
                            append("Optional on-device hydration reminders, birthday wishes, and grammar polish are ready inside Settings.")
                        } else {
                            append("Active: ${ready.joinToString(", ")}. Everything stays on-device with zero analytics.")
                        }
                    },
                    accent = SetupAccent.ELECTRIC_BLUE,
                    heroResId = null,
                    isEnabled = uiState.hydrationSnapshot.profile.enabled ||
                        uiState.settings.contactBirthdaysEnabled ||
                        uiState.assistantSettings.enabled,
                    primaryLabel = "Explore Zenith",
                ),
            )
        }
        SetupWalkthroughOverlay(
            steps = setupSteps,
            initialName = uiState.settings.ownerName,
            initialMonth = uiState.settings.ownerBirthdayMonth.takeIf { it in 1..12 } ?: 1,
            initialDay = uiState.settings.ownerBirthdayDay.takeIf { it in 1..31 } ?: 1,
            initialBirthYear = uiState.hydrationSnapshot.profile.dobYear,
            isUpgradeWalkthrough = uiState.settings.onboardingCompleted && !showSetupReplay,
            onSaveProfile = viewModel::saveSetupProfileDraft,
            onComplete = viewModel::completeSetupWalkthrough,
            onSkip = viewModel::skipOnboarding,
        )
    }

    // 5-Second "Take a Breath" Mindful Pause Modal before monitored social apps
    uiState.pendingBreathPauseApp?.let { breathApp ->
        SocialBreathPauseDialog(
            app = breathApp,
            dailyUsageMinutes = (uiState.socialDailyUsageSeconds / 60L).toInt(),
            dailyCapMinutes = uiState.settings.socialTimerDailyCapMinutes,
            liquidGlassEnabled = glassEnabled,
            onContinueToApp = viewModel::confirmBreathPauseLaunch,
            onCancel = viewModel::dismissBreathPause,
        )
    }

    // Apple Screen Time–style "Time Limit Reached" Liquid Glass Lockout Shield
    val blockedLimitApp by viewModel.blockedLimitApp.collectAsStateWithLifecycle()
    blockedLimitApp?.let { lockedApp ->
        TimeLimitReachedDialog(
            app = lockedApp,
            dailyUsageMinutes = (uiState.socialDailyUsageSeconds / 60L).toInt(),
            dailyCapMinutes = uiState.settings.socialTimerDailyCapMinutes,
            liquidGlassEnabled = glassEnabled,
            onOpenSettings = viewModel::openSocialTimerSettings,
            onDismiss = viewModel::dismissTimeLimitDialog,
        )
    }

    // Context-Aware Conversation Assistant & Grammar Polisher Sheet (Manual / ACTION_SEND / OCR / Notifications)
    uiState.sharedAssistantContext?.let { sharedCtx ->
        val engine = remember(uiState.assistantSettings) { viewModel.getAssistantEngine() }
        val recentThreads = remember(sharedCtx, uiState.assistantSettings) {
            com.zenith.launcher.assistant.NotificationContextSource(
                buffer = com.zenith.launcher.service.ZenithNotificationListenerService.assistantThreadBuffer,
                settingsProvider = { uiState.assistantSettings },
            ).captureRecentThreads(maxMessages = uiState.assistantSettings.contextDepth)
        }
        ConversationAssistantDialog(
            initialContext = sharedCtx,
            defaultTone = uiState.assistantSettings.defaultTone,
            style = uiState.assistantSettings.usEnglishStyle,
            engine = engine,
            recentThreads = recentThreads,
            liquidGlassEnabled = glassEnabled,
            onDismiss = viewModel::dismissConversationAssistant,
        )
    }

    // Interactive Smart Adaptive Hydration Daily Check-In Sheet
    if (uiState.showHydrationCheckIn) {
        HydrationCheckInDialog(
            snapshot = uiState.hydrationSnapshot,
            use24HourClock = uiState.settings.use24HourClock,
            liquidGlassEnabled = glassEnabled,
            onSubmitCheckIn = { totalMl, agoMin ->
                viewModel.submitHydrationCheckIn(totalMl, agoMin)
                viewModel.dismissHydrationCheckIn()
            },
            onToggleModifier = viewModel::toggleHydrationModifier,
            onOpenSettings = { viewModel.openSettings("HYDRATION_HEALTH") },
            onDismiss = viewModel::dismissHydrationCheckIn,
        )
    }

    // Birthday Reminder Quick Snooze Duration Picker (10, 20, 30, 45, 60 min)
    val pendingBirthdaySnooze by viewModel.pendingBirthdaySnooze.collectAsStateWithLifecycle()
    pendingBirthdaySnooze?.let { (snoozeContactId, snoozeContactName) ->
        com.zenith.launcher.ui.home.BirthdaySnoozePickerDialog(
            contactName = snoozeContactName,
            liquidGlassEnabled = glassEnabled,
            onSelectMinutes = { mins ->
                viewModel.snoozeBirthdayReminder(snoozeContactId, snoozeContactName, mins)
            },
            onOpenWishNow = {
                viewModel.dismissBirthdaySnoozePicker()
                viewModel.openBirthdayWishById(
                    contactId = snoozeContactId,
                    fallbackName = snoozeContactName,
                    directOpenApp = true,
                )
            },
            onDismiss = viewModel::dismissBirthdaySnoozePicker,
        )
    }

    // Long-press 1-Tap App Actions Sheet (Figma Frame 5) with Biometric Lock, inline folder chips & Quick Shortcuts
    uiState.selectedAppForSheet?.let { selectedApp ->
        val currentFolder = uiState.folders
            .firstOrNull { f -> f.apps.any { it.componentKey == selectedApp.componentKey } }
        val preview = uiState.notificationPreviews[selectedApp.packageName]
        val isLocked = viewModel.isAppBiometricallyLocked(selectedApp)
        val sheetContext = androidx.compose.ui.platform.LocalContext.current
        val isCriticalApp = remember(selectedApp.packageName, sheetContext) {
            com.zenith.launcher.util.SocialMediaTimerEngine.isCriticalPackage(
                selectedApp.packageName,
                com.zenith.launcher.service.SocialMediaTimerCoordinator.resolveProtectedPackages(sheetContext),
            )
        }
        AppActionsBottomSheet(
            app = selectedApp,
            favoriteCount = uiState.favoriteApps.size,
            currentFolderName = currentFolder?.name,
            currentFolderId = currentFolder?.id,
            folders = uiState.folders,
            notificationPreview = preview,
            isAppLocked = isLocked,
            isProtectedCritical = isCriticalApp,
            onToggleAppLock = {
                if (isLocked) {
                    onAuthenticateBiometrics(
                        "Unlock ${selectedApp.displayLabel}",
                        "Authenticate to remove Biometric Lock",
                    ) {
                        viewModel.toggleAppBiometricLock(selectedApp)
                    }
                } else {
                    viewModel.toggleAppBiometricLock(selectedApp)
                }
            },
            loadAppIcon = viewModel::loadAppIcon,
            loadAppShortcuts = viewModel::loadAppShortcuts,
            onShortcutClick = viewModel::launchAppShortcut,
            onDismiss = viewModel::dismissAppActions,
            onToggleFavorite = { viewModel.toggleFavorite(selectedApp) },
            onMoveToFolder = { viewModel.openFolderPickerForApp(selectedApp) },
            onMoveToFolderDirect = { folder -> viewModel.moveAppToFolder(selectedApp, folder) },
            onRemoveFromFolderDirect = { viewModel.removeAppFromFolder(selectedApp) },
            onCreateNewFolderForApp = { viewModel.openCreateFolderDialog(seedApp = selectedApp) },
            onMoveFavoriteUp = { viewModel.moveFavoriteUp(selectedApp) },
            onMoveFavoriteDown = { viewModel.moveFavoriteDown(selectedApp) },
            onRename = { viewModel.openRenameDialog(selectedApp) },
            onHide = { viewModel.hideApp(selectedApp) },
            onAppInfo = { viewModel.openAppInfo(selectedApp) },
            onUninstall = { viewModel.uninstallApp(selectedApp) },
        )
    }

    // Move app to existing folder or create new folder
    uiState.folderPickerApp?.let { app ->
        com.zenith.launcher.ui.home.MoveToFolderDialog(
            app = app,
            folders = uiState.folders,
            suggestedFolders = uiState.suggestedFolders,
            liquidGlassEnabled = glassEnabled,
            onMoveToFolder = { folder -> viewModel.moveAppToFolder(app, folder) },
            onRemoveFromFolder = { viewModel.removeAppFromFolder(app) },
            onCreateNewFolder = { viewModel.openCreateFolderDialog(seedApp = app) },
            onAcceptSuggestion = { suggestion ->
                viewModel.dismissFolderPicker()
                viewModel.createFolder(
                    name = suggestion.name,
                    appKeys = suggestion.apps.map { it.componentKey },
                    onHomePage = true,
                )
            },
            onDismiss = viewModel::dismissFolderPicker,
        )
    }

    // Create new folder wizard (supports optional seed app, drag-merge pair, and source page)
    if (uiState.showCreateFolderDialog) {
        val session = uiState.createFolderSession
        val seedKeys = session?.seedApps?.map { it.componentKey }
            ?: listOfNotNull(uiState.createFolderSeedApp?.componentKey)
        val initialName = session?.suggestedName.orEmpty()
        val initialOnHomePage = session?.onHomePage ?: true
        androidx.compose.runtime.key(session ?: seedKeys) {
            com.zenith.launcher.ui.home.FolderSetupWizard(
                title = if (session?.fromDragMerge == true) "Group Into Folder" else "Create Folder",
                initialName = initialName,
                initialSelectedKeys = seedKeys,
                initialOnHomePage = initialOnHomePage,
                isEditing = false,
                liquidGlassEnabled = glassEnabled,
                allVisibleApps = uiState.visibleApps,
                gridColumns = uiState.settings.homeGridColumns,
                homeRows = uiState.settings.homeGridRows,
                secondaryRows = uiState.settings.secondaryGridRows,
                loadAppIcon = viewModel::loadAppIcon,
                onSave = { name, keys, onHome, appearance ->
                    viewModel.createFolder(name, keys, onHome, appearance)
                },
                onDismiss = viewModel::dismissCreateFolderDialog,
            )
        }
    }

    // Edit existing folder wizard (atomic name + apps + order + placement + OnePlus style update)
    uiState.editingFolder?.let { folder ->
        androidx.compose.runtime.key(folder.id) {
            com.zenith.launcher.ui.home.FolderSetupWizard(
                title = "Customize \"${folder.name}\"",
                initialName = folder.name,
                initialSelectedKeys = folder.apps.map { it.componentKey },
                initialOnHomePage = folder.onHomePage,
                initialAppearance = folder.appearance,
                isEditing = true,
                liquidGlassEnabled = glassEnabled,
                allVisibleApps = uiState.visibleApps,
                gridColumns = uiState.settings.homeGridColumns,
                homeRows = uiState.settings.homeGridRows,
                secondaryRows = uiState.settings.secondaryGridRows,
                loadAppIcon = viewModel::loadAppIcon,
                onSave = { name, keys, onHome, appearance ->
                    viewModel.updateFolder(folder.id, name, keys, onHome, appearance)
                },
                onDismiss = viewModel::dismissEditFolderApps,
            )
        }
    }

    // Rename dialog
    uiState.renameDialogApp?.let { appToRename ->
        RenameAppDialog(
            app = appToRename,
            liquidGlassEnabled = glassEnabled,
            onDismiss = viewModel::dismissRenameDialog,
            onSave = { newName -> viewModel.renameApp(appToRename, newName) },
        )
    }

    // Contact Birthday Wish submenu (selectable messaging app + auto-send SMS + custom message + time)
    uiState.selectedBirthdayForWish?.let { birthdayContact ->
        com.zenith.launcher.ui.home.SendBirthdayWishDialog(
            contact = birthdayContact,
            defaultWishHour = uiState.settings.birthdayWishHour,
            defaultWishMinute = uiState.settings.birthdayWishMinute,
            use24HourClock = uiState.settings.use24HourClock,
            liquidGlassEnabled = glassEnabled,
            todaysBirthdays = uiState.todaysBirthdays,
            onSelectBirthdayContact = viewModel::openBirthdayWishDialog,
            availableMessagingApps = uiState.birthdayMessagingApps,
            defaultChannel = uiState.settings.birthdayDefaultChannel,
            onSelectChannel = { channelId ->
                viewModel.setContactBirthdayChannel(birthdayContact.contactId, channelId)
            },
            onSendViaChannel = { msg, channelId ->
                viewModel.sendBirthdayViaChannel(birthdayContact, msg, channelId)
            },
            autoSendSms = uiState.settings.birthdayAutoSendSms,
            hasSmsPermission = uiState.hasSmsPermission,
            canScheduleExactAlarms = uiState.canScheduleExactAlarms,
            onToggleAutoSendSms = viewModel::setBirthdayAutoSendSms,
            onRequestSmsPermission = onRequestSmsPermission,
            onOpenExactAlarmSettings = viewModel::openExactAlarmSettings,
            onSaveCustomMessage = { msg ->
                viewModel.setContactCustomWishMessage(birthdayContact.contactId, msg)
            },
            onResetSentStatus = {
                viewModel.resetBirthdayWishSent(birthdayContact.contactId)
            },
            onMarkSentManually = {
                viewModel.markBirthdayWishSentYear(
                    birthdayContact.contactId,
                    com.zenith.launcher.util.BirthdayEngine.currentYear(),
                )
            },
            onSendSms = { msg -> viewModel.sendBirthdaySms(birthdayContact, msg) },
            onSendWhatsApp = { msg -> viewModel.sendBirthdayWhatsApp(birthdayContact, msg) },
            onShareWish = { msg -> viewModel.shareBirthdayWish(msg, birthdayContact) },
            onCallContact = { viewModel.callBirthdayContact(birthdayContact) },
            onScheduleWishTime = { h, m ->
                viewModel.setContactCustomWishTime(birthdayContact.contactId, h, m)
                onRequestNotificationPermission()
            },
            onClearCustomWishTime = {
                viewModel.clearContactCustomWishTime(birthdayContact.contactId)
            },
            onDismiss = viewModel::dismissBirthdayWishDialog,
        )
    }

    // Android 13–16 Restricted Settings Guide when SEND_SMS is silently auto-denied on sideloaded APKs
    if (showRestrictedSmsGuide && !uiState.hasSmsPermission) {
        com.zenith.launcher.ui.components.LiquidGlassDialog(
            title = "Allow Restricted SMS Permission",
            subtitle = "Required once on Android 13–16 for sideloaded APKs",
            liquidGlassEnabled = glassEnabled,
            onDismissRequest = onDismissRestrictedSmsGuide,
            actions = {
                com.zenith.launcher.ui.components.LiquidGlassDialogButton(
                    label = "Not Now",
                    onClick = onDismissRestrictedSmsGuide,
                )
                com.zenith.launcher.ui.components.LiquidGlassDialogButton(
                    label = "Open App Info",
                    primary = true,
                    onClick = {
                        onDismissRestrictedSmsGuide()
                        viewModel.openZenithAppInfoSettings()
                    },
                )
            },
        ) {
            Text(
                text = "Android automatically blocks the SMS prompt for apps installed outside the Play Store:\n\n" +
                    "1. Tap \"Open App Info\" below.\n" +
                    "2. Tap the three dots (⋮) in the top-right corner → \"Allow restricted settings\".\n" +
                    "3. Tap \"Permissions\" → \"SMS\" → \"Allow\".\n\n" +
                    "Tip: You can also pick WhatsApp, Telegram, or any other installed messaging app directly inside the Birthday Wish dialog without needing SMS permission.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.92f),
            )
        }
    }

    // In-app OTA Update dialog (auto-refreshes unknown-sources permission when returning from Android Settings)
    if (showUpdateDialog) {
        val canInstallPackages = remember(isWindowFocused, updateStatus) {
            viewModel.canRequestPackageInstalls()
        }
        com.zenith.launcher.ui.components.AppUpdateDialog(
            status = updateStatus,
            canInstallPackages = canInstallPackages,
            liquidGlassEnabled = glassEnabled,
            onDownload = viewModel::downloadUpdate,
            onInstallNow = viewModel::installDownloadedUpdate,
            onAllowUnknownSources = viewModel::openInstallUnknownAppsSettings,
            onOpenInBrowser = viewModel::openUpdateUrl,
            onOpenPlayStore = viewModel::openPlayStoreForUpdate,
            onRetryCheck = { viewModel.checkForUpdates(force = true, openDialogOnManual = true) },
            onDismiss = viewModel::dismissUpdateDialog,
        )
    }

    // Google Play compliant Prominent Disclosure for optional AccessibilityService
    if (showAccessibilityDialog) {
        FeatureSetupDialog(
            spec = SetupStepSpec(
                id = "accessibility_disclosure",
                title = "Accessibility Service",
                description = "Optional permission solely for gestures (lock, shade, Recents), closing timed apps at your limit, and opt-in reply polish inside allow-listed chat apps. Banking, password, and auth screens are always blocked.",
                accent = SetupAccent.CYAN_BLUE,
                heroResId = R.drawable.setup_hero_privacy,
                actionLabel = "Agree & Open Settings",
            ),
            onConfirm = {
                showAccessibilityDialog = false
                viewModel.openAccessibilitySettings()
            },
            onDismiss = { showAccessibilityDialog = false },
        )
    }
}
