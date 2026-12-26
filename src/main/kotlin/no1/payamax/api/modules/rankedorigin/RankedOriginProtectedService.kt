package no1.payamax.api.modules.rankedorigin

import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.reactor.awaitSingle
import no1.payamax.api.commons.isUsable
import no1.payamax.api.config.r2dbc.Sorts
import no1.payamax.api.config.r2dbc.containsText
import no1.payamax.api.config.r2dbc.toPage
import no1.payamax.api.exceptions.EntityNotFoundException
import no1.payamax.api.modules.payamakreport.PayamakReportEntity
import no1.payamax.api.modules.payamakreport.PayamakReportProtectedFilter
import no1.payamax.api.modules.payamakreport.PayamakReportProtectedPortable
import org.springframework.data.domain.Pageable
import org.springframework.data.r2dbc.core.R2dbcEntityTemplate
import org.springframework.data.r2dbc.core.flow
import org.springframework.data.r2dbc.core.select
import org.springframework.data.relational.core.query.Criteria
import org.springframework.data.relational.core.query.Query
import org.springframework.data.web.PagedModel
import org.springframework.stereotype.Service
import java.time.Instant as Jinstant
import java.util.*

@Service
class RankedOriginProtectedService(
	private val coreProvider: RankedOriginCoreContract,
	private val repository: RankedOriginRepository,
	private val entityTemplate: R2dbcEntityTemplate,
	private val sorts: Sorts,
) : RankedOriginProtectedContract {

	override suspend fun get(globalId: UUID): RankedOriginProtectedPortable? {
		val entity = repository.findOneByGlobalId(globalId)
		return entity?.let { RankedOriginProtectedPortable.create(it) }
	}

	override suspend fun get(origin: String): RankedOriginProtectedPortable? {
		val entity = repository.findOneByOrigin(origin)
		return entity?.let { RankedOriginProtectedPortable.create(it) }
	}

	override suspend fun paged(filter: RankedOriginProtectedFilter, pageable: Pageable): PagedModel<RankedOriginProtectedPortable> {
		sorts.require(pageable, RankedOriginEntity::class.java)
		val query = query(filter)
		val total = entityTemplate.count(query, RankedOriginEntity::class.java).awaitSingle()
		val page = entityTemplate
			.select<RankedOriginEntity>()
			.matching(query.with(pageable))
			.flow()
			.toPage(pageable, total).map { RankedOriginProtectedPortable.create(it) }
		return PagedModel(page)
	}

	override suspend fun persist(input: RankedOriginProtectedInput): RankedOriginProtectedPortable {
		return RankedOriginProtectedPortable.create(coreProvider.persist(coreInput(input)))
	}

	override suspend fun persist(input: RankedOriginBatchProtectedInput): List<RankedOriginProtectedPortable> {
		return coreProvider.persist(input.items.map(::coreInput)).map { RankedOriginProtectedPortable.create(it) }
	}

	override suspend fun delete(globalId: UUID): RankedOriginProtectedPortable {
		val now = Jinstant.now()
		val item = repository.findOneByGlobalId(globalId) ?: throw EntityNotFoundException(RankedOriginEntity::class.java, globalId)
		item.updated = now
		item.deleted = now
		repository.save(item)
		return RankedOriginProtectedPortable.create(item)
	}

	override suspend fun delete(globalIds: Collection<UUID>) {
		val now = Jinstant.now()
		val items = repository.findAllByGlobalIdIn(globalIds)
		for (item in items) {
			item.updated = now
			item.deleted = now
		}
		repository.saveAll(items).collect()
	}

	private fun coreInput(input: RankedOriginProtectedInput) = RankedOriginCoreInput(
		input.origin,
		input.rank,
		input.ownerGlobalId,
		input.position,
		input.comment,
	)

	private fun query(filter: RankedOriginProtectedFilter?): Query {
		if (filter == null) {
			return Query.empty()
		}
		val criteria = buildList {
			if (filter.origin.isUsable()) {
				add(Criteria.where("origin").containsText(filter.origin!!))
			}
		}
		return Query.query(Criteria.from(criteria))
	}
}