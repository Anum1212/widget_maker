package dev.widgetmaker.model.serialization

import dev.widgetmaker.model.Argb
import dev.widgetmaker.model.WidgetProject
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerializationException
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import kotlinx.serialization.json.Json

@OptIn(kotlinx.serialization.ExperimentalSerializationApi::class)
object WidgetJson {
    val format: Json = Json {
        classDiscriminator = "type"
        ignoreUnknownKeys = true // newer files still open in older builds
        encodeDefaults = false // compact; defaults are part of the schema
        explicitNulls = false
        prettyPrint = true
        prettyPrintIndent = "  "
    }

    fun encode(project: WidgetProject): String = format.encodeToString(WidgetProject.serializer(), project)

    fun decode(json: String): WidgetProject {
        val p = format.decodeFromString(WidgetProject.serializer(), json)
        return migrate(p)
    }

    /** Upgrade older schema versions here as the format changes. */
    private fun migrate(p: WidgetProject): WidgetProject = when {
        p.schemaVersion > WidgetProject.CURRENT_SCHEMA -> p // best effort; unknown keys were ignored
        else -> p.copy(schemaVersion = WidgetProject.CURRENT_SCHEMA)
    }
}

object ArgbSerializer : KSerializer<Argb> {
    override val descriptor = PrimitiveSerialDescriptor("Argb", PrimitiveKind.STRING)

    override fun serialize(encoder: Encoder, value: Argb) {
        encoder.encodeString("#%08X".format(value.value))
    }

    override fun deserialize(decoder: Decoder): Argb {
        val s = decoder.decodeString().removePrefix("#")
        val v = when (s.length) {
            6 -> ("FF$s").toLong(16)
            8 -> s.toLong(16)
            else -> throw SerializationException("Bad color '#$s', expected #RRGGBB or #AARRGGBB")
        }
        return Argb(v.toInt())
    }
}
