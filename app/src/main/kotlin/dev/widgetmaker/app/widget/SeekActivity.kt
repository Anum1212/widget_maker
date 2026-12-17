package dev.widgetmaker.app.widget

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.widgetmaker.app.providers.AlbumArt
import dev.widgetmaker.app.providers.MediaInfo
import dev.widgetmaker.app.providers.MediaProvider
import dev.widgetmaker.editor.theme.StudioTheme
import dev.widgetmaker.model.DataFormat
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * The popup a widget's song bar opens: home-screen widgets can't hold a draggable slider, so
 * this small card floats over the home screen with a real one. Letting go moves the song there.
 * Tapping outside the card, or Back, closes it.
 */
class SeekActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        val media = MediaProvider(applicationContext)
        setContent {
            StudioTheme(dark = true) {
                Box(
                    Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.45f))
                        .clickable(remember { MutableInteractionSource() }, null) { finish() },
                    contentAlignment = Alignment.BottomCenter,
                ) {
                    SeekCard(media, onGone = ::finish)
                }
            }
        }
    }

    override fun finish() {
        super.finish()
        @Suppress("DEPRECATION") overridePendingTransition(0, android.R.anim.fade_out)
    }
}

@Composable
private fun SeekCard(media: MediaProvider, onGone: () -> Unit) {
    var info by remember { mutableStateOf(media.current()) }
    var dragging by remember { mutableStateOf(false) }
    var dragMs by remember { mutableFloatStateOf(0f) }
    val scope = rememberCoroutineScope()
    LaunchedEffect(Unit) {
        while (true) {
            info = media.current()
            if (info == null) onGone()
            delay(250)
        }
    }
    val m: MediaInfo = info ?: return
    val length = m.durationMs.coerceAtLeast(1L).toFloat()
    val at = if (dragging) dragMs else m.positionMs.toFloat()
    Surface(
        shape = RoundedCornerShape(28.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = Modifier.padding(16.dp).navigationBarsPadding().widthIn(max = 480.dp).fillMaxWidth()
            .clickable(remember { MutableInteractionSource() }, null) {},
    ) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                val art = AlbumArt.current
                if (art != null) {
                    Image(art.asImageBitmap(), null, Modifier.size(56.dp).clip(RoundedCornerShape(12.dp)), contentScale = ContentScale.Crop)
                }
                Column(Modifier.weight(1f)) {
                    Text(m.title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    val sub = listOf(m.artist, m.app).filter(String::isNotBlank).joinToString(" · ")
                    if (sub.isNotBlank()) Text(sub, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            if (m.durationMs > 0) {
                Slider(
                    value = at.coerceIn(0f, length),
                    valueRange = 0f..length,
                    onValueChange = { dragging = true; dragMs = it },
                    onValueChangeFinished = {
                        media.controller()?.transportControls?.seekTo(dragMs.toLong())
                        // Hold the new spot until the player reports it, so the knob doesn't jump back.
                        scope.launch { delay(800); dragging = false }
                    },
                )
                Row(Modifier.fillMaxWidth()) {
                    val sec = (at / 1000f).toLong()
                    Text(DataFormat.duration(sec), style = MaterialTheme.typography.labelLarge)
                    Spacer(Modifier.weight(1f))
                    Text("-" + DataFormat.duration((m.durationSec - sec).coerceAtLeast(0L)), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            } else {
                Text("This app doesn't share the song's length, so it can't be moved through.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}
