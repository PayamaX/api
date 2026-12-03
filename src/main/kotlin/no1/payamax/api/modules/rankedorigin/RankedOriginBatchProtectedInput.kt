package no1.payamax.api.modules.rankedorigin

import jakarta.validation.Valid
import jakarta.validation.constraints.Size

data class RankedOriginBatchProtectedInput(
	@Valid @Size(min = 1, max = 999) val items: List<RankedOriginProtectedInput>,
)
