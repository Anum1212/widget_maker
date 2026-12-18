package dev.widgetmaker.model

import dev.widgetmaker.model.MixKit.Bat
import dev.widgetmaker.model.MixKit.City
import dev.widgetmaker.model.MixKit.Cond
import dev.widgetmaker.model.MixKit.D
import dev.widgetmaker.model.MixKit.L
import dev.widgetmaker.model.MixKit.P
import dev.widgetmaker.model.MixKit.R
import dev.widgetmaker.model.MixKit.T
import dev.widgetmaker.model.MixKit.Tmp
import dev.widgetmaker.model.MixKit.W
import dev.widgetmaker.model.MixKit.c
import dev.widgetmaker.model.MixKit.ic
import dev.widgetmaker.model.MixKit.lin
import dev.widgetmaker.model.MixKit.o
import dev.widgetmaker.model.MixKit.r
import dev.widgetmaker.model.MixKit.s
import dev.widgetmaker.model.MixKit.sk
import dev.widgetmaker.model.MixKit.sky
import dev.widgetmaker.model.MixKit.t
import dev.widgetmaker.model.geometry.Frame

/** Music players built around the album art: rings, discs, glass and full-bleed covers. Plus two glass orbs. */
object Tunes {
    private fun m(f: MediaField) = TextSegment.Chip(DataRef.NowPlaying(f))
    private val Title = m(MediaField.Title)
    private val Artist = m(MediaField.Artist)
    private val App = m(MediaField.App)
    private val Played = m(MediaField.Position)
    private val Left = m(MediaField.Remaining)
    private val Length = m(MediaField.Duration)
    private const val clear = 0x00FFFFFFL

    private fun art(x: Float, y: Float, size: Float, round: Boolean = false, rd: Float = size / 6f) =
        Elements.albumArt(size, round).copy(frame = Frame(x, y, size, size), cornerRadii = if (round) CornerRadii.Zero else CornerRadii.all(rd))

    /** Album art filling a frame. Blurred, it is drawn oversize and clipped so the edges stay solid. */
    private fun cover(x: Float, y: Float, w: Float, h: Float, corners: CornerRadii, blur: Float = 0f, opacity: Float = 1f, name: String = "Album art"): Layer {
        if (blur <= 0f) return Layer.Image(id = newId(), name = name, frame = Frame(x, y, w, h), live = LiveImage.AlbumArt, cornerRadii = corners, opacity = opacity)
        val image = Layer.Image(id = newId(), name = name, frame = Frame(-blur, -blur, w + blur * 2f, h + blur * 2f), live = LiveImage.AlbumArt, blur = blur)
        return Layer.Group(id = newId(), name = name, frame = Frame(x, y, w, h), children = listOf(image), mask = ShapeSpec.Rectangle(corners), opacity = opacity)
    }

    private fun button(name: String, icon: String, action: TapAction, x: Float, y: Float, size: Float, bg: Long, fg: Long) =
        Elements.iconButton(name, icon, action, size, c(bg), c(fg)).copy(frame = Frame(x, y, size, size))

    private fun prev(x: Float, y: Float, size: Float, bg: Long, fg: Long) = button("Previous", "previous", TapAction.Media(MediaCommand.Previous), x, y, size, bg, fg)
    private fun next(x: Float, y: Float, size: Float, bg: Long, fg: Long) = button("Next", "next", TapAction.Media(MediaCommand.Next), x, y, size, bg, fg)
    private fun back(x: Float, y: Float, size: Float, bg: Long, fg: Long) = button("Back 10 seconds", "back10", TapAction.Media(MediaCommand.Back10), x, y, size, bg, fg)
    private fun ahead(x: Float, y: Float, size: Float, bg: Long, fg: Long) = button("Forward 10 seconds", "forward10", TapAction.Media(MediaCommand.Forward10), x, y, size, bg, fg)
    private fun play(x: Float, y: Float, size: Float, bg: Long, fg: Long) = Elements.playPauseButton(size, c(bg), c(fg)).copy(frame = Frame(x, y, size, size))

    /** The song bar; tapping it opens the slider popup. */
    private fun bar(x: Float, y: Float, w: Float, thick: Float, fill: Fill, track: Long, knob: Float = 0f, knobFill: Long = W, wave: Float = 0f, waves: Float = 4f) = Layer.Progress(
        id = newId(), name = "Song progress", frame = Frame(x, y, w, maxOf(thick, knob, wave * 2f + thick)), source = DataRef.NowPlaying(MediaField.Progress),
        style = ProgressStyle.Line(thickness = thick, knob = knob, knobFill = s(knobFill), wave = wave, waves = waves), fill = fill, track = s(track),
        tapAction = TapAction.Seek,
    )

