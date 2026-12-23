package dev.widgetmaker.app

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.lifecycle.lifecycleScope
import dev.widgetmaker.app.data.AssetRepository
import dev.widgetmaker.app.data.NoteBook
import dev.widgetmaker.editor.notes.LocalNoteBook
import dev.widgetmaker.editor.notes.NoteEditScreen
import dev.widgetmaker.editor.notes.NotesListScreen
import kotlinx.coroutines.launch
import dev.widgetmaker.app.data.ProjectLibraryImpl
import dev.widgetmaker.app.providers.DeviceData
import dev.widgetmaker.app.widget.HomeScreenControl
import dev.widgetmaker.editor.EditorScreen
import dev.widgetmaker.editor.EditorViewModel
import dev.widgetmaker.editor.LocalDataSnapshot
import dev.widgetmaker.editor.LocalDataSources
import dev.widgetmaker.editor.LocalHomeScreenHost
import dev.widgetmaker.editor.LocalProjectLibrary
import dev.widgetmaker.editor.LocalRenderer
import dev.widgetmaker.editor.gallery.GalleryScreen
import dev.widgetmaker.editor.theme.StudioTheme
import dev.widgetmaker.model.DataSnapshot
import dev.widgetmaker.render.FileRenderAssets
import dev.widgetmaker.render.WidgetRenderer

/**
 * The gallery of saved designs, the editor for one of them, and the notebook. Widget taps land
 * here with [EXTRA_PROJECT] (edit that design), [EXTRA_NOTE] (open that note) or
 * [EXTRA_PICK_PROJECT] and [EXTRA_PICK_LAYER] (choose the note a widget shows).
 */
class MainActivity : ComponentActivity() {
    private var openProject by mutableStateOf<String?>(null)
    private var openNote by mutableStateOf<String?>(null)
    private var notesOpen by mutableStateOf(false)
    private var pickFor by mutableStateOf<Pair<String, String>?>(null)
    /** Opened by a note tap on the home screen, so leaving the note goes back there. */
    private var fromWidget = false
    /** The design and notes layer of the tapped widget, and the note it shows. */
    private var widgetSlot by mutableStateOf<Pair<String, String>?>(null)
    private var shownNote by mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Force-stopping the app clears its alarms, so opening it sets the water reminder again.
        dev.widgetmaker.app.water.WaterReminders.sync(this)
        enableEdgeToEdge()
        val app = applicationContext
        val library = ProjectLibraryImpl.get(app)
        val device = DeviceData.get(app)
        val notes = NoteBook.get(app)
        openProject = savedInstanceState?.getString(EXTRA_PROJECT) ?: intent?.getStringExtra(EXTRA_PROJECT)
        if (savedInstanceState == null) intent?.let { rememberWidgetBounds(it); readNoteExtras(it) }

