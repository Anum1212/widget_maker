package dev.widgetmaker.app.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.util.SizeF
import android.widget.RemoteViews
import dev.widgetmaker.app.MainActivity
import dev.widgetmaker.app.R
import dev.widgetmaker.app.data.AssetRepository
import dev.widgetmaker.app.data.ProjectLibraryImpl
import dev.widgetmaker.app.providers.DeviceData
import dev.widgetmaker.model.withTimer
import dev.widgetmaker.model.DataSnapshot
import dev.widgetmaker.model.DataUsage
import dev.widgetmaker.model.Flips
import dev.widgetmaker.model.Layer
import dev.widgetmaker.model.LineKind
import dev.widgetmaker.model.RuleEngine
import dev.widgetmaker.model.geometry.Rect
import dev.widgetmaker.model.Placement
import dev.widgetmaker.model.ScaleMode
import dev.widgetmaker.model.TapAction
import dev.widgetmaker.model.TapTargets
import dev.widgetmaker.model.Templates
import dev.widgetmaker.model.WidgetProject
import dev.widgetmaker.model.allNotes
import dev.widgetmaker.model.withNotes
import dev.widgetmaker.render.BitmapRenderer
import dev.widgetmaker.render.FileRenderAssets
import dev.widgetmaker.render.FlipFrame
import dev.widgetmaker.render.WidgetRenderer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlin.math.roundToInt

/**
 * Draws every placed widget through the shared renderer and pushes the result to the launcher.
 *
 * Saving battery:
 * - A redraw is skipped when nothing visible changed. The project, the resolved values of every
 *   chip and rule it reads, the sizes and the scale mode together form a "signature" that is
 *   compared with the last draw.
 * - Callers decide when to draw (see [RefreshScheduler]). This class never schedules work itself.
 */
object WidgetUpdater {
    /** Widgets whose design shows the song's time, progress or lyric; the media listener redraws these every second. */
    private val ticking = java.util.concurrent.ConcurrentHashMap.newKeySet<Int>()
    val mediaTicking: Boolean get() = ticking.isNotEmpty()

    /** Widgets that are timers; [refreshTimers] redraws these while one runs. */
    private val timers = java.util.concurrent.ConcurrentHashMap.newKeySet<Int>()

    /** Redraws the timer widgets. Only those whose time, sand or turn changed are pushed again. */
    suspend fun refreshTimers(context: Context) {
        val ids = widgetIds(context).filter { it in timers }.toIntArray()
        if (ids.isNotEmpty()) update(context, ids, force = false)
    }

    /** Redraws the widgets that show [projectId], right away (after a timer tap). */
    suspend fun refreshProject(context: Context, projectId: String) {
        val library = ProjectLibraryImpl.get(context.applicationContext)
        val ids = widgetIds(context).filter { library.projectIdForWidget(it) == projectId }.toIntArray()
        if (ids.isNotEmpty()) update(context, ids, force = true)
    }