    /** The song as an arc around something round. */
    private fun ring(x: Float, y: Float, size: Float, thick: Float, fill: Fill, track: Long? = null, knob: Float = 0f, caps: Boolean = true) = Layer.Progress(
        id = newId(), name = "Song ring", frame = Frame(x, y, size, size), source = DataRef.NowPlaying(MediaField.Progress),
        style = ProgressStyle.Ring(thickness = thick, roundCaps = caps, knob = knob, knobFill = s(W)), fill = fill, track = s(track ?: clear),
        tapAction = TapAction.Seek,
    )

    private fun times(x: Float, y: Float, w: Float, size: Float, col: Long, end: TextSegment = Left, wt: Int = 500) = listOf(
        t(x, y, w / 2f, size * 1.4f, size, Played, wt = wt, col = col, al = L, name = "Time played"),
        t(x + w / 2f, y, w / 2f, size * 1.4f, size, end, wt = wt, col = col, al = R, name = if (end == Left) "Time left" else "Song length"),
    )

    private val playing = Condition.Compare(DataRef.NowPlaying(MediaField.IsPlaying), CompareOp.Equals, Operand.Bool(true))

    private fun frosted(l: Layer.Shape, amount: Float = 14f) = l.copy(frost = amount)

    private fun d(key: String, title: String, cols: Int, rows: Int, topic: Topic = Topic.Music, pack: String = "Tunes", build: () -> List<Layer>) =
        MixKit.Design(key, title, cols, rows, setOf(topic), pack = pack, keyPrefix = "tu", build = build)

    private val purple = lin(0xFFF4C6F0, 0xFF8C7BF0, 0f)

    /** White card, round art inside a progress ring, a gradient bar with the play button riding its middle. */
    private val lavender = d("lavender", "Lavender ring", 4, 2) {
        listOf(
            r(34f, 128f, 252f, 26f, s(0xFFF6F3FA), 14f, name = "Back sheet"),
            r(6f, 8f, 308f, 132f, s(W), 18f, sh = true, name = "Card"),
            o(24f, 22f, 104f, 104f, null, st = sk(1.5f, 0xFFDCD3FF), name = "Ring line"),
            ring(20f, 18f, 112f, 6f, lin(0xFFC9BEFF, 0xFF8C7BF0, 90f)),
            art(32f, 30f, 88f, round = true),
            t(144f, 26f, 160f, 22f, 16f, Title, wt = 800, col = 0xFF34343C, al = L, name = "Song"),
            t(144f, 48f, 160f, 16f, 11.5f, Artist, wt = 700, col = 0xFF8C7BD8, al = L, name = "Artist"),
        ) + times(144f, 66f, 160f, 9.5f, 0xFF8E8E96, Length, 700) + listOf(
            bar(144f, 84f, 160f, 6f, purple, 0xFFF3EEFB),
            play(204f, 67f, 40f, 0xFF9C8CF5, W),
            prev(144f, 104f, 26f, 0xFF9C8CF5, W),
            next(278f, 104f, 26f, 0xFF9C8CF5, W),
        )
    }

    /** A round radio: art on top, the song across a band, three round keys below, the song ring around it all. */
    private val radio = d("radio", "Round radio", 3, 3) {
        val face = Frame(26f, 26f, 188f, 188f)
        fun slice(top: Float, h: Float, fill: Long, name: String) = Layer.Shape(
            id = newId(), name = name, frame = face, shape = ShapeSpec.Ellipse, fill = s(fill),
            booleanOps = listOf(BooleanOp(PathOp.Intersect, ShapeSpec.Rectangle(), Frame(0f, top, 188f, h))),
        )
        listOf(
            o(6f, 6f, 228f, 228f, s(0xFFF1F4F8), sh = true, name = "Rim"),
            ring(14f, 14f, 212f, 8f, lin(0xFF0D5BC2, 0xFF7DB5F0, 90f), 0xFFDDE3EA),
            Layer.Image(id = newId(), name = "Album art", frame = face, live = LiveImage.AlbumArt, mask = ShapeSpec.Ellipse),
            slice(84f, 24f, 0xFFF2F6FA, "Song band"),
            slice(108f, 62f, 0xFF8DB8EA, "Keys band"),
            slice(170f, 18f, 0xFFF2F6FA, "Foot band"),
            t(40f, 113f, 160f, 14f, 11f, Title, P(" - "), Artist, col = 0xFF2F6DB5, name = "Song and artist"),
            prev(52f, 143f, 32f, 0xFF6F9FD8, W),
            play(97f, 136f, 46f, 0xFF6F9FD8, W),
            next(156f, 143f, 32f, 0xFF6F9FD8, W),
        )
    }