        setContent {
            // Same asset-aware renderer as the home-screen widget.
            val renderer = remember { WidgetRenderer(FileRenderAssets(AssetRepository.assetsDir(app)) { dev.widgetmaker.app.providers.phoneImage(it) }) }
            var ready by remember { mutableStateOf(false) }
            LaunchedEffect(Unit) { library.ensureReady(); ready = true }
            // Looks for a newer release on GitHub once when the app opens.
            if (savedInstanceState == null) LaunchedEffect(Unit) { dev.widgetmaker.app.update.AppUpdater.checkAndOffer(app) }
            CompositionLocalProvider(
                LocalRenderer provides renderer,
                LocalDataSources provides device,
                LocalProjectLibrary provides library,
                LocalNoteBook provides notes,
            ) {
                StudioTheme {
                    if (!ready) return@StudioTheme
                    dev.widgetmaker.app.update.UpdateDialog()
                    val noteId = openNote
                    val picking = pickFor
                    val slot = widgetSlot
                    // Keeps the gallery's tab and scroll place while the editor or notes are open.
                    val saved = androidx.compose.runtime.saveable.rememberSaveableStateHolder()
                    when {
                        noteId != null -> NoteEditScreen(
                            notes, noteId,
                            onBack = {
                                openNote = null
                                if (fromWidget && !notesOpen && pickFor == null) finish()
                            },
                            // Opened from a widget: offer to show a different note there.
                            onChangeNote = if (slot != null && !notesOpen && pickFor == null) ({ openNote = null; pickFor = slot }) else null,
                        )
                        notesOpen || picking != null -> NotesListScreen(
                            notes, picking = picking != null,
                            selected = if (picking != null) shownNote else null,
                            onBack = {
                                notesOpen = false; pickFor = null
                                if (fromWidget) finish()
                            },
                            onOpen = { openNote = it },
                            onPick = { id ->
                                val (project, layer) = picking ?: return@NotesListScreen
                                lifecycleScope.launch {
                                    notes.show(project, layer, id)
                                    pickFor = null
                                    if (fromWidget) finish()
                                }
                            },
                            onCreated = { id ->
                                // A new note made while choosing goes straight onto the widget.
                                val (project, layer) = picking ?: return@NotesListScreen
                                shownNote = id
                                lifecycleScope.launch { notes.show(project, layer, id) }
                                pickFor = null
                            },
                        )
                        openProject == null -> {
                            val live = remember { device.stream() }.collectAsState(initial = device.snapshot() as DataSnapshot)
                            // Back once warns; back again within two seconds leaves the app.
                            var lastBack by remember { mutableStateOf(0L) }
                            androidx.activity.compose.BackHandler {
                                val now = System.currentTimeMillis()
                                if (now - lastBack < 2000) finish()
                                else {
                                    lastBack = now
                                    android.widget.Toast.makeText(this@MainActivity, "Press back again to leave", android.widget.Toast.LENGTH_SHORT).show()
                                }
                            }
                            saved.SaveableStateProvider("gallery") {
                                ProvideLiveData(live) {
                                    GalleryScreen(
                                        library, onOpen = { openProject = it },
                                        onPin = { id -> dev.widgetmaker.app.widget.HomeScreenControl(this@MainActivity, id).pinWidget() },
                                        onNotes = { notesOpen = true },
                                    )
                                }
                            }
                        }
                        else -> {
                            val id = openProject ?: return@StudioTheme
                            val vm: EditorViewModel = viewModel(
                                key = "editor-$id",
                                factory = viewModelFactory {
                                    initializer {
                                        EditorViewModel(
                                            store = library.storeFor(id),
                                            assets = AssetRepository(app),
                                            liveData = device.stream(),
                                            initialData = device.snapshot(),
                                        )
                                    }
                                },
                            )
                            val host = remember(id) { HomeScreenControl(app, id) }
                            CompositionLocalProvider(LocalHomeScreenHost provides host) {
                                EditorScreen(vm, onBack = { openProject = null })
                            }
                        }
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        intent.getStringExtra(EXTRA_PROJECT)?.let { openProject = it }
        rememberWidgetBounds(intent)
        readNoteExtras(intent)
    }

    private fun readNoteExtras(intent: Intent) {
        val note = intent.getStringExtra(EXTRA_NOTE)
        val project = intent.getStringExtra(EXTRA_PICK_PROJECT)
        val layer = intent.getStringExtra(EXTRA_PICK_LAYER)
        if (note == null && (project == null || layer == null)) return
        fromWidget = true
        notesOpen = false
        openNote = note
        shownNote = note
        widgetSlot = if (project != null && layer != null) project to layer else null
        pickFor = if (note == null) widgetSlot else null
    }

    /** A tap on a widget tells us where it sits on screen; frosted glass needs that to line up. */
    private fun rememberWidgetBounds(intent: Intent) {
        val id = intent.getIntExtra(EXTRA_WIDGET, -1)
        val bounds = intent.sourceBounds ?: return
        if (id < 0) return
        val app = applicationContext
        if (dev.widgetmaker.app.widget.GlassBackdrop.bounds(app, id) == bounds) return
        dev.widgetmaker.app.widget.GlassBackdrop.saveBounds(app, id, bounds)
        dev.widgetmaker.app.widget.WidgetUpdater.refreshAll(app, force = true)
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putString(EXTRA_PROJECT, openProject)
    }

    companion object {
        const val EXTRA_PROJECT = "project"
        const val EXTRA_WIDGET = "widget"
        const val EXTRA_NOTE = "note"
        const val EXTRA_PICK_PROJECT = "pick_project"
        const val EXTRA_PICK_LAYER = "pick_layer"
    }
}

/**
 * Hands the live data to the screen below as a holder, so a new value each second updates only
 * what shows it, not the whole gallery.
 */
@androidx.compose.runtime.Composable
private fun ProvideLiveData(live: androidx.compose.runtime.State<DataSnapshot>, content: @androidx.compose.runtime.Composable () -> Unit) {
    androidx.compose.runtime.CompositionLocalProvider(dev.widgetmaker.editor.LocalLiveData provides live, content = content)
}
