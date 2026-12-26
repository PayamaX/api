package no1.payamax.api.integration.modules.payamakreport

import kotlinx.coroutines.runBlocking
import org.hamcrest.Matchers.containsString
import org.junit.jupiter.api.Test
import org.springframework.http.MediaType
import org.springframework.security.test.context.support.WithMockUser
import org.springframework.test.web.servlet.ResultActions
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.content
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.status
import java.util.UUID

class GetProtectedPayamakReportsTest : PayamakReportProtectedV1TestBase() {
	@Test
	@WithMockUser(roles = ["ADMIN"])
	fun `when a caller with ROLE_ADMIN lists the reports, then every report is returned`() {
		// Arrange
		val reports = runBlocking { insertSamples() }

		// Act
		val page = getReports()

		// Assert
		page.expectOkPage(total = reports.size)
		reports.forEachIndexed { index, report -> page.expectReport(index, report) }
	}

	@Test
	@WithMockUser(roles = ["ADMIN"])
	fun `when nothing is stored, then an empty page is returned`() {
		// Arrange
		// clearDatabase() leaves the catalog empty.

		// Act
		val page = getReports()

		// Assert
		page.expectOkPage(total = 0)
	}

	@Test
	@WithMockUser(roles = ["USER"])
	fun `when a caller without ROLE_ADMIN lists the reports, then access is forbidden`() {
		// Arrange
		// The caller is authenticated, without the admin role.

		// Act
		val page = getReports()

		// Assert
		page.expectForbidden()
	}

	@Test
	fun `when a caller with no credentials lists the reports, then access is forbidden`() {
		// Arrange
		// No token and no authenticated test user.

		// Act
		val page = getReports()

		// Assert
		page.expectForbidden()
	}

	@Test
	fun `when a caller with an untrusted audience lists the reports, then the response is unauthorized`() {
		// Arrange
		val token = untrustedToken()

		// Act
		val page = getReports(token = token)

		// Assert
		page.andExpect(status().isUnauthorized)
	}

	@Test
	fun `when a caller with a malformed token lists the reports, then the response is unauthorized`() {
		// Arrange
		val token = "not-a-jwt"

		// Act
		val page = getReports(token = token)

		// Assert
		page.andExpect(status().isUnauthorized)
	}

	@Test
	@WithMockUser(roles = ["ADMIN"])
	fun `when filtering by state, then only reports in that state are returned`() {
		// Arrange
		runBlocking { insertSamples() }

		// Act
		val page = getReports(state = listOf("PENDING"))

		// Assert
		page.expectOkPage(total = 2)
			.expectReport(0, origin = "Alerts", state = "PENDING", flagged = false)
			.expectReport(1, origin = "PayamaX", state = "PENDING", flagged = true)
	}

	@Test
	@WithMockUser(roles = ["ADMIN"])
	fun `when filtering by more than one state, then reports in any of those states are returned`() {
		// Arrange
		runBlocking { insertSamples() }

		// Act
		val page = getReports(state = listOf("PENDING", "POSTPONED"))

		// Assert
		page.expectOkPage(total = 3)
			.expectReport(0, origin = "Alerts", state = "PENDING", flagged = false)
			.expectReport(1, origin = "PayamaX", state = "PENDING", flagged = true)
			.expectReport(2, origin = "Queue", state = "POSTPONED", flagged = true)
	}

	@Test
	@WithMockUser(roles = ["ADMIN"])
	fun `when filtering by origin, then only reports from that origin are returned`() {
		// Arrange
		runBlocking { insertSamples() }

		// Act
		val page = getReports(origin = "PayamaX")

		// Assert
		page.expectOkPage(total = 1)
			.expectReport(0, origin = "PayamaX", state = "PENDING", flagged = true)
	}

	@Test
	@WithMockUser(roles = ["ADMIN"])
	fun `when filtering by global id, then only that report is returned`() {
		// Arrange
		val reports = runBlocking { insertSamples() }
		val notices = reports.first { it.origin == "Notices" }

		// Act
		val page = getReports(globalId = notices.globalId)

		// Assert
		page.expectOkPage(total = 1).expectReport(0, notices)
	}

