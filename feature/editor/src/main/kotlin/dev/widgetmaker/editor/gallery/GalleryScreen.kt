package dev.widgetmaker.editor.gallery

import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.focus.focusRequester
import androidx.compose.material.icons.rounded.FileOpen
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import dev.widgetmaker.editor.LocalDataSnapshot
import dev.widgetmaker.editor.LocalRenderer
import dev.widgetmaker.editor.ProjectLibrary
import dev.widgetmaker.editor.ProjectSummary
import dev.widgetmaker.model.SmartCompose
import dev.widgetmaker.model.Template
import dev.widgetmaker.model.Gauge
import dev.widgetmaker.model.GaugeSource
import dev.widgetmaker.model.Countdowns
import dev.widgetmaker.editor.text.CountdownDialog
import androidx.compose.foundation.clickable
import dev.widgetmaker.model.Templates
import dev.widgetmaker.model.Topic
import dev.widgetmaker.model.WidgetProject
import dev.widgetmaker.model.WidgetSize
import dev.widgetmaker.model.withSwitches
import kotlinx.coroutines.launch
import kotlin.math.min

/** The New widget button: a vivid indigo that stands out from the rest of the page. */
private val NewWidgetBlue = Color(0xFF5B5BF6)

private val Backdrop = Brush.linearGradient(listOf(Color(0xFF2B1E5C), Color(0xFF0F4C5C), Color(0xFF1B1B2F)))

