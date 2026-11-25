package dev.widgetmaker.app.widget

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.os.Bundle
import android.os.SystemClock
import android.view.KeyEvent
import dev.widgetmaker.app.data.ProjectRepository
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
        ids.forEach { WidgetSettings.clear(context, it); WidgetUpdater.forget(it) }
    }

    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            ACTION_TOGGLE -> {
                val key = intent.getStringExtra(EXTRA_KEY) ?: return
                async {
                    val repo = ProjectRepository(context)
                    val p = repo.load() ?: return@async
                    // save() refreshes every widget; the editor picks up the change when it next loads.
                    repo.save(p.copy(state = p.state + (key to !(p.state[key] ?: false))))
                }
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
        val code = when (cmd) {
            MediaCommand.PlayPause -> KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE
            MediaCommand.Next -> KeyEvent.KEYCODE_MEDIA_NEXT
            MediaCommand.Previous -> KeyEvent.KEYCODE_MEDIA_PREVIOUS
        }
        val audio = context.getSystemService(AudioManager::class.java)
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
        const val EXTRA_KEY = "key"
        private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

        /** Called after every save: redraw now (forced, since the design changed) and re-plan the next tick. */
        fun refreshAll(context: Context) {
            WidgetUpdater.refreshAll(context, force = true)
            RefreshScheduler.schedule(context)
        }
    }
}
