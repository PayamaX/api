package no1.payamax.api.integration.modules.rankedorigin

import kotlinx.coroutines.reactor.awaitSingle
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

class PostProtectedRankedOriginsTest : RankedOriginsProtectedV1TestBase() {
	@Test
	@WithMockUser(roles = ["ADMIN"])
	fun `when a batch has a new and a stored origin, then one is created and the other is updated`() {
		// Arrange
		val owner = UUID.randomUUID()
		val (globalId, untouched) = runBlocking {
			insert("PayamaX", position = 1, rank = 1.0, owner = null)
			insert("Notices", position = 2, rank = 0.5, owner = null)
			storedGlobalId("PayamaX") to storedGlobalId("Notices")
		}
		val body = batch(
			originJson(origin = "PayamaX", rank = 0.25, position = 6, ownerGlobalId = owner, comment = "kept"),
			originJson(origin = "Alerts", rank = 0.5, position = 4),
		)

		// Act
		val saved = submit(post(ORIGINS), body)

		// Assert
		saved
			.andExpect(status().isOk)
			.andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
			.andExpect(jsonPath("$.length()").value(2))
			.andExpect(jsonPath("$[0].globalId").value(globalId))
			.andExpect(jsonPath("$[0].origin").value("PayamaX"))
			.andExpect(jsonPath("$[0].rank").value(0.25))
			.andExpect(jsonPath("$[0].position").value(6))
			.andExpect(jsonPath("$[0].ownerGlobalId").value(owner.toString()))
			.andExpect(jsonPath("$[0].comment").value("kept"))
			.andExpect(jsonPath("$[1].origin").value("Alerts"))
			.andExpect(jsonPath("$[1].rank").value(0.5))
			.andExpect(jsonPath("$[1].position").value(4))
			.andExpect(jsonPath("$[1].ownerGlobalId").value(nullValue()))
			.andExpect(jsonPath("$[1].localId").isNumber())
		runBlocking {
			assertEquals(3L, countOrigins())
			assertEquals(globalId, storedGlobalId("PayamaX"))
			assertEquals(0.25, storedRank("PayamaX"))
			assertEquals("kept", storedComment("PayamaX"))
			assertEquals(0.5, storedRank("Alerts"))
			assertEquals(untouched, storedGlobalId("Notices"))
			assertEquals(0.5, storedRank("Notices"))
		}
	}

	@Test
	@WithMockUser(roles = ["ADMIN"])
	fun `when a batch repeats an origin, then the later item is applied to it`() {
		// Arrange
		val body = batch(
			originJson(origin = "Alerts", rank = 0.5, position = 1),
			originJson(origin = "Alerts", rank = 0.25, position = 2, comment = "kept"),
		)

		// Act
		val saved = submit(post(ORIGINS), body)

		// Assert
		saved
			.andExpect(status().isOk)
			.andExpect(jsonPath("$.length()").value(2))
			.andExpect(jsonPath("$[0].origin").value("Alerts"))
			.andExpect(jsonPath("$[1].origin").value("Alerts"))
			.andExpect(jsonPath("$[1].rank").value(0.25))
			.andExpect(jsonPath("$[1].position").value(2))
			.andExpect(jsonPath("$[1].comment").value("kept"))
		runBlocking {
			assertEquals(1L, countOrigins())
			assertEquals(0.25, storedRank("Alerts"))
			assertEquals("kept", storedComment("Alerts"))
		}
	}

	@Test
	@WithMockUser(roles = ["ADMIN"])
	fun `when one rank is outside 0 to 1, then the batch is rejected and nothing is written`() {
		// Arrange
		val origin = "PayamaX"
		runBlocking { insert(origin, position = 1, rank = 0.5, owner = null) }
		val body = batch(
			originJson(origin = origin, rank = 0.25, position = 2),
			originJson(origin = "Alerts", rank = 1.01, position = 3),
		)

		// Act
		val saved = submit(post(ORIGINS), body)

		// Assert
		saved
			.andExpect(status().isBadRequest)
			.andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
			.andExpect(jsonPath("$.detail").value("Rank must be between 0 and 1."))
		runBlocking {
			assertEquals(0.5, storedRank(origin))
			assertEquals(0L, countOrigins("Alerts"))
		}
	}

	@Test
	@WithMockUser(roles = ["ADMIN"])
	fun `when the item list is empty, then the batch is rejected`() {
		// Arrange
		val body = """{"items":[]}"""

		// Act
		val saved = submit(post(ORIGINS), body)

		// Assert
		saved
			.andExpect(status().isBadRequest)
			.andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
			.andExpect(jsonPath("$.detail").value("Invalid request content."))
			.andExpect(jsonPath("$.errors[0].field").value("items"))
			.andExpect(jsonPath("$.errors[0].message").value("size must be between 1 and 999"))
	}

	@Test
	@WithMockUser(roles = ["USER"])
	fun `when a caller without ROLE_ADMIN posts several origins, then access is forbidden`() {
		// Arrange
		val body = batch(originJson(origin = "Alerts", rank = 0.5, position = 1))

		// Act
		val saved = submit(post(ORIGINS), body)

		// Assert
		saved.expectForbidden()
		runBlocking { assertEquals(0L, countOrigins()) }
	}

	@Test
	fun `when a caller with no credentials posts several origins, then access is forbidden`() {
		// Arrange
		val body = batch(originJson(origin = "Alerts", rank = 0.5, position = 1))

		// Act
		val saved = submit(post(ORIGINS), body)

		// Assert
		saved.expectForbidden()
		runBlocking { assertEquals(0L, countOrigins()) }
	}

	@Test
	fun `when a caller with an untrusted audience posts several origins, then the response is unauthorized`() {
		// Arrange
		val token = untrustedToken()
		val body = batch(originJson(origin = "Alerts", rank = 0.5, position = 1))

		// Act
		val saved = submit(post(ORIGINS), body, token = token)

		// Assert
		saved.andExpect(status().isUnauthorized)
		runBlocking { assertEquals(0L, countOrigins()) }
	}

	@Test
	fun `when a caller with a malformed token posts several origins, then the response is unauthorized`() {
		// Arrange
		val body = batch(originJson(origin = "Alerts", rank = 0.5, position = 1))

		// Act
		val saved = submit(post(ORIGINS), body, token = "not-a-jwt")

		// Assert
		saved.andExpect(status().isUnauthorized)
		runBlocking { assertEquals(0L, countOrigins()) }
	}

	private fun batch(vararg items: String) = """{"items":[${items.joinToString(",")}]}"""

	private suspend fun storedComment(origin: String): String? {
		return databaseClient.sql("SELECT comment FROM ranked_origin WHERE origin = :origin")
			.bind("origin", origin)
			.map { row, _ -> row.get("comment", String::class.java) ?: "" }
			.one()
			.awaitSingle()
	}
}
