package no1.payamax.api.integration.config

import com.jayway.jsonpath.JsonPath
import no1.payamax.api.config.idempotency.IDEMPOTENCY_HEADER
import no1.payamax.api.integration.TestsSuper
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc
import org.springframework.http.HttpHeaders
import org.springframework.http.MediaType
import org.springframework.r2dbc.core.DatabaseClient
import org.springframework.test.web.servlet.ResultActions
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.content
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.status
import java.util.UUID
import java.util.concurrent.CompletableFuture
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

@SpringBootTest
@AutoConfigureMockMvc
class IdempotencyTest : TestsSuper() {
	@field:Autowired
	private lateinit var databaseClient: DatabaseClient

	private val key = UUID.randomUUID().toString()

	@Test
	fun `when a key is used again, then the request is rejected and changes nothing`() {
		// Arrange
		send(report("first"), key).andExpect(status().isOk)

		// Act
		val response = send(report("second"), key)

		// Assert
		response
			.andExpect(status().isConflict)
			.andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
			.andExpect(jsonPath("$.detail").value("Idempotency key `$key` is already used."))
		assertEquals(1L, count("payamak_report"))
	}

	@Test
	fun `when equal requests arrive at the same time, then only one is accepted`() {
		// Arrange
		val requests = List(4) { report("same") }

		// Act
		val statuses = requests
			.map { CompletableFuture.supplyAsync { send(it, key).andReturn().response.status } }
			.map { it.join() }

		// Assert
		assertEquals(listOf(200, 409, 409, 409), statuses.sorted())
		assertEquals(1L, count("payamak_report"))
	}

	@Test
	fun `when a request fails, then none of its changes are kept and the key can be used again`() {
		// Arrange
		// PostgreSQL text cannot hold a NUL character, so the second report cannot be stored.
		val failing = report("first", """bad\u0000""")

		// Act
		val failed = send(failing, key)

		// Assert
		failed.andExpect(status().isInternalServerError)
		assertEquals(0L, count("payamak_report"))
		send(report("first", "second"), key).andExpect(status().isOk)
		assertEquals(2L, count("payamak_report"))
	}

	@Test
	fun `when a signed in user sends a key, then the report is stored with the user`() {
		// Arrange
		val request = report("PayamaX")

		// Act
		val response = send(request, key)

		// Assert
		response.andExpect(status().isOk)
		assertEquals(1L, count("payamak_report where reporter_user_global_id is not null"))
	}

	@Test
	fun `when a protected request repeats a key, then it is rejected`() {
		// Arrange
		send(report("first", "second"), UUID.randomUUID().toString()).andExpect(status().isOk)
		val token = adminToken()
		send(deletion(token, globalId("first")), key).andExpect(status().isOk)
		val left = count("payamak_report")

		// Act
		val response = send(deletion(token, globalId("second")), key)

		// Assert
		response.andExpect(status().isConflict)
		assertEquals(left, count("payamak_report"))
	}

	@Test
	fun `when access is denied, then the key is not used`() {
		// Arrange
		val request = delete(REPORTS_PROTECTED).param("globalIds", UUID.randomUUID().toString())

		// Act
		val response = send(request, key)

		// Assert
		response.andExpect(status().isForbidden)
		assertEquals(0L, count("idempotency_key"))
	}

	@Test
	fun `when a protected request has no key, then it is accepted`() {
		// Arrange
		send(report("PayamaX"), key).andExpect(status().isOk)

		// Act
		val response = send(deletion(adminToken(), globalId("PayamaX")), key = null)

		// Assert
		response.andExpect(status().isOk)
	}

	@Test
	fun `when the key of a protected request is not a UUID, then the request is rejected`() {
		// Act
		val response = send(deletion(adminToken(), UUID.randomUUID()), "not-a-uuid")

		// Assert
		response.andExpect(status().isBadRequest)
	}

