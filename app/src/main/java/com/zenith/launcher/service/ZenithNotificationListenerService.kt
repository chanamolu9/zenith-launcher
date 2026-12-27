package com.zenith.launcher.service

import android.app.Notification
import android.app.PendingIntent
import android.content.ComponentName
import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.os.SystemClock
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.app.NotificationCompat
import com.zenith.launcher.assistant.AssistantPrivacyGuard
import com.zenith.launcher.assistant.AssistantSettings
import com.zenith.launcher.assistant.ConversationAssistantCoordinator
import com.zenith.launcher.assistant.MessageSender
import com.zenith.launcher.assistant.NotificationThreadBuffer
import com.zenith.launcher.util.ZenithUxMath
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

@Immutable
data class NotificationPreview(
    val packageName: String,
    val title: String,
    val text: String,
    val count: Int,
)

@Immutable
data class ActiveNotificationItem(
    val key: String,
    val packageName: String,
    val title: String,
    val text: String,
    val postTimeMs: Long,
)

@Immutable
data class MediaPlaybackState(
    val packageName: String,
    val title: String,
    val artist: String,
    val isPlaying: Boolean,
    val albumArt: ImageBitmap? = null,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val positionUpdatedAtMs: Long = 0L,
)

/**
 * Optional, privacy-first on-device NotificationListenerService powering:
 * 1. Subtle unread notification dots on Home, Drawer & Folder icons
 * 2. Latest notification preview & inline Notification Inbox (Open / Dismiss / Clear All)
 * 3. Reliable live "Now Playing" pill with album art, progress & multi-session switching
 *
 * All data stays strictly in volatile RAM and is never stored or transmitted.
 */
class ZenithNotificationListenerService : NotificationListenerService() {

    private var mediaSessionManager: MediaSessionManager? = null
    private var activeController: MediaController? = null
    private val pendingIntents = linkedMapOf<String, PendingIntent>()
    private val pendingIntentPackages = linkedMapOf<String, String>()
    private var cachedAlbumArtKey: String = ""
    private var cachedAlbumArt: ImageBitmap? = null
    private val assistantStore by lazy { ConversationAssistantCoordinator.ensureInitialized(applicationContext) }

    private val controllerCallback = object : MediaController.Callback() {
        override fun onPlaybackStateChanged(state: PlaybackState?) {
            val st = state?.state
            // If current player paused or stopped, check if another session started playing!
            if (st == PlaybackState.STATE_STOPPED || st == PlaybackState.STATE_NONE || st == PlaybackState.STATE_PAUSED) {
                refreshMediaSessions()
            } else {
                publishMediaState(activeController)
            }
        }

        override fun onMetadataChanged(metadata: MediaMetadata?) {
            publishMediaState(activeController)
        }

        override fun onSessionDestroyed() {
            refreshMediaSessions()
        }
    }

    private val sessionsListener = MediaSessionManager.OnActiveSessionsChangedListener { controllers ->
        bindBestController(controllers.orEmpty())
    }

    override fun onListenerConnected() {
        super.onListenerConnected()
        _isConnected.value = true
        instance = this
        suppressedPackages = SocialMediaTimerCoordinator.getSuppressedNotificationPackages(applicationContext)
        cancelActiveSuppressedNotifications()
        refreshNotifications()
        startMediaSessionTracking()
    }

    override fun onListenerDisconnected() {
        super.onListenerDisconnected()
        cleanup()
    }

    override fun onDestroy() {
        cleanup()
        super.onDestroy()
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        val postedPkg = sbn?.packageName
        if (sbn != null && postedPkg != null && postedPkg != packageName && postedPkg in activeSuppressedPackages()) {
            runCatching { cancelNotification(sbn.key) }
            return
        }
        if (sbn != null) bufferMessagingNotification(sbn)
        refreshNotifications()
    }

    /**
     * Feeds the in-memory assistant thread buffer from MessagingStyle notifications.
     * Hard-gated by the assistant allow-list and banking/auth blocklist; the buffer
     * itself is volatile RAM only and cleared with the process.
     */
    private fun bufferMessagingNotification(sbn: StatusBarNotification) {
        val settings = runCatching { assistantStore.currentSettings }.getOrNull() ?: return
        bufferMessagingNotification(sbn, settings, assistantThreadBuffer)
    }

