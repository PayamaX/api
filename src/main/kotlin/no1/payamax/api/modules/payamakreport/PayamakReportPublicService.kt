package no1.payamax.api.modules.payamakreport

import no1.payamax.api.authentication.CurrentUserContract
import no1.payamax.api.modules.payamakreport.payamakreportruleprocessresult.PayamakReportRuleProcessResultEntity
import no1.payamax.api.modules.payamakreport.payamakreportruleprocessresult.PayamakReportRuleProcessResultRepository
import org.springframework.stereotype.Service
import java.util.UUID

@Service
class PayamakReportPublicService(
	private val repo: PayamakReportRepository,
	private val ruleReportRepo: PayamakReportRuleProcessResultRepository,
	private val currentUserProvider: CurrentUserContract,
) : PayamakReportPublicContract {
	override suspend fun persist(input: PayamakReportPostPublicInput, request: PayamakReportRequest) {
		val currentUserId = currentUserProvider.getId()
		for (item in input.items) {
			val entity = PayamakReportEntity(
				null,
				UUID.randomUUID(),
				PayamakReportStates.PENDING,
				item.origin,
				item.body,
				item.sha512,
				currentUserId,
				item.reporterComment,
				null,
				false,
				item.detectedDiagnostics,
				item.expectedDiagnostics,
				null,
				requestKey = request.key,
				requestIp = request.ip,
				requestClient = request.client,
				requestUserAgent = request.userAgent,
			)
			val saved = repo.save(entity)
			for (proc in item.processorsReports) {
				val entity2 = PayamakReportRuleProcessResultEntity(
					null,
					UUID.randomUUID(),
					saved.id!!,
					proc.processorName,
					proc.processorVersion,
					proc.generalRank,
					proc.userOverrideRank,
					proc.processorProvidedComment,
					proc.position,
				)
				entity2.payamakReport = saved
				ruleReportRepo.save(entity2)
			}
		}
	}
}