package com.zenith.launcher

import android.app.Application
import com.zenith.launcher.data.AppRepository
import com.zenith.launcher.data.AppUpdateRepository
import com.zenith.launcher.data.BirthdayRepository
import com.zenith.launcher.data.DeviceStatusMonitor
import com.zenith.launcher.data.SettingsRepository
import com.zenith.launcher.data.TiltSensorMonitor
import com.zenith.launcher.data.WeatherRepository

class ZenithApplication : Application() {
    val settingsRepository: SettingsRepository by lazy { SettingsRepository(this) }
    val appRepository: AppRepository by lazy { AppRepository(this) }
    val deviceStatusMonitor: DeviceStatusMonitor by lazy { DeviceStatusMonitor(this) }
    val weatherRepository: WeatherRepository by lazy { WeatherRepository(this) }
    val tiltSensorMonitor: TiltSensorMonitor by lazy { TiltSensorMonitor(this) }
    val birthdayRepository: BirthdayRepository by lazy { BirthdayRepository(this) }
    val appUpdateRepository: AppUpdateRepository by lazy { AppUpdateRepository(this) }
}
