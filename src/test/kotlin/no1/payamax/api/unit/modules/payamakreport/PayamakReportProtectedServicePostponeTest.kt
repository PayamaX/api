package no1.payamax.api.unit.modules.payamakreport

import kotlinx.coroutines.runBlocking
import no1.payamax.api.exceptions.EntityNotFoundException
import no1.payamax.api.modules.payamakreport.PayamakReportDiagnostics
import no1.payamax.api.modules.payamakreport.PayamakReportStates
import org.junit.jupiter.api.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.never
import org.mockito.kotlin.verify
import org.mockito.kotlin.verifyNoInteractions
import org.springframework.http.HttpStatus
import java.util.UUID
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class PayamakReportProtectedServicePostponeTest : PayamakReportProtectedServiceTestBase() {
	@Test
	fun `when a pending report is postponed, then it is marked postponed and saved`() {
		// Arrange
		val entity = report(state = PayamakReportStates.PENDING, flagged = false)
		given(entity)

		// Act
		val updated = runBlocking { service.postpone(entity.globalId) }

		// Assert
		assertEquals(PayamakReportStates.POSTPONED, updated.state)
		assertEquals(false, updated.flagged)
		runBlocking {
			verify(repo).findByGlobalId(entity.globalId)
			verify(repo).save(entity)
		}
		verifyNoInteractions(ruleResultRepo, entityTemplate, sorts)
	}

	@Test
	fun `when a reviewed report is postponed, then its decision is unchanged`() {
		// Arrange
		val entity = report(
			state = PayamakReportStates.REVIEWED,
			flagged = true,
			reviewerComment = "later",
			decidedDiagnostics = PayamakReportDiagnostics.Spam,
		)
		given(entity)

		// Act
		val updated = runBlocking { service.postpone(entity.globalId) }

		// Assert
		assertEquals(PayamakReportStates.POSTPONED, updated.state)
		assertEquals("later", updated.reviewerComment)
		assertEquals(PayamakReportDiagnostics.Spam, updated.decidedDiagnostics)
		assertEquals(true, updated.flagged)
		runBlocking {
			verify(repo).findByGlobalId(entity.globalId)
			verify(repo).save(entity)
		}
		verifyNoInteractions(ruleResultRepo, entityTemplate, sorts)
	}

	@Test
	fun `when the report is already postponed, then it is not saved`() {
		// Arrange
		val entity = report(state = PayamakReportStates.POSTPONED, flagged = true, reviewerComment = "waiting")
		given(entity)

		// Act
		val updated = runBlocking { service.postpone(entity.globalId) }

		// Assert
		assertEquals(PayamakReportStates.POSTPONED, updated.state)
		assertEquals("waiting", updated.reviewerComment)
		runBlocking {
			verify(repo).findByGlobalId(entity.globalId)
			verify(repo, never()).save(any())
		}
		verifyNoInteractions(ruleResultRepo, entityTemplate, sorts)
	}

	@Test
	fun `when the postponed report is missing, then the call is rejected`() {
		// Arrange
		val missing = UUID.randomUUID()
		given(null)

		// Act
		val error = assertFailsWith<EntityNotFoundException> {
			runBlocking { service.postpone(missing) }
		}

		// Assert
		assertEquals(HttpStatus.BAD_REQUEST, error.statusCode)
		runBlocking {
			verify(repo).findByGlobalId(missing)
			verify(repo, never()).save(any())
		}
		verifyNoInteractions(ruleResultRepo, entityTemplate, sorts)
	}
}
