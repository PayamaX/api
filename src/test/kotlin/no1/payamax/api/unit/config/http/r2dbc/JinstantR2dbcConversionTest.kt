package no1.payamax.api.unit.config.http.r2dbc

import no1.payamax.api.config.r2dbc.jinstantConverters
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.springframework.core.convert.support.GenericConversionService
import org.springframework.data.r2dbc.convert.R2dbcCustomConversions
import org.springframework.data.r2dbc.dialect.PostgresDialect
import java.time.LocalDateTime
import java.time.ZoneOffset
import java.time.Instant as Jinstant

class JinstantR2dbcConversionTest {
	@Test
	fun `a jinstant is stored as utc local date time`() {
		val conversions = R2dbcCustomConversions.of(PostgresDialect.INSTANCE, jinstantConverters)
		val service = GenericConversionService()
		conversions.registerConvertersIn(service)
		val instant = Jinstant.ofEpochSecond(2, 234_567_890)

		val stored = service.convert(instant, LocalDateTime::class.java)

		assertEquals(LocalDateTime.ofInstant(instant, ZoneOffset.UTC), stored)
		assertEquals(instant, service.convert(stored, Jinstant::class.java))
	}
}
