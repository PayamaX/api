package no1.payamax.api.unit.http

import no1.payamax.api.config.cors.CorsProperties
import no1.payamax.api.config.cors.HttpCorsConfiguration
import no1.payamax.api.config.cors.configurationSource
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.springframework.boot.test.context.runner.ApplicationContextRunner
import org.springframework.http.HttpHeaders
import org.springframework.http.HttpStatus
import org.springframework.mock.web.MockHttpServletRequest
import org.springframework.mock.web.MockHttpServletResponse
import org.springframework.web.cors.CorsConfigurationSource
import org.springframework.web.filter.CorsFilter
import java.time.Duration

class HttpCorsConfigurationTest {
	private val contextRunner = ApplicationContextRunner()
		.withUserConfiguration(HttpCorsConfiguration::class.java)

	@Test
	fun `when the context starts, then the source has the name Spring Security looks up`() {
		// Arrange
		val runner = contextRunner.withPropertyValues(*configuredProperties())
		var source: Any? = null
		var present = false

		// Act
		runner.run { context ->
			present = context.containsBean("corsConfigurationSource")
			source = context.getBean("corsConfigurationSource")
		}

		// Assert
		assertTrue(present)
		assertTrue(source is CorsConfigurationSource)
	}

	@Test
	fun `when the application properties are read, then the admin origin is taken from PAX_AMN_URL`() {
		// Arrange
		val resource = checkNotNull(javaClass.classLoader.getResource("application.properties"))

		// Act
		val properties = resource.readText()

		// Assert
		assertTrue(properties.contains($$"cors.allowed-origins[0]=${PAX_AMN_URL}"))
		assertTrue(properties.contains("cors.allowed-headers[0]=*"))
		assertTrue(properties.contains("cors.max-age=3600s"))
		assertTrue(properties.contains("cors.allow-credentials=false"))
	}

	@Test
	fun `when the admin url is unresolved, then startup fails`() {
		// Arrange
		val runner = contextRunner.withPropertyValues(*configuredProperties(origin = $$"${PAX_AMN_URL_MISSING}"))
		var failure: Throwable? = null

		// Act
		runner.run { context ->
			failure = context.startupFailure
		}

		// Assert
		assertNotNull(failure)
	}

	@Test
	fun `when the admin url is blank, then startup fails`() {
		// Arrange
		val runner = contextRunner.withPropertyValues(*configuredProperties(origin = "   "))
		var failure: Throwable? = null

		// Act
		runner.run { context ->
			failure = context.startupFailure
		}

		// Assert
		assertTrue(failureText(checkNotNull(failure)).contains("cors.allowed-origins must be set."))
	}

	@Test
	fun `when the max age is not a duration, then startup fails`() {
		// Arrange
		val values = configuredProperties().map {
			if (it.startsWith("cors.max-age=")) "cors.max-age=later" else it
		}
		val runner = contextRunner.withPropertyValues(*values.toTypedArray())
		var failure: Throwable? = null

		// Act
		runner.run { context ->
			failure = context.startupFailure
		}

		// Assert
		assertNotNull(failure)
	}

	@Test
	fun `when some origins are blank, then they are ignored`() {
		// Arrange
		val properties = configured(" http://localhost:5173/ ", "", "  ")

		// Act
		val origins = properties.origins()

		// Assert
		assertEquals(listOf("http://localhost:5173"), origins)
		properties.validate()
	}

	@Test
	fun `when an origin is not a scheme and host, then it is rejected`() {
		// Arrange
		val properties = configured("https://admin.example/app")

		// Act
		val error = assertThrows(IllegalArgumentException::class.java) { properties.validate() }

		// Assert
		assertTrue(error.message!!.contains("https://admin.example/app"))
	}

	@Test
	fun `when an origin is a wildcard, then it is rejected`() {
		// Arrange
		val properties = configured("*")

		// Act
		val error = assertThrows(IllegalArgumentException::class.java) { properties.validate() }

		// Assert
		assertTrue(error.message!!.contains("*"))
	}

