package no1.payamax.api.modules.rankedorigin

import kotlinx.coroutines.flow.Flow
import org.springframework.data.domain.Pageable
import org.springframework.data.repository.kotlin.CoroutineCrudRepository
import org.springframework.stereotype.Repository
import java.util.*
import java.time.Instant as Jinstant

@Repository
interface RankedOriginRepository : CoroutineCrudRepository<RankedOriginEntity, Long> {
	suspend fun findByDeletedNull(pageable: Pageable): Flow<RankedOriginEntity>
	suspend fun countByDeletedNull(): Long
	suspend fun findOneByOrigin(origin: String): RankedOriginEntity?
	suspend fun findAllByOriginIn(origins: Collection<String>): List<RankedOriginEntity>
	suspend fun findOneByGlobalId(globalId: UUID): RankedOriginEntity?
	suspend fun findAllByGlobalIdIn(globalIds: Collection<UUID>): List<RankedOriginEntity>
}