/** The home of the app: every saved design, plus "New widget" and import. */
@Composable
fun GalleryScreen(library: ProjectLibrary, onOpen: (String) -> Unit, onPin: (String) -> Unit = {}, onNotes: () -> Unit = {}) {
    val projects by library.projects.collectAsState(initial = null)
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    var templatesOpen by remember { mutableStateOf(false) }
    // Each design is built the first time its card shows, then kept, so the previews hold still.
    val previews = remember { HashMap<String, WidgetProject>() }
    var sizing by remember { mutableStateOf(false) }
    var exporting by remember { mutableStateOf<ProjectSummary?>(null) }
    // A gauge waiting for "what should it show?": the design, and whether it goes to the home screen.
    var gaugeFor by remember { mutableStateOf<Pair<Template, Boolean>?>(null) }
    // A countdown design, or a gauge set to count down, waiting for its event. The flag: the gauge asks for days, hours or minutes.
    var countdownFor by remember { mutableStateOf<Triple<Template, Boolean, Boolean>?>(null) }
    fun addToHome(t: Template, p: WidgetProject) = scope.launch {
        val id = library.create(p, fromTemplate = true)
        onPin(id)
        snackbar.showSnackbar("“${t.title}” is in Mine while it is on your home screen.")
    }

    val importer = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) scope.launch {
            library.importFrom(uri)
                .onSuccess { onOpen(it) }
                .onFailure { snackbar.showSnackbar(it.message ?: "Couldn't import that file.") }
        }
    }
    val importZip = { importer.launch(arrayOf("application/zip", "application/octet-stream")) }
    val exporter = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri ->
        val p = exporting
        exporting = null
        if (uri != null && p != null) scope.launch {
            val ok = library.exportTo(p.id, uri)
            snackbar.showSnackbar(if (ok) "Exported “${p.name}”" else "Couldn't export “${p.name}”")
        }
    }

    // One page per tab; swipe between them. Each page keeps its own scroll position.
    val pager = androidx.compose.foundation.pager.rememberPagerState { Tabs.size }
    val grids = Tabs.map { androidx.compose.foundation.lazy.grid.rememberLazyGridState() }
    // Once the page scrolls, the New button leaves the header for the bottom-right corner.
    val scrolled by remember {
        androidx.compose.runtime.derivedStateOf { grids[pager.currentPage].let { it.firstVisibleItemIndex > 0 || it.firstVisibleItemScrollOffset > 48 } }
    }
    // Search: null while browsing by tab, else the words typed so far.
    var query by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf<String?>(null) }
    androidx.activity.compose.BackHandler(enabled = query != null) { query = null }
    // What each design shows, by the topic tab names, so "weather" finds every weather design.
    val topicWords = remember {
        GalleryTab.entries.mapNotNull { tab -> tab.topic?.let { tab.label to SmartCompose.designsFor(it).map { t -> t.key }.toSet() } }
    }
    fun Template.matches(words: List<String>): Boolean {
        val text = buildString {
            append(title).append(' ').append(description).append(' ').append(pack).append(' ')
            append("${gridColumns}x$gridRows ${gridColumns}×$gridRows ")
            topicWords.forEach { (label, keys) -> if (key in keys) append(label).append(' ') }
        }.lowercase()
        return words.all { it in text }
    }

    /** One card per ready-made design: tap to edit a copy, or add it to the home screen. */
    fun androidx.compose.foundation.lazy.grid.LazyGridScope.designCards(list: List<Template>) =
        items(list, key = { "t-${it.key}" }) { t ->
            DesignCard(
                t, previews.getOrPut(t.key) { t.build() },
                // A gauge first asks what it should show.
                onEdit = { if (Gauge.isGauge(t)) gaugeFor = t to false else if (t.pack == "Countdown") countdownFor = Triple(t, false, false) else scope.launch { onOpen(library.create(dev.widgetmaker.model.TimerSet.fresh(t.build()), fromTemplate = true)) } },
                onPin = { if (Gauge.isGauge(t)) gaugeFor = t to true else if (t.pack == "Countdown") countdownFor = Triple(t, true, false) else addToHome(t, dev.widgetmaker.model.TimerSet.fresh(t.build())) },
            )
        }

    fun androidx.compose.foundation.lazy.grid.LazyGridScope.projectCards(list: List<ProjectSummary>) =
        items(list, key = { it.id }) { p ->
            ProjectCard(
                p, library, onOpen = { onOpen(p.id) }, onPin = { onPin(p.id) },
                onExport = { exporting = p; exporter.launch("${p.name.replace(Regex("[^A-Za-z0-9 _-]"), "").ifBlank { "widget" }}.widget.zip") },
            )
        }

    // A plain Box doesn't set a text color, so give the screen the theme's one (white in dark mode).
    androidx.compose.runtime.CompositionLocalProvider(androidx.compose.material3.LocalContentColor provides MaterialTheme.colorScheme.onBackground) {
    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        Column(Modifier.fillMaxSize().statusBarsPadding()) {
            val q = query
            if (q != null) {
                SearchBar(q, onChange = { query = it }, onClose = { query = null })
            } else Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 4.dp).height(56.dp)) {
                Column(Modifier.weight(1f)) {
                    Text("Widget Studio", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    // The version always shows in full; on a narrow screen the words before it shorten.
                    val context = androidx.compose.ui.platform.LocalContext.current
                    val version = remember { runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }.getOrNull().orEmpty() }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Your widgets", Modifier.weight(1f, fill = false), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        if (version.isNotEmpty()) Text("v$version", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                    }
                }
                // Once the page scrolls, these move into the menu button at the bottom right.
                androidx.compose.animation.AnimatedVisibility(
                    visible = !scrolled,
                    enter = androidx.compose.animation.fadeIn() + androidx.compose.animation.scaleIn(),
                    exit = androidx.compose.animation.fadeOut() + androidx.compose.animation.scaleOut(),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        androidx.compose.material3.FilledIconButton(
                            onClick = { templatesOpen = true }, modifier = Modifier.size(44.dp),
                            colors = androidx.compose.material3.IconButtonDefaults.filledIconButtonColors(containerColor = NewWidgetBlue, contentColor = Color.White),
                        ) { Icon(Icons.Rounded.Add, "New widget") }
                        Spacer(Modifier.size(4.dp))
                        IconButton(onClick = { query = "" }, modifier = Modifier.size(40.dp)) {
                            Icon(androidx.compose.material.icons.Icons.Rounded.Search, "Search")
                        }
                        IconButton(onClick = onNotes, modifier = Modifier.size(40.dp)) {
                            Icon(androidx.compose.material.icons.Icons.Rounded.Edit, "Notes")
                        }
                        IconButton(onClick = importZip, modifier = Modifier.size(40.dp)) {
                            Icon(Icons.Rounded.FileOpen, "Import a .zip bundle")
                        }
                    }
                }
            }
            if (q != null) {
                val words = q.lowercase().split(Regex("\\s+")).filter { it.isNotBlank() }
                val mine = projects.orEmpty().filter { (it.edited || it.placed > 0) && words.isNotEmpty() && words.all { w -> w in it.name.lowercase() } }
                val found = if (words.isEmpty()) emptyList() else Templates.gallery.filter { it.matches(words) }
                LazyVerticalGrid(
                    columns = WidgetColumns,
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.weight(1f).navigationBarsPadding(),
                ) {
                    val note = when {
                        words.isEmpty() -> "Search by name, by what it shows (weather, battery, notes) or by size, like 2x2."
                        mine.isEmpty() && found.isEmpty() -> "Nothing matches “${q.trim()}”. Try fewer words."
                        else -> null
                    }
                    if (note != null) item(span = { GridItemSpan(maxLineSpan) }) {
                        Text(note, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(vertical = 24.dp))
                    }
                    projectCards(mine)
                    designCards(found)
                }
            } else {
            // The tabs stay put while the page under them scrolls.
            androidx.compose.material3.ScrollableTabRow(
                selectedTabIndex = pager.currentPage, edgePadding = 16.dp,
                containerColor = MaterialTheme.colorScheme.background, divider = {},
            ) {
                Tabs.forEachIndexed { i, t ->
                    androidx.compose.material3.Tab(
                        selected = pager.currentPage == i,
                        onClick = { scope.launch { pager.animateScrollToPage(i) } },
                        text = { Text(t.label) },
                    )
                }
            }
            androidx.compose.foundation.pager.HorizontalPager(pager, Modifier.weight(1f), beyondViewportPageCount = 1) { page ->
                val tab = Tabs[page]
                LazyVerticalGrid(
                    state = grids[page],
                    columns = WidgetColumns,
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxSize().navigationBarsPadding(),
                ) {
                    // Widgets on the home screen come first. Untouched copies of ready-made designs that are not
                    // placed are still just those designs, so they stay out.
                    val mine = projects.orEmpty().filter { it.edited || it.placed > 0 }.sortedByDescending { it.placed > 0 }
                    if (tab == GalleryTab.Mine) {
                        projectCards(mine)
                        if (tab == GalleryTab.Mine && projects != null && mine.isEmpty()) {
                            item(span = { GridItemSpan(maxLineSpan) }) {
                                Text(
                                    "Widgets you make or change show here.", style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(vertical = 24.dp),
                                )
                            }
                        }
                    }
                    if (tab != GalleryTab.Mine) {
                        val shown = tab.pack?.let { p -> Templates.gallery.filter { it.pack == p } } ?: tab.topic?.let { SmartCompose.designsFor(it) } ?: Templates.gallery
                        designCards(shown)
                    }
                }
            }
            }
        }
        androidx.compose.animation.AnimatedVisibility(
            visible = scrolled && query == null,
            enter = androidx.compose.animation.fadeIn() + androidx.compose.animation.scaleIn(),
            exit = androidx.compose.animation.fadeOut() + androidx.compose.animation.scaleOut(),
            modifier = Modifier.align(Alignment.BottomEnd).navigationBarsPadding().padding(20.dp),
        ) {
            Box {
                var menu by remember { mutableStateOf(false) }
                androidx.compose.material3.FloatingActionButton(
                    onClick = { menu = true }, containerColor = NewWidgetBlue, contentColor = Color.White,
                ) { Icon(androidx.compose.material.icons.Icons.Rounded.Menu, "Menu") }
                androidx.compose.material3.DropdownMenu(menu, onDismissRequest = { menu = false }) {
                    androidx.compose.material3.DropdownMenuItem(text = { Text("New widget") }, leadingIcon = { Icon(Icons.Rounded.Add, null) }, onClick = { menu = false; templatesOpen = true })
                    androidx.compose.material3.DropdownMenuItem(text = { Text("Search") }, leadingIcon = { Icon(androidx.compose.material.icons.Icons.Rounded.Search, null) }, onClick = { menu = false; query = "" })
                    androidx.compose.material3.DropdownMenuItem(text = { Text("Notes") }, leadingIcon = { Icon(androidx.compose.material.icons.Icons.Rounded.Edit, null) }, onClick = { menu = false; onNotes() })
                    androidx.compose.material3.DropdownMenuItem(text = { Text("Import") }, leadingIcon = { Icon(Icons.Rounded.FileOpen, null) }, onClick = { menu = false; importZip() })
                }
            }
        }
        SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(16.dp))
    }
    }

    WeatherSetup()

    countdownFor?.let { (t, pin, gauge) ->
        CountdownDialog(askUnit = gauge, onDismiss = { countdownFor = null }) { event, unit, split ->
            countdownFor = null
            val base = t.build()
            val p = if (gauge) Gauge.retarget(base, GaugeSource.Battery.target, Gauge.countdown(event, unit))
                else Countdowns.design(t.key, event, split) ?: Countdowns.events(base).firstOrNull()?.let { Countdowns.move(base, it, event) } ?: base
            if (pin) addToHome(t, p) else scope.launch { onOpen(library.create(p, fromTemplate = true)) }
        }
    }
    gaugeFor?.let { (t, pin) ->
        GaugeSourceDialog(onDismiss = { gaugeFor = null }, onCountdown = { gaugeFor = null; countdownFor = Triple(t, pin, true) }) { to ->
            gaugeFor = null
            val p = Gauge.retarget(t.build(), GaugeSource.Battery, to)
            if (pin) addToHome(t, p) else scope.launch { onOpen(library.create(p, fromTemplate = true)) }
        }
    }

    if (templatesOpen) {
        NewWidgetSheet(onDismiss = { templatesOpen = false }, onBlank = { templatesOpen = false; sizing = true }) { p ->
            templatesOpen = false
            scope.launch { onOpen(library.create(p, fromTemplate = true)) }
        }
    }
    // A blank canvas starts with its size; it can be changed any time in the editor.
    if (sizing) {
        SizeSheet(
            title = "Widget size", startColumns = 2, startRows = 2, confirm = "Create",
            note = "How many home-screen cells it covers. You can change it later from the editor's top bar.",
            onDismiss = { sizing = false },
        ) { c, r ->
            sizing = false
            scope.launch { onOpen(library.create(WidgetSize.blank(c, r))) }
        }
    }
}

