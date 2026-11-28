package dev.widgetmaker.app.widget

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.os.Bundle
import dev.widgetmaker.app.MainActivity
import dev.widgetmaker.app.data.NoteBook
import dev.widgetmaker.app.data.ProjectLibraryImpl
import dev.widgetmaker.model.Layer
import dev.widgetmaker.model.allNotes
import dev.widgetmaker.model.updateNotes
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Taps on a note's rows on the home screen. A checklist row ticks; any other row opens the note
 * (or the list to choose one). It draws nothing and closes straight away. An activity rather
 * than a broadcast, because only an activity may open the app from a widget's list.
 */
class NoteTapActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val projectId = intent.getStringExtra(StudioWidgetProvider.EXTRA_PROJECT)
        val layerId = intent.getStringExtra(StudioWidgetProvider.EXTRA_LAYER)
        val line = intent.getIntExtra(StudioWidgetProvider.EXTRA_LINE, -1)
        if (projectId != null && layerId != null) {
            if (intent.getBooleanExtra(EXTRA_OPEN, false)) {
                // Opened while this activity is still showing; Android blocks starts from the background.
                val layer = kotlinx.coroutines.runBlocking {
                    ProjectLibraryImpl.get(applicationContext).load(projectId)?.layers?.allNotes()?.firstOrNull { it.id == layerId }
                }
                if (layer != null) startActivity(openIntent(applicationContext, projectId, layer))
            } else if (line >= 0) {
                tick(applicationContext, projectId, layerId, line)
            }
        }
        finish()
        @Suppress("DEPRECATION") overridePendingTransition(0, 0)
    }

    companion object {
        const val EXTRA_OPEN = "open"
        private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

        /** Opens the note [layer] shows, or the list to choose one when it shows none. */
        fun openIntent(context: Context, projectId: String, layer: Layer.Notes): Intent {
            val noteId = layer.noteId?.takeIf { NoteBook.get(context).get(it) != null }
            return Intent(context, MainActivity::class.java)
                .apply {
                    // The widget's place always comes along, so the note screen can switch notes.
                    putExtra(MainActivity.EXTRA_PICK_PROJECT, projectId).putExtra(MainActivity.EXTRA_PICK_LAYER, layer.id)
                    if (noteId != null) putExtra(MainActivity.EXTRA_NOTE, noteId)
                }
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        }

        /** Ticks line [line] as shown: in the notebook note, or in the design's own text. */
        fun tick(context: Context, projectId: String, layerId: String, line: Int) {
            scope.launch {
                val store = ProjectLibraryImpl.get(context).storeFor(projectId)
                val p = store.load() ?: return@launch
                val layer = p.layers.allNotes().firstOrNull { it.id == layerId } ?: return@launch
                val book = NoteBook.get(context)
                val noteId = layer.noteId
                if (noteId != null && book.get(noteId) != null) book.tick(noteId, line)
                else store.save(p.copy(layers = p.layers.updateNotes(layerId) { it.copy(doc = it.doc.toggleChecked(line)) }))
            }
        }
    }
}
