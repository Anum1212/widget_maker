package dev.widgetmaker.app

import android.app.Application
import dev.widgetmaker.render.BundledFonts

/** Runs before any activity, widget update or receiver, so bundled fonts are always ready to draw. */
class StudioApp : Application() {
    override fun onCreate() {
        super.onCreate()
        BundledFonts.install(this)
    }
}
