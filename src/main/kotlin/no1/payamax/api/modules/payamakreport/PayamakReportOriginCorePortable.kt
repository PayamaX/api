package no1.payamax.api.modules.payamakreport

import java.time.Instant
import java.util.UUID

class PayamakReportOriginCorePortable(
	val origin: String,
	val spamCount: Long,
	val usefulCount: Long,
	val importantCount: Long,
	val rankedOriginLocalId: Long?,
	val rankedOriginGlobalId: UUID?,
	val rankedOriginRank: Float?,
	val rankedOriginOwnerGlobalId: UUID?,
	val rankedOriginPosition: Int?,
	val rankedOriginComment: String?,
	val rankedOriginDeleted: Instant?,
)
