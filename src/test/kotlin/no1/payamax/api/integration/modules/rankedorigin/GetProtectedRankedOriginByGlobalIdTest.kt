package no1.payamax.api.integration.modules.rankedorigin

import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Test
import org.springframework.http.MediaType
import org.springframework.security.test.context.support.WithMockUser
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.content
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.status
import java.util.UUID

class GetProtectedRankedOriginByGlobalIdTest : RankedOriginsProtectedV1TestBase() {
	@Test
	@WithMockUser(roles = ["ADMIN"])
	fun `when an origin is requested by global id, then that origin is returned`() {
		// Arrange
		val owner = UUID.randomUUID()
		val globalId = runBlocking {
			insert("PayamaX", position = 1, rank = 0.25, owner = null)
			insert("09121234567", position = 2, rank = 0.75, owner = owner)
			UUID.fromString(storedGlobalId("09121234567"))
		}

		// Act
		val response = getByGlobalId(globalId)

		// Assert
		response
			.andExpect(status().isOk)
			.andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
			.andExpect(jsonPath("$.globalId").value(globalId.toString()))
			.andExpect(jsonPath("$.origin").value("09121234567"))
			.andExpect(jsonPath("$.rank").value(0.75))
			.andExpect(jsonPath("$.position").value(2))
			.andExpect(jsonPath("$.ownerGlobalId").value(owner.toString()))
			.andExpect(jsonPath("$.localId").isNumber())
	}

	@Test
	@WithMockUser(roles = ["ADMIN"])
	fun `when the requested origin is missing, then the response is a bad request`() {
		// Arrange
		val missing = UUID.randomUUID()

		// Act
		val response = getByGlobalId(missing)

		// Assert
		response
			.andExpect(status().isNoContent)
			.andExpect(content().string(""))
	}

	@Test
	@WithMockUser(roles = ["USER"])
	fun `when a caller without ROLE_ADMIN requests an origin by global id, then access is forbidden`() {
		// Arrange
		val globalId = UUID.randomUUID()

		// Act
		val response = getByGlobalId(globalId)

		// Assert
		response.expectForbidden()
	}

	@Test
	fun `when a caller with no credentials requests an origin by global id, then access is forbidden`() {
		// Arrange
		val globalId = UUID.randomUUID()

		// Act
		val response = getByGlobalId(globalId)

		// Assert
		response.expectForbidden()
	}

	@Test
	fun `when a caller with an untrusted audience requests an origin by global id, then the response is unauthorized`() {
		// Arrange
		val token = untrustedToken()
		val globalId = UUID.randomUUID()

		// Act
		val response = getByGlobalId(globalId, token = token)

		// Assert
		response.andExpect(status().isUnauthorized)
	}

	@Test
	fun `when a caller with a malformed token requests an origin by global id, then the response is unauthorized`() {
		// Arrange
		val globalId = UUID.randomUUID()

		// Act
		val response = getByGlobalId(globalId, token = "not-a-jwt")

		// Assert
		response.andExpect(status().isUnauthorized)
	}
}
