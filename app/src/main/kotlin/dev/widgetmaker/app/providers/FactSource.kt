package dev.widgetmaker.app.providers

import android.content.Context
import dev.widgetmaker.model.DataValue
import dev.widgetmaker.model.DeviceField
import dev.widgetmaker.model.FunFacts
import java.time.LocalDate

/** Today's fun fact, shared by every widget that shows one. */
object FactSource {
    private fun prefs(context: Context) = context.getSharedPreferences("fun_facts", Context.MODE_PRIVATE)

    fun fields(context: Context): Map<DeviceField, DataValue> {
        val fact = FunFacts.on(LocalDate.now(), prefs(context).getInt("skipped", 0))
        return mapOf(DeviceField.FactText to DataValue(fact.text), DeviceField.FactCreature to DataValue(fact.creature.label))
    }

    /** The arrow was tapped. Tomorrow carries on from there, so a fact seen early doesn't come again the next day. */
    @Synchronized fun next(context: Context) {
        val p = prefs(context)
        p.edit().putInt("skipped", (p.getInt("skipped", 0) + 1) % FunFacts.all.size).apply()
    }
}
