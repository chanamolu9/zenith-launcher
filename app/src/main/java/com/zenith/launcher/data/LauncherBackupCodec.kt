package com.zenith.launcher.data

import com.zenith.launcher.model.AppFolder
import com.zenith.launcher.model.AppIconShape
import com.zenith.launcher.model.AppLabelFontSize
import com.zenith.launcher.model.ClockStyle
import com.zenith.launcher.model.FocusMode
import com.zenith.launcher.model.FolderAppearance
import com.zenith.launcher.model.FolderGlassTier
import com.zenith.launcher.model.FolderShape
import com.zenith.launcher.model.FolderStyle
import com.zenith.launcher.model.GestureAction
import com.zenith.launcher.model.GlassIconStyle
import com.zenith.launcher.model.HomeAlignment
import com.zenith.launcher.model.HomeLayoutMode
import com.zenith.launcher.model.LauncherSettings
import com.zenith.launcher.model.QuickNote
import com.zenith.launcher.model.ThemeMode
import com.zenith.launcher.model.WeatherBackdropMode

/**
 * Pure-Kotlin versioned JSON serializer/deserializer for full Zenith Launcher
 * settings, pinned apps, folders, custom orders, renames, hidden apps, and notes.
 * Runs identically on Android and JVM unit tests with zero external dependencies.
 */
object LauncherBackupCodec {

    const val BACKUP_VERSION = 3

