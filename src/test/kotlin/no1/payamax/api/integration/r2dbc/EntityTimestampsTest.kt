package no1.payamax.api.integration.r2dbc

import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import no1.payamax.api.integration.TestsSuper
import no1.payamax.api.modules.payamakreport.PayamakReportDiagnostics
import no1.payamax.api.modules.payamakreport.PayamakReportEntity
import no1.payamax.api.modules.payamakreport.PayamakReportOriginProtectedPortable
import no1.payamax.api.modules.payamakreport.PayamakReportRepository
import no1.payamax.api.modules.payamakreport.PayamakReportStates
import no1.payamax.api.modules.rankedorigin.RankedOriginEntity
import no1.payamax.api.modules.rankedorigin.RankedOriginRepository
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc
import java.util.UUID
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import java.time.Instant as Jinstant

@SpringBootTest
@AutoConfigureMockMvc
class EntityTimestampsTest : TestsSuper() {
	@field:Autowired
	private lateinit var repository: RankedOriginRepository

	@field:Autowired
	private lateinit var reports: PayamakReportRepository

	@Test
	fun `when an entity is inserted, then created equals updated and deleted is null`() = runBlocking<Unit> {
		// Arrange
		val entity = origin("Alerts")

		// Act
		val id = repository.save(entity).id!!

		// Assert
		val stored = assertNotNull(repository.findById(id))
		assertEquals(LONG_AGO, stored.created)
		assertEquals(LONG_AGO, stored.updated)
		assertNull(stored.deleted)
	}

	@Test
	fun `when an entity is updated, then updated advances and created is unchanged`() = runBlocking<Unit> {
		// Arrange
		val id = repository.save(origin("Alerts")).id!!
		val loaded = assertNotNull(repository.findById(id))
		loaded.created = Jinstant.parse("2021-01-01T00:00:00Z")

		// Act
		repository.save(loaded)

		// Assert
		val stored = assertNotNull(repository.findById(id))
		assertEquals(LONG_AGO, stored.created)
		assertTrue(stored.updated > LONG_AGO)
		assertNull(stored.deleted)
	}

	@Test
	fun `when several entities are saved again, then updated advances on each`() = runBlocking<Unit> {
		// Arrange
		val entities = repository.saveAll(listOf(origin("Alerts"), origin("PayamaX"))).toList()

		// Act
		repository.saveAll(entities).toList()

		// Assert
		val stored = repository.findAll().toList()
		assertEquals(2, stored.size)
		assertTrue(stored.all { it.created == LONG_AGO && it.updated > LONG_AGO })
	}

	@Test
	fun `when report origins are listed, then they carry the timestamps of the ranked origin`() = runBlocking<Unit> {
		// Arrange
		repository.save(origin("Alerts"))
		listOf("Alerts", "Unranked").forEach { reports.save(report(it)) }

		// Act
		val rows = reports.findOrigins("", "", "ASC", 10, 0).map { PayamakReportOriginProtectedPortable.create(it) }

		// Assert
		assertEquals(listOf("Alerts", "Unranked"), rows.map { it.origin })
		val ranked = assertNotNull(rows[0].rankedOrigin)
		assertEquals(LONG_AGO, ranked.created)
		assertEquals(LONG_AGO, ranked.updated)
		assertNull(ranked.deleted)
		assertNull(rows[1].rankedOrigin)
	}

	private fun report(origin: String) = PayamakReportEntity(
		globalId = UUID.randomUUID(),
		state = PayamakReportStates.PENDING,
		origin = origin,
		body = null,
		sha512 = null,
		reporterUserGlobalId = null,
		reporterComment = null,
		reviewerComment = null,
		flagged = false,
		detectedDiagnostics = PayamakReportDiagnostics.Spam,
		expectedDiagnostics = null,
		decidedDiagnostics = null,
		requestKey = UUID.randomUUID(),
	)

	private fun origin(origin: String) = RankedOriginEntity(
		globalId = UUID.randomUUID(),
		origin = origin,
		rank = 0.5f,
		ownerGlobalId = null,
		position = 1,
		created = LONG_AGO,
	)

	private companion object {
		val LONG_AGO: Jinstant = Jinstant.parse("2020-01-01T00:00:00Z")
	}
}
