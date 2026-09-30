package com.fixbox.auth

import jakarta.validation.Valid
import org.springframework.http.HttpStatus
import org.springframework.http.MediaType
import org.springframework.security.web.csrf.CsrfToken
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.ResponseStatus
import org.springframework.web.bind.annotation.RestController

@RestController
@RequestMapping("/api/v1/auth")
class AuthController(private val authService: AuthService) {

    /** Token for the `X-XSRF-TOKEN` header of every mutation (docs/api.md §1). */
    @GetMapping("/csrf", produces = [MediaType.APPLICATION_JSON_VALUE])
    fun csrf(csrfToken: CsrfToken) = CsrfTokenResponse(csrfToken.token)

    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    fun register(@Valid @RequestBody request: RegisterRequest) = authService.register(request)

    @PostMapping("/verify-email")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    fun verifyEmail(@Valid @RequestBody request: VerifyEmailRequest) = authService.verifyEmail(request)

    @PostMapping("/resend-verification")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    fun resendVerification(@Valid @RequestBody request: ResendVerificationRequest) =
        authService.resendVerification(request)
}
