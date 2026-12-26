package no1.payamax.api.modules.client

import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.ForeignKey
import jakarta.persistence.JoinColumn
import jakarta.persistence.ManyToOne
import jakarta.persistence.UniqueConstraint
import no1.payamax.api.config.r2dbc.EntityBase
import org.hibernate.annotations.ColumnDefault
import org.springframework.data.relational.core.mapping.InsertOnlyProperty
import org.springframework.data.relational.core.mapping.Table
import java.util.UUID
import jakarta.persistence.Table as JpaTable
import java.time.Instant as Jinstant

/** An endpoints version, the 1 in `/v1/`, that a client version may call. */
@Entity
@JpaTable(
	uniqueConstraints = [
		UniqueConstraint(name = "uq__client_version_endpoints__global_id", columnNames = ["global_id"]),
		UniqueConstraint(
			name = "uq__client_version_endpoints__version_id__endpoints",
			columnNames = ["client_version_id", "endpoints_version"],
		),
	],
)
@Table
class ClientVersionEndpointsEntity(
	@jakarta.persistence.Id
	@org.springframework.data.annotation.Id
	@ColumnDefault("nextval('id')")
	override var id: Long? = null,
	override var globalId: UUID,

	@Column(name = "client_version_id")
	@org.springframework.data.relational.core.mapping.Column("client_version_id")
	var clientVersionId: Long,
	var endpointsVersion: Int,

	@InsertOnlyProperty
	@Column(updatable = false)
	override var created: Jinstant = Jinstant.now(),
	override var updated: Jinstant = created,
	override var deleted: Jinstant? = null,
) : EntityBase {
	@ManyToOne
	@JoinColumn(
		name = "client_version_id",
		nullable = false,
		referencedColumnName = "id",
		insertable = false,
		updatable = false,
		foreignKey = ForeignKey(name = "fk__client_version_endpoints__client_version_id"),
	)
	@org.springframework.data.annotation.Transient
	lateinit var clientVersion: ClientVersionEntity
}
