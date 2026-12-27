package no1.payamax.api.modules.payamakreport

import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.Parameter
import jakarta.servlet.http.HttpServletRequest
import jakarta.validation.Valid
import org.springframework.security.access.prepost.PreAuthorize
import org.springframework.security.core.annotation.AuthenticationPrincipal
import org.springframework.security.oauth2.jwt.Jwt
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController

@PreAuthorize("hasRole('USER')")
@RequestMapping("/v1/public/payamak-report")
@RestController
class PayamakReportsPublicV1Controller(private val payamakReportPublicProvider: PayamakReportPublicContract)
{
	@Operation(operationId = "postPublicPayamakReport")
	@PostMapping
	suspend fun post(
		@RequestBody @Valid input: PayamakReportPostPublicInput,
		@Parameter(hidden = true) @AuthenticationPrincipal user: Jwt,
		request: HttpServletRequest,
	): Unit = payamakReportPublicProvider.persist(input, PayamakReportRequest.create(request, user.subject))
}
