package dev.widgetmaker.app

import android.app.Application
import dev.widgetmaker.app.data.NoteBook
import dev.widgetmaker.render.BundledFonts
import dev.widgetmaker.render.NotesPainter

/** Runs before any activity, widget update or receiver, so fonts and notes are always ready to draw. */
class StudioApp : Application() {
    override fun onCreate() {
        super.onCreate()
        BundledFonts.install(this)
        val notes = NoteBook.get(this)
        NotesPainter.notebook = notes::get
    }
}
