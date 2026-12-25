package com.zenith.launcher.service

import android.service.dreams.DreamService
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.ComposeView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.zenith.launcher.ZenithApplication
import com.zenith.launcher.model.ThemeMode
import com.zenith.launcher.ui.charging.ChargingStandbyScreen
import com.zenith.launcher.ui.theme.ZenithTheme

/**
 * Official Android Screen Saver (DreamService) providing an OLED-safe StandBy Charging HUD
 * when the phone is docked or charging (Settings -> Display -> Screen saver -> Zenith StandBy).
 */
class ZenithChargingDreamService : DreamService(), LifecycleOwner, SavedStateRegistryOwner {

    private val lifecycleRegistry = LifecycleRegistry(this)
    private val savedStateController = SavedStateRegistryController.create(this)

    override val lifecycle: Lifecycle get() = lifecycleRegistry
    override val savedStateRegistry: SavedStateRegistry get() = savedStateController.savedStateRegistry

    override fun onCreate() {
        super.onCreate()
        savedStateController.performRestore(null)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_CREATE)
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        isInteractive = true
        isFullscreen = true
        isScreenBright = false // OLED dim charging display

        val app = application as ZenithApplication
        val composeView = ComposeView(this).apply {
            setViewTreeLifecycleOwner(this@ZenithChargingDreamService)
            setViewTreeSavedStateRegistryOwner(this@ZenithChargingDreamService)
            setContent {
                val settings by app.settingsRepository.settingsFlow.collectAsState(initial = com.zenith.launcher.model.LauncherSettings())
                val status by app.deviceStatusMonitor.observeStatus().collectAsState(initial = com.zenith.launcher.model.DeviceStatus())
                val weather by app.weatherRepository.weatherState.collectAsState()
                val unreadMap by ZenithNotificationListenerService.unreadCounts.collectAsState()
                val nowPlaying by ZenithNotificationListenerService.nowPlaying.collectAsState()

                ZenithTheme(themeMode = ThemeMode.AMOLED, useDynamicColor = settings.useDynamicColor) {
                    ChargingStandbyScreen(
                        deviceStatus = status,
                        weatherState = weather,
                        useFahrenheit = settings.useFahrenheit,
                        use24HourClock = settings.use24HourClock,
                        unreadTotal = unreadMap.values.sum(),
                        nowPlaying = if (settings.showNowPlayingPill) nowPlaying else null,
                        isPreview = false,
                        onDismiss = { finish() },
                    )
                }
            }
        }
        setContentView(composeView)
    }

    override fun onDreamingStarted() {
        super.onDreamingStarted()
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_START)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_RESUME)
    }

    override fun onDreamingStopped() {
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_PAUSE)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_STOP)
        super.onDreamingStopped()
    }

    override fun onDestroy() {
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_DESTROY)
        super.onDestroy()
    }
}
