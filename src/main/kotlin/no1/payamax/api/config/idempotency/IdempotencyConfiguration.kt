package no1.payamax.api.config.idempotency

import io.swagger.v3.oas.models.media.UUIDSchema
import io.swagger.v3.oas.models.parameters.HeaderParameter
import org.springdoc.core.customizers.GlobalOperationCustomizer
import org.springframework.aop.support.StaticMethodMatcherPointcutAdvisor
import org.springframework.beans.factory.ObjectProvider
import org.springframework.beans.factory.config.BeanDefinition
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.context.annotation.Role
import org.springframework.core.annotation.AnnotatedElementUtils
import org.springframework.transaction.reactive.TransactionalOperator
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestMethod
import org.springframework.web.bind.annotation.RestController
import java.lang.reflect.Method
import java.util.UUID

@Configuration
class IdempotencyConfiguration {
	/**
	 * Documents the header as required on every operation that uses it, prefilled with a new key so
	 * Swagger UI can call the API. The docs are not cached, so each load gets other keys.
	 */
	@Bean
	fun idempotencyHeader(): GlobalOperationCustomizer = GlobalOperationCustomizer { operation, handler ->
		if (handler.method.changesSomething()) {
			operation.parameters?.removeIf { it.name == IDEMPOTENCY_HEADER }
			val schema = UUIDSchema()
			schema.setDefault(UUID.randomUUID())
			operation.addParametersItem(HeaderParameter().name(IDEMPOTENCY_HEADER).required(true).schema(schema))
		}
		operation
	}

	companion object {
		/** Static, because proxies are made from it before most other beans exist. Runs after the access checks. */
		@Bean
		@JvmStatic
		@Role(BeanDefinition.ROLE_INFRASTRUCTURE)
		fun idempotencyAdvisor(
			keys: ObjectProvider<IdempotencyKeyRepository>,
			transaction: ObjectProvider<TransactionalOperator>,
		): IdempotencyAdvisor = IdempotencyAdvisor(IdempotencyInterceptor(keys, transaction))
	}
}

/** Selects the controller functions that handle POST, PUT, PATCH, and DELETE requests. */
class IdempotencyAdvisor(interceptor: IdempotencyInterceptor) : StaticMethodMatcherPointcutAdvisor(interceptor) {
	override fun matches(method: Method, targetClass: Class<*>): Boolean =
		AnnotatedElementUtils.hasAnnotation(targetClass, RestController::class.java) && method.changesSomething()
}

private val changingMethods = setOf(RequestMethod.POST, RequestMethod.PUT, RequestMethod.PATCH, RequestMethod.DELETE)

private fun Method.changesSomething(): Boolean =
	AnnotatedElementUtils.findMergedAnnotation(this, RequestMapping::class.java)?.method?.any { it in changingMethods } == true
