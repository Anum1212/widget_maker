package dev.widgetmaker.app.data

import android.content.Context
import android.util.Log
import dev.widgetmaker.app.widget.StudioWidgetProvider
import dev.widgetmaker.editor.notes.NoteBookStore
import dev.widgetmaker.model.Note
import dev.widgetmaker.model.serialization.WidgetJson
import dev.widgetmaker.model.updateNotes
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.serialization.builtins.ListSerializer
import java.io.File

/**
 * The app's notes, kept in one small JSON file and in memory. Writes happen in the background,
 * and widgets redraw shortly after typing stops.
 */
class NoteBook private constructor(private val context: Context) : NoteBookStore {
    private val file = File(context.filesDir, "notes.json")
    private val serializer = ListSerializer(Note.serializer())
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val state = MutableStateFlow(read())
    private var pending: Job? = null

    override val notes: StateFlow<List<Note>> = state.asStateFlow()

    override fun get(id: String): Note? = state.value.firstOrNull { it.id == id }

    override fun save(note: Note) {
        val stamped = note.copy(updatedAt = System.currentTimeMillis())
        state.value = (listOf(stamped) + state.value.filter { it.id != note.id })
        persist()
    }

    override fun delete(id: String) {
        state.value = state.value.filter { it.id != id }
        persist()
    }

    /** Ticks a checklist line from the home screen. */
    fun tick(id: String, shownLine: Int) {
        val n = get(id) ?: return
        state.value = state.value.map { if (it.id == id) n.tick(shownLine) else it }
        persist(now = true)
    }

    override suspend fun show(projectId: String, layerId: String, noteId: String?) {
        val store = ProjectLibraryImpl.get(context).storeFor(projectId)
        val p = store.load() ?: return
        store.save(p.copy(layers = p.layers.updateNotes(layerId) { it.copy(noteId = noteId) }))
    }

    private fun read(): List<Note> = runCatching {
        if (file.exists()) WidgetJson.format.decodeFromString(serializer, file.readText()) else emptyList()
    }.onFailure { Log.w("NoteBook", "Could not read notes", it) }.getOrDefault(emptyList())

    private fun persist(now: Boolean = false) {
        val snapshot = state.value
        pending?.cancel()
        pending = scope.launch {
            if (!now) delay(500)
            val tmp = File(file.parentFile, "notes.json.tmp")
            tmp.writeText(WidgetJson.format.encodeToString(serializer, snapshot))
            if (!tmp.renameTo(file)) { file.delete(); tmp.renameTo(file) }
            StudioWidgetProvider.refreshAll(context)
        }
    }

    companion object {
        @Volatile private var instance: NoteBook? = null
        fun get(context: Context): NoteBook = instance ?: synchronized(this) {
            instance ?: NoteBook(context.applicationContext).also { instance = it }
        }
    }
}
