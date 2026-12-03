package no1.payamax.api.modules.rankedorigin

import java.time.Instant
import java.util.*

data class RankedOriginProtectedPortable(
	val localId: Long,
	val globalId: UUID,
	val origin: String,
	val rank: Float,
	val ownerGlobalId: UUID?,
	val position: Int,
	val comment: String?,
	val deleted: Instant?,
) {
	companion object {
		fun create(entity: RankedOriginEntity) = RankedOriginProtectedPortable(
			checkNotNull(entity.id),
			entity.globalId,
			entity.origin,
			entity.rank,
			entity.ownerGlobalId,
			entity.position,
			entity.comment,
			entity.deleted,
		)
	}
}