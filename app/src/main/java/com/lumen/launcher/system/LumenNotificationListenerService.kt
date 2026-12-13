package com.lumen.launcher.system

import android.app.Notification
import android.content.ComponentName
import android.content.Context
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.provider.Settings
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.lumen.launcher.domain.model.ActiveMediaState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Tracks active notification counts per package for icon badges and
 * active media session metadata/transport controls for the Smart Feed.
 */
class LumenNotificationListenerService : NotificationListenerService() {

    private var mediaSessionManager: MediaSessionManager? = null
    private var activeController: MediaController? = null

    private val sessionsChangedListener =
        MediaSessionManager.OnActiveSessionsChangedListener { controllers ->
            updateMediaController(controllers?.firstOrNull())
        }

    private val mediaCallback = object : MediaController.Callback() {
        override fun onPlaybackStateChanged(state: PlaybackState?) = publishMediaState()
        override fun onMetadataChanged(metadata: MediaMetadata?) = publishMediaState()
    }

    override fun onListenerConnected() {
        super.onListenerConnected()
        instance = this
        recomputeBadges()
        initMediaSessionObserver()
    }

    override fun onListenerDisconnected() {
        super.onListenerDisconnected()
        runCatching { mediaSessionManager?.removeOnActiveSessionsChangedListener(sessionsChangedListener) }
        activeController?.unregisterCallback(mediaCallback)
        activeController = null
        instance = null
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        recomputeBadges()
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification?) {
        recomputeBadges()
    }

    private fun recomputeBadges() {
        val current = runCatching { activeNotifications }.getOrNull() ?: return
        val counts = mutableMapOf<String, Int>()
        for (sbn in current) {
            val flags = sbn.notification.flags
            val isGroupSummary = (flags and Notification.FLAG_GROUP_SUMMARY) != 0
            val isOngoing = sbn.isOngoing
            if (isGroupSummary || isOngoing) continue
            counts[sbn.packageName] = (counts[sbn.packageName] ?: 0) + 1
        }
        _badgeCounts.value = counts
    }

    private fun initMediaSessionObserver() {
        val mgr = getSystemService(Context.MEDIA_SESSION_SERVICE) as? MediaSessionManager ?: return
        mediaSessionManager = mgr
        val component = ComponentName(this, LumenNotificationListenerService::class.java)
        runCatching {
            mgr.addOnActiveSessionsChangedListener(sessionsChangedListener, component)
            updateMediaController(mgr.getActiveSessions(component).firstOrNull())
        }
    }

    private fun updateMediaController(next: MediaController?) {
        activeController?.unregisterCallback(mediaCallback)
        activeController = next
        next?.registerCallback(mediaCallback)
        publishMediaState()
    }

    private fun publishMediaState() {
        val ctrl = activeController
        if (ctrl == null) {
            _activeMedia.value = null
            return
        }
        val meta = ctrl.metadata
        val playbackState = ctrl.playbackState?.state
        val isPlaying = playbackState == PlaybackState.STATE_PLAYING
        val title = meta?.getString(MediaMetadata.METADATA_KEY_TITLE)
            ?: meta?.getString(MediaMetadata.METADATA_KEY_DISPLAY_TITLE)
        if (title.isNullOrBlank()) {
            if (!isPlaying && playbackState != PlaybackState.STATE_PAUSED) {
                _activeMedia.value = null
                return
            }
        }
        val artist = meta?.getString(MediaMetadata.METADATA_KEY_ARTIST)
            ?: meta?.getString(MediaMetadata.METADATA_KEY_ALBUM_ARTIST)
            ?: ""
        val art = meta?.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART)
            ?: meta?.getBitmap(MediaMetadata.METADATA_KEY_ART)
        _activeMedia.value = ActiveMediaState(
            title = title?.takeIf { it.isNotBlank() } ?: "Active Media",
            artist = artist,
            packageName = ctrl.packageName,
            isPlaying = isPlaying,
            albumArt = art
        )
    }

    fun togglePlayPause() {
        val ctrl = activeController ?: return
        val playing = ctrl.playbackState?.state == PlaybackState.STATE_PLAYING
        if (playing) ctrl.transportControls.pause() else ctrl.transportControls.play()
    }

    fun skipNext() {
        activeController?.transportControls?.skipToNext()
    }

    fun skipPrevious() {
        activeController?.transportControls?.skipToPrevious()
    }

    companion object {
        @Volatile
        private var instance: LumenNotificationListenerService? = null

        private val _badgeCounts = MutableStateFlow<Map<String, Int>>(emptyMap())
        val badgeCounts: StateFlow<Map<String, Int>> = _badgeCounts.asStateFlow()

        private val _activeMedia = MutableStateFlow<ActiveMediaState?>(null)
        val activeMedia: StateFlow<ActiveMediaState?> = _activeMedia.asStateFlow()

        fun isPermissionGranted(context: Context): Boolean {
            val enabled = Settings.Secure.getString(
                context.contentResolver,
                "enabled_notification_listeners"
            ) ?: return false
            return enabled.contains(context.packageName)
        }

        fun controlPlayPause() = instance?.togglePlayPause()
        fun controlNext() = instance?.skipNext()
        fun controlPrev() = instance?.skipPrevious()
    }
}
