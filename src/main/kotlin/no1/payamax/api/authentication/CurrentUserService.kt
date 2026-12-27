package no1.payamax.api.authentication

import no1.payamax.api.exceptions.LoggedUserNeededException
import org.springframework.security.core.context.SecurityContextHolder
import org.springframework.security.oauth2.jwt.Jwt
import org.springframework.stereotype.Service
import java.util.UUID

/** Reads the security context of the current thread, so call it before a coroutine first suspends. */
@Service
class CurrentUserService : CurrentUserContract {
	override fun getId(): UUID? = jwt()?.let(::idOf)

	override fun getIdOrThrow(): UUID = getId() ?: throw LoggedUserNeededException()

	override fun get(): UserPortable? {
		val token = jwt() ?: return null
		val id = idOf(token) ?: return null
		return UserPortable(
			name = token.text("name") ?: token.text("preferred_username"),
			email = token.text("email"),
			id = id,
		)
	}

	override fun getOrThrow(): UserPortable = get() ?: throw LoggedUserNeededException()

	private fun jwt(): Jwt? = SecurityContextHolder.getContext().authentication?.principal as? Jwt

	private fun idOf(token: Jwt): UUID? = token.subject?.let { runCatching { UUID.fromString(it) }.getOrNull() }

	private fun Jwt.text(claim: String): String? = claims[claim]?.toString()?.takeIf { it.isNotBlank() }
}
