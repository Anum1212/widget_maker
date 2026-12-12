package dev.widgetmaker.model

/**
 * Forecast days for whole layers: a weather icon or a group of weather text shows today (0),
 * tomorrow (1) and so on. Every weather value inside, in text or in the rules that switch the
 * icon's pictures, moves to the chosen day together.
 */
object Forecast {
    /** The forecast day the layer shows, or null when nothing inside it uses the weather. */
    fun dayOf(layer: Layer): Int? = refs(layer).firstOrNull()?.day

    fun setDay(layer: Layer, day: Int): Layer {
        val moved = layer.withRules(layer.rules.map { r -> r.copy(condition = cond(r.condition, day)) })
        return when (moved) {
            is Layer.Text -> moved.copy(content = moved.content.map { s -> ((s as? TextSegment.Chip)?.data as? DataRef.Weather)?.let { TextSegment.Chip(it.copy(day = day)) } ?: s })
            is Layer.Group -> moved.copy(children = moved.children.map { setDay(it, day) })
            else -> moved
        }
    }

    private fun cond(c: Condition, day: Int): Condition = when (c) {
        is Condition.Compare -> (c.data as? DataRef.Weather)?.let { c.copy(data = it.copy(day = day)) } ?: c
        is Condition.AllOf -> c.copy(conditions = c.conditions.map { cond(it, day) })
        is Condition.AnyOf -> c.copy(conditions = c.conditions.map { cond(it, day) })
        is Condition.Not -> c.copy(condition = cond(c.condition, day))
    }

    private fun refs(c: Condition): Sequence<DataRef.Weather> = when (c) {
        is Condition.Compare -> listOfNotNull(c.data as? DataRef.Weather).asSequence()
        is Condition.AllOf -> c.conditions.asSequence().flatMap { refs(it) }
        is Condition.AnyOf -> c.conditions.asSequence().flatMap { refs(it) }
        is Condition.Not -> refs(c.condition)
    }

    private fun refs(layer: Layer): Sequence<DataRef.Weather> {
        val own = layer.rules.asSequence().flatMap { refs(it.condition) } + when (layer) {
            is Layer.Text -> layer.content.asSequence().mapNotNull { (it as? TextSegment.Chip)?.data as? DataRef.Weather }
            else -> emptySequence()
        }
        return own + ((layer as? Layer.Group)?.children?.asSequence()?.flatMap { refs(it) } ?: emptySequence())
    }
}