	@Test
	@WithMockUser(roles = ["ADMIN"])
	fun `when filtering by flagged, then only flagged reports are returned`() {
		// Arrange
		runBlocking { insertSamples() }

		// Act
		val page = getReports(flagged = true)

		// Assert
		page.expectOkPage(total = 2)
			.expectReport(0, origin = "PayamaX", state = "PENDING", flagged = true)
			.expectReport(1, origin = "Queue", state = "POSTPONED", flagged = true)
	}

	@Test
	@WithMockUser(roles = ["ADMIN"])
	fun `when filtering by not flagged, then only unflagged reports are returned`() {
		// Arrange
		runBlocking { insertSamples() }

		// Act
		val page = getReports(flagged = false)

		// Assert
		page.expectOkPage(total = 2)
			.expectReport(0, origin = "Alerts", state = "PENDING", flagged = false)
			.expectReport(1, origin = "Notices", state = "REVIEWED", flagged = false)
	}

	@Test
	@WithMockUser(roles = ["ADMIN"])
	fun `when filtering by part of an origin in another case, then the matching reports are returned`() {
		// Arrange
		runBlocking { insertSamples() }

		// Act
		val page = getReports(origin = "AYAMAx")

		// Assert
		page.expectOkPage(total = 1)
			.expectReport(0, origin = "PayamaX", state = "PENDING", flagged = true)
	}

	@Test
	@WithMockUser(roles = ["ADMIN"])
	fun `when filtering by state, origin and flagged, then only reports matching all of them are returned`() {
		// Arrange
		runBlocking { insertSamples() }

		// Act
		val page = getReports(state = listOf("PENDING"), origin = "PayamaX", flagged = true)

		// Assert
		page.expectOkPage(total = 1)
			.expectReport(0, origin = "PayamaX", state = "PENDING", flagged = true)
	}

	@Test
	@WithMockUser(roles = ["ADMIN"])
	fun `when filtering by different diagnostics, then only reports whose expected and detected diagnostics differ are returned`() {
		// Arrange
		runBlocking {
			insert(origin = "Alerts", expectedDiagnostics = "Spam")
			insert(origin = "Notices", expectedDiagnostics = "Useful")
			insert(origin = "PayamaX", detectedDiagnostics = "Important", expectedDiagnostics = "Important")
			insert(origin = "Queue", expectedDiagnostics = "Unknown")
		}

		// Act
		val page = getReports(equalDiagnostics = false)

		// Assert
		page.expectOkPage(total = 2)
			.andExpect(jsonPath("$.content[0].origin").value("Notices"))
			.andExpect(jsonPath("$.content[0].detectedDiagnostics").value("Spam"))
			.andExpect(jsonPath("$.content[0].expectedDiagnostics").value("Useful"))
			.andExpect(jsonPath("$.content[1].origin").value("Queue"))
			.andExpect(jsonPath("$.content[1].detectedDiagnostics").value("Spam"))
			.andExpect(jsonPath("$.content[1].expectedDiagnostics").value("Unknown"))
	}

	@Test
	@WithMockUser(roles = ["ADMIN"])
	fun `when filtering by equal diagnostics, then only reports whose expected and detected diagnostics match are returned`() {
		// Arrange
		runBlocking {
			insert(origin = "Alerts", expectedDiagnostics = "Spam")
			insert(origin = "Notices", expectedDiagnostics = "Useful")
			insert(origin = "PayamaX", detectedDiagnostics = "Important", expectedDiagnostics = "Important")
			insert(origin = "Queue")
		}

		// Act
		val page = getReports(equalDiagnostics = true)

		// Assert
		page.expectOkPage(total = 2)
			.andExpect(jsonPath("$.content[0].origin").value("Alerts"))
			.andExpect(jsonPath("$.content[0].expectedDiagnostics").value("Spam"))
			.andExpect(jsonPath("$.content[1].origin").value("PayamaX"))
			.andExpect(jsonPath("$.content[1].expectedDiagnostics").value("Important"))
	}

