package no1.payamax.api.integration.modules.client

import no1.payamax.api.integration.TestsSuper
import no1.payamax.api.modules.client.CLIENT_VERSION_HEADER
import no1.payamax.api.modules.client.ClientVersionsCache
import org.hamcrest.Matchers.containsString
import org.hamcrest.Matchers.equalTo
import org.hamcrest.Matchers.everyItem
import org.hamcrest.Matchers.hasItem
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.beans.factory.annotation.Value
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc
import org.springframework.core.io.ByteArrayResource
import org.springframework.core.io.ClassPathResource
import org.springframework.http.HttpHeaders
import org.springframework.jdbc.datasource.init.ScriptUtils
import org.springframework.test.context.TestPropertySource
import org.springframework.test.web.servlet.ResultActions
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.header
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.status
import java.sql.Connection
import java.sql.DriverManager

@SpringBootTest
@AutoConfigureMockMvc
@TestPropertySource(properties = ["client.check-for-version=true"])
class ClientVersionCheckTest : TestsSuper() {
	@field:Autowired
	private lateinit var versions: ClientVersionsCache

	@field:Value("\${spring.flyway.url}")
	private lateinit var databaseUrl: String

	@field:Value("\${spring.flyway.user}")
	private lateinit var databaseUser: String

	@field:Value("\${spring.flyway.password}")
	private lateinit var databasePassword: String

	/** The tables are emptied before each test, so the shipped clients are inserted again. */
	@BeforeEach
	fun insertClients() {
		// The same migration creates the tables first, which already exist here.
		val migration = ClassPathResource(MIGRATION).getContentAsString(Charsets.UTF_8)
		val inserts = migration.substring(migration.indexOf("insert into"))
		// It ran before the timestamps existed, so they need a default while it is repeated.
		database { connection ->
			timestampDefaults("set default now()").forEach { connection.createStatement().use { statement -> statement.execute(it) } }
			try {
				ScriptUtils.executeSqlScript(connection, ByteArrayResource(inserts.toByteArray()))
			} finally {
				timestampDefaults("drop default").forEach { connection.createStatement().use { statement -> statement.execute(it) } }
			}
		}
		versions.clear()
	}

	private fun timestampDefaults(change: String): List<String> =
		listOf("client", "client_version", "client_version_endpoints")
			.map { "alter table $it alter column created $change, alter column updated $change" }

	@Test
	fun `when a request names no client, then it is rejected`() {
		// Arrange
		val client: String? = null

		// Act
		val response = changes(client)

		// Assert
		response.andExpect(status().isBadRequest)
			.andExpect(jsonPath("$.detail").value(containsString(CLIENT_VERSION_HEADER)))
	}

