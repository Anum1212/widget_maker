package dev.widgetmaker.app.data

import android.content.Context
import android.graphics.BitmapFactory
import android.graphics.Typeface
import android.net.Uri
import android.util.Log
import dev.widgetmaker.app.widget.StudioWidgetProvider
import dev.widgetmaker.editor.ProjectLibrary
import dev.widgetmaker.editor.ProjectStore
import dev.widgetmaker.editor.ProjectSummary
import dev.widgetmaker.model.Asset
import dev.widgetmaker.model.AssetKind
import dev.widgetmaker.model.Bundle
import dev.widgetmaker.model.Templates
import dev.widgetmaker.model.NoSteps
import dev.widgetmaker.model.WidgetProject
import dev.widgetmaker.model.newId
import dev.widgetmaker.model.serialization.WidgetJson
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.InputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/**
 * Every saved design. Each one is `projects/<id>/project.json`, indexed in Room. Imported fonts and
 * images live in one shared pool (`projects/assets/<assetId>.<ext>`). Ids are unique, so designs
 * never clash, and unused files are cleaned up on start.
 */
class ProjectLibraryImpl private constructor(private val context: Context) : ProjectLibrary {
    private val dao = AppDatabase.get(context).projects()
    private val root = File(context.filesDir, "projects").apply { mkdirs() }
    private val assetsDir = AssetRepository.assetsDir(context)
    private val prefs = context.getSharedPreferences("library", Context.MODE_PRIVATE)
    private val ready = Mutex()
    @Volatile private var isReady = false

    private fun fileFor(id: String) = File(File(root, id), "project.json")

    // ---- Startup ------------------------------------------------------------------------------

    /**
     * One-time setup: moves the single Milestone 1–4 project into the library, creates a starter
     * design on a fresh install, and cleans up unused asset files.
     */
    suspend fun ensureReady() {
        if (isReady) return
        ready.withLock {
            if (isReady) return
            withContext(Dispatchers.IO) {
                val legacy = File(root, "current.json")
                if (legacy.exists()) {
                    runCatching { WidgetJson.decode(legacy.readText()) }.getOrNull()?.let { p ->
                        writeFile(p)
                        val now = System.currentTimeMillis()
                        dao.upsert(ProjectRow(p.id, p.name, now, now))
                        prefs.edit().putString(KEY_DEFAULT, p.id).apply()
                    }
                    legacy.delete()
                }
                if (dao.allProjects().isEmpty()) {
                    // A fresh install starts with the built-in designs; the first is the default.
                    val now = System.currentTimeMillis()
                    val built = Templates.preinstalled()
                    built.forEachIndexed { i, p ->
                        writeFile(p)
                        dao.upsert(ProjectRow(p.id, p.name, now - i, now - i))
                    }
                    prefs.edit().putString(KEY_DEFAULT, built.first().id).apply()
                    built.forEach(::markPristine)
                }
                if (!prefs.getBoolean(KEY_NO_STEPS, false)) {
                    // Once: saved designs that still show steps show daylight instead (see NoSteps).
                    for (row in dao.allProjects()) {
                        val p = loadFile(row.id) ?: continue
                        val fixed = NoSteps.fix(p)
                        if (fixed === p) continue
                        writeFile(fixed)
                        if (pristine.contains(PRISTINE + p.id)) markPristine(fixed)
                    }
                    prefs.edit().putBoolean(KEY_NO_STEPS, true).apply()
                }
                if (!prefs.getBoolean(KEY_PRISTINE_CHECKED, false)) {
                    findPristine()
                    prefs.edit().putBoolean(KEY_PRISTINE_CHECKED, true).apply()
                }
                collectUnusedAssets()
            }
            isReady = true
        }
    }

    /** Deletes asset files no design references. Files younger than an hour are kept, in case an edit isn't saved yet. */
    private suspend fun collectUnusedAssets() {
        val used = dao.allProjects().mapNotNull { loadFile(it.id) }.flatMap { Bundle.referencedAssets(it) + it.assets.map { a -> a.id } }.toSet()
        val cutoff = System.currentTimeMillis() - 3600_000L
        assetsDir.listFiles()?.forEach { f ->
            if (f.nameWithoutExtension !in used && f.lastModified() < cutoff) f.delete()
        }
    }

    // ---- Reads ---------------------------------------------------------------------------------