    /** Flat coral: round portrait, the artist large, a hairline bar and outline-weight keys. */
    private val coral = d("coral", "Coral", 4, 2) {
        listOf(
            r(4f, 10f, 312f, 140f, s(0xFFE27D7D), 2f, sh = true, name = "Card"),
            o(14f, 20f, 120f, 120f, null, st = sk(4f, 0x40FFFFFF), name = "Art rim"),
            art(16f, 22f, 116f, round = true),
            t(146f, 22f, 108f, 28f, 22f, Artist, wt = 300, al = L, name = "Artist"),
            t(250f, 28f, 60f, 14f, 9.5f, App, col = 0xE6FFFFFF, al = R, name = "Music app"),
            t(146f, 52f, 162f, 20f, 15f, Title, wt = 300, col = 0xF2FFFFFF, al = L, name = "Song"),
            bar(148f, 84f, 160f, 1.5f, lin(0xFFFFE08A, 0xFFFFFFFF), 0x66FFFFFF, knob = 4f),
        ) + times(148f, 90f, 160f, 8.5f, 0xE6FFFFFF, Length, 400) + listOf(
            prev(178f, 110f, 30f, clear, W),
            play(219f, 102f, 44f, clear, W),
            next(276f, 110f, 30f, clear, W),
        )
    }

    /** Frosted tower: small round art, centered title, a dark bar and soft white keys. */
    private val tower = d("tower", "Frost tower", 3, 3) {
        val ink = 0xFF8A8A92
        listOf(
            frosted(r(6f, 6f, 228f, 228f, lin(0xE6F5F6F8, 0xCCD9DEE5, 160f), 28f, st = sk(1f, 0x99FFFFFF), sh = true, name = "Glass")),
            art(88f, 18f, 64f, round = true),
            t(20f, 88f, 200f, 22f, 17f, Title, wt = 600, col = 0xFF2E2E34, name = "Song"),
            t(20f, 110f, 200f, 14f, 10f, Artist, col = 0xFF6E6E76, name = "Artist"),
        ) + times(24f, 128f, 192f, 8f, 0xFF7A7A82, Length) + listOf(
            bar(24f, 142f, 192f, 3f, s(0xFF4A4550), 0x26000000),
            back(12f, 178f, 26f, W, ink),
            prev(44f, 170f, 40f, W, ink),
            play(92f, 162f, 56f, W, ink),
            next(156f, 170f, 40f, W, ink),
            ahead(202f, 178f, 26f, W, ink),
        )
    }

    /** Violet gradient with the art breaking out of the top, a pixel equalizer that rises while music plays. */
    private val beats = d("beats", "Pixel beats", 4, 2) {
        val heights = listOf(2, 4, 3, 4, 1, 5, 2, 3, 4, 3, 5, 2)
        val blocks = heights.flatMapIndexed { col, h ->
            (0 until h).map { row ->
                r(16f + col * 11f, 141f - row * 11f, 8.5f, 8.5f, s(0x66FFFFFF), 1f, name = "Equalizer").let {
                    it.copy(visible = false, rules = listOf(VisualRule(newId(), playing, listOf(Effect.SetVisible(true)))))
                }
            }
        }
        listOf(r(4f, 24f, 312f, 128f, lin(0xFF7B5CFF, 0xFFD43BF0, 0f), 20f, sh = true, name = "Card")) + blocks + listOf(
            ring(30f, -2f, 96f, 3f, s(W), knob = 9f),
            art(36f, 4f, 84f, round = true),
            t(142f, 32f, 166f, 20f, 16f, Artist, wt = 800, al = L, name = "Artist"),
            t(142f, 52f, 166f, 14f, 11f, Title, col = 0xD9FFFFFF, al = L, name = "Song"),
        ) + times(142f, 70f, 164f, 8.5f, W, Length, 700) + listOf(
            bar(142f, 84f, 164f, 7f, s(W), 0x55FFFFFF, knob = 14f),
            prev(142f, 110f, 20f, clear, W),
            back(168f, 106f, 28f, 0x33FFFFFF, W),
            play(204f, 101f, 38f, 0x40FFFFFF, W),
            ahead(250f, 106f, 28f, 0x33FFFFFF, W),
            next(286f, 110f, 20f, clear, W),
        )
    }

