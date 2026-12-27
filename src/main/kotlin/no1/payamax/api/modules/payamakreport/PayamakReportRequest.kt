package no1.payamax.api.modules.payamakreport

import jakarta.servlet.http.HttpServletRequest
import no1.payamax.api.modules.client.CLIENT_VERSION_HEADER
import org.springframework.http.HttpHeaders
import java.util.UUID

/** Who sent a report, and from where. Values longer than their column are cut. */
data class PayamakReportRequest(
	val userGlobalId: UUID?,
	/** Address restored from forwarded headers when the request came through the reverse proxy. */
	val ip: String?,
	/** Client version key as it was sent, for example `AND#1`. */
	val client: String?,
	val userAgent: String?,
) {
	companion object {
		const val IP_LENGTH = 64
		const val CLIENT_LENGTH = 128
		const val USER_AGENT_LENGTH = 512

		/** [subject] is the `sub` claim of the access token. Keycloak puts the user id there. */
		fun create(request: HttpServletRequest, subject: String?) = PayamakReportRequest(
			subject?.let { runCatching { UUID.fromString(it) }.getOrNull() },
			clean(request.remoteAddr, IP_LENGTH),
			clean(request.getHeader(CLIENT_VERSION_HEADER) ?: request.getParameter(CLIENT_VERSION_HEADER), CLIENT_LENGTH),
			clean(request.getHeader(HttpHeaders.USER_AGENT), USER_AGENT_LENGTH),
		)

		private fun clean(value: String?, length: Int): String? = value?.trim()?.take(length)?.takeIf { it.isNotEmpty() }
	}
}
