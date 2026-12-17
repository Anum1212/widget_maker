package dev.widgetmaker.editor

import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Redo
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.AspectRatio
import androidx.compose.material.icons.rounded.BlurOn
import androidx.compose.material.icons.rounded.GridOn
import androidx.compose.material.icons.rounded.Colorize
import androidx.compose.material.icons.rounded.BrightnessMedium
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material.icons.rounded.Straighten
import dev.widgetmaker.editor.home.HomeScreenSheet
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.navigationBarsPadding
import dev.widgetmaker.editor.panels.ColorTools
import dev.widgetmaker.editor.panels.LocalColorTools
import dev.widgetmaker.editor.panels.LocalWallpaperAccess
import dev.widgetmaker.editor.panels.WallpaperAccess
import dev.widgetmaker.model.withTimer
import dev.widgetmaker.model.WidgetSize
import dev.widgetmaker.model.Argb
import dev.widgetmaker.model.PreviewSnapshot
import dev.widgetmaker.model.DataRef
import dev.widgetmaker.model.DataValue
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.widgetmaker.editor.canvas.EditorCanvas
import dev.widgetmaker.editor.layers.LayerDrawer
import dev.widgetmaker.editor.panels.BottomPanel
import dev.widgetmaker.editor.wallpaper.WallpaperBackground
import dev.widgetmaker.editor.wallpaper.WallpaperController
import dev.widgetmaker.editor.wallpaper.WallpaperImage
import dev.widgetmaker.editor.wallpaper.WallpaperSource
import kotlinx.coroutines.launch

/**
 * The editor layout. The canvas takes a fixed ~70% of the height so it never jumps around,
 * and the contextual panel covers the rest. The panel slides away while you drag.
 */
