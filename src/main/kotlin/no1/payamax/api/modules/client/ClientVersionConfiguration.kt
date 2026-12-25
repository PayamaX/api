package no1.payamax.api.modules.client

import io.swagger.v3.oas.models.media.StringSchema
import io.swagger.v3.oas.models.parameters.HeaderParameter
import org.springdoc.core.customizers.GlobalOperationCustomizer
import org.springframework.boot.context.properties.EnableConfigurationProperties
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration

@Configuration
@EnableConfigurationProperties(ClientProperties::class)
class ClientVersionConfiguration {
	/** Documents the header as required on every operation, prefilled so Swagger UI can call the API. */
	@Bean
	fun clientVersionHeader(): GlobalOperationCustomizer = GlobalOperationCustomizer { operation, _ ->
		operation.addParametersItem(
			HeaderParameter()
				.name(CLIENT_VERSION_HEADER)
				.required(true)
				.schema(StringSchema()._default(SWAGGER_CLIENT_VERSION)),
		)
	}

	private companion object {
		const val SWAGGER_CLIENT_VERSION = "SWAGGER#1"
	}
}
