package no1.payamax.api.modules.rankedorigin

import io.swagger.v3.oas.annotations.Operation
import org.springdoc.core.annotations.ParameterObject
import org.springframework.security.access.prepost.PreAuthorize
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController
import java.time.Instant as Jinstant

@PreAuthorize("hasRole('USER')")
@RequestMapping("/v1/public/ranked-origins")
@RestController
class RankedOriginsPublicV1Controller(private val publicProvider: RankedOriginPublicContract)
{
	@Operation(operationId = "getPublicRankedOriginChanges")
	@GetMapping("/changes")
	suspend fun get(
		@RequestParam lastSynced: Jinstant,
		@RequestParam cursorInstant: Jinstant? = null,
		@RequestParam cursorIdentifier: Long? = null,
	): List<RankedOriginPublicPortable> = publicProvider.changes(lastSynced, RankedOriginCursor.create(cursorInstant, cursorIdentifier))
}
