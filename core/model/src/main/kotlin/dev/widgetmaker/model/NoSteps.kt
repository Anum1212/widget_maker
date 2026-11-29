package dev.widgetmaker.model

/**
 * Step counting was dropped: many phones have no step sensor, and it needs an activity
 * permission. Saved designs that still show steps get daylight instead, which every phone has:
 * step counts become the sunset time or daylight left, and step bars and rings follow the day.
 */
object NoSteps {
    fun shows(layers: List<Layer>): Boolean = layers.any { l ->
        when (l) {
            is Layer.Text -> l.content.any { it is TextSegment.Chip && it.data == DataRef.Steps }
            is Layer.Progress -> l.source == DataRef.Steps
            is Layer.Group -> shows(l.children)
            else -> false
        }
    }

    fun fix(p: WidgetProject): WidgetProject = if (shows(p.layers)) p.copy(layers = fix(p.layers)) else p

    private fun fix(layers: List<Layer>): List<Layer> = layers.map { l ->
        when (l) {
            is Layer.Text -> fixText(l)
            is Layer.Progress -> if (l.source == DataRef.Steps) l.copy(source = DataRef.Sun(SunField.DayProgress), min = 0f, max = 100f, name = "Daylight") else l
            is Layer.Group -> l.copy(children = fix(l.children))
            else -> l
        }
    }

    private fun fixText(l: Layer.Text): Layer.Text {
        val words = l.content.filterIsInstance<TextSegment.Plain>().joinToString("") { it.text }.trim()
        // A label next to a step count: "Steps", "Steps today".
        if (l.content.none { it is TextSegment.Chip } && words.lowercase() in setOf("steps", "steps today")) {
            return l.copy(content = listOf(TextSegment.Plain("Daylight")), name = "Daylight label")
        }
        if (l.content.none { it is TextSegment.Chip && it.data == DataRef.Steps }) return l
        // "1,234 steps" reads as "Sunset 5:42 PM"; a bare count becomes the daylight left.
        val withWord = l.content.any { it is TextSegment.Plain && "step" in it.text.lowercase() }
        val content = if (withWord) listOf(TextSegment.Plain("Sunset "), TextSegment.Chip(DataRef.Sun(SunField.Sunset)))
        else l.content.map { if (it is TextSegment.Chip && it.data == DataRef.Steps) TextSegment.Chip(DataRef.Sun(SunField.DaylightLeft)) else it }
        return l.copy(content = content, name = if (withWord) "Sunset" else "Daylight left")
    }
}