    fun exportToJson(settings: LauncherSettings): String {
        val sb = StringBuilder(2048)
        sb.append("{\n")
        sb.append("  \"zenithBackupVersion\": ").append(BACKUP_VERSION).append(",\n")
        sb.append("  \"themeMode\": ").append(q(settings.themeMode.name)).append(",\n")
        sb.append("  \"useDynamicColor\": ").append(settings.useDynamicColor).append(",\n")
        sb.append("  \"liquidGlassEnabled\": ").append(settings.liquidGlassEnabled).append(",\n")
        sb.append("  \"glassIconStyle\": ").append(q(settings.glassIconStyle.name)).append(",\n")
        sb.append("  \"appIconShape\": ").append(q(settings.appIconShape.name)).append(",\n")
        sb.append("  \"glassFrostLevel\": ").append(settings.glassFrostLevel).append(",\n")
        sb.append("  \"dynamicSkyAccent\": ").append(settings.dynamicSkyAccent).append(",\n")
        sb.append("  \"iconPackPackage\": ").append(q(settings.iconPackPackage)).append(",\n")
        sb.append("  \"tiltEffectsEnabled\": ").append(settings.tiltEffectsEnabled).append(",\n")
        sb.append("  \"multiPageHomeEnabled\": ").append(settings.multiPageHomeEnabled).append(",\n")
        sb.append("  \"weatherBackdropMode\": ").append(q(settings.weatherBackdropMode.name)).append(",\n")
        sb.append("  \"useFahrenheit\": ").append(settings.useFahrenheit).append(",\n")
        sb.append("  \"showWallpaper\": ").append(settings.showWallpaper).append(",\n")
        sb.append("  \"wallpaperScrimAlpha\": ").append(settings.wallpaperScrimAlpha).append(",\n")
        sb.append("  \"clockStyle\": ").append(q(settings.clockStyle.name)).append(",\n")
        sb.append("  \"use24HourClock\": ").append(settings.use24HourClock).append(",\n")
        sb.append("  \"showDate\": ").append(settings.showDate).append(",\n")
        sb.append("  \"showBatteryWidget\": ").append(settings.showBatteryWidget).append(",\n")
        sb.append("  \"showSmartGlassCard\": ").append(settings.showSmartGlassCard).append(",\n")
        sb.append("  \"showQuickNotesWidget\": ").append(settings.showQuickNotesWidget).append(",\n")
        sb.append("  \"showFrequentAppsDock\": ").append(settings.showFrequentAppsDock).append(",\n")
        sb.append("  \"showNowPlayingPill\": ").append(settings.showNowPlayingPill).append(",\n")
        sb.append("  \"showNotificationDots\": ").append(settings.showNotificationDots).append(",\n")
        sb.append("  \"showUnreadBadgeCount\": ").append(settings.showUnreadBadgeCount).append(",\n")
        sb.append("  \"showNotificationPreviews\": ").append(settings.showNotificationPreviews).append(",\n")
        sb.append("  \"showRecentAppsInDrawer\": ").append(settings.showRecentAppsInDrawer).append(",\n")
        sb.append("  \"showVoiceMicOnDock\": ").append(settings.showVoiceMicOnDock).append(",\n")
        sb.append("  \"showHomeIcons\": ").append(settings.showHomeIcons).append(",\n")
        sb.append("  \"homeLayoutMode\": ").append(q(settings.homeLayoutMode.name)).append(",\n")
        sb.append("  \"homeGridColumns\": ").append(settings.homeGridColumns).append(",\n")
        sb.append("  \"homeGridRows\": ").append(settings.homeGridRows).append(",\n")
        sb.append("  \"secondaryGridRows\": ").append(settings.secondaryGridRows).append(",\n")
        sb.append("  \"appLabelFontSize\": ").append(q(settings.appLabelFontSize.name)).append(",\n")
        sb.append("  \"showDrawerIcons\": ").append(settings.showDrawerIcons).append(",\n")
        sb.append("  \"homeAlignment\": ").append(q(settings.homeAlignment.name)).append(",\n")
        sb.append("  \"autoOpenKeyboardInDrawer\": ").append(settings.autoOpenKeyboardInDrawer).append(",\n")
        sb.append("  \"autoLaunchSingleResult\": ").append(settings.autoLaunchSingleResult).append(",\n")
        sb.append("  \"activeFocusMode\": ").append(q(settings.activeFocusMode.name)).append(",\n")
        sb.append("  \"autoFocusScheduleEnabled\": ").append(settings.autoFocusScheduleEnabled).append(",\n")
        sb.append("  \"workFocusStartHour\": ").append(settings.workFocusStartHour).append(",\n")
        sb.append("  \"workFocusEndHour\": ").append(settings.workFocusEndHour).append(",\n")
        sb.append("  \"windDownStartHour\": ").append(settings.windDownStartHour).append(",\n")
        sb.append("  \"windDownEndHour\": ").append(settings.windDownEndHour).append(",\n")
        sb.append("  \"controlCenterEnabled\": ").append(settings.controlCenterEnabled).append(",\n")
        sb.append("  \"customAppSwitcherEnabled\": ").append(settings.customAppSwitcherEnabled).append(",\n")
        sb.append("  \"gestureHapticsEnabled\": ").append(settings.gestureHapticsEnabled).append(",\n")
        sb.append("  \"dailyRebootEnabled\": ").append(settings.dailyRebootEnabled).append(",\n")
        sb.append("  \"dailyRebootHour\": ").append(settings.dailyRebootHour).append(",\n")
        sb.append("  \"dailyRebootMinute\": ").append(settings.dailyRebootMinute).append(",\n")
        sb.append("  \"socialTimerEnabled\": ").append(settings.socialTimerEnabled).append(",\n")
        sb.append("  \"socialTimerLimitMinutes\": ").append(settings.socialTimerLimitMinutes).append(",\n")
        sb.append("  \"socialTimerDailyCapMinutes\": ").append(settings.socialTimerDailyCapMinutes).append(",\n")
        sb.append("  \"socialTimerBreathPauseEnabled\": ").append(settings.socialTimerBreathPauseEnabled).append(",\n")
        sb.append("  \"socialTimerExplicitlyEmpty\": ").append(settings.socialTimerExplicitlyEmpty).append(",\n")
        sb.append("  \"socialTimerPackages\": ").append(strList(settings.socialTimerPackages.toList())).append(",\n")
        sb.append("  \"lockedAppPackages\": ").append(strList(settings.lockedAppPackages.toList())).append(",\n")
        sb.append("  \"lockHiddenVault\": ").append(settings.lockHiddenVault).append(",\n")
        sb.append("  \"contactBirthdaysEnabled\": ").append(settings.contactBirthdaysEnabled).append(",\n")
        sb.append("  \"birthdayAutoSendSms\": ").append(settings.birthdayAutoSendSms).append(",\n")
        sb.append("  \"birthdayWishHour\": ").append(settings.birthdayWishHour).append(",\n")
        sb.append("  \"birthdayWishMinute\": ").append(settings.birthdayWishMinute).append(",\n")
        sb.append("  \"contactBirthdayWishTimes\": ").append(strMap(settings.contactBirthdayWishTimes)).append(",\n")
        sb.append("  \"contactBirthdayMessages\": ").append(strMap(settings.contactBirthdayMessages)).append(",\n")
        sb.append("  \"birthdayDefaultChannel\": ").append(q(settings.birthdayDefaultChannel)).append(",\n")
        sb.append("  \"contactBirthdayChannels\": ").append(strMap(settings.contactBirthdayChannels)).append(",\n")
        sb.append("  \"contactBirthdayAutoSendIds\": ").append(strList(settings.contactBirthdayAutoSendIds.toList())).append(",\n")
        sb.append("  \"ownerBirthdayMonth\": ").append(settings.ownerBirthdayMonth).append(",\n")
        sb.append("  \"ownerBirthdayDay\": ").append(settings.ownerBirthdayDay).append(",\n")
        sb.append("  \"ownerName\": ").append(q(settings.ownerName)).append(",\n")
        sb.append("  \"showWorkProfileApps\": ").append(settings.showWorkProfileApps).append(",\n")
        sb.append("  \"onboardingCompleted\": ").append(settings.onboardingCompleted).append(",\n")
        sb.append("  \"showHydrationHomeCard\": ").append(settings.showHydrationHomeCard).append(",\n")
        sb.append("  \"autoCheckUpdates\": ").append(settings.autoCheckUpdates).append(",\n")
        sb.append("  \"swipeUpAction\": ").append(q(settings.swipeUpAction.name)).append(",\n")
        sb.append("  \"swipeDownAction\": ").append(q(settings.swipeDownAction.name)).append(",\n")
        sb.append("  \"swipeLeftAction\": ").append(q(settings.swipeLeftAction.name)).append(",\n")
        sb.append("  \"swipeRightAction\": ").append(q(settings.swipeRightAction.name)).append(",\n")
        sb.append("  \"doubleTapAction\": ").append(q(settings.doubleTapAction.name)).append(",\n")
        sb.append("  \"favoriteKeys\": ").append(strList(settings.favoriteKeys)).append(",\n")
        sb.append("  \"launchCounts\": ").append(intMap(settings.launchCounts)).append(",\n")
        sb.append("  \"hiddenKeys\": ").append(strList(settings.hiddenKeys.toList())).append(",\n")
        sb.append("  \"homeOrderKeys\": ").append(strList(settings.homeOrderKeys)).append(",\n")
        sb.append("  \"secondaryOrderKeys\": ").append(strList(settings.secondaryOrderKeys)).append(",\n")
        sb.append("  \"customLabels\": ").append(strMap(settings.customLabels)).append(",\n")
        sb.append("  \"folders\": ").append(foldersJson(settings.folders)).append(",\n")
        sb.append("  \"quickNotes\": ").append(notesJson(settings.quickNotes)).append("\n")
        sb.append("}\n")
        return sb.toString()
    }