@Composable
private fun ProjectCard(p: ProjectSummary, library: ProjectLibrary, onOpen: () -> Unit, onPin: () -> Unit, onExport: () -> Unit) {
    val scope = rememberCoroutineScope()
    var menu by remember { mutableStateOf(false) }
    var renaming by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf(false) }
    val project by produceState<WidgetProject?>(null, p.id, p.updatedAt) { value = library.load(p.id) }

    Surface(onClick = onOpen, shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surfaceContainerHigh) {
        Column {
            Box(Modifier.fillMaxWidth().aspectRatio(1.6f).background(Backdrop)) {
                project?.let { DesignPreview(it, Modifier.fillMaxSize().padding(8.dp)) }
                if (p.placed > 0) {
                    Text(
                        "On home screen", style = MaterialTheme.typography.labelMedium, color = Color.White,
                        modifier = Modifier.align(Alignment.TopStart).padding(8.dp).clip(CircleShape).background(Color.Black.copy(alpha = 0.45f)).padding(horizontal = 8.dp, vertical = 2.dp),
                    )
                }
            }
            Row(Modifier.padding(start = 12.dp, end = 0.dp, top = 6.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(p.name, style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(ago(p.updatedAt), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Box {
                    IconButton(onClick = { menu = true }) { Icon(Icons.Rounded.MoreVert, "More for ${p.name}") }
                    DropdownMenu(menu, onDismissRequest = { menu = false }) {
                        DropdownMenuItem(text = { Text("Edit") }, onClick = { menu = false; onOpen() })
                        DropdownMenuItem(text = { Text("Add to home screen") }, onClick = { menu = false; onPin() })
                        DropdownMenuItem(text = { Text("Rename") }, onClick = { menu = false; renaming = true })
                        DropdownMenuItem(text = { Text("Duplicate") }, onClick = { menu = false; scope.launch { library.duplicate(p.id) } })
                        DropdownMenuItem(text = { Text("Export as .zip") }, onClick = { menu = false; onExport() })
                        DropdownMenuItem(text = { Text("Delete") }, onClick = { menu = false; deleting = true })
                    }
                }
            }
        }
    }

    if (renaming) RenameDialog(p.name, onDismiss = { renaming = false }) { name -> renaming = false; scope.launch { library.rename(p.id, name) } }
    if (deleting) {
        AlertDialog(
            onDismissRequest = { deleting = false },
            title = { Text("Delete “${p.name}”?") },
            text = {
                Text(
                    if (p.placed > 0) "It's on your home screen. Those widgets will switch to another design. This can't be undone."
                    else "This can't be undone. Export it first if you might want it back.",
                )
            },
            confirmButton = { TextButton(onClick = { deleting = false; scope.launch { library.delete(p.id) } }) { Text("Delete") } },
            dismissButton = { TextButton(onClick = { deleting = false }) { Text("Keep") } },
        )
    }
}

@Composable
fun RenameDialog(current: String, onDismiss: () -> Unit, onRename: (String) -> Unit) {
    var text by remember { mutableStateOf(current) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Rename widget") },
        text = { OutlinedTextField(text, { text = it }, singleLine = true, label = { Text("Name") }) },
        confirmButton = { TextButton(onClick = { onRename(text) }, enabled = text.isNotBlank()) { Text("Rename") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

/** A whole design drawn by the real renderer, fitted and centered. */
@Composable
fun DesignPreview(project: WidgetProject, modifier: Modifier = Modifier) {
    val live = LocalDataSnapshot.current
    // The live data changes every second; redraw only when something this design shows has changed.
    val refs = remember(project) { previewRefs(project) }
    val values = refs.map(live::resolve)
    val data = remember(project, values) { live.withSwitches(project) }
    val tilt by dev.widgetmaker.editor.rememberPhoneTilt(project.depth != null)
    val sway by dev.widgetmaker.editor.rememberSandSway(remember(project) { dev.widgetmaker.model.Glasses.sways(project) })
    PreviewCanvas(project, data, tilt, sway, modifier)
}

/** The values a design reads, plus the seconds when it has a turning clock hand. */
private fun previewRefs(project: WidgetProject): List<dev.widgetmaker.model.DataRef> {
    fun spins(layers: List<dev.widgetmaker.model.Layer>): Boolean =
        layers.any { it is dev.widgetmaker.model.Layer.Group && (it.spin != null || spins(it.children)) }
    val refs = dev.widgetmaker.model.DataUsage.refs(project).toList()
    return if (spins(project.layers)) refs + dev.widgetmaker.model.DataRef.Time("HH:mm:ss") else refs
}

@Composable
private fun PreviewCanvas(project: WidgetProject, data: dev.widgetmaker.model.DataSnapshot, tilt: Pair<Float, Float>, sway: Float, modifier: Modifier) {
    val renderer = LocalRenderer.current
    Canvas(modifier) {
        val s = min(size.width / project.width, size.height / project.height)
        drawIntoCanvas { c ->
            val n = c.nativeCanvas
            val save = n.save()
            n.translate((size.width - project.width * s) / 2f, (size.height - project.height * s) / 2f)
            renderer.sway = sway
            renderer.draw(n, project, s, data, tilt = tilt)
            renderer.sway = 0f
            n.restoreToCount(save)
        }
    }
}

private fun ago(ms: Long): String {
    val mins = (System.currentTimeMillis() - ms) / 60_000
    return when {
        mins < 1 -> "Edited just now"
        mins < 60 -> "Edited $mins min ago"
        mins < 24 * 60 -> "Edited ${mins / 60} h ago"
        else -> "Edited ${mins / 1440} days ago"
    }
}

/** The tabs over the grid: everything, your own widgets, then one per topic. */
enum class GalleryTab(val label: String, val topic: Topic?, val pack: String? = null) {
    All("All", null), Mine("Mine", null), Mix("Mix", null, "Mix"), Digital("Digital", null, "Digital"), Glass("Glass", null, "Glass"), Mono("Mono", null, "Mono"), Neon("Neon", null, "Neon"), Type("Type", null, "Type"), Phone("Phone", null, "Phone"), ScreenTime("Screen time", null, "Screen time"), Water("Water", null, "Water"), Daily("Daily", null, "Daily"), Gauges("Gauges", null, "Gauges"), Countdown("Countdown", null, "Countdown"), Sound("Sound", null, "Sound"), ThreeD("3D", null, "3D"), Skies("Skies", null, "Skies"), Tunes("Tunes", null, "Tunes"), Timer("Timer", null, "Timer"),
    Clock("Clock", Topic.Clock), Date("Date", Topic.Date), Weather("Weather", Topic.Weather), Sun("Sun & moon", Topic.Day),
    Notes("Notes", Topic.Notes), Calendar("Calendar", Topic.Calendar), Battery("Battery", Topic.Battery),
    Music("Music", Topic.Music),
}

private val Tabs = GalleryTab.entries

/** Two widgets in a row on phones, up to four on tablets: a bigger screen shows bigger previews, not just more of them. */
private object WidgetColumns : GridCells {
    override fun Density.calculateCrossAxisCellSizes(availableSize: Int, spacing: Int): List<Int> {
        val count = ((availableSize + spacing) / (240.dp.roundToPx() + spacing)).coerceIn(2, 4)
        val room = availableSize - spacing * (count - 1)
        return List(count) { room / count + if (it < room % count) 1 else 0 }
    }
}

/** A ready-made design. Editing or placing it saves your own copy, which then shows under Mine. */
@Composable
private fun DesignCard(t: Template, preview: WidgetProject, onEdit: () -> Unit, onPin: () -> Unit) {
    var menu by remember { mutableStateOf(false) }
    Surface(onClick = onEdit, shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surfaceContainerHigh) {
        Column {
            Box(Modifier.fillMaxWidth().aspectRatio(1.6f).background(Backdrop)) {
                DesignPreview(preview, Modifier.fillMaxSize().padding(8.dp))
            }
            Row(Modifier.padding(start = 12.dp, top = 6.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(t.title, style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text("${t.gridColumns}×${t.gridRows}" + if (t.key.endsWith("_12h")) "  ·  12-hour" else "", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Box {
                    IconButton(onClick = { menu = true }) { Icon(Icons.Rounded.MoreVert, "More for ${t.title}") }
                    DropdownMenu(menu, onDismissRequest = { menu = false }) {
                        DropdownMenuItem(text = { Text("Edit") }, onClick = { menu = false; onEdit() })
                        DropdownMenuItem(text = { Text("Add to home screen") }, onClick = { menu = false; onPin() })
                    }
                }
            }
        }
    }
}

/** The header while searching: back, the search field (focused straight away) and clear. */
@Composable
private fun SearchBar(text: String, onChange: (String) -> Unit, onClose: () -> Unit) {
    val focus = remember { androidx.compose.ui.focus.FocusRequester() }
    val keyboard = androidx.compose.ui.platform.LocalSoftwareKeyboardController.current
    LaunchedEffect(Unit) { focus.requestFocus() }
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(start = 4.dp, end = 8.dp, top = 8.dp, bottom = 4.dp).height(56.dp)) {
        IconButton(onClick = onClose) { Icon(androidx.compose.material.icons.Icons.AutoMirrored.Rounded.ArrowBack, "Close search") }
        androidx.compose.material3.TextField(
            value = text, onValueChange = onChange, singleLine = true,
            placeholder = { Text("Search widgets") },
            trailingIcon = if (text.isNotEmpty()) ({ IconButton(onClick = { onChange("") }) { Icon(androidx.compose.material.icons.Icons.Rounded.Close, "Clear") } }) else null,
            keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(imeAction = androidx.compose.ui.text.input.ImeAction.Search),
            keyboardActions = androidx.compose.foundation.text.KeyboardActions(onSearch = { keyboard?.hide() }),
            shape = androidx.compose.foundation.shape.CircleShape,
            colors = androidx.compose.material3.TextFieldDefaults.colors(
                focusedIndicatorColor = Color.Transparent, unfocusedIndicatorColor = Color.Transparent,
            ),
            modifier = Modifier.weight(1f).focusRequester(focus),
        )
    }
}

/** "What should it show?" for a gauge design: battery, RAM, storage, earbuds, phone heat or daylight. */
@Composable
private fun GaugeSourceDialog(onDismiss: () -> Unit, onCountdown: () -> Unit, onPick: (GaugeSource) -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("What should it show?") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                GaugeSource.entries.forEach { g ->
                    androidx.compose.material3.ListItem(
                        headlineContent = { Text(g.label) },
                        supportingContent = { Text(g.hint) },
                        modifier = Modifier.clickable { onPick(g) },
                        colors = androidx.compose.material3.ListItemDefaults.colors(containerColor = Color.Transparent),
                    )
                }
                androidx.compose.material3.ListItem(
                    headlineContent = { Text("Countdown") },
                    supportingContent = { Text("Days, hours or minutes to an event you pick") },
                    modifier = Modifier.clickable { onCountdown() },
                    colors = androidx.compose.material3.ListItemDefaults.colors(containerColor = Color.Transparent),
                )
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}
