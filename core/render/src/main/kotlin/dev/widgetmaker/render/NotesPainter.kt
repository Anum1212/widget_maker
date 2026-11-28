package dev.widgetmaker.render

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.text.Layout
import android.text.SpannableString
import android.text.Spanned
import android.text.StaticLayout
import android.text.TextPaint
import android.text.style.AbsoluteSizeSpan
import android.text.style.ForegroundColorSpan
import android.text.style.MetricAffectingSpan
import android.text.style.StrikethroughSpan
import android.text.style.UnderlineSpan
import dev.widgetmaker.model.Layer
import dev.widgetmaker.model.LineKind
import kotlin.math.ceil

/** Sets a whole typeface (family, weight and slant together), so bundled fonts get true bold and italic. */
private class TypefaceSpan2(private val face: Typeface) : MetricAffectingSpan() {
    override fun updateDrawState(tp: TextPaint) { tp.typeface = face }
    override fun updateMeasureState(tp: TextPaint) { tp.typeface = face }
}

/**
 * Lays out and draws a notes layer one line at a time: bullets, numbers and checkboxes in the
 * accent color, then the rich text, wrapped to the width. Sizes are in design units.
 */
class NotesPainter(private val assets: RenderAssets) {
    /** One laid-out line of a note. [height] includes the gap below it. */
    class Row(val index: Int, val kind: LineKind, val checked: Boolean, val number: Int, val indent: Float, val layout: StaticLayout, val height: Float)

    /**
     * Finds a notebook note by id. Layers that show one draw its current text, so the editor,
     * the gallery and the home screen all agree. The app sets this once at startup.
     */
    var lookup: (String) -> dev.widgetmaker.model.Note? = { notebook(it) }

    companion object {
        /** The app's notebook, shared by every renderer. */
        @Volatile var notebook: (String) -> dev.widgetmaker.model.Note? = { null }
    }

    /** What [l] shows right now. */
    fun docOf(l: Layer.Notes): dev.widgetmaker.model.NoteDoc = l.noteId?.let(lookup)?.shown() ?: l.doc

    private val paint = TextPaint(Paint.ANTI_ALIAS_FLAG)
    private val mark = Paint(Paint.ANTI_ALIAS_FLAG)