	@Test
	fun `when an origin is an address, then it is accepted`() {
		// Arrange
		val properties = configured("http://[::1]:5173")

		// Act
		val origins = properties.origins()

		// Assert
		assertEquals(listOf("http://[::1]:5173"), origins)
		properties.validate()
	}

	@Test
	fun `when a method is not an http method, then it is rejected`() {
		// Arrange
		val properties = configured("http://localhost:5173").apply { allowedMethods = listOf("GET", "FOO") }

		// Act
		val error = assertThrows(IllegalArgumentException::class.java) { properties.validate() }

		// Assert
		assertTrue(error.message!!.contains("FOO"))
	}

	@Test
	fun `when every allowed header is blank, then the list is rejected`() {
		// Arrange
		val properties = configured("http://localhost:5173").apply { allowedHeaders = listOf("  ", "") }

		// Act
		val error = assertThrows(IllegalArgumentException::class.java) { properties.validate() }

		// Assert
		assertTrue(error.message!!.contains("cors.allowed-headers must be set."))
	}

	@Test
	fun `when credentials are allowed with a wildcard exposed header, then it is rejected`() {
		// Arrange
		val properties = configured("http://localhost:5173").apply {
			allowCredentials = true
			exposedHeaders = listOf("*")
		}

		// Act
		val error = assertThrows(IllegalArgumentException::class.java) { properties.validate() }

		// Assert
		assertTrue(error.message!!.contains("cors.exposed-headers"))
	}

	@Test
	fun `when the max age is not whole seconds, then it is rejected`() {
		// Arrange
		val properties = configured("http://localhost:5173").apply { maxAge = Duration.ofMillis(1500) }

		// Act
		val error = assertThrows(IllegalArgumentException::class.java) { properties.validate() }

		// Assert
		assertTrue(error.message!!.contains("cors.max-age"))
	}

	@Test
	fun `when a preflight comes from an allowed origin, then the response lists the requested headers`() {
		// Arrange
		val filter = CorsFilter(configured("http://localhost:5173").configurationSource())
		val request = crossOrigin("OPTIONS", "http://localhost:5173")
		request.addHeader(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "POST")
		request.addHeader(HttpHeaders.ACCESS_CONTROL_REQUEST_HEADERS, "Authorization, Content-Type, X-FB-CLIENT")
		val response = MockHttpServletResponse()
		var continued = false

		// Act
		filter.doFilter(request, response) { _, _ -> continued = true }

		// Assert
		assertFalse(continued)
		assertEquals(HttpStatus.OK.value(), response.status)
		assertEquals("http://localhost:5173", response.getHeader(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN))
		assertEquals("3600", response.getHeader(HttpHeaders.ACCESS_CONTROL_MAX_AGE))
		val allowedHeaders = response.getHeader(HttpHeaders.ACCESS_CONTROL_ALLOW_HEADERS)!!
		assertTrue(allowedHeaders.contains("Authorization"))
		assertTrue(allowedHeaders.contains("X-FB-CLIENT"))
		assertNull(response.getHeader(HttpHeaders.ACCESS_CONTROL_ALLOW_CREDENTIALS))
	}

	@Test
	fun `when a preflight is answered, then it uses the configured age, methods and allowed headers`() {
		// Arrange
		val properties = configured("https://admin.example").apply {
			allowedMethods = listOf("get", "options")
			allowedHeaders = listOf("Authorization")
			exposedHeaders = listOf("Location")
			maxAge = Duration.ofMinutes(1)
			allowCredentials = true
		}
		val filter = CorsFilter(properties.configurationSource())
		val request = crossOrigin("OPTIONS", "https://admin.example")
		request.addHeader(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "GET")
		request.addHeader(HttpHeaders.ACCESS_CONTROL_REQUEST_HEADERS, "Authorization")
		val response = MockHttpServletResponse()

		// Act
		filter.doFilter(request, response) { _, _ -> }

		// Assert
		assertEquals("https://admin.example", response.getHeader(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN))
		assertEquals("60", response.getHeader(HttpHeaders.ACCESS_CONTROL_MAX_AGE))
		assertEquals("true", response.getHeader(HttpHeaders.ACCESS_CONTROL_ALLOW_CREDENTIALS))
		assertTrue(response.getHeader(HttpHeaders.ACCESS_CONTROL_ALLOW_METHODS)!!.contains("GET"))
		assertEquals("Authorization", response.getHeader(HttpHeaders.ACCESS_CONTROL_ALLOW_HEADERS))
	}

