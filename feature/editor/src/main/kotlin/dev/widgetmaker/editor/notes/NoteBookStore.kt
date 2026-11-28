package dev.widgetmaker.editor.notes

import androidx.compose.runtime.staticCompositionLocalOf
import dev.widgetmaker.model.Note
import kotlinx.coroutines.flow.StateFlow

/** The app's own notes. The app module provides it; saving redraws widgets that show a note. */
interface NoteBookStore {
    /** Newest first. */
    val notes: StateFlow<List<Note>>

    fun get(id: String): Note?
    fun save(note: Note)
    fun delete(id: String)

    /** Shows note [noteId] (or none) on notes layer [layerId] of design [projectId]. */
    suspend fun show(projectId: String, layerId: String, noteId: String?)
}

val LocalNoteBook = staticCompositionLocalOf<NoteBookStore?> { null }
