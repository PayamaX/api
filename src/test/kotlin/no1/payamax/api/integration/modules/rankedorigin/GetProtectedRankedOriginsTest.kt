package no1.payamax.api.integration.modules.rankedorigin

import kotlinx.coroutines.runBlocking
import org.hamcrest.Matchers.nullValue
import org.junit.jupiter.api.Test
import org.springframework.http.MediaType
import org.springframework.security.test.context.support.WithMockUser
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.*
import java.util.*

class GetProtectedRankedOriginsTest : RankedOriginsProtectedV1TestBase() {
	@Test
	@WithMockUser(roles = ["ADMIN"])
	fun `when the origins are listed, then every origin is returned including owned ones`() {
		// Arrange
		val owner = UUID.randomUUID()
		val ids = runBlocking {
			insert("PayamaX", position = 1, rank = 0.25, owner = null)
			insert("09121234567", position = 2, rank = 0.75, owner = owner)
			listOf(storedGlobalId("PayamaX"), storedGlobalId("09121234567"))
		}

		// Act
		val page = getPage(sort = "position,asc")

		// Assert
		page
			.andExpect(status().isOk)
			.andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
			.andExpect(jsonPath("$.page.totalElements").value(2))
			.andExpect(jsonPath("$.page.number").value(0))
			.andExpect(jsonPath("$.content.length()").value(2))
			.andExpect(jsonPath("$.content[0].globalId").value(ids[0]))
			.andExpect(jsonPath("$.content[0].origin").value("PayamaX"))
			.andExpect(jsonPath("$.content[0].rank").value(0.25))
			.andExpect(jsonPath("$.content[0].position").value(1))
			.andExpect(jsonPath("$.content[0].ownerGlobalId").value(nullValue()))
			.andExpect(jsonPath("$.content[0].localId").isNumber())
			.andExpect(jsonPath("$.content[1].globalId").value(ids[1]))
			.andExpect(jsonPath("$.content[1].origin").value("09121234567"))
			.andExpect(jsonPath("$.content[1].rank").value(0.75))
			.andExpect(jsonPath("$.content[1].position").value(2))
			.andExpect(jsonPath("$.content[1].ownerGlobalId").value(owner.toString()))
			.andExpect(jsonPath("$.content[1].localId").isNumber())
	}

	@Test
	@WithMockUser(roles = ["ADMIN"])
	fun `when pages sorted by position are requested, then each page is returned in order`() {
		// Arrange
		runBlocking {
			insert("09121234567", position = 3, rank = 0.75, owner = UUID.randomUUID())
			insert("PayamaX", position = 1, rank = 0.25, owner = null)
			insert("Alerts", position = 2, rank = 0.5, owner = null)
		}

		// Act
		val firstPage = getPage(page = 0, size = 2, sort = "position,asc")
		val secondPage = getPage(page = 1, size = 2, sort = "position,asc")
		val pastTheEnd = getPage(page = 5, size = 2, sort = "position,asc")

		// Assert
		firstPage
			.andExpect(status().isOk)
			.andExpect(jsonPath("$.page.totalElements").value(3))
			.andExpect(jsonPath("$.page.totalPages").value(2))
			.andExpect(jsonPath("$.page.size").value(2))
			.andExpect(jsonPath("$.page.number").value(0))
			.andExpect(jsonPath("$.content.length()").value(2))
			.andExpect(jsonPath("$.content[0].origin").value("PayamaX"))
			.andExpect(jsonPath("$.content[0].position").value(1))
			.andExpect(jsonPath("$.content[1].origin").value("Alerts"))
			.andExpect(jsonPath("$.content[1].position").value(2))

		secondPage
			.andExpect(status().isOk)
			.andExpect(jsonPath("$.page.totalElements").value(3))
			.andExpect(jsonPath("$.page.number").value(1))
			.andExpect(jsonPath("$.content.length()").value(1))
			.andExpect(jsonPath("$.content[0].origin").value("09121234567"))
			.andExpect(jsonPath("$.content[0].ownerGlobalId").exists())

		pastTheEnd
			.andExpect(status().isOk)
			.andExpect(jsonPath("$.page.totalElements").value(3))
			.andExpect(jsonPath("$.content.length()").value(0))
	}

