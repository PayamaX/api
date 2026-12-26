package no1.payamax.api.integration.modules.payamakreport

import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Test
import org.springframework.http.MediaType
import org.springframework.security.test.context.support.WithMockUser
import org.springframework.test.web.servlet.ResultActions
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.status

class GetProtectedPayamakReportOriginsTest : PayamakReportProtectedV1TestBase() {
	@Test
	@WithMockUser(roles = ["ADMIN"])
	fun `when no origin is given, then every origin is returned`() {
		// Arrange
		insertSamples()

		// Act
		val page = getOrigins()

		// Assert
		page.expectOrigins("50%_off", "Alerts", "PayamaX")
	}

	@Test
	@WithMockUser(roles = ["ADMIN"])
	fun `when filtering by part of an origin in another case, then the matching origins are returned`() {
		// Arrange
		insertSamples()

		// Act
		val page = getOrigins("AYAMAx")

		// Assert
		page.expectOrigins("PayamaX")
	}

	@Test
	@WithMockUser(roles = ["ADMIN"])
	fun `when the origin filter has wildcard characters, then they match literally`() {
		// Arrange
		insertSamples()

		// Act
		val page = getOrigins("%")

		// Assert
		page.expectOrigins("50%_off")
	}

	private fun insertSamples() = runBlocking {
		insert(origin = "PayamaX")
		insert(origin = "PayamaX")
		insert(origin = "Alerts")
		insert(origin = "50%_off")
	}

	private fun getOrigins(origin: String? = null): ResultActions {
		val request = get("$REPORTS/origins").accept(MediaType.APPLICATION_JSON)
		return exchange(if (origin == null) request else request.param("origin", origin))
	}

	private fun ResultActions.expectOrigins(vararg origins: String): ResultActions {
		andExpect(status().isOk)
		andExpect(jsonPath("$.page.totalElements").value(origins.size))
		andExpect(jsonPath("$.content.length()").value(origins.size))
		origins.forEachIndexed { index, origin -> andExpect(jsonPath("$.content[$index].origin").value(origin)) }
		return this
	}
}