    fun importFromJson(json: String): LauncherSettings? {
        val root = runCatching { JsonReader(json).parseObject() }.getOrNull() ?: return null
        if (!root.containsKey("zenithBackupVersion")) return null

        val defaults = LauncherSettings()
        return LauncherSettings(
            themeMode = (root["themeMode"] as? String).enumOr(defaults.themeMode),
            useDynamicColor = (root["useDynamicColor"] as? Boolean) ?: defaults.useDynamicColor,
            liquidGlassEnabled = (root["liquidGlassEnabled"] as? Boolean) ?: defaults.liquidGlassEnabled,
            glassIconStyle = (root["glassIconStyle"] as? String).enumOr(defaults.glassIconStyle),
            appIconShape = (root["appIconShape"] as? String).enumOr(defaults.appIconShape),
            glassFrostLevel = ((root["glassFrostLevel"] as? Number)?.toFloat() ?: defaults.glassFrostLevel)
                .coerceIn(0.55f, 1.35f),
            dynamicSkyAccent = (root["dynamicSkyAccent"] as? Boolean) ?: defaults.dynamicSkyAccent,
            iconPackPackage = (root["iconPackPackage"] as? String) ?: defaults.iconPackPackage,
            tiltEffectsEnabled = (root["tiltEffectsEnabled"] as? Boolean) ?: defaults.tiltEffectsEnabled,
            multiPageHomeEnabled = (root["multiPageHomeEnabled"] as? Boolean) ?: defaults.multiPageHomeEnabled,
            weatherBackdropMode = (root["weatherBackdropMode"] as? String).enumOr(defaults.weatherBackdropMode),
            useFahrenheit = (root["useFahrenheit"] as? Boolean) ?: defaults.useFahrenheit,
            showWallpaper = (root["showWallpaper"] as? Boolean) ?: defaults.showWallpaper,
            wallpaperScrimAlpha = ((root["wallpaperScrimAlpha"] as? Number)?.toFloat() ?: defaults.wallpaperScrimAlpha)
                .coerceIn(0.15f, 0.90f),
            clockStyle = (root["clockStyle"] as? String).enumOr(defaults.clockStyle),
            use24HourClock = (root["use24HourClock"] as? Boolean) ?: defaults.use24HourClock,
            showDate = (root["showDate"] as? Boolean) ?: defaults.showDate,
            showBatteryWidget = (root["showBatteryWidget"] as? Boolean) ?: defaults.showBatteryWidget,
            showSmartGlassCard = (root["showSmartGlassCard"] as? Boolean) ?: defaults.showSmartGlassCard,
            showQuickNotesWidget = (root["showQuickNotesWidget"] as? Boolean) ?: defaults.showQuickNotesWidget,
            showFrequentAppsDock = (root["showFrequentAppsDock"] as? Boolean) ?: defaults.showFrequentAppsDock,
            showNowPlayingPill = (root["showNowPlayingPill"] as? Boolean) ?: defaults.showNowPlayingPill,
            showNotificationDots = (root["showNotificationDots"] as? Boolean) ?: defaults.showNotificationDots,
            showUnreadBadgeCount = (root["showUnreadBadgeCount"] as? Boolean) ?: defaults.showUnreadBadgeCount,
            showNotificationPreviews = (root["showNotificationPreviews"] as? Boolean) ?: defaults.showNotificationPreviews,
            showRecentAppsInDrawer = (root["showRecentAppsInDrawer"] as? Boolean) ?: defaults.showRecentAppsInDrawer,
            showVoiceMicOnDock = (root["showVoiceMicOnDock"] as? Boolean) ?: defaults.showVoiceMicOnDock,
            showHomeIcons = (root["showHomeIcons"] as? Boolean) ?: defaults.showHomeIcons,
            homeLayoutMode = (root["homeLayoutMode"] as? String).enumOr(defaults.homeLayoutMode),
            homeGridColumns = ((root["homeGridColumns"] as? Number)?.toInt() ?: defaults.homeGridColumns)
                .coerceIn(3, 5),
            homeGridRows = ((root["homeGridRows"] as? Number)?.toInt() ?: defaults.homeGridRows)
                .coerceIn(4, 8),
            secondaryGridRows = ((root["secondaryGridRows"] as? Number)?.toInt() ?: defaults.secondaryGridRows)
                .coerceIn(5, 9),
            appLabelFontSize = (root["appLabelFontSize"] as? String).enumOr(defaults.appLabelFontSize),
            showDrawerIcons = (root["showDrawerIcons"] as? Boolean) ?: defaults.showDrawerIcons,
            homeAlignment = (root["homeAlignment"] as? String).enumOr(defaults.homeAlignment),
            autoOpenKeyboardInDrawer = (root["autoOpenKeyboardInDrawer"] as? Boolean) ?: defaults.autoOpenKeyboardInDrawer,
            autoLaunchSingleResult = (root["autoLaunchSingleResult"] as? Boolean) ?: defaults.autoLaunchSingleResult,
            activeFocusMode = (root["activeFocusMode"] as? String).enumOr(defaults.activeFocusMode),
            autoFocusScheduleEnabled = (root["autoFocusScheduleEnabled"] as? Boolean) ?: defaults.autoFocusScheduleEnabled,
            workFocusStartHour = ((root["workFocusStartHour"] as? Number)?.toInt() ?: defaults.workFocusStartHour)
                .coerceIn(0, 23),
            workFocusEndHour = ((root["workFocusEndHour"] as? Number)?.toInt() ?: defaults.workFocusEndHour)
                .coerceIn(0, 23),
            windDownStartHour = ((root["windDownStartHour"] as? Number)?.toInt() ?: defaults.windDownStartHour)
                .coerceIn(0, 23),
            windDownEndHour = ((root["windDownEndHour"] as? Number)?.toInt() ?: defaults.windDownEndHour)
                .coerceIn(0, 23),
            controlCenterEnabled = (root["controlCenterEnabled"] as? Boolean) ?: defaults.controlCenterEnabled,
            customAppSwitcherEnabled = (root["customAppSwitcherEnabled"] as? Boolean) ?: defaults.customAppSwitcherEnabled,
            gestureHapticsEnabled = (root["gestureHapticsEnabled"] as? Boolean) ?: defaults.gestureHapticsEnabled,
            dailyRebootEnabled = (root["dailyRebootEnabled"] as? Boolean) ?: defaults.dailyRebootEnabled,
            dailyRebootHour = ((root["dailyRebootHour"] as? Number)?.toInt() ?: defaults.dailyRebootHour)
                .coerceIn(0, 23),
            dailyRebootMinute = ((root["dailyRebootMinute"] as? Number)?.toInt() ?: defaults.dailyRebootMinute)
                .coerceIn(0, 59),
            socialTimerEnabled = (root["socialTimerEnabled"] as? Boolean) ?: defaults.socialTimerEnabled,
            socialTimerLimitMinutes = ((root["socialTimerLimitMinutes"] as? Number)?.toInt()
                ?: defaults.socialTimerLimitMinutes).coerceIn(1, 240),
            socialTimerDailyCapMinutes = ((root["socialTimerDailyCapMinutes"] as? Number)?.toInt()
                ?: defaults.socialTimerDailyCapMinutes).coerceIn(0, 360),
            socialTimerBreathPauseEnabled = (root["socialTimerBreathPauseEnabled"] as? Boolean)
                ?: defaults.socialTimerBreathPauseEnabled,
            socialTimerExplicitlyEmpty = (root["socialTimerExplicitlyEmpty"] as? Boolean)
                ?: defaults.socialTimerExplicitlyEmpty,
            socialTimerPackages = (root["socialTimerPackages"] as? List<*>)
                ?.filterIsInstance<String>()
                ?.toSet() ?: defaults.socialTimerPackages,
            lockedAppPackages = (root["lockedAppPackages"] as? List<*>)
                ?.filterIsInstance<String>()
                ?.toSet() ?: defaults.lockedAppPackages,
            lockHiddenVault = (root["lockHiddenVault"] as? Boolean) ?: defaults.lockHiddenVault,
            contactBirthdaysEnabled = (root["contactBirthdaysEnabled"] as? Boolean) ?: defaults.contactBirthdaysEnabled,
            birthdayAutoSendSms = (root["birthdayAutoSendSms"] as? Boolean) ?: defaults.birthdayAutoSendSms,
            birthdayWishHour = ((root["birthdayWishHour"] as? Number)?.toInt() ?: defaults.birthdayWishHour)
                .coerceIn(0, 23),
            birthdayWishMinute = ((root["birthdayWishMinute"] as? Number)?.toInt() ?: defaults.birthdayWishMinute)
                .coerceIn(0, 59),
            contactBirthdayWishTimes = (root["contactBirthdayWishTimes"] as? Map<*, *>)
                ?.mapNotNull { (k, v) -> if (k is String && v is String) k to v else null }
                ?.toMap() ?: defaults.contactBirthdayWishTimes,
            contactBirthdayMessages = (root["contactBirthdayMessages"] as? Map<*, *>)
                ?.mapNotNull { (k, v) -> if (k is String && v is String) k to v else null }
                ?.toMap() ?: defaults.contactBirthdayMessages,
            birthdayDefaultChannel = (root["birthdayDefaultChannel"] as? String)
                ?.takeIf { it.isNotBlank() } ?: defaults.birthdayDefaultChannel,
            contactBirthdayChannels = (root["contactBirthdayChannels"] as? Map<*, *>)
                ?.mapNotNull { (k, v) -> if (k is String && v is String) k to v else null }
                ?.toMap() ?: defaults.contactBirthdayChannels,
            contactBirthdayAutoSendIds = (root["contactBirthdayAutoSendIds"] as? List<*>)
                ?.filterIsInstance<String>()
                ?.toSet() ?: defaults.contactBirthdayAutoSendIds,
            ownerBirthdayMonth = ((root["ownerBirthdayMonth"] as? Number)?.toInt() ?: defaults.ownerBirthdayMonth)
                .coerceIn(0, 12),
            ownerBirthdayDay = ((root["ownerBirthdayDay"] as? Number)?.toInt() ?: defaults.ownerBirthdayDay)
                .coerceIn(0, 31),
            ownerName = (root["ownerName"] as? String) ?: defaults.ownerName,
            showWorkProfileApps = (root["showWorkProfileApps"] as? Boolean) ?: defaults.showWorkProfileApps,
            onboardingCompleted = (root["onboardingCompleted"] as? Boolean) ?: defaults.onboardingCompleted,
            showHydrationHomeCard = (root["showHydrationHomeCard"] as? Boolean) ?: defaults.showHydrationHomeCard,
            autoCheckUpdates = (root["autoCheckUpdates"] as? Boolean) ?: defaults.autoCheckUpdates,
            swipeUpAction = (root["swipeUpAction"] as? String).enumOr(defaults.swipeUpAction),
            swipeDownAction = (root["swipeDownAction"] as? String).enumOr(defaults.swipeDownAction),
            swipeLeftAction = (root["swipeLeftAction"] as? String).enumOr(defaults.swipeLeftAction),
            swipeRightAction = (root["swipeRightAction"] as? String).enumOr(defaults.swipeRightAction),
            doubleTapAction = (root["doubleTapAction"] as? String).enumOr(defaults.doubleTapAction),
            favoriteKeys = (root["favoriteKeys"] as? List<*>)?.filterIsInstance<String>() ?: defaults.favoriteKeys,
            recentKeys = emptyList(),
            launchCounts = (root["launchCounts"] as? Map<*, *>)
                ?.mapNotNull { (k, v) ->
                    val count = (v as? Number)?.toInt()
                    if (k is String && count != null && count > 0) k to count else null
                }
                ?.toMap() ?: defaults.launchCounts,
            hiddenKeys = (root["hiddenKeys"] as? List<*>)?.filterIsInstance<String>()?.toSet() ?: defaults.hiddenKeys,
            customLabels = (root["customLabels"] as? Map<*, *>)
                ?.mapNotNull { (k, v) -> if (k is String && v is String) k to v else null }
                ?.toMap() ?: defaults.customLabels,
            homeOrderKeys = (root["homeOrderKeys"] as? List<*>)?.filterIsInstance<String>() ?: defaults.homeOrderKeys,
            secondaryOrderKeys = (root["secondaryOrderKeys"] as? List<*>)?.filterIsInstance<String>() ?: defaults.secondaryOrderKeys,
            folders = parseFolders(root["folders"] as? List<*>),
            quickNotes = parseNotes(root["quickNotes"] as? List<*>),
        )
    }

    private fun parseFolders(raw: List<*>?): List<AppFolder> {
        if (raw == null) return emptyList()
        return raw.mapNotNull { entry ->
            val obj = entry as? Map<*, *> ?: return@mapNotNull null
            val id = (obj["id"] as? String)?.takeIf { it.isNotEmpty() } ?: return@mapNotNull null
            val name = (obj["name"] as? String)?.takeIf { it.isNotEmpty() } ?: return@mapNotNull null
            val onHome = (obj["onHomePage"] as? Boolean) ?: true
            val keys = (obj["appKeys"] as? List<*>)?.filterIsInstance<String>().orEmpty()
            val appearanceObj = obj["appearance"] as? Map<*, *>
            val appearance = if (appearanceObj == null) {
                FolderAppearance()
            } else {
                FolderAppearance(
                    style = (appearanceObj["style"] as? String).enumOr(FolderStyle.COMPACT_2X2),
                    shape = (appearanceObj["shape"] as? String).enumOr(FolderShape.CARD),
                    glassTier = (appearanceObj["glassTier"] as? String).enumOr(FolderGlassTier.REGULAR),
                    tintArgb = (appearanceObj["tintArgb"] as? Number)?.toInt(),
                    showLabel = (appearanceObj["showLabel"] as? Boolean) ?: true,
                    showUnreadBadge = (appearanceObj["showUnreadBadge"] as? Boolean) ?: true,
                    directLaunchEnabled = (appearanceObj["directLaunchEnabled"] as? Boolean) ?: false,
                )
            }
            AppFolder(
                id = id,
                name = name,
                appKeys = keys,
                onHomePage = onHome,
                appearance = appearance,
            )
        }
    }

