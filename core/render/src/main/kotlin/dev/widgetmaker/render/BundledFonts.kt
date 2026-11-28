package dev.widgetmaker.render

import android.content.Context
import android.content.res.AssetManager
import android.graphics.Typeface
import kotlin.math.abs

/** One file of a bundled family. [weight] is null for a variable font that covers every weight. */
class FontFile(val path: String, val weight: Int?)

/** A font family shipped in the app (assets/fonts), all under the SIL Open Font or Apache license. */
class BundledFont(val key: String, val name: String, val category: String, val files: List<FontFile>)

/**
 * The popular fonts bundled with the app, from Google Fonts (github.com/google/fonts).
 * Variable fonts get the exact weight through their 'wght' axis; single-weight fonts use the
 * nearest file, and Android thickens it when a much heavier weight is asked for.
 */
object BundledFonts {
    @Volatile private var assets: AssetManager? = null

    /** Call once with any context, before the renderer draws bundled fonts. */
    fun install(context: Context) {
        if (assets == null) assets = context.applicationContext.assets
    }

    val categories = listOf("Sans", "Condensed", "Rounded", "Serif", "Display", "Neon", "Script", "Digital")

    private fun v(path: String) = listOf(FontFile("fonts/$path", null))

    val all: List<BundledFont> = listOf(
        BundledFont("inter", "Inter", "Sans", v("interopszwght.ttf")),
        BundledFont("poppins", "Poppins", "Sans", listOf(FontFile("fonts/poppins_regular.ttf", 400), FontFile("fonts/poppins_bold.ttf", 700), FontFile("fonts/poppins_black.ttf", 900))),
        BundledFont("montserrat", "Montserrat", "Sans", v("montserratwght.ttf")),
        BundledFont("opensans", "Open Sans", "Sans", v("opensanswdthwght.ttf")),
        BundledFont("raleway", "Raleway", "Sans", v("ralewaywght.ttf")),
        BundledFont("nunito", "Nunito", "Rounded", v("nunitowght.ttf")),
        BundledFont("rubik", "Rubik", "Sans", v("rubikwght.ttf")),
        BundledFont("manrope", "Manrope", "Sans", v("manropewght.ttf")),
        BundledFont("dmsans", "DM Sans", "Sans", v("dmsansopszwght.ttf")),
        BundledFont("spacegrotesk", "Space Grotesk", "Sans", v("spacegroteskwght.ttf")),
        BundledFont("outfit", "Outfit", "Sans", v("outfitwght.ttf")),
        BundledFont("urbanist", "Urbanist", "Sans", v("urbanistwght.ttf")),
        BundledFont("plusjakartasans", "Plus Jakarta Sans", "Sans", v("plusjakartasanswght.ttf")),
        BundledFont("sora", "Sora", "Sans", v("sorawght.ttf")),
        BundledFont("lexend", "Lexend", "Sans", v("lexendwght.ttf")),
        BundledFont("worksans", "Work Sans", "Sans", v("worksanswght.ttf")),
        BundledFont("figtree", "Figtree", "Sans", v("figtreewght.ttf")),
        BundledFont("bricolagegrotesque", "Bricolage Grotesque", "Display", v("bricolagegrotesqueopszwdthwght.ttf")),
        BundledFont("unbounded", "Unbounded", "Display", v("unboundedwght.ttf")),
        BundledFont("syne", "Syne", "Display", v("synewght.ttf")),
        BundledFont("archivo", "Archivo", "Sans", v("archivowdthwght.ttf")),
        BundledFont("oswald", "Oswald", "Condensed", v("oswaldwght.ttf")),
        BundledFont("bigshouldersdisplay", "Big Shoulders", "Condensed", v("bigshouldersdisplaywght.ttf")),
        BundledFont("teko", "Teko", "Condensed", v("tekowght.ttf")),
        BundledFont("bebasneue", "Bebas Neue", "Condensed", listOf(FontFile("fonts/bebasneue_regular.ttf", 400))),
        BundledFont("anton", "Anton", "Condensed", listOf(FontFile("fonts/anton_regular.ttf", 400))),
        BundledFont("fredoka", "Fredoka", "Rounded", v("fredokawdthwght.ttf")),
        BundledFont("quicksand", "Quicksand", "Rounded", v("quicksandwght.ttf")),
        BundledFont("comfortaa", "Comfortaa", "Rounded", v("comfortaawght.ttf")),
        BundledFont("baloo2", "Baloo 2", "Rounded", v("baloo2wght.ttf")),
        BundledFont("dosis", "Dosis", "Rounded", v("dosiswght.ttf")),
        BundledFont("lilitaone", "Lilita One", "Rounded", listOf(FontFile("fonts/lilitaone_regular.ttf", 400))),
        BundledFont("playfairdisplay", "Playfair Display", "Serif", v("playfairdisplaywght.ttf")),
        BundledFont("lora", "Lora", "Serif", v("lorawght.ttf")),
        BundledFont("fraunces", "Fraunces", "Serif", v("frauncessoftwonkopszwght.ttf")),
        BundledFont("dmserifdisplay", "DM Serif Display", "Serif", listOf(FontFile("fonts/dmserifdisplay_regular.ttf", 400))),
        BundledFont("instrumentserif", "Instrument Serif", "Serif", listOf(FontFile("fonts/instrumentserif_regular.ttf", 400))),
        BundledFont("abrilfatface", "Abril Fatface", "Serif", listOf(FontFile("fonts/abrilfatface_regular.ttf", 400))),
        BundledFont("archivoblack", "Archivo Black", "Display", listOf(FontFile("fonts/archivoblack_regular.ttf", 400))),
        BundledFont("bungee", "Bungee", "Display", listOf(FontFile("fonts/bungee_regular.ttf", 400))),
        BundledFont("righteous", "Righteous", "Display", listOf(FontFile("fonts/righteous_regular.ttf", 400))),
        BundledFont("shrikhand", "Shrikhand", "Display", listOf(FontFile("fonts/shrikhand_regular.ttf", 400))),
        BundledFont("alfaslabone", "Alfa Slab One", "Display", listOf(FontFile("fonts/alfaslabone_regular.ttf", 400))),
        BundledFont("rubikmonoone", "Rubik Mono One", "Display", listOf(FontFile("fonts/rubikmonoone_regular.ttf", 400))),
        BundledFont("blackopsone", "Black Ops One", "Display", listOf(FontFile("fonts/blackopsone_regular.ttf", 400))),
        BundledFont("monoton", "Monoton", "Neon", listOf(FontFile("fonts/monoton_regular.ttf", 400))),
        BundledFont("tiltneon", "Tilt Neon", "Neon", v("tiltneonxrotyrot.ttf")),
        BundledFont("audiowide", "Audiowide", "Neon", listOf(FontFile("fonts/audiowide_regular.ttf", 400))),
        BundledFont("orbitron", "Orbitron", "Neon", v("orbitronwght.ttf")),
        BundledFont("exo2", "Exo 2", "Neon", v("exo2wght.ttf")),
        BundledFont("pacifico", "Pacifico", "Script", listOf(FontFile("fonts/pacifico_regular.ttf", 400))),
        BundledFont("lobster", "Lobster", "Script", listOf(FontFile("fonts/lobster_regular.ttf", 400))),
        BundledFont("dancingscript", "Dancing Script", "Script", v("dancingscriptwght.ttf")),
        BundledFont("caveat", "Caveat", "Script", v("caveatwght.ttf")),
        BundledFont("greatvibes", "Great Vibes", "Script", listOf(FontFile("fonts/greatvibes_regular.ttf", 400))),
        BundledFont("satisfy", "Satisfy", "Script", listOf(FontFile("fonts/satisfy_regular.ttf", 400))),
        BundledFont("kaushanscript", "Kaushan Script", "Script", listOf(FontFile("fonts/kaushanscript_regular.ttf", 400))),
        BundledFont("jetbrainsmono", "JetBrains Mono", "Digital", v("jetbrainsmonowght.ttf")),
        BundledFont("spacemono", "Space Mono", "Digital", listOf(FontFile("fonts/spacemono_regular.ttf", 400), FontFile("fonts/spacemono_bold.ttf", 700))),
        BundledFont("sharetechmono", "Share Tech Mono", "Digital", listOf(FontFile("fonts/sharetechmono_regular.ttf", 400))),
        BundledFont("majormonodisplay", "Major Mono Display", "Digital", listOf(FontFile("fonts/majormonodisplay_regular.ttf", 400))),
        BundledFont("doto", "Doto", "Digital", v("dotorondwght.ttf")),
        BundledFont("sixtyfour", "Sixtyfour", "Digital", v("sixtyfourbledscan.ttf")),
        BundledFont("silkscreen", "Silkscreen", "Digital", listOf(FontFile("fonts/silkscreen_regular.ttf", 400), FontFile("fonts/silkscreen_bold.ttf", 700))),
        BundledFont("pressstart2p", "Press Start 2P", "Digital", listOf(FontFile("fonts/pressstart2p_regular.ttf", 400))),
        BundledFont("vt323", "VT323", "Digital", listOf(FontFile("fonts/vt323_regular.ttf", 400))),
    )

    private val byKey = all.associateBy { it.key }

    operator fun get(key: String): BundledFont? = byKey[key]

    /** The typeface for [key] at [weight], or null if it isn't a bundled font or fonts aren't installed. */
    fun typeface(key: String, weight: Int, italic: Boolean): Typeface? {
        val font = byKey[key] ?: return null
        val am = assets ?: return null
        val w = weight.coerceIn(100, 900)
        return runCatching {
            val variable = font.files.firstOrNull { it.weight == null }
            if (variable != null) {
                // Doto's dots are square unless its roundness axis is turned up.
                val extra = if (key == "doto") ", 'ROND' 100" else ""
                val tf = Typeface.Builder(am, variable.path).setFontVariationSettings("'wght' $w$extra").setWeight(w).build()
                if (italic) Typeface.create(tf, w, true) else tf
            } else {
                val file = font.files.minByOrNull { abs((it.weight ?: 400) - w) } ?: return null
                val tf = Typeface.Builder(am, file.path).setWeight(file.weight ?: 400).build()
                Typeface.create(tf, w, italic)
            }
        }.getOrNull()
    }
}
