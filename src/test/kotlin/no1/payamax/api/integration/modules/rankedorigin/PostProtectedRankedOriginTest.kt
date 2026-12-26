package no1.payamax.api.integration.modules.rankedorigin

import kotlinx.coroutines.runBlocking
import org.hamcrest.Matchers.nullValue
import org.junit.jupiter.api.Test
import org.springframework.http.MediaType
import org.springframework.security.test.context.support.WithMockUser
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.content
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.status
import java.util.UUID
import kotlin.test.assertEquals

class PostProtectedRankedOriginTest : RankedOriginsProtectedV1TestBase() {
	@Test
	@WithMockUser(roles = ["ADMIN"])
	fun `when a new origin is posted, then it is created`() {
		// Arrange
		val body = originJson(origin = "Alerts", rank = 0.5, position = 4)

		// Act
		val saved = submit(post(ORIGIN), body)

		// Assert
		val storedId = runBlocking { storedGlobalId("Alerts") }
		saved
			.andExpect(status().isOk)
			.andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
			.andExpect(jsonPath("$.globalId").value(storedId))
			.andExpect(jsonPath("$.origin").value("Alerts"))
			.andExpect(jsonPath("$.rank").value(0.5))
			.andExpect(jsonPath("$.position").value(4))
			.andExpect(jsonPath("$.ownerGlobalId").value(nullValue()))
			.andExpect(jsonPath("$.localId").isNumber())
		runBlocking { assertEquals(1L, countOrigins()) }
	}

	@Test
	@WithMockUser(roles = ["ADMIN"])
	fun `when the posted title is already stored, then that origin is updated`() {
		// Arrange
		val origin = "PayamaX"
		val owner = UUID.randomUUID()
		val globalId = runBlocking {
			insert(origin, position = 1, rank = 1.0, owner = null)
			storedGlobalId(origin)
		}
		val body = originJson(
			origin = origin,
			rank = 0.25,
			position = 6,
			ownerGlobalId = owner,
		)

		// Act
		val saved = submit(post(ORIGIN), body)

		// Assert
		saved
			.andExpect(status().isOk)
			.andExpect(jsonPath("$.globalId").value(globalId))
			.andExpect(jsonPath("$.origin").value(origin))
			.andExpect(jsonPath("$.rank").value(0.25))
			.andExpect(jsonPath("$.position").value(6))
			.andExpect(jsonPath("$.ownerGlobalId").value(owner.toString()))
			.andExpect(jsonPath("$.localId").isNumber())
		runBlocking {
			assertEquals(1L, countOrigins())
			assertEquals(globalId, storedGlobalId(origin))
			assertEquals(0.25, storedRank(origin))
		}
	}

	@Test
	@WithMockUser(roles = ["ADMIN"])
	fun `when the posted gsm number is already stored, then that origin is updated`() {
		// Arrange
		val origin = "09121234567"
		val owner = UUID.randomUUID()
		val globalId = runBlocking {
			insert(origin, position = 1, rank = 1.0, owner = null)
			storedGlobalId(origin)
		}
		val body = originJson(
			origin = origin,
			rank = 0.75,
			position = 7,
			ownerGlobalId = owner,
		)

		// Act
		val saved = submit(post(ORIGIN), body)

		// Assert
		saved
			.andExpect(status().isOk)
			.andExpect(jsonPath("$.globalId").value(globalId))
			.andExpect(jsonPath("$.origin").value(origin))
			.andExpect(jsonPath("$.rank").value(0.75))
			.andExpect(jsonPath("$.position").value(7))
			.andExpect(jsonPath("$.ownerGlobalId").value(owner.toString()))
			.andExpect(jsonPath("$.localId").isNumber())
		runBlocking {
			assertEquals(1L, countOrigins())
			assertEquals(globalId, storedGlobalId(origin))
			assertEquals(0.75, storedRank(origin))
		}
	}

	@Test
	@WithMockUser(roles = ["ADMIN"])
	fun `when the rank is 0 or 1, then the origin is accepted`() {
		// Arrange
		val lowest = originJson(origin = "Alerts", rank = 0.0, position = 1)
		val highest = originJson(origin = "Notices", rank = 1.0, position = 2)

		// Act
		val savedLowest = submit(post(ORIGIN), lowest)
		val savedHighest = submit(post(ORIGIN), highest)

		// Assert
		savedLowest
			.andExpect(status().isOk)
			.andExpect(jsonPath("$.origin").value("Alerts"))
			.andExpect(jsonPath("$.rank").value(0.0))
		savedHighest
			.andExpect(status().isOk)
			.andExpect(jsonPath("$.origin").value("Notices"))
			.andExpect(jsonPath("$.rank").value(1.0))
		runBlocking {
			assertEquals(0.0, storedRank("Alerts"))
			assertEquals(1.0, storedRank("Notices"))
		}
	}

	@Test
	@WithMockUser(roles = ["ADMIN"])
	fun `when the rank is outside 0 to 1, then the origin is rejected`() {
		// Arrange
		val origin = "PayamaX"
		runBlocking { insert(origin, position = 1, rank = 0.5, owner = null) }
		val below = originJson(origin = "Alerts", rank = -0.01, position = 2)
		val above = originJson(origin = origin, rank = 1.01, position = 1)

		// Act
		val rejectedBelow = submit(post(ORIGIN), below)
		val rejectedAbove = submit(post(ORIGIN), above)

		// Assert
		rejectedBelow
			.andExpect(status().isBadRequest)
			.andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
			.andExpect(jsonPath("$.status").value(400))
			.andExpect(jsonPath("$.title").value("Bad Request"))
			.andExpect(jsonPath("$.detail").value("Rank must be between 0 and 1."))
		rejectedAbove
			.andExpect(status().isBadRequest)
			.andExpect(jsonPath("$.detail").value("Rank must be between 0 and 1."))
		runBlocking {
			assertEquals(0L, countOrigins("Alerts"))
			assertEquals(0.5, storedRank(origin))
		}
	}

	@Test
	@WithMockUser(roles = ["USER"])
	fun `when a caller without ROLE_ADMIN posts an origin, then access is forbidden`() {
		// Arrange
		val body = originJson(origin = "Alerts", rank = 0.5, position = 4)

		// Act
		val saved = submit(post(ORIGIN), body)

		// Assert
		saved.expectForbidden()
		runBlocking { assertEquals(0L, countOrigins()) }
	}

	@Test
	fun `when a caller with no credentials posts an origin, then access is forbidden`() {
		// Arrange
		val body = originJson(origin = "Alerts", rank = 0.5, position = 4)

		// Act
		val saved = submit(post(ORIGIN), body)

		// Assert
		saved.expectForbidden()
		runBlocking { assertEquals(0L, countOrigins()) }
	}

	@Test
	fun `when a caller with an untrusted audience posts an origin, then the response is unauthorized`() {
		// Arrange
		val token = untrustedToken()
		val body = originJson(origin = "Alerts", rank = 0.5, position = 4)

		// Act
		val saved = submit(post(ORIGIN), body, token = token)

		// Assert
		saved.andExpect(status().isUnauthorized)
		runBlocking { assertEquals(0L, countOrigins()) }
	}

	@Test
	fun `when a caller with a malformed token posts an origin, then the response is unauthorized`() {
		// Arrange
		val body = originJson(origin = "Alerts", rank = 0.5, position = 4)

		// Act
		val saved = submit(post(ORIGIN), body, token = "not-a-jwt")

		// Assert
		saved.andExpect(status().isUnauthorized)
		runBlocking { assertEquals(0L, countOrigins()) }
	}
}
