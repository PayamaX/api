package no1.payamax.api.modules.rankedorigin

import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.Parameter
import jakarta.validation.Valid
import org.springdoc.core.annotations.ParameterObject
import org.springframework.data.domain.Pageable
import org.springframework.data.web.PagedModel
import org.springframework.http.ResponseEntity
import org.springframework.security.access.annotation.Secured
import org.springframework.web.bind.annotation.*
import java.util.*

const val rankedOriginsProtectedV1controllerPrefixSingular ="/v1/protected/ranked-origin"
const val rankedOriginsProtectedV1controllerPrefixPlural ="/v1/protected/ranked-origins"

@Secured(value = ["ROLE_ADMIN"])
@RestController
class RankedOriginsProtectedV1Controller(private val protectedProvider: RankedOriginProtectedContract) {

	@Operation(operationId = "getProtectedRankedOriginByGlobalId")
	@GetMapping("$rankedOriginsProtectedV1controllerPrefixSingular/{globalId}")
	suspend fun get(
		@Parameter(description = "global id") @PathVariable("globalId") globalId: UUID,
	): ResponseEntity<RankedOriginProtectedPortable> = protectedProvider.get(globalId)?.let { return@let ResponseEntity.ok(it) } ?: ResponseEntity.noContent().build()

	@Operation(operationId = "getProtectedRankedOriginByOrigin")
	@GetMapping("$rankedOriginsProtectedV1controllerPrefixSingular/")
	suspend fun get(
		@Parameter(description = "origin") @RequestParam("origin") origin: String,
	): ResponseEntity<RankedOriginProtectedPortable> = protectedProvider.get(origin)?.let { return@let ResponseEntity.ok(it) } ?: ResponseEntity.noContent().build()

	@Operation(operationId = "getProtectedRankedOrigins")
	@GetMapping("$rankedOriginsProtectedV1controllerPrefixPlural/")
	suspend fun get(@ParameterObject filter: RankedOriginProtectedFilter, @ParameterObject pageable: Pageable): PagedModel<RankedOriginProtectedPortable> = protectedProvider.paged(filter, pageable)

	@Operation(operationId = "postProtectedRankedOrigin")
	@PostMapping("$rankedOriginsProtectedV1controllerPrefixSingular/")
	suspend fun post(@RequestBody input: RankedOriginProtectedInput): RankedOriginProtectedPortable = protectedProvider.persist(input)

	@Operation(operationId = "postProtectedRankedOrigins")
	@PostMapping("$rankedOriginsProtectedV1controllerPrefixPlural/")
	suspend fun post(@RequestBody @Valid input: RankedOriginBatchProtectedInput): List<RankedOriginProtectedPortable> = protectedProvider.persist(input)

	@Operation(operationId = "deleteProtectedRankedOrigin")
	@DeleteMapping("$rankedOriginsProtectedV1controllerPrefixSingular/{globalId}")
	suspend fun delete(@PathVariable("globalId") globalId: UUID): RankedOriginProtectedPortable = protectedProvider.delete(globalId)

	@Operation(operationId = "deleteProtectedRankedOrigins")
	@DeleteMapping("$rankedOriginsProtectedV1controllerPrefixPlural/")
	suspend fun delete(globalIds: Array<UUID>) = protectedProvider.delete(globalIds.toList())
}