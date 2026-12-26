package no1.payamax.api.unit.oauth

import ch.qos.logback.classic.Level
import ch.qos.logback.classic.Logger
import ch.qos.logback.classic.spi.ILoggingEvent
import ch.qos.logback.core.read.ListAppender
import no1.payamax.api.config.oauth.SwaggerAccessFilter
import no1.payamax.api.config.oauth.SwaggerAccessProperties
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.slf4j.LoggerFactory
import org.springframework.mock.web.MockHttpServletRequest
import org.springframework.mock.web.MockHttpServletResponse
import org.springframework.security.access.AccessDeniedException
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken
import org.springframework.security.core.authority.SimpleGrantedAuthority
import org.springframework.security.core.context.SecurityContextHolder

class SwaggerAccessFilterTest {
	private val filter = accessFilter("127.0.0.1", "::1", "172.16.0.0/12", "10.8.0.0/16")

	@AfterEach
	fun clearSecurity() {
		SecurityContextHolder.clearContext()
	}

	@Test
	fun `when the address is inside a configured range, then documentation is allowed`() {
		// Arrange
		val requests = listOf(
			request("/swagger-ui/index.html", "172.18.0.4"),
			request("/v3/api-docs", "10.8.1.9"),
			request("/v3/api-docs/public", "127.0.0.1"),
			request("/swagger-ui.html", "0:0:0:0:0:0:0:1"),
		)

		requests.forEach { current ->
			// Act
			val continued = passes(filter, current)

			// Assert
			assertTrue(continued)
		}
	}

	@Test
	fun `when an allowed IPv4 address is carried as an IPv4-mapped IPv6 address, then documentation is allowed`() {
		// Arrange
		val current = request("/v3/api-docs.yaml", "::ffff:10.8.0.4")

		// Act
		val continued = passes(filter, current)

		// Assert
		assertTrue(continued)
	}

	@Test
	fun `when the caller has ROLE_ADMIN, then documentation is allowed from anywhere`() {
		// Arrange
		authenticate("ROLE_ADMIN")
		val requests = listOf(
			request("/swagger-ui/swagger-initializer.js", "8.8.8.8"),
			request("/v3/api-docs/protected", "203.0.113.10"),
		)

		requests.forEach { current ->
			// Act
			val continued = passes(filter, current)

			// Assert
			assertTrue(continued)
		}
	}

	@Test
	fun `when the address is outside the ranges without ROLE_ADMIN, then documentation is rejected`() {
		// Arrange
		val requests = listOf(
			request("/swagger-ui/index.html", "8.8.8.8"),
			request("/v3/api-docs.yaml", "11.0.0.1"),
			request("/v3/api-docs.yaml/public", "172.32.0.1"),
			request("/swagger-ui/oauth2-redirect.html", "192.168.1.20"),
		)

		requests.forEach { current ->
			// Act
			val outcome = blocks(filter, current)

			// Assert
			assertFalse(outcome.continued)
			assertTrue(outcome.error is AccessDeniedException)
		}
	}

	@Test
	fun `when the caller has some other role, then documentation is rejected`() {
		// Arrange
		authenticate("ROLE_USER")
		val current = request("/v3/api-docs", "8.8.8.8")

		// Act
		val outcome = blocks(filter, current)

		// Assert
		assertFalse(outcome.continued)
		assertTrue(outcome.error is AccessDeniedException)
	}

	@Test
	fun `when the request is not for documentation, then it is left alone`() {
		// Arrange
		val current = request("/v1/protected/ranked-origins", "8.8.8.8")

		// Act
		val continued = passes(filter, current)

		// Assert
		assertTrue(continued)
	}

	@Test
	fun `when the application has a context path, then the path inside it is used`() {
		// Arrange
		val documentation = request("/swagger-ui/index.html", "8.8.8.8", contextPath = "/payamax")
		val api = request("/v1/protected/ranked-origins", "8.8.8.8", contextPath = "/payamax")

		// Act
		val documentationOutcome = blocks(filter, documentation)
		val apiContinued = passes(filter, api)

		// Assert
		assertFalse(documentationOutcome.continued)
		assertTrue(documentationOutcome.error is AccessDeniedException)
		assertTrue(apiContinued)
	}

	@Test
	fun `when no ranges are configured, then a caller without ROLE_ADMIN is rejected`() {
		// Arrange
		val closed = accessFilter()
		val anonymous = request("/v3/api-docs", "127.0.0.1")

		// Act
		val denied = blocks(closed, anonymous)

		// Assert
		assertFalse(denied.continued)
		assertTrue(denied.error is AccessDeniedException)
	}

