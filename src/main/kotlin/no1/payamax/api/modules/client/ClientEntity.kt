package no1.payamax.api.modules.client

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

@Entity
@JpaTable(
	uniqueConstraints = [
		UniqueConstraint(name = "uq__client__global_id", columnNames = ["global_id"]),
		UniqueConstraint(name = "uq__client__name", columnNames = ["name"]),
	],
)
@Table
class ClientEntity(
	@jakarta.persistence.Id
	@org.springframework.data.annotation.Id
	@ColumnDefault("nextval('id')")
	override var id: Long? = null,
	override var globalId: UUID,

	@Column(length = 64)
	var name: String,

	@InsertOnlyProperty
	@Column(updatable = false)
	override var created: Jinstant = Jinstant.now(),
	override var updated: Jinstant = created,
	override var deleted: Jinstant? = null,
) : EntityBase