@Composable
fun EditorScreen(vm: EditorViewModel, onBack: (() -> Unit)? = null) {
    val state by vm.state.collectAsStateWithLifecycle()
    val data = vm.data.collectAsStateWithLifecycle()
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val wallpaper = remember { WallpaperController() }
    val source = remember { WallpaperSource(ctx) }
    var wallpaperImage by remember { mutableStateOf<WallpaperImage?>(null) }

    val pickImage = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) scope.launch { runCatching { source.savePicked(uri) }; wallpaper.reload() }
    }
    val askPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { wallpaper.reload() }
    // Android 13+ only lets apps with "All files access" read the wallpaper; that is a settings switch.
    val useMyWallpaper = {
        source.clearPicked()
        if (Build.VERSION.SDK_INT <= Build.VERSION_CODES.S_V2) askPermission.launch(WallpaperSource.READ_PERMISSION)
        else runCatching {
            ctx.startActivity(android.content.Intent(android.provider.Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION, android.net.Uri.parse("package:${ctx.packageName}")))
        }
        wallpaper.reload()
    }
    var wallpaperBox by remember { mutableStateOf(androidx.compose.ui.geometry.Rect.Zero) }
    var wallpaperAlign by remember { androidx.compose.runtime.mutableFloatStateOf(source.alignX) }

    // Everything behind the panels is recorded into this layer, so the eyedropper can sample what you see.
    val stage = rememberGraphicsLayer()
    val snackbar = remember { SnackbarHostState() }
    LaunchedEffect(state.message) {
        state.message?.let { snackbar.showSnackbar(it); vm.consumeMessage() }
    }
    val colorTools = ColorTools(
        saved = state.project.swatches,
        save = vm::saveSwatch,
        remove = vm::removeSwatch,
        eyedropper = { cb -> vm.startEyedropper(cb) },
    )

    BackHandler(state.layersOpen || state.selectedId != null || state.eyedropper || onBack != null) {
        when {
            state.eyedropper -> vm.finishEyedropper(null)
            state.layersOpen -> vm.setLayersOpen(false)
            state.selectedId != null -> vm.select(null)
            else -> onBack?.invoke()
        }
    }

    // Rule-builder "Try it out" values sit on top of the live data. A banner shows while they are active.
    // Saved on/off switch states (flipped by home-screen taps) also sit on top of the live data.
    val switches = state.project.state.map { (k, on) -> DataRef.WidgetState(k) to DataValue(if (on) "On" else "Off", bool = on) }.toMap()
    val overrides = switches + state.previewOverrides
    // Held in a State, not read here, so a new value each second redraws only what shows it, not the whole editor.
    // The snapshot only changes when the data or the overrides do (frosted layers cache by it).
    val sameOverrides = remember(overrides) { overrides }
    val latestOverrides = androidx.compose.runtime.rememberUpdatedState(sameOverrides)
    val latestTimer = androidx.compose.runtime.rememberUpdatedState(state.project.timer)
    val shown = remember {
        androidx.compose.runtime.derivedStateOf {
            val d = data.value.withTimer(latestTimer.value)
            val o = latestOverrides.value
            if (o.isEmpty()) d else PreviewSnapshot(d, o)
        }
    }
    val sources = LocalDataSources.current
    LifecycleResumeEffect(sources) {
        sources?.refresh(); vm.syncStateFromStore()
        // Back from the "All files access" switch, or after changing the wallpaper.
        if (wallpaperImage !is WallpaperImage.Bitmap) wallpaper.reload()
        onPauseOrDispose { }
    }
    val wallpaperAccess = WallpaperAccess(
        image = (wallpaperImage as? WallpaperImage.Bitmap)?.image?.asAndroidBitmap(),
        boxInWindow = wallpaperBox,
        needsPermission = source.needsPermission(),
        alignX = wallpaperAlign,
        setAlignX = { source.alignX = it; wallpaperAlign = it },
        useMine = useMyWallpaper,
        pickPhoto = { pickImage.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
    )

    CompositionLocalProvider(LocalLiveData provides shown, LocalColorTools provides colorTools, LocalWallpaperAccess provides wallpaperAccess) {
        BoxWithConstraints(Modifier.fillMaxSize().onGloballyPositioned { wallpaperBox = it.boundsInWindow() }) {
            val canvasHeight = maxHeight * 0.68f
            Box(Modifier.fillMaxSize().drawWithContent { stage.record { this@drawWithContent.drawContent() }; drawLayer(stage) }) {
            WallpaperBackground(state.wallpaperMode, wallpaper, alignX = wallpaperAlign, onLoaded = { wallpaperImage = it })

            Column(Modifier.fillMaxSize()) {
                TopBar(
                    state = state, vm = vm, onBack = onBack,
                    onPickBackground = { pickImage.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                    onResetBackground = { if (source.needsPermission()) useMyWallpaper() else { source.clearPicked(); wallpaper.reload() } },
                )
                Box(Modifier.fillMaxWidth().height(canvasHeight - 56.dp)) {
                    EditorCanvas(state, vm, Modifier.fillMaxSize())
                    val img = wallpaperImage
                    if (img is WallpaperImage.Gradient && state.selectedId == null) {
                        AssistChip(
                            onClick = {
                                if (img.needsPermission) useMyWallpaper()
                                else pickImage.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                            },
                            label = { Text(if (img.needsPermission) "Show my wallpaper" else "Preview on a photo") },
                            leadingIcon = { Icon(Icons.Rounded.Wallpaper, null, Modifier.size(18.dp)) },
                            colors = AssistChipDefaults.assistChipColors(containerColor = Color.Black.copy(alpha = 0.35f), labelColor = Color.White, leadingIconContentColor = Color.White),
                            border = null,
                            modifier = Modifier.align(Alignment.TopCenter),
                        )
                    }
                }
            }
            }

            if (state.eyedropper) {
                EyedropperOverlay(
                    onPick = { pos ->
                        scope.launch {
                            val px = runCatching {
                                val bmp = stage.toImageBitmap().asAndroidBitmap().copy(android.graphics.Bitmap.Config.ARGB_8888, false)
                                bmp.getPixel(pos.x.toInt().coerceIn(0, bmp.width - 1), pos.y.toInt().coerceIn(0, bmp.height - 1))
                            }.getOrNull()
                            vm.finishEyedropper(px?.let { Argb(it) })
                        }
                    },
                    onCancel = { vm.finishEyedropper(null) },
                )
            }

            AnimatedVisibility(
                visible = state.interaction == Interaction.None && !state.eyedropper,
                enter = slideInVertically { it } + fadeIn(),
                exit = slideOutVertically { it } + fadeOut(),
                modifier = Modifier.align(Alignment.BottomCenter),
            ) {
                BottomPanel(state, vm, maxHeight = maxHeight - canvasHeight - 90.dp)
            }

            // Layer drawer with a scrim behind it.
            AnimatedVisibility(state.layersOpen, enter = fadeIn(), exit = fadeOut()) {
                Box(
                    Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.3f))
                        .clickable(remember { MutableInteractionSource() }, indication = null) { vm.setLayersOpen(false) },
                )
            }
            AnimatedVisibility(
                state.layersOpen,
                enter = slideInHorizontally { it },
                exit = slideOutHorizontally { it },
                modifier = Modifier.align(Alignment.CenterEnd),
            ) { LayerDrawer(state, vm) }
            SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 16.dp))
        }
    }
}

