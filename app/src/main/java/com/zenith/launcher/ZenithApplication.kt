package com.zenith.launcher

import android.app.Application
import com.zenith.launcher.assistant.ConversationAssistantCoordinator
import com.zenith.launcher.assistant.SecureAssistantStore
import com.zenith.launcher.data.AppRepository
import com.zenith.launcher.data.AppUpdateRepository
import com.zenith.launcher.data.BirthdayRepository
import com.zenith.launcher.data.DeviceStatusMonitor
import com.zenith.launcher.data.SettingsRepository
import com.zenith.launcher.data.SmartCardsRepository
import com.zenith.launcher.data.TiltSensorMonitor
import com.zenith.launcher.data.WeatherRepository
import com.zenith.launcher.health.hydration.HealthConnectHydrationAdapter
import com.zenith.launcher.health.hydration.HydrationRepository

class ZenithApplication : Application() {
    val settingsRepository: SettingsRepository by lazy { SettingsRepository(this) }
    val appRepository: AppRepository by lazy { AppRepository(this) }
    val deviceStatusMonitor: DeviceStatusMonitor by lazy { DeviceStatusMonitor(this) }
    val weatherRepository: WeatherRepository by lazy { WeatherRepository(this) }
    val tiltSensorMonitor: TiltSensorMonitor by lazy { TiltSensorMonitor(this) }
    val birthdayRepository: BirthdayRepository by lazy { BirthdayRepository(this) }
    val appUpdateRepository: AppUpdateRepository by lazy { AppUpdateRepository(this) }
    val smartCardsRepository: SmartCardsRepository by lazy { SmartCardsRepository(this) }
    val assistantStore: SecureAssistantStore by lazy { ConversationAssistantCoordinator.ensureInitialized(this) }
    val hydrationRepository: HydrationRepository by lazy { HydrationRepository(this) }
    val healthConnectHydrationAdapter: HealthConnectHydrationAdapter by lazy { HealthConnectHydrationAdapter(this) }
}