    private fun activeSuppressedPackages(): Set<String> {
        val cached = suppressedPackages
        return if (cached.isNotEmpty()) cached else {
            SocialMediaTimerCoordinator.getSuppressedNotificationPackages(applicationContext)
                .also { suppressedPackages = it }
        }
    }

    private fun cancelActiveSuppressedNotifications() {
        val blocked = activeSuppressedPackages()
        if (blocked.isEmpty()) return
        val active = runCatching { activeNotifications }.getOrNull().orEmpty()
        for (sbn in active) {
            if (sbn.packageName != packageName && sbn.packageName in blocked) {
                runCatching { cancelNotification(sbn.key) }
            }
        }
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification?) {
        if (sbn != null) assistantThreadBuffer.remove(sbn.packageName, sbn.key)
        refreshNotifications()
    }

    private fun refreshNotifications() {
        val blocked = activeSuppressedPackages()
        // Sort newest-first before selecting previews so package summaries are never stale.
        val active = runCatching { activeNotifications }.getOrNull().orEmpty()
            .sortedByDescending { it.postTime }
        val counts = linkedMapOf<String, Int>()
        val previews = linkedMapOf<String, NotificationPreview>()
        val items = mutableListOf<ActiveNotificationItem>()
        pendingIntents.clear()
        pendingIntentPackages.clear()

        for (sbn in active) {
            if (sbn.packageName == packageName) continue
            if (sbn.packageName in blocked) {
                runCatching { cancelNotification(sbn.key) }
                continue
            }
            val notif = sbn.notification ?: continue
            val isOngoing = (notif.flags and Notification.FLAG_ONGOING_EVENT) != 0 ||
                (notif.flags and Notification.FLAG_FOREGROUND_SERVICE) != 0
            val isGroupSummary = (notif.flags and Notification.FLAG_GROUP_SUMMARY) != 0
            if (isOngoing || isGroupSummary) continue

            val extras = notif.extras
            val title = extras?.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.trim().orEmpty()
            val text = extras?.getCharSequence(Notification.EXTRA_TEXT)?.toString()?.trim().orEmpty()
            // Validate content BEFORE incrementing unreadCounts so badges always match the inbox list.
            if (title.isEmpty() && text.isEmpty()) continue

            val pkg = sbn.packageName
            val nextCount = (counts[pkg] ?: 0) + 1
            counts[pkg] = nextCount

            val existing = previews[pkg]
            if (existing == null) {
                previews[pkg] = NotificationPreview(
                    packageName = pkg,
                    title = title,
                    text = text,
                    count = nextCount,
                )
            } else {
                previews[pkg] = existing.copy(count = nextCount)
            }
            items += ActiveNotificationItem(
                key = sbn.key,
                packageName = pkg,
                title = title,
                text = text,
                postTimeMs = sbn.postTime,
            )
            notif.contentIntent?.let { pi ->
                pendingIntents[sbn.key] = pi
                pendingIntentPackages[sbn.key] = pkg
            }
        }

        _unreadCounts.value = counts
        _latestPreviews.value = previews
        _activeNotificationsList.value = items
    }

    private fun startMediaSessionTracking() {
        val msm = getSystemService(Context.MEDIA_SESSION_SERVICE) as? MediaSessionManager ?: return
        mediaSessionManager = msm
        val component = ComponentName(this, ZenithNotificationListenerService::class.java)
        runCatching {
            msm.addOnActiveSessionsChangedListener(sessionsListener, component)
            val current = msm.getActiveSessions(component)
            bindBestController(current)
        }
    }

    private fun refreshMediaSessions() {
        val msm = mediaSessionManager ?: return
        val component = ComponentName(this, ZenithNotificationListenerService::class.java)
        runCatching {
            bindBestController(msm.getActiveSessions(component))
        }
    }

    private fun bindBestController(controllers: List<MediaController>) {
        val chosen = controllers.firstOrNull { ctrl ->
            val st = ctrl.playbackState?.state
            st == PlaybackState.STATE_PLAYING || st == PlaybackState.STATE_BUFFERING
        } ?: controllers.firstOrNull { ctrl ->
            ctrl.playbackState?.state == PlaybackState.STATE_PAUSED
        }

        if (chosen?.sessionToken == activeController?.sessionToken) {
            publishMediaState(chosen)
            return
        }

        activeController?.unregisterCallback(controllerCallback)
        activeController = null

        if (chosen != null) {
            activeController = chosen
            runCatching { chosen.registerCallback(controllerCallback) }
            publishMediaState(chosen)
        } else {
            _nowPlaying.value = null
        }
    }

