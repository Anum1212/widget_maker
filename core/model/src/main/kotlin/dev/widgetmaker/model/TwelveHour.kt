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

    /** The 12-hour twin of [t], or null when it shows no 24-hour time. */
    fun twin(t: Template): Template? {
        if (!shows24(t.build())) return null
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
