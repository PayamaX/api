package no1.payamax.api.modules.payamakreport

import jakarta.validation.constraints.Size
import org.hibernate.validator.constraints.Length
import java.util.UUID

data class PayamakReportBatchPutProtectedInput(
	@Size(min = 1, max = 999) val globalIds: Collection<UUID>,
	val decidedDiagnostics: PayamakReportDiagnostics,
	@Length(max = 4096) val reviewerComment: String? = null,
)
