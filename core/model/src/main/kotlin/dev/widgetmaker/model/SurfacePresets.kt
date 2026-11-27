package dev.widgetmaker.model

/**
 * Each preset expands into ordinary fill, stroke and shadow values, so it needs no special
 * renderer code and the user can still tweak every property afterwards.
 */
object SurfacePresets {
    fun apply(layer: Layer.Shape, preset: SurfacePreset, accent: Argb = Argb.hex(0xFF6C5CE7)): Layer.Shape = when (preset) {
        SurfacePreset.FrostedGlass -> layer.copy(
            fill = Fill.Linear(
                listOf(ColorStop(0f, Argb.hex(0x59FFFFFF)), ColorStop(1f, Argb.hex(0x1FFFFFFF))),
                angle = 135f,
            ),
            stroke = Stroke(1f, Fill.Linear(listOf(ColorStop(0f, Argb.hex(0x99FFFFFF)), ColorStop(1f, Argb.hex(0x1AFFFFFF))), 135f)),
            shadows = listOf(Shadow(Argb.hex(0x26000000), 0f, 8f, 24f)),
            surface = preset,
        )
        SurfacePreset.SoftShadowCard -> layer.copy(
            fill = Fill.Solid(Argb.White),
            stroke = null,
            shadows = listOf(
                Shadow(Argb.hex(0x14000000), 0f, 1f, 3f),
                Shadow(Argb.hex(0x1F000000), 0f, 10f, 28f, spread = -4f),
            ),
            surface = preset,
        )
        SurfacePreset.Neumorphic -> layer.copy(
            fill = Fill.Solid(Argb.hex(0xFFE6E9EF)),
            stroke = null,
            shadows = listOf(
                Shadow(Argb.hex(0xFFFFFFFF), -6f, -6f, 14f),
                Shadow(Argb.hex(0x40A3B1C6), 6f, 6f, 14f),
            ),
            surface = preset,
        )
        SurfacePreset.CrispOutline -> layer.copy(
            fill = Fill.Solid(Argb.Transparent),
            stroke = Stroke(2f, Fill.Solid(Argb.White), StrokeAlign.Inside),
            shadows = emptyList(),
            surface = preset,
        )
        SurfacePreset.LinearGradient -> layer.copy(
            fill = Fill.Linear(listOf(ColorStop(0f, accent), ColorStop(1f, Argb.hex(0xFF00B894))), angle = 45f),
            stroke = null,
            shadows = listOf(Shadow(accent.withAlpha(0.35f), 0f, 8f, 20f)),
            surface = preset,
        )
        SurfacePreset.MeshGradient -> layer.copy(
            fill = Fill.Mesh(
                columns = 2, rows = 2,
                colors = listOf(Argb.hex(0xFFFF7675), Argb.hex(0xFFFDCB6E), Argb.hex(0xFF6C5CE7), Argb.hex(0xFF00CEC9)),
            ),
            stroke = null,
            shadows = emptyList(),
            surface = preset,
        )
        // Soft, squishy clay: a pastel fill lit from the top left, shaded inside the bottom right.
        SurfacePreset.Clay -> layer.copy(
            fill = Fill.Linear(listOf(ColorStop(0f, Argb.hex(0xFFFBE3E9)), ColorStop(1f, Argb.hex(0xFFF2C9D4))), angle = 120f),
            stroke = null,
            shadows = listOf(
                Shadow(Argb.hex(0x40B0707F), 4f, 10f, 20f),
                Shadow(Argb.hex(0xE6FFFFFF), -4f, -4f, 8f, inside = true),
                Shadow(Argb.hex(0x40B06A7C), 4f, 6f, 10f, inside = true),
            ),
            surface = preset,
        )
        // A glowing neon tube around a midnight panel.
        SurfacePreset.NeonTube -> layer.copy(
            fill = Fill.Linear(listOf(ColorStop(0f, Argb.hex(0xF2160D33)), ColorStop(1f, Argb.hex(0xF20A0820))), angle = 120f),
            stroke = Stroke(2f, Fill.Solid(Argb.hex(0xFFFF4FF0)), StrokeAlign.Center),
            shadows = listOf(Shadow(Argb.hex(0x99FF3DF0), 0f, 0f, 14f), Shadow(Argb.hex(0x66FF3DF0), 0f, 0f, 10f, inside = true)),
            surface = preset,
        )
        // Loud and flat: one bright color, no shadow.
        SurfacePreset.Pop -> layer.copy(fill = Fill.Solid(Argb.hex(0xFFFFD400)), stroke = null, shadows = emptyList(), surface = preset)
        // Matte black with a hairline edge, for dot-matrix type.
        SurfacePreset.DotMatrix -> layer.copy(
            fill = Fill.Solid(Argb.hex(0xFF111111)),
            stroke = Stroke(1f, Fill.Solid(Argb.hex(0x24FFFFFF)), StrokeAlign.Inside),
            shadows = emptyList(),
            surface = preset,
        )
    }
}
