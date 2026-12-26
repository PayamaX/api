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
		SELECT origin,
		       spam_count,
		       useful_count,
		       important_count,
		       ranked_origin_local_id,
		       ranked_origin_global_id,
		       ranked_origin_rank,
		       ranked_origin_owner_global_id,
		       ranked_origin_position,
		       ranked_origin_comment,
		       ranked_origin_created,
		       ranked_origin_updated,
		       ranked_origin_deleted
		FROM (
		    SELECT pr.origin AS origin,
		           COUNT(*) FILTER (WHERE pr.expected_diagnostics = 'Spam') AS spam_count,
		           COUNT(*) FILTER (WHERE pr.expected_diagnostics = 'Useful') AS useful_count,
		           COUNT(*) FILTER (WHERE pr.expected_diagnostics = 'Important') AS important_count,
		           ro.id AS ranked_origin_local_id,
		           ro.global_id AS ranked_origin_global_id,
		           ro.rank AS ranked_origin_rank,
		           ro.owner_global_id AS ranked_origin_owner_global_id,
		           ro.position AS ranked_origin_position,
		           ro.comment AS ranked_origin_comment,
		           ro.created AS ranked_origin_created,
		           ro.updated AS ranked_origin_updated,
		           ro.deleted AS ranked_origin_deleted
		    FROM payamak_report pr
		    LEFT JOIN ranked_origin ro ON ro.origin = pr.origin AND ro.deleted IS NULL
		    WHERE (:origin = '' OR strpos(upper(pr.origin), upper(:origin)) > 0)
		    GROUP BY pr.origin, ro.id, ro.global_id, ro.rank, ro.owner_global_id, ro.position, ro.comment, ro.created, ro.updated, ro.deleted
		) summary
		ORDER BY
		    CASE WHEN :sortProperty = 'spamCount' AND :sortDirection = 'ASC' THEN spam_count END ASC,
		    CASE WHEN :sortProperty = 'spamCount' AND :sortDirection = 'DESC' THEN spam_count END DESC,
		    CASE WHEN :sortProperty = 'usefulCount' AND :sortDirection = 'ASC' THEN useful_count END ASC,
		    CASE WHEN :sortProperty = 'usefulCount' AND :sortDirection = 'DESC' THEN useful_count END DESC,
		    CASE WHEN :sortProperty = 'importantCount' AND :sortDirection = 'ASC' THEN important_count END ASC,
		    CASE WHEN :sortProperty = 'importantCount' AND :sortDirection = 'DESC' THEN important_count END DESC,
		    CASE WHEN :sortProperty = 'origin' AND :sortDirection = 'DESC' THEN origin END DESC,
		    origin ASC
		LIMIT :pageSize OFFSET :pageOffset
		"""
	)
	suspend fun findOrigins(origin: String, sortProperty: String, sortDirection: String, pageSize: Int, pageOffset: Long): List<PayamakReportOriginCorePortable>

	@Query(
		"""
		SELECT COUNT(*)
		FROM (
		    SELECT pr.origin
		    FROM payamak_report pr
		    LEFT JOIN ranked_origin ro ON ro.origin = pr.origin AND ro.deleted IS NULL
		    WHERE (:origin = '' OR strpos(upper(pr.origin), upper(:origin)) > 0)
		    GROUP BY pr.origin, ro.id, ro.global_id, ro.rank, ro.owner_global_id, ro.position, ro.comment, ro.created, ro.updated, ro.deleted
		) summary
		"""
	)
	suspend fun countOrigins(origin: String): Long
}