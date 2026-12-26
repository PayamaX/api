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

class PayamakReportProtectedServiceFlagTest : PayamakReportProtectedServiceTestBase() {
	@Test
	fun `when a report is flagged, then it is marked and saved`() {
		// Arrange
		val entity = report(flagged = false)
		given(entity)

		// Act
		val updated = runBlocking { service.flag(entity.globalId, true) }

		// Assert
		assertEquals(true, updated.flagged)
		assertEquals(PayamakReportStates.PENDING, updated.state)
		runBlocking {
			verify(repo).findByGlobalId(entity.globalId)
			verify(repo).save(entity)
		}
		verifyNoInteractions(ruleResultRepo, entityTemplate, sorts)
	}

	@Test
	fun `when a report is unflagged, then its flag is cleared and saved`() {
		// Arrange
		val entity = report(state = PayamakReportStates.REVIEWED, flagged = true, decidedDiagnostics = PayamakReportDiagnostics.Useful)
		given(entity)

		// Act
		val updated = runBlocking { service.flag(entity.globalId, false) }

		// Assert
		assertEquals(false, updated.flagged)
		assertEquals(PayamakReportStates.REVIEWED, updated.state)
		assertEquals(PayamakReportDiagnostics.Useful, updated.decidedDiagnostics)
		runBlocking {
			verify(repo).findByGlobalId(entity.globalId)
			verify(repo).save(entity)
		}
		verifyNoInteractions(ruleResultRepo, entityTemplate, sorts)
	}

	@Test
	fun `when the flag already matches, then the report is not saved`() {
		// Arrange
		val entity = report(flagged = true, reviewerComment = "untouched")
		given(entity)

		// Act
		val updated = runBlocking { service.flag(entity.globalId, true) }

		// Assert
		assertEquals(true, updated.flagged)
		assertEquals("untouched", updated.reviewerComment)
		runBlocking {
			verify(repo).findByGlobalId(entity.globalId)
			verify(repo, never()).save(any())
		}
		verifyNoInteractions(ruleResultRepo, entityTemplate, sorts)
	}

	@Test
	fun `when the flagged report is missing, then the call is rejected`() {
		// Arrange
		val missing = UUID.randomUUID()
		given(null)

		// Act
		val error = assertFailsWith<EntityNotFoundException> {
			runBlocking { service.flag(missing, true) }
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
