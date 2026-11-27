package dev.widgetmaker.model

/**
 * Rules for `.zip` project bundles. The file I/O lives in the app; this object only holds the pure logic.
 *
 * Layout:
 * ```
 * project.json       the WidgetProject (WidgetJson; older schema versions are migrated on import)
 * fonts/<file>       imported fonts, referenced by Asset.path
 * images/<file>      imported images
 * ```
 */
object Bundle {
    const val PROJECT_ENTRY = "project.json"
    const val MAX_ENTRIES = 200
    const val MAX_TOTAL_BYTES = 60L * 1024 * 1024
    const val MAX_PROJECT_BYTES = 4L * 1024 * 1024

    private val safeAsset = Regex("^(fonts|images)/[A-Za-z0-9._-]{1,80}$")

    /** Only these entries are read. Anything else, including any path tricks, is ignored. */
    fun isAllowedEntry(name: String): Boolean =
        name == PROJECT_ENTRY || (safeAsset.matches(name) && !name.contains(".."))

    /** Asset ids the design actually uses: image layers and imported fonts. */
    fun referencedAssets(project: WidgetProject): Set<String> {
        val out = mutableSetOf<String>()
        fun walk(layers: List<Layer>) {
            for (l in layers) when (l) {
                is Layer.Image -> if (l.assetId.isNotBlank()) out += l.assetId
                is Layer.Text -> (l.style.font as? FontRef.Asset)?.let { out += it.assetId }
                is Layer.MonthGrid -> (l.font as? FontRef.Asset)?.let { out += it.assetId }
                is Layer.WordClock -> (l.font as? FontRef.Asset)?.let { out += it.assetId }
                is Layer.Notes -> (listOf(l.font) + l.doc.runs.mapNotNull { it.style.font }).forEach { f -> (f as? FontRef.Asset)?.let { out += it.assetId } }
                is Layer.Group -> walk(l.children)
                else -> Unit
            }
        }
        walk(project.layers)
        return out
    }

    /** Drops assets the design no longer uses, so exports and storage stay small. */
    fun pruneAssets(project: WidgetProject): WidgetProject {
        val used = referencedAssets(project)
        return project.copy(assets = project.assets.filter { it.id in used })
    }

    /** Renames asset ids everywhere they appear, so imported assets can't clash with existing ones. */
    fun remapAssets(project: WidgetProject, ids: Map<String, String>): WidgetProject {
        fun font(f: FontRef) = if (f is FontRef.Asset && f.assetId in ids) FontRef.Asset(ids.getValue(f.assetId)) else f
        fun walk(layers: List<Layer>): List<Layer> = layers.map { l ->
            when (l) {
                is Layer.Image -> l.copy(assetId = ids[l.assetId] ?: l.assetId)
                is Layer.Text -> l.copy(style = l.style.copy(font = font(l.style.font)))
                is Layer.Group -> l.copy(children = walk(l.children))
                else -> l
            }
        }
        return project.copy(
            layers = walk(project.layers),
            assets = project.assets.map { a ->
                val n = ids[a.id] ?: return@map a
                a.copy(id = n, path = a.path.substringBeforeLast('/') + "/" + n + "." + a.path.substringAfterLast('.'))
            },
        )
    }
}
