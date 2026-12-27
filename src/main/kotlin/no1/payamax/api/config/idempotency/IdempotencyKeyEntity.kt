package no1.payamax.api.config.idempotency

import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.UniqueConstraint
import no1.payamax.api.config.r2dbc.EntityBase
import org.hibernate.annotations.ColumnDefault
import org.springframework.data.relational.core.mapping.InsertOnlyProperty
import org.springframework.data.relational.core.mapping.Table
import java.util.UUID
import jakarta.persistence.Table as JpaTable
import java.time.Instant as Jinstant

/** The key of a request that succeeded. */
@Entity
@JpaTable(
	uniqueConstraints = [
		UniqueConstraint(name = "uq__idempotency_key__global_id", columnNames = ["global_id"]),
		UniqueConstraint(name = "uq__idempotency_key__key", columnNames = ["key"]),
	],
)
@Table
class IdempotencyKeyEntity(
	@jakarta.persistence.Id
	@org.springframework.data.annotation.Id
	@ColumnDefault("nextval('id')")
	override var id: Long? = null,
	override var globalId: UUID,

	@InsertOnlyProperty
	@Column(updatable = false)
	var key: UUID,

	@InsertOnlyProperty
	@Column(updatable = false)
	override var created: Jinstant = Jinstant.now(),
	override var updated: Jinstant = created,
	override var deleted: Jinstant? = null,
) : EntityBase
