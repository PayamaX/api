package no1.payamax.api.integration.modules.payamakreport

import kotlinx.coroutines.reactor.awaitSingle
import kotlinx.coroutines.runBlocking
import no1.payamax.api.modules.client.CLIENT_VERSION_HEADER
import no1.payamax.api.modules.payamakreport.PayamakReportRequest
import org.junit.jupiter.api.Test
import org.springframework.http.HttpHeaders
import org.springframework.http.MediaType
import org.springframework.test.web.servlet.ResultActions
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.content
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.status
import java.util.Base64
import java.util.UUID
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class PostPublicPayamakReportTest : PayamakReportProtectedV1TestBase() {
	@Test
	fun `when the item list is empty, then the post is rejected and nothing is stored`() {
		// Arrange
		val body = """{"items":[]}"""

		// Act
		val response = submit(body)

		// Assert
		expectItemCountRejected(response)
		runBlocking { assertNothingStored() }
	}

	@Test
	fun `when more than 100 items are posted, then the post is rejected and nothing is stored`() {
		// Arrange
		val body = reportsJson(count = 101)

		// Act
		val response = submit(body)

		// Assert
		expectItemCountRejected(response)
		runBlocking { assertNothingStored() }
	}

	@Test
	fun `when a user posts a report, then it is stored with the user, address, client, and user agent`() {
		// Arrange
		val token = readerToken()
		val request = post(REPORTS)
			.contentType(MediaType.APPLICATION_JSON)
			.content(reportJson("PayamaX"))
			.header("X-Forwarded-For", "203.0.113.7")
			.header(CLIENT_VERSION_HEADER, "AND#1")
			.header(HttpHeaders.USER_AGENT, "a".repeat(600))

		// Act
		val response = exchange(withToken(request, token))

		// Assert
		response.andExpect(status().isOk)
		runBlocking { assertStored("PayamaX", subject(token)) }
	}

	@Test
	fun `when a report is posted without a token, then it is stored without a user`() {
		// Arrange
		val body = reportJson("PayamaX")

		// Act
		val response = submit(body)

		// Assert
		response.andExpect(status().isOk)
		val report = runBlocking { storedReport("PayamaX") }
		assertNull(report.reporterUserGlobalId)
		assertNotNull(report.requestIp)
	}

	@Test
	fun `when a request key is sent, then all reports of the request are stored with it`() {
		// Arrange
		val key = UUID.randomUUID()

		// Act
		val response = submit(reportJson("first", "second"), requestKey = key.toString())

		// Assert
		response.andExpect(status().isOk)
		assertEquals(listOf(key, key), storedRequestKeys("first", "second"))
	}

	@Test
	fun `when no request key is sent, then each request gets its own`() {
		// Arrange
		val alone = reportJson("third")

		// Act
		val responses = listOf(submit(reportJson("first", "second")), submit(alone, requestKey = ""))

		// Assert
		responses.forEach { it.andExpect(status().isOk) }
		val (first, second, third) = storedRequestKeys("first", "second", "third")
		assertNotNull(first)
		assertNotNull(third)
		assertEquals(first, second)
		assertNotEquals(first, third)
	}

	@Test
	fun `when the request key is not a UUID, then the request is rejected and nothing is stored`() {
		// Arrange
		val body = reportJson("PayamaX")

		// Act
		val response = submit(body, requestKey = "not-a-uuid")

		// Assert
		response.andExpect(status().isBadRequest)
		runBlocking { assertNothingStored() }
	}

	private fun storedRequestKeys(vararg origins: String): List<UUID?> =
		runBlocking { origins.map { storedReport(it).requestKey } }

	private fun subject(token: String): UUID {
		val claims = String(Base64.getUrlDecoder().decode(token.split(".")[1]))
		return UUID.fromString(Regex(""""sub"\s*:\s*"([^"]+)"""").find(claims)!!.groupValues[1])
	}

	private fun submit(body: String, token: String? = null, requestKey: String? = null): ResultActions {
		val request = post(REPORTS)
			.contentType(MediaType.APPLICATION_JSON)
			.accept(MediaType.APPLICATION_JSON)
			.content(body)
		if (requestKey != null) request.header(PayamakReportRequest.KEY_HEADER, requestKey)
		return exchange(withToken(request, token))
	}

	private fun expectItemCountRejected(response: ResultActions) {
		response
			.andExpect(status().isBadRequest)
			.andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
			.andExpect(jsonPath("$.status").value(400))
			.andExpect(jsonPath("$.title").value("Bad Request"))
			.andExpect(jsonPath("$.detail").value("Invalid request content."))
			.andExpect(jsonPath("$.errors.length()").value(1))
			.andExpect(jsonPath("$.errors[0].field").value("items"))
			.andExpect(jsonPath("$.errors[0].message").value("size must be between 1 and 100"))
	}

	private suspend fun assertNothingStored() {
		assertEquals(0L, count("payamak_report"))
		assertEquals(0L, count("payamak_report_rule_process_result"))
	}

	private suspend fun assertStored(origin: String, reporter: UUID) {
		assertEquals(1L, count("payamak_report"))
		val report = storedReport(origin)
		assertEquals(origin, report.origin)
		assertEquals("hello from $origin", report.body)
		assertEquals(SHA512, report.sha512)
		assertEquals(reporter, report.reporterUserGlobalId)
		assertEquals("seen on device", report.reporterComment)
		assertEquals("Spam", report.detectedDiagnostics)
		assertEquals("Useful", report.expectedDiagnostics)
		assertNotNull(report.globalId)
		assertEquals("203.0.113.7", report.requestIp)
		assertEquals("AND#1", report.requestClient)
		assertEquals("a".repeat(512), report.requestUserAgent)

		val results = storedResults(report.id)
		assertEquals(
			listOf(
				StoredResult(report.id, "rule-a", 12, 0.25f, 0.5f, "kept", 1),
				StoredResult(report.id, "rule-b", 3, 1.0f, null, "auto", 2),
			),
			results,
		)
	}

	private suspend fun storedReport(origin: String): StoredReport {
		return databaseClient.sql(
			"""
			SELECT id, global_id, origin, body, sha512, reporter_user_global_id, reporter_comment,
			       detected_diagnostics, expected_diagnostics, request_key, request_ip, request_client, request_user_agent
			FROM payamak_report
			WHERE origin = :origin
			""".trimIndent(),
		)
			.bind("origin", origin)
			.map { row, _ ->
				StoredReport(
					id = (row.get("id") as Number).toLong(),
					globalId = row.get("global_id", UUID::class.java),
					origin = row.get("origin", String::class.java)!!,
					body = row.get("body", String::class.java),
					sha512 = row.get("sha512", String::class.java),
					reporterUserGlobalId = row.get("reporter_user_global_id", UUID::class.java),
					reporterComment = row.get("reporter_comment", String::class.java),
					detectedDiagnostics = row.get("detected_diagnostics", String::class.java)!!,
					expectedDiagnostics = row.get("expected_diagnostics", String::class.java),
					requestKey = row.get("request_key", UUID::class.java),
					requestIp = row.get("request_ip", String::class.java),
					requestClient = row.get("request_client", String::class.java),
					requestUserAgent = row.get("request_user_agent", String::class.java),
				)
			}
			.one()
			.awaitSingle()
	}

	private suspend fun storedResults(reportId: Long): List<StoredResult> {
		return databaseClient.sql(
			"""
			SELECT payamak_report_id, processor_name, processor_version, general_rank, user_override_rank,
			       processor_provided_comment, position
			FROM payamak_report_rule_process_result
			WHERE payamak_report_id = :reportId
			ORDER BY position
			""".trimIndent(),
		)
			.bind("reportId", reportId)
			.map { row, _ ->
				StoredResult(
					reportId = (row.get("payamak_report_id") as Number).toLong(),
					processorName = row.get("processor_name", String::class.java)!!,
					processorVersion = (row.get("processor_version") as Number).toInt(),
					generalRank = (row.get("general_rank") as Number).toFloat(),
					userOverrideRank = (row.get("user_override_rank") as Number?)?.toFloat(),
					processorProvidedComment = row.get("processor_provided_comment", String::class.java)!!,
					position = (row.get("position") as Number).toInt(),
				)
			}
			.all()
			.collectList()
			.awaitSingle()
	}

	private suspend fun count(table: String): Long {
		return databaseClient.sql("SELECT COUNT(*) AS count FROM $table")
			.map { row, _ -> (row.get("count") as Number).toLong() }
			.one()
			.awaitSingle()
	}

	private fun reportJson(vararg origins: String): String =
		"""{"items":[${origins.joinToString(",") { itemJson(it) }}]}"""

	private fun reportsJson(count: Int): String {
		val item = itemJson(origin = "bulk")
		return """{"items":[${List(count) { item }.joinToString(",")}]}"""
	}

	private fun itemJson(origin: String): String =
		"""{"origin":"$origin","body":"hello from $origin","sha512":"$SHA512","moment":"1762963200.123456789","reporterComment":"seen on device","calcedRank":0.5,"detectedDiagnostics":"Spam","expectedDiagnostics":"Useful","processorsReports":[{"processorName":"rule-a","processorVersion":12,"generalRank":0.25,"userOverrideRank":0.5,"processorProvidedComment":"kept","position":1},{"processorName":"rule-b","processorVersion":3,"generalRank":1.0,"userOverrideRank":null,"processorProvidedComment":"auto","position":2}]}"""

	private data class StoredReport(
		val id: Long,
		val globalId: UUID?,
		val origin: String,
		val body: String?,
		val sha512: String?,
		val reporterUserGlobalId: UUID?,
		val reporterComment: String?,
		val detectedDiagnostics: String,
		val expectedDiagnostics: String?,
		val requestKey: UUID?,
		val requestIp: String?,
		val requestClient: String?,
		val requestUserAgent: String?,
	)

	private data class StoredResult(
		val reportId: Long,
		val processorName: String,
		val processorVersion: Int,
		val generalRank: Float,
		val userOverrideRank: Float?,
		val processorProvidedComment: String,
		val position: Int,
	)

	private companion object {
		const val REPORTS = "/v1/public/payamak-report"
		const val SHA512 = "0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef01234567"
	}
}
