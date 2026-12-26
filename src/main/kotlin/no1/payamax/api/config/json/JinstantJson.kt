package no1.payamax.api.config.json

import io.swagger.v3.oas.models.media.StringSchema
import org.springdoc.core.utils.SpringDocUtils
import org.springframework.boot.jackson.JacksonComponent
import tools.jackson.core.JsonGenerator
import tools.jackson.core.JsonParser
import tools.jackson.core.JsonToken
import tools.jackson.databind.DeserializationContext
import tools.jackson.databind.SerializationContext
import tools.jackson.databind.ValueDeserializer
import tools.jackson.databind.ValueSerializer
import java.time.Instant as Jinstant

/**
 * JSON form of [Jinstant]: epoch seconds, a dot, then the nanoseconds of that second as
 * nine digits. `2234.567890000` is 2234 s and 567890000 ns. The nanoseconds always count
 * forward, so `-1.998500000` is 1.5 ms before the epoch.
 */
@JacksonComponent
class JinstantJson {
	init {
		registerOpenApi()
	}

	class Serializer : ValueSerializer<Jinstant>() {
		override fun serialize(value: Jinstant, gen: JsonGenerator, ctxt: SerializationContext) {
			gen.writeString(format(value))
		}
	}

	class Deserializer : ValueDeserializer<Jinstant>() {
		override fun deserialize(parser: JsonParser, ctxt: DeserializationContext): Jinstant {
			if (parser.currentToken() != JsonToken.VALUE_STRING) {
				return ctxt.reportInputMismatch(Jinstant::class.java, "Instant must be a seconds.nanos string")
			}
			return parse(parser.valueAsString)
				?: ctxt.reportInputMismatch(Jinstant::class.java, "Instant must use the seconds.nanos form, such as 2234.567890000")
		}
	}

	internal companion object {
		private val TEXT = Regex("""(-|\\+)?(0|[1-9]\d*)\.(\d{9})""")

		fun registerOpenApi() {
			SpringDocUtils.getConfig()
				.addSimpleTypesForParameterObject(Jinstant::class.java)
				.replaceWithSchema(Jinstant::class.java, openApiSchema())
		}

		fun openApiSchema(): StringSchema = StringSchema().apply {
			pattern = "^${TEXT.pattern}$"
			example = format(Jinstant.now())
			description = "Epoch seconds, a dot, then the nanoseconds of that second as nine digits."
		}

		fun format(instant: Jinstant): String {
			return "${instant.epochSecond}.${"%09d".format(instant.nano)}"
		}

		fun parse(text: String): Jinstant? {
			val match = TEXT.matchEntire(text) ?: return null
			val parts = text.split('.')
			if(parts.size != 2) return null
			val seconds =parts[0].toLongOrNull() ?: return null
			val nanos = parts[1].toLongOrNull() ?: return null
			return Jinstant.ofEpochSecond(seconds, nanos)
		}

		private fun parts(seconds: String, nanos: Int): Pair<Long, Int> {
			return Pair(seconds.toLong(), nanos)
		}
	}
}
