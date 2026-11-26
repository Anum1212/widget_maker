package dev.widgetmaker.app.providers

import android.content.ComponentName
import android.content.Context
import android.graphics.Bitmap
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

/** [positionSec] is where the song is now; [durationSec] is 0 when the player doesn't say. */
/** [artKey] changes whenever the album art does, so screens redraw when a cover arrives late. */
data class MediaInfo(val title: String, val artist: String, val album: String, val playing: Boolean, val positionSec: Long = 0, val durationSec: Long = 0, val artKey: String = "")

/**
 * Exists so the user can grant notification access. Android requires that access before any app
 * may read other apps' media sessions. It never reads notifications.
 *
 * Once access is granted, the system keeps this service connected. While connected it watches
 * media sessions and redraws the home-screen widget when the song or play/pause state changes,
 * so the widget needs no polling for media.
 */
class StudioNotificationListener : NotificationListenerService() {
    private val handler = Handler(Looper.getMainLooper())
    private val attached = mutableMapOf<MediaController, MediaController.Callback>()
    private var sessionsListener: MediaSessionManager.OnActiveSessionsChangedListener? = null
    private val redraw = Runnable { dev.widgetmaker.app.widget.WidgetUpdater.refreshAll(this, force = false) }

    /** While connected, also redraw when Bluetooth, Wi-Fi and other quick-settings states change. */
    private val settingsReceiver = object : android.content.BroadcastReceiver() {
        override fun onReceive(context: Context, intent: android.content.Intent) = scheduleRedraw()
    }
    private var settingsRegistered = false

    /** Collapses bursts (metadata + state + position) into one redraw. */
    private fun scheduleRedraw() {
        handler.removeCallbacks(redraw)
        handler.postDelayed(redraw, 400)
    }

    override fun onListenerConnected() {
        if (!settingsRegistered) {
            val filter = android.content.IntentFilter().apply { DeviceStateProvider.CHANGES.forEach(::addAction) }
            androidx.core.content.ContextCompat.registerReceiver(this, settingsReceiver, filter, androidx.core.content.ContextCompat.RECEIVER_NOT_EXPORTED)
            settingsRegistered = true
        }
        val sessions = getSystemService(MediaSessionManager::class.java)
        val component = ComponentName(this, StudioNotificationListener::class.java)
        fun attach(list: List<MediaController>?) {
            attached.forEach { (c, cb) -> c.unregisterCallback(cb) }
            attached.clear()
            list?.forEach { c ->
                val cb = object : MediaController.Callback() {
                    override fun onMetadataChanged(metadata: MediaMetadata?) = scheduleRedraw()
                    override fun onPlaybackStateChanged(state: PlaybackState?) = scheduleRedraw()
                    override fun onSessionDestroyed() = scheduleRedraw()
                }
                c.registerCallback(cb, handler)
                attached[c] = cb
            }
            scheduleRedraw()
        }
        val l = MediaSessionManager.OnActiveSessionsChangedListener { attach(it) }
        sessionsListener = l
        runCatching {
            sessions.addOnActiveSessionsChangedListener(l, component, handler)
            attach(sessions.getActiveSessions(component))
        }
    }

    override fun onListenerDisconnected() {
        if (settingsRegistered) { runCatching { unregisterReceiver(settingsReceiver) }; settingsRegistered = false }
        sessionsListener?.let { runCatching { getSystemService(MediaSessionManager::class.java).removeOnActiveSessionsChangedListener(it) } }
        sessionsListener = null
        attached.forEach { (c, cb) -> c.unregisterCallback(cb) }
        attached.clear()
        handler.removeCallbacks(redraw)
    }
}

/** Reads the active media session (song, artist, playing or paused). Nothing leaves the device. */
class MediaProvider(private val context: Context) {
    private val component = ComponentName(context, StudioNotificationListener::class.java)
    private val sessions get() = context.getSystemService(MediaSessionManager::class.java)

    fun hasAccess(): Boolean = NotificationManagerCompat.getEnabledListenerPackages(context).contains(context.packageName)

