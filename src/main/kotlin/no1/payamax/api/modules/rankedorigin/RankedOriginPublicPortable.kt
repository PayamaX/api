package no1.payamax.api.modules.rankedorigin

import java.time.Instant as Jinstant
import java.util.UUID

data class RankedOriginPublicPortable(
	val identifier: Long,
	val globalId: UUID,
	val created: Jinstant,
	val updated: Jinstant,
	val deleted: Jinstant?,
	val origin: String,
	val rank: Float,
	val position: Int,
	val comment: String?,
) {
	companion object {
		fun create(entity: RankedOriginEntity) = RankedOriginPublicPortable(
			entity.id ?: throw IllegalStateException("No id"),
			entity.globalId,
			entity.created,
			entity.updated,
			entity.deleted,
			entity.origin,
			entity.rank,
			entity.position,
			entity.comment,
		)
	}
}