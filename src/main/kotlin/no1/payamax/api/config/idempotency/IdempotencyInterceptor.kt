package no1.payamax.api.config.idempotency

import no1.payamax.api.exceptions.InvalidValueException
import org.aopalliance.intercept.MethodInterceptor
import org.aopalliance.intercept.MethodInvocation
import org.springframework.beans.factory.ObjectProvider
import org.springframework.dao.DuplicateKeyException
import org.springframework.security.core.context.SecurityContext
import org.springframework.security.core.context.SecurityContextHolder
import org.springframework.transaction.reactive.TransactionalOperator
import org.springframework.web.context.request.RequestContextHolder
import org.springframework.web.context.request.ServletRequestAttributes
import reactor.core.publisher.Mono
import java.util.UUID

/**
 * Request header with a key that the client makes for each request that changes something. Sending
 * the request again with the same key does not repeat the change.
 */
const val IDEMPOTENCY_HEADER = "idempotency"

/**
 * Runs a suspending controller function once per idempotency key. The key is stored in the same
 * transaction as the changes of the function, so a request that fails can be sent again with its
 * key, and of two equal requests at the same time the second waits for the first.
 *
 * A request without a key is not checked, because older clients do not send one.
 */
class IdempotencyInterceptor(
	private val keys: ObjectProvider<IdempotencyKeyRepository>,
	private val transaction: ObjectProvider<TransactionalOperator>,
) : MethodInterceptor {
	override fun invoke(invocation: MethodInvocation): Any? {
		val key = requestKey() ?: return invocation.proceed()
		val security = SecurityContextHolder.getContext()
		// Spring turns a suspending function into a Mono for interceptors.
		val function = Mono.defer {
			@Suppress("UNCHECKED_CAST")
			invocation.proceed() as Mono<Any>
		}
		return transaction.getObject().transactional(use(key).then(function.startedBy(security)))
	}

	private fun requestKey(): UUID? {
		val request = (RequestContextHolder.getRequestAttributes() as? ServletRequestAttributes)?.request
		val value = request?.getHeader(IDEMPOTENCY_HEADER)?.trim()
		if (value.isNullOrEmpty()) return null
		return runCatching { UUID.fromString(value) }.getOrNull()
			?: throw InvalidValueException("Header `$IDEMPOTENCY_HEADER` must be a UUID.")
	}

	private fun use(key: UUID): Mono<IdempotencyKeyEntity> =
		Mono.defer { keys.getObject().save(IdempotencyKeyEntity(globalId = UUID.randomUUID(), key = key)) }
			.onErrorMap(DuplicateKeyException::class.java) { IdempotencyKeyUsedException(key, it) }

	/**
	 * Storing the key moves to a database thread, which does not know the user. This sets the user
	 * there until the function first suspends, as on the request thread.
	 */
	private fun <T : Any> Mono<T>.startedBy(user: SecurityContext): Mono<T> = Mono.from { subscriber ->
		SecurityContextHolder.setContext(user)
		try {
			subscribe(subscriber)
		} finally {
			SecurityContextHolder.clearContext()
		}
	}
}
