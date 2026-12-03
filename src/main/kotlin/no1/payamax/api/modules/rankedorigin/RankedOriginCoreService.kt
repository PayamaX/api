package no1.payamax.api.modules.rankedorigin

import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.toList
import no1.payamax.api.exceptions.EntityNotFoundException
import no1.payamax.api.exceptions.InvalidValueException
import org.springframework.data.domain.Sort
import org.springframework.data.r2dbc.core.R2dbcEntityTemplate
import org.springframework.data.r2dbc.core.flow
import org.springframework.data.r2dbc.core.select
import org.springframework.data.relational.core.query.Criteria
import org.springframework.data.relational.core.query.Query
import org.springframework.stereotype.Service
import java.time.Instant
import java.util.*

@Service
class RankedOriginCoreService(
	private val repository: RankedOriginRepository, private val entityTemplate: R2dbcEntityTemplate
) : RankedOriginCoreContract {
	override suspend fun persist(input: RankedOriginCoreInput): RankedOriginEntity {
		if (input.rank !in 0.0..1.0) {
			throw InvalidValueException("Rank must be between 0 and 1.")
		}
		val now = Instant.now()
		val persisted = repository.findOneByOrigin(input.origin)
		return repository.save(assign(input, persisted, now))
	}

	override suspend fun persist(inputs: List<RankedOriginCoreInput>): List<RankedOriginEntity> {
		if (inputs.isEmpty()) {
			throw InvalidValueException("Items is empty")
		}
		if (inputs.any { it.rank !in 0.0..1.0 }) {
			throw InvalidValueException("Rank must be between 0 and 1.")
		}
		val byOrigin = mutableMapOf<String, RankedOriginEntity>()
		for (entity in repository.findAllByOriginIn(inputs.map { it.origin }.distinct())) {
			byOrigin[entity.origin] = entity
		}
		val now = Instant.now()
		val applied = ArrayList<RankedOriginEntity>(inputs.size)
		for (input in inputs) {
			val persisted = byOrigin[input.origin]
			val entity = assign(input, persisted, now)
			byOrigin[entity.origin] = entity
			applied += entity
		}
		repository.saveAll(applied.distinct()).collect()
		return applied
	}

	private fun assign(input: RankedOriginCoreInput, persisted: RankedOriginEntity?, now: Instant): RankedOriginEntity {
		if (persisted != null) {
			persisted.updated = now
			persisted.deleted = null
			persisted.origin = input.origin
			persisted.rank = input.rank
			persisted.ownerGlobalId = input.ownerGlobalId
			persisted.position = input.position
			persisted.comment = input.comment
			return persisted
		}
		return RankedOriginEntity(
			null,
			UUID.randomUUID(),
			now,
			null,
			input.origin,
			input.rank,
			input.ownerGlobalId,
			input.position,
			input.comment,
		)
	}

	override suspend fun changes(lastSynced: Instant, cursor: RankedOriginCursor?): List<RankedOriginEntity> {
		val criteria = if (cursor == null) {
			Criteria.where("updated").greaterThan(lastSynced)
		} else {
			Criteria.where("updated").greaterThan(cursor.updated).or(
				Criteria.where("updated").`is`(cursor.updated).and("id").greaterThan(cursor.identifier)
			)
		}
		return entityTemplate.select<RankedOriginEntity>().matching(
			Query.query(criteria).sort(Sort.by(Sort.Order.asc("updated"), Sort.Order.asc("id"))).limit(1000),
		).flow().toList()
	}
}