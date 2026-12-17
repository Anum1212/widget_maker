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
import kotlinx.coroutines.launch

/**
 * [positionMs] is where the song is now; [durationMs] is 0 when the player doesn't say.
 * [artKey] changes whenever the album art does, so screens redraw when a cover arrives late.
 * [app] is the playing app's name and [upNext] the next queue item, blank when the app shares none.
 * [lyricsVersion] changes when lyrics for a song arrive, so screens redraw.
 */
data class MediaInfo(
    val title: String, val artist: String, val album: String, val playing: Boolean,
    val positionMs: Long = 0, val durationMs: Long = 0, val artKey: String = "",
    val app: String = "", val packageName: String = "", val upNext: String = "", val lyricsVersion: Int = 0,
) {
    val positionSec get() = positionMs / 1000L
    val durationSec get() = durationMs / 1000L
}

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

    /**
     * While a song plays and the screen is on, redraws every second so the time, progress bar
     * and lyric move. Stops as soon as the song pauses or the screen turns off. Only designs that
     * show those fields redraw (see WidgetUpdater.refreshTicking), and unchanged frames are skipped.
     */
    private val tick = object : Runnable {
        override fun run() {
            handler.removeCallbacks(this)
            if (!shouldTick()) return
            dev.widgetmaker.app.widget.WidgetUpdater.refreshTicking(this@StudioNotificationListener)
            handler.postDelayed(this, 1000)
        }
    }

    private fun shouldTick(): Boolean =
        getSystemService(android.os.PowerManager::class.java).isInteractive &&
            MediaProvider(this).controller()?.let(MediaProvider::isPlaying) == true

    private val screenReceiver = object : android.content.BroadcastReceiver() {
        override fun onReceive(context: Context, intent: android.content.Intent) {
            if (intent.action == android.content.Intent.ACTION_SCREEN_ON) handler.post(tick) else handler.removeCallbacks(tick)
        }
    }

    /** Collapses bursts (metadata + state + position) into one redraw. */
    private fun scheduleRedraw() {
        handler.removeCallbacks(redraw)
        handler.postDelayed(redraw, 400)
        handler.post(tick)
    }

    override fun onListenerConnected() {
        if (!settingsRegistered) {
            Lyrics.onLoaded = { dev.widgetmaker.app.widget.WidgetUpdater.refreshAll(applicationContext, force = false) }
            registerReceiver(screenReceiver, android.content.IntentFilter().apply { addAction(android.content.Intent.ACTION_SCREEN_ON); addAction(android.content.Intent.ACTION_SCREEN_OFF) })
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
        if (settingsRegistered) { runCatching { unregisterReceiver(settingsReceiver) }; runCatching { unregisterReceiver(screenReceiver) }; settingsRegistered = false }
        sessionsListener?.let { runCatching { getSystemService(MediaSessionManager::class.java).removeOnActiveSessionsChangedListener(it) } }
        sessionsListener = null
        attached.forEach { (c, cb) -> c.unregisterCallback(cb) }
        attached.clear()
        handler.removeCallbacks(redraw)
        handler.removeCallbacks(tick)
    }
}

/** Reads the active media session (song, artist, playing or paused). Nothing leaves the device. */
class MediaProvider(private val context: Context) {
    private val component = ComponentName(context, StudioNotificationListener::class.java)
    private val sessions get() = context.getSystemService(MediaSessionManager::class.java)

    fun hasAccess(): Boolean = NotificationManagerCompat.getEnabledListenerPackages(context).contains(context.packageName)