	@Test
	fun `when no ranges are configured, then a caller with ROLE_ADMIN is allowed`() {
		// Arrange
		val closed = accessFilter()
		authenticate("ROLE_ADMIN")
		val admin = request("/v3/api-docs", "8.8.8.8")

		// Act
		val continued = passes(closed, admin)

		// Assert
		assertTrue(continued)
	}

	@Test
	fun `when some ranges are blank, then they are ignored`() {
		// Arrange
		val properties = SwaggerAccessProperties().apply {
			allowedIpRanges = listOf(" 127.0.0.1 ", "", "  ")
		}

		// Act
		val ranges = properties.allowedRanges()

		// Assert
		assertEquals(listOf("127.0.0.1"), ranges)
		properties.validate()
	}

	@Test
	fun `when the IP check fails, then the remote address and the configured ranges are logged`() {
		// Arrange
		val outside = request("/v3/api-docs", "8.8.8.8")
		val mapped = request("/v3/api-docs.yaml", "::ffff:203.0.113.10")

		// Act
		val outsideMessages = capture { blocks(filter, outside) }
		val mappedMessages = capture { blocks(filter, mapped) }

		// Assert
		assertTrue(outsideMessages.any { it == "Swagger IP check failed for 8.8.8.8 (IPv4-mapped n/a); allowed ranges [127.0.0.1, ::1, 172.16.0.0/12, 10.8.0.0/16]" })
		assertTrue(mappedMessages.any { it == "Swagger IP check failed for ::ffff:203.0.113.10 (IPv4-mapped 203.0.113.10); allowed ranges [127.0.0.1, ::1, 172.16.0.0/12, 10.8.0.0/16]" })
	}

	@Test
	fun `when ROLE_ADMIN is allowed from outside the ranges, then the failed IP check is logged`() {
		// Arrange
		authenticate("ROLE_ADMIN")
		val current = request("/swagger-ui/index.html", "8.8.8.8")

		// Act
		val messages = capture {
			val continued = passes(filter, current)
			assertTrue(continued)
		}

		// Assert
		assertTrue(messages.any { it.contains("Swagger IP check failed for 8.8.8.8") })
	}

	@Test
	fun `when the address is inside a CIDR range, then no IP check failure is logged`() {
		// Arrange
		val current = request("/v3/api-docs", "172.18.0.4")

		// Act
		val messages = capture {
			val continued = passes(filter, current)
			assertTrue(continued)
		}

		// Assert
		assertTrue(messages.none { it.contains("Swagger IP check failed") })
	}

	@Test
	fun `when a range is not an IP address, then it is rejected`() {
		// Arrange
		val properties = SwaggerAccessProperties().apply { allowedIpRanges = listOf("localhost") }

		// Act
		val error = assertThrows(IllegalArgumentException::class.java) { properties.validate() }

		// Assert
		assertTrue(error.message!!.contains("localhost"))
	}

	private fun capture(block: () -> Unit): List<String> {
		val logger = LoggerFactory.getLogger(SwaggerAccessFilter::class.java) as Logger
		val appender = ListAppender<ILoggingEvent>()
		appender.start()
		val previousLevel = logger.level
		logger.level = Level.WARN
		logger.addAppender(appender)
		try {
			block()
			return appender.list.map { it.formattedMessage }
		} finally {
			logger.detachAppender(appender)
			logger.level = previousLevel
		}
	}

	private fun passes(filter: SwaggerAccessFilter, request: MockHttpServletRequest): Boolean {
		var continued = false
		filter.doFilter(request, MockHttpServletResponse()) { _, _ -> continued = true }
		return continued
	}

	private fun blocks(filter: SwaggerAccessFilter, request: MockHttpServletRequest): Blocked {
		var continued = false
		val error = assertThrows(AccessDeniedException::class.java) {
			filter.doFilter(request, MockHttpServletResponse()) { _, _ -> continued = true }
		}
		return Blocked(continued, error)
	}

	private fun request(path: String, address: String, contextPath: String = ""): MockHttpServletRequest {
		val request = MockHttpServletRequest("GET", contextPath + path)
		request.contextPath = contextPath
		request.requestURI = contextPath + path
		request.remoteAddr = address
		return request
	}

	private fun authenticate(vararg authorities: String) {
		SecurityContextHolder.getContext().authentication = UsernamePasswordAuthenticationToken(
			"user",
			"n/a",
			authorities.map { SimpleGrantedAuthority(it) },
		)
	}

	private fun accessFilter(vararg ranges: String): SwaggerAccessFilter {
		return SwaggerAccessFilter(
			SwaggerAccessProperties().apply { allowedIpRanges = ranges.toList() },
		)
	}

	private data class Blocked(val continued: Boolean, val error: AccessDeniedException)
}