    /** A tall card with square art hanging off its left edge. */
    private val hang = d("hang", "Hanging cover", 3, 3) {
        listOf(
            r(40f, 8f, 192f, 224f, lin(0xFFFFFFFF, 0xFFF3F1F6, 90f), 16f, sh = true, name = "Card"),
            Layer.Shape(id = newId(), name = "Art shadow", frame = Frame(10f, 28f, 132f, 132f), fill = s(0x40000000), blur = 8f),
            art(8f, 24f, 132f, rd = 2f),
            next(190f, 32f, 24f, clear, 0xFFB9B9C2),
            prev(190f, 64f, 24f, clear, 0xFFB9B9C2),
            play(166f, 136f, 46f, 0xFFDCDBE3, W),
            t(56f, 176f, 170f, 18f, 13f, Artist, wt = 700, sp = 0.08f, col = 0xFF2B2B30, al = L, name = "Artist"),
            t(56f, 196f, 120f, 12f, 9.5f, Title, sp = 0.06f, col = 0xFF55555C, al = L, name = "Song"),
            t(176f, 196f, 50f, 12f, 9f, Left, col = 0xFFB0B0B8, al = R, name = "Time left"),
            bar(56f, 213f, 170f, 3f, s(0xFFAFC4E6), 0xFFE4E4EA),
        )
    }

    /** Battery as a glass orb with a ring of ticks. */
    private val tickBattery = d("tick_battery", "Glass orb battery", 2, 2, Topic.Battery, pack = "Glass") {
        val charging = Condition.Compare(DataRef.Battery(BatteryField.Charging), CompareOp.Equals, Operand.Bool(true))
        fun onlyCharging(l: Layer) = when (l) {
            is Layer.Icon -> l.copy(visible = false, rules = listOf(VisualRule(newId(), charging, listOf(Effect.SetVisible(true)))))
            is Layer.Text -> l.copy(visible = false, rules = listOf(VisualRule(newId(), charging, listOf(Effect.SetVisible(true)))))
            else -> l
        }
        listOf(
            frosted(o(6f, 6f, 148f, 148f, lin(0xB38FA7BC, 0x806D8BA3, 135f), st = sk(1f, 0x66FFFFFF), name = "Glass")),
            Layer.Progress(
                id = newId(), name = "Battery ticks", frame = Frame(18f, 18f, 124f, 124f), source = DataRef.Battery(),
                style = ProgressStyle.Ring(thickness = 12f, roundCaps = false, pattern = ProgressPattern.Dashes, count = 48), fill = s(W), track = s(0x26FFFFFF),
            ),
            onlyCharging(ic("bolt", 50f, 54f, 10f, 10f)),
            onlyCharging(t(60f, 52f, 54f, 14f, 9f, P("Charging"), al = L, name = "Charging")),
            t(34f, 66f, 92f, 38f, 32f, Bat, wt = 200, name = "Battery"),
        )
    }

    /** Weather as a glass orb: the sky, then the temperature and conditions. */
    private val weatherOrb = d("weather_orb", "Glass orb weather", 2, 2, Topic.Weather, pack = "Glass") {
        listOf(
            frosted(o(6f, 6f, 148f, 148f, lin(0xB3A9B8C8, 0x80788DA5, 135f), st = sk(1f, 0x66FFFFFF), name = "Glass")),
            t(34f, 30f, 92f, 12f, 9f, City, col = 0xE6FFFFFF, al = L, name = "City"),
            sky(52f, 44f, 56f, 56f, tint = 0xE6FFFFFF),
            t(24f, 104f, 66f, 34f, 30f, Tmp, wt = 300, al = R, name = "Temperature"),
            t(94f, 120f, 54f, 14f, 10f, Cond, al = L, name = "Conditions"),
        )
    }

