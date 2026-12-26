package no1.payamax.api.integration.modules.rankedorigin

import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Test
import org.springframework.http.MediaType
import org.springframework.security.test.context.support.WithMockUser
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.content
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.status
import java.net.URI
import java.util.UUID

class GetProtectedRankedOriginByOriginTest : RankedOriginsProtectedV1TestBase() {
	@Test
	@WithMockUser(roles = ["ADMIN"])
	fun `when an origin is requested by its name, then that origin is returned`() {
		// Arrange
		val owner = UUID.randomUUID()
		val globalId = runBlocking {
			insert("PayamaX", position = 1, rank = 0.25, owner = null)
			insert("09121234567", position = 2, rank = 0.75, owner = owner)
			storedGlobalId("09121234567")
		}

		// Act
		val response = getByOrigin("09121234567")

		// Assert
		response
			.andExpect(status().isOk)
			.andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
			.andExpect(jsonPath("$.globalId").value(globalId))
			.andExpect(jsonPath("$.origin").value("09121234567"))
			.andExpect(jsonPath("$.rank").value(0.75))
			.andExpect(jsonPath("$.position").value(2))
			.andExpect(jsonPath("$.ownerGlobalId").value(owner.toString()))
			.andExpect(jsonPath("$.localId").isNumber())
	}

	@Test
	@WithMockUser(roles = ["ADMIN"])
	fun `when the origin name has an encoded slash, then that origin is returned`() {
		// Arrange
		val globalId = runBlocking {
			insert("AA/JC", position = 1, rank = 0.5, owner = null)
			storedGlobalId("AA/JC")
		}

		// Act
		val response = exchange(get(URI.create("${ORIGIN}?origin=AA%2FJC")).accept(MediaType.APPLICATION_JSON))

		// Assert
		response
			.andExpect(status().isOk)
			.andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
			.andExpect(jsonPath("$.globalId").value(globalId))
			.andExpect(jsonPath("$.origin").value("AA/JC"))
			.andExpect(jsonPath("$.rank").value(0.5))
			.andExpect(jsonPath("$.position").value(1))
	}
}
