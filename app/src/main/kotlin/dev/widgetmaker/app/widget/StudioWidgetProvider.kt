package dev.widgetmaker.app.widget

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.os.Bundle
import android.os.SystemClock
import android.view.KeyEvent
import dev.widgetmaker.app.data.ProjectLibraryImpl
import dev.widgetmaker.model.MediaCommand
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Home-screen host. Drawing happens in [WidgetUpdater] and scheduling in [RefreshScheduler].
 * This class reacts to the launcher, and to taps on Toggle and Media actions.
 */
class StudioWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) = async { WidgetUpdater.update(context, ids, force = true) }

    override fun onAppWidgetOptionsChanged(context: Context, manager: AppWidgetManager, id: Int, newOptions: Bundle) =
        async { WidgetUpdater.update(context, intArrayOf(id), force = true) }

    override fun onEnabled(context: Context) = RefreshScheduler.schedule(context)

    override fun onDisabled(context: Context) = RefreshScheduler.cancel(context)

    override fun onDeleted(context: Context, ids: IntArray) {
        ids.forEach { WidgetSettings.clear(context, it); WidgetUpdater.forget(it); FlipMemory(context).forget(it); GlassBackdrop.forget(context, it) }
        async { ids.forEach { ProjectLibraryImpl.get(context).unbind(it) } }
    }

    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            ACTION_TOGGLE -> {
                val key = intent.getStringExtra(EXTRA_KEY) ?: return
                async {
                    val library = ProjectLibraryImpl.get(context)
                    val projectId = intent.getStringExtra(EXTRA_PROJECT) ?: return@async
                    val store = library.storeFor(projectId)
                    val p = store.load() ?: return@async
                    // save() refreshes every widget; the editor picks up the change when it next loads.
                    store.save(p.copy(state = p.state + (key to !(p.state[key] ?: false))))
                }
            }
            ACTION_TIMER -> {
                val command = intent.getStringExtra(EXTRA_KEY)?.let { k -> dev.widgetmaker.model.TimerCommand.entries.firstOrNull { it.name == k } } ?: return
                val projectId = intent.getStringExtra(EXTRA_PROJECT) ?: return
                async {
                    dev.widgetmaker.app.timer.TimerControl.change(context, projectId) { t, now ->
                        when (command) {
                            dev.widgetmaker.model.TimerCommand.Toggle -> t.toggle(now)
                            dev.widgetmaker.model.TimerCommand.Reset -> t.reset()
                            dev.widgetmaker.model.TimerCommand.Setup -> t
                        }
                    }
                }
            }
            ACTION_PINNED -> {
                // "Add to home screen" from the editor: show the design it was added from.
                val id = intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
                val projectId = intent.getStringExtra(EXTRA_PROJECT) ?: return
                if (id == AppWidgetManager.INVALID_APPWIDGET_ID) return
                async {
                    ProjectLibraryImpl.get(context).bind(id, projectId)
                    ProjectLibraryImpl.get(context).clearPin()
                    WidgetUpdater.update(context, intArrayOf(id), force = true)
                    RefreshScheduler.schedule(context)
                }
            }
            ACTION_TORCH -> async { Torch.toggle(context) }
            ACTION_FACT -> async {
                dev.widgetmaker.app.providers.FactSource.next(context)
                WidgetUpdater.update(context, WidgetUpdater.widgetIds(context), force = false)
            }
            ACTION_NOTE_TICK -> {
                val projectId = intent.getStringExtra(EXTRA_PROJECT) ?: return
                val layerId = intent.getStringExtra(EXTRA_LAYER) ?: return
                val line = intent.getIntExtra(EXTRA_LINE, -1).takeIf { it >= 0 } ?: return
                // Older widgets still send ticks here; newer ones go through NoteTapActivity.
                NoteTapActivity.tick(context.applicationContext, projectId, layerId, line)
            }
            ACTION_MEDIA -> {
                val cmd = intent.getStringExtra(EXTRA_KEY)?.let { runCatching { MediaCommand.valueOf(it) }.getOrNull() } ?: return
                sendMediaKey(context, cmd)
            }
            else -> super.onReceive(context, intent)
        }
    }

    /**
     * Media keys go to whichever app is playing. This needs no permission. When the song changes,
     * the media listener (see StudioNotificationListener) triggers the redraw.
     */
    private fun sendMediaKey(context: Context, cmd: MediaCommand) {
        val audio = context.getSystemService(AudioManager::class.java)
        // Volume buttons adjust the music volume and show the system volume bar.
        val volume = when (cmd) {
            MediaCommand.VolumeUp -> AudioManager.ADJUST_RAISE
            MediaCommand.VolumeDown -> AudioManager.ADJUST_LOWER
            MediaCommand.Mute -> AudioManager.ADJUST_TOGGLE_MUTE
            else -> null
        }
        if (volume != null) {
            audio.adjustStreamVolume(AudioManager.STREAM_MUSIC, volume, AudioManager.FLAG_SHOW_UI)
            return
        }
        when (cmd) {
            MediaCommand.RingUp, MediaCommand.RingDown -> {
                runCatching { audio.adjustStreamVolume(AudioManager.STREAM_RING, if (cmd == MediaCommand.RingUp) AudioManager.ADJUST_RAISE else AudioManager.ADJUST_LOWER, AudioManager.FLAG_SHOW_UI) }
                return
            }
            MediaCommand.Back10, MediaCommand.Forward10 -> {
                // Needs the media listener; without it, fall back to the rewind and fast-forward keys.
                if (dev.widgetmaker.app.providers.MediaProvider(context).seekBy(if (cmd == MediaCommand.Back10) -10_000L else 10_000L)) return
            }
            MediaCommand.SoundMode -> {
                // Sound → Vibrate → Silent → Sound. Some phones only allow Silent with Do Not Disturb access; then it goes back to Sound.
                val next = when (audio.ringerMode) {
                    AudioManager.RINGER_MODE_NORMAL -> AudioManager.RINGER_MODE_VIBRATE
                    AudioManager.RINGER_MODE_VIBRATE -> AudioManager.RINGER_MODE_SILENT
                    else -> AudioManager.RINGER_MODE_NORMAL
                }
                runCatching { audio.ringerMode = next }.onFailure { runCatching { audio.ringerMode = AudioManager.RINGER_MODE_NORMAL } }
                return
            }
            else -> Unit
        }
        val code = when (cmd) {
            MediaCommand.Next -> KeyEvent.KEYCODE_MEDIA_NEXT
            MediaCommand.Previous -> KeyEvent.KEYCODE_MEDIA_PREVIOUS
            MediaCommand.Back10 -> KeyEvent.KEYCODE_MEDIA_REWIND
            MediaCommand.Forward10 -> KeyEvent.KEYCODE_MEDIA_FAST_FORWARD
            else -> KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE
        }
        val t = SystemClock.uptimeMillis()
        audio.dispatchMediaKeyEvent(KeyEvent(t, t, KeyEvent.ACTION_DOWN, code, 0))
        audio.dispatchMediaKeyEvent(KeyEvent(t, t, KeyEvent.ACTION_UP, code, 0))
    }

    private fun async(block: suspend () -> Unit) {
        val pending = goAsync()
        scope.launch {
            try { block() } finally { pending.finish() }
        }
    }

    companion object {
        const val ACTION_TOGGLE = "dev.widgetmaker.studio.TOGGLE"
        const val ACTION_MEDIA = "dev.widgetmaker.studio.MEDIA"
        const val ACTION_TIMER = "dev.widgetmaker.studio.TIMER"
        const val EXTRA_KEY = "key"
        const val EXTRA_PROJECT = "project"
        const val ACTION_PINNED = "dev.widgetmaker.studio.PINNED"
        const val ACTION_TORCH = "dev.widgetmaker.studio.TORCH"
        const val ACTION_FACT = "dev.widgetmaker.studio.NEXT_FACT"
        const val ACTION_NOTE_TICK = "dev.widgetmaker.studio.NOTE_TICK"
        const val EXTRA_LAYER = "layer"
        const val EXTRA_LINE = "line"
        private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

        /** Called after every save: redraw now (forced, since the design changed) and re-plan the next tick. */
        fun refreshAll(context: Context) {
            WidgetUpdater.refreshAll(context, force = true)
            RefreshScheduler.schedule(context)
        }
    }
}