	@Test
	fun `when a GET request sends a key, then the key is ignored`() {
		// Arrange
		val keys = listOf(key, key, "not-a-uuid")

		// Act
		val responses = keys.map { send(changes(), it) }

		// Assert
		responses.forEach { it.andExpect(status().isOk) }
		assertEquals(0L, count("idempotency_key"))
	}

	@Test
	fun `when the api docs are loaded, then only changing operations have the header, with a new default each time`() {
		listOf("public", "protected").forEach { group ->
			// Act
			val (first, second) = List(2) { headers(group) }

			// Assert
			assertTrue(first.keys.any { it.startsWith("get ") } && first.keys.any { !it.startsWith("get ") })
			first.forEach { (operation, header) ->
				if (operation.startsWith("get ")) {
					assertEquals(null, header, operation)
				} else {
					assertEquals(true, assertNotNull(header, operation)["required"])
					assertEquals("uuid", schema(header)["format"])
					assertNotEquals(defaultKey(header), defaultKey(second.getValue(operation)!!))
				}
			}
		}
	}

	private fun send(request: MockHttpServletRequestBuilder, key: String?): ResultActions =
		exchange(if (key == null) request else request.header(IDEMPOTENCY_HEADER, key))

	private fun report(vararg origins: String): MockHttpServletRequestBuilder {
		val items = origins.joinToString(",") {
			"""{"origin":"$it","body":"hello","sha512":"${"a".repeat(128)}","moment":"1762963200.123456789","reporterComment":"","calcedRank":0.5,"detectedDiagnostics":"Spam","expectedDiagnostics":"Useful","processorsReports":[]}"""
		}
		return post(REPORTS)
			.contentType(MediaType.APPLICATION_JSON)
			.header(HttpHeaders.AUTHORIZATION, "Bearer ${readerToken()}")
			.content("""{"items":[$items]}""")
	}

	private fun changes(): MockHttpServletRequestBuilder =
		get(CHANGES).param("lastSynced", "2.234567890").header(HttpHeaders.AUTHORIZATION, "Bearer ${readerToken()}")

	private fun deletion(token: String, globalId: UUID): MockHttpServletRequestBuilder =
		delete(REPORTS_PROTECTED)
			.param("globalIds", globalId.toString())
			.header(HttpHeaders.AUTHORIZATION, "Bearer $token")

	private fun globalId(origin: String): UUID =
		databaseClient.sql("SELECT global_id FROM payamak_report WHERE origin = :origin")
			.bind("origin", origin)
			.map { row, _ -> row.get("global_id", UUID::class.java)!! }
			.one()
			.block()!!

	private fun count(from: String): Long =
		databaseClient.sql("SELECT COUNT(*) AS count FROM $from")
			.map { row, _ -> (row.get("count") as Number).toLong() }
			.one()
			.block()!!

	/** The idempotency header of each operation, such as `post /v1/public/payamak-report`. */
	private fun headers(group: String): Map<String, Map<String, Any>?> {
		val docs = exchange(get("/v3/api-docs/$group")).andExpect(status().isOk).andReturn().response.contentAsString
		val paths: Map<String, Map<String, Map<String, Any>>> = JsonPath.read(docs, "$.paths")
		return paths.flatMap { (path, operations) ->
			operations.map { (method, operation) ->
				@Suppress("UNCHECKED_CAST")
				val parameters = operation["parameters"] as List<Map<String, Any>>
				"$method $path" to parameters.singleOrNull { it["name"] == IDEMPOTENCY_HEADER }
			}
		}.toMap()
	}

	private fun defaultKey(header: Map<String, Any>): UUID = UUID.fromString(schema(header)["default"] as String)

	private fun schema(header: Map<String, Any>): Map<*, *> = header["schema"] as Map<*, *>

	private companion object {
		const val REPORTS = "/v1/public/payamak-report"
		const val REPORTS_PROTECTED = "/v1/protected/payamak-reports"
		const val CHANGES = "/v1/public/ranked-origins/changes"
	}
}
