package dev.widgetmaker.app.widget

import android.content.Context
import dev.widgetmaker.model.DataRef
import dev.widgetmaker.model.DataSnapshot
import dev.widgetmaker.model.DataUsage
import dev.widgetmaker.model.DataValue
import dev.widgetmaker.model.Flips
import dev.widgetmaker.model.WidgetProject
import dev.widgetmaker.model.serialization.WidgetJson
import org.json.JSONArray
import org.json.JSONObject

/**
 * What each widget's flip cards showed last, kept on disk. Minute redraws often start in a fresh
 * process, so memory alone would forget the old face and the card couldn't flip from it.
 * Only the values the flip cards read are kept, together with a fingerprint of the design.
 */
class FlipMemory(context: Context) {
    private val prefs = context.getSharedPreferences("flip_memory", Context.MODE_PRIVATE)

    private fun fingerprint(project: WidgetProject) = WidgetJson.encode(project).hashCode()
    private fun key(ref: DataRef) = WidgetJson.format.encodeToString(DataRef.serializer(), ref)

    /** The data the cards last showed, if it was saved for this same design. */
    fun recall(widgetId: Int, project: WidgetProject, now: DataSnapshot): DataSnapshot? {
        val raw = prefs.getString("w$widgetId", null) ?: return null
        val o = runCatching { JSONObject(raw) }.getOrNull() ?: return null
        if (o.optInt("p") != fingerprint(project)) return null
        val values = o.optJSONObject("v") ?: return null
        return DataSnapshot { ref ->
            values.optJSONArray(key(ref))?.let { a ->
                DataValue(a.optString(0), if (a.isNull(1)) null else a.optDouble(1), if (a.isNull(2)) null else a.optBoolean(2))
            } ?: now.resolve(ref)
        }
    }

    /** Saves what the flip cards show now. Designs without flip cards save nothing. */
    fun remember(widgetId: Int, project: WidgetProject, data: DataSnapshot) {
        val cards = Flips.cards(project, data)
        if (cards.isEmpty()) {
            if (prefs.contains("w$widgetId")) forget(widgetId)
            return
        }
        val values = JSONObject()
        for (ref in DataUsage.refs(cards.map { it.group })) {
            val v = data.resolve(ref)
            values.put(key(ref), JSONArray().put(v.text).put(v.number ?: JSONObject.NULL).put(v.bool ?: JSONObject.NULL))
        }
        prefs.edit().putString("w$widgetId", JSONObject().put("p", fingerprint(project)).put("v", values).toString()).apply()
    }

    fun forget(widgetId: Int) = prefs.edit().remove("w$widgetId").apply()
}