	@Test
	@WithMockUser(roles = ["ADMIN"])
	fun `when the sort property is unknown, then the request is rejected`() {
		// Arrange
		val sort = """["string"]"""

		// Act
		val page = getPage(sort = sort)

		// Assert
		page
			.andExpect(status().isBadRequest)
			.andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
			.andExpect(jsonPath("$.status").value(400))
			.andExpect(jsonPath("$.title").value("Bad Request"))
			.andExpect(jsonPath("$.detail").value("""Invalid sort property '["string"]'."""))
	}

	@Test
	@WithMockUser(roles = ["ADMIN"])
	fun `when filtering by part of an origin in another case, then the matching origins are returned`() {
		// Arrange
		runBlocking {
			insert("PayamaX", position = 1, rank = 0.25, owner = null)
			insert("Alerts", position = 2, rank = 0.5, owner = null)
		}

		// Act
		val page = getPage(origin = "AYAMAx")

		// Assert
		page
			.andExpect(status().isOk)
			.andExpect(jsonPath("$.page.totalElements").value(1))
			.andExpect(jsonPath("$.content.length()").value(1))
			.andExpect(jsonPath("$.content[0].origin").value("PayamaX"))
	}

	@Test
	@WithMockUser(roles = ["ADMIN"])
	fun `when the origin filter has wildcard characters, then they match literally`() {
		// Arrange
		runBlocking {
			insert("50%_off", position = 1, rank = 0.25, owner = null)
			insert("50 xoff", position = 2, rank = 0.5, owner = null)
			insert("a\\b", position = 3, rank = 0.5, owner = null)
		}

		// Act
		val wildcards = getPage(origin = "%_O")
		val backslash = getPage(origin = "A\\B")

		// Assert
		wildcards
			.andExpect(jsonPath("$.page.totalElements").value(1))
			.andExpect(jsonPath("$.content[0].origin").value("50%_off"))
		backslash
			.andExpect(jsonPath("$.page.totalElements").value(1))
			.andExpect(jsonPath("$.content[0].origin").value("a\\b"))
	}

	@Test
	@WithMockUser(roles = ["ADMIN"])
	fun `when nothing is stored, then an empty page is returned`() {
		// Arrange
		// clearDatabase() leaves the catalog empty.

		// Act
		val page = getPage()

		// Assert
		page
			.andExpect(status().isOk)
			.andExpect(jsonPath("$.page.totalElements").value(0))
			.andExpect(jsonPath("$.content.length()").value(0))
	}

	@Test
	@WithMockUser(roles = ["USER"])
	fun `when a caller without ROLE_ADMIN lists the origins, then access is forbidden`() {
		// Arrange
		// The caller is authenticated, without the admin role.

		// Act
		val page = getPage()

		// Assert
		page.expectForbidden()
	}

	@Test
	fun `when a caller with no credentials lists the origins, then access is forbidden`() {
		// Arrange
		// No token and no authenticated test user.

		// Act
		val page = getPage()

		// Assert
		page.expectForbidden()
	}

	@Test
	fun `when a caller with an untrusted audience lists the origins, then the response is unauthorized`() {
		// Arrange
		val token = untrustedToken()

		// Act
		val page = getPage(token = token)

		// Assert
		page.andExpect(status().isUnauthorized)
	}

	@Test
	fun `when a caller with a malformed token lists the origins, then the response is unauthorized`() {
		// Arrange
		val token = "not-a-jwt"

		// Act
		val page = getPage(token = token)

		// Assert
		page.andExpect(status().isUnauthorized)
	}
}