    override val projects: Flow<List<ProjectSummary>> =
        combine(dao.observeProjects(), dao.observeBindings()) { rows, bindings ->
            val placed = dev.widgetmaker.app.widget.WidgetUpdater.widgetIds(context).toSet()
            val default = defaultId(rows)
            rows.map { r ->
                // Unbound widgets show the default design.
                val count = placed.count { w -> (bindings.firstOrNull { it.widgetId == w }?.projectId ?: default) == r.id }
                ProjectSummary(r.id, r.name, r.updatedAt, count, edited = !pristine.contains(PRISTINE + r.id))
            }
        }

    private fun loadFile(id: String): WidgetProject? {
        val f = fileFor(id)
        if (!f.exists()) return null
        return runCatching { WidgetJson.decode(f.readText()) }
            .onFailure { Log.w(TAG, "Could not read project $id", it) }
            .getOrNull()
    }

    override suspend fun load(id: String): WidgetProject? = withContext(Dispatchers.IO) { ensureReady(); loadFile(id) }

    private fun defaultId(rows: List<ProjectRow>): String? =
        prefs.getString(KEY_DEFAULT, null)?.takeIf { id -> rows.any { it.id == id } } ?: rows.minByOrNull { it.createdAt }?.id

    /** The design a placed widget shows: its binding, else the default design. */
    /** The project id a placed widget shows, without reading the design. */
    suspend fun projectIdForWidget(widgetId: Int): String? = withContext(Dispatchers.IO) {
        ensureReady()
        dao.binding(widgetId)?.projectId ?: claimPin(widgetId) ?: defaultId(dao.allProjects())
    }

    /**
     * Saves a running timer. Its state is not a design change, so it skips the redraw of every widget
     * that a save does; the caller redraws only the widgets that show it.
     */
    suspend fun saveTimer(p: WidgetProject) = withContext(Dispatchers.IO) { ensureReady(); writeFile(p) }

    suspend fun projectForWidget(widgetId: Int): WidgetProject? = withContext(Dispatchers.IO) {
        ensureReady()
        (dao.binding(widgetId)?.projectId ?: claimPin(widgetId))?.let(::loadFile) ?: defaultId(dao.allProjects())?.let(::loadFile)
    }

    // ---- Adding a widget from the app ----------------------------------------------------------

    /**
     * Remembers that [projectId] is being added to the home screen. Some launchers (Samsung's among
     * them) open the design picker or draw the widget before telling us which widget it became, so
     * the first new widget to appear in the next few minutes is taken to be this one.
     */
    fun expectPin(projectId: String, existing: IntArray) {
        prefs.edit().putString(KEY_PIN, projectId).putLong(KEY_PIN_AT, System.currentTimeMillis())
            .putString(KEY_PIN_KNOWN, existing.joinToString(",")).apply()
    }

    fun clearPin() = prefs.edit().remove(KEY_PIN).apply()

    /** Binds [widgetId] to the design being added, when it is that new widget. */
    suspend fun claimPin(widgetId: Int): String? {
        val projectId = prefs.getString(KEY_PIN, null) ?: return null
        if (System.currentTimeMillis() - prefs.getLong(KEY_PIN_AT, 0) > 5 * 60_000L) { clearPin(); return null }
        val known = prefs.getString(KEY_PIN_KNOWN, "").orEmpty().split(",").mapNotNull { it.toIntOrNull() }
        if (widgetId in known || dao.binding(widgetId) != null) return null
        clearPin()
        bind(widgetId, projectId)
        return projectId
    }

    suspend fun bind(widgetId: Int, projectId: String) = dao.bind(WidgetBinding(widgetId, projectId))
    suspend fun unbind(widgetId: Int) = dao.unbind(widgetId)
    suspend fun boundProjectId(widgetId: Int): String? = dao.binding(widgetId)?.projectId ?: claimPin(widgetId) ?: defaultId(dao.allProjects())

    /** Every design shown on the home screen right now (for refresh planning). */
    suspend fun placedProjects(): List<WidgetProject> {
        val ids = dev.widgetmaker.app.widget.WidgetUpdater.widgetIds(context)
        return ids.toList().mapNotNull { projectForWidget(it) }.distinctBy { it.id }
    }

    suspend fun summaries(): List<ProjectSummary> = withContext(Dispatchers.IO) {
        ensureReady()
        dao.allProjects().map { ProjectSummary(it.id, it.name, it.updatedAt, 0) }
    }

    // ---- Writes --------------------------------------------------------------------------------

