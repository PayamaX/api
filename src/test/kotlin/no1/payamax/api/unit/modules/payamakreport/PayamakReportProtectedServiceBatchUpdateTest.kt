package no1.payamax.api.unit.modules.payamakreport

import kotlinx.coroutines.flow.asFlow
import kotlinx.coroutines.runBlocking
import no1.payamax.api.exceptions.InvalidValueException
import no1.payamax.api.modules.payamakreport.PayamakReportBatchPutProtectedInput
import no1.payamax.api.modules.payamakreport.PayamakReportDiagnostics
import no1.payamax.api.modules.payamakreport.PayamakReportEntity
import no1.payamax.api.modules.payamakreport.PayamakReportStates
import org.junit.jupiter.api.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.never
import org.mockito.kotlin.verify
import org.mockito.kotlin.verifyNoInteractions
import org.mockito.kotlin.whenever
import org.springframework.http.HttpStatus
import java.util.UUID
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class PayamakReportProtectedServiceBatchUpdateTest : PayamakReportProtectedServiceTestBase() {
	@Test
	fun `when several reports are updated, then the decision and comment are stored on each`() {
		// Arrange
		val first = report(state = PayamakReportStates.POSTPONED, flagged = true)
		val second = report(state = PayamakReportStates.PENDING)
		givenAll(first, second)

		// Act
		val updated = runBlocking {
			service.update(
				PayamakReportBatchPutProtectedInput(
					globalIds = listOf(first.globalId, second.globalId),
					decidedDiagnostics = PayamakReportDiagnostics.Useful,
					reviewerComment = "kept",
				),
			)
		}

		// Assert
		assertEquals(listOf(first.globalId, second.globalId), updated.map { it.globalId })
		assertEquals(PayamakReportStates.REVIEWED, updated[0].state)
		assertEquals(PayamakReportDiagnostics.Useful, updated[0].decidedDiagnostics)
		assertEquals("kept", updated[0].reviewerComment)
		assertEquals(true, updated[0].flagged)
		assertEquals(PayamakReportStates.REVIEWED, second.state)
		assertEquals("kept", second.reviewerComment)
		runBlocking { verify(repo).saveAll(listOf(first, second)) }
		verifyNoInteractions(ruleResultRepo, entityTemplate, sorts)
	}

	@Test
	fun `when the comment is null, then the stored comment is cleared`() {
		// Arrange
		val entity = report(reviewerComment = "old note", decidedDiagnostics = PayamakReportDiagnostics.Spam)
		givenAll(entity)

		// Act
		val updated = runBlocking {
			service.update(
				PayamakReportBatchPutProtectedInput(
					globalIds = listOf(entity.globalId),
					decidedDiagnostics = PayamakReportDiagnostics.Important,
					reviewerComment = null,
				),
			)
		}

		// Assert
		assertEquals(null, updated.single().reviewerComment)
		assertEquals(PayamakReportDiagnostics.Important, updated.single().decidedDiagnostics)
		assertEquals(PayamakReportStates.REVIEWED, entity.state)
		runBlocking { verify(repo).saveAll(listOf(entity)) }
		verifyNoInteractions(ruleResultRepo, entityTemplate, sorts)
	}

	@Test
	fun `when a report id is repeated, then the report is updated once`() {
		// Arrange
		val entity = report()
		givenAll(entity)

		// Act
		val updated = runBlocking {
			service.update(
				PayamakReportBatchPutProtectedInput(
					globalIds = listOf(entity.globalId, entity.globalId),
					decidedDiagnostics = PayamakReportDiagnostics.Spam,
					reviewerComment = "once",
				),
			)
		}

		// Assert
		assertEquals(1, updated.size)
		assertEquals("once", entity.reviewerComment)
		runBlocking { verify(repo).saveAll(listOf(entity)) }
	}

	@Test
	fun `when the id list is empty, then the update is rejected`() {
		// Arrange
		// No reports are loaded.

		// Act
		val error = assertFailsWith<InvalidValueException> {
			runBlocking {
				service.update(
					PayamakReportBatchPutProtectedInput(
						globalIds = emptyList(),
						decidedDiagnostics = PayamakReportDiagnostics.Spam,
						reviewerComment = null,
					),
				)
			}
		}

		// Assert
		assertEquals(HttpStatus.BAD_REQUEST, error.statusCode)
		assertEquals("GlobalIds is empty", error.body.detail)
		verifyNoInteractions(repo, ruleResultRepo, entityTemplate, sorts)
	}

	@Test
	fun `when any report is missing, then the batch is rejected`() {
		// Arrange
		val entity = report(reviewerComment = "untouched")
		val missing = UUID.randomUUID()
		givenAll(entity)

		// Act
		val error = assertFailsWith<InvalidValueException> {
			runBlocking {
				service.update(
					PayamakReportBatchPutProtectedInput(
						globalIds = listOf(entity.globalId, missing),
						decidedDiagnostics = PayamakReportDiagnostics.Spam,
						reviewerComment = "batch",
					),
				)
			}
		}

		// Assert
		assertEquals(HttpStatus.BAD_REQUEST, error.statusCode)
		assertEquals("No entity found with ids ${arrayOf(missing).contentToString()}", error.body.detail)
		assertEquals("untouched", entity.reviewerComment)
		assertEquals(PayamakReportStates.PENDING, entity.state)
		runBlocking {
			verify(repo).findByGlobalIdIn(any())
			verify(repo, never()).saveAll(any<Iterable<PayamakReportEntity>>())
		}
		verifyNoInteractions(ruleResultRepo, entityTemplate, sorts)
	}

	private fun givenAll(vararg entities: PayamakReportEntity) {
		runBlocking {
			whenever(repo.findByGlobalIdIn(any())).thenReturn(entities.toList())
		}
		whenever(repo.saveAll(any<Iterable<PayamakReportEntity>>())).thenAnswer { invocation ->
			invocation.getArgument<Iterable<PayamakReportEntity>>(0).asFlow()
		}
	}
}
