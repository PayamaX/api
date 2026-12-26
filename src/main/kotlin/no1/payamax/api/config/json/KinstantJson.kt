package no1.payamax.api.config.json

import org.springdoc.core.utils.SpringDocUtils
import org.springframework.boot.jackson.JacksonComponent
import tools.jackson.core.JsonGenerator
import tools.jackson.core.JsonParser
import tools.jackson.core.JsonToken
import tools.jackson.databind.DeserializationContext
import tools.jackson.databind.SerializationContext
import tools.jackson.databind.ValueDeserializer
import tools.jackson.databind.ValueSerializer
import kotlin.time.toJavaInstant
import kotlin.time.toKotlinInstant
import kotlin.time.Instant as Kinstant

/** JSON form of [Kinstant]. It is the same text as [JinstantJson] uses for `java.time.Instant`. */
@JacksonComponent
class KinstantJson {
	init {
		registerOpenApi()
	}

	class Serializer : ValueSerializer<Kinstant>() {
		override fun serialize(value: Kinstant, gen: JsonGenerator, ctxt: SerializationContext) {
			gen.writeString(format(value))
		}
	}

	class Deserializer : ValueDeserializer<Kinstant>() {
		override fun deserialize(parser: JsonParser, ctxt: DeserializationContext): Kinstant {
			if (parser.currentToken() != JsonToken.VALUE_STRING) {
				return ctxt.reportInputMismatch(Kinstant::class.java, "Instant must be a seconds.nanos string")
			}
			return parse(parser.valueAsString)
				?: ctxt.reportInputMismatch(Kinstant::class.java, "Instant must use the seconds.nanos form, such as 2234.567890000")
		}
	}

	internal companion object {
		fun registerOpenApi() {
			SpringDocUtils.getConfig()
				.addSimpleTypesForParameterObject(Kinstant::class.java)
				.replaceWithSchema(Kinstant::class.java, JinstantJson.openApiSchema())
		}

		fun format(instant: Kinstant): String = JinstantJson.format(instant.toJavaInstant())

		fun parse(text: String): Kinstant? = JinstantJson.parse(text)?.toKotlinInstant()
	}
}
