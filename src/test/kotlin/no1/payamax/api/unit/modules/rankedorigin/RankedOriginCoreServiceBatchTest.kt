package no1.payamax.api.unit.modules.rankedorigin

import kotlinx.coroutines.flow.asFlow
import kotlinx.coroutines.runBlocking
import no1.payamax.api.exceptions.InvalidValueException
import no1.payamax.api.modules.rankedorigin.RankedOriginCoreInput
import no1.payamax.api.modules.rankedorigin.RankedOriginCoreService
import no1.payamax.api.modules.rankedorigin.RankedOriginEntity
import no1.payamax.api.modules.rankedorigin.RankedOriginRepository
import org.junit.jupiter.api.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.argumentCaptor
import org.mockito.kotlin.mock
import org.mockito.kotlin.verify
import org.mockito.kotlin.verifyNoInteractions
import org.mockito.kotlin.whenever
import org.springframework.data.r2dbc.core.R2dbcEntityTemplate
import org.springframework.http.HttpStatus
import java.time.Instant as Jinstant
import java.util.UUID
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class RankedOriginCoreServiceBatchTest {
	private val repository: RankedOriginRepository = mock()
	private val service = RankedOriginCoreService(repository, mock<R2dbcEntityTemplate>())

	@Test
	fun `when a batch repeats a new origin, then one origin is created and the later item is applied to it`() {
		// Arrange
		givenStored()

		// Act
		val saved = runBlocking {
			service.persist(
				listOf(
					input(origin = "Alerts", rank = 0.5f, position = 1),
					input(origin = "Alerts", rank = 0.25f, position = 2, comment = "kept"),
				),
			)
		}

		// Assert
		assertEquals(2, saved.size)
		assertEquals(saved[0].globalId, saved[1].globalId)
		assertEquals("Alerts", saved[1].origin)
		assertEquals(0.25f, saved[1].rank)
		assertEquals(2, saved[1].position)
		assertEquals("kept", saved[1].comment)
		assertEquals(1, savedEntities().size)
	}

	@Test
	fun `when a batch has a stored and a new origin, then one is updated and the other is created`() {
		// Arrange
		val globalId = UUID.randomUUID()
		val owner = UUID.randomUUID()
		val stored = stored(globalId, origin = "PayamaX", rank = 1f, deleted = Jinstant.parse("2020-01-01T00:00:00Z"))
		givenStored(stored)

		// Act
		val saved = runBlocking {
			service.persist(
				listOf(
					input(origin = "PayamaX", rank = 0.25f, position = 6, ownerGlobalId = owner, comment = "kept"),
					input(origin = "Alerts", rank = 0.5f, position = 4),
				),
			)
		}

		// Assert
		assertEquals(globalId, saved[0].globalId)
		assertEquals(0.25f, stored.rank)
		assertEquals(6, stored.position)
		assertEquals(owner, stored.ownerGlobalId)
		assertEquals("kept", stored.comment)
		assertEquals(null, stored.deleted)
		assertEquals("Alerts", saved[1].origin)
		assertEquals(0.5f, saved[1].rank)
		assertEquals(2, savedEntities().size)
	}

	@Test
	fun `when a rank is outside 0 to 1, then the batch is rejected`() {
		// Arrange
		// No stored origins are loaded.

		// Act
		val error = assertFailsWith<InvalidValueException> {
			runBlocking { service.persist(listOf(input(origin = "Alerts", rank = 1.01f, position = 1))) }
		}

		// Assert
		assertEquals(HttpStatus.BAD_REQUEST, error.statusCode)
		assertEquals("Rank must be between 0 and 1.", error.body.detail)
		verifyNoInteractions(repository)
	}

	@Test
	fun `when the item list is empty, then the batch is rejected`() {
		// Arrange
		// No stored origins are loaded.

		// Act
		val error = assertFailsWith<InvalidValueException> {
			runBlocking { service.persist(emptyList()) }
		}

		// Assert
		assertEquals(HttpStatus.BAD_REQUEST, error.statusCode)
		assertEquals("Items is empty", error.body.detail)
		verifyNoInteractions(repository)
	}

	private fun givenStored(vararg byOrigin: RankedOriginEntity) {
		runBlocking {
			whenever(repository.findAllByOriginIn(any())).thenReturn(byOrigin.toList())
		}
		whenever(repository.saveAll(any<Iterable<RankedOriginEntity>>())).thenAnswer { invocation ->
			invocation.getArgument<Iterable<RankedOriginEntity>>(0).onEach { entity ->
				if (entity.id == null) {
					entity.id = 10L
				}
			}.asFlow()
		}
	}

	private fun savedEntities(): List<RankedOriginEntity> {
		val saved = argumentCaptor<Iterable<RankedOriginEntity>>()
		runBlocking { verify(repository).saveAll(saved.capture()) }
		return saved.firstValue.toList()
	}

	private fun stored(globalId: UUID, origin: String, rank: Float, deleted: Jinstant? = null) = RankedOriginEntity(
		id = 1L,
		globalId = globalId,
		updated = Jinstant.parse("2020-01-01T00:00:00Z"),
		deleted = deleted,
		origin = origin,
		rank = rank,
		ownerGlobalId = null,
		position = 1,
		comment = null,
	)

	private fun input(
		origin: String,
		rank: Float,
		position: Int,
		ownerGlobalId: UUID? = null,
		comment: String? = null,
	) = RankedOriginCoreInput(origin, rank, ownerGlobalId, position, comment)
}
