package no1.payamax.api.integration.modules.rankedorigin

import no1.payamax.api.integration.TestsSuper
import org.junit.jupiter.api.Test
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc
import org.springframework.http.HttpHeaders
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.status

@SpringBootTest
@AutoConfigureMockMvc
class GetPublicRankedOriginChangesTest : TestsSuper() {
	@Test
	fun `when a user signed in through Android asks for changes, then they are returned`() {
		// Arrange
		val token = androidToken()

		// Act
		val response = exchange(changes().header(HttpHeaders.AUTHORIZATION, "Bearer $token"))

		// Assert
		response.andExpect(status().isOk)
	}

	@Test
	fun `when changes are requested without a token, then the request is forbidden`() {
		// Arrange
		val request = changes()

		// Act
		val response = exchange(request)

		// Assert
		response.andExpect(status().isForbidden)
	}

	private fun changes() = get("/v1/public/ranked-origins/changes").param("lastSynced", "2.234567890")
}