    /** A glass capsule: the clock over the art in a glowing circle, the song beside it. */
    private val pebble = d("pebble", "Pebble glass", 4, 2) {
        val ink = 0xFF5E636E
        listOf(
            frosted(r(6f, 14f, 308f, 132f, lin(0xCCF3F4F7, 0x99D5DBE4, 120f), 66f, st = sk(1.5f, 0x99FFFFFF), sh = true, name = "Glass"), 16f),
            o(18f, 20f, 120f, 120f, s(0x40FFFFFF), name = "Art well"),
            ring(19f, 21f, 118f, 2.5f, lin(0xFF4D7CFF, 0xFFB8D4FF, 90f)),
            art(26f, 28f, 104f, round = true),
            o(26f, 28f, 104f, 104f, s(0x33000000), name = "Shade"),
            t(26f, 44f, 104f, 30f, 28f, T("HH"), wt = 200, name = "Hour"),
            t(26f, 72f, 104f, 30f, 28f, T("mm"), wt = 200, name = "Minutes"),
            t(26f, 104f, 104f, 12f, 8.5f, D("EEE, d"), wt = 600, cs = TextCase.Upper, name = "Date"),
            t(154f, 34f, 146f, 12f, 9f, App, col = 0xFF8A8F99, al = L, name = "Music app"),
            t(154f, 48f, 146f, 24f, 17f, Title, wt = 600, col = 0xFF3A3F4A, al = L, name = "Song"),
            t(154f, 72f, 146f, 14f, 10f, m(MediaField.LyricOrArtist), col = ink, al = L, name = "Artist"),
            t(150f, 104f, 32f, 12f, 8f, Played, col = ink, name = "Time played"),
            back(186f, 98f, 24f, clear, ink),
            play(214f, 92f, 36f, 0x80FFFFFF, ink),
            ahead(254f, 98f, 24f, clear, ink),
            t(280f, 104f, 32f, 12f, 8f, Left, col = ink, name = "Time left"),
        )
    }

    /** Dark plum card with the cover in a bold red frame. */
    private val redFrame = d("red_frame", "Red frame", 4, 2) {
        listOf(
            r(6f, 10f, 308f, 140f, lin(0xFF2E242B, 0xFF151215, 135f), 28f, sh = true, name = "Card"),
            r(18f, 20f, 120f, 120f, s(0xFFFF1A1A), 16f, name = "Frame"),
            art(26f, 28f, 104f, rd = 3f),
            t(150f, 30f, 150f, 22f, 17f, Title, wt = 500, name = "Song"),
            t(150f, 52f, 150f, 16f, 12f, Artist, col = 0xFF9A8F98, name = "Artist"),
            bar(162f, 74f, 128f, 2.5f, s(W), 0x44FFFFFF, knob = 7f),
        ) + times(162f, 84f, 128f, 7.5f, 0xFF8A8088) + listOf(
            prev(180f, 108f, 24f, clear, W),
            play(210f, 100f, 40f, 0xFF4A3F48, W),
            next(256f, 108f, 24f, clear, W),
        )
    }

    /** The cover on the left half; the same cover, blurred, behind the controls on the right. */
    private val halfPhoto = d("half_photo", "Half photo", 4, 2) {
        val corners = CornerRadii.all(30f)
        listOf(
            cover(6f, 10f, 308f, 140f, corners, blur = 26f, name = "Blurred art"),
            r(6f, 10f, 308f, 140f, s(0x40203040), 30f, name = "Shade"),
            cover(6f, 10f, 144f, 140f, CornerRadii(30f, 0f, 0f, 30f)),
            t(156f, 38f, 150f, 22f, 16f, Title, wt = 700, name = "Song"),
            t(156f, 60f, 150f, 16f, 12f, Artist, col = 0xCCFFFFFF, name = "Artist"),
            bar(172f, 86f, 118f, 2.5f, s(W), 0x66FFFFFF, knob = 6f),
            prev(178f, 102f, 24f, clear, W),
            play(214f, 98f, 32f, W, 0xFF2E3440),
            next(258f, 102f, 24f, clear, W),
        )
    }

    /** A disc-like cover overlapping a white pill. */
    private val disc = d("disc", "Disc tab", 4, 2) {
        val ink = 0xFF1E1E22
        listOf(
            r(92f, 30f, 222f, 104f, s(W), 16f, sh = true, name = "Card"),
            Layer.Shape(id = newId(), name = "Disc shadow", frame = Frame(8f, 24f, 128f, 128f), shape = ShapeSpec.Ellipse, fill = s(0x40000000), blur = 8f),
            art(6f, 18f, 128f, round = true),
            o(65f, 77f, 10f, 10f, s(W), name = "Spindle"),
            t(148f, 40f, 130f, 18f, 14f, Title, wt = 500, col = ink, al = L, name = "Song"),
            t(148f, 58f, 130f, 14f, 10.5f, Artist, col = 0xFF8A8A90, al = L, name = "Artist"),
            bar(148f, 80f, 152f, 5f, s(0xFF0D47A1), 0xFFDDDDDD),
            back(146f, 98f, 28f, clear, ink),
            play(202f, 96f, 32f, clear, ink),
            ahead(264f, 94f, 34f, 0xFFF1F1F3, ink),
        )
    }

