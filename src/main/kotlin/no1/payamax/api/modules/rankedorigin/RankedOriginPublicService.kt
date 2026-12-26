package no1.payamax.api.modules.rankedorigin

import org.springframework.stereotype.Service
import java.time.Instant as Jinstant

@Service
class RankedOriginPublicService(
	private val coreProvider: RankedOriginCoreContract,
) : RankedOriginPublicContract {
	override suspend fun changes(lastSynced: Jinstant, cursor: RankedOriginCursor?): List<RankedOriginPublicPortable> {
		return coreProvider.changes(lastSynced, cursor).map { RankedOriginPublicPortable.create(it) }
	}
}