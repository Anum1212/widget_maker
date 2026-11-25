package dev.widgetmaker.app.data

import android.content.Context
import android.util.Log
import dev.widgetmaker.app.widget.StudioWidgetProvider
import dev.widgetmaker.editor.ProjectStore
import dev.widgetmaker.model.WidgetProject
import dev.widgetmaker.model.serialization.WidgetJson
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Milestone 1 storage: a single project kept as JSON in app-private storage.
 * Milestone 5 replaces this with a Room index of many projects plus .zip import/export.
 */
class ProjectRepository(private val context: Context) : ProjectStore {
    private val dir = File(context.filesDir, "projects").apply { mkdirs() }
    private val current = File(dir, "current.json")

    override suspend fun load(): WidgetProject? = withContext(Dispatchers.IO) { loadBlocking(context) }

    override suspend fun save(project: WidgetProject) {
        withContext(Dispatchers.IO) {
            val tmp = File(dir, "current.json.tmp")
            tmp.writeText(WidgetJson.encode(project))
            if (!tmp.renameTo(current)) { current.delete(); tmp.renameTo(current) }
        }
        StudioWidgetProvider.refreshAll(context)
    }

    companion object {
        fun loadBlocking(context: Context): WidgetProject? {
            val f = File(File(context.filesDir, "projects"), "current.json")
            if (!f.exists()) return null
            return runCatching { WidgetJson.decode(f.readText()) }
                .onFailure { Log.w("ProjectRepository", "Could not read project", it) }
                .getOrNull()
        }
    }
}