    private fun publishMediaState(controller: MediaController?) {
        if (controller == null) {
            _nowPlaying.value = null
            return
        }
        val playbackState = controller.playbackState
        val state = playbackState?.state
        val isActive = state == PlaybackState.STATE_PLAYING ||
            state == PlaybackState.STATE_PAUSED ||
            state == PlaybackState.STATE_BUFFERING
        if (!isActive) {
            _nowPlaying.value = null
            return
        }
        val meta = controller.metadata
        val title = ZenithUxMath.resolveMediaTitle(
            title = meta?.getString(MediaMetadata.METADATA_KEY_TITLE),
            displayTitle = meta?.getString(MediaMetadata.METADATA_KEY_DISPLAY_TITLE),
            packageName = controller.packageName,
        )
        val artist = meta?.getString(MediaMetadata.METADATA_KEY_ARTIST)?.trim()
            ?: meta?.getString(MediaMetadata.METADATA_KEY_ALBUM_ARTIST)?.trim()
            ?: meta?.getString(MediaMetadata.METADATA_KEY_DISPLAY_SUBTITLE)?.trim()
            ?: ""

        val rawArt = meta?.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART)
            ?: meta?.getBitmap(MediaMetadata.METADATA_KEY_ART)
        val artCacheKey = "${controller.packageName}|$title|$artist|${rawArt?.width}x${rawArt?.height}"
        val scaledArt = if (rawArt == null) {
            cachedAlbumArtKey = ""
            cachedAlbumArt = null
            null
        } else if (artCacheKey == cachedAlbumArtKey && cachedAlbumArt != null) {
            cachedAlbumArt
        } else {
            runCatching {
                val target = 96
                val bmp = if (rawArt.width > target || rawArt.height > target) {
                    Bitmap.createScaledBitmap(rawArt, target, target, true).asImageBitmap()
                } else {
                    rawArt.asImageBitmap()
                }
                cachedAlbumArtKey = artCacheKey
                cachedAlbumArt = bmp
                bmp
            }.getOrNull()
        }

        val durationMs = (meta?.getLong(MediaMetadata.METADATA_KEY_DURATION) ?: 0L).coerceAtLeast(0L)
        val positionMs = (playbackState?.position ?: 0L).coerceAtLeast(0L)
        val updatedAtMs = playbackState?.lastPositionUpdateTime?.takeIf { it > 0L }
            ?: SystemClock.elapsedRealtime()

