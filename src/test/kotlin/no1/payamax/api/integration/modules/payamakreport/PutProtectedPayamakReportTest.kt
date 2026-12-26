package no1.payamax.api.integration.modules.payamakreport

import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Test
import org.springframework.http.MediaType
import org.springframework.security.test.context.support.WithMockUser
import org.springframework.test.web.servlet.ResultActions
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.status
import java.util.UUID
import kotlin.test.assertEquals

class PutProtectedPayamakReportTest : PayamakReportProtectedV1TestBase() {
	@Test
	@WithMockUser(roles = ["ADMIN"])
	fun `when a report is reviewed, then the decision is stored and its state is reviewed`() {
		// Arrange
		val globalId = runBlocking { insert(origin = "PayamaX", state = "POSTPONED", flagged = true) }

		// Act
		val response = review(globalId, decidedDiagnostics = "Useful", reviewerComment = "kept")

		// Assert
		response
			.expectReport(globalId, state = "REVIEWED", flagged = true, reviewerComment = "kept", decidedDiagnostics = "Useful")
			.andExpect(jsonPath("$.origin").value("PayamaX"))
		runBlocking {
			assertEquals(
				StoredReport("PayamaX", "REVIEWED", true, "kept", "Useful"),
				stored(globalId),
			)
		}
	}

	@Test
	@WithMockUser(roles = ["ADMIN"])
	fun `when the reviewer comment is null, then the stored comment is cleared`() {
		// Arrange
		val globalId = runBlocking {
			insert(state = "PENDING", reviewerComment = "old note", decidedDiagnostics = "Spam")
		}

		// Act
		val response = review(globalId, decidedDiagnostics = "Important", reviewerComment = null)

		// Assert
		response.expectReport(globalId, state = "REVIEWED", flagged = false, reviewerComment = null, decidedDiagnostics = "Important")
		runBlocking {
			assertEquals(
				StoredReport("PayamaX", "REVIEWED", false, null, "Important"),
				stored(globalId),
			)
		}
	}

	@Test
	@WithMockUser(roles = ["ADMIN"])
	fun `when the reviewed report is missing, then the response is a bad request`() {
		// Arrange
		val missing = UUID.randomUUID()

		// Act
		val response = review(missing, decidedDiagnostics = "Spam", reviewerComment = "missing")

		// Assert
		response.expectMissing("$REPORTS/$missing")
	}

	@Test
	@WithMockUser(roles = ["USER"])
	fun `when a caller without ROLE_ADMIN reviews a report, then access is forbidden`() {
		// Arrange
		val globalId = UUID.randomUUID()

		// Act
		val response = review(globalId, decidedDiagnostics = "Spam", reviewerComment = null)

		// Assert
		response.expectForbidden()
	}

	@Test
	fun `when a caller with no credentials reviews a report, then access is forbidden`() {
		// Arrange
		val globalId = UUID.randomUUID()

		// Act
		val response = review(globalId, decidedDiagnostics = "Spam", reviewerComment = null)

		// Assert
		response.expectForbidden()
	}

	@Test
	fun `when a caller with an untrusted audience reviews a report, then the response is unauthorized`() {
		// Arrange
		val token = untrustedToken()

		// Act
		val response = review(UUID.randomUUID(), decidedDiagnostics = "Spam", reviewerComment = null, token = token)

		// Assert
		response.andExpect(status().isUnauthorized)
	}

	@Test
	fun `when a caller with a malformed token reviews a report, then the response is unauthorized`() {
		// Arrange
		val token = "not-a-jwt"

		// Act
		val response = review(UUID.randomUUID(), decidedDiagnostics = "Spam", reviewerComment = null, token = token)

		// Assert
		response.andExpect(status().isUnauthorized)
	}

	private fun review(globalId: UUID, decidedDiagnostics: String, reviewerComment: String?, token: String? = null): ResultActions {
		val comment = if (reviewerComment == null) "null" else "\"$reviewerComment\""
		val request = put("$REPORTS/$globalId")
			.contentType(MediaType.APPLICATION_JSON)
			.accept(MediaType.APPLICATION_JSON)
			.content("""{"decidedDiagnostics":"$decidedDiagnostics","reviewerComment":$comment}""")
		return exchange(withToken(request, token))
	}
}
