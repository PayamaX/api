package no1.payamax.api.modules.payamakreport.payamakreportruleprocessresult

import java.time.Instant as Jinstant
import java.util.UUID

data class PayamakReportRuleProcessResultProtectedPortable(
	val identifier: Long,
	val globalId: UUID,
	val reportId: Long?,
	val processorName: String,
	val processorVersion: Int,
	val generalRank: Float?,
	val userOverrideRank: Float?,
	val processorProvidedComment: String?,
	val position: Int,
	val created: Jinstant,
	val updated: Jinstant,
	val deleted: Jinstant?,
) {
	companion object {
		fun create(entity: PayamakReportRuleProcessResultEntity): PayamakReportRuleProcessResultProtectedPortable = PayamakReportRuleProcessResultProtectedPortable(
			entity.id ?: throw IllegalArgumentException("entity id is null"),
			entity.globalId,
			entity.payamakReportId,
			entity.processorName,
			entity.processorVersion,
			entity.generalRank,
			entity.userOverrideRank,
			entity.processorProvidedComment,
			entity.position,
			entity.created,
			entity.updated,
			entity.deleted,
		)
	}
}