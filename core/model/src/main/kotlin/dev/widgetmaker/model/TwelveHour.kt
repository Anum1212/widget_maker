package dev.widgetmaker.model

/**
 * 12-hour twins of the gallery's 24-hour clocks: the same design, with every shown time
 * switched from 24-hour hours (H) to 12-hour hours (h). Hidden times used for rules and
 * progress (day or night, how far through the day) are left alone.
 */
internal object TwelveHour {
    /** [p] with 24-hour hours made 12-hour, leaving quoted text ('H') alone. */
    fun pattern(p: String): String {
        if (p.contains(':') && p.substringBefore(':').all { it.isLetter() } && p.substringBefore(':').length > 2) return p // words:h, ord:d…
        val out = StringBuilder()
        var quoted = false
        for (ch in p) {
            if (ch == '\'') quoted = !quoted
            out.append(if (!quoted && ch == 'H') 'h' else ch)
        }
        return out.toString()
    }

    private fun shown(layers: List<Layer>): Sequence<DataRef.Time> = layers.asSequence().flatMap { l ->
        when (l) {
            is Layer.Text -> l.content.asSequence().mapNotNull { (it as? TextSegment.Chip)?.data as? DataRef.Time }
            is Layer.Group -> shown(l.children)
            else -> emptySequence()
        }
    }

    /** True when the design shows a 24-hour time anywhere. */
    fun shows24(project: WidgetProject) = shown(project.layers).any { pattern(it.pattern) != it.pattern }

    fun convert(layers: List<Layer>): List<Layer> = layers.map { l ->
        when (l) {
            is Layer.Text -> l.copy(
                content = l.content.map { s ->
                    val ref = (s as? TextSegment.Chip)?.data as? DataRef.Time
                    if (ref != null) TextSegment.Chip(ref.copy(pattern = pattern(ref.pattern))) else s
                },
            )
            is Layer.Group -> l.copy(children = convert(l.children))
            else -> l
        }
    }

    /**
     * The gallery designs that show a 24-hour time. Kept as a list so the gallery doesn't have to
     * build every design at startup to find them; a test checks it against the real designs.
     */
    val keys: Set<String> = setOf(
        "tilesorb", "c_tall", "x_hours", "mx_tag_stack", "di_block_red", "di_thin_tall", "di_bold_tall", "di_maze", "di_maze_tile",
        "di_condensed", "di_quote", "di_dots_red_base", "di_dots_wave", "di_dots_cookie", "di_varsity", "di_pixel_stack", "di_dots_square",
        "di_dots_today", "di_dots_pill", "di_dots_tall_pill", "di_dots_date", "di_serif_date", "di_big_dots", "di_pixel_3d", "di_date_bar",
        "di_pixel_outline", "di_pixel_blocks", "gl_time_weather", "gl_lock", "gl_droplet", "gl_capsule", "gl_day", "mo_dial", "mo_silver",
        "ne_mint_dots", "ne_green_glow", "ne_lime_bento", "ne_lime_stripes", "ne_lime_tiles", "ne_blue_tiles",
        "ty_sentence", "ty_orange_thin", "ty_half_outline", "ty_alarm_stack", "ty_good_day", "ty_tall_glass", "ty_day_pill",
        "da_week_weather", "da_folder_week", "da_blocky_day", "da_leaf_glass_sun", "da_venn_time", "da_dot_clock_battery", "da_amber_reflection", "da_arch_tiles", "da_script_day", "da_month_strip", "da_glow_bar", "da_marker_clock", "da_script_date",
        "tu_pebble",
    )

    /** The 12-hour twin of [t], or null when it shows no 24-hour time. */
    fun twin(t: Template): Template? {
        if (t.key !in keys) return null
        val title = "${t.title} (12-hour)"
        return Template(
            "${t.key}_12h", title, t.description, t.gridColumns, t.gridRows,
            { t.build().let { p -> p.copy(name = title, layers = convert(p.layers)) } },
            pack = t.pack, topics = t.topics,
        )
    }

    /** [list] with each 24-hour clock followed by its 12-hour twin. */
    fun withTwins(list: List<Template>): List<Template> = list.flatMap { t -> listOfNotNull(t, twin(t)) }
}
