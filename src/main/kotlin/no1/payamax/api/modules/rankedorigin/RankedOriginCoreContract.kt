package no1.payamax.api.modules.rankedorigin

import java.time.Instant as Jinstant


interface RankedOriginCoreContract {
	suspend fun persist(input: RankedOriginCoreInput): RankedOriginEntity
	suspend fun persist(inputs: List<RankedOriginCoreInput>): List<RankedOriginEntity>
	suspend fun changes(lastSynced: Jinstant, cursor: RankedOriginCursor?): List<RankedOriginEntity>
}