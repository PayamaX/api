package no1.payamax.api.unit.oauth

import no1.payamax.api.config.oauth.keycloakRoles
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class KeycloakRolesTest {
	@Test
	fun `when the login client is an accepted audience, then its roles are used`() {
		// Arrange
		val claims = mapOf(
			"azp" to "AMN",
			"realm_access" to mapOf("roles" to listOf("default-roles-pax")),
			"resource_access" to mapOf(
				"AMN" to mapOf("roles" to listOf("ADMIN")),
				"SwaggerUI" to mapOf("roles" to listOf("Developer")),
			),
		)

		// Act
		val roles = keycloakRoles(claims, clientId = "SwaggerUI", audiences = setOf("AMN", "SwaggerUI", "Android"))

		// Assert
		assertEquals(setOf("default-roles-pax", "ADMIN"), roles)
	}

	@Test
	fun `when the login client is not an accepted audience, then the roles of the configured client are used`() {
		// Arrange
		val claims = mapOf(
			"azp" to "account",
			"resource_access" to mapOf(
				"account" to mapOf("roles" to listOf("manage-account")),
				"SwaggerUI" to mapOf("roles" to listOf("Developer")),
			),
		)

		// Act
		val roles = keycloakRoles(claims, clientId = "SwaggerUI", audiences = setOf("AMN", "SwaggerUI", "Android"))

		// Assert
		assertEquals(setOf("Developer"), roles)
	}
}