    fun current(): MediaInfo? {
        val c = controller() ?: return null.also { AlbumArt.update(null) }
        val m = c.metadata ?: return null.also { AlbumArt.update(null) }
        val title = m.getString(MediaMetadata.METADATA_KEY_TITLE) ?: m.getString(MediaMetadata.METADATA_KEY_DISPLAY_TITLE) ?: return null.also { AlbumArt.update(null) }
        val artKey = AlbumArt.update(m)
        val pkg = c.packageName
        return MediaInfo(
            title = title,
            artist = m.getString(MediaMetadata.METADATA_KEY_ARTIST) ?: m.getString(MediaMetadata.METADATA_KEY_ALBUM_ARTIST) ?: "",
            album = m.getString(MediaMetadata.METADATA_KEY_ALBUM) ?: "",
            playing = isPlaying(c),
            artKey = artKey,
            durationMs = m.getLong(MediaMetadata.METADATA_KEY_DURATION).coerceAtLeast(0L),
            positionMs = livePosition(c),
            app = appName(pkg),
            packageName = pkg,
            upNext = upNext(c),
            lyricsVersion = Lyrics.version.value,
        )
    }

    /**
     * The session the widget follows. One that's playing wins straight away. When none is,
     * YouTube comes first, then YouTube Music, then whichever the system ranks highest.
     */
    fun controller(): MediaController? {
        if (!hasAccess()) return null
        val list = runCatching { sessions.getActiveSessions(component) }.getOrNull().orEmpty()
        return list.firstOrNull(::isPlaying)
            ?: list.firstOrNull { it.packageName == YOUTUBE }
            ?: list.firstOrNull { it.packageName == YOUTUBE_MUSIC }
            ?: list.firstOrNull()
    }

    /** Moves the playing song by [deltaMs]. False when nothing is playing or access is missing. */
    fun seekBy(deltaMs: Long): Boolean {
        val c = controller() ?: return false
        val end = c.metadata?.getLong(MediaMetadata.METADATA_KEY_DURATION)?.takeIf { it > 0 } ?: Long.MAX_VALUE
        c.transportControls.seekTo((livePosition(c) + deltaMs).coerceIn(0L, end))
        return true
    }

    private fun appName(pkg: String): String = names.getOrPut(pkg) {
        runCatching { context.packageManager.getApplicationLabel(context.packageManager.getApplicationInfo(pkg, 0)).toString() }.getOrDefault("")
    }

    /** The queue item after the one playing, when the app shares its queue. */
    private fun upNext(c: MediaController): String {
        val queue = runCatching { c.queue }.getOrNull().orEmpty()
        if (queue.isEmpty()) return ""
        val active = c.playbackState?.activeQueueItemId ?: return ""
        val i = queue.indexOfFirst { it.queueId == active }
        return queue.getOrNull(i + 1)?.takeIf { i >= 0 }?.description?.title?.toString().orEmpty()
    }

    companion object {
        const val YOUTUBE = "com.google.android.youtube"
        const val YOUTUBE_MUSIC = "com.google.android.apps.youtube.music"
        private val names = java.util.concurrent.ConcurrentHashMap<String, String>()

        fun isPlaying(c: MediaController): Boolean = c.playbackState?.state.let { it == PlaybackState.STATE_PLAYING || it == PlaybackState.STATE_BUFFERING }

        /** The reported position is from the last update; while playing, add the time since then at the playback speed. */
        fun livePosition(c: MediaController): Long {
            val s = c.playbackState ?: return 0L
            val since = if (s.state == PlaybackState.STATE_PLAYING) (android.os.SystemClock.elapsedRealtime() - s.lastPositionUpdateTime) * s.playbackSpeed else 0f
            val end = c.metadata?.getLong(MediaMetadata.METADATA_KEY_DURATION)?.takeIf { it > 0 } ?: Long.MAX_VALUE
            return (s.position + since.toLong()).coerceIn(0L, end)
        }
    }

    /** Emits when the song or playback state changes. */
    fun flow(): Flow<MediaInfo?> {
        if (!hasAccess()) return flowOf(null)
        return callbackFlow {
            val handler = Handler(Looper.getMainLooper())
            val attached = mutableMapOf<MediaController, MediaController.Callback>()
            fun push() { trySend(current()) }
            // While a song plays, the time and lyric move every second.
            launch { while (true) { kotlinx.coroutines.delay(1000); if (controller()?.let(::isPlaying) == true) push() } }
            launch { Lyrics.version.collect { push() } }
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