	@Test
	fun `when a preflight asks for a method that was not configured, then it is rejected`() {
		// Arrange
		val properties = configured("http://localhost:5173").apply { allowedMethods = listOf("GET", "OPTIONS") }
		val filter = CorsFilter(properties.configurationSource())
		val request = crossOrigin("OPTIONS", "http://localhost:5173")
		request.addHeader(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "DELETE")
		val response = MockHttpServletResponse()
		var continued = false

		// Act
		filter.doFilter(request, response) { _, _ -> continued = true }

		// Assert
		assertFalse(continued)
		assertEquals(HttpStatus.FORBIDDEN.value(), response.status)
	}

	@Test
	fun `when a request comes from an allowed origin, then that origin can read the response`() {
		// Arrange
		val properties = configured("https://admin.example").apply { exposedHeaders = listOf("Location") }
		val filter = CorsFilter(properties.configurationSource())
		val request = crossOrigin("GET", "https://admin.example")
		val response = MockHttpServletResponse()
		var continued = false

		// Act
		filter.doFilter(request, response) { _, _ -> continued = true }

		// Assert
		assertTrue(continued)
		assertEquals("https://admin.example", response.getHeader(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN))
		assertEquals("Location", response.getHeader(HttpHeaders.ACCESS_CONTROL_EXPOSE_HEADERS))
	}

	@Test
	fun `when a request comes from a different origin, then it is rejected before the application runs`() {
		// Arrange
		val filter = CorsFilter(configured("http://localhost:5173").configurationSource())
		val request = crossOrigin("GET", "https://elsewhere.example")
		val response = MockHttpServletResponse()
		var continued = false

		// Act
		filter.doFilter(request, response) { _, _ -> continued = true }

		// Assert
		assertFalse(continued)
		assertEquals(HttpStatus.FORBIDDEN.value(), response.status)
		assertEquals("Invalid CORS request", response.contentAsString)
		assertNull(response.getHeader(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN))
	}

	@Test
	fun `when a request comes from the same origin, then it is left alone`() {
		// Arrange
		val filter = CorsFilter(configured("http://localhost:5173").configurationSource())
		val request = crossOrigin("POST", "http://localhost:19100", serverPort = 19100)
		val response = MockHttpServletResponse()
		var continued = false

		// Act
		filter.doFilter(request, response) { _, _ -> continued = true }

		// Assert
		assertTrue(continued)
		assertNull(response.getHeader(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN))
	}

	private fun configured(vararg origins: String): CorsProperties {
		return CorsProperties().apply {
			allowedOrigins = origins.toList()
			allowedMethods = listOf("GET", "HEAD", "POST", "PUT", "PATCH", "DELETE", "OPTIONS")
			allowedHeaders = listOf("*")
			maxAge = Duration.ofSeconds(3600)
		}
	}

	private fun configuredProperties(origin: String = "http://localhost:5173"): Array<String> {
		return arrayOf(
			"cors.allowed-origins[0]=$origin",
			"cors.allowed-methods[0]=GET",
			"cors.allowed-methods[1]=POST",
			"cors.allowed-methods[2]=OPTIONS",
			"cors.allowed-headers[0]=*",
			"cors.max-age=3600s",
			"cors.allow-credentials=false",
		)
	}

	private fun failureText(failure: Throwable): String {
		val parts = mutableListOf<String>()
		var current: Throwable? = failure
		while (current != null && parts.size < 8) {
			current.message?.let { parts += it }
			current = current.cause
		}
		return parts.joinToString("\n")
	}

	private fun crossOrigin(method: String, origin: String, serverPort: Int = 19100): MockHttpServletRequest {
		val request = MockHttpServletRequest(method, "/v1/protected/ranked-origins")
		request.scheme = "http"
		request.serverName = "localhost"
		request.serverPort = serverPort
		request.addHeader(HttpHeaders.ORIGIN, origin)
		return request
	}
}
