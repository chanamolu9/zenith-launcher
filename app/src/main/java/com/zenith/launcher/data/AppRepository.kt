package com.zenith.launcher.data

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.LauncherApps
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.net.Uri
import android.os.Process
import android.os.UserHandle
import android.os.UserManager
import android.provider.AlarmClock
import android.provider.CalendarContract
import android.provider.MediaStore
import android.provider.Settings
import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.zenith.launcher.model.AppInfo
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.withContext

/**
 * Discovers installed launchable apps via [LauncherApps], caches icons in memory,
 * and handles system intents (launch, app info, uninstall, quick utilities).
 */
class AppRepository(
    private val context: Context,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) {
    private val launcherApps = context.getSystemService(Context.LAUNCHER_APPS_SERVICE) as LauncherApps
    private val userManager = context.getSystemService(Context.USER_SERVICE) as UserManager
    private val packageManager: PackageManager = context.packageManager

    private val iconCache: LruCache<String, com.zenith.launcher.util.LoadedAppIcon>
        get() = ZenithIconMemoryCache.cache

    /**
     * Emits Unit immediately and whenever packages are added, removed, or changed on the device.
     */
    fun packageChangesFlow(): Flow<Unit> = callbackFlow {
        trySend(Unit)
        val callback = object : LauncherApps.Callback() {
            override fun onPackageRemoved(packageName: String, user: UserHandle) {
                evictPackageIcons(packageName)
                trySend(Unit)
            }

            override fun onPackageAdded(packageName: String, user: UserHandle) {
                trySend(Unit)
            }

            override fun onPackageChanged(packageName: String, user: UserHandle) {
                evictPackageIcons(packageName)
                trySend(Unit)
            }

            override fun onPackagesAvailable(
                packageNames: Array<out String>?,
                user: UserHandle,
                replacing: Boolean,
            ) {
                trySend(Unit)
            }

            override fun onPackagesUnavailable(
                packageNames: Array<out String>?,
                user: UserHandle,
                replacing: Boolean,
            ) {
                packageNames?.forEach(::evictPackageIcons)
                trySend(Unit)
            }
        }
        launcherApps.registerCallback(callback)
        awaitClose { launcherApps.unregisterCallback(callback) }
    }

    suspend fun loadInstalledApps(): List<AppInfo> = withContext(ioDispatcher) {
        val ownPackage = context.packageName
        val results = mutableListOf<AppInfo>()
        val profiles = runCatching { userManager.userProfiles }
            .getOrDefault(listOf(Process.myUserHandle()))

        val primaryProfile = Process.myUserHandle()
        val profilesToQuery = if (profiles.isEmpty()) listOf(primaryProfile) else profiles

        for (profile in profilesToQuery) {
            // Focus on personal profile apps for clean single-profile launching; skip self
            if (profile != primaryProfile) continue
            val activities = runCatching {
                launcherApps.getActivityList(null, profile)
            }.getOrDefault(emptyList())

            for (info in activities) {
                val component = info.componentName
                if (component.packageName == ownPackage) continue
                val flags = info.applicationInfo.flags
                val isSystem = (flags and ApplicationInfo.FLAG_SYSTEM) != 0 &&
                    (flags and ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) == 0

                results += AppInfo(
                    packageName = component.packageName,
                    activityName = component.className,
                    originalLabel = info.label?.toString()?.trim().orEmpty()
                        .ifEmpty { component.packageName.substringAfterLast('.') },
                    isSystemApp = isSystem,
                )
            }
        }

        // Deduplicate by componentKey and sort alphabetically
        results
            .distinctBy { it.componentKey }
            .sortedBy { it.originalLabel.lowercase() }
    }

    suspend fun loadAppIcon(app: AppInfo): com.zenith.launcher.util.LoadedAppIcon? {
        iconCache.get(app.componentKey)?.let { return it }
        return withContext(ioDispatcher) {
            runCatching {
                val component = ComponentName(app.packageName, app.activityName)
                val drawable = packageManager.getActivityIcon(component)
                val rawBitmap = drawableToBitmap(drawable, sizePx = 144)
                val w = rawBitmap.width
                val h = rawBitmap.height
                // Downscale to 48x48 for contour analysis (9x fewer pixels -> cuts GC churn dramatically)
                val sampleSize = 48
                val sampleBitmap = Bitmap.createScaledBitmap(rawBitmap, sampleSize, sampleSize, false)
                val samplePixels = IntArray(sampleSize * sampleSize)
                sampleBitmap.getPixels(samplePixels, 0, sampleSize, 0, 0, sampleSize, sampleSize)
                val alphas = IntArray(samplePixels.size) { (samplePixels[it] ushr 24) and 0xFF }
                if (sampleBitmap !== rawBitmap) sampleBitmap.recycle()

                val smallAnalysis = com.zenith.launcher.util.IconShapeAnalyzer.analyze(alphas, sampleSize, sampleSize)
                val scaleX = w.toFloat() / sampleSize
                val scaleY = h.toFloat() / sampleSize
                val cropLeft = (smallAnalysis.cropLeft * scaleX).toInt().coerceIn(0, w - 1)
                val cropTop = (smallAnalysis.cropTop * scaleY).toInt().coerceIn(0, h - 1)
                val cropRight = (smallAnalysis.cropRight * scaleX).toInt().coerceIn(cropLeft + 1, w)
                val cropBottom = (smallAnalysis.cropBottom * scaleY).toInt().coerceIn(cropTop + 1, h)
                val cropW = (cropRight - cropLeft).coerceAtLeast(1)
                val cropH = (cropBottom - cropTop).coerceAtLeast(1)
                val cropped = if (cropW < w || cropH < h) {
                    Bitmap.createBitmap(rawBitmap, cropLeft, cropTop, cropW, cropH)
                } else {
                    rawBitmap
                }
                val loaded = com.zenith.launcher.util.LoadedAppIcon(
                    bitmap = cropped.asImageBitmap(),
                    contour = smallAnalysis.contour,
                    cornerRadiusFraction = smallAnalysis.cornerRadiusFraction,
                )
                iconCache.put(app.componentKey, loaded)
                loaded
            }.getOrNull()
        }
    }

    fun launchApp(
        app: AppInfo,
        sourceBounds: android.graphics.Rect? = null,
        hostView: android.view.View? = null,
    ): Boolean {
        val optionsBundle = buildLaunchOptions(sourceBounds, hostView)
        return runCatching {
            val component = ComponentName(app.packageName, app.activityName)
            launcherApps.startMainActivity(
                component,
                Process.myUserHandle(),
                sourceBounds,
                optionsBundle,
            )
            true
        }.getOrElse {
            runCatching {
                val fallback = packageManager.getLaunchIntentForPackage(app.packageName)
                    ?: return false
                fallback.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                if (optionsBundle != null) {
                    context.startActivity(fallback, optionsBundle)
                } else {
                    context.startActivity(fallback)
                }
                true
            }.getOrDefault(false)
        }
    }

    private fun buildLaunchOptions(
        sourceBounds: android.graphics.Rect?,
        hostView: android.view.View?,
    ): android.os.Bundle? {
        if (hostView == null || sourceBounds == null || sourceBounds.isEmpty) return null
        return runCatching {
            val viewLocation = IntArray(2)
            hostView.getLocationOnScreen(viewLocation)
            val startX = (sourceBounds.left - viewLocation[0]).coerceAtLeast(0)
            val startY = (sourceBounds.top - viewLocation[1]).coerceAtLeast(0)
            android.app.ActivityOptions.makeClipRevealAnimation(
                hostView,
                startX,
                startY,
                sourceBounds.width().coerceAtLeast(1),
                sourceBounds.height().coerceAtLeast(1),
            ).toBundle()
        }.getOrNull()
    }

    fun openAppInfo(packageName: String) {
        runCatching {
            val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                data = Uri.fromParts("package", packageName, null)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        }
    }

    fun uninstallApp(packageName: String) {
        runCatching {
            val intent = Intent(Intent.ACTION_DELETE).apply {
                data = Uri.fromParts("package", packageName, null)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        }
    }

    fun openClockApp() {
        val intent = Intent(AlarmClock.ACTION_SHOW_ALARMS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        startActivitySafely(intent)
    }

    fun openCalendarApp() {
        val builder = CalendarContract.CONTENT_URI.buildUpon().appendPath("time")
        android.content.ContentUris.appendId(builder, System.currentTimeMillis())
        val intent = Intent(Intent.ACTION_VIEW).apply {
            data = builder.build()
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        startActivitySafely(intent)
    }

    fun openCameraApp() {
        val intent = Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        startActivitySafely(intent)
    }

    fun openDialerApp() {
        val intent = Intent(Intent.ACTION_DIAL).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        startActivitySafely(intent)
    }

    data class AppShortcutItem(
        val id: String,
        val packageName: String,
        val label: String,
        val icon: ImageBitmap?,
        val shortcutInfo: android.content.pm.ShortcutInfo,
    )

    suspend fun loadAppShortcuts(app: AppInfo, maxCount: Int = 4): List<AppShortcutItem> =
        withContext(ioDispatcher) {
            runCatching {
                if (!launcherApps.hasShortcutHostPermission()) return@withContext emptyList()
                val query = LauncherApps.ShortcutQuery().apply {
                    setPackage(app.packageName)
                    setQueryFlags(
                        LauncherApps.ShortcutQuery.FLAG_MATCH_DYNAMIC or
                            LauncherApps.ShortcutQuery.FLAG_MATCH_MANIFEST or
                            LauncherApps.ShortcutQuery.FLAG_MATCH_PINNED
                    )
                }
                val shortcuts = launcherApps.getShortcuts(query, Process.myUserHandle()).orEmpty()
                shortcuts
                    .filter { it.isEnabled }
                    .sortedWith(compareByDescending<android.content.pm.ShortcutInfo> { it.isDynamic }.thenBy { it.rank })
                    .take(maxCount)
                    .mapNotNull { info ->
                        val label = (info.shortLabel ?: info.longLabel)?.toString()?.trim().orEmpty()
                        if (label.isEmpty()) return@mapNotNull null
                        val iconBmp = runCatching {
                            val d = launcherApps.getShortcutIconDrawable(info, 240) ?: return@runCatching null
                            drawableToBitmap(d, 96).asImageBitmap()
                        }.getOrNull()
                        AppShortcutItem(
                            id = info.id,
                            packageName = info.`package`,
                            label = label,
                            icon = iconBmp,
                            shortcutInfo = info,
                        )
                    }
            }.getOrDefault(emptyList())
        }

    fun launchAppShortcut(shortcut: AppShortcutItem): Boolean {
        return runCatching {
            launcherApps.startShortcut(shortcut.shortcutInfo, null, null)
            true
        }.getOrDefault(false)
    }

    fun launchPackage(packageName: String): Boolean {
        return runCatching {
            val intent = packageManager.getLaunchIntentForPackage(packageName) ?: return false
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }

    fun openNotificationListenerSettings() {
        val intent = Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        startActivitySafely(intent)
    }

    fun openWebSearch(query: String) {
        val encoded = Uri.encode(query.trim())
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com/search?q=$encoded")).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        startActivitySafely(intent)
    }

    fun openPlayStoreSearch(query: String) {
        val encoded = Uri.encode(query.trim())
        val marketIntent = Intent(Intent.ACTION_VIEW, Uri.parse("market://search?q=$encoded&c=apps")).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val opened = runCatching {
            context.startActivity(marketIntent)
            true
        }.getOrDefault(false)
        if (!opened) {
            val webIntent = Intent(
                Intent.ACTION_VIEW,
                Uri.parse("https://play.google.com/store/search?q=$encoded&c=apps"),
            ).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            startActivitySafely(webIntent)
        }
    }

    fun openVideoSearch(query: String) {
        val trimmed = query.trim()
        val ytAppIntent = Intent(Intent.ACTION_SEARCH).apply {
            setPackage("com.google.android.youtube")
            putExtra("query", trimmed)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val openedApp = runCatching {
            context.startActivity(ytAppIntent)
            true
        }.getOrDefault(false)
        if (!openedApp) {
            val encoded = Uri.encode(trimmed)
            val webIntent = Intent(
                Intent.ACTION_VIEW,
                Uri.parse("https://www.youtube.com/results?search_query=$encoded"),
            ).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            startActivitySafely(webIntent)
        }
    }

    fun playMusicQuery(query: String) {
        val trimmed = query.trim()
        val mediaIntent = Intent(MediaStore.INTENT_ACTION_MEDIA_PLAY_FROM_SEARCH).apply {
            putExtra(android.app.SearchManager.QUERY, trimmed)
            putExtra(MediaStore.EXTRA_MEDIA_FOCUS, "vnd.android.cursor.item/*")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val opened = runCatching {
            context.startActivity(mediaIntent)
            true
        }.getOrDefault(false)
        if (!opened) {
            openVideoSearch(trimmed)
        }
    }

    fun openMapsQuery(query: String, navigate: Boolean) {
        val trimmed = query.trim()
        val uri = when {
            trimmed.isEmpty() -> Uri.parse("geo:0,0")
            navigate -> Uri.parse("google.navigation:q=${Uri.encode(trimmed)}")
            else -> Uri.parse("geo:0,0?q=${Uri.encode(trimmed)}")
        }
        val mapsIntent = Intent(Intent.ACTION_VIEW, uri).apply {
            setPackage("com.google.android.apps.maps")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val openedMaps = runCatching {
            context.startActivity(mapsIntent)
            true
        }.getOrDefault(false)
        if (!openedMaps) {
            val generic = Intent(Intent.ACTION_VIEW, uri).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            val openedGeneric = runCatching {
                context.startActivity(generic)
                true
            }.getOrDefault(false)
            if (!openedGeneric && trimmed.isNotEmpty()) {
                val webMaps = Intent(
                    Intent.ACTION_VIEW,
                    Uri.parse("https://www.google.com/maps/search/?api=1&query=${Uri.encode(trimmed)}"),
                ).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                startActivitySafely(webMaps)
            }
        }
    }

    fun openVoiceAssistantFallback() {
        val intent = Intent(Intent.ACTION_VOICE_COMMAND).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        startActivitySafely(intent)
    }

    fun openGeminiAssistant() {
        // 1. Prefer the installed Google Gemini app (com.google.android.apps.bard)
        if (launchPackage("com.google.android.apps.bard")) return
        // 2. Fallback to Android's default Assist action (launches Gemini if set as default assistant)
        val assistIntent = Intent(Intent.ACTION_ASSIST).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        if (runCatching { context.startActivity(assistIntent) }.isSuccess) return
        // 3. Final fallback to Gemini web
        val webIntent = Intent(Intent.ACTION_VIEW, Uri.parse("https://gemini.google.com")).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        startActivitySafely(webIntent)
    }

    fun openDefaultLauncherSettings() {
        val intent = Intent(Settings.ACTION_HOME_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        startActivitySafely(intent)
    }

    fun openAccessibilitySettings() {
        val intent = Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        startActivitySafely(intent)
    }

    fun openPrivacyPolicy() {
        openUrl("https://github.com/chanamolu9/zenith-launcher/blob/main/PRIVACY.md")
    }

    fun openUrl(url: String) {
        val uri = Uri.parse(url.trim())
        val scheme = uri.scheme?.lowercase()
        if (scheme != "https" && scheme != "http") return
        val intent = Intent(Intent.ACTION_VIEW, uri).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        startActivitySafely(intent)
    }

    private fun startActivitySafely(intent: Intent) {
        runCatching { context.startActivity(intent) }
    }

    private fun evictPackageIcons(packageName: String) {
        val snapshot = iconCache.snapshot()
        for (key in snapshot.keys) {
            if (key.startsWith("$packageName/")) {
                iconCache.remove(key)
            }
        }
    }

    private fun drawableToBitmap(drawable: Drawable, sizePx: Int): Bitmap {
        if (drawable is BitmapDrawable && drawable.bitmap != null) {
            val bmp = drawable.bitmap
            if (bmp.width <= sizePx && bmp.height <= sizePx) return bmp
        }
        val bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        drawable.setBounds(0, 0, canvas.width, canvas.height)
        drawable.draw(canvas)
        return bitmap
    }
}

internal object ZenithIconMemoryCache {
    val cache = object : LruCache<String, com.zenith.launcher.util.LoadedAppIcon>(320) {}

    fun get(componentKey: String): com.zenith.launcher.util.LoadedAppIcon? = cache.get(componentKey)
}
