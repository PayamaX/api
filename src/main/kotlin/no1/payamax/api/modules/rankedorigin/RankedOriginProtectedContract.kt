package no1.payamax.api.modules.rankedorigin

import org.springframework.data.domain.Pageable
import org.springframework.data.web.PagedModel
import java.util.*

interface RankedOriginProtectedContract {
	suspend fun get(globalId: UUID): RankedOriginProtectedPortable?
	suspend fun get(origin: String): RankedOriginProtectedPortable?
	suspend fun paged(filter: RankedOriginProtectedFilter, pageable: Pageable): PagedModel<RankedOriginProtectedPortable>
	suspend fun persist(input: RankedOriginProtectedInput): RankedOriginProtectedPortable
	suspend fun persist(input: RankedOriginBatchProtectedInput): List<RankedOriginProtectedPortable>
	suspend fun delete(globalId: UUID): RankedOriginProtectedPortable
	suspend fun delete(globalIds: Collection<UUID>)
}