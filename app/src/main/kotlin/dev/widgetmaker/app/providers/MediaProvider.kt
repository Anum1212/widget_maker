package dev.widgetmaker.app.providers

import android.content.ComponentName
import android.content.Context
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.os.Handler
import android.os.Looper
import android.service.notification.NotificationListenerService
import androidx.core.app.NotificationManagerCompat
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOf

data class MediaInfo(val title: String, val artist: String, val album: String, val playing: Boolean)

/**
 * Exists only so the user can grant notification access. Android requires that access before
 * any app may read other apps' media sessions. It never reads notifications.
 */
class StudioNotificationListener : NotificationListenerService()

/** Reads the active media session (song, artist, playing or paused). Nothing leaves the device. */
class MediaProvider(private val context: Context) {
    private val component = ComponentName(context, StudioNotificationListener::class.java)
    private val sessions get() = context.getSystemService(MediaSessionManager::class.java)

    fun hasAccess(): Boolean = NotificationManagerCompat.getEnabledListenerPackages(context).contains(context.packageName)

    fun current(): MediaInfo? {
        if (!hasAccess()) return null
        val controllers = runCatching { sessions.getActiveSessions(component) }.getOrNull() ?: return null
        val c = controllers.firstOrNull { it.playbackState?.state == PlaybackState.STATE_PLAYING } ?: controllers.firstOrNull() ?: return null
        val m = c.metadata ?: return null
        val title = m.getString(MediaMetadata.METADATA_KEY_TITLE) ?: m.getString(MediaMetadata.METADATA_KEY_DISPLAY_TITLE) ?: return null
        return MediaInfo(
            title = title,
            artist = m.getString(MediaMetadata.METADATA_KEY_ARTIST) ?: m.getString(MediaMetadata.METADATA_KEY_ALBUM_ARTIST) ?: "",
            album = m.getString(MediaMetadata.METADATA_KEY_ALBUM) ?: "",
            playing = c.playbackState?.state == PlaybackState.STATE_PLAYING,
        )
    }

    /** Emits when the song or playback state changes. */
    fun flow(): Flow<MediaInfo?> {
        if (!hasAccess()) return flowOf(null)
        return callbackFlow {
            val handler = Handler(Looper.getMainLooper())
            val attached = mutableMapOf<MediaController, MediaController.Callback>()
            fun push() { trySend(current()) }
            fun attach(list: List<MediaController>?) {
                attached.forEach { (c, cb) -> c.unregisterCallback(cb) }
                attached.clear()
                list?.forEach { c ->
                    val cb = object : MediaController.Callback() {
                        override fun onMetadataChanged(metadata: MediaMetadata?) = push()
                        override fun onPlaybackStateChanged(state: PlaybackState?) = push()
                        override fun onSessionDestroyed() = push()
                    }
                    c.registerCallback(cb, handler)
                    attached[c] = cb
                }
                push()
            }
            val listener = MediaSessionManager.OnActiveSessionsChangedListener { attach(it) }
            val ok = runCatching {
                sessions.addOnActiveSessionsChangedListener(listener, component, handler)
                attach(sessions.getActiveSessions(component))
            }.isSuccess
            if (!ok) trySend(null)
            awaitClose {
                runCatching { sessions.removeOnActiveSessionsChangedListener(listener) }
                attached.forEach { (c, cb) -> c.unregisterCallback(cb) }
            }
        }.distinctUntilChanged()
    }
}
