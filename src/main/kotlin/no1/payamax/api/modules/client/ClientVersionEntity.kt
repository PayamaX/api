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

@Entity
@JpaTable(
	uniqueConstraints = [
		UniqueConstraint(name = "uq__client_version__global_id", columnNames = ["global_id"]),
		UniqueConstraint(name = "uq__client_version__version_key", columnNames = ["version_key"]),
		UniqueConstraint(name = "uq__client_version__client_id__version_code", columnNames = ["client_id", "version_code"]),
		UniqueConstraint(name = "uq__client_version__client_id__version_number", columnNames = ["client_id", "version_number"]),
	],
)
@Table
class ClientVersionEntity(
	@jakarta.persistence.Id
	@org.springframework.data.annotation.Id
	@ColumnDefault("nextval('id')")
	override var id: Long? = null,
	override var globalId: UUID,

	@Column(name = "client_id")
	@org.springframework.data.relational.core.mapping.Column("client_id")
	var clientId: Long,

	@Column(length = 64)
	var versionCode: String,
	var versionNumber: Int,

	/** Client name and version number, for example `SWAGGER#1`. */
	@Column(length = 128)
	var versionKey: String,

	@Column(length = 512)
	var downloadLink: String,
	var released: Jinstant,
	var deprecation: Jinstant?,
	var expiration: Jinstant?,

	@Column(length = 4096)
	var changes: String,

	@InsertOnlyProperty
	@Column(updatable = false)
	override var created: Jinstant = Jinstant.now(),
	override var updated: Jinstant = created,
	override var deleted: Jinstant? = null,
) : EntityBase {
	@ManyToOne
	@JoinColumn(
		name = "client_id",
		nullable = false,
		referencedColumnName = "id",
		insertable = false,
		updatable = false,
		foreignKey = ForeignKey(name = "fk__client_version__client_id"),
	)
	@org.springframework.data.annotation.Transient
	lateinit var client: ClientEntity
}