    /** Light card, square cover, three key tiles. */
    private val keys = d("keys", "Key tiles", 4, 2) {
        val ink = 0xFF1F1F24
        fun tile(x: Float, corners: CornerRadii) = Layer.Shape(id = newId(), name = "Key", frame = Frame(x, 98f, 49f, 42f), shape = ShapeSpec.Rectangle(corners), fill = s(W))
        listOf(
            r(6f, 8f, 308f, 144f, s(0xFFEDEFF4), 24f, st = sk(3f, 0xFFF9FAFC), sh = true, name = "Card"),
            art(18f, 20f, 120f, rd = 10f),
            t(150f, 22f, 150f, 20f, 15f, Title, wt = 700, col = ink, al = L, name = "Song"),
            t(150f, 42f, 150f, 16f, 12f, Artist, col = 0xFF9A9AA2, al = L, name = "Artist"),
            bar(150f, 62f, 152f, 3f, s(0xFF26262A), 0xFFFFFFFF, knob = 12f, knobFill = 0xFF26262A),
        ) + times(150f, 78f, 152f, 9f, 0xFF9A9AA2) + listOf(
            tile(150f, CornerRadii(8f, 3f, 3f, 12f)), tile(201f, CornerRadii.all(3f)), tile(252f, CornerRadii(3f, 8f, 12f, 3f)),
            prev(162f, 106f, 26f, clear, ink),
            play(210f, 104f, 30f, clear, ink),
            next(263f, 106f, 26f, clear, ink),
        )
    }

    /** A rose band of blurred cover over a pale slider strip. */
    private val rose = d("rose", "Rose strip", 4, 2) {
        listOf(
            r(6f, 10f, 308f, 140f, s(0xFFF4F1F1), 10f, sh = true, name = "Card"),
            cover(6f, 10f, 308f, 92f, CornerRadii(10f, 10f, 0f, 0f), blur = 18f, name = "Blurred art"),
            r(6f, 10f, 308f, 92f, s(0x80C49A90), corners = CornerRadii(10f, 10f, 0f, 0f), name = "Rose tint"),
            o(16f, 22f, 68f, 68f, s(0x66FFFFFF), name = "Art rim"),
            art(18f, 24f, 64f, round = true),
            t(94f, 26f, 110f, 18f, 15f, Artist, wt = 600, al = L, name = "Artist"),
            t(94f, 44f, 110f, 16f, 12f, Title, wt = 700, al = L, name = "Song"),
            t(94f, 62f, 110f, 14f, 11f, Played, P(" / "), Length, col = 0xCCFFFFFF, al = L, name = "Time"),
            prev(206f, 42f, 24f, clear, W),
            o(239f, 33f, 42f, 42f, null, st = sk(2.5f, W), name = "Play ring"),
            play(242f, 36f, 36f, clear, W),
            next(288f, 42f, 22f, clear, W),
            bar(20f, 120f, 248f, 4f, lin(0xFFC59A90, 0xFFE9D3CE), 0xFFE3DEDE, knob = 14f),
            t(272f, 118f, 36f, 16f, 9f, Left, col = 0xFFB59C97, al = R, name = "Time left"),
        )
    }

