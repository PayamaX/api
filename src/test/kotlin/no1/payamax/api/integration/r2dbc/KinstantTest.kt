package no1.payamax.api.integration.r2dbc

import kotlinx.coroutines.reactor.awaitSingle
import kotlinx.coroutines.runBlocking
import no1.payamax.api.integration.TestsSuper
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc
import org.springframework.core.convert.ConversionService
import org.springframework.data.annotation.Id
import org.springframework.data.r2dbc.core.R2dbcEntityTemplate
import org.springframework.data.relational.core.mapping.Table
import org.springframework.data.relational.core.query.Criteria
import org.springframework.data.relational.core.query.Query
import org.springframework.r2dbc.core.DatabaseClient
import tools.jackson.databind.json.JsonMapper
import java.time.LocalDateTime
import java.util.UUID
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.time.Instant as Kinstant

@SpringBootTest
@AutoConfigureMockMvc
class KinstantTest : TestsSuper() {
	@field:Autowired
	private lateinit var template: R2dbcEntityTemplate

	@field:Autowired
	private lateinit var client: DatabaseClient

	@field:Autowired
	private lateinit var mapper: JsonMapper

	@field:Autowired
	private lateinit var mvcConversionService: ConversionService

	@Test
	fun `a kinstant is stored as utc and read back`() = runBlocking<Unit> {
		// Act
		val id = template.insert(row()).awaitSingle().id!!

		// Assert
		val raw = client.sql("SELECT created FROM client WHERE id = :id").bind("id", id)
			.map { row, _ -> row.get("created", LocalDateTime::class.java)!! }.one().awaitSingle()
		assertEquals(LocalDateTime.of(2020, 1, 1, 0, 0, 0, 123_456_000), raw)
		val stored = template.selectOne(Query.query(Criteria.where("id").`is`(id)), Row::class.java).awaitSingle()
		assertEquals(MOMENT, stored.created)
		assertNull(stored.deleted)
	}

	@Test
	fun `a kinstant can be used in criteria`() = runBlocking<Unit> {
		// Arrange
		template.insert(row()).awaitSingle()

		// Act
		val equal = template.count(Query.query(Criteria.where("created").`is`(MOMENT)), Row::class.java).awaitSingle()
		val later = template.count(Query.query(Criteria.where("created").greaterThan(MOMENT)), Row::class.java).awaitSingle()

		// Assert
		assertEquals(1L, equal)
		assertEquals(0L, later)
	}

	@Test
	fun `the application reads and writes kinstant json and parameters`() {
		val json = mapper.writeValueAsString(MOMENT)

		assertEquals("\"1577836800.123456000\"", json)
		assertEquals(MOMENT, mapper.readValue(json, Kinstant::class.java))
		assertEquals(MOMENT, mvcConversionService.convert("1577836800.123456000", Kinstant::class.java))
	}

	private fun row() = Row(null, UUID.randomUUID(), "test", MOMENT, MOMENT, null)

	@Table("client")
	class Row(
		@Id var id: Long?,
		var globalId: UUID,
		var name: String,
		var created: Kinstant,
		var updated: Kinstant,
		var deleted: Kinstant?,
	)

	private companion object {
		val MOMENT: Kinstant = Kinstant.parse("2020-01-01T00:00:00.123456Z")
	}
}
