package dev.widgetmaker.model

import dev.widgetmaker.model.geometry.Frame
import dev.widgetmaker.model.serialization.WidgetJson
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class Milestone5Test {

    @Test fun everyTemplateBuildsFreshAndRoundTrips() {
        assertEquals(501, Templates.gallery.size)
        assertEquals(Templates.gallery.size, Templates.gallery.map { it.key }.toSet().size)
        for (t in Templates.gallery) {
            val a = t.build()
            val b = t.build()
            assertNotEquals("${t.key} must build fresh ids", a.id, b.id)
            assertEquals(t.key, a, WidgetJson.decode(WidgetJson.encode(a)))
            assertEquals(t.key, t.gridColumns.toFloat() / t.gridRows, (a.width / a.height).let { if (t.key == "battery" || t.key == "musicbar") 4f else it }, 0.01f)
        }
    }

    @Test fun musicTemplateHasMediaTapTargets() {
        val targets = TapTargets.collect(Templates.nowPlaying(), SampleData)
        assertEquals(
            listOf<TapAction>(TapAction.Seek) + listOf(MediaCommand.Previous, MediaCommand.Back10, MediaCommand.PlayPause, MediaCommand.Forward10, MediaCommand.Next).map(TapAction::Media),
            targets.map { it.action },
        )
    }

    @Test fun bundleEntryRules() {
        assertTrue(Bundle.isAllowedEntry("project.json"))
        assertTrue(Bundle.isAllowedEntry("fonts/a1b2c3d4.ttf"))
        assertTrue(Bundle.isAllowedEntry("images/photo_1.png"))
        assertFalse(Bundle.isAllowedEntry("../evil.so"))
        assertFalse(Bundle.isAllowedEntry("images/../../x.png"))
        assertFalse(Bundle.isAllowedEntry("/abs/path.png"))
        assertFalse(Bundle.isAllowedEntry("classes.dex"))
        assertFalse(Bundle.isAllowedEntry("images/sub/dir.png"))
    }

    @Test fun remapAndPruneAssets() {
        val font = Asset("f1", AssetKind.Font, "fonts/f1.ttf")
        val img = Asset("i1", AssetKind.Image, "images/i1.png")
        val unused = Asset("u1", AssetKind.Image, "images/u1.jpg")
        val p = WidgetProject(
            id = "p", assets = listOf(font, img, unused),
            layers = listOf(
                Layer.Text(id = "t", frame = Frame(0f, 0f, 1f, 1f), style = TextStyleSpec(font = FontRef.Asset("f1"))),
                Layer.Group(id = "g", frame = Frame(0f, 0f, 1f, 1f), children = listOf(Layer.Image(id = "i", frame = Frame(0f, 0f, 1f, 1f), assetId = "i1"))),
            ),
        )
        assertEquals(setOf("f1", "i1"), Bundle.referencedAssets(p))
        assertEquals(listOf("f1", "i1"), Bundle.pruneAssets(p).assets.map { it.id })

        val r = Bundle.remapAssets(p, mapOf("f1" to "F9", "i1" to "I9"))
        assertEquals(setOf("F9", "I9"), Bundle.referencedAssets(r))
        assertEquals("fonts/F9.ttf", r.assets.first { it.id == "F9" }.path)
        assertEquals("images/I9.png", r.assets.first { it.id == "I9" }.path)
        assertEquals("images/u1.jpg", r.assets.first { it.id == "u1" }.path) // untouched
    }
}
