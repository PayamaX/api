package no1.payamax.api.modules.payamakreport

import no1.payamax.api.modules.rankedorigin.RankedOriginProtectedPortable

class PayamakReportOriginProtectedPortable(
	val origin: String,
	val spamCount: Long,
	val usefulCount: Long,
	val importantCount: Long,
	val rankedOrigin: RankedOriginProtectedPortable?,
) {
	companion object {
		fun create(row: PayamakReportOriginCorePortable) = PayamakReportOriginProtectedPortable(
			row.origin,
			row.spamCount,
			row.usefulCount,
			row.importantCount,
			row.rankedOriginLocalId?.let { localId ->
				RankedOriginProtectedPortable(
					localId,
					checkNotNull(row.rankedOriginGlobalId),
					row.origin,
					checkNotNull(row.rankedOriginRank),
					row.rankedOriginOwnerGlobalId,
					checkNotNull(row.rankedOriginPosition),
					row.rankedOriginComment,
					checkNotNull(row.rankedOriginCreated),
					checkNotNull(row.rankedOriginUpdated),
					row.rankedOriginDeleted,
				)
			},
		)
	}
}
