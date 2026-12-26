package no1.payamax.api.unit.oauth

import no1.payamax.api.config.oauth.OAuth2Properties
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class OAuth2PropertiesTest {
	@Test
	fun `when no issuers are configured, then the public realm url is used`() {
		// Arrange
		val properties = configured().apply { issuers = emptyList() }

		// Act
		val issuers = properties.acceptedIssuers()

		// Assert
		assertEquals(setOf("https://kc:8080/realms/pax"), issuers)
	}

	@Test
	fun `when issuers are configured, then they are used instead of the public realm url`() {
		// Arrange
		val properties = configured().apply {
			issuers = listOf(" https://auth.example/realms/pax/ ", "")
		}

		// Act
		val issuers = properties.acceptedIssuers()

		// Assert
		assertEquals(setOf("https://auth.example/realms/pax"), issuers)
	}

	@Test
	fun `when the end session url is built, then it uses the public realm`() {
		// Arrange
		val properties = configured().apply { clientId = "Swagger UI" }

		// Act
		val endSessionUrl = properties.endSessionUrl()

		// Assert
		assertEquals(
			"https://kc:8080/realms/pax/protocol/openid-connect/logout?client_id=Swagger+UI",
			endSessionUrl,
		)
	}

	@Test
	fun `when audiences are configured, then they and the client id are accepted`() {
		// Arrange
		val properties = configured()

		// Act
		val audiences = properties.acceptedAudiences()

		// Assert
		assertEquals(setOf("SwaggerUI", "account"), audiences)
	}

	@Test
	fun `when https is required, then insecure metadata is rejected`() {
		// Arrange
		val properties = configured().apply {
			requiresSecureMetadata = true
			privateRealmUrl = "http://kckc:8080/realms/pax"
		}

		// Act
		val error = assertThrows(IllegalArgumentException::class.java) { properties.validate() }

		// Assert
		assertTrue(error.message!!.contains("oauth2.private-realm-url must use HTTPS"))
	}

	private fun configured(): OAuth2Properties {
		return OAuth2Properties().apply {
			realm = "pax"
			clientId = "SwaggerUI"
			publicRealmUrl = "https://kc:8080/realms/pax/"
			privateRealmUrl = "http://kckc:8080/realms/pax"
			healthUrl = "http://kckc:8080/health/ready"
			requiresSecureMetadata = false
			audiences = listOf("account")
		}
	}
}
