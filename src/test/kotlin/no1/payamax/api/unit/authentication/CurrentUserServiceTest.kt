package no1.payamax.api.unit.authentication

import no1.payamax.api.authentication.CurrentUserService
import no1.payamax.api.exceptions.LoggedUserNeededException
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Test
import org.springframework.security.authentication.AnonymousAuthenticationToken
import org.springframework.security.core.authority.AuthorityUtils
import org.springframework.security.core.context.SecurityContextHolder
import org.springframework.security.oauth2.jwt.Jwt
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken
import java.util.UUID
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull

class CurrentUserServiceTest {
	private val service = CurrentUserService()

	@AfterEach
	fun clearContext() = SecurityContextHolder.clearContext()

	@Test
	fun `when a token is present, then the user is read from it`() {
		// Arrange
		val id = UUID.randomUUID()
		signIn(id.toString())

		// Act
		val user = service.getOrThrow()

		// Assert
		assertEquals(id, service.getIdOrThrow())
		assertEquals(id, user.id)
		assertEquals("reader", user.name)
		assertEquals("reader@example.com", user.email)
	}

	@Test
	fun `when the subject is not a UUID, then there is no user`() {
		// Arrange
		signIn("service-account")

		// Act
		val id = service.getId()

		// Assert
		assertNull(id)
		assertNull(service.get())
	}

	@Test
	fun `when the request is anonymous, then there is no user`() {
		// Arrange
		SecurityContextHolder.getContext().authentication =
			AnonymousAuthenticationToken("key", "anonymousUser", AuthorityUtils.createAuthorityList("ROLE_ANONYMOUS"))

		// Act
		val id = service.getId()

		// Assert
		assertNull(id)
		assertFailsWith<LoggedUserNeededException> { service.getIdOrThrow() }
		assertFailsWith<LoggedUserNeededException> { service.getOrThrow() }
	}

	private fun signIn(subject: String) {
		val token = Jwt.withTokenValue("token")
			.header("alg", "none")
			.subject(subject)
			.claim("preferred_username", "reader")
			.claim("email", "reader@example.com")
			.build()
		SecurityContextHolder.getContext().authentication = JwtAuthenticationToken(token)
	}
}
