package dev.widgetmaker.model

import dev.widgetmaker.model.MixKit.Bat
import dev.widgetmaker.model.MixKit.Battery
import dev.widgetmaker.model.MixKit.L
import dev.widgetmaker.model.MixKit.P
import dev.widgetmaker.model.MixKit.R
import dev.widgetmaker.model.MixKit.ic
import dev.widgetmaker.model.MixKit.lin
import dev.widgetmaker.model.MixKit.r
import dev.widgetmaker.model.MixKit.s
import dev.widgetmaker.model.MixKit.t
import dev.widgetmaker.model.geometry.Frame

/**
 * The Gauges set: one gauge each, as a line, a circle or a half circle, in ten looks.
 * They are drawn for the battery; when one is added the app asks what it should show
 * (battery, RAM, storage, earbuds, phone heat or daylight) and points it there ([Gauge.retarget]).
 */
internal object GaugeSet {
    private val src = GaugeSource.Battery

    /** One look, worn the same way by the line, the circle and the half circle. */
    private class Look(
        val key: String,
        val name: String,
        val card: (w: Float, h: Float) -> Layer,
        val ink: Long,
        val dim: Long,
        val fill: Fill,
        val track: Fill?,
        val font: String,
        val line: ProgressStyle,
        val ring: ProgressStyle.Ring,
        val half: ProgressStyle.Ring,
        val glow: Float = 0f,
        /** Red / orange / green by level, on the gauge and the number. */
        val levels: Boolean = false,
        val numberWeight: Int = 600,
        /** The circle's fill, when it needs to differ (a gradient that runs around it). */
        val ringFill: Fill? = null,
    )

    private fun solidCard(col: Long, rd: Float = 28f) = { w: Float, h: Float -> r(0f, 0f, w, h, s(col), rd, name = "Card") }

    private val looks = listOf(
        Look(
            "plain", "Plain", solidCard(0xFFFFFFFF), ink = 0xFF111111, dim = 0xFF8A8A8E,
            fill = s(0xFF111111), track = s(0xFFECECEC), font = "inter",
            line = ProgressStyle.Line(thickness = 10f),
            ring = ProgressStyle.Ring(thickness = 12f),
            half = ProgressStyle.Ring(thickness = 12f, startAngle = 180f, sweep = 180f),
        ),
        Look(
            "dotted", "Dotted", solidCard(0xFFEAF1FF), ink = 0xFF16306E, dim = 0xFF5D74A8,
            fill = s(0xFF2F6BFF), track = s(0x332F6BFF), font = "figtree",
            line = ProgressStyle.Line(thickness = 11f, pattern = ProgressPattern.Dots, count = 18),
            ring = ProgressStyle.Ring(thickness = 9f, pattern = ProgressPattern.Dots, count = 28),
            half = ProgressStyle.Ring(thickness = 11f, startAngle = 180f, sweep = 180f, pattern = ProgressPattern.Dots, count = 15),
        ),
        Look(
            "curvy", "Curvy", solidCard(0xFFE2F6EC), ink = 0xFF0E3B2C, dim = 0xFF4E8A73,
            fill = s(0xFF0FAF7F), track = s(0x330FAF7F), font = "fredoka",
            line = ProgressStyle.Line(thickness = 6f, wave = 6f, waves = 7f),
            ring = ProgressStyle.Ring(thickness = 6f, wave = 4f, waves = 14f),
            half = ProgressStyle.Ring(thickness = 6f, startAngle = 180f, sweep = 180f, wave = 4f, waves = 16f),
        ),
        Look(
            "neon", "Neon", solidCard(0xFF07060F), ink = 0xFF7DF9FF, dim = 0xFFFF4FD8,
            fill = s(0xFF00E5FF), track = s(0x2600E5FF), font = "tiltneon", glow = 10f, numberWeight = 400,
            line = ProgressStyle.Line(thickness = 5f),
            ring = ProgressStyle.Ring(thickness = 6f),
            half = ProgressStyle.Ring(thickness = 6f, startAngle = 180f, sweep = 180f),
        ),
        Look(
            "frosted", "Frosted", { w, h -> Glass.frostedLook(r(0f, 0f, w, h, null, 28f, name = "Frosted card")) },
            ink = 0xFFFFFFFF, dim = 0xCCFFFFFF, fill = s(0xFFFFFFFF), track = s(0x40FFFFFF), font = "outfit",
            line = ProgressStyle.Line(thickness = 10f),
            ring = ProgressStyle.Ring(thickness = 11f),
            half = ProgressStyle.Ring(thickness = 12f, startAngle = 180f, sweep = 180f),
        ),
        Look(
            "material", "Material You", solidCard(0xFFF3EDF7, 32f), ink = 0xFF1D1B20, dim = 0xFF625B71,
            fill = s(0xFF6750A4), track = s(0xFFE8DEF8), font = "dmsans",
            line = ProgressStyle.Line(thickness = 14f),
            ring = ProgressStyle.Ring(thickness = 16f),
            half = ProgressStyle.Ring(thickness = 18f, startAngle = 180f, sweep = 180f),
        ),
        Look(
            "dashed", "Dashed", solidCard(0xFF1A1C21), ink = 0xFFFFFFFF, dim = 0x99FFFFFF,
            fill = s(Gauge.RED), track = s(0x24FFFFFF), font = "spacegrotesk", levels = true,
            line = ProgressStyle.Line(thickness = 12f, roundCaps = false, pattern = ProgressPattern.Dashes, count = 14),
            ring = ProgressStyle.Ring(thickness = 12f, roundCaps = false, pattern = ProgressPattern.Dashes, count = 24),
            half = ProgressStyle.Ring(thickness = 16f, startAngle = 180f, sweep = 180f, roundCaps = false, pattern = ProgressPattern.Dashes, count = 12),
        ),
        Look(
            "gradient", "Gradient", solidCard(0xFF11162B), ink = 0xFFFFFFFF, dim = 0x99FFFFFF,
            fill = lin(0xFFFF5F6D, 0xFFFFC371, 0f), track = s(0x1FFFFFFF), font = "sora",
            ringFill = Fill.Sweep(listOf(ColorStop(0f, Argb.hex(0xFFFF5F6D)), ColorStop(0.5f, Argb.hex(0xFFFFC371)), ColorStop(1f, Argb.hex(0xFFFF5F6D)))),
            line = ProgressStyle.Line(thickness = 12f),
            ring = ProgressStyle.Ring(thickness = 12f),
            half = ProgressStyle.Ring(thickness = 14f, startAngle = 180f, sweep = 180f),
        ),
        Look(
            "blocks", "Block", solidCard(0xFFEFEFEF), ink = 0xFF141414, dim = 0xFF77777C,
            fill = s(Gauge.RED), track = s(0x1A000000), font = "archivoblack", levels = true, numberWeight = 400,
            line = ProgressStyle.Bar(pattern = ProgressPattern.Dashes, count = 5, gap = 6f),
            ring = ProgressStyle.Ring(thickness = 18f, roundCaps = false, pattern = ProgressPattern.Dashes, count = 10),
            half = ProgressStyle.Ring(thickness = 24f, startAngle = 180f, sweep = 180f, roundCaps = false, pattern = ProgressPattern.Dashes, count = 6),
        ),
        Look(
            "slider", "Slider", solidCard(0xFF23211D), ink = 0xFFFFFFFF, dim = 0x99FFFFFF,
            fill = s(0xFFFFB020), track = s(0x30FFFFFF), font = "manrope",
            line = ProgressStyle.Line(thickness = 4f, knob = 18f, knobFill = s(0xFFFFFFFF)),
            ring = ProgressStyle.Ring(thickness = 4f, knob = 16f, knobFill = s(0xFFFFFFFF)),
            half = ProgressStyle.Ring(thickness = 4f, startAngle = 180f, sweep = 180f, knob = 18f, knobFill = s(0xFFFFFFFF)),
        ),
    )

