package no1.payamax.api.config.idempotency

import org.springframework.data.repository.reactive.ReactiveCrudRepository
import org.springframework.stereotype.Repository

/** Not a coroutine repository, because [IdempotencyInterceptor] works on publishers. */
@Repository
interface IdempotencyKeyRepository : ReactiveCrudRepository<IdempotencyKeyEntity, Long>