    /** Night card: round cover with a rainbow rim, the song on a wavy rainbow line, up next below. */
    private val night = d("night", "Night wave", 4, 2) {
        val rainbow = Fill.Linear(listOf(0xFF9B6BFF, 0xFF4FA3FF, 0xFF4FE0B0, 0xFFFFD36B, 0xFFFF7A7A).mapIndexed { i, h -> ColorStop(i / 4f, c(h)) }, 0f)
        val key = 0xFF1E2A2E
        listOf(
            r(60f, 6f, 254f, 148f, s(0xFF141A24), 24f, sh = true, name = "Card"),
            o(2f, 22f, 116f, 116f, null, st = Stroke(2f, Fill.Sweep(listOf(0xFF9B6BFF, 0xFF4FE0B0, 0xFFFFD36B, 0xFF9B6BFF).mapIndexed { i, h -> ColorStop(i / 3f, c(h)) }), StrokeAlign.Inside), name = "Rainbow rim"),
            art(6f, 26f, 108f, round = true),
            r(126f, 16f, 124f, 20f, s(0xFF232B38), 10f, name = "App chip"),
            ic("music", 132f, 20f, 12f, 12f, 0xFFBFC6D0),
            t(148f, 16f, 98f, 20f, 9.5f, App, col = 0xFFDDE2EA, al = L, name = "Music app"),
            t(126f, 40f, 180f, 20f, 15f, Title, P(" - "), Artist, wt = 700, al = L, name = "Song and artist"),
            bar(126f, 62f, 178f, 3f, rainbow, 0xFF232B38, knob = 10f, knobFill = 0xFFFF9A7A, wave = 3f, waves = 6f),
            back(124f, 88f, 28f, key, W),
            prev(158f, 88f, 28f, key, W),
            play(193f, 84f, 36f, 0xFF6A3DF5, W),
            next(236f, 88f, 28f, key, W),
            ahead(270f, 88f, 28f, key, W),
            Elements.upNext(178f, 14f, 9.5f, c(0xFF8D96A3)).copy(frame = Frame(126f, 130f, 178f, 14f)),
        )
    }

    /** Sky glass over a meadow: a soft dome of light behind the title, glossy blue play key. */
    private val meadow = d("meadow", "Meadow glass", 4, 2) {
        val stops = listOf(0f to 0xFFEAF6FF, 0.5f to 0xFFA9D8FF, 0.72f to 0xFF7FCB4E, 1f to 0xFFC9E85A)
        listOf(
            Layer.Shape(
                id = newId(), name = "Card", frame = Frame(6f, 8f, 308f, 144f), shape = ShapeSpec.Rectangle(CornerRadii.all(24f)),
                fill = Fill.Linear(stops.map { (p, h) -> ColorStop(p, c(h)) }, 90f), stroke = Stroke(1.5f, s(0xB3FFFFFF), StrokeAlign.Inside),
                shadows = listOf(Shadow(c(0x33204060), 0f, 4f, 12f)),
            ),
            Layer.Shape(
                id = newId(), name = "Light dome", frame = Frame(6f, 8f, 308f, 144f), shape = ShapeSpec.Rectangle(CornerRadii.all(24f)), fill = s(0x8CFFFFFF),
                booleanOps = listOf(BooleanOp(PathOp.Intersect, ShapeSpec.Ellipse, Frame(-80f, -160f, 468f, 236f))),
            ),
            art(22f, 20f, 56f, rd = 12f),
            t(90f, 24f, 150f, 26f, 20f, Title, wt = 800, col = 0xFF101418, al = L, name = "Song"),
            t(90f, 50f, 150f, 16f, 12f, Artist, col = 0xFF7A8088, al = L, name = "Artist"),
            t(236f, 30f, 66f, 14f, 9f, App, wt = 600, col = 0xFF5E8FB8, al = R, name = "Music app"),
            back(26f, 88f, 24f, clear, W),
            prev(86f, 88f, 24f, clear, W),
            play(142f, 80f, 38f, 0xFF5FB4F5, W),
            next(212f, 88f, 24f, clear, W),
            ahead(270f, 88f, 24f, clear, W),
        ) + times(24f, 114f, 272f, 10f, W, Length) + listOf(
            bar(24f, 130f, 272f, 3f, s(W), 0x66FFFFFF, knob = 10f),
        )
    }

    /** Dusk glass: the cover's colors blurred behind, the song and what plays next stacked like a queue. */
    private val queue = d("queue", "Queue glass", 3, 3) {
        listOf(
            r(6f, 6f, 228f, 228f, lin(0xFF4E3A6E, 0xFF6F8FB0, 135f), 38f, sh = true, name = "Card"),
            cover(6f, 6f, 228f, 228f, CornerRadii.all(38f), blur = 32f, opacity = 0.55f, name = "Blurred art"),
            art(22f, 30f, 52f, rd = 8f),
            t(84f, 32f, 140f, 22f, 17f, Title, wt = 600, al = L, name = "Song"),
            t(84f, 54f, 140f, 14f, 11f, Artist, col = 0xB3FFFFFF, al = L, name = "Artist"),
            Elements.upNext(196f, 18f, 13f, c(0x66FFFFFF)).copy(frame = Frame(22f, 98f, 196f, 18f)),
            prev(30f, 146f, 32f, clear, W),
            play(98f, 140f, 44f, clear, W),
            next(178f, 146f, 32f, clear, W),
            bar(22f, 194f, 196f, 4f, s(W), 0x33FFFFFF),
        ) + times(22f, 204f, 196f, 9f, 0xCCFFFFFF, Length)
    }

