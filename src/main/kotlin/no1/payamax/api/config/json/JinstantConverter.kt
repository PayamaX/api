package no1.payamax.api.config.json

import org.springframework.core.convert.converter.Converter
import org.springframework.stereotype.Component
import java.time.Instant as Jinstant

@Component
class JinstantConverter : Converter<String, Jinstant> {
	override fun convert(source: String): Jinstant =
		JinstantJson.parse(source)
			?: throw IllegalArgumentException("Instant must use the seconds.nanos form, such as 2234.567890000")
}