	@Test
	@WithMockUser(roles = ["ADMIN"])
	fun `when filtering by different diagnostics and origin, then only reports matching both are returned`() {
		// Arrange
		runBlocking {
			insert(origin = "Notices", expectedDiagnostics = "Useful")
			insert(origin = "Queue", expectedDiagnostics = "Useful")
			insert(origin = "Queue", expectedDiagnostics = "Spam")
		}

		// Act
		val page = getReports(origin = "Queue", equalDiagnostics = false)

		// Assert
		page.expectOkPage(total = 1)
			.andExpect(jsonPath("$.content[0].origin").value("Queue"))
			.andExpect(jsonPath("$.content[0].detectedDiagnostics").value("Spam"))
			.andExpect(jsonPath("$.content[0].expectedDiagnostics").value("Useful"))
	}

	@Test
	@WithMockUser(roles = ["ADMIN"])
	fun `when no report matches the filter, then an empty page is returned`() {
		// Arrange
		runBlocking { insertSamples() }

		// Act
		val page = getReports(origin = "Missing", globalId = UUID.randomUUID(), state = listOf("REVIEWED"))

		// Assert
		page.expectOkPage(total = 0)
	}

	@Test
	@WithMockUser(roles = ["ADMIN"])
	fun `when the state is unknown, then the request is rejected`() {
		// Arrange
		val state = "NOPE"

		// Act
		val page = getReports(state = listOf(state))

		// Assert
		page
			.andExpect(status().isBadRequest)
			.andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
			.andExpect(jsonPath("$.status").value(400))
			.andExpect(jsonPath("$.title").value("Bad Request"))
			.andExpect(jsonPath("$.detail").value("Invalid request content."))
			.andExpect(jsonPath("$.errors[0].field").value("state"))
			.andExpect(jsonPath("$.errors[0].message", containsString(state)))
	}

	private fun getReports(
		token: String? = null,
		state: List<String>? = null,
		globalId: UUID? = null,
		origin: String? = null,
		flagged: Boolean? = null,
		equalDiagnostics: Boolean? = null,
	): ResultActions {
		var request = get(REPORTS)
			.param("page", "0")
			.param("size", "20")
			.param("sort", "origin,asc")
			.accept(MediaType.APPLICATION_JSON)
		state?.forEach { request = request.param("state", it) }
		if (globalId != null) {
			request = request.param("globalId", globalId.toString())
		}
		if (origin != null) {
			request = request.param("origin", origin)
		}
		if (flagged != null) {
			request = request.param("flagged", flagged.toString())
		}
		if (equalDiagnostics != null) {
			request = request.param("equalDiagnostics", equalDiagnostics.toString())
		}
		return exchange(withToken(request, token))
	}

	private fun ResultActions.expectOkPage(total: Int): ResultActions {
		return andExpect(status().isOk)
			.andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
			.andExpect(jsonPath("$.page.totalElements").value(total))
			.andExpect(jsonPath("$.page.number").value(0))
			.andExpect(jsonPath("$.content.length()").value(total))
	}

	private fun ResultActions.expectReport(index: Int, report: ListedReport): ResultActions =
		expectReport(index, report.origin, report.state, report.flagged, report.globalId)

	private fun ResultActions.expectReport(
		index: Int,
		origin: String,
		state: String,
		flagged: Boolean,
		globalId: UUID? = null,
	): ResultActions {
		var checks = andExpect(jsonPath("$.content[$index].origin").value(origin))
			.andExpect(jsonPath("$.content[$index].state").value(state))
			.andExpect(jsonPath("$.content[$index].flagged").value(flagged))
			.andExpect(jsonPath("$.content[$index].detectedDiagnostics").value("Spam"))
		if (globalId != null) {
			checks = checks.andExpect(jsonPath("$.content[$index].globalId").value(globalId.toString()))
		}
		return checks
	}

	private suspend fun insertSamples(): List<ListedReport> = listOf(
		listed(origin = "Alerts", state = "PENDING", flagged = false),
		listed(origin = "Notices", state = "REVIEWED", flagged = false),
		listed(origin = "PayamaX", state = "PENDING", flagged = true),
		listed(origin = "Queue", state = "POSTPONED", flagged = true),
	)

	private suspend fun listed(origin: String, state: String, flagged: Boolean): ListedReport =
		ListedReport(insert(origin = origin, state = state, flagged = flagged), origin, state, flagged)

	private data class ListedReport(
		val globalId: UUID,
		val origin: String,
		val state: String,
		val flagged: Boolean,
	)
}
