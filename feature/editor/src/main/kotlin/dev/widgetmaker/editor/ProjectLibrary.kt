package dev.widgetmaker.editor

import android.net.Uri
import androidx.compose.runtime.staticCompositionLocalOf
import dev.widgetmaker.model.WidgetProject
import kotlinx.coroutines.flow.Flow

data class ProjectSummary(
    val id: String,
    val name: String,
    val updatedAt: Long,
    /** How many placed home-screen widgets show this design. */
    val placed: Int,
    /** False for a ready-made design nobody has changed yet; those stay out of Mine. */
    val edited: Boolean = true,
)

/** All saved designs. The app module provides it, backed by Room plus one JSON file per project. */
interface ProjectLibrary {
    /** Newest first. */
    val projects: Flow<List<ProjectSummary>>

    suspend fun load(id: String): WidgetProject?
    /** Saves [project] as a new design and returns its id. [fromTemplate]: an untouched copy of a ready-made design. */
    suspend fun create(project: WidgetProject, fromTemplate: Boolean = false): String
    suspend fun duplicate(id: String): String?
    suspend fun rename(id: String, name: String)
    suspend fun delete(id: String)

    /** Writes a `.zip` bundle (project.json plus fonts/ and images/). Returns false on failure. */
    suspend fun exportTo(id: String, uri: Uri): Boolean
    /** Reads a `.zip` bundle as a new design. The failure message is plain English for the user. */
    suspend fun importFrom(uri: Uri): Result<String>

    /** Autosave target for the editor. */
    fun storeFor(id: String): ProjectStore
}

val LocalProjectLibrary = staticCompositionLocalOf<ProjectLibrary?> { null }