	@Test
	fun `when a browser request is rejected, then the response carries the CORS headers`() {
		// Arrange
		val request = getChanges().header(HttpHeaders.ORIGIN, ADMIN_ORIGIN)

		// Act
		val response = exchange(request)

		// Assert
		response.andExpect(status().isBadRequest)
			.andExpect(header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN, ADMIN_ORIGIN))
			.andExpect(header().string(HttpHeaders.ACCESS_CONTROL_EXPOSE_HEADERS, CLIENT_VERSION_HEADER))
	}

	@Test
	fun `when a shipped client is sent in any case, then the request is accepted`() {
		// Arrange
		val clients = listOf("SWAGGER#1", "AMN#1", "AND#1", "swagger#1")

		clients.forEach { client ->
			// Act
			val response = changes(client)

			// Assert
			response.andExpect(status().isOk).andExpect(header().doesNotExist(CLIENT_VERSION_HEADER))
		}
	}

	@Test
	fun `when the client is sent as a query parameter, then the request is accepted`() {
		// Arrange
		val request = getChanges().param(CLIENT_VERSION_HEADER, "SWAGGER#1")

		// Act
		val response = exchange(request)

		// Assert
		response.andExpect(status().isOk)
	}

	@Test
	fun `when the client is unknown, then the request is rejected`() {
		// Arrange
		val client = "Unknown#1"

		// Act
		val response = changes(client)

		// Assert
		response.andExpect(status().isBadRequest)
			.andExpect(jsonPath("$.detail").value("Client `Unknown#1` is not defined."))
	}

	@Test
	fun `when the client is too long, then the request is rejected`() {
		// Arrange
		val client = "_".repeat(129)

		// Act
		val response = changes(client)

		// Assert
		response.andExpect(status().isBadRequest)
			.andExpect(jsonPath("$.detail").value("Unsupported client version key."))
	}

	@Test
	fun `when the client is deprecated, then the response says once where to upgrade`() {
		// Arrange
		execute("update client_version set deprecation = '2020-01-01', expiration = '2999-01-01', download_link = 'http://pax/get/1' where version_key = 'SWAGGER#1'")
		execute(
			"insert into client_version (global_id, client_id, version_code, version_number, version_key, download_link, released, changes, created, updated) " +
				"values (gen_random_uuid(), 1, 'two', 2, 'SWAGGER#2', 'http://pax/get/2', now(), '', now(), now())",
		)

		// Act
		val response = changes("SWAGGER#1")

		// Assert
		response.andExpect(status().isOk)
			.andExpect(header().stringValues(CLIENT_VERSION_HEADER, "status=deprecated&exp=2999-01-01T00:00:00Z&link=http://pax/get/2"))
	}

	@Test
	fun `when the client is expired, then an upgrade is required`() {
		// Arrange
		execute("update client_version set expiration = '2020-01-01' where version_key = 'SWAGGER#1'")

		// Act
		val response = changes("SWAGGER#1")

		// Assert
		response.andExpect(status().isUpgradeRequired)
	}

	@Test
	fun `when the client does not support the endpoints version, then an upgrade is required`() {
		// Arrange
		execute("update client_version_endpoints set endpoints_version = 2")

		// Act
		val response = changes("SWAGGER#1")

		// Assert
		response.andExpect(status().isUpgradeRequired)
	}

	@Test
	fun `when no client version is defined, then the check is skipped`() {
		// Arrange
		execute("truncate client, client_version, client_version_endpoints")

		// Act
		val response = changes(client = null)

		// Assert
		response.andExpect(status().isOk)
	}

	@Test
	fun `when the api docs are requested without a client, then they document the header as required`() {
		// Arrange
		val groups = listOf("public", "protected")

		groups.forEach { group ->
			// Act
			val response = exchange(get("/v3/api-docs/$group"))

			// Assert
			response.andExpect(status().isOk)
				.andExpect(jsonPath("$.paths..parameters[?(@.name=='$CLIENT_VERSION_HEADER')].schema.default").value(hasItem("SWAGGER#1")))
				.andExpect(jsonPath("$.paths..parameters[?(@.name=='$CLIENT_VERSION_HEADER')].required").value(everyItem(equalTo(true))))
		}
	}

	private fun getChanges(): MockHttpServletRequestBuilder =
		get(CHANGES).param("lastSynced", SYNCED).header(HttpHeaders.AUTHORIZATION, "Bearer ${readerToken()}")

	private fun changes(client: String?): ResultActions {
		val request = getChanges()
		return exchange(if (client == null) request else request.header(CLIENT_VERSION_HEADER, client))
	}

	private fun execute(sql: String) {
		database { connection -> connection.createStatement().use { it.execute(sql) } }
		versions.clear()
	}

	private fun database(action: (Connection) -> Unit) {
		DriverManager.getConnection(databaseUrl, databaseUser, databasePassword).use(action)
	}

	private companion object {
		const val ADMIN_ORIGIN = "http://localhost:5173"
		const val CHANGES = "/v1/public/ranked-origins/changes"
		const val SYNCED = "2.234567890"
		const val MIGRATION = "db/migration/V00007__261225_1200_client-versions.sql"
	}
}