    /** Redraws only the widgets that show the song's time, progress or lyric. */
    fun refreshTicking(context: Context) {
        val ids = widgetIds(context).filter { it in ticking }.toIntArray()
        if (ids.isNotEmpty()) scope.launch { update(context, ids, force = false) }
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val mutex = Mutex()
    private val lastSignature = mutableMapOf<Int, Any>()
    const val MAX_TAP_SLOTS = 12
    /** Flip cards that can animate at once on the home screen (see widget_root.xml). */
    const val MAX_FLIP_CARDS = 6

    /** What each widget showed last, so a flip card can turn from its old face to the new one. */
    private val lastShown = mutableMapOf<Int, Pair<WidgetProject, DataSnapshot>>()
    private val flipTopIds = intArrayOf(R.id.flip_top_0, R.id.flip_top_1, R.id.flip_top_2, R.id.flip_top_3, R.id.flip_top_4, R.id.flip_top_5)
    private val flipTopImgIds = intArrayOf(R.id.flip_top_img_0, R.id.flip_top_img_1, R.id.flip_top_img_2, R.id.flip_top_img_3, R.id.flip_top_img_4, R.id.flip_top_img_5)
    private val flipBottomIds = intArrayOf(R.id.flip_bottom_0, R.id.flip_bottom_1, R.id.flip_bottom_2, R.id.flip_bottom_3, R.id.flip_bottom_4, R.id.flip_bottom_5)
    private val flipBottomImgIds = intArrayOf(R.id.flip_bottom_img_0, R.id.flip_bottom_img_1, R.id.flip_bottom_img_2, R.id.flip_bottom_img_3, R.id.flip_bottom_img_4, R.id.flip_bottom_img_5)

    private val slotIds = intArrayOf(
        R.id.tap_slot_0, R.id.tap_slot_1, R.id.tap_slot_2, R.id.tap_slot_3, R.id.tap_slot_4, R.id.tap_slot_5,
        R.id.tap_slot_6, R.id.tap_slot_7, R.id.tap_slot_8, R.id.tap_slot_9, R.id.tap_slot_10, R.id.tap_slot_11,
    )
    private val hitIds = intArrayOf(
        R.id.tap_hit_0, R.id.tap_hit_1, R.id.tap_hit_2, R.id.tap_hit_3, R.id.tap_hit_4, R.id.tap_hit_5,
        R.id.tap_hit_6, R.id.tap_hit_7, R.id.tap_hit_8, R.id.tap_hit_9, R.id.tap_hit_10, R.id.tap_hit_11,
    )

    fun widgetIds(context: Context): IntArray =
        AppWidgetManager.getInstance(context).getAppWidgetIds(ComponentName(context, StudioWidgetProvider::class.java))

    /** Redraws every placed widget. [force] skips the "nothing changed" check (used after edits). */
    fun refreshAll(context: Context, force: Boolean = false) {
        val ids = widgetIds(context)
        if (ids.isNotEmpty()) scope.launch { update(context, ids, force) }
    }

    fun forget(id: Int) {
        ticking -= id
        timers -= id
        synchronized(lastSignature) { lastSignature.remove(id) }
        synchronized(lastShown) { lastShown.remove(id) }
    }

    suspend fun update(context: Context, ids: IntArray, force: Boolean) = mutex.withLock {
        val app = context.applicationContext
        val mgr = AppWidgetManager.getInstance(app)
        val library = ProjectLibraryImpl.get(app)
        val notes = dev.widgetmaker.app.data.NoteBook.get(app)
        val renderer = WidgetRenderer(FileRenderAssets(AssetRepository.assetsDir(app)) { dev.widgetmaker.app.providers.phoneImage(it) }) // reuses Paints; one per pass
        // Sand that stays level as the phone tilts (only while a timer runs; see TimerService).
        val sway = dev.widgetmaker.render.PhoneSway.angle
        renderer.sway = sway
        // Each placed widget shows its own design. Designs shared by several widgets are read once.
        val loaded = mutableMapOf<String, Pair<WidgetProject, DataSnapshot>>()
        for (id in ids) {
            // Notes that show a notebook note carry its current text, so a change to it redraws.
            val bound = (library.projectForWidget(id) ?: Templates.blank()).let { it.copy(layers = it.layers.withNotes(notes::get)) }
            val (project, data) = loaded.getOrPut(bound.id) {
                val device = DeviceData.get(app)
                // Steps only update while something reads the sensor, so take a fresh reading for designs that show them.
                if (dev.widgetmaker.model.DataRef.Steps in DataUsage.refs(bound)) device.steps.readOnce()
                bound to device.snapshot(bound.state).withTimer(bound.timer)
            }
            if (DataUsage.ticksWithMedia(project)) ticking += id else ticking -= id
            if (project.timer != null) timers += id else timers -= id
            val values = DataUsage.signature(project, data)
            val opts = mgr.getAppWidgetOptions(id)
            val sizes = sizesDp(opts, project)
            val mode = WidgetSettings.scaleMode(app, id)
            val signature = listOf(
                values, sizes, mode, (data as? dev.widgetmaker.app.providers.DeviceSnapshot)?.media?.artKey,
                if (GlassBackdrop.usesFrost(project)) GlassBackdrop.signature(app, id) else null,
                if (dev.widgetmaker.model.Glasses.sways(project)) kotlin.math.round(sway) else null,
            )
            if (!force && synchronized(lastSignature) { lastSignature[id] } == signature) continue
            // Flip cards whose data changed since the last draw turn over (not after edits or resizes).
            val memory = FlipMemory(app)
            val prev = synchronized(lastShown) { lastShown[id] }?.takeIf { it.first == project }?.second ?: memory.recall(id, project, data)
            val flipping = if (!force && prev != null) Flips.changed(project, prev, data) else emptySet()
            // Cropped to what it draws, so empty space around a small card doesn't keep it small.
            val views = build(app, id, dev.widgetmaker.model.WidgetSize.trimmed(project), data, renderer, mode, sizes, prev, flipping)
            synchronized(lastShown) { lastShown[id] = project to data }
            memory.remember(id, project, data)
            mgr.updateAppWidget(id, views)
            synchronized(lastSignature) { lastSignature[id] = signature }
        }
    }

    /**
     * Sizes the launcher can show this widget at. Android 12+ lists them exactly. Older versions
     * give a portrait size (min width × max height) and a landscape size (max width × min height).
     */
    private fun sizesDp(o: Bundle, project: WidgetProject): List<SizeF> {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val list = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                o.getParcelableArrayList(AppWidgetManager.OPTION_APPWIDGET_SIZES, SizeF::class.java)
            } else {
                @Suppress("DEPRECATION") o.getParcelableArrayList(AppWidgetManager.OPTION_APPWIDGET_SIZES)
            }
            if (!list.isNullOrEmpty()) return list.distinct().take(8)
        }
        val minW = o.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 0).toFloat()
        val maxW = o.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH, 0).toFloat()
        val minH = o.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 0).toFloat()
        val maxH = o.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 0).toFloat()
        if (minW <= 0f || maxH <= 0f) return listOf(SizeF(project.width, project.height))
        return listOf(SizeF(minW, maxH), SizeF(maxW.coerceAtLeast(minW), minH.coerceAtLeast(1f))) // portrait, landscape
    }

    private fun build(
        context: Context, id: Int, project: WidgetProject, data: DataSnapshot,
        renderer: WidgetRenderer, mode: ScaleMode, sizes: List<SizeF>,
        old: DataSnapshot? = null, flipping: Set<String> = emptySet(), variants: Int = sizes.size,
    ): RemoteViews {
        if (mode == ScaleMode.Stretch) {
            // Each size gets the design spread out to its own shape, then drawn to fit.
            fun one(s: SizeF) = build(context, id, dev.widgetmaker.model.WidgetSize.stretchTo(project, s.width / s.height), data, renderer, ScaleMode.Fit, listOf(s), old, flipping, variants = sizes.size)
            return when {
                sizes.size == 1 -> one(sizes.single())
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> RemoteViews(sizes.associateWith { one(it) })
                else -> RemoteViews(one(sizes[1]), one(sizes[0]))
            }
        }
        val density = context.resources.displayMetrics.density
        // RemoteViews limit: about 1.5× the screen in bitmap memory, across all variants together.
        val dm = context.resources.displayMetrics
        val budget = ((dm.widthPixels.toLong() * dm.heightPixels * 1.2) / variants).toInt().coerceIn(200_000, 1_200_000)
        // Chosen tap actions first, then automatic ones (a clock opens the alarms, a date the calendar…).
        val chosen = TapTargets.collect(project, data).take(MAX_TAP_SLOTS)
        val targets = TapTargets.automatic(project, data).take(MAX_TAP_SLOTS - chosen.size) + chosen
        val whole = TapTargets.main(project)
        val frosted = GlassBackdrop.usesFrost(project)
        // Cards that turn over this time. Turned (rotated) cards just change, as they can't fold straight.
        val cards = if (old == null || flipping.isEmpty()) emptyList()
        else Flips.cards(project, data).filter { it.group.id in flipping && it.upright }.take(MAX_FLIP_CARDS)
        // Under the animation the widget shows each card halfway: new top half, old bottom half.
        val halfway = if (old == null) emptyMap() else cards.associate { it.group.id to FlipFrame(old, 0.5f) }
        // An hourglass starting a new glass: the launcher plays the turn-over, so the picture leaves it out.
        val glass = if (dev.widgetmaker.model.Glasses.turning(data)) dev.widgetmaker.model.Glasses.find(project, data).firstOrNull() else null

        val listed = listedNotes(project, data)

        fun variant(size: SizeF): RemoteViews {
            val w = (size.width * density).roundToInt().coerceAtLeast(1)
            val h = (size.height * density).roundToInt().coerceAtLeast(1)
            // Frosted layers blur the matching piece of the wallpaper, once we know where the widget sits.
            val backdrop = if (frosted) GlassBackdrop.forView(context, id, w, h, Placement.compute(mode, project.width, project.height, w.toFloat(), h.toFloat())) else null
            // A note becomes a scrolling list on top of the picture, so the picture leaves its text out.
            renderer.listedNotes = listed.map { it.id }.toSet()
            renderer.hidden = setOfNotNull(glass?.layer?.id)
            val r = try {
                BitmapRenderer.render(project, w, h, data, renderer, mode, maxPixels = budget, flips = halfway, backdrop = backdrop)
            } finally {
                renderer.listedNotes = emptySet()
                renderer.hidden = emptySet()
            }
            return RemoteViews(context.packageName, R.layout.widget_root).apply {
                val note = listed.firstOrNull()
                if (note == null) setViewVisibility(R.id.note_box, android.view.View.GONE) else noteList(context, id, project.id, note, r.placement, w, h, renderer)
                setImageViewBitmap(R.id.widget_image, r.bitmap)
                if (glass != null) {
                    // The old glass and the new one turn over together; the old one fades out as it goes.
                    val box = r.placement.map(glass.bounds)
                    for (v in intArrayOf(R.id.glass_turn_out, R.id.glass_turn)) setViewPadding(v, box.left.roundToInt().coerceIn(0, w), box.top.roundToInt().coerceIn(0, h), (w - box.right.roundToInt()).coerceIn(0, w), (h - box.bottom.roundToInt()).coerceIn(0, h))
                    val px = r.placement.scale * r.bitmap.width / w
                    setImageViewBitmap(R.id.glass_turn_old, BitmapRenderer.layerImage(glass, dev.widgetmaker.model.Glasses.still(data, turned = false), px, renderer))
                    setImageViewBitmap(R.id.glass_turn_img, BitmapRenderer.layerImage(glass, dev.widgetmaker.model.Glasses.still(data, turned = true), px, renderer))
                    for (v in intArrayOf(R.id.glass_turn_out, R.id.glass_turn)) {
                        setViewVisibility(v, android.view.View.VISIBLE)
                        setDisplayedChild(v, 0)
                        setDisplayedChild(v, 1)
                    }
                }
                // Empty space opens what the widget is mostly about; a widget with no data opens its design.
                setOnClickPendingIntent(R.id.widget_root, whole?.let { pendingFor(context, id, MAX_TAP_SLOTS, it, project, null) } ?: openEditor(context, id, project.id))
                // Flip cards: the old top half falls, then the new bottom half rises over the halfway image.
                val pxPerUnit = r.placement.scale * r.bitmap.width / w
                for (i in 0 until MAX_FLIP_CARDS) {
                    val c = cards.getOrNull(i)
                    if (c == null || old == null) {
                        setViewVisibility(flipTopIds[i], android.view.View.GONE)
                        setViewVisibility(flipBottomIds[i], android.view.View.GONE)
                        continue
                    }
                    val box = r.placement.map(c.bounds)
                    val hinge = r.placement.map(dev.widgetmaker.model.geometry.Rect(0f, c.hingeY, 0f, c.hingeY)).top.roundToInt().coerceIn(0, h)
                    val left = box.left.roundToInt().coerceIn(0, w)
                    val right = (w - box.right.roundToInt()).coerceIn(0, w)
                    setViewPadding(flipTopIds[i], left, box.top.roundToInt().coerceIn(0, h), right, h - hinge)
                    setViewPadding(flipBottomIds[i], left, hinge, right, (h - box.bottom.roundToInt()).coerceIn(0, h))
                    setImageViewBitmap(flipTopImgIds[i], BitmapRenderer.flipHalf(c, old, pxPerUnit, top = true, renderer))
                    setImageViewBitmap(flipBottomImgIds[i], BitmapRenderer.flipHalf(c, data, pxPerUnit, top = false, renderer))
                    for (flipper in intArrayOf(flipTopIds[i], flipBottomIds[i])) {
                        setViewVisibility(flipper, android.view.View.VISIBLE)
                        // Showing the empty child first makes the next switch animate, even on a fresh view.
                        setDisplayedChild(flipper, 0)
                        setDisplayedChild(flipper, 1)
                    }
                }
                for (i in 0 until MAX_TAP_SLOTS) {
                    val t = targets.getOrNull(i)
                    val pi = t?.let { pendingFor(context, id, i, it.action, project, it.layerId) }
                    if (t == null || pi == null) {
                        setViewVisibility(slotIds[i], android.view.View.GONE)
                        continue
                    }
                    val px = r.placement.map(t.bounds)
                    setViewVisibility(slotIds[i], android.view.View.VISIBLE)
                    setViewPadding(
                        slotIds[i],
                        px.left.roundToInt().coerceIn(0, w), px.top.roundToInt().coerceIn(0, h),
                        (w - px.right).roundToInt().coerceIn(0, w), (h - px.bottom).roundToInt().coerceIn(0, h),
                    )
                    setOnClickPendingIntent(hitIds[i], pi)
                }
            }
        }

        return when {
            sizes.size == 1 -> variant(sizes.single())
            // Note rows are many pictures, so a widget with a note keeps to two sizes.
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> RemoteViews(sizes.take(if (listed.isEmpty()) sizes.size else 2).associateWith { variant(it) })
            else -> RemoteViews(variant(sizes[1]), variant(sizes[0])) // (landscape, portrait)
        }
    }

    /**
     * Notes shown as a scrolling list: the first visible, unrotated notes layer at the top level.
     * Needs Android 12 for lists without a service; older versions keep the note in the picture.
     */
    private fun listedNotes(project: WidgetProject, data: DataSnapshot): List<Layer.Notes> {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return emptyList()
        return project.layers.map { RuleEngine.apply(it, data) }
            .filterIsInstance<Layer.Notes>().filter { it.visible && it.opacity > 0f && it.frame.rotation == 0f }.take(1)
    }

    /** Puts [note]'s lines in the scrolling list over its place in the widget. */
    private fun RemoteViews.noteList(
        context: Context, widgetId: Int, projectId: String, note: Layer.Notes,
        placement: Placement, w: Int, h: Int, renderer: WidgetRenderer,
    ) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return
        val f = note.frame
        val box = placement.map(Rect(f.x, f.y, f.x + f.width, f.y + f.height))
        setViewVisibility(R.id.note_box, android.view.View.VISIBLE)
        setViewPadding(
            R.id.note_box,
            box.left.roundToInt().coerceIn(0, w), box.top.roundToInt().coerceIn(0, h),
            (w - box.right).roundToInt().coerceIn(0, w), (h - box.bottom).roundToInt().coerceIn(0, h),
        )
        // Rows are pictures; keep them sharp but within the launcher's memory for widget updates.
        val rowsHeight = renderer.notes.rows(note, f.width).sumOf { it.height.toDouble() }.toFloat().coerceAtLeast(1f)
        val ppu = minOf(placement.scale, kotlin.math.sqrt(450_000f / (f.width * rowsHeight)), 3f).coerceAtLeast(0.5f)
        val items = RemoteViews.RemoteCollectionItems.Builder().setHasStableIds(true).setViewTypeCount(1)
        val rowPictures = renderer.notes.rowBitmaps(note, ppu)
        // Clear space under the last line, so a tap below the list still opens the note.
        val filled = rowPictures.sumOf { it.second.height }
        val rest = (f.height * ppu).roundToInt() - filled
        val filler = if (rest > 4 && rowPictures.isNotEmpty()) android.graphics.Bitmap.createBitmap(rowPictures[0].second.width, rest, android.graphics.Bitmap.Config.ALPHA_8) else null
        for ((row, bmp) in rowPictures) {
            val rv = RemoteViews(context.packageName, R.layout.note_row)
            rv.setImageViewBitmap(R.id.note_row_img, bmp)
            // Checklist rows tick; any other row opens the note.
            val fill = if (row.kind == LineKind.Check) Intent().putExtra(StudioWidgetProvider.EXTRA_LAYER, note.id).putExtra(StudioWidgetProvider.EXTRA_LINE, row.index)
            else Intent().putExtra(StudioWidgetProvider.EXTRA_LAYER, note.id).putExtra(NoteTapActivity.EXTRA_OPEN, true)
            rv.setOnClickFillInIntent(R.id.note_row_img, fill)
            items.addItem(row.index.toLong(), rv)
        }
        if (filler != null) {
            val rv = RemoteViews(context.packageName, R.layout.note_row)
            rv.setImageViewBitmap(R.id.note_row_img, filler)
            rv.setOnClickFillInIntent(R.id.note_row_img, Intent().putExtra(StudioWidgetProvider.EXTRA_LAYER, note.id).putExtra(NoteTapActivity.EXTRA_OPEN, true))
            items.addItem(Long.MAX_VALUE, rv)
        }
        setRemoteAdapter(R.id.note_list, items.build())
        setPendingIntentTemplate(
            R.id.note_list,
            PendingIntent.getActivity(
                context, widgetId * 100 + 90,
                Intent(context, NoteTapActivity::class.java).putExtra(StudioWidgetProvider.EXTRA_PROJECT, projectId)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_ANIMATION),
                PendingIntent.FLAG_MUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            ),
        )
    }

    /**
     * Tapping the widget opens its design. Mutable (the intent is explicit, to this app) so Android
     * can add the tapped widget's on-screen bounds, which line frosted glass up with the wallpaper.
     */
    private fun openEditor(context: Context, widgetId: Int, projectId: String): PendingIntent = PendingIntent.getActivity(
        context, widgetId * 100,
        Intent(context, MainActivity::class.java)
            .putExtra(MainActivity.EXTRA_PROJECT, projectId).putExtra(MainActivity.EXTRA_WIDGET, widgetId)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
        PendingIntent.FLAG_MUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    /**
     * What a tap does on the home screen. [layerId] is the tapped layer; a note tap needs it to
     * open the right note, or to choose one when the layer shows none yet.
     */
    private fun pendingFor(context: Context, widgetId: Int, slot: Int, action: TapAction, project: WidgetProject, layerId: String?): PendingIntent? {
        val projectId = project.id
        val request = widgetId * 100 + slot + 1
        val flags = PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        return when (action) {
            is TapAction.LaunchApp -> context.packageManager.getLaunchIntentForPackage(action.packageName)
                ?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                ?.let { PendingIntent.getActivity(context, request, it, flags) }
            TapAction.OpenEditor -> openEditor(context, widgetId, projectId)
            TapAction.OpenNote -> {
                val layer = project.layers.allNotes().let { all -> all.firstOrNull { it.id == layerId } ?: all.firstOrNull() } ?: return null
                PendingIntent.getActivity(context, request, NoteTapActivity.openIntent(context, projectId, layer), flags)
            }
            is TapAction.ToggleState -> PendingIntent.getBroadcast(
                context, request,
                Intent(context, StudioWidgetProvider::class.java).setAction(StudioWidgetProvider.ACTION_TOGGLE).putExtra(StudioWidgetProvider.EXTRA_KEY, action.key).putExtra(StudioWidgetProvider.EXTRA_PROJECT, projectId),
                flags,
            )
            is TapAction.OpenSystem -> PendingIntent.getActivity(context, request, SystemIntents.forTarget(context, action.target).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK), flags)
            TapAction.Flashlight -> PendingIntent.getBroadcast(
                context, request, Intent(context, StudioWidgetProvider::class.java).setAction(StudioWidgetProvider.ACTION_TORCH), flags,
            )
            TapAction.Seek -> PendingIntent.getActivity(context, request, Intent(context, SeekActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK), flags)
            TapAction.DataPlan -> PendingIntent.getActivity(context, request, Intent(context, DataPlanActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK), flags)
            TapAction.WaterPlan -> PendingIntent.getActivity(context, request, dev.widgetmaker.app.water.WaterActivity.intent(context), flags)
            // Before the goal and reminders are chosen, the button opens the setup too.
            TapAction.WaterDrink -> if (dev.widgetmaker.app.water.WaterLog.get(context).isSetUp) dev.widgetmaker.app.water.WaterReminders.drinkIntent(context, request)
                else PendingIntent.getActivity(context, request, dev.widgetmaker.app.water.WaterActivity.intent(context), flags)
            TapAction.WaterUndo -> if (dev.widgetmaker.app.water.WaterLog.get(context).isSetUp) dev.widgetmaker.app.water.WaterReminders.undoIntent(context, request)
                else PendingIntent.getActivity(context, request, dev.widgetmaker.app.water.WaterActivity.intent(context), flags)
            TapAction.NextFact -> PendingIntent.getBroadcast(
                context, request, Intent(context, StudioWidgetProvider::class.java).setAction(StudioWidgetProvider.ACTION_FACT), flags,
            )
            is TapAction.Timer -> {
                // A timer that isn't set yet has nothing to start: its play key opens the setup too.
                val setup = action.command == dev.widgetmaker.model.TimerCommand.Setup ||
                    (action.command == dev.widgetmaker.model.TimerCommand.Toggle && (project.timer?.setSec ?: 0) <= 0)
                if (setup) PendingIntent.getActivity(context, request, dev.widgetmaker.app.timer.TimerSetupActivity.intent(context, projectId), flags)
                else PendingIntent.getBroadcast(
                    context, request,
                    Intent(context, StudioWidgetProvider::class.java).setAction(StudioWidgetProvider.ACTION_TIMER).putExtra(StudioWidgetProvider.EXTRA_KEY, action.command.name).putExtra(StudioWidgetProvider.EXTRA_PROJECT, projectId),
                    flags,
                )
            }
            is TapAction.Media -> PendingIntent.getBroadcast(
                context, request,
                Intent(context, StudioWidgetProvider::class.java).setAction(StudioWidgetProvider.ACTION_MEDIA).putExtra(StudioWidgetProvider.EXTRA_KEY, action.command.name),
                flags,
            )
        }
    }
}
