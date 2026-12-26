package no1.payamax.api.integration.modules.payamakreport

import kotlinx.coroutines.runBlocking
import org.hamcrest.Matchers.nullValue
import org.junit.jupiter.api.Test
import org.springframework.http.MediaType
import org.springframework.security.test.context.support.WithMockUser
import org.springframework.test.web.servlet.ResultActions
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.content
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.status
import java.util.UUID
import kotlin.test.assertEquals

class PutProtectedPayamakReportsTest : PayamakReportProtectedV1TestBase() {
	@Test
	@WithMockUser(roles = ["ADMIN"])
	fun `when several reports are reviewed, then the decision and comment are stored on each`() {
		// Arrange
		val (first, second, other) = runBlocking {
			Triple(
				insert(origin = "PayamaX", state = "POSTPONED", flagged = true),
				insert(origin = "Alerts", state = "PENDING"),
				insert(origin = "Notices", state = "PENDING", reviewerComment = "leave"),
			)
		}

		// Act
		val response = review(listOf(first, second), decidedDiagnostics = "Useful", reviewerComment = "kept")

		// Assert
		response
			.andExpect(status().isOk)
			.andExpect(jsonPath("$.length()").value(2))
			.andExpect(jsonPath("$[0].globalId").value(first.toString()))
			.andExpect(jsonPath("$[0].state").value("REVIEWED"))
			.andExpect(jsonPath("$[0].flagged").value(true))
			.andExpect(jsonPath("$[0].reviewerComment").value("kept"))
			.andExpect(jsonPath("$[0].decidedDiagnostics").value("Useful"))
			.andExpect(jsonPath("$[1].globalId").value(second.toString()))
			.andExpect(jsonPath("$[1].origin").value("Alerts"))
			.andExpect(jsonPath("$[1].reviewerComment").value("kept"))
		runBlocking {
			assertEquals(StoredReport("PayamaX", "REVIEWED", true, "kept", "Useful"), stored(first))
			assertEquals(StoredReport("Alerts", "REVIEWED", false, "kept", "Useful"), stored(second))
			assertEquals(StoredReport("Notices", "PENDING", false, "leave", null), stored(other))
		}
	}

	@Test
	@WithMockUser(roles = ["ADMIN"])
	fun `when the reviewer comment is null, then the stored comments are cleared`() {
		// Arrange
		val globalId = runBlocking { insert(state = "REVIEWED", reviewerComment = "old note", decidedDiagnostics = "Spam") }

		// Act
		val response = review(listOf(globalId), decidedDiagnostics = "Important", reviewerComment = null)

		// Assert
		response
			.andExpect(status().isOk)
			.andExpect(jsonPath("$[0].reviewerComment").value(nullValue()))
			.andExpect(jsonPath("$[0].decidedDiagnostics").value("Important"))
		runBlocking {
			assertEquals(StoredReport("PayamaX", "REVIEWED", false, null, "Important"), stored(globalId))
		}
	}

	@Test
	@WithMockUser(roles = ["ADMIN"])
	fun `when one listed report is missing, then nothing is changed`() {
		// Arrange
		val globalId = runBlocking { insert(state = "PENDING", reviewerComment = "untouched") }
		val missing = UUID.randomUUID()

		// Act
		val response = review(listOf(globalId, missing), decidedDiagnostics = "Spam", reviewerComment = "missing")

		// Assert
		response
			.andExpect(status().isBadRequest)
			.andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
			.andExpect(jsonPath("$.detail").value("No entity found with ids ${arrayOf(missing).contentToString()}"))
		runBlocking {
			assertEquals(StoredReport("PayamaX", "PENDING", false, "untouched", null), stored(globalId))
		}
	}

	@Test
	@WithMockUser(roles = ["ADMIN"])
	fun `when the id list is empty, then the request is rejected`() {
		// Arrange
		val body = """{"globalIds":[],"decidedDiagnostics":"Spam","reviewerComment":null}"""

		// Act
		val response = review(body)

		// Assert
		response
			.andExpect(status().isBadRequest)
			.andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
			.andExpect(jsonPath("$.detail").value("Invalid request content."))
			.andExpect(jsonPath("$.errors[0].field").value("globalIds"))
			.andExpect(jsonPath("$.errors[0].message").value("size must be between 1 and 999"))
	}

	@Test
	@WithMockUser(roles = ["USER"])
	fun `when a caller without ROLE_ADMIN reviews several reports, then access is forbidden`() {
		// Arrange
		val globalId = UUID.randomUUID()

		// Act
		val response = review(listOf(globalId), decidedDiagnostics = "Spam", reviewerComment = null)

		// Assert
		response.expectForbidden()
	}

	@Test
	fun `when a caller with no credentials reviews several reports, then access is forbidden`() {
		// Arrange
		val globalId = UUID.randomUUID()

		// Act
		val response = review(listOf(globalId), decidedDiagnostics = "Spam", reviewerComment = null)

		// Assert
		response.expectForbidden()
	}

	@Test
	fun `when a caller with an untrusted audience reviews several reports, then the response is unauthorized`() {
		// Arrange
		val token = untrustedToken()

		// Act
		val response = review(listOf(UUID.randomUUID()), decidedDiagnostics = "Spam", reviewerComment = null, token = token)

		// Assert
		response.andExpect(status().isUnauthorized)
	}

	@Test
	fun `when a caller with a malformed token reviews several reports, then the response is unauthorized`() {
		// Arrange
		val token = "not-a-jwt"

		// Act
		val response = review(listOf(UUID.randomUUID()), decidedDiagnostics = "Spam", reviewerComment = null, token = token)

		// Assert
		response.andExpect(status().isUnauthorized)
	}

	private fun review(
		globalIds: List<UUID>,
		decidedDiagnostics: String,
		reviewerComment: String?,
		token: String? = null,
	): ResultActions {
		val comment = if (reviewerComment == null) "null" else "\"$reviewerComment\""
		val ids = globalIds.joinToString(",") { "\"$it\"" }
		return review("""{"globalIds":[$ids],"decidedDiagnostics":"$decidedDiagnostics","reviewerComment":$comment}""", token)
	}

	private fun review(body: String, token: String? = null): ResultActions {
		val request = put(REPORTS)
			.contentType(MediaType.APPLICATION_JSON)
			.accept(MediaType.APPLICATION_JSON)
			.content(body)
		return exchange(withToken(request, token))
	}
}
