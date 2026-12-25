package no1.payamax.api.modules.client

import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.ForeignKey
import jakarta.persistence.JoinColumn
import jakarta.persistence.ManyToOne
import jakarta.persistence.UniqueConstraint
import no1.payamax.api.config.r2dbc.Sequenced
import org.hibernate.annotations.ColumnDefault
import org.springframework.data.relational.core.mapping.Table
import java.time.Instant
import java.util.UUID
import jakarta.persistence.Table as JpaTable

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
	var released: Instant,
	var deprecation: Instant?,
	var expiration: Instant?,

	@Column(length = 4096)
	var changes: String,
) : Sequenced {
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
