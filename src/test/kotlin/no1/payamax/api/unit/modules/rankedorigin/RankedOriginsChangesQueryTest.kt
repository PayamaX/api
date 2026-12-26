package no1.payamax.api.unit.modules.rankedorigin

import no1.payamax.api.config.json.JinstantConverter
import no1.payamax.api.exceptions.GlobalExceptionHandler
import no1.payamax.api.modules.rankedorigin.RankedOriginCursor
import no1.payamax.api.modules.rankedorigin.RankedOriginPublicContract
import no1.payamax.api.modules.rankedorigin.RankedOriginPublicPortable
import no1.payamax.api.modules.rankedorigin.RankedOriginsPublicV1Controller
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.springframework.format.support.DefaultFormattingConversionService
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.asyncDispatch
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.status
import org.springframework.test.web.servlet.setup.MockMvcBuilders
import java.util.UUID
import java.time.Instant as Jinstant

class RankedOriginsChangesQueryTest {
	@Test
	fun `when query instants use the seconds nanos form, then they are parsed`() {
		// Arrange
		val provider = RecordingPublicContract()
		val conversion = DefaultFormattingConversionService()
		conversion.addConverter(JinstantConverter())
		val mockMvc = MockMvcBuilders.standaloneSetup(RankedOriginsPublicV1Controller(provider))
			.setControllerAdvice(GlobalExceptionHandler())
			.setConversionService(conversion)
			.build()
		val instant = Jinstant.ofEpochSecond(2, 234_567_890)

		// Act
		val response = mockMvc.perform(
			get("/v1/public/ranked-origins/changes")
				.param("lastSynced", "2.234567890")
				.param("cursorInstant", "2.234567890")
				.param("cursorIdentifier", "0"),
		)

		// Assert
		response.andExpect(status().isOk)
		assertEquals(instant, provider.lastSynced)
		assertEquals(RankedOriginCursor(instant, 0), provider.cursor)
	}

	@Test
	fun `when a cursor has an instant but no identifier, then the request is rejected`() {
		// Arrange
		val provider = RecordingPublicContract()
		val conversion = DefaultFormattingConversionService()
		conversion.addConverter(JinstantConverter())
		val mockMvc = MockMvcBuilders.standaloneSetup(RankedOriginsPublicV1Controller(provider))
			.setControllerAdvice(GlobalExceptionHandler())
			.setConversionService(conversion)
			.build()

		// Act
		val actions = mockMvc.perform(
			get("/v1/public/ranked-origins/changes")
				.param("lastSynced", "2.234567890")
				.param("cursorInstant", "2.234567890"),
		)
		val result = actions.andReturn()
		val response = if (result.request.isAsyncStarted) mockMvc.perform(asyncDispatch(result)) else actions

		// Assert
		response
			.andExpect(status().isBadRequest)
			.andExpect(jsonPath("$.status").value(400))
			.andExpect(jsonPath("$.title").value("Bad Request"))
			.andExpect(jsonPath("$.detail").value("cursorInstant and cursorIdentifier must be supplied together."))
			.andExpect(jsonPath("$.instance").value("/v1/public/ranked-origins/changes"))
	}

	private class RecordingPublicContract : RankedOriginPublicContract {
		var lastSynced: Jinstant? = null
		var cursor: RankedOriginCursor? = null

		override suspend fun changes(lastSynced: Jinstant, cursor: RankedOriginCursor?): List<RankedOriginPublicPortable> {
			this.lastSynced = lastSynced
			this.cursor = cursor
			return emptyList()
		}
	}
}