    private fun parseNotes(raw: List<*>?): List<QuickNote> {
        if (raw == null) return emptyList()
        return raw.mapNotNull { entry ->
            val obj = entry as? Map<*, *> ?: return@mapNotNull null
            val id = (obj["id"] as? String)?.takeIf { it.isNotEmpty() } ?: return@mapNotNull null
            val text = (obj["text"] as? String)?.takeIf { it.isNotEmpty() } ?: return@mapNotNull null
            val completed = (obj["completed"] as? Boolean) ?: false
            val createdAt = (obj["createdAtMillis"] as? Number)?.toLong() ?: 0L
            val pinned = (obj["pinned"] as? Boolean) ?: false
            QuickNote(id = id, text = text, completed = completed, createdAtMillis = createdAt, pinned = pinned)
        }
    }

    private inline fun <reified T : Enum<T>> String?.enumOr(default: T): T {
        if (this == null) return default
        return runCatching { enumValueOf<T>(this) }.getOrDefault(default)
    }

    private fun q(value: String): String {
        val sb = StringBuilder(value.length + 2)
        sb.append('"')
        for (ch in value) {
            when (ch) {
                '"' -> sb.append("\\\"")
                '\\' -> sb.append("\\\\")
                '\n' -> sb.append("\\n")
                '\r' -> sb.append("\\r")
                '\t' -> sb.append("\\t")
                else -> sb.append(ch)
            }
        }
        sb.append('"')
        return sb.toString()
    }

