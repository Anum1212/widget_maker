package dev.widgetmaker.model

import dev.widgetmaker.model.geometry.Frame
import kotlin.math.abs

/**
 * Widget sizes in launcher cells, 1×1 up to 4×4. One cell is [CELL] design units, so a 4×2
 * widget is a 320×160 canvas.
 */
object WidgetSize {
    const val CELL = 80f
    const val MAX = 4

    /** An empty design of [columns]×[rows] cells. */
    fun blank(columns: Int, rows: Int): WidgetProject {
        val c = columns.coerceIn(1, MAX)
        val r = rows.coerceIn(1, MAX)
        return WidgetProject(id = newId(), name = "Blank widget", width = c * CELL, height = r * CELL, gridColumns = c, gridRows = r)
    }

    /**
     * The same design at a new size. Layers keep their own size and keep their place
     * proportionally (something on the right edge stays on the right edge). A layer that
     * spans the whole width or height, like a background card, stretches and keeps its margins.
     */
    fun resize(project: WidgetProject, columns: Int, rows: Int): WidgetProject {
        val c = columns.coerceIn(1, MAX)
        val r = rows.coerceIn(1, MAX)
        val w0 = project.width
        val h0 = project.height
        val w1 = c * CELL
        val h1 = r * CELL
        if (w0 == w1 && h0 == h1) return project.copy(gridColumns = c, gridRows = r)
        val layers = project.layers.map { l ->
            val f = l.frame
            val (x, w) = axis(f.x, f.width, w0, w1)
            val (y, h) = axis(f.y, f.height, h0, h1)
            val nf = f.copy(x = x, y = y, width = w, height = h)
            l.resizedTo(nf)
        }
        return project.copy(width = w1, height = h1, gridColumns = c, gridRows = r, layers = layers)
    }

    /** New start and length along one axis when the canvas goes from [from] to [to]. */
    private fun axis(start: Float, length: Float, from: Float, to: Float): Pair<Float, Float> {
        val end = start + length
        val margin = 0.12f * from
        // Spans the canvas: stretch, keeping the margins at each side.
        if (start <= margin && end >= from - margin && length >= from * 0.6f) {
            val right = from - end
            return start to (to - start - right).coerceAtLeast(4f)
        }
        // Otherwise keep the size and move the center proportionally, then keep it on the canvas if it fits.
        val center = (start + length / 2f) * to / from
        var s = center - length / 2f
        if (length <= to) s = s.coerceIn(0f, to - length)
        return (if (abs(s - start) < 0.01f) start else s) to length
    }
}
