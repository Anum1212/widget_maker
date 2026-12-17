package dev.widgetmaker.app

import android.app.Activity
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import android.media.MediaDescription
import android.media.MediaMetadata
import android.media.session.MediaSession
import android.media.session.PlaybackState
import android.os.Bundle
import android.os.SystemClock

/**
 * Debug builds only. Starts a silent fake media session so the music widgets can be tested
 * without a real player: `adb shell am start -n dev.widgetmaker.studio/dev.widgetmaker.app.TestPlayerActivity
 * --es title "Midnight City" --es artist M83 --el length 244000`. Add `--ez stop true` to end it.
 */
class TestPlayerActivity : Activity() {
    /** A sunset gradient with a sun, so layouts that use the album art have something to show. */
    private fun testArt(): Bitmap {
        val b = Bitmap.createBitmap(300, 300, Bitmap.Config.ARGB_8888)
        val c = Canvas(b)
        c.drawPaint(Paint().apply { shader = LinearGradient(0f, 0f, 0f, 300f, intArrayOf(0xFF2B1B5E.toInt(), 0xFFE0567A.toInt(), 0xFFFFB067.toInt()), null, Shader.TileMode.CLAMP) })
        c.drawCircle(150f, 190f, 60f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFFFE3A0.toInt() })
        c.drawRect(0f, 220f, 300f, 300f, Paint().apply { color = 0xFF1C1238.toInt() })
        return b
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        session?.release()
        session = null
        if (!intent.getBooleanExtra("stop", false)) {
            val s = MediaSession(applicationContext, "test-player")
            val length = intent.getLongExtra("length", 244_000L)
            s.setMetadata(
                MediaMetadata.Builder()
                    .putString(MediaMetadata.METADATA_KEY_TITLE, intent.getStringExtra("title") ?: "Midnight City")
                    .putString(MediaMetadata.METADATA_KEY_ARTIST, intent.getStringExtra("artist") ?: "M83")
                    .putLong(MediaMetadata.METADATA_KEY_DURATION, length)
                    .putBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART, testArt())
                    .build(),
            )
            s.setQueue(listOf("Midnight City", "Reunion", "Wait").mapIndexed { i, t -> MediaSession.QueueItem(MediaDescription.Builder().setTitle(t).build(), i.toLong()) })
            var playing = true
            var pos = intent.getLongExtra("at", 0L)
            fun publish() = s.setPlaybackState(
                PlaybackState.Builder()
                    .setState(if (playing) PlaybackState.STATE_PLAYING else PlaybackState.STATE_PAUSED, pos, if (playing) 1f else 0f, SystemClock.elapsedRealtime())
                    .setActions(PlaybackState.ACTION_PLAY_PAUSE or PlaybackState.ACTION_PLAY or PlaybackState.ACTION_PAUSE or PlaybackState.ACTION_SEEK_TO)
                    .setActiveQueueItemId(0)
                    .build(),
            )
            fun now(): Long = s.controller.playbackState?.let { st ->
                st.position + if (st.state == PlaybackState.STATE_PLAYING) SystemClock.elapsedRealtime() - st.lastPositionUpdateTime else 0
            } ?: 0L
            s.setCallback(object : MediaSession.Callback() {
                override fun onPlay() { pos = now(); playing = true; publish() }
                override fun onPause() { pos = now(); playing = false; publish() }
                override fun onSeekTo(p: Long) { pos = p; publish() }
            })
            publish()
            s.isActive = true
            session = s
        }
        finish()
    }

    companion object {
        private var session: MediaSession? = null
    }
}
