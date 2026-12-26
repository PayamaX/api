package no1.payamax.api.integration.modules.payamakreport

import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Test
import org.springframework.http.MediaType
import org.springframework.security.test.context.support.WithMockUser
import org.springframework.test.web.servlet.ResultActions
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.status
import java.util.UUID
import kotlin.test.assertEquals

class PatchProtectedPayamakReportPostponeTest : PayamakReportProtectedV1TestBase() {
	@Test
	@WithMockUser(roles = ["ADMIN"])
	fun `when a pending report is postponed, then it is stored as postponed`() {
		// Arrange
		val globalId = runBlocking { insert(state = "PENDING", flagged = false) }

		// Act
		val response = postpone(globalId)

		// Assert
		response.expectReport(globalId, state = "POSTPONED", flagged = false)
		runBlocking { assertEquals("POSTPONED", stored(globalId).state) }
	}

	@Test
	@WithMockUser(roles = ["ADMIN"])
	fun `when a postponed report is postponed again, then it is unchanged`() {
		// Arrange
		val globalId = runBlocking { insert(state = "POSTPONED", flagged = true, reviewerComment = "waiting") }

		// Act
		val response = postpone(globalId)

		// Assert
		response.expectReport(globalId, state = "POSTPONED", flagged = true, reviewerComment = "waiting")
		runBlocking {
			assertEquals(
				StoredReport("PayamaX", "POSTPONED", true, "waiting", null),
				stored(globalId),
			)
		}
	}

	@Test
	@WithMockUser(roles = ["ADMIN"])
	fun `when the postponed report is missing, then the response is a bad request`() {
		// Arrange
		val missing = UUID.randomUUID()

		// Act
		val response = postpone(missing)

		// Assert
		response.expectMissing("$REPORTS/$missing/postpone")
	}

	@Test
	@WithMockUser(roles = ["USER"])
	fun `when a caller without ROLE_ADMIN postpones a report, then access is forbidden`() {
		// Arrange
		// The caller is authenticated, without the admin role.

		// Act
		val response = postpone(UUID.randomUUID())

		// Assert
		response.expectForbidden()
	}

	@Test
	fun `when a caller with no credentials postpones a report, then access is forbidden`() {
		// Arrange
		// No token and no authenticated test user.

		// Act
		val response = postpone(UUID.randomUUID())

		// Assert
		response.expectForbidden()
	}

	@Test
	fun `when a caller with an untrusted audience postpones a report, then the response is unauthorized`() {
		// Arrange
		val token = untrustedToken()

		// Act
		val response = postpone(UUID.randomUUID(), token = token)

		// Assert
		response.andExpect(status().isUnauthorized)
	}

	@Test
	fun `when a caller with a malformed token postpones a report, then the response is unauthorized`() {
		// Arrange
		val token = "not-a-jwt"

		// Act
		val response = postpone(UUID.randomUUID(), token = token)

		// Assert
		response.andExpect(status().isUnauthorized)
	}

	private fun postpone(globalId: UUID, token: String? = null): ResultActions {
		val request = patch("$REPORTS/$globalId/postpone").accept(MediaType.APPLICATION_JSON)
		return exchange(withToken(request, token))
	}
}
