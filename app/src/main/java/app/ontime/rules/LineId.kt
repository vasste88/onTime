package app.ontime.rules

import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder

/** Kind of a line, named as in BKK's API. [OTHER] occurs on planned routes only, e.g. for suburban trains. */
@Serializable
enum class Kind {
    SUBWAY, TRAM, TROLLEYBUS, BUS, OTHER;

    companion object {
        /** Returns the kind for BKK's name; null for those without cards of their own. */
        fun of(name: String): Kind? = entries.firstOrNull { it != OTHER && it.name == name }
    }
}

/** A line by its kind and number. Stored as text, e.g. "TRAM:4". */
@Serializable(with = LineId.AsText::class)
data class LineId(val kind: Kind, val sn: String) {
    override fun toString() = "$kind:$sn"

    object AsText : KSerializer<LineId> {
        override val descriptor = PrimitiveSerialDescriptor("LineId", PrimitiveKind.STRING)
        override fun serialize(encoder: Encoder, value: LineId) = encoder.encodeString(value.toString())
        override fun deserialize(decoder: Decoder) = decoder.decodeString().let { LineId(Kind.valueOf(it.substringBefore(':')), it.substringAfter(':')) }
    }
}
