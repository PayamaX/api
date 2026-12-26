package no1.payamax.api.integration.modules.rankedorigin

import kotlinx.coroutines.runBlocking
import org.hamcrest.Matchers.matchesPattern
import org.hamcrest.Matchers.nullValue
import org.junit.jupiter.api.Test
import org.springframework.http.MediaType
import org.springframework.security.test.context.support.WithMockUser
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.content
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.status
import java.util.UUID
import kotlin.test.assertEquals

class DeleteProtectedRankedOriginTest : RankedOriginsProtectedV1TestBase() {
	@Test
	@WithMockUser(roles = ["ADMIN"])
	fun `when an origin is deleted, then only that origin is marked deleted`() {
		// Arrange
		val titleId = runBlocking {
			insert("PayamaX", position = 1, rank = 1.0, owner = null)
			insert("09121234567", position = 2, rank = 0.5, owner = null)
			UUID.fromString(storedGlobalId("PayamaX"))
		}

		// Act
		val response = deleteOrigin(titleId)

		// Assert
		response
			.andExpect(status().isOk)
			.andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
			.andExpect(jsonPath("$.globalId").value(titleId.toString()))
			.andExpect(jsonPath("$.origin").value("PayamaX"))
			.andExpect(jsonPath("$.rank").value(1.0))
			.andExpect(jsonPath("$.position").value(1))
			.andExpect(jsonPath("$.ownerGlobalId").value(nullValue()))
			.andExpect(jsonPath("$.localId").isNumber())
		runBlocking {
			assertEquals(1L, countOrigins("PayamaX"))
			assertEquals(true, isDeleted("PayamaX"))
			assertEquals(1L, countOrigins("09121234567"))
			assertEquals(false, isDeleted("09121234567"))
		}
	}

	@Test
	@WithMockUser(roles = ["ADMIN"])
	fun `when the deleted origin is unknown, then the response is a bad request`() {
		// Arrange
		val missing = UUID.randomUUID()

		// Act
		val response = deleteOrigin(missing)

		// Assert
		response
			.andExpect(status().isBadRequest)
			.andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
			.andExpect(jsonPath("$.status").value(400))
			.andExpect(jsonPath("$.title").value("Bad Request"))
			.andExpect(jsonPath("$.detail").value(matchesPattern("RankedOriginEntity with globalId `$uuidPattern` not found\\.")))
	}

	@Test
	@WithMockUser(roles = ["USER"])
	fun `when a caller without ROLE_ADMIN deletes an origin, then access is forbidden`() {
		// Arrange
		val titleId = runBlocking {
			insert("PayamaX", position = 1, rank = 1.0, owner = null)
			UUID.fromString(storedGlobalId("PayamaX"))
		}

		// Act
		val response = deleteOrigin(titleId)

		// Assert
		response.expectForbidden()
		runBlocking { assertEquals(1L, countOrigins("PayamaX")) }
	}

	@Test
	fun `when a caller with no credentials deletes an origin, then access is forbidden`() {
		// Arrange
		val titleId = runBlocking {
			insert("PayamaX", position = 1, rank = 1.0, owner = null)
			UUID.fromString(storedGlobalId("PayamaX"))
		}

		// Act
		val response = deleteOrigin(titleId)

		// Assert
		response.expectForbidden()
		runBlocking { assertEquals(1L, countOrigins("PayamaX")) }
	}

	@Test
	fun `when a caller with an untrusted audience deletes an origin, then the response is unauthorized`() {
		// Arrange
		val token = untrustedToken()
		val titleId = runBlocking {
			insert("PayamaX", position = 1, rank = 1.0, owner = null)
			UUID.fromString(storedGlobalId("PayamaX"))
		}

		// Act
		val response = deleteOrigin(titleId, token = token)

		// Assert
		response.andExpect(status().isUnauthorized)
		runBlocking { assertEquals(1L, countOrigins("PayamaX")) }
	}

	@Test
	fun `when a caller with a malformed token deletes an origin, then the response is unauthorized`() {
		// Arrange
		val titleId = runBlocking {
			insert("PayamaX", position = 1, rank = 1.0, owner = null)
			UUID.fromString(storedGlobalId("PayamaX"))
		}

		// Act
		val response = deleteOrigin(titleId, token = "not-a-jwt")

		// Assert
		response.andExpect(status().isUnauthorized)
		runBlocking { assertEquals(1L, countOrigins("PayamaX")) }
	}
}