    private fun writeFile(p: WidgetProject) {
        val dir = File(root, p.id).apply { mkdirs() }
        val tmp = File(dir, "project.json.tmp")
        tmp.writeText(WidgetJson.encode(p))
        val target = File(dir, "project.json")
        if (!tmp.renameTo(target)) { target.delete(); tmp.renameTo(target) }
    }

    // ---- Untouched ready-made designs -----------------------------------------------------------

    /** Ready-made designs nobody has changed, by id, with the look they had when made. */
    private val pristine = context.getSharedPreferences("pristine", Context.MODE_PRIVATE)

    /** The design with every layer id blanked, so two copies of one template compare equal. */
    // Running a timer is using the design, not changing it.
    private fun look(p: WidgetProject) = WidgetJson.encode(p.copy(id = "", timer = p.timer?.let { dev.widgetmaker.model.TimerRun() })).replace(Regex("\"id\":\\s*\"[^\"]*\""), "").hashCode().toString()

    private fun markPristine(p: WidgetProject) = pristine.edit().putString(PRISTINE + p.id, look(p)).apply()

    /** Once, for designs saved before this was tracked: a copy that still matches its template is untouched. */
    private suspend fun findPristine() {
        val byTitle = (Templates.gallery.map { it.title to it.build } + Templates.preinstalled().map { p -> p.name to { p } }).groupBy({ it.first }, { it.second })
        for (row in dao.allProjects()) {
            val p = loadFile(row.id) ?: continue
            val title = p.name.replace(Regex(" \\d+$"), "")
            val candidates = byTitle[title].orEmpty() + byTitle[p.name].orEmpty()
            if (candidates.any { look(it().copy(id = p.id, name = p.name)) == look(p) }) markPristine(p)
        }
    }

    private suspend fun save(p: WidgetProject) {
        withContext(Dispatchers.IO) {
            writeFile(p)
            // The first real change makes it the user's own design for good.
            val was = pristine.getString(PRISTINE + p.id, null)
            if (was != null && was != look(p)) pristine.edit().remove(PRISTINE + p.id).commit()
            val now = System.currentTimeMillis()
            val existing = dao.project(p.id)
            dao.upsert(ProjectRow(p.id, p.name, existing?.createdAt ?: now, now))
        }
        StudioWidgetProvider.refreshAll(context)
    }

    override suspend fun create(project: WidgetProject, fromTemplate: Boolean): String {
        ensureReady()
        val names = dao.allProjects().map { it.name }.toSet()
        var name = project.name
        var n = 2
        while (name in names) name = "${project.name} ${n++}"
        val p = project.copy(name = name)
        if (fromTemplate) withContext(Dispatchers.IO) { pristine.edit().putString(PRISTINE + p.id, look(p)).commit() }
        save(p)
        return p.id
    }

    override suspend fun duplicate(id: String): String? {
        val p = load(id) ?: return null
        return create(p.copy(id = newId(), name = "${p.name} copy"))
    }

    override suspend fun rename(id: String, name: String) {
        val p = load(id) ?: return
        save(p.copy(name = name.trim().ifBlank { p.name }))
    }

    override suspend fun delete(id: String) {
        withContext(Dispatchers.IO) {
            dao.delete(id)
            File(root, id).deleteRecursively()
            dao.allBindings().filter { it.projectId == id }.forEach { dao.unbind(it.widgetId) }
            if (prefs.getString(KEY_DEFAULT, null) == id) prefs.edit().remove(KEY_DEFAULT).apply()
        }
        StudioWidgetProvider.refreshAll(context)
    }

    override fun storeFor(id: String): ProjectStore = object : ProjectStore {
        override suspend fun load(): WidgetProject? = this@ProjectLibraryImpl.load(id)
        override suspend fun save(project: WidgetProject) = this@ProjectLibraryImpl.save(project)
    }

    // ---- .zip bundles --------------------------------------------------------------------------

    override suspend fun exportTo(id: String, uri: Uri): Boolean = withContext(Dispatchers.IO) {
        val p = Bundle.pruneAssets(load(id) ?: return@withContext false)
        runCatching {
            context.contentResolver.openOutputStream(uri)?.use { out ->
                ZipOutputStream(out).use { z ->
                    z.putNextEntry(ZipEntry(Bundle.PROJECT_ENTRY))
                    z.write(WidgetJson.encode(p).toByteArray())
                    z.closeEntry()
                    for (a in p.assets) {
                        val f = assetsDir.listFiles()?.firstOrNull { it.nameWithoutExtension == a.id } ?: continue
                        z.putNextEntry(ZipEntry(bundlePath(a, f)))
                        f.inputStream().use { it.copyTo(z) }
                        z.closeEntry()
                    }
                }
            } != null
        }.onFailure { Log.w(TAG, "Export failed", it) }.getOrDefault(false)
    }

