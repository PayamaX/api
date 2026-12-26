package no1.payamax.api.modules.payamakreport

import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.reactor.awaitSingle
import no1.payamax.api.config.r2dbc.Sorts
import no1.payamax.api.config.r2dbc.containsText
import no1.payamax.api.config.r2dbc.toPage
import no1.payamax.api.exceptions.EntityNotFoundException
import no1.payamax.api.exceptions.InvalidValueException
import no1.payamax.api.modules.payamakreport.payamakreportruleprocessresult.PayamakReportRuleProcessResultRepository
import org.springframework.data.domain.PageImpl
import org.springframework.data.domain.Pageable
import org.springframework.data.r2dbc.core.R2dbcEntityTemplate
import org.springframework.data.r2dbc.core.flow
import org.springframework.data.r2dbc.core.select
import org.springframework.data.relational.core.query.Criteria
import org.springframework.data.relational.core.query.Query
import org.springframework.data.web.PagedModel
import org.springframework.stereotype.Service
import java.util.*

@Service
class PayamakReportProtectedService(
	private val repo: PayamakReportRepository,
	private val ruleResultRepo: PayamakReportRuleProcessResultRepository,
	private val entityTemplate: R2dbcEntityTemplate,
	private val sorts: Sorts,
) : PayamakReportProtectedContract {
	override suspend fun paged(
		pageable: Pageable, filter: PayamakReportProtectedFilter?,
	): PagedModel<PayamakReportProtectedPortable> {
		sorts.require(pageable, PayamakReportEntity::class.java)
		val query = query(filter)
		val total = entityTemplate.count(query, PayamakReportEntity::class.java).awaitSingle()
		val page = entityTemplate.select<PayamakReportEntity>().matching(query.with(pageable)).flow().toPage(pageable, total).map { PayamakReportProtectedPortable.create(it) }
		return PagedModel(page)
	}

	override suspend fun origins(origin: String?, pageable: Pageable): PagedModel<PayamakReportOriginProtectedPortable> {
		val sort = originSort(pageable)
		val filter = origin?.takeIf { it.isNotBlank() } ?: ""
		val total = repo.countOrigins(filter)
		val rows = repo.findOrigins(filter, sort.first, sort.second, pageable.pageSize, pageable.offset)
		return PagedModel(PageImpl(rows.map { PayamakReportOriginProtectedPortable.create(it) }, pageable, total))
	}

	override suspend fun single(globalId: UUID): PayamakReportProtectedPortable {
		val entity = repo.findByGlobalId(globalId) ?: throw EntityNotFoundException(PayamakReportEntity::class.java, globalId)

		return PayamakReportProtectedPortable.create(entity)
	}

	override suspend fun delete(globalId: UUID): PayamakReportProtectedPortable {
		val entity = repo.findByGlobalId(globalId) ?: throw EntityNotFoundException(PayamakReportEntity::class.java, globalId)
		val processorResults = ruleResultRepo.findAllByPayamakReportId(entity.id!!)
		if (processorResults.isNotEmpty()) {
			ruleResultRepo.deleteAll(processorResults)
		}
		repo.delete(entity)
		return PayamakReportProtectedPortable.create(entity)
	}

	override suspend fun delete(globalIds: List<UUID>) {
		if (globalIds.isEmpty()) {
			throw InvalidValueException("GlobalIds is empty")
		}
		val entities = repo.findByGlobalIdIn(globalIds)
		if (entities.isEmpty()) {
			throw InvalidValueException("No entity found with ids ${globalIds.toTypedArray().contentToString()}")
		}
		val processorResults = ruleResultRepo.findAllByPayamakReportIdIn(entities.map { it.id!! })
		if (processorResults.isNotEmpty()) {
			ruleResultRepo.deleteAll(processorResults)
		}
		repo.deleteAll(entities)
	}

	override suspend fun update(
		globalId: UUID, input: PayamakReportPutProtectedInput,
	): PayamakReportProtectedPortable {
		val entity = repo.findByGlobalId(globalId) ?: throw EntityNotFoundException(PayamakReportEntity::class.java, globalId)
		entity.reviewerComment = input.reviewerComment
		entity.decidedDiagnostics = input.decidedDiagnostics
		entity.state = PayamakReportStates.REVIEWED
		repo.save(entity)
		return PayamakReportProtectedPortable.create(entity)
	}

	override suspend fun update(input: PayamakReportBatchPutProtectedInput): List<PayamakReportProtectedPortable> {
		val ids = input.globalIds.distinct()
		if (ids.isEmpty()) {
			throw InvalidValueException("GlobalIds is empty")
		}
		val found = repo.findByGlobalIdIn(ids).associateBy { it.globalId }
		val missing = ids.filter { it !in found }
		if (missing.isNotEmpty()) {
			throw InvalidValueException("No entity found with ids ${missing.toTypedArray().contentToString()}")
		}
		val entities = ids.map { found.getValue(it) }
		for (entity in entities) {
			entity.reviewerComment = input.reviewerComment
			entity.decidedDiagnostics = input.decidedDiagnostics
			entity.state = PayamakReportStates.REVIEWED
		}
		repo.saveAll(entities).collect()
		return entities.map { PayamakReportProtectedPortable.create(it) }
	}

	override suspend fun flag(globalId: UUID, flagged: Boolean): PayamakReportProtectedPortable {
		val entity = repo.findByGlobalId(globalId) ?: throw EntityNotFoundException(PayamakReportEntity::class.java, globalId)
		if (entity.flagged == flagged) {
			return PayamakReportProtectedPortable.create(entity)
		}
		entity.flagged = flagged
		repo.save(entity)
		return PayamakReportProtectedPortable.create(entity)
	}

	override suspend fun postpone(globalId: UUID): PayamakReportProtectedPortable {
		val entity = repo.findByGlobalId(globalId) ?: throw EntityNotFoundException(PayamakReportEntity::class.java, globalId)
		if (entity.state == PayamakReportStates.POSTPONED) {
			return PayamakReportProtectedPortable.create(entity)
		}
		entity.state = PayamakReportStates.POSTPONED
		repo.save(entity)
		return PayamakReportProtectedPortable.create(entity)
	}

	private fun originSort(pageable: Pageable): Pair<String, String> {
		if (pageable.sort.isUnsorted) {
			return "" to "ASC"
		}
		val orders = pageable.sort.toList()
		if (orders.size != 1) {
			throw InvalidValueException("Only one sort property is supported.")
		}
		val order = orders.first()
		if (order.property !in setOf("origin", "spamCount", "usefulCount", "importantCount")) {
			throw InvalidValueException("Invalid sort property '${order.property}'.")
		}
		return order.property to if (order.isDescending) "DESC" else "ASC"
	}

	private fun query(filter: PayamakReportProtectedFilter?): Query {
		if (filter == null) {
			return Query.empty()
		}
		val criteria = buildList {
			if (filter.state?.isNotEmpty() ?: false) {
				add(Criteria.where("state").`in`(filter.state))
			}
			if (filter.globalId != null) {
				add(Criteria.where("globalId").`is`(filter.globalId))
			}
			if (!filter.origin.isNullOrBlank()) {
				add(Criteria.where("origin").containsText(filter.origin))
			}
			if (filter.flagged != null) {
				add(Criteria.where("flagged").`is`(filter.flagged))
			}
			if (filter.equalDiagnostics != null) {
				add(Criteria.where("isExpectedEqualsDetected").`is`(filter.equalDiagnostics))
			}
		}
		return Query.query(Criteria.from(criteria))
	}
}
