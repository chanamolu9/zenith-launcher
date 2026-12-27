package com.zenith.launcher.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.zenith.launcher.model.AppFolder
import com.zenith.launcher.model.AppIconShape
import com.zenith.launcher.model.AppLabelFontSize
import com.zenith.launcher.model.ClockStyle
import com.zenith.launcher.model.FocusMode
import com.zenith.launcher.model.GestureAction
import com.zenith.launcher.model.GlassIconStyle
import com.zenith.launcher.model.HomeAlignment
import com.zenith.launcher.model.HomeLayoutMode
import com.zenith.launcher.model.LauncherSettings
import com.zenith.launcher.model.QuickNote
import com.zenith.launcher.model.ThemeMode
import com.zenith.launcher.model.WeatherBackdropMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException
import java.util.UUID

private val Context.launcherDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "zenith_launcher_prefs"
)

class SettingsRepository(private val dataStore: DataStore<Preferences>) {

    constructor(context: Context) : this(context.applicationContext.launcherDataStore)

    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val USE_DYNAMIC_COLOR = booleanPreferencesKey("use_dynamic_color")
        val LIQUID_GLASS_ENABLED = booleanPreferencesKey("liquid_glass_enabled")
        val GLASS_ICON_STYLE = stringPreferencesKey("glass_icon_style")
        val APP_ICON_SHAPE = stringPreferencesKey("app_icon_shape")
        val GLASS_FROST_LEVEL = floatPreferencesKey("glass_frost_level")
        val DYNAMIC_SKY_ACCENT = booleanPreferencesKey("dynamic_sky_accent")
        val ICON_PACK_PACKAGE = stringPreferencesKey("icon_pack_package")
        val TILT_EFFECTS_ENABLED = booleanPreferencesKey("tilt_effects_enabled")
        val MULTI_PAGE_HOME = booleanPreferencesKey("multi_page_home")
        val WEATHER_BACKDROP_MODE = stringPreferencesKey("weather_backdrop_mode")
        val USE_FAHRENHEIT = booleanPreferencesKey("use_fahrenheit")
        val SHOW_WALLPAPER = booleanPreferencesKey("show_wallpaper")
        val WALLPAPER_SCRIM_ALPHA = floatPreferencesKey("wallpaper_scrim_alpha")
        val CLOCK_STYLE = stringPreferencesKey("clock_style")
        val USE_24_HOUR_CLOCK = booleanPreferencesKey("use_24_hour_clock")
        val SHOW_DATE = booleanPreferencesKey("show_date")
        val SHOW_BATTERY_WIDGET = booleanPreferencesKey("show_battery_widget")
        val SHOW_SMART_GLASS_CARD = booleanPreferencesKey("show_smart_glass_card")
        val SHOW_QUICK_NOTES_WIDGET = booleanPreferencesKey("show_quick_notes_widget")
        val SHOW_FREQUENT_APPS_DOCK = booleanPreferencesKey("show_frequent_apps_dock")
        val SHOW_NOW_PLAYING_PILL = booleanPreferencesKey("show_now_playing_pill")
        val SHOW_NOTIFICATION_DOTS = booleanPreferencesKey("show_notification_dots")
        val SHOW_UNREAD_BADGE_COUNT = booleanPreferencesKey("show_unread_badge_count")
        val SHOW_NOTIFICATION_PREVIEWS = booleanPreferencesKey("show_notification_previews")
        val SHOW_RECENT_APPS_IN_DRAWER = booleanPreferencesKey("show_recent_apps_in_drawer")
        val SHOW_VOICE_MIC_ON_DOCK = booleanPreferencesKey("show_voice_mic_on_dock")
        val SHOW_HOME_ICONS = booleanPreferencesKey("show_home_icons")
        val HOME_LAYOUT_MODE = stringPreferencesKey("home_layout_mode")
        val HOME_GRID_COLUMNS = intPreferencesKey("home_grid_columns")
        val HOME_GRID_ROWS = intPreferencesKey("home_grid_rows")
        val SECONDARY_GRID_ROWS = intPreferencesKey("secondary_grid_rows")
        val APP_LABEL_FONT_SIZE = stringPreferencesKey("app_label_font_size")
        val SHOW_DRAWER_ICONS = booleanPreferencesKey("show_drawer_icons")
        val HOME_ALIGNMENT = stringPreferencesKey("home_alignment")
        val AUTO_OPEN_KEYBOARD = booleanPreferencesKey("auto_open_keyboard")
        val AUTO_LAUNCH_SINGLE = booleanPreferencesKey("auto_launch_single")
        val ACTIVE_FOCUS_MODE = stringPreferencesKey("active_focus_mode")
        val AUTO_FOCUS_SCHEDULE_ENABLED = booleanPreferencesKey("auto_focus_schedule_enabled")
        val WORK_FOCUS_START_HOUR = intPreferencesKey("work_focus_start_hour")
        val WORK_FOCUS_END_HOUR = intPreferencesKey("work_focus_end_hour")
        val WIND_DOWN_START_HOUR = intPreferencesKey("wind_down_start_hour")
        val WIND_DOWN_END_HOUR = intPreferencesKey("wind_down_end_hour")
        val CONTROL_CENTER_ENABLED = booleanPreferencesKey("control_center_enabled")
        val CUSTOM_APP_SWITCHER_ENABLED = booleanPreferencesKey("custom_app_switcher_enabled")
        val GESTURE_HAPTICS_ENABLED = booleanPreferencesKey("gesture_haptics_enabled")
        val DAILY_REBOOT_ENABLED = booleanPreferencesKey("daily_reboot_enabled")
        val DAILY_REBOOT_HOUR = intPreferencesKey("daily_reboot_hour")
        val DAILY_REBOOT_MINUTE = intPreferencesKey("daily_reboot_minute")
        val SOCIAL_TIMER_ENABLED = booleanPreferencesKey("social_timer_enabled")
        val SOCIAL_TIMER_LIMIT_MINUTES = intPreferencesKey("social_timer_limit_minutes")
        val SOCIAL_TIMER_DAILY_CAP_MINUTES = intPreferencesKey("social_timer_daily_cap_minutes")
        val SOCIAL_TIMER_BREATH_PAUSE = booleanPreferencesKey("social_timer_breath_pause")
        val SOCIAL_TIMER_EXPLICITLY_EMPTY = booleanPreferencesKey("social_timer_explicitly_empty")
        val SOCIAL_TIMER_PACKAGES = stringPreferencesKey("social_timer_packages")
        val LOCKED_APP_PACKAGES = stringPreferencesKey("locked_app_packages")
        val LOCK_HIDDEN_VAULT = booleanPreferencesKey("lock_hidden_vault")
        val CONTACT_BIRTHDAYS_ENABLED = booleanPreferencesKey("contact_birthdays_enabled")
        val BIRTHDAY_AUTO_SEND_SMS = booleanPreferencesKey("birthday_auto_send_sms")
        val BIRTHDAY_WISH_HOUR = intPreferencesKey("birthday_wish_hour")
        val BIRTHDAY_WISH_MINUTE = intPreferencesKey("birthday_wish_minute")
        val CONTACT_BIRTHDAY_WISH_TIMES = stringPreferencesKey("contact_birthday_wish_times")
        val CONTACT_BIRTHDAY_MESSAGES = stringPreferencesKey("contact_birthday_messages")
        val BIRTHDAY_DEFAULT_CHANNEL = stringPreferencesKey("birthday_default_channel")
        val CONTACT_BIRTHDAY_CHANNELS = stringPreferencesKey("contact_birthday_channels")
        val CONTACT_BIRTHDAY_AUTO_SEND_IDS = stringSetPreferencesKey("contact_birthday_auto_send_ids")
        val BIRTHDAY_WISH_SENT_YEARS = stringPreferencesKey("birthday_wish_sent_years")
        val OWNER_BIRTHDAY_MONTH = intPreferencesKey("owner_birthday_month")
        val OWNER_BIRTHDAY_DAY = intPreferencesKey("owner_birthday_day")
        val OWNER_NAME = stringPreferencesKey("owner_name")
        val LAST_OWNER_BIRTHDAY_YEAR = intPreferencesKey("last_owner_birthday_year")
        val ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")
        val SETUP_WALKTHROUGH_VERSION = intPreferencesKey("setup_walkthrough_version")
        val SHOW_WORK_PROFILE_APPS = booleanPreferencesKey("show_work_profile_apps")
        val SHOW_HYDRATION_HOME_CARD = booleanPreferencesKey("show_hydration_home_card")
        val AUTO_CHECK_UPDATES = booleanPreferencesKey("auto_check_updates")
        val SWIPE_UP_ACTION = stringPreferencesKey("swipe_up_action")
        val SWIPE_DOWN_ACTION = stringPreferencesKey("swipe_down_action")
        val SWIPE_LEFT_ACTION = stringPreferencesKey("swipe_left_action")
        val SWIPE_RIGHT_ACTION = stringPreferencesKey("swipe_right_action")
        val DOUBLE_TAP_ACTION = stringPreferencesKey("double_tap_action")
        val FAVORITE_KEYS = stringPreferencesKey("favorite_keys")
        val RECENT_KEYS = stringPreferencesKey("recent_keys")
        val LAUNCH_COUNTS = stringPreferencesKey("launch_counts")
        val HIDDEN_KEYS = stringPreferencesKey("hidden_keys")
        val CUSTOM_LABELS = stringPreferencesKey("custom_labels")
        val QUICK_NOTES = stringPreferencesKey("quick_notes")
        val FOLDERS = stringPreferencesKey("folders")
        val FOLDER_APPEARANCES = stringPreferencesKey("folder_appearances")
        val HOME_ORDER_KEYS = stringPreferencesKey("home_order_keys")
        val SECONDARY_ORDER_KEYS = stringPreferencesKey("secondary_order_keys")
    }

    val settingsFlow: Flow<LauncherSettings> = dataStore.data
        .catch { ex ->
            if (ex is IOException) emit(emptyPreferences()) else throw ex
        }
        .map { prefs ->
            LauncherSettings(
                themeMode = prefs[Keys.THEME_MODE].toEnumOrDefault(ThemeMode.AMOLED),
                useDynamicColor = prefs[Keys.USE_DYNAMIC_COLOR] ?: true,
                liquidGlassEnabled = prefs[Keys.LIQUID_GLASS_ENABLED] ?: true,
                glassIconStyle = prefs[Keys.GLASS_ICON_STYLE].toEnumOrDefault(GlassIconStyle.CRYSTAL_LENS),
                appIconShape = prefs[Keys.APP_ICON_SHAPE].toEnumOrDefault(AppIconShape.ADAPTIVE),
                glassFrostLevel = (prefs[Keys.GLASS_FROST_LEVEL] ?: 1.0f).coerceIn(0.55f, 1.35f),
                dynamicSkyAccent = prefs[Keys.DYNAMIC_SKY_ACCENT] ?: false,
                iconPackPackage = prefs[Keys.ICON_PACK_PACKAGE] ?: "",
                tiltEffectsEnabled = prefs[Keys.TILT_EFFECTS_ENABLED] ?: true,
                multiPageHomeEnabled = prefs[Keys.MULTI_PAGE_HOME] ?: true,
                weatherBackdropMode = prefs[Keys.WEATHER_BACKDROP_MODE].toEnumOrDefault(WeatherBackdropMode.LIVE),
                useFahrenheit = prefs[Keys.USE_FAHRENHEIT] ?: true,
                showWallpaper = prefs[Keys.SHOW_WALLPAPER] ?: false,
                wallpaperScrimAlpha = prefs[Keys.WALLPAPER_SCRIM_ALPHA] ?: 0.50f,
                clockStyle = prefs[Keys.CLOCK_STYLE].toEnumOrDefault(ClockStyle.MINIMAL),
                use24HourClock = prefs[Keys.USE_24_HOUR_CLOCK] ?: false,
                showDate = prefs[Keys.SHOW_DATE] ?: true,
                showBatteryWidget = prefs[Keys.SHOW_BATTERY_WIDGET] ?: false,
                showSmartGlassCard = prefs[Keys.SHOW_SMART_GLASS_CARD] ?: true,
                showQuickNotesWidget = prefs[Keys.SHOW_QUICK_NOTES_WIDGET] ?: true,
                showFrequentAppsDock = prefs[Keys.SHOW_FREQUENT_APPS_DOCK] ?: true,
                showNowPlayingPill = prefs[Keys.SHOW_NOW_PLAYING_PILL] ?: true,
                showNotificationDots = prefs[Keys.SHOW_NOTIFICATION_DOTS] ?: true,
                showUnreadBadgeCount = prefs[Keys.SHOW_UNREAD_BADGE_COUNT] ?: false,
                showNotificationPreviews = prefs[Keys.SHOW_NOTIFICATION_PREVIEWS] ?: true,
                showRecentAppsInDrawer = prefs[Keys.SHOW_RECENT_APPS_IN_DRAWER] ?: true,
                showVoiceMicOnDock = prefs[Keys.SHOW_VOICE_MIC_ON_DOCK] ?: true,
                showHomeIcons = prefs[Keys.SHOW_HOME_ICONS] ?: true,
                homeLayoutMode = prefs[Keys.HOME_LAYOUT_MODE].toEnumOrDefault(HomeLayoutMode.GRID),
                homeGridColumns = (prefs[Keys.HOME_GRID_COLUMNS] ?: 4).coerceIn(3, 5),
                homeGridRows = (prefs[Keys.HOME_GRID_ROWS] ?: 6).coerceIn(4, 8),
                secondaryGridRows = (prefs[Keys.SECONDARY_GRID_ROWS] ?: 7).coerceIn(5, 9),
                appLabelFontSize = prefs[Keys.APP_LABEL_FONT_SIZE].toEnumOrDefault(AppLabelFontSize.MEDIUM),
                showDrawerIcons = prefs[Keys.SHOW_DRAWER_ICONS] ?: true,
                homeAlignment = prefs[Keys.HOME_ALIGNMENT].toEnumOrDefault(HomeAlignment.START),
                autoOpenKeyboardInDrawer = prefs[Keys.AUTO_OPEN_KEYBOARD] ?: true,
                autoLaunchSingleResult = prefs[Keys.AUTO_LAUNCH_SINGLE] ?: false,
                activeFocusMode = prefs[Keys.ACTIVE_FOCUS_MODE].toEnumOrDefault(FocusMode.STANDARD),
                autoFocusScheduleEnabled = prefs[Keys.AUTO_FOCUS_SCHEDULE_ENABLED] ?: false,
                workFocusStartHour = (prefs[Keys.WORK_FOCUS_START_HOUR] ?: 9).coerceIn(0, 23),
                workFocusEndHour = (prefs[Keys.WORK_FOCUS_END_HOUR] ?: 17).coerceIn(0, 23),
                windDownStartHour = (prefs[Keys.WIND_DOWN_START_HOUR] ?: 22).coerceIn(0, 23),
                windDownEndHour = (prefs[Keys.WIND_DOWN_END_HOUR] ?: 7).coerceIn(0, 23),
                controlCenterEnabled = prefs[Keys.CONTROL_CENTER_ENABLED] ?: true,
                customAppSwitcherEnabled = prefs[Keys.CUSTOM_APP_SWITCHER_ENABLED] ?: true,
                gestureHapticsEnabled = prefs[Keys.GESTURE_HAPTICS_ENABLED] ?: true,
                dailyRebootEnabled = prefs[Keys.DAILY_REBOOT_ENABLED] ?: false,
                dailyRebootHour = (prefs[Keys.DAILY_REBOOT_HOUR] ?: 3).coerceIn(0, 23),
                dailyRebootMinute = (prefs[Keys.DAILY_REBOOT_MINUTE] ?: 0).coerceIn(0, 59),
                socialTimerEnabled = prefs[Keys.SOCIAL_TIMER_ENABLED] ?: false,
                socialTimerLimitMinutes = (prefs[Keys.SOCIAL_TIMER_LIMIT_MINUTES] ?: 15).coerceIn(1, 240),
                socialTimerDailyCapMinutes = (prefs[Keys.SOCIAL_TIMER_DAILY_CAP_MINUTES] ?: 0).coerceIn(0, 360),
                socialTimerBreathPauseEnabled = prefs[Keys.SOCIAL_TIMER_BREATH_PAUSE] ?: false,
                socialTimerExplicitlyEmpty = prefs[Keys.SOCIAL_TIMER_EXPLICITLY_EMPTY] ?: false,
                socialTimerPackages = SettingsCodec.decodeList(prefs[Keys.SOCIAL_TIMER_PACKAGES]).toSet(),
                lockedAppPackages = SettingsCodec.decodeList(prefs[Keys.LOCKED_APP_PACKAGES]).toSet(),
                lockHiddenVault = prefs[Keys.LOCK_HIDDEN_VAULT] ?: false,
                contactBirthdaysEnabled = prefs[Keys.CONTACT_BIRTHDAYS_ENABLED] ?: true,
                birthdayAutoSendSms = prefs[Keys.BIRTHDAY_AUTO_SEND_SMS] ?: true,
                birthdayWishHour = (prefs[Keys.BIRTHDAY_WISH_HOUR] ?: 9).coerceIn(0, 23),
                birthdayWishMinute = (prefs[Keys.BIRTHDAY_WISH_MINUTE] ?: 0).coerceIn(0, 59),
                contactBirthdayWishTimes = SettingsCodec.decodeMap(prefs[Keys.CONTACT_BIRTHDAY_WISH_TIMES]),
                contactBirthdayMessages = SettingsCodec.decodeMap(prefs[Keys.CONTACT_BIRTHDAY_MESSAGES]),
                birthdayDefaultChannel = prefs[Keys.BIRTHDAY_DEFAULT_CHANNEL]
                    ?.takeIf { it.isNotBlank() }
                    ?: com.zenith.launcher.util.BirthdayEngine.CHANNEL_SMS_AUTO,
                contactBirthdayChannels = SettingsCodec.decodeMap(prefs[Keys.CONTACT_BIRTHDAY_CHANNELS]),
                contactBirthdayAutoSendIds = prefs[Keys.CONTACT_BIRTHDAY_AUTO_SEND_IDS] ?: emptySet(),
                birthdayWishSentYears = SettingsCodec.decodeIntMap(prefs[Keys.BIRTHDAY_WISH_SENT_YEARS]),
                ownerBirthdayMonth = (prefs[Keys.OWNER_BIRTHDAY_MONTH] ?: 0).coerceIn(0, 12),
                ownerBirthdayDay = (prefs[Keys.OWNER_BIRTHDAY_DAY] ?: 0).coerceIn(0, 31),
                ownerName = prefs[Keys.OWNER_NAME] ?: "",
                lastOwnerBirthdayCelebratedYear = prefs[Keys.LAST_OWNER_BIRTHDAY_YEAR] ?: 0,
                onboardingCompleted = prefs[Keys.ONBOARDING_COMPLETED] ?: false,
                setupWalkthroughVersion = prefs[Keys.SETUP_WALKTHROUGH_VERSION] ?: 0,
                showWorkProfileApps = prefs[Keys.SHOW_WORK_PROFILE_APPS] ?: true,
                showHydrationHomeCard = prefs[Keys.SHOW_HYDRATION_HOME_CARD] ?: true,
                autoCheckUpdates = prefs[Keys.AUTO_CHECK_UPDATES] ?: true,
                swipeUpAction = prefs[Keys.SWIPE_UP_ACTION].toEnumOrDefault(GestureAction.APP_DRAWER),
                swipeDownAction = prefs[Keys.SWIPE_DOWN_ACTION].toEnumOrDefault(GestureAction.NOTIFICATIONS),
                swipeLeftAction = prefs[Keys.SWIPE_LEFT_ACTION].toEnumOrDefault(GestureAction.CAMERA),
                swipeRightAction = prefs[Keys.SWIPE_RIGHT_ACTION].toEnumOrDefault(GestureAction.QUICK_NOTES),
                doubleTapAction = prefs[Keys.DOUBLE_TAP_ACTION].toEnumOrDefault(GestureAction.LOCK_SCREEN),
                favoriteKeys = SettingsCodec.decodeList(prefs[Keys.FAVORITE_KEYS]),
                recentKeys = SettingsCodec.decodeList(prefs[Keys.RECENT_KEYS]),
                launchCounts = SettingsCodec.decodeIntMap(prefs[Keys.LAUNCH_COUNTS]),
                hiddenKeys = SettingsCodec.decodeList(prefs[Keys.HIDDEN_KEYS]).toSet(),
                customLabels = SettingsCodec.decodeMap(prefs[Keys.CUSTOM_LABELS]),
                quickNotes = SettingsCodec.decodeNotes(prefs[Keys.QUICK_NOTES]),
                folders = run {
                    val appearances = SettingsCodec.decodeFolderAppearances(prefs[Keys.FOLDER_APPEARANCES])
                    SettingsCodec.decodeFolders(prefs[Keys.FOLDERS]).map { folder ->
                        folder.copy(
                            appearance = appearances[folder.id]
                                ?: com.zenith.launcher.model.FolderAppearance(),
                        )
                    }
                },
                homeOrderKeys = SettingsCodec.decodeList(prefs[Keys.HOME_ORDER_KEYS]),
                secondaryOrderKeys = SettingsCodec.decodeList(prefs[Keys.SECONDARY_ORDER_KEYS]),
            )
        }

    suspend fun setThemeMode(mode: ThemeMode) = editPref { it[Keys.THEME_MODE] = mode.name }
    suspend fun setUseDynamicColor(enabled: Boolean) = editPref { it[Keys.USE_DYNAMIC_COLOR] = enabled }
    suspend fun setLiquidGlassEnabled(enabled: Boolean) = editPref { it[Keys.LIQUID_GLASS_ENABLED] = enabled }
    suspend fun setGlassIconStyle(style: GlassIconStyle) = editPref { it[Keys.GLASS_ICON_STYLE] = style.name }
    suspend fun setAppIconShape(shape: AppIconShape) = editPref { it[Keys.APP_ICON_SHAPE] = shape.name }
    suspend fun setGlassFrostLevel(level: Float) = editPref {
        it[Keys.GLASS_FROST_LEVEL] = level.coerceIn(0.55f, 1.35f)
    }
    suspend fun setDynamicSkyAccent(enabled: Boolean) = editPref { it[Keys.DYNAMIC_SKY_ACCENT] = enabled }
    suspend fun setIconPackPackage(packPackage: String) = editPref { it[Keys.ICON_PACK_PACKAGE] = packPackage.trim() }
    suspend fun setTiltEffectsEnabled(enabled: Boolean) = editPref { it[Keys.TILT_EFFECTS_ENABLED] = enabled }
    suspend fun setMultiPageHomeEnabled(enabled: Boolean) = editPref { it[Keys.MULTI_PAGE_HOME] = enabled }
    suspend fun setWeatherBackdropMode(mode: WeatherBackdropMode) = editPref { it[Keys.WEATHER_BACKDROP_MODE] = mode.name }
    suspend fun setUseFahrenheit(enabled: Boolean) = editPref { it[Keys.USE_FAHRENHEIT] = enabled }
    suspend fun setShowWallpaper(enabled: Boolean) = editPref { it[Keys.SHOW_WALLPAPER] = enabled }
    suspend fun setWallpaperScrimAlpha(alpha: Float) = editPref {
        it[Keys.WALLPAPER_SCRIM_ALPHA] = alpha.coerceIn(0.15f, 0.90f)
    }
    suspend fun setClockStyle(style: ClockStyle) = editPref { it[Keys.CLOCK_STYLE] = style.name }
    suspend fun setUse24HourClock(enabled: Boolean) = editPref { it[Keys.USE_24_HOUR_CLOCK] = enabled }
    suspend fun setShowDate(enabled: Boolean) = editPref { it[Keys.SHOW_DATE] = enabled }
    suspend fun setShowBatteryWidget(enabled: Boolean) = editPref { it[Keys.SHOW_BATTERY_WIDGET] = enabled }
    suspend fun setShowSmartGlassCard(enabled: Boolean) = editPref { it[Keys.SHOW_SMART_GLASS_CARD] = enabled }
    suspend fun setSetupWalkthroughVersion(version: Int) = editPref {
        it[Keys.SETUP_WALKTHROUGH_VERSION] = version
    }

    suspend fun setShowWorkProfileApps(enabled: Boolean) = editPref { it[Keys.SHOW_WORK_PROFILE_APPS] = enabled }
    suspend fun setOnboardingCompleted(completed: Boolean) = editPref { it[Keys.ONBOARDING_COMPLETED] = completed }
    suspend fun setShowHydrationHomeCard(enabled: Boolean) = editPref { it[Keys.SHOW_HYDRATION_HOME_CARD] = enabled }
    suspend fun setShowQuickNotesWidget(enabled: Boolean) = editPref { it[Keys.SHOW_QUICK_NOTES_WIDGET] = enabled }
    suspend fun setShowFrequentAppsDock(enabled: Boolean) = editPref { it[Keys.SHOW_FREQUENT_APPS_DOCK] = enabled }
    suspend fun setShowNowPlayingPill(enabled: Boolean) = editPref { it[Keys.SHOW_NOW_PLAYING_PILL] = enabled }
    suspend fun setShowNotificationDots(enabled: Boolean) = editPref { it[Keys.SHOW_NOTIFICATION_DOTS] = enabled }
    suspend fun setShowUnreadBadgeCount(enabled: Boolean) = editPref { it[Keys.SHOW_UNREAD_BADGE_COUNT] = enabled }
    suspend fun setShowNotificationPreviews(enabled: Boolean) = editPref { it[Keys.SHOW_NOTIFICATION_PREVIEWS] = enabled }
    suspend fun setShowRecentAppsInDrawer(enabled: Boolean) = editPref { it[Keys.SHOW_RECENT_APPS_IN_DRAWER] = enabled }
    suspend fun setShowVoiceMicOnDock(enabled: Boolean) = editPref { it[Keys.SHOW_VOICE_MIC_ON_DOCK] = enabled }
    suspend fun setShowHomeIcons(enabled: Boolean) = editPref { it[Keys.SHOW_HOME_ICONS] = enabled }
    suspend fun setHomeLayoutMode(mode: HomeLayoutMode) = editPref { it[Keys.HOME_LAYOUT_MODE] = mode.name }
    suspend fun setHomeGridColumns(columns: Int) = editPref { it[Keys.HOME_GRID_COLUMNS] = columns.coerceIn(3, 5) }
    suspend fun setHomeGridRows(rows: Int) = editPref { it[Keys.HOME_GRID_ROWS] = rows.coerceIn(4, 8) }
    suspend fun setSecondaryGridRows(rows: Int) = editPref { it[Keys.SECONDARY_GRID_ROWS] = rows.coerceIn(5, 9) }
    suspend fun setAppLabelFontSize(size: AppLabelFontSize) = editPref { it[Keys.APP_LABEL_FONT_SIZE] = size.name }
    suspend fun setShowDrawerIcons(enabled: Boolean) = editPref { it[Keys.SHOW_DRAWER_ICONS] = enabled }
    suspend fun setHomeAlignment(alignment: HomeAlignment) = editPref { it[Keys.HOME_ALIGNMENT] = alignment.name }
    suspend fun setAutoOpenKeyboard(enabled: Boolean) = editPref { it[Keys.AUTO_OPEN_KEYBOARD] = enabled }
    suspend fun setAutoLaunchSingleResult(enabled: Boolean) = editPref { it[Keys.AUTO_LAUNCH_SINGLE] = enabled }
    suspend fun setActiveFocusMode(mode: FocusMode) = editPref { it[Keys.ACTIVE_FOCUS_MODE] = mode.name }
    suspend fun setAutoFocusScheduleEnabled(enabled: Boolean) = editPref { it[Keys.AUTO_FOCUS_SCHEDULE_ENABLED] = enabled }
    suspend fun setWorkFocusHours(startHour: Int, endHour: Int) = editPref {
        it[Keys.WORK_FOCUS_START_HOUR] = startHour.coerceIn(0, 23)
        it[Keys.WORK_FOCUS_END_HOUR] = endHour.coerceIn(0, 23)
    }
    suspend fun setWindDownHours(startHour: Int, endHour: Int) = editPref {
        it[Keys.WIND_DOWN_START_HOUR] = startHour.coerceIn(0, 23)
        it[Keys.WIND_DOWN_END_HOUR] = endHour.coerceIn(0, 23)
    }
    suspend fun setControlCenterEnabled(enabled: Boolean) = editPref { it[Keys.CONTROL_CENTER_ENABLED] = enabled }
    suspend fun setCustomAppSwitcherEnabled(enabled: Boolean) = editPref { it[Keys.CUSTOM_APP_SWITCHER_ENABLED] = enabled }
    suspend fun setGestureHapticsEnabled(enabled: Boolean) = editPref { it[Keys.GESTURE_HAPTICS_ENABLED] = enabled }
    suspend fun setDailyRebootEnabled(enabled: Boolean) = editPref { it[Keys.DAILY_REBOOT_ENABLED] = enabled }
    suspend fun setDailyRebootTime(hour: Int, minute: Int) = editPref {
        it[Keys.DAILY_REBOOT_HOUR] = hour.coerceIn(0, 23)
        it[Keys.DAILY_REBOOT_MINUTE] = minute.coerceIn(0, 59)
    }
    suspend fun setSocialTimerEnabled(enabled: Boolean) = editPref { it[Keys.SOCIAL_TIMER_ENABLED] = enabled }
    suspend fun setSocialTimerLimitMinutes(minutes: Int) = editPref {
        it[Keys.SOCIAL_TIMER_LIMIT_MINUTES] = minutes.coerceIn(1, 240)
    }
    suspend fun setSocialTimerDailyCapMinutes(minutes: Int) = editPref {
        it[Keys.SOCIAL_TIMER_DAILY_CAP_MINUTES] = minutes.coerceIn(0, 360)
    }
    suspend fun setSocialTimerBreathPauseEnabled(enabled: Boolean) = editPref {
        it[Keys.SOCIAL_TIMER_BREATH_PAUSE] = enabled
    }
    suspend fun setSocialTimerPackages(
        packages: Set<String>,
        explicitlyEmpty: Boolean = false,
        protectedPackages: Set<String> = emptySet(),
    ) = editPref {
        val safe = packages.filterNot {
            com.zenith.launcher.util.SocialMediaTimerEngine.isCriticalPackage(it, protectedPackages)
        }
        it[Keys.SOCIAL_TIMER_PACKAGES] = SettingsCodec.encodeList(safe.sorted())
        it[Keys.SOCIAL_TIMER_EXPLICITLY_EMPTY] = safe.isEmpty() && explicitlyEmpty
    }
    suspend fun toggleLockedAppPackage(packageName: String) = editPref { prefs ->
        val set = SettingsCodec.decodeList(prefs[Keys.LOCKED_APP_PACKAGES]).toMutableSet()
        if (!set.add(packageName)) set.remove(packageName)
        prefs[Keys.LOCKED_APP_PACKAGES] = SettingsCodec.encodeList(set.toList().sorted())
    }
    suspend fun setLockHiddenVault(enabled: Boolean) = editPref {
        it[Keys.LOCK_HIDDEN_VAULT] = enabled
    }
    suspend fun setContactBirthdaysEnabled(enabled: Boolean) = editPref {
        it[Keys.CONTACT_BIRTHDAYS_ENABLED] = enabled
    }
    suspend fun setBirthdayWishTime(hour: Int, minute: Int) = editPref {
        it[Keys.BIRTHDAY_WISH_HOUR] = hour.coerceIn(0, 23)
        it[Keys.BIRTHDAY_WISH_MINUTE] = minute.coerceIn(0, 59)
    }
    suspend fun setContactCustomWishTime(contactId: String, hour: Int, minute: Int) = editPref { prefs ->
        val map = SettingsCodec.decodeMap(prefs[Keys.CONTACT_BIRTHDAY_WISH_TIMES]).toMutableMap()
        map[contactId] = BirthdayRepository.encodeHourMinute(hour, minute)
        prefs[Keys.CONTACT_BIRTHDAY_WISH_TIMES] = SettingsCodec.encodeMap(map)
    }
    suspend fun clearContactCustomWishTime(contactId: String) = editPref { prefs ->
        val map = SettingsCodec.decodeMap(prefs[Keys.CONTACT_BIRTHDAY_WISH_TIMES]).toMutableMap()
        map.remove(contactId)
        prefs[Keys.CONTACT_BIRTHDAY_WISH_TIMES] = SettingsCodec.encodeMap(map)
    }
    suspend fun setBirthdayAutoSendSms(enabled: Boolean) = editPref {
        it[Keys.BIRTHDAY_AUTO_SEND_SMS] = enabled
    }
    suspend fun setContactCustomWishMessage(contactId: String, message: String?) = editPref { prefs ->
        val map = SettingsCodec.decodeMap(prefs[Keys.CONTACT_BIRTHDAY_MESSAGES]).toMutableMap()
        val trimmed = message?.trim().orEmpty()
        if (trimmed.isEmpty()) {
            map.remove(contactId)
        } else {
            map[contactId] = trimmed
        }
        prefs[Keys.CONTACT_BIRTHDAY_MESSAGES] = SettingsCodec.encodeMap(map)
    }
    suspend fun setBirthdayDefaultChannel(channelId: String) = editPref {
        it[Keys.BIRTHDAY_DEFAULT_CHANNEL] = channelId.trim()
            .ifEmpty { com.zenith.launcher.util.BirthdayEngine.CHANNEL_SMS_AUTO }
    }
    suspend fun setContactBirthdayChannel(contactId: String, channelId: String?) = editPref { prefs ->
        val map = SettingsCodec.decodeMap(prefs[Keys.CONTACT_BIRTHDAY_CHANNELS]).toMutableMap()
        val trimmed = channelId?.trim().orEmpty()
        if (trimmed.isEmpty()) {
            map.remove(contactId)
        } else {
            map[contactId] = trimmed
        }
        prefs[Keys.CONTACT_BIRTHDAY_CHANNELS] = SettingsCodec.encodeMap(map)
    }
    suspend fun setContactBirthdayAutoSendEnabled(contactId: String, enabled: Boolean) = editPref { prefs ->
        val updated = (prefs[Keys.CONTACT_BIRTHDAY_AUTO_SEND_IDS] ?: emptySet()).toMutableSet()
        if (enabled) updated.add(contactId) else updated.remove(contactId)
        prefs[Keys.CONTACT_BIRTHDAY_AUTO_SEND_IDS] = updated
    }
    suspend fun markBirthdayWishSentYear(contactId: String, year: Int) = editPref { prefs ->
        val map = SettingsCodec.decodeIntMap(prefs[Keys.BIRTHDAY_WISH_SENT_YEARS]).toMutableMap()
        if ((map[contactId] ?: 0) < year) {
            map[contactId] = year
            prefs[Keys.BIRTHDAY_WISH_SENT_YEARS] = SettingsCodec.encodeIntMap(map)
        }
    }
    suspend fun clearBirthdayWishSentYear(contactId: String) = editPref { prefs ->
        val map = SettingsCodec.decodeIntMap(prefs[Keys.BIRTHDAY_WISH_SENT_YEARS]).toMutableMap()
        if (map.remove(contactId) != null) {
            prefs[Keys.BIRTHDAY_WISH_SENT_YEARS] = SettingsCodec.encodeIntMap(map)
        }
    }
    suspend fun setOwnerBirthday(month: Int, day: Int) = editPref {
        it[Keys.OWNER_BIRTHDAY_MONTH] = month.coerceIn(0, 12)
        it[Keys.OWNER_BIRTHDAY_DAY] = day.coerceIn(0, 31)
    }
    suspend fun setOwnerName(name: String) = editPref {
        it[Keys.OWNER_NAME] = name.trim()
    }
    suspend fun setLastOwnerBirthdayCelebratedYear(year: Int) = editPref {
        it[Keys.LAST_OWNER_BIRTHDAY_YEAR] = year
    }
    suspend fun setAutoCheckUpdates(enabled: Boolean) = editPref {
        it[Keys.AUTO_CHECK_UPDATES] = enabled
    }

    suspend fun recordAppLaunch(componentKey: String, maxRecents: Int = 12) = editPref { prefs ->
        val list = SettingsCodec.decodeList(prefs[Keys.RECENT_KEYS]).toMutableList()
        list.remove(componentKey)
        list.add(0, componentKey)
        prefs[Keys.RECENT_KEYS] = SettingsCodec.encodeList(list.take(maxRecents))

        val counts = SettingsCodec.decodeIntMap(prefs[Keys.LAUNCH_COUNTS]).toMutableMap()
        counts[componentKey] = (counts[componentKey] ?: 0) + 1
        prefs[Keys.LAUNCH_COUNTS] = SettingsCodec.encodeIntMap(counts)
    }

    suspend fun removeRecentApp(componentKey: String) = editPref { prefs ->
        val list = SettingsCodec.decodeList(prefs[Keys.RECENT_KEYS]).toMutableList()
        list.remove(componentKey)
        prefs[Keys.RECENT_KEYS] = SettingsCodec.encodeList(list)
    }

    suspend fun clearRecentApps() = editPref { prefs ->
        prefs[Keys.RECENT_KEYS] = ""
    }

    suspend fun setSwipeUpAction(action: GestureAction) = editPref { it[Keys.SWIPE_UP_ACTION] = action.name }
    suspend fun setSwipeDownAction(action: GestureAction) = editPref { it[Keys.SWIPE_DOWN_ACTION] = action.name }
    suspend fun setSwipeLeftAction(action: GestureAction) = editPref { it[Keys.SWIPE_LEFT_ACTION] = action.name }
    suspend fun setSwipeRightAction(action: GestureAction) = editPref { it[Keys.SWIPE_RIGHT_ACTION] = action.name }
    suspend fun setDoubleTapAction(action: GestureAction) = editPref { it[Keys.DOUBLE_TAP_ACTION] = action.name }

    suspend fun toggleFavorite(componentKey: String) = editPref { prefs ->
        val list = SettingsCodec.decodeList(prefs[Keys.FAVORITE_KEYS]).toMutableList()
        if (list.contains(componentKey)) {
            list.remove(componentKey)
        } else {
            list.add(componentKey)
            val hidden = SettingsCodec.decodeList(prefs[Keys.HIDDEN_KEYS]).toMutableList()
            if (hidden.remove(componentKey)) {
                prefs[Keys.HIDDEN_KEYS] = SettingsCodec.encodeList(hidden)
            }
        }
        prefs[Keys.FAVORITE_KEYS] = SettingsCodec.encodeList(list)
    }

    suspend fun setFavorite(componentKey: String, pinned: Boolean) = editPref { prefs ->
        val list = SettingsCodec.decodeList(prefs[Keys.FAVORITE_KEYS]).toMutableList()
        if (pinned) {
            if (!list.contains(componentKey)) list.add(componentKey)
        } else {
            list.remove(componentKey)
        }
        prefs[Keys.FAVORITE_KEYS] = SettingsCodec.encodeList(list)
    }

    suspend fun moveFavorite(componentKey: String, delta: Int) = editPref { prefs ->
        val list = SettingsCodec.decodeList(prefs[Keys.FAVORITE_KEYS]).toMutableList()
        val index = list.indexOf(componentKey)
        if (index < 0) return@editPref
        val target = (index + delta).coerceIn(0, list.lastIndex)
        if (target != index) {
            val item = list.removeAt(index)
            list.add(target, item)
            prefs[Keys.FAVORITE_KEYS] = SettingsCodec.encodeList(list)
        }
    }

    suspend fun hideApp(
        componentKey: String,
        protectedPackages: Set<String> = emptySet(),
    ) = editPref { prefs ->
        val pkg = com.zenith.launcher.util.SocialMediaTimerEngine.extractPackageName(componentKey)
        if (com.zenith.launcher.util.SocialMediaTimerEngine.isCriticalPackage(pkg, protectedPackages)) {
            return@editPref
        }
        val hidden = SettingsCodec.decodeList(prefs[Keys.HIDDEN_KEYS]).toMutableSet()
        hidden.add(componentKey)
        prefs[Keys.HIDDEN_KEYS] = SettingsCodec.encodeList(hidden.toList())

        val favorites = SettingsCodec.decodeList(prefs[Keys.FAVORITE_KEYS]).toMutableList()
        if (favorites.remove(componentKey)) {
            prefs[Keys.FAVORITE_KEYS] = SettingsCodec.encodeList(favorites)
        }
    }

    suspend fun unhideApp(componentKey: String) = editPref { prefs ->
        val hidden = SettingsCodec.decodeList(prefs[Keys.HIDDEN_KEYS]).toMutableSet()
        if (hidden.remove(componentKey)) {
            prefs[Keys.HIDDEN_KEYS] = SettingsCodec.encodeList(hidden.toList())
        }
    }

    suspend fun renameApp(componentKey: String, newLabel: String?) = editPref { prefs ->
        val map = SettingsCodec.decodeMap(prefs[Keys.CUSTOM_LABELS]).toMutableMap()
        val trimmed = newLabel?.trim()
        if (trimmed.isNullOrEmpty()) {
            map.remove(componentKey)
        } else {
            map[componentKey] = trimmed
        }
        prefs[Keys.CUSTOM_LABELS] = SettingsCodec.encodeMap(map)
    }

    suspend fun addQuickNote(text: String) = editPref { prefs ->
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return@editPref
        val notes = SettingsCodec.decodeNotes(prefs[Keys.QUICK_NOTES]).toMutableList()
        notes.add(
            0,
            QuickNote(
                id = UUID.randomUUID().toString(),
                text = trimmed,
                completed = false,
                createdAtMillis = System.currentTimeMillis(),
            ),
        )
        prefs[Keys.QUICK_NOTES] = SettingsCodec.encodeNotes(notes)
    }

    suspend fun toggleQuickNote(noteId: String) = editPref { prefs ->
        val notes = SettingsCodec.decodeNotes(prefs[Keys.QUICK_NOTES]).map { note ->
            if (note.id == noteId) note.copy(completed = !note.completed) else note
        }
        prefs[Keys.QUICK_NOTES] = SettingsCodec.encodeNotes(notes)
    }

    suspend fun updateQuickNoteText(noteId: String, newText: String) = editPref { prefs ->
        val trimmed = newText.trim()
        if (trimmed.isEmpty()) return@editPref
        val notes = SettingsCodec.decodeNotes(prefs[Keys.QUICK_NOTES]).map { note ->
            if (note.id == noteId) note.copy(text = trimmed) else note
        }
        prefs[Keys.QUICK_NOTES] = SettingsCodec.encodeNotes(notes)
    }

    suspend fun togglePinQuickNote(noteId: String) = editPref { prefs ->
        val notes = SettingsCodec.decodeNotes(prefs[Keys.QUICK_NOTES]).map { note ->
            if (note.id == noteId) note.copy(pinned = !note.pinned) else note
        }
        prefs[Keys.QUICK_NOTES] = SettingsCodec.encodeNotes(notes)
    }

    suspend fun restoreQuickNotes(notes: List<QuickNote>) = editPref { prefs ->
        val current = SettingsCodec.decodeNotes(prefs[Keys.QUICK_NOTES])
        val existingIds = current.mapTo(mutableSetOf()) { it.id }
        prefs[Keys.QUICK_NOTES] = SettingsCodec.encodeNotes(current + notes.filter { existingIds.add(it.id) })
    }

    suspend fun deleteQuickNote(noteId: String) = editPref { prefs ->
        val notes = SettingsCodec.decodeNotes(prefs[Keys.QUICK_NOTES]).filterNot { it.id == noteId }
        prefs[Keys.QUICK_NOTES] = SettingsCodec.encodeNotes(notes)
    }

    suspend fun clearCompletedNotes() = editPref { prefs ->
        val notes = SettingsCodec.decodeNotes(prefs[Keys.QUICK_NOTES]).filterNot { it.completed }
        prefs[Keys.QUICK_NOTES] = SettingsCodec.encodeNotes(notes)
    }

    // App Folders
    suspend fun createFolder(
        name: String,
        appKeys: List<String>,
        onHomePage: Boolean = true,
        appearance: com.zenith.launcher.model.FolderAppearance = com.zenith.launcher.model.FolderAppearance(),
    ): String? {
        val trimmed = name.trim()
        val distinctKeys = appKeys.distinct()
        if (trimmed.isEmpty() || distinctKeys.isEmpty()) return null
        val newId = UUID.randomUUID().toString()
        editPref { prefs ->
            val existing = SettingsCodec.decodeFolders(prefs[Keys.FOLDERS])
                .map { folder -> folder.copy(appKeys = folder.appKeys.filterNot { it in distinctKeys }) }
                .filter { it.appKeys.isNotEmpty() }
                .toMutableList()
            existing += AppFolder(
                id = newId,
                name = trimmed,
                appKeys = distinctKeys,
                onHomePage = onHomePage,
            )
            val aliveIds = existing.map { it.id }.toSet()
            val appearances = SettingsCodec.decodeFolderAppearances(prefs[Keys.FOLDER_APPEARANCES])
                .filterKeys { it in aliveIds }
                .toMutableMap()
            appearances[newId] = appearance
            prefs[Keys.FOLDERS] = SettingsCodec.encodeFolders(existing)
            prefs[Keys.FOLDER_APPEARANCES] = SettingsCodec.encodeFolderAppearances(appearances)
        }
        return newId
    }

    /** Atomically updates folder name, apps, placement, and OnePlus-style appearance in one DataStore write. */
    suspend fun updateFolder(
        folderId: String,
        name: String,
        appKeys: List<String>,
        onHomePage: Boolean,
        appearance: com.zenith.launcher.model.FolderAppearance,
    ) = editPref { prefs ->
        val trimmed = name.trim()
        val distinctKeys = appKeys.distinct()
        val folders = SettingsCodec.decodeFolders(prefs[Keys.FOLDERS]).mapNotNull { folder ->
            if (folder.id == folderId) {
                if (distinctKeys.isEmpty()) {
                    null
                } else {
                    folder.copy(
                        name = if (trimmed.isEmpty()) folder.name else trimmed,
                        appKeys = distinctKeys,
                        onHomePage = onHomePage,
                    )
                }
            } else {
                val cleaned = folder.appKeys.filterNot { it in distinctKeys }
                if (cleaned.isEmpty()) null else folder.copy(appKeys = cleaned)
            }
        }
        val aliveIds = folders.map { it.id }.toSet()
        val appearances = SettingsCodec.decodeFolderAppearances(prefs[Keys.FOLDER_APPEARANCES])
            .filterKeys { it in aliveIds }
            .toMutableMap()
        if (folderId in aliveIds) {
            appearances[folderId] = appearance
        }
        prefs[Keys.FOLDERS] = SettingsCodec.encodeFolders(folders)
        prefs[Keys.FOLDER_APPEARANCES] = SettingsCodec.encodeFolderAppearances(appearances)
    }

    suspend fun moveAppToFolder(appKey: String, folderId: String) = editPref { prefs ->
        val folders = SettingsCodec.decodeFolders(prefs[Keys.FOLDERS]).map { folder ->
            val cleaned = folder.appKeys.filterNot { it == appKey }
            if (folder.id == folderId) {
                folder.copy(appKeys = cleaned + appKey)
            } else {
                folder.copy(appKeys = cleaned)
            }
        }.filter { it.appKeys.isNotEmpty() }
        prefs[Keys.FOLDERS] = SettingsCodec.encodeFolders(folders)
        pruneFolderAppearances(prefs, folders)
    }

    suspend fun removeAppFromFolders(appKey: String) = editPref { prefs ->
        val folders = SettingsCodec.decodeFolders(prefs[Keys.FOLDERS])
            .map { it.copy(appKeys = it.appKeys.filterNot { k -> k == appKey }) }
            .filter { it.appKeys.isNotEmpty() }
        prefs[Keys.FOLDERS] = SettingsCodec.encodeFolders(folders)
        pruneFolderAppearances(prefs, folders)
    }

    suspend fun updateFolderApps(folderId: String, appKeys: List<String>) = editPref { prefs ->
        val distinctKeys = appKeys.distinct()
        val folders = SettingsCodec.decodeFolders(prefs[Keys.FOLDERS]).mapNotNull { folder ->
            if (folder.id == folderId) {
                if (distinctKeys.isEmpty()) null else folder.copy(appKeys = distinctKeys)
            } else {
                val cleaned = folder.appKeys.filterNot { it in distinctKeys }
                if (cleaned.isEmpty()) null else folder.copy(appKeys = cleaned)
            }
        }
        prefs[Keys.FOLDERS] = SettingsCodec.encodeFolders(folders)
        pruneFolderAppearances(prefs, folders)
    }

    suspend fun renameFolder(folderId: String, newName: String) = editPref { prefs ->
        val trimmed = newName.trim()
        if (trimmed.isEmpty()) return@editPref
        val folders = SettingsCodec.decodeFolders(prefs[Keys.FOLDERS]).map { folder ->
            if (folder.id == folderId) folder.copy(name = trimmed) else folder
        }
        prefs[Keys.FOLDERS] = SettingsCodec.encodeFolders(folders)
    }

    suspend fun setFolderOnHomePage(folderId: String, onHomePage: Boolean) = editPref { prefs ->
        val folders = SettingsCodec.decodeFolders(prefs[Keys.FOLDERS]).map { folder ->
            if (folder.id == folderId) folder.copy(onHomePage = onHomePage) else folder
        }
        prefs[Keys.FOLDERS] = SettingsCodec.encodeFolders(folders)
    }

    suspend fun deleteFolder(folderId: String) = editPref { prefs ->
        val folders = SettingsCodec.decodeFolders(prefs[Keys.FOLDERS]).filterNot { it.id == folderId }
        prefs[Keys.FOLDERS] = SettingsCodec.encodeFolders(folders)
        pruneFolderAppearances(prefs, folders)
    }

    private fun pruneFolderAppearances(
        prefs: androidx.datastore.preferences.core.MutablePreferences,
        aliveFolders: List<AppFolder>,
    ) {
        val aliveIds = aliveFolders.map { it.id }.toSet()
        val appearances = SettingsCodec.decodeFolderAppearances(prefs[Keys.FOLDER_APPEARANCES])
        val pruned = appearances.filterKeys { it in aliveIds }
        if (pruned.size != appearances.size) {
            prefs[Keys.FOLDER_APPEARANCES] = SettingsCodec.encodeFolderAppearances(pruned)
        }
    }

    suspend fun setHomeOrderKeys(orderedStableKeys: List<String>) = editPref { prefs ->
        prefs[Keys.HOME_ORDER_KEYS] = SettingsCodec.encodeList(orderedStableKeys.distinct())
    }

    suspend fun setSecondaryOrderKeys(orderedStableKeys: List<String>) = editPref { prefs ->
        prefs[Keys.SECONDARY_ORDER_KEYS] = SettingsCodec.encodeList(orderedStableKeys.distinct())
    }

    suspend fun restoreFromBackup(
        backup: LauncherSettings,
        protectedPackages: Set<String> = emptySet(),
    ) = editPref { prefs ->
        prefs[Keys.THEME_MODE] = backup.themeMode.name
        prefs[Keys.USE_DYNAMIC_COLOR] = backup.useDynamicColor
        prefs[Keys.LIQUID_GLASS_ENABLED] = backup.liquidGlassEnabled
        prefs[Keys.GLASS_ICON_STYLE] = backup.glassIconStyle.name
        prefs[Keys.APP_ICON_SHAPE] = backup.appIconShape.name
        prefs[Keys.GLASS_FROST_LEVEL] = backup.glassFrostLevel.coerceIn(0.55f, 1.35f)
        prefs[Keys.DYNAMIC_SKY_ACCENT] = backup.dynamicSkyAccent
        prefs[Keys.ICON_PACK_PACKAGE] = backup.iconPackPackage
        prefs[Keys.TILT_EFFECTS_ENABLED] = backup.tiltEffectsEnabled
        prefs[Keys.MULTI_PAGE_HOME] = backup.multiPageHomeEnabled
        prefs[Keys.WEATHER_BACKDROP_MODE] = backup.weatherBackdropMode.name
        prefs[Keys.USE_FAHRENHEIT] = backup.useFahrenheit
        prefs[Keys.SHOW_WALLPAPER] = backup.showWallpaper
        prefs[Keys.WALLPAPER_SCRIM_ALPHA] = backup.wallpaperScrimAlpha.coerceIn(0.15f, 0.90f)
        prefs[Keys.CLOCK_STYLE] = backup.clockStyle.name
        prefs[Keys.USE_24_HOUR_CLOCK] = backup.use24HourClock
        prefs[Keys.SHOW_DATE] = backup.showDate
        prefs[Keys.SHOW_BATTERY_WIDGET] = backup.showBatteryWidget
        prefs[Keys.SHOW_SMART_GLASS_CARD] = backup.showSmartGlassCard
        prefs[Keys.SHOW_QUICK_NOTES_WIDGET] = backup.showQuickNotesWidget
        prefs[Keys.SHOW_FREQUENT_APPS_DOCK] = backup.showFrequentAppsDock
        prefs[Keys.SHOW_NOW_PLAYING_PILL] = backup.showNowPlayingPill
        prefs[Keys.SHOW_NOTIFICATION_DOTS] = backup.showNotificationDots
        prefs[Keys.SHOW_UNREAD_BADGE_COUNT] = backup.showUnreadBadgeCount
        prefs[Keys.SHOW_NOTIFICATION_PREVIEWS] = backup.showNotificationPreviews
        prefs[Keys.SHOW_RECENT_APPS_IN_DRAWER] = backup.showRecentAppsInDrawer
        prefs[Keys.SHOW_VOICE_MIC_ON_DOCK] = backup.showVoiceMicOnDock
        prefs[Keys.SHOW_HOME_ICONS] = backup.showHomeIcons
        prefs[Keys.HOME_LAYOUT_MODE] = backup.homeLayoutMode.name
        prefs[Keys.HOME_GRID_COLUMNS] = backup.homeGridColumns.coerceIn(3, 5)
        prefs[Keys.HOME_GRID_ROWS] = backup.homeGridRows.coerceIn(4, 8)
        prefs[Keys.SECONDARY_GRID_ROWS] = backup.secondaryGridRows.coerceIn(5, 9)
        prefs[Keys.APP_LABEL_FONT_SIZE] = backup.appLabelFontSize.name
        prefs[Keys.SHOW_DRAWER_ICONS] = backup.showDrawerIcons
        prefs[Keys.HOME_ALIGNMENT] = backup.homeAlignment.name
        prefs[Keys.AUTO_OPEN_KEYBOARD] = backup.autoOpenKeyboardInDrawer
        prefs[Keys.AUTO_LAUNCH_SINGLE] = backup.autoLaunchSingleResult
        prefs[Keys.ACTIVE_FOCUS_MODE] = backup.activeFocusMode.name
        prefs[Keys.AUTO_FOCUS_SCHEDULE_ENABLED] = backup.autoFocusScheduleEnabled
        prefs[Keys.WORK_FOCUS_START_HOUR] = backup.workFocusStartHour.coerceIn(0, 23)
        prefs[Keys.WORK_FOCUS_END_HOUR] = backup.workFocusEndHour.coerceIn(0, 23)
        prefs[Keys.WIND_DOWN_START_HOUR] = backup.windDownStartHour.coerceIn(0, 23)
        prefs[Keys.WIND_DOWN_END_HOUR] = backup.windDownEndHour.coerceIn(0, 23)
        prefs[Keys.CONTROL_CENTER_ENABLED] = backup.controlCenterEnabled
        prefs[Keys.CUSTOM_APP_SWITCHER_ENABLED] = backup.customAppSwitcherEnabled
        prefs[Keys.GESTURE_HAPTICS_ENABLED] = backup.gestureHapticsEnabled
        prefs[Keys.DAILY_REBOOT_ENABLED] = backup.dailyRebootEnabled
        prefs[Keys.DAILY_REBOOT_HOUR] = backup.dailyRebootHour.coerceIn(0, 23)
        prefs[Keys.DAILY_REBOOT_MINUTE] = backup.dailyRebootMinute.coerceIn(0, 59)
        prefs[Keys.SOCIAL_TIMER_ENABLED] = backup.socialTimerEnabled
        prefs[Keys.SOCIAL_TIMER_LIMIT_MINUTES] = backup.socialTimerLimitMinutes.coerceIn(1, 240)
        prefs[Keys.SOCIAL_TIMER_DAILY_CAP_MINUTES] = backup.socialTimerDailyCapMinutes.coerceIn(0, 360)
        prefs[Keys.SOCIAL_TIMER_BREATH_PAUSE] = backup.socialTimerBreathPauseEnabled
        prefs[Keys.SOCIAL_TIMER_EXPLICITLY_EMPTY] = backup.socialTimerExplicitlyEmpty
        val safeTimerPackages = backup.socialTimerPackages.filterNot {
            com.zenith.launcher.util.SocialMediaTimerEngine.isCriticalPackage(it, protectedPackages)
        }.sorted()
        prefs[Keys.SOCIAL_TIMER_PACKAGES] = SettingsCodec.encodeList(safeTimerPackages)
        prefs[Keys.LOCKED_APP_PACKAGES] = SettingsCodec.encodeList(backup.lockedAppPackages.toList().sorted())
        prefs[Keys.LOCK_HIDDEN_VAULT] = backup.lockHiddenVault
        prefs[Keys.CONTACT_BIRTHDAYS_ENABLED] = backup.contactBirthdaysEnabled
        prefs[Keys.BIRTHDAY_AUTO_SEND_SMS] = backup.birthdayAutoSendSms
        prefs[Keys.BIRTHDAY_WISH_HOUR] = backup.birthdayWishHour.coerceIn(0, 23)
        prefs[Keys.BIRTHDAY_WISH_MINUTE] = backup.birthdayWishMinute.coerceIn(0, 59)
        prefs[Keys.CONTACT_BIRTHDAY_WISH_TIMES] = SettingsCodec.encodeMap(backup.contactBirthdayWishTimes)
        prefs[Keys.CONTACT_BIRTHDAY_MESSAGES] = SettingsCodec.encodeMap(backup.contactBirthdayMessages)
        prefs[Keys.BIRTHDAY_DEFAULT_CHANNEL] = backup.birthdayDefaultChannel
        prefs[Keys.CONTACT_BIRTHDAY_CHANNELS] = SettingsCodec.encodeMap(backup.contactBirthdayChannels)
        prefs[Keys.CONTACT_BIRTHDAY_AUTO_SEND_IDS] = backup.contactBirthdayAutoSendIds
        prefs[Keys.OWNER_BIRTHDAY_MONTH] = backup.ownerBirthdayMonth.coerceIn(0, 12)
        prefs[Keys.OWNER_BIRTHDAY_DAY] = backup.ownerBirthdayDay.coerceIn(0, 31)
        prefs[Keys.OWNER_NAME] = backup.ownerName
        prefs[Keys.SHOW_WORK_PROFILE_APPS] = backup.showWorkProfileApps
        prefs[Keys.SHOW_HYDRATION_HOME_CARD] = backup.showHydrationHomeCard
        prefs[Keys.AUTO_CHECK_UPDATES] = backup.autoCheckUpdates
        prefs[Keys.SWIPE_UP_ACTION] = backup.swipeUpAction.name
        prefs[Keys.SWIPE_DOWN_ACTION] = backup.swipeDownAction.name
        prefs[Keys.SWIPE_LEFT_ACTION] = backup.swipeLeftAction.name
        prefs[Keys.SWIPE_RIGHT_ACTION] = backup.swipeRightAction.name
        prefs[Keys.DOUBLE_TAP_ACTION] = backup.doubleTapAction.name
        prefs[Keys.FAVORITE_KEYS] = SettingsCodec.encodeList(backup.favoriteKeys)
        prefs[Keys.LAUNCH_COUNTS] = SettingsCodec.encodeIntMap(backup.launchCounts)
        val safeHiddenKeys = backup.hiddenKeys.filterNot {
            val pkg = com.zenith.launcher.util.SocialMediaTimerEngine.extractPackageName(it)
            com.zenith.launcher.util.SocialMediaTimerEngine.isCriticalPackage(pkg, protectedPackages)
        }
        prefs[Keys.HIDDEN_KEYS] = SettingsCodec.encodeList(safeHiddenKeys)
        prefs[Keys.CUSTOM_LABELS] = SettingsCodec.encodeMap(backup.customLabels)
        prefs[Keys.QUICK_NOTES] = SettingsCodec.encodeNotes(backup.quickNotes)
        prefs[Keys.FOLDERS] = SettingsCodec.encodeFolders(backup.folders)
        prefs[Keys.FOLDER_APPEARANCES] = SettingsCodec.encodeFolderAppearances(
            backup.folders.associate { it.id to it.appearance },
        )
        prefs[Keys.HOME_ORDER_KEYS] = SettingsCodec.encodeList(backup.homeOrderKeys)
        prefs[Keys.SECONDARY_ORDER_KEYS] = SettingsCodec.encodeList(backup.secondaryOrderKeys)
    }

    private suspend inline fun editPref(
        crossinline block: (androidx.datastore.preferences.core.MutablePreferences) -> Unit,
    ) {
        dataStore.edit { block(it) }
    }

    private inline fun <reified T : Enum<T>> String?.toEnumOrDefault(default: T): T {
        if (this == null) return default
        return runCatching { enumValueOf<T>(this) }.getOrDefault(default)
    }
}
