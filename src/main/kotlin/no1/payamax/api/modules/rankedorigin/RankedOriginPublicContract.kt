package no1.payamax.api.modules.rankedorigin

import java.time.Instant as Jinstant

interface RankedOriginPublicContract {
	suspend fun changes(lastSynced: Jinstant, cursor: RankedOriginCursor?): List<RankedOriginPublicPortable>
}