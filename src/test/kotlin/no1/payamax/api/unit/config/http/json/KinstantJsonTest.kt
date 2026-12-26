package no1.payamax.api.unit.config.http.json

import io.swagger.v3.core.converter.AnnotatedType
import io.swagger.v3.core.converter.ModelConverters
import no1.payamax.api.config.json.KinstantJson
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertInstanceOf
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.springdoc.core.converters.AdditionalModelsConverter
import org.springdoc.core.properties.SpringDocConfigProperties
import org.springdoc.core.providers.ObjectMapperProvider
import tools.jackson.databind.DatabindException
import tools.jackson.databind.json.JsonMapper
import tools.jackson.databind.module.SimpleModule
import kotlin.time.Instant as Kinstant

class KinstantJsonTest {
	private val mapper = JsonMapper.builder().addModule(
		SimpleModule()
			.addSerializer(Kinstant::class.java, KinstantJson.Serializer())
			.addDeserializer(Kinstant::class.java, KinstantJson.Deserializer()),
	).build()

	@Test
	fun `when an instant is written, then it is a seconds and nanos string that reads back unchanged`() {
		// Arrange
		val instant = Kinstant.fromEpochSeconds(2, 234_567_890)

		// Act
		val json = mapper.writeValueAsString(instant)
		val restored = mapper.readValue(json, Kinstant::class.java)

		// Assert
		assertEquals("\"2.234567890\"", json)
		assertEquals(instant, restored)
	}

	@Test
	fun `when a negative instant is written, then it keeps its nanoseconds`() {
		// Arrange
		val instant = Kinstant.fromEpochSeconds(-1, 998_500_000)

		// Act
		val json = mapper.writeValueAsString(instant)
		val restored = mapper.readValue(json, Kinstant::class.java)

		// Assert
		assertEquals("\"-1.998500000\"", json)
		assertEquals(instant, restored)
	}

	@Test
	fun `when an object with an instant is written, then the field is one value`() {
		// Arrange
		val sample = Sample(Kinstant.fromEpochSeconds(1, 1))

		// Act
		val json = mapper.writeValueAsString(sample)

		// Assert
		assertEquals("""{"at":"1.000000001"}""", json)
	}

	@Test
	fun `when openapi describes an instant, then it is one string`() {
		// Arrange
		KinstantJson.registerOpenApi()
		val converters = ModelConverters()
		converters.addConverter(AdditionalModelsConverter(ObjectMapperProvider(SpringDocConfigProperties())))

		// Act
		val schema = converters.resolveAsResolvedSchema(AnnotatedType(Kinstant::class.java)).schema

		// Assert
		assertTrue("string" in (schema.types ?: setOf(schema.type)))
		assertNull(schema.properties)
	}

	@Test
	fun `when an instant is read from an object, then it is rejected`() {
		// Arrange
		val json = """{"epochSeconds":1,"nanosecondsOfSecond":2}"""

		// Act
		val failure = runCatching { mapper.readValue(json, Kinstant::class.java) }.exceptionOrNull()

		// Assert
		assertInstanceOf(DatabindException::class.java, failure)
	}

	private data class Sample(val at: Kinstant)
}
