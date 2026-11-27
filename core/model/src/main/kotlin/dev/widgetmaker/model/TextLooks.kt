package dev.widgetmaker.model

/**
 * One-tap text looks. Each one only sets the outline and shadows (and for Neon and Outline, the
 * fill), so the font, size and everything else stay as they are, and every value stays editable.
 */
enum class TextLook(val label: String) {
    Plain("Plain"), Soft("Soft shadow"), Neon("Neon"), Glow("Glow"), Outline("Outline"),
    Pop("Pop"), Long("Long shadow"), Clay("Clay"), Emboss("Emboss"),
}

object TextLooks {
    /** The main color of a fill: the solid color, or the first gradient stop. */
    fun mainColor(fill: Fill): Argb = when (fill) {
        is Fill.Solid -> fill.color
        is Fill.Linear -> fill.stops.firstOrNull()?.color ?: Argb.White
        is Fill.Radial -> fill.stops.firstOrNull()?.color ?: Argb.White
        is Fill.Sweep -> fill.stops.firstOrNull()?.color ?: Argb.White
        is Fill.Mesh -> fill.colors.firstOrNull() ?: Argb.White
    }

    /** Mixes [c] toward white by [t] (0..1), keeping its alpha. */
    fun lighten(c: Argb, t: Float): Argb = Argb.rgb(
        (c.red + (255 - c.red) * t).toInt(), (c.green + (255 - c.green) * t).toInt(), (c.blue + (255 - c.blue) * t).toInt(), c.alpha,
    )

    fun apply(style: TextStyleSpec, look: TextLook, color: Argb = mainColor(style.fill).let { if (it.alpha == 0) Argb.White else it }): TextStyleSpec {
        val solid = color.withAlpha(1f)
        return when (look) {
            TextLook.Plain -> style.copy(stroke = null, shadows = emptyList())
            TextLook.Soft -> style.copy(stroke = null, shadows = listOf(Shadow(Argb.hex(0x59000000), 0f, 3f, 8f)))
            // A glowing tube: near-white core, a thin colored edge and three widening halos.
            TextLook.Neon -> style.copy(
                fill = Fill.Solid(lighten(solid, 0.75f)),
                stroke = Stroke(1.2f, Fill.Solid(solid), StrokeAlign.Outside),
                shadows = listOf(Shadow(solid.withAlpha(0.95f), 0f, 0f, 4f), Shadow(solid.withAlpha(0.75f), 0f, 0f, 12f), Shadow(solid.withAlpha(0.55f), 0f, 0f, 28f)),
            )
            TextLook.Glow -> style.copy(stroke = null, shadows = listOf(Shadow(solid.withAlpha(0.8f), 0f, 0f, 10f), Shadow(solid.withAlpha(0.4f), 0f, 0f, 24f)))
            TextLook.Outline -> style.copy(fill = Fill.Solid(Argb.Transparent), stroke = Stroke(2f, Fill.Solid(solid), StrokeAlign.Center), shadows = emptyList())
            // Bold pop: a hard, offset shadow in near-black.
            TextLook.Pop -> style.copy(stroke = null, shadows = listOf(Shadow(Argb.hex(0xFF1A1A1A), 4f, 4f, 0f)))
            TextLook.Long -> style.copy(stroke = null, shadows = (1..10).map { i -> Shadow(Argb.hex(0x14000000), i * 1.2f, i * 1.2f, 0f) })
            // Soft and puffy: a light edge up-left, a gentle shade down-right.
            TextLook.Clay -> style.copy(
                stroke = null,
                shadows = listOf(Shadow(Argb.hex(0x33000000), 2f, 4f, 8f), Shadow(Argb.hex(0x99FFFFFF), -1.5f, -1.5f, 2f)),
            )
            TextLook.Emboss -> style.copy(
                stroke = null,
                shadows = listOf(Shadow(Argb.hex(0xB3FFFFFF), 1f, 1f, 0f), Shadow(Argb.hex(0x66000000), -1f, -1f, 0f)),
            )
        }
    }
}
