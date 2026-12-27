package no1.payamax.api.modules.payamakreport

import jakarta.servlet.http.HttpServletRequest
import no1.payamax.api.modules.client.CLIENT_VERSION_HEADER
import org.springframework.http.HttpHeaders
import java.util.UUID

/** The request that sent one or more reports, and where it came from. Values longer than their column are cut. */
data class PayamakReportRequest(
	/** Shared by all reports of the same request, to tell which ones were sent together. */
	val key: UUID,
	/** Address restored from forwarded headers when the request came through the reverse proxy. */
	val ip: String?,
	/** Client version key as it was sent, for example `AND#1`. */
	val client: String?,
	val userAgent: String?,
) {
	companion object {
		const val KEY_HEADER = "request-key"
		const val IP_LENGTH = 64
		const val CLIENT_LENGTH = 128
		const val USER_AGENT_LENGTH = 512

		fun create(key: UUID?, request: HttpServletRequest) = PayamakReportRequest(
			key ?: UUID.randomUUID(),
			clean(request.remoteAddr, IP_LENGTH),
			clean(request.getHeader(CLIENT_VERSION_HEADER) ?: request.getParameter(CLIENT_VERSION_HEADER), CLIENT_LENGTH),
			clean(request.getHeader(HttpHeaders.USER_AGENT), USER_AGENT_LENGTH),
		)

		private fun clean(value: String?, length: Int): String? = value?.trim()?.take(length)?.takeIf { it.isNotEmpty() }
	}
}
