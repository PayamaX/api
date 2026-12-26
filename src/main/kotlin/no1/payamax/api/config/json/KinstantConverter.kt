package no1.payamax.api.config.json

import org.springframework.core.convert.converter.Converter
import org.springframework.stereotype.Component
import kotlin.time.Instant as Kinstant

@Component
class KinstantConverter : Converter<String, Kinstant> {
	override fun convert(source: String): Kinstant =
		KinstantJson.parse(source)
			?: throw IllegalArgumentException("Instant must use the seconds.nanos form, such as 2234.567890000")
}