    private fun strList(items: List<String>): String =
        items.joinToString(prefix = "[", postfix = "]", separator = ", ") { q(it) }

    private fun strMap(map: Map<String, String>): String =
        map.entries.joinToString(prefix = "{", postfix = "}", separator = ", ") { (k, v) ->
            "${q(k)}: ${q(v)}"
        }

    private fun intMap(map: Map<String, Int>): String =
        map.entries.joinToString(prefix = "{", postfix = "}", separator = ", ") { (k, v) ->
            "${q(k)}: $v"
        }

    private fun foldersJson(folders: List<AppFolder>): String =
        folders.joinToString(prefix = "[", postfix = "]", separator = ", ") { f ->
            val a = f.appearance
            val tintJson = a.tintArgb?.toString() ?: "null"
            val appearanceJson =
                "{\"style\": ${q(a.style.name)}, \"shape\": ${q(a.shape.name)}, " +
                    "\"glassTier\": ${q(a.glassTier.name)}, \"tintArgb\": $tintJson, " +
                    "\"showLabel\": ${a.showLabel}, \"showUnreadBadge\": ${a.showUnreadBadge}, " +
                    "\"directLaunchEnabled\": ${a.directLaunchEnabled}}"
            "{\"id\": ${q(f.id)}, \"name\": ${q(f.name)}, \"onHomePage\": ${f.onHomePage}, \"appKeys\": ${strList(f.appKeys)}, \"appearance\": $appearanceJson}"
        }

    private fun notesJson(notes: List<QuickNote>): String =
        notes.joinToString(prefix = "[", postfix = "]", separator = ", ") { n ->
            "{\"id\": ${q(n.id)}, \"text\": ${q(n.text)}, \"completed\": ${n.completed}, \"createdAtMillis\": ${n.createdAtMillis}, \"pinned\": ${n.pinned}}"
        }

    /** Minimal RFC 8259 JSON parser for pure-Kotlin JVM + Android backup import. */
    private class JsonReader(private val src: String) {
        private var pos = 0

        fun parseObject(): Map<String, Any?> {
            skipWs()
            expect('{')
            val map = linkedMapOf<String, Any?>()
            skipWs()
            if (peek() == '}') {
                pos++
                return map
            }
            while (true) {
                skipWs()
                val key = parseString()
                skipWs()
                expect(':')
                val value = parseValue()
                map[key] = value
                skipWs()
                when (peek()) {
                    ',' -> pos++
                    '}' -> {
                        pos++
                        return map
                    }
                    else -> error("Expected ',' or '}' at $pos")
                }
            }
        }

        private fun parseArray(): List<Any?> {
            expect('[')
            val list = mutableListOf<Any?>()
            skipWs()
            if (peek() == ']') {
                pos++
                return list
            }
            while (true) {
                list += parseValue()
                skipWs()
                when (peek()) {
                    ',' -> pos++
                    ']' -> {
                        pos++
                        return list
                    }
                    else -> error("Expected ',' or ']' at $pos")
                }
            }
        }

