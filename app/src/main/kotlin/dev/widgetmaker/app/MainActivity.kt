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
import dev.widgetmaker.app.data.AssetRepository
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
 * Two screens: the gallery of saved designs, and the editor for one of them. A widget tap that
 * opens the editor passes [EXTRA_PROJECT], so it goes straight to that design.
 */
class MainActivity : ComponentActivity() {
    private var openProject by mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val app = applicationContext
        val library = ProjectLibraryImpl.get(app)
        val device = DeviceData.get(app)
        openProject = savedInstanceState?.getString(EXTRA_PROJECT) ?: intent?.getStringExtra(EXTRA_PROJECT)
        if (savedInstanceState == null) intent?.let(::rememberWidgetBounds)

        setContent {
            // Same asset-aware renderer as the home-screen widget.
            val renderer = remember { WidgetRenderer(FileRenderAssets(AssetRepository.assetsDir(app)) { dev.widgetmaker.app.providers.phoneImage(it) }) }
            var ready by remember { mutableStateOf(false) }
            LaunchedEffect(Unit) { library.ensureReady(); ready = true }
            CompositionLocalProvider(
                LocalRenderer provides renderer,
                LocalDataSources provides device,
                LocalProjectLibrary provides library,
            ) {
                StudioTheme {
                    if (!ready) return@StudioTheme
                    when (val id = openProject) {
                        null -> {
                            val live by remember { device.stream() }.collectAsState(initial = device.snapshot() as DataSnapshot)
                            CompositionLocalProvider(LocalDataSnapshot provides live) {
                                GalleryScreen(library, onOpen = { openProject = it }, onPin = { id -> dev.widgetmaker.app.widget.HomeScreenControl(this@MainActivity, id).pinWidget() })
                            }
                        }
                        else -> {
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
    }
}
