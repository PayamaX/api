package no1.payamax.api.config.idempotency

import no1.payamax.api.exceptions.SuperException
import org.springframework.http.HttpStatus
import java.util.UUID

/** A request with this key succeeded before. A client that sent its request again can treat it as done. */
class IdempotencyKeyUsedException(key: UUID, cause: Throwable) :
	SuperException(HttpStatus.CONFLICT, "Idempotency key `$key` is already used.", cause)