    fun rows(l: Layer.Notes, width: Float): List<Row> {
        val doc = docOf(l)
        val texts = doc.lineTexts()
        var number = 0
        return texts.indices.map { i ->
            val line = doc.line(i)
            number = if (line.kind == LineKind.Number) number + 1 else 0
            val heading = line.kind == LineKind.Heading
            val indent = when (line.kind) {
                LineKind.Bullet, LineKind.Number, LineKind.Check -> l.size * 1.7f
                else -> 0f
            }
            val base = if (heading) l.size * 1.35f else l.size
            val text = SpannableString(texts[i])
            for (r in doc.runsForLine(i)) {
                if (r.end <= r.start) continue
                val s = r.style
                val face = assets.typeface(s.font ?: l.font, if (s.bold || heading) 700 else 400, s.italic)
                text.setSpan(TypefaceSpan2(face), r.start, r.end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                if (s.underline) text.setSpan(UnderlineSpan(), r.start, r.end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                if (s.strike) text.setSpan(StrikethroughSpan(), r.start, r.end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                s.color?.let { text.setSpan(ForegroundColorSpan(it.value), r.start, r.end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE) }
                s.size?.let { text.setSpan(AbsoluteSizeSpan(ceil(if (heading) it * 1.35f else it).toInt()), r.start, r.end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE) }
            }
            val done = line.kind == LineKind.Check && line.checked
            if (done && l.strikeChecked && text.isNotEmpty()) text.setSpan(StrikethroughSpan(), 0, text.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            paint.textSize = base
            paint.typeface = assets.typeface(l.font, if (heading) 700 else 400, false)
            paint.color = l.color.value
            val w = (width - indent).toInt().coerceAtLeast(1)
            val layout = StaticLayout.Builder.obtain(text, 0, text.length, TextPaint(paint), w)
                .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                .setLineSpacing(0f, l.lineSpacing)
                .setIncludePad(false)
                .build()
            Row(i, line.kind, line.checked, number, indent, layout, layout.height + l.size * (if (heading) 0.45f else 0.3f))
        }
    }

    /** Draws [row] with its top at y = 0. */
    fun drawRow(canvas: Canvas, l: Layer.Notes, row: Row) {
        val lay = row.layout
        val mid = if (lay.lineCount > 0) (lay.getLineTop(0) + lay.getLineBottom(0)) / 2f else l.size / 2f
        val faded = row.kind == LineKind.Check && row.checked && l.strikeChecked
        mark.color = l.accent.value
        when (row.kind) {
            LineKind.Bullet -> {
                mark.style = Paint.Style.FILL
                canvas.drawCircle(row.indent * 0.38f, mid, l.size * 0.17f, mark)
            }
            LineKind.Number -> {
                paint.textSize = l.size
                paint.typeface = assets.typeface(l.font, 700, false)
                paint.color = l.accent.value
                val label = "${row.number}."
                canvas.drawText(label, row.indent * 0.62f - paint.measureText(label) / 2f, lay.getLineBaseline(0).toFloat(), paint)
            }
            LineKind.Check -> {
                val s = l.size * 0.92f
                val box = RectF(row.indent * 0.38f - s / 2f, mid - s / 2f, row.indent * 0.38f + s / 2f, mid + s / 2f)
                val r = s * 0.28f
                if (row.checked) {
                    mark.style = Paint.Style.FILL
                    canvas.drawRoundRect(box, r, r, mark)
                    mark.color = 0xFFFFFFFF.toInt()
                    mark.style = Paint.Style.STROKE
                    mark.strokeWidth = s * 0.14f
                    mark.strokeCap = Paint.Cap.ROUND
                    mark.strokeJoin = Paint.Join.ROUND
                    canvas.drawPath(Path().apply {
                        moveTo(box.left + s * 0.24f, box.top + s * 0.52f)
                        lineTo(box.left + s * 0.43f, box.top + s * 0.7f)
                        lineTo(box.left + s * 0.77f, box.top + s * 0.32f)
                    }, mark)
                } else {
                    mark.style = Paint.Style.STROKE
                    mark.strokeWidth = s * 0.11f
                    box.inset(mark.strokeWidth / 2f, mark.strokeWidth / 2f)
                    canvas.drawRoundRect(box, r, r, mark)
                }
            }
            else -> Unit
        }
        val save = if (faded) canvas.saveLayerAlpha(null, 120) else canvas.save()
        canvas.translate(row.indent, 0f)
        lay.draw(canvas)
        canvas.restoreToCount(save)
    }

    /** The whole note from the top, clipped to the layer. */
    fun draw(canvas: Canvas, l: Layer.Notes) {
        val w = l.frame.width
        val h = l.frame.height
        val save = canvas.save()
        canvas.clipRect(0f, 0f, w, h)
        var y = 0f
        for (row in rows(l, w)) {
            if (y > h) break
            val s = canvas.save()
            canvas.translate(0f, y)
            drawRow(canvas, l, row)
            canvas.restoreToCount(s)
            y += row.height
        }
        canvas.restoreToCount(save)
    }

    /** Each line as its own picture, [pxPerUnit] pixels per design unit, for a scrolling list on the home screen. */
    fun rowBitmaps(l: Layer.Notes, pxPerUnit: Float, maxRows: Int = 60): List<Pair<Row, Bitmap>> {
        val w = l.frame.width
        return rows(l, w).take(maxRows).map { row ->
            val bmp = Bitmap.createBitmap(
                ceil(w * pxPerUnit).toInt().coerceAtLeast(1), ceil(row.height * pxPerUnit).toInt().coerceAtLeast(1), Bitmap.Config.ARGB_8888,
            )
            val c = Canvas(bmp)
            c.scale(pxPerUnit, pxPerUnit)
            drawRow(c, l, row)
            row to bmp
        }
    }
}
