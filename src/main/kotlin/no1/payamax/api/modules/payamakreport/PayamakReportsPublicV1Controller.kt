package no1.payamax.api.modules.payamakreport

import io.swagger.v3.oas.annotations.Operation
import jakarta.servlet.http.HttpServletRequest
import jakarta.validation.Valid
import no1.payamax.api.config.idempotency.IDEMPOTENCY_HEADER
import org.springframework.security.access.prepost.PreAuthorize
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestHeader
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController
import java.util.UUID

@PreAuthorize("hasRole('USER')")
@RequestMapping("/v1/public/payamak-report")
@RestController
class PayamakReportsPublicV1Controller(private val payamakReportPublicProvider: PayamakReportPublicContract)
{
	@Operation(operationId = "postPublicPayamakReport")
	@PostMapping
	suspend fun post(
		@RequestBody @Valid input: PayamakReportPostPublicInput,
		@RequestHeader(IDEMPOTENCY_HEADER) idempotency: UUID,
		request: HttpServletRequest,
	): Unit = payamakReportPublicProvider.persist(input, PayamakReportRequest.create(idempotency, request))
}