    fun current(): MediaInfo? {
        if (!hasAccess()) return null.also { AlbumArt.update(null) }
        val controllers = runCatching { sessions.getActiveSessions(component) }.getOrNull() ?: return null.also { AlbumArt.update(null) }
        val c = controllers.firstOrNull { it.playbackState?.state == PlaybackState.STATE_PLAYING } ?: controllers.firstOrNull() ?: return null.also { AlbumArt.update(null) }
        val m = c.metadata ?: return null.also { AlbumArt.update(null) }
        val title = m.getString(MediaMetadata.METADATA_KEY_TITLE) ?: m.getString(MediaMetadata.METADATA_KEY_DISPLAY_TITLE) ?: return null.also { AlbumArt.update(null) }
        val artKey = AlbumArt.update(m)
        return MediaInfo(
            title = title,
            artist = m.getString(MediaMetadata.METADATA_KEY_ARTIST) ?: m.getString(MediaMetadata.METADATA_KEY_ALBUM_ARTIST) ?: "",
            album = m.getString(MediaMetadata.METADATA_KEY_ALBUM) ?: "",
            playing = c.playbackState?.state == PlaybackState.STATE_PLAYING,
            artKey = artKey,
            durationSec = (m.getLong(MediaMetadata.METADATA_KEY_DURATION) / 1000L).coerceAtLeast(0L),
            positionSec = c.playbackState?.let { s ->
                // The reported position is from the last update; add the time since then while playing.
                val since = if (s.state == PlaybackState.STATE_PLAYING) (android.os.SystemClock.elapsedRealtime() - s.lastPositionUpdateTime) * s.playbackSpeed else 0f
                ((s.position + since.toLong()) / 1000L).coerceAtLeast(0L)
            } ?: 0L,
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

/**
 * The cover of the song that's playing, shrunk to at most [MAX] pixels so redraws stay cheap.
 * [MediaProvider.current] keeps it up to date; renderers read [current]. It never leaves the device.
 */
object AlbumArt {
    private const val MAX = 512
    @Volatile var current: Bitmap? = null
        private set
    /** Changes when the cover does. Blank when there's no cover. */
    @Volatile var key: String = ""
        private set

    /** Updates the cover from [m] (null when nothing plays) and returns its key. */
    @Synchronized fun update(m: MediaMetadata?): String {
        val src = m?.let {
            it.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART) ?: it.getBitmap(MediaMetadata.METADATA_KEY_ART) ?: it.getBitmap(MediaMetadata.METADATA_KEY_DISPLAY_ICON)
        }
        if (src == null) { current = null; key = ""; return "" }
        // Metadata arrives as a fresh copy on every read, so compare by song plus a few pixels.
        val newKey = listOf(
            m.getString(MediaMetadata.METADATA_KEY_TITLE), m.getString(MediaMetadata.METADATA_KEY_ALBUM),
            src.width, src.height, runCatching { src.getPixel(src.width / 2, src.height / 2) xor src.getPixel(src.width / 4, src.height / 3) }.getOrDefault(0),
        ).joinToString("|")
        if (newKey != key) {
            val s = minOf(1f, MAX.toFloat() / maxOf(src.width, src.height))
            // Software copy: the widget draws into a software canvas, which can't read hardware bitmaps.
            val soft = if (src.config == Bitmap.Config.HARDWARE) src.copy(Bitmap.Config.ARGB_8888, false) else src
            current = if (s < 1f) Bitmap.createScaledBitmap(soft, (soft.width * s).toInt().coerceAtLeast(1), (soft.height * s).toInt().coerceAtLeast(1), true) else soft
            key = newKey
        }
        return key
    }
}

/** Pictures from the phone for image layers, given to every [dev.widgetmaker.render.FileRenderAssets]. */
fun phoneImage(kind: dev.widgetmaker.model.LiveImage): Bitmap? = when (kind) {
    dev.widgetmaker.model.LiveImage.AlbumArt -> AlbumArt.current
}
