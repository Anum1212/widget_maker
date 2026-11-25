package dev.widgetmaker.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import dev.widgetmaker.app.data.ProjectRepository
import dev.widgetmaker.app.providers.DeviceData
import dev.widgetmaker.editor.EditorScreen
import dev.widgetmaker.editor.EditorViewModel
import dev.widgetmaker.editor.theme.StudioTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val app = applicationContext
        val factory = viewModelFactory {
            initializer {
                val device = DeviceData(app)
                EditorViewModel(store = ProjectRepository(app), liveData = device.stream(), initialData = device.snapshot())
            }
        }
        setContent {
            StudioTheme {
                EditorScreen(viewModel(factory = factory))
            }
        }
    }
}
