package no1.payamax.api.integration.modules.rankedorigin

import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Test
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.test.web.server.LocalServerPort
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureMockMvc
class GetProtectedRankedOriginEncodedSlashTest : RankedOriginsProtectedV1TestBase() {
	@LocalServerPort
	private var port: Int = 0

	@Test
	fun `tomcat accepts an origin whose slash is encoded`() {
		val globalId = runBlocking {
			insert("AA/JC", position = 1, rank = 0.5, owner = null)
			storedGlobalId("AA/JC")
		}
		val request = HttpRequest.newBuilder(URI.create("http://127.0.0.1:$port/v1/protected/ranked-origins/AA%2FJC"))
			.header("Authorization", "Bearer ${adminToken()}")
			.header("Accept", "application/json")
			.GET()
			.build()
		val response = HttpClient.newHttpClient().send(request, HttpResponse.BodyHandlers.ofString())

		assertEquals(200, response.statusCode(), response.body())
		assertTrue(response.body().contains("\"origin\":\"AA/JC\""), response.body())
		assertTrue(response.body().contains(globalId), response.body())
	}
}