@Composable
private fun TopBar(state: EditorState, vm: EditorViewModel, onBack: (() -> Unit)?, onPickBackground: () -> Unit, onResetBackground: () -> Unit) {
    var menu by remember { mutableStateOf(false) }
    var homeOpen by remember { mutableStateOf(false) }
    if (homeOpen) HomeScreenSheet(onDismiss = { homeOpen = false })
    val glass = IconButtonDefaults.iconButtonColors(containerColor = Color.Black.copy(alpha = 0.28f), contentColor = Color.White, disabledContentColor = Color.White.copy(alpha = 0.35f), disabledContainerColor = Color.Black.copy(alpha = 0.18f))
    Row(
        Modifier.fillMaxWidth()
            .background(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.45f), Color.Transparent)))
            .statusBarsPadding().padding(horizontal = 12.dp).height(56.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (onBack != null) IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back to your widgets", tint = Color.White) }
        var renaming by remember { mutableStateOf(false) }
        Text(
            state.project.name, style = MaterialTheme.typography.titleMedium, color = Color.White, maxLines = 1,
            modifier = Modifier.weight(1f).clip(RoundedCornerShape(8.dp)).clickable { renaming = true }.padding(horizontal = 4.dp, vertical = 6.dp),
        )
        if (renaming) dev.widgetmaker.editor.gallery.RenameDialog(state.project.name, onDismiss = { renaming = false }) { n -> renaming = false; vm.editProject { it.copy(name = n.trim()) } }
        // The widget's size in home-screen cells, changeable at any time.
        var sizing by remember { mutableStateOf(false) }
        val cols = kotlin.math.round(state.project.width / WidgetSize.CELL).toInt().coerceIn(1, WidgetSize.MAX)
        val rows = kotlin.math.round(state.project.height / WidgetSize.CELL).toInt().coerceIn(1, WidgetSize.MAX)
        androidx.compose.material3.Surface(
            onClick = { sizing = true }, shape = CircleShape, color = Color.Black.copy(alpha = 0.28f), contentColor = Color.White,
            modifier = Modifier.semantics { contentDescription = "Widget size $cols by $rows. Change size" },
        ) {
            Row(Modifier.padding(horizontal = 12.dp, vertical = 9.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.AspectRatio, null, Modifier.size(18.dp))
                Spacer(Modifier.size(6.dp))
                Text("$cols×$rows", style = MaterialTheme.typography.labelLarge)
            }
        }
        if (sizing) dev.widgetmaker.editor.gallery.SizeSheet(
            title = "Widget size", startColumns = cols, startRows = rows, confirm = null,
            note = "Elements keep their size and place; a full-width background stretches to fit.",
            onDismiss = { sizing = false },
        ) { c, r -> vm.editProject("size") { WidgetSize.resize(it, c, r) } }
        Spacer(Modifier.size(4.dp))
        IconButton(onClick = vm::undo, enabled = state.canUndo, colors = glass) { Icon(Icons.AutoMirrored.Rounded.Undo, "Undo") }
        Spacer(Modifier.size(4.dp))
        IconButton(onClick = vm::redo, enabled = state.canRedo, colors = glass) { Icon(Icons.AutoMirrored.Rounded.Redo, "Redo") }
        Spacer(Modifier.size(4.dp))
        Box {
            IconButton(onClick = { menu = true }, colors = glass) {
                Icon(
                    when (state.wallpaperMode) {
                        WallpaperMode.Clear -> Icons.Rounded.Wallpaper
                        WallpaperMode.Dim -> Icons.Rounded.BrightnessMedium
                        WallpaperMode.Blur -> Icons.Rounded.BlurOn
                    },
                    "Background",
                )
            }
            DropdownMenu(menu, onDismissRequest = { menu = false }) {
                DropdownMenuItem(text = { Text("Clear wallpaper") }, leadingIcon = { Icon(Icons.Rounded.Wallpaper, null) }, onClick = { vm.setWallpaperMode(WallpaperMode.Clear); menu = false })
                DropdownMenuItem(text = { Text("Dim wallpaper") }, leadingIcon = { Icon(Icons.Rounded.BrightnessMedium, null) }, onClick = { vm.setWallpaperMode(WallpaperMode.Dim); menu = false })
                DropdownMenuItem(text = { Text("Blur wallpaper") }, leadingIcon = { Icon(Icons.Rounded.BlurOn, null) }, onClick = { vm.setWallpaperMode(WallpaperMode.Blur); menu = false })
                DropdownMenuItem(text = { Text("Preview on a photo…") }, leadingIcon = { Icon(Icons.Rounded.Image, null) }, onClick = { onPickBackground(); menu = false })
                DropdownMenuItem(text = { Text("Use my wallpaper") }, onClick = { onResetBackground(); menu = false })
                DropdownMenuItem(text = { Text("Home screen…") }, leadingIcon = { Icon(Icons.Rounded.Widgets, null) }, onClick = { homeOpen = true; menu = false })
                DropdownMenuItem(text = { Text(if (state.showRulers) "Hide rulers" else "Show rulers") }, leadingIcon = { Icon(Icons.Rounded.Straighten, null) }, onClick = { vm.toggleRulers(); menu = false })
                DropdownMenuItem(text = { Text(if (state.showGrid) "Hide grid" else "Show grid") }, leadingIcon = { Icon(Icons.Rounded.GridOn, null) }, onClick = { vm.toggleGrid(); menu = false })
            }
        }
        Spacer(Modifier.size(4.dp))
        IconButton(onClick = { vm.setLayersOpen(true) }, colors = glass, modifier = Modifier.background(Color.Transparent, CircleShape)) {
            Icon(Icons.Rounded.Layers, "Layers")
        }
    }
}

/** Full-screen tap catcher shown while the eyedropper is active. */
@Composable
private fun EyedropperOverlay(onPick: (Offset) -> Unit, onCancel: () -> Unit) {
    Box(Modifier.fillMaxSize().pointerInput(Unit) { detectTapGestures { onPick(it) } }) {
        Row(
            Modifier.align(Alignment.TopCenter).statusBarsPadding().padding(top = 64.dp)
                .background(Color.Black.copy(alpha = 0.7f), CircleShape).padding(start = 16.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Rounded.Colorize, null, tint = Color.White, modifier = Modifier.size(18.dp))
            Spacer(Modifier.size(8.dp))
            Text("Tap anywhere to pick a color", color = Color.White, style = MaterialTheme.typography.labelLarge)
            TextButton(onClick = onCancel) { Text("Cancel", color = Color.White) }
        }
    }
}
