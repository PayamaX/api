package no1.payamax.api.config.r2dbc

import jakarta.persistence.AttributeConverter
import org.springframework.core.convert.converter.Converter
import org.springframework.data.convert.ReadingConverter
import org.springframework.data.convert.WritingConverter
import java.time.LocalDateTime
import java.time.ZoneOffset
import kotlin.time.toJavaInstant
import kotlin.time.toKotlinInstant
import kotlin.time.Instant as Kinstant

internal val kinstantConverters: List<Converter<*, *>> = listOf(
	KinstantToLocalDateTime(),
	LocalDateTimeToKinstant(),
)

@WritingConverter
private class KinstantToLocalDateTime : Converter<Kinstant, LocalDateTime> {
	override fun convert(source: Kinstant): LocalDateTime = source.toUtc()
}

@ReadingConverter
private class LocalDateTimeToKinstant : Converter<LocalDateTime, Kinstant> {
	override fun convert(source: LocalDateTime): Kinstant = source.toKinstant()
}

/**
 * Gives a [Kinstant] entity field a `timestamp` column in generated migrations. Hibernate does not
 * know the type and would use a binary column, so every such field needs
 * `@Convert(converter = KinstantAttributeConverter::class)`.
 */
class KinstantAttributeConverter : AttributeConverter<Kinstant, LocalDateTime> {
	override fun convertToDatabaseColumn(attribute: Kinstant?): LocalDateTime? = attribute?.toUtc()

	override fun convertToEntityAttribute(dbData: LocalDateTime?): Kinstant? = dbData?.toKinstant()
}

private fun Kinstant.toUtc(): LocalDateTime = LocalDateTime.ofInstant(toJavaInstant(), ZoneOffset.UTC)

private fun LocalDateTime.toKinstant(): Kinstant = toInstant(ZoneOffset.UTC).toKotlinInstant()