    /** The cover fills the card; the artist in a chip on top, glass keys at the bottom. */
    private val fullBleed = d("full_bleed", "Full cover", 3, 3) {
        listOf(
            r(6f, 6f, 228f, 228f, s(0xFF3A2A30), 32f, sh = true, name = "Frame"),
            cover(14f, 14f, 212f, 212f, CornerRadii.all(24f)),
            r(14f, 120f, 212f, 106f, lin(0x00000000, 0xB3000000, 90f), corners = CornerRadii(0f, 0f, 24f, 24f), name = "Shade"),
            r(24f, 24f, 144f, 34f, s(0x66301A1A), 17f, st = sk(1f, 0x33FFFFFF), name = "Artist chip"),
            art(28f, 28f, 26f, round = true),
            t(60f, 28f, 104f, 14f, 10.5f, Artist, wt = 700, al = L, name = "Artist"),
            t(60f, 42f, 104f, 12f, 8f, App, col = 0xB3FFFFFF, al = L, name = "Music app"),
        ) + times(30f, 150f, 180f, 9.5f, W) + listOf(
            bar(30f, 166f, 180f, 3f, s(W), 0x4DFFFFFF),
            prev(62f, 184f, 32f, 0x40FFFFFF, W),
            play(102f, 180f, 38f, 0x40FFFFFF, W),
            next(148f, 184f, 32f, 0x40FFFFFF, W),
        )
    }

    /** The cover in a glass frame, its keys hanging over the bottom edge. */
    private val hangingKeys = d("hanging_keys", "Glass frame", 4, 2) {
        listOf(
            frosted(r(6f, 6f, 308f, 126f, s(0x33FFFFFF), 32f, st = sk(1.5f, 0x99FFFFFF), name = "Glass"), 10f),
            cover(18f, 16f, 284f, 106f, CornerRadii.all(22f)),
            r(18f, 16f, 284f, 106f, lin(0x40000000, 0x66000000, 90f), 22f, name = "Shade"),
            t(32f, 24f, 220f, 18f, 13f, Title, wt = 700, al = L, name = "Song"),
            bar(32f, 90f, 256f, 3f, s(W), 0x4DFFFFFF),
        ) + times(32f, 98f, 256f, 9f, W) + listOf(
            prev(104f, 120f, 36f, 0x80E8DDF5, W),
            next(180f, 120f, 36f, 0x80E8DDF5, W),
            play(134f, 110f, 52f, 0xA6EDE3F7, W),
        )
    }

    /** A brass glass dial: progress sweeps around like a clock hand over a round window of the cover. */
    private val dial = d("dial", "Brass dial", 3, 3) {
        listOf(
            frosted(r(6f, 6f, 228f, 228f, lin(0xCCB9AE86, 0xB38C8462, 135f), 32f, st = sk(1f, 0x66FFFFFF), sh = true, name = "Glass")),
            o(40f, 26f, 160f, 160f, s(0x26FFFFFF), st = sk(1f, 0x4DFFFFFF), name = "Dial"),
            ring(40f, 26f, 160f, 80f, s(0x40FFFFFF), caps = false),
            o(56f, 42f, 128f, 128f, null, st = sk(0.8f, 0x4DFFFFFF), name = "Inner line"),
            art(88f, 74f, 64f, round = true),
            play(104f, 90f, 32f, 0x33000000, W),
            prev(14f, 102f, 22f, clear, 0x99FFFFFF),
            next(204f, 102f, 22f, clear, 0x99FFFFFF),
            t(20f, 150f, 200f, 26f, 21f, Title, font = "dmserifdisplay", name = "Song"),
            t(20f, 174f, 200f, 14f, 11f, Artist, col = 0xE6FFFFFF, name = "Artist"),
            t(20f, 206f, 200f, 14f, 10f, Played, P(" / "), Length, wt = 600, col = 0xCCFFFFFF, name = "Time"),
        )
    }

    internal val designs = listOf(
        lavender, radio, coral, tower, beats, hang, pebble, redFrame, halfPhoto, disc,
        keys, rose, night, meadow, queue, fullBleed, hangingKeys, dial, tickBattery, weatherOrb,
    )
}
