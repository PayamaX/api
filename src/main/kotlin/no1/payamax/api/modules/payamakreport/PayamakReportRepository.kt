package no1.payamax.api.modules.payamakreport

import org.springframework.data.r2dbc.repository.Query
import org.springframework.data.repository.kotlin.CoroutineCrudRepository
import org.springframework.stereotype.Repository
import java.util.UUID

@Repository
interface PayamakReportRepository : CoroutineCrudRepository<PayamakReportEntity, Long> {
	suspend fun findByGlobalId(globalId: UUID): PayamakReportEntity?
	suspend fun findByGlobalIdIn(globalId: List<UUID>): List<PayamakReportEntity>

	@Query(
		"""
		SELECT pr.origin AS origin,
		       COUNT(*) FILTER (WHERE pr.decided_diagnostics = 'Spam') AS spam_count,
		       COUNT(*) FILTER (WHERE pr.decided_diagnostics = 'Useful') AS useful_count,
		       COUNT(*) FILTER (WHERE pr.decided_diagnostics = 'Important') AS important_count,
		       ro.id AS ranked_origin_local_id,
		       ro.global_id AS ranked_origin_global_id,
		       ro.rank AS ranked_origin_rank,
		       ro.owner_global_id AS ranked_origin_owner_global_id,
		       ro.position AS ranked_origin_position,
		       ro.comment AS ranked_origin_comment
		FROM payamak_report pr
		LEFT JOIN ranked_origin ro ON ro.origin = pr.origin AND ro.deleted IS NULL
		WHERE (:origin = '' OR pr.origin = :origin)
		GROUP BY pr.origin, ro.id, ro.global_id, ro.rank, ro.owner_global_id, ro.position, ro.comment
		ORDER BY pr.origin
		"""
	)
	suspend fun findOriginSummaries(origin: String): List<PayamakReportOriginCorePortable>
}