        _nowPlaying.value = MediaPlaybackState(
            packageName = controller.packageName.orEmpty(),
            title = title,
            artist = artist,
            isPlaying = state == PlaybackState.STATE_PLAYING || state == PlaybackState.STATE_BUFFERING,
            albumArt = scaledArt,
            positionMs = positionMs,
            durationMs = durationMs,
            positionUpdatedAtMs = updatedAtMs,
        )
    }

    private fun cleanup() {
        runCatching { activeController?.unregisterCallback(controllerCallback) }
        activeController = null
        runCatching { mediaSessionManager?.removeOnActiveSessionsChangedListener(sessionsListener) }
        mediaSessionManager = null
        pendingIntents.clear()
        pendingIntentPackages.clear()
        assistantThreadBuffer.clear()
        if (instance === this) instance = null
        _isConnected.value = false
        _unreadCounts.value = emptyMap()
        _latestPreviews.value = emptyMap()
        _activeNotificationsList.value = emptyList()
        _nowPlaying.value = null
    }

    companion object {
        @Volatile
        private var instance: ZenithNotificationListenerService? = null

        @Volatile
        private var suppressedPackages: Set<String> = emptySet()

        fun syncSuppressedPackages(packages: Set<String>) {
            suppressedPackages = packages.toSet()
            val svc = instance ?: return
            svc.cancelActiveSuppressedNotifications()
            svc.refreshNotifications()
        }

        /**
         * Best-effort rebind when notification listener permission is granted but the OS
         * disconnected the service (e.g., after deep Doze or process restart).
         */
        fun requestRebindIfDisconnected(context: Context) {
            if (_isConnected.value || instance != null) return
            val appCtx = context.applicationContext
            val component = ComponentName(appCtx, ZenithNotificationListenerService::class.java)
            val enabledListeners = runCatching {
                android.provider.Settings.Secure.getString(
                    appCtx.contentResolver,
                    "enabled_notification_listeners",
                )
            }.getOrNull().orEmpty()
            if (enabledListeners.contains(component.flattenToString()) ||
                enabledListeners.contains(appCtx.packageName)
            ) {
                runCatching { requestRebind(component) }
            }
        }

        private val _isConnected = MutableStateFlow(false)
        val isConnected: StateFlow<Boolean> = _isConnected.asStateFlow()

        private val _unreadCounts = MutableStateFlow<Map<String, Int>>(emptyMap())
        val unreadCounts: StateFlow<Map<String, Int>> = _unreadCounts.asStateFlow()

        private val _latestPreviews = MutableStateFlow<Map<String, NotificationPreview>>(emptyMap())
        val latestPreviews: StateFlow<Map<String, NotificationPreview>> = _latestPreviews.asStateFlow()

        private val _activeNotificationsList = MutableStateFlow<List<ActiveNotificationItem>>(emptyList())
        val activeNotificationsList: StateFlow<List<ActiveNotificationItem>> = _activeNotificationsList.asStateFlow()

        private val _nowPlaying = MutableStateFlow<MediaPlaybackState?>(null)
        val nowPlaying: StateFlow<MediaPlaybackState?> = _nowPlaying.asStateFlow()

        internal fun bufferMessagingNotification(
            sbn: StatusBarNotification,
            settings: AssistantSettings,
            buffer: NotificationThreadBuffer,
        ) {
            val pkg = sbn.packageName
            if (!AssistantPrivacyGuard.shouldAllowPackage(pkg, settings.allowedPackages, settings.enabled)) return
            val notif = sbn.notification ?: return
            if ((notif.flags and Notification.FLAG_GROUP_SUMMARY) != 0) return
            val style = runCatching {
                NotificationCompat.MessagingStyle.extractMessagingStyleFromNotification(notif)
            }.getOrNull() ?: return
            style.messages.forEach { msg ->
                // MessagingStyle marks the device user's own messages with a null person.
                val name = msg.person?.name?.toString()?.trim()?.takeIf { it.isNotEmpty() }
                val isSelf = msg.person == null || (msg.person?.key != null && msg.person?.key == style.user.key)
                buffer.append(
                    packageName = pkg,
                    // 1:1 chats have no conversation title, so key by notification to keep people apart.
                    conversationKey = sbn.key,
                    sender = if (isSelf) MessageSender.SELF else MessageSender.OTHER,
                    text = msg.text?.toString().orEmpty(),
                    timestampMillis = msg.timestamp,
                    senderName = if (isSelf) null else name,
                )
            }
        }

        /** Volatile in-RAM thread buffer shared with the conversation assistant. */
        internal val assistantThreadBuffer = NotificationThreadBuffer()

        fun togglePlayPause() {
            val ctrl = instance?.activeController ?: return
            val st = ctrl.playbackState?.state
            val isPlaying = st == PlaybackState.STATE_PLAYING || st == PlaybackState.STATE_BUFFERING
            runCatching {
                if (isPlaying) ctrl.transportControls.pause() else ctrl.transportControls.play()
            }
        }

        fun skipNext() {
            runCatching { instance?.activeController?.transportControls?.skipToNext() }
        }

        fun skipPrevious() {
            runCatching { instance?.activeController?.transportControls?.skipToPrevious() }
        }

        fun seekTo(positionMs: Long) {
            runCatching { instance?.activeController?.transportControls?.seekTo(positionMs.coerceAtLeast(0L)) }
        }

        fun dismissNotification(key: String) {
            runCatching { instance?.cancelNotification(key) }
        }

        fun openNotification(key: String): Boolean {
            val svc = instance ?: return false
            val pkg = svc.pendingIntentPackages[key]
            if (pkg != null && pkg in svc.activeSuppressedPackages()) {
                runCatching { svc.cancelNotification(key) }
                return false
            }
            val pi = svc.pendingIntents[key] ?: return false
            return runCatching {
                pi.send()
                true
            }.getOrDefault(false)
        }

        fun clearAllNotifications() {
            runCatching { instance?.cancelAllNotifications() }
        }
    }
}
