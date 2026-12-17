package dev.widgetmaker.app.widget

import android.content.Context
import dev.widgetmaker.model.ScaleMode

/** Per-widget-instance settings, chosen in the configure screen. */
object WidgetSettings {
    private fun prefs(c: Context) = c.getSharedPreferences("widget_instances", Context.MODE_PRIVATE)

    fun scaleMode(c: Context, id: Int): ScaleMode =
        prefs(c).getString("scale_$id", null)?.let { runCatching { ScaleMode.valueOf(it) }.getOrNull() } ?: ScaleMode.Stretch

    fun setScaleMode(c: Context, id: Int, mode: ScaleMode) = prefs(c).edit().putString("scale_$id", mode.name).apply()

    fun clear(c: Context, id: Int) = prefs(c).edit().remove("scale_$id").apply()
}
