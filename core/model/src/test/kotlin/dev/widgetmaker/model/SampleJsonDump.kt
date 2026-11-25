package dev.widgetmaker.model

import dev.widgetmaker.model.serialization.WidgetJson
import org.junit.Test
import java.io.File

/** Writes the starter project's JSON to build/sample-project.json (used in docs/SCHEMA.md). */
class SampleJsonDump {
    @Test fun dump() {
        File("build").mkdirs()
        File("build/sample-project.json").writeText(WidgetJson.encode(Templates.starter()))
    }
}
