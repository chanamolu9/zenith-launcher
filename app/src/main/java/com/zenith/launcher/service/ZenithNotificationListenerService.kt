package com.zenith.launcher.service

import android.app.Notification
import android.content.ComponentName
import android.content.Context
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import androidx.compose.runtime.Immutable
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
data class NotificationItem(
    val key: String,
    val packageName: String,
    val title: String,
    val text: String,
    val postTimeMillis: Long,
)

@Immutable
data class MediaPlaybackState(
    val packageName: String,
    val title: String,
    val artist: String,
    val isPlaying: Boolean,
)

/**
 * Optional, privacy-first on-device NotificationListenerService powering:
 * 1. Subtle unread notification dots on Home & Folder icons
 * 2. Latest notification preview inside an app's long-press sheet
 * 3. Live notification list in Control Center & Recent App Switcher cards
 * 4. Live "Now Playing" Liquid Glass media controller pill & Control Center card
 *
 * All data stays strictly in volatile RAM and is never stored or transmitted.
 */
class ZenithNotificationListenerService : NotificationListenerService() {

    private var mediaSessionManager: MediaSessionManager? = null
    private var activeController: MediaController? = null

    private val controllerCallback = object : MediaController.Callback() {
        override fun onPlaybackStateChanged(state: PlaybackState?) {
            publishMediaState(activeController)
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
        refreshNotifications()
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification?) {
        refreshNotifications()
    }

    private fun refreshNotifications() {
        val active = runCatching { activeNotifications }.getOrNull().orEmpty()
        val counts = linkedMapOf<String, Int>()
        val previews = linkedMapOf<String, NotificationPreview>()
        val items = mutableListOf<NotificationItem>()

        for (sbn in active.sortedByDescending { it.postTime }) {
            if (sbn.packageName == packageName) continue
            val notif = sbn.notification ?: continue
            // Skip ongoing/foreground service notifications and summary group headers
            val isOngoing = (notif.flags and Notification.FLAG_ONGOING_EVENT) != 0 ||
                (notif.flags and Notification.FLAG_FOREGROUND_SERVICE) != 0
            val isGroupSummary = (notif.flags and Notification.FLAG_GROUP_SUMMARY) != 0
            if (isOngoing || isGroupSummary) continue

            val pkg = sbn.packageName
            val nextCount = (counts[pkg] ?: 0) + 1
            counts[pkg] = nextCount

            val extras = notif.extras
            val title = extras?.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.trim().orEmpty()
            val text = extras?.getCharSequence(Notification.EXTRA_TEXT)?.toString()?.trim().orEmpty()
            if (title.isNotEmpty() || text.isNotEmpty()) {
                items += NotificationItem(
                    key = sbn.key,
                    packageName = pkg,
                    title = title,
                    text = text,
                    postTimeMillis = sbn.postTime,
                )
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
            }
        }

        _unreadCounts.value = counts
        _latestPreviews.value = previews
        _activeItems.value = items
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
        activeController?.unregisterCallback(controllerCallback)
        activeController = null

        val chosen = controllers.firstOrNull { ctrl ->
            ctrl.playbackState?.state == PlaybackState.STATE_PLAYING
        } ?: controllers.firstOrNull { ctrl ->
            val st = ctrl.playbackState?.state
            st == PlaybackState.STATE_PAUSED || st == PlaybackState.STATE_BUFFERING
        }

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
        val state = controller.playbackState?.state
        val isActive = state == PlaybackState.STATE_PLAYING ||
            state == PlaybackState.STATE_PAUSED ||
            state == PlaybackState.STATE_BUFFERING
        if (!isActive) {
            _nowPlaying.value = null
            return
        }
        val meta = controller.metadata
        val title = meta?.getString(MediaMetadata.METADATA_KEY_TITLE)?.trim().orEmpty()
        val artist = meta?.getString(MediaMetadata.METADATA_KEY_ARTIST)?.trim()
            ?: meta?.getString(MediaMetadata.METADATA_KEY_ALBUM_ARTIST)?.trim()
            ?: ""
        if (title.isEmpty()) {
            _nowPlaying.value = null
            return
        }
        _nowPlaying.value = MediaPlaybackState(
            packageName = controller.packageName.orEmpty(),
            title = title,
            artist = artist,
            isPlaying = state == PlaybackState.STATE_PLAYING || state == PlaybackState.STATE_BUFFERING,
        )
    }

    private fun cleanup() {
        runCatching { activeController?.unregisterCallback(controllerCallback) }
        activeController = null
        runCatching { mediaSessionManager?.removeOnActiveSessionsChangedListener(sessionsListener) }
        mediaSessionManager = null
        if (instance === this) instance = null
        _isConnected.value = false
        _unreadCounts.value = emptyMap()
        _latestPreviews.value = emptyMap()
        _activeItems.value = emptyList()
        _nowPlaying.value = null
    }

    companion object {
        @Volatile
        private var instance: ZenithNotificationListenerService? = null

        private val _isConnected = MutableStateFlow(false)
        val isConnected: StateFlow<Boolean> = _isConnected.asStateFlow()

        private val _unreadCounts = MutableStateFlow<Map<String, Int>>(emptyMap())
        val unreadCounts: StateFlow<Map<String, Int>> = _unreadCounts.asStateFlow()

        private val _latestPreviews = MutableStateFlow<Map<String, NotificationPreview>>(emptyMap())
        val latestPreviews: StateFlow<Map<String, NotificationPreview>> = _latestPreviews.asStateFlow()

        private val _activeItems = MutableStateFlow<List<NotificationItem>>(emptyList())
        val activeItems: StateFlow<List<NotificationItem>> = _activeItems.asStateFlow()

        private val _nowPlaying = MutableStateFlow<MediaPlaybackState?>(null)
        val nowPlaying: StateFlow<MediaPlaybackState?> = _nowPlaying.asStateFlow()

        fun dismissNotification(key: String) {
            runCatching { instance?.cancelNotification(key) }
        }

        fun clearAllNotifications() {
            runCatching { instance?.cancelAllNotifications() }
        }

        fun togglePlayPause() {
            val ctrl = instance?.activeController ?: return
            val isPlaying = ctrl.playbackState?.state == PlaybackState.STATE_PLAYING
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
    }
}
