package dev.widgetmaker.render

import dev.widgetmaker.model.DataSnapshot

/**
 * One moment of a flip card turning over, from what it showed in [old] to the current data.
 * [progress] 0 is before the flip; 0.5 is when the old top half has folded flat; 1 is done.
 */
class FlipFrame(val old: DataSnapshot, val progress: Float)
