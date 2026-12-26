package no1.payamax.api.modules.client

import jakarta.servlet.FilterChain
import jakarta.servlet.http.HttpServletRequest
import jakarta.servlet.http.HttpServletResponse
import no1.payamax.api.config.oauth.swaggerDocumentationPatterns
import org.slf4j.LoggerFactory
import org.springframework.beans.factory.annotation.Qualifier
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher
import org.springframework.security.web.util.matcher.OrRequestMatcher
import org.springframework.security.web.util.matcher.RequestMatcher
import org.springframework.stereotype.Component
import org.springframework.web.filter.OncePerRequestFilter
import org.springframework.web.servlet.HandlerExceptionResolver
import java.time.Instant as Jinstant

/** Request header, or query parameter, that names the calling client version. */
const val CLIENT_VERSION_HEADER = "client"

/**
 * Rejects a request that does not name a known, unexpired client version that supports
 * the requested endpoints version. A deprecated version is accepted, and the response
 * header of the same name says where to upgrade.
 *
 * A browser opens Swagger UI and the API docs without custom headers, so they are exempt.
 *
 * Without an explicit order this runs after the Spring Security chain. CORS headers are
 * then already on a rejection, so a browser can read it, and preflights never get here.
 * Controller advice does not see exceptions thrown by a filter, so [exceptionResolver]
 * writes them in the same form as every other API error.
 */
@Component
class ClientVersionCheckFilter(
	private val properties: ClientProperties,
	private val versions: ClientVersionsCache,
	@param:Qualifier("handlerExceptionResolver") private val exceptionResolver: HandlerExceptionResolver,
) : OncePerRequestFilter() {
	private val documentation: RequestMatcher = OrRequestMatcher(
		swaggerDocumentationPatterns.map { PathPatternRequestMatcher.pathPattern(it) },
	)

	override fun shouldNotFilter(request: HttpServletRequest): Boolean = documentation.matches(request)

	override fun doFilterInternal(
		request: HttpServletRequest,
		response: HttpServletResponse,
		filterChain: FilterChain,
	) {
		if (!properties.checkForVersion) {
			log.debug("Client version check is disabled by client.check-for-version.")
		} else {
			try {
				if (versions.isEmpty()) {
					log.warn("There is no client version in the database. Skipping the check.")
				} else {
					check(request, response)
				}
			} catch (ex: Exception) {
				if (exceptionResolver.resolveException(request, response, null, ex) == null) {
					throw ex
				}
				return
			}
		}
		filterChain.doFilter(request, response)
	}

	private fun check(request: HttpServletRequest, response: HttpServletResponse) {
		val key = request.getHeader(CLIENT_VERSION_HEADER) ?: request.getParameter(CLIENT_VERSION_HEADER)
		if (key.isNullOrBlank()) {
			throw UnspecifiedClientException()
		}
		if (key.length > MAX_KEY_LENGTH) {
			throw UnsupportedClientException()
		}
		val version = versions.find(key) ?: throw UndefinedClientException(key)

		val now = Jinstant.now()
		if (version.expiration?.isBefore(now) == true) {
			throw ExpiredClientVersionException(version)
		}
		if (version.deprecation?.isBefore(now) == true) {
			response.addHeader(
				CLIENT_VERSION_HEADER,
				"status=deprecated&exp=${version.expiration ?: ""}&link=${version.latestDownloadLink}",
			)
		}

		val endpointsVersion = versionPath.find(request.requestURI)?.groupValues?.get(1)?.toIntOrNull()
		if (endpointsVersion == null) {
			log.warn("Unable to detect the endpoints version from {}", request.requestURI)
		} else if (endpointsVersion !in version.endpointsVersions) {
			throw ClientVersionEndpointsSupportException(version, endpointsVersion)
		}
	}

	private companion object {
		const val MAX_KEY_LENGTH = 128
		val versionPath = Regex("/v(\\d+)/", RegexOption.IGNORE_CASE)
		val log = LoggerFactory.getLogger(ClientVersionCheckFilter::class.java)
	}
}
