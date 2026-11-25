package dev.widgetmaker.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import dev.widgetmaker.app.data.AssetRepository
import dev.widgetmaker.app.data.ProjectRepository
import dev.widgetmaker.app.providers.DeviceData
import dev.widgetmaker.editor.EditorScreen
import dev.widgetmaker.editor.EditorViewModel
import dev.widgetmaker.editor.LocalDataSources
import dev.widgetmaker.editor.LocalHomeScreenHost
import dev.widgetmaker.app.widget.HomeScreenControl
import dev.widgetmaker.editor.LocalRenderer
import dev.widgetmaker.editor.theme.StudioTheme
import dev.widgetmaker.render.FileRenderAssets
import dev.widgetmaker.render.WidgetRenderer

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val app = applicationContext
        val factory = viewModelFactory {
            initializer {
                val device = DeviceData.get(app)
                EditorViewModel(
                    store = ProjectRepository(app),
                    assets = AssetRepository(app),
                    liveData = device.stream(),
                    initialData = device.snapshot(),
                )
            }
        }
        setContent {
            // Same asset-aware renderer as the home-screen widget.
            val renderer = remember { WidgetRenderer(FileRenderAssets(AssetRepository.assetsDir(app))) }
            CompositionLocalProvider(
                LocalRenderer provides renderer,
                LocalDataSources provides DeviceData.get(app),
                LocalHomeScreenHost provides HomeScreenControl.get(app),
            ) {
                StudioTheme {
                    EditorScreen(viewModel(factory = factory))
                }
            }
        }
    }
}
