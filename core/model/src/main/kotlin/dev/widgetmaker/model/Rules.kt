package dev.widgetmaker.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * "If [Battery %] < 20 → Change Fill Color to Red".
 * Rules run in order, and when several change the same property the last one wins.
 */
@Serializable
data class VisualRule(
    val id: String,
    val condition: Condition,
    val effects: List<Effect>,
    val enabled: Boolean = true,
)

@Serializable
enum class CompareOp(val symbol: String) {
    Less("<"), LessOrEqual("≤"), Greater(">"), GreaterOrEqual("≥"), Equals("="), NotEquals("≠"), Contains("contains")
}

@Serializable
sealed interface Operand {
    @Serializable @SerialName("number") data class Number(val value: Double) : Operand
    @Serializable @SerialName("text") data class Text(val value: String) : Operand
    @Serializable @SerialName("bool") data class Bool(val value: Boolean) : Operand
}

@Serializable
sealed interface Condition {
    @Serializable @SerialName("compare")
    data class Compare(val data: DataRef, val op: CompareOp, val value: Operand) : Condition

    @Serializable @SerialName("all")
    data class AllOf(val conditions: List<Condition>) : Condition

    @Serializable @SerialName("any")
    data class AnyOf(val conditions: List<Condition>) : Condition

    @Serializable @SerialName("not")
    data class Not(val condition: Condition) : Condition
}

@Serializable
sealed interface Effect {
    /** Shape fill, or text fill for text layers. */
    @Serializable @SerialName("fill") data class SetFill(val fill: Fill) : Effect
    @Serializable @SerialName("strokeColor") data class SetStrokeColor(val color: Argb) : Effect
    @Serializable @SerialName("opacity") data class SetOpacity(val opacity: Float) : Effect
    @Serializable @SerialName("visible") data class SetVisible(val visible: Boolean) : Effect
    @Serializable @SerialName("rotation") data class SetRotation(val degrees: Float) : Effect
    @Serializable @SerialName("offset") data class Offset(val dx: Float, val dy: Float) : Effect
}

object RuleEngine {
    fun evaluate(condition: Condition, data: DataSnapshot): Boolean = when (condition) {
        is Condition.AllOf -> condition.conditions.all { evaluate(it, data) }
        is Condition.AnyOf -> condition.conditions.any { evaluate(it, data) }
        is Condition.Not -> !evaluate(condition.condition, data)
        is Condition.Compare -> compare(data.resolve(condition.data), condition.op, condition.value)
    }

    private fun compare(v: DataValue, op: CompareOp, rhs: Operand): Boolean {
        if (op == CompareOp.Contains) {
            val needle = when (rhs) {
                is Operand.Text -> rhs.value
                is Operand.Number -> rhs.value.toString()
                is Operand.Bool -> rhs.value.toString()
            }
            return v.text.contains(needle, ignoreCase = true)
        }
        val c: Int = when (rhs) {
            is Operand.Number -> (v.number ?: v.text.filter { it.isDigit() || it == '.' || it == '-' }.toDoubleOrNull()
                ?: return false).compareTo(rhs.value)
            is Operand.Bool -> if ((v.bool ?: return false) == rhs.value) 0 else 1
            is Operand.Text -> v.text.compareTo(rhs.value, ignoreCase = true)
        }
        return when (op) {
            CompareOp.Less -> c < 0
            CompareOp.LessOrEqual -> c <= 0
            CompareOp.Greater -> c > 0
            CompareOp.GreaterOrEqual -> c >= 0
            CompareOp.Equals -> c == 0
            CompareOp.NotEquals -> c != 0
            CompareOp.Contains -> error("handled above")
        }
    }

    /** Returns [layer] with the effects of every matching rule applied (non-recursive). */
    fun apply(layer: Layer, data: DataSnapshot): Layer {
        if (layer.rules.isEmpty()) return layer
        var out = layer
        for (rule in layer.rules) {
            if (!rule.enabled || !evaluate(rule.condition, data)) continue
            for (e in rule.effects) out = applyEffect(out, e)
        }
        return out
    }

    private fun applyEffect(layer: Layer, e: Effect): Layer = when (e) {
        is Effect.SetOpacity -> layer.withBase(opacity = e.opacity)
        is Effect.SetVisible -> layer.withBase(visible = e.visible)
        is Effect.SetRotation -> layer.withBase(frame = layer.frame.copy(rotation = e.degrees))
        is Effect.Offset -> layer.withBase(frame = layer.frame.copy(x = layer.frame.x + e.dx, y = layer.frame.y + e.dy))
        is Effect.SetFill -> when (layer) {
            is Layer.Shape -> layer.copy(fill = e.fill)
            is Layer.Text -> layer.copy(style = layer.style.copy(fill = e.fill))
            is Layer.Progress -> layer.copy(fill = e.fill)
            is Layer.Icon -> layer.copy(fill = e.fill)
            is Layer.MonthGrid -> layer.copy(todayFill = e.fill)
            is Layer.WordClock -> layer.copy(litFill = e.fill)
            is Layer.Notes -> (e.fill as? Fill.Solid)?.let { layer.copy(color = it.color) } ?: layer
            else -> layer
        }
        is Effect.SetStrokeColor -> when (layer) {
            is Layer.Shape -> layer.copy(stroke = layer.stroke?.copy(fill = Fill.Solid(e.color)))
            is Layer.Text -> layer.copy(style = layer.style.copy(stroke = layer.style.stroke?.copy(fill = Fill.Solid(e.color))))
            else -> layer
        }
    }
}