        private fun parseValue(): Any? {
            skipWs()
            return when (peek()) {
                '{' -> parseObject()
                '[' -> parseArray()
                '"' -> parseString()
                't' -> {
                    expectLiteral("true")
                    true
                }
                'f' -> {
                    expectLiteral("false")
                    false
                }
                'n' -> {
                    expectLiteral("null")
                    null
                }
                else -> parseNumber()
            }
        }

        private fun parseString(): String {
            expect('"')
            val sb = StringBuilder()
            while (pos < src.length) {
                val ch = src[pos++]
                when (ch) {
                    '"' -> return sb.toString()
                    '\\' -> {
                        if (pos >= src.length) error("Unterminated escape")
                        when (val esc = src[pos++]) {
                            '"' -> sb.append('"')
                            '\\' -> sb.append('\\')
                            '/' -> sb.append('/')
                            'n' -> sb.append('\n')
                            'r' -> sb.append('\r')
                            't' -> sb.append('\t')
                            'u' -> {
                                val hex = src.substring(pos, pos + 4)
                                sb.append(hex.toInt(16).toChar())
                                pos += 4
                            }
                            else -> sb.append(esc)
                        }
                    }
                    else -> sb.append(ch)
                }
            }
            error("Unterminated string")
        }

        private fun parseNumber(): Number {
            val start = pos
            if (pos < src.length && src[pos] == '-') pos++
            while (pos < src.length && (src[pos].isDigit() || src[pos] in ".eE+-")) pos++
            val token = src.substring(start, pos)
            return if (token.contains('.') || token.contains('e', true)) {
                token.toDouble()
            } else {
                token.toLong()
            }
        }

        private fun expect(ch: Char) {
            if (pos >= src.length || src[pos] != ch) error("Expected '$ch' at $pos")
            pos++
        }

        private fun expectLiteral(lit: String) {
            if (!src.startsWith(lit, pos)) error("Expected $lit at $pos")
            pos += lit.length
        }

        private fun peek(): Char = if (pos < src.length) src[pos] else '\u0000'

        private fun skipWs() {
            while (pos < src.length && src[pos].isWhitespace()) pos++
        }
    }
}
