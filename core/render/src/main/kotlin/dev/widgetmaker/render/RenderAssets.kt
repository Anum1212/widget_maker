package dev.widgetmaker.render

import android.graphics.Bitmap
import android.graphics.Typeface
import dev.widgetmaker.model.FontRef
import dev.widgetmaker.model.LiveImage
import java.util.concurrent.ConcurrentHashMap

/** Gives the renderer fonts and images. The app supplies an implementation backed by project assets. */
interface RenderAssets {
    fun typeface(font: FontRef, weight: Int, italic: Boolean): Typeface
    fun image(assetId: String): Bitmap?
    /** A picture from the phone (album art), or null when there is none right now. */
    fun liveImage(kind: LiveImage): Bitmap? = null
}

/** Platform fonts only. Imported fonts fall back to sans until an asset-aware resolver is supplied. */
open class DefaultRenderAssets : RenderAssets {
    private val cache = ConcurrentHashMap<Triple<FontRef, Int, Boolean>, Typeface>()

    override fun typeface(font: FontRef, weight: Int, italic: Boolean): Typeface =
        cache.getOrPut(Triple(font, weight, italic)) {
            // Bundled Google fonts first (exact weights for variable fonts), then the platform families.
            if (font is FontRef.BuiltIn) BundledFonts.typeface(font.family, weight, italic)?.let { return@getOrPut it }
            val base = when (font) {
                is FontRef.BuiltIn -> builtInFamily(font.family)
                is FontRef.Asset -> loadAsset(font.assetId) ?: Typeface.SANS_SERIF
            }
            Typeface.create(base, weight.coerceIn(100, 900), italic)
        }

    protected open fun loadAsset(assetId: String): Typeface? = null

    override fun image(assetId: String): Bitmap? = null

    companion object {
        /** Families the font browser offers out of the box. */
        val BUILT_IN_FAMILIES = listOf("sans", "serif", "mono", "condensed", "rounded", "cursive")

        fun builtInFamily(name: String): Typeface = when (name) {
            "serif" -> Typeface.SERIF
            "mono" -> Typeface.MONOSPACE
            "condensed" -> Typeface.create("sans-serif-condensed", Typeface.NORMAL)
            "rounded" -> Typeface.create("sans-serif-medium", Typeface.NORMAL)
            "cursive" -> Typeface.create("cursive", Typeface.NORMAL)
            else -> Typeface.SANS_SERIF
        }
    }
}