    private fun Layer.leveled(on: Boolean): Layer = if (on) withRules(Gauge.levelRules(src)) else this

    private fun gauge(look: Look, frame: Frame, style: ProgressStyle, fill: Fill = look.fill) = Layer.Progress(
        id = newId(), name = "Gauge", frame = frame, source = src.ref, min = src.min, max = src.max,
        style = style, fill = fill, track = look.track, glow = look.glow,
    ).leveled(look.levels)

    private fun number(look: Look, x: Float, y: Float, w: Float, h: Float, size: Float, al: Alignment9 = MixKit.C): Layer {
        val n = t(x, y, w, h, size, Bat, wt = look.numberWeight, col = look.ink, font = look.font, al = al, name = "Number")
        return if (look.levels) n.copy(style = n.style.copy(fill = s(Gauge.RED))).leveled(true) else n
    }

    /** How wide the number can be inside a ring of this [radius] and [thick]ness, so it never touches the ring. */
    private fun inner(thick: Float, radius: Float) = ((radius - thick) * 2f - 14f).coerceAtMost(92f)

    private fun label(look: Look, x: Float, y: Float, w: Float, h: Float, size: Float, al: Alignment9 = MixKit.C) =
        t(x, y, w, h, size, P(src.label), wt = 500, col = look.dim, font = look.font, al = al, name = "Label")

    private fun design(key: String, title: String, cols: Int, rows: Int, build: () -> List<Layer>) =
        MixKit.Design(key, title, cols, rows, setOf(Battery), pack = Gauge.PACK, build = build)

    /** 4×1: icon and name on the left, the number on the right, the gauge across the bottom. */
    private fun line(look: Look) = design("line_${look.key}", "${look.name} line", 4, 1) {
        val bar = look.line is ProgressStyle.Bar
        listOf(
            look.card(320f, 80f),
            ic(src.icon, 22f, 15f, 20f, 20f, look.dim),
            label(look, 48f, 13f, 150f, 24f, 15f, L),
            number(look, 180f, 9f, 120f, 30f, 22f, R),
            gauge(look, if (bar) Frame(22f, 47f, 276f, 18f) else Frame(22f, 45f, 276f, 22f), look.line),
        )
    }

    /** 2×2: a ring with the icon and number inside and the name below. */
    private fun circle(look: Look) = design("circle_${look.key}", "${look.name} circle", 2, 2) {
        listOf(
            look.card(160f, 160f),
            gauge(look, Frame(24f, 14f, 112f, 112f), look.ring, look.ringFill ?: look.fill),
            ic(src.icon, 71f, 41f, 18f, 18f, look.dim),
            inner(look.ring.thickness, 56f).let { w -> number(look, 80f - w / 2f, 60f, w, 30f, 24f) },
            label(look, 20f, 130f, 120f, 18f, 12f),
        )
    }

    /** 2×2: a half circle over the number, the icon and name below. */
    private fun half(look: Look) = design("half_${look.key}", "${look.name} half circle", 2, 2) {
        listOf(
            look.card(160f, 160f),
            gauge(look, Frame(16f, 22f, 128f, 128f), look.half),
            inner(look.half.thickness, 64f).let { w -> number(look, 80f - w / 2f, 56f, w, 30f, 26f) },
            ic(src.icon, 71f, 100f, 18f, 18f, look.dim),
            label(look, 20f, 122f, 120f, 18f, 12f),
        )
    }

    val designs = looks.map(::line) + looks.map(::circle) + looks.map(::half)
}