    private fun bundlePath(a: Asset, f: File) = (if (a.kind == AssetKind.Font) "fonts/" else "images/") + f.name

    override suspend fun importFrom(uri: Uri): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            var json: String? = null
            val files = mutableMapOf<String, ByteArray>()
            var total = 0L
            var count = 0
            val input = context.contentResolver.openInputStream(uri) ?: throw ImportError("Couldn't open that file.")
            ZipInputStream(input).use { z ->
                while (true) {
                    val e = z.nextEntry ?: break
                    if (++count > Bundle.MAX_ENTRIES) throw ImportError("This bundle has too many files.")
                    if (e.isDirectory || !Bundle.isAllowedEntry(e.name)) continue
                    val limit = if (e.name == Bundle.PROJECT_ENTRY) Bundle.MAX_PROJECT_BYTES else Bundle.MAX_TOTAL_BYTES - total
                    val bytes = readLimited(z, limit) ?: throw ImportError("This bundle is too large.")
                    total += bytes.size
                    if (e.name == Bundle.PROJECT_ENTRY) json = bytes.decodeToString() else files[e.name] = bytes
                }
            }
            val original = runCatching { WidgetJson.decode(json ?: throw ImportError("This isn't a Widget Studio bundle (no project.json).")) }
                .getOrElse { if (it is ImportError) throw it else throw ImportError("The design inside this bundle couldn't be read.") }

            // Fresh asset ids, so imported files can never overwrite existing ones.
            val ids = original.assets.associate { it.id to newId() }
            val kept = mutableSetOf<String>()
            for (a in original.assets) {
                val bytes = files.entries.firstOrNull { (path, _) -> path.substringAfter('/').substringBeforeLast('.') == a.id }?.value
                    ?: files[a.path] ?: continue
                val ext = a.path.substringAfterLast('.', if (a.kind == AssetKind.Font) "ttf" else "png").lowercase().take(5)
                val f = File(assetsDir, "${ids.getValue(a.id)}.$ext")
                f.writeBytes(bytes)
                if (isValidAsset(a.kind, f)) kept += a.id else f.delete()
            }
            val remapped = Bundle.remapAssets(original.copy(assets = original.assets.filter { it.id in kept }), ids)
            create(remapped.copy(id = newId(), schemaVersion = WidgetProject.CURRENT_SCHEMA))
        }.recoverCatching { e -> throw if (e is ImportError) e else ImportError("Couldn't import that file.") }
    }

    private fun isValidAsset(kind: AssetKind, f: File): Boolean = when (kind) {
        AssetKind.Font -> runCatching { Typeface.Builder(f).build() }.getOrNull() != null
        AssetKind.Image -> BitmapFactory.Options().apply { inJustDecodeBounds = true }.also { BitmapFactory.decodeFile(f.path, it) }.outWidth > 0
    }

    /** Reads at most [limit] bytes; returns null if there were more (protects against zip bombs). */
    private fun readLimited(input: InputStream, limit: Long): ByteArray? {
        val out = ByteArrayOutputStream()
        val buf = ByteArray(16 * 1024)
        var read = 0L
        while (true) {
            val n = input.read(buf)
            if (n < 0) break
            read += n
            if (read > limit) return null
            out.write(buf, 0, n)
        }
        return out.toByteArray()
    }

    class ImportError(message: String) : Exception(message)

    companion object {
        private const val TAG = "ProjectLibrary"
        private const val KEY_DEFAULT = "default_project"
        private const val KEY_PRISTINE_CHECKED = "pristine_checked"
        private const val KEY_NO_STEPS = "no_steps"
        private const val PRISTINE = "p_"
        private const val KEY_PIN = "pin_project"
        private const val KEY_PIN_AT = "pin_at"
        private const val KEY_PIN_KNOWN = "pin_known"
        @Volatile private var instance: ProjectLibraryImpl? = null
        fun get(context: Context): ProjectLibraryImpl = instance ?: synchronized(this) {
            instance ?: ProjectLibraryImpl(context.applicationContext).also { instance = it }
        }
    }
}
