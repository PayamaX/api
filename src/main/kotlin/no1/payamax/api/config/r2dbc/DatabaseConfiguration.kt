package no1.payamax.api.config.r2dbc

import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.core.convert.converter.Converter
import org.springframework.data.convert.CustomConversions
import org.springframework.data.convert.ReadingConverter
import org.springframework.data.convert.WritingConverter
import org.springframework.data.r2dbc.convert.R2dbcCustomConversions
import org.springframework.data.r2dbc.dialect.DialectResolver
import org.springframework.data.relational.core.mapping.NamingStrategy
import org.springframework.r2dbc.core.DatabaseClient
import java.time.LocalDateTime
import java.time.ZoneOffset
import java.time.Instant as Jinstant

@Configuration
class DatabaseConfiguration {
	@Bean
	fun namingStrategy(): NamingStrategy = object : NamingStrategy {
		override fun getTableName(type: Class<*>): String = super.getTableName(type).removeSuffix("_entity")
	}

	@Bean
	fun r2dbcCustomConversions(databaseClient: DatabaseClient): R2dbcCustomConversions {
		val dialect = DialectResolver.getDialect(databaseClient.connectionFactory)
		val storeConverters = ArrayList<Any>(dialect.converters.size + R2dbcCustomConversions.STORE_CONVERTERS.size)
		storeConverters.addAll(dialect.converters)
		storeConverters.addAll(R2dbcCustomConversions.STORE_CONVERTERS)
		return R2dbcCustomConversions(
			CustomConversions.StoreConversions.of(dialect.simpleTypeHolder, storeConverters),
			jinstantConverters + kinstantConverters,
		)
	}
}

// Both sides are simple types, so each converter must state its direction. Otherwise
// Spring Data also writes with the reading one and the stored time shifts to the session time zone.
internal val jinstantConverters: List<Converter<*, *>> = listOf(
	JinstantToLocalDateTime(),
	LocalDateTimeToJinstant(),
)

@WritingConverter
private class JinstantToLocalDateTime : Converter<Jinstant, LocalDateTime> {
	override fun convert(source: Jinstant): LocalDateTime =
		LocalDateTime.ofInstant(source, ZoneOffset.UTC)
}

@ReadingConverter
private class LocalDateTimeToJinstant : Converter<LocalDateTime, Jinstant> {
	override fun convert(source: LocalDateTime): Jinstant =
		source.toInstant(ZoneOffset.UTC)
}
