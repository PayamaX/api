package no1.payamax.api.modules.payamakreport

import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.EnumType
import jakarta.persistence.Enumerated
import jakarta.persistence.Index
import jakarta.persistence.UniqueConstraint
import no1.payamax.api.config.r2dbc.EntityBase
import org.hibernate.annotations.ColumnDefault
import org.springframework.data.annotation.ReadOnlyProperty
import org.springframework.data.relational.core.mapping.InsertOnlyProperty
import org.springframework.data.relational.core.mapping.Table
import java.time.Instant as Jinstant
import java.util.UUID
import jakarta.persistence.Id as JpaId
import jakarta.persistence.Table as JpaTable
import org.springframework.data.annotation.Id as SpgId

@Entity
@JpaTable(
	uniqueConstraints = [UniqueConstraint(name = "uq__payamak_report__global_id", columnNames = ["global_id"])],
	indexes = [
		Index("ix__payamak_report__state", columnList = "state"),
		Index("ix__payamak_report__origin", columnList = "origin"),
		Index("ix__payamak_report__flagged", columnList = "flagged"),
	],
)
@Table
class PayamakReportEntity(
	@JpaId
	@SpgId
	@ColumnDefault("nextval('id')")
	override var id: Long? = null,
	override var globalId: UUID,
	@Enumerated(EnumType.STRING) var state: PayamakReportStates,

	@Column(length = 32)
	var origin: String,

	@Column(length = 4096)
	var body: String?,

	@Column(length = 128)
	var sha512: String?,
	var reporterUserGlobalId: UUID?,

	@Column(length = 4096)
	var reporterComment: String?,

	@Column(length = 4096)
	var reviewerComment: String?,

	var flagged: Boolean,
	@Enumerated(EnumType.STRING) var detectedDiagnostics: PayamakReportDiagnostics,
	@Enumerated(EnumType.STRING) var expectedDiagnostics: PayamakReportDiagnostics?,
	@Enumerated(EnumType.STRING) var decidedDiagnostics: PayamakReportDiagnostics?,

	/** Shared by the reports of one request. */
	@InsertOnlyProperty
	@Column(updatable = false)
	var requestKey: UUID,

	/**
	 * PostgreSQL generated column:
	 * `expected_diagnostics IS NOT DISTINCT FROM detected_diagnostics`
	 */
	@ReadOnlyProperty
	@Column(insertable = false, updatable = false)
	var isExpectedEqualsDetected: Boolean = false,

	/** See [PayamakReportRequest]. The values below are null when the report was stored before they were recorded. */
	@InsertOnlyProperty
	@Column(length = PayamakReportRequest.IP_LENGTH, updatable = false)
	var requestIp: String? = null,

	@InsertOnlyProperty
	@Column(length = PayamakReportRequest.CLIENT_LENGTH, updatable = false)
	var requestClient: String? = null,

	@InsertOnlyProperty
	@Column(length = PayamakReportRequest.USER_AGENT_LENGTH, updatable = false)
	var requestUserAgent: String? = null,

	@InsertOnlyProperty
	@Column(updatable = false)
	override var created: Jinstant = Jinstant.now(),
	override var updated: Jinstant = created,
	override var deleted: Jinstant? = null,
) : EntityBase